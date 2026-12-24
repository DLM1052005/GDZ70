package com.example.data.ai

import com.example.data.model.AiChatSession
import com.example.data.model.AiMessage
import com.example.data.model.AiModelConfig
import com.example.data.model.AiResponseMode
import com.example.data.repository.GdzRepository
import com.example.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * App-scoped AI chat & streaming controller.
 * Keeps active OpenRouter SSE streams alive when switching tabs, opening history,
 * or minimizing/returning to a chat, persists chats, and tracks consumed tokens & daily photos.
 */
object AiChatManager {
    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val jobs = ConcurrentHashMap<String, Job>()
    private val activeAttemptTokens = ConcurrentHashMap<String, String>()
    private val interruptedRequests = ConcurrentHashMap<String, InterruptedAiRequest>()
    private val userStoppedChats = ConcurrentHashMap.newKeySet<String>()
    private val activeChatIdByUser = ConcurrentHashMap<Int, String>()
    private val selectedModeByUser = ConcurrentHashMap<Int, AiResponseMode>()
    private val selectedModelIdByUser = ConcurrentHashMap<Int, String>()

    private data class InterruptedAiRequest(
        val userId: Int,
        val chatId: String,
        val historyForApi: List<AiMessage>,
        val assistantMsgId: String,
        val mode: AiResponseMode,
        val modelConfig: AiModelConfig
    )

    private val _liveSessions = MutableStateFlow<Map<String, AiChatSession>>(emptyMap())
    val liveSessions: StateFlow<Map<String, AiChatSession>> = _liveSessions.asStateFlow()

    private val _streamingChatIds = MutableStateFlow<Set<String>>(emptySet())
    val streamingChatIds: StateFlow<Set<String>> = _streamingChatIds.asStateFlow()

    private val _thinkingChatIds = MutableStateFlow<Set<String>>(emptySet())
    val thinkingChatIds: StateFlow<Set<String>> = _thinkingChatIds.asStateFlow()

    private val _historyByUser = MutableStateFlow<Map<Int, List<AiChatSession>>>(emptyMap())
    val historyByUser: StateFlow<Map<Int, List<AiChatSession>>> = _historyByUser.asStateFlow()

    private val _loadingChatIds = MutableStateFlow<Set<String>>(emptySet())
    val loadingChatIds: StateFlow<Set<String>> = _loadingChatIds.asStateFlow()

    private fun nowStamp(): String = TimeUtils.nowUtcIso()

    fun getCurrentChatId(userId: Int): String {
        return activeChatIdByUser.getOrPut(userId) { UUID.randomUUID().toString() }
    }

    fun getSelectedMode(userId: Int): AiResponseMode {
        return selectedModeByUser[userId] ?: AiResponseMode.DETAILED
    }

    fun setSelectedMode(userId: Int, mode: AiResponseMode) {
        selectedModeByUser[userId] = mode
    }

    fun getSelectedModelId(userId: Int, models: List<AiModelConfig> = AiModelConfig.DEFAULT_MODELS): String {
        val visible = models.filter { !it.hidden }
        val pool = visible.ifEmpty { models }
        val current = selectedModelIdByUser[userId]
        if (current != null && pool.any { it.id == current }) {
            return current
        }
        val firstUsable = pool.firstOrNull { it.enabled }?.id ?: pool.firstOrNull()?.id ?: OpenRouterService.MODEL_ID
        selectedModelIdByUser[userId] = firstUsable
        return firstUsable
    }

    fun setSelectedModelId(userId: Int, modelId: String) {
        selectedModelIdByUser[userId] = modelId
    }

    fun startNewChat(userId: Int): String {
        val newId = UUID.randomUUID().toString()
        activeChatIdByUser[userId] = newId
        return newId
    }

    fun openExistingChat(userId: Int, session: AiChatSession, repository: GdzRepository? = null) {
        activeChatIdByUser[userId] = session.id
        selectedModeByUser[userId] = session.mode
        _liveSessions.update { map ->
            if (map.containsKey(session.id) && _streamingChatIds.value.contains(session.id)) {
                map
            } else {
                map + (session.id to session)
            }
        }
        val currentLive = _liveSessions.value[session.id] ?: session
        if (repository != null && currentLive.messages.isEmpty() && currentLive.effectiveMessageCount > 0 && !_streamingChatIds.value.contains(session.id)) {
            _loadingChatIds.update { it + session.id }
            managerScope.launch {
                try {
                    val loaded = repository.getAiChatDetail(userId, session.id)
                    if (loaded != null && !_streamingChatIds.value.contains(session.id)) {
                        _liveSessions.update { map -> map + (session.id to loaded) }
                        updateHistorySnapshot(userId, loaded)
                    }
                } finally {
                    _loadingChatIds.update { it - session.id }
                }
            }
        }
    }

    fun refreshHistory(userId: Int, repository: GdzRepository) {
        val localImmediate = repository.getLocalAiChatsSnapshot(userId)
        if (localImmediate.isNotEmpty() || _historyByUser.value[userId] == null) {
            val liveForUser = _liveSessions.value.values.filter { it.ownerUserId == userId }
            _historyByUser.update { it + (userId to mergeChats(localImmediate, liveForUser)) }
        }
        managerScope.launch {
            val stored = repository.getAiChats(userId)
            val liveForUser = _liveSessions.value.values.filter { it.ownerUserId == userId }
            val merged = mergeChats(stored, liveForUser)
            _historyByUser.update { it + (userId to merged) }
        }
    }

    fun sendMessage(
        userId: Int,
        chatId: String,
        mode: AiResponseMode,
        modelConfig: AiModelConfig = AiModelConfig.DEFAULT_MODELS.first(),
        promptText: String,
        imageBase64: String? = null,
        repository: GdzRepository,
        extraImagesBase64: List<String> = emptyList()
    ) {
        val cleanText = promptText.trim()
        val effectiveImgs = if (modelConfig.supportsMedia) {
            buildList {
                if (!imageBase64.isNullOrBlank()) add(imageBase64)
                extraImagesBase64.forEach { if (it.isNotBlank()) add(it) }
            }
        } else {
            emptyList()
        }
        val hasImages = effectiveImgs.isNotEmpty()
        if ((cleanText.isBlank() && !hasImages) || _streamingChatIds.value.contains(chatId)) {
            return
        }

        activeChatIdByUser[userId] = chatId
        selectedModeByUser[userId] = mode
        selectedModelIdByUser[userId] = modelConfig.id

        val existing = _liveSessions.value[chatId]
        val primaryImg = effectiveImgs.firstOrNull()
        val extraImgs = if (effectiveImgs.size > 1) effectiveImgs.drop(1) else emptyList()

        if (existing != null && existing.messages.isEmpty() && existing.effectiveMessageCount > 0) {
            managerScope.launch {
                _loadingChatIds.update { it + chatId }
                val loaded = try {
                    repository.getAiChatDetail(userId, chatId)
                } finally {
                    _loadingChatIds.update { it - chatId }
                }
                if (loaded != null) {
                    _liveSessions.update { it + (chatId to loaded) }
                }
                dispatchSendMessage(
                    userId = userId,
                    chatId = chatId,
                    mode = mode,
                    modelConfig = modelConfig,
                    cleanText = cleanText,
                    imageBase64 = primaryImg,
                    repository = repository,
                    extraImagesBase64 = extraImgs
                )
            }
            return
        }

        dispatchSendMessage(
            userId = userId,
            chatId = chatId,
            mode = mode,
            modelConfig = modelConfig,
            cleanText = cleanText,
            imageBase64 = primaryImg,
            repository = repository,
            extraImagesBase64 = extraImgs
        )
    }

    private fun dispatchSendMessage(
        userId: Int,
        chatId: String,
        mode: AiResponseMode,
        modelConfig: AiModelConfig,
        cleanText: String,
        imageBase64: String?,
        repository: GdzRepository,
        extraImagesBase64: List<String>
    ) {
        val existing = _liveSessions.value[chatId]
        val baseMessages = existing?.messages.orEmpty()
        val computedTitle = if (baseMessages.isEmpty() || existing?.title.isNullOrBlank()) {
            val base = cleanText.ifBlank { "Фото задания" }
            if (base.length > 42) base.take(42) + "..." else base
        } else {
            existing!!.title
        }

        val userMsg = AiMessage(
            role = "user",
            content = cleanText.ifBlank { "Реши задание с фото." },
            imageBase64 = imageBase64,
            extraImagesBase64 = extraImagesBase64.filter { it.isNotBlank() },
            modeUsed = mode,
            modelIdUsed = modelConfig.id
        )
        val historyForApi = baseMessages + userMsg

        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = AiMessage(
            id = assistantMsgId,
            role = "assistant",
            content = "",
            modeUsed = mode,
            modelIdUsed = modelConfig.id
        )

        val initialSession = AiChatSession(
            id = chatId,
            ownerUserId = userId,
            title = computedTitle,
            mode = mode,
            messages = historyForApi + placeholderAssistant,
            updatedAt = nowStamp(),
            messageCountHint = historyForApi.size + 1
        )

        startStreamingSession(
            userId = userId,
            chatId = chatId,
            initialSession = initialSession,
            historyForApi = historyForApi,
            assistantMsgId = assistantMsgId,
            mode = mode,
            modelConfig = modelConfig,
            repository = repository
        )
    }

    fun retryTurn(
        userId: Int,
        chatId: String,
        targetUserMsgId: String?,
        mode: AiResponseMode,
        modelConfig: AiModelConfig = AiModelConfig.DEFAULT_MODELS.first(),
        repository: GdzRepository
    ) {
        val currentSession = _liveSessions.value[chatId] ?: return
        val messages = currentSession.messages
        if (messages.isEmpty()) return

        val userMsgIdx = if (targetUserMsgId != null) {
            messages.indexOfFirst { it.id == targetUserMsgId && it.role == "user" }
        } else {
            messages.indexOfLast { it.role == "user" }
        }
        if (userMsgIdx < 0) return

        interruptedRequests.remove(chatId)
        activeAttemptTokens.remove(chatId)
        jobs.remove(chatId)?.cancel()
        _streamingChatIds.update { it - chatId }
        _thinkingChatIds.update { it - chatId }

        val targetUserMsg = messages[userMsgIdx].copy(modeUsed = mode, modelIdUsed = modelConfig.id)
        val historyForApi = messages.take(userMsgIdx) + targetUserMsg

        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = AiMessage(
            id = assistantMsgId,
            role = "assistant",
            content = "",
            modeUsed = mode,
            modelIdUsed = modelConfig.id
        )

        val updatedSession = currentSession.copy(
            mode = mode,
            messages = historyForApi + placeholderAssistant,
            updatedAt = nowStamp()
        )

        startStreamingSession(
            userId = userId,
            chatId = chatId,
            initialSession = updatedSession,
            historyForApi = historyForApi,
            assistantMsgId = assistantMsgId,
            mode = mode,
            modelConfig = modelConfig,
            repository = repository
        )
    }

    fun resumeInterruptedChats(repository: GdzRepository) {
        if (!repository.hasActiveNetwork()) return
        val pending = interruptedRequests.entries.toList()
        for ((chatId, req) in pending) {
            if (_streamingChatIds.value.contains(chatId)) continue
            val currentSession = _liveSessions.value[chatId] ?: continue
            interruptedRequests.remove(chatId)
            val cleanedMessages = currentSession.messages.map { msg ->
                if (msg.id == req.assistantMsgId) msg.copy(content = "") else msg
            }
            val resumedSession = currentSession.copy(
                messages = cleanedMessages,
                updatedAt = nowStamp()
            )
            startStreamingSession(
                userId = req.userId,
                chatId = chatId,
                initialSession = resumedSession,
                historyForApi = req.historyForApi,
                assistantMsgId = req.assistantMsgId,
                mode = req.mode,
                modelConfig = req.modelConfig,
                repository = repository
            )
        }
    }

    private fun startStreamingSession(
        userId: Int,
        chatId: String,
        initialSession: AiChatSession,
        historyForApi: List<AiMessage>,
        assistantMsgId: String,
        mode: AiResponseMode,
        modelConfig: AiModelConfig,
        repository: GdzRepository
    ) {
        val attemptToken = UUID.randomUUID().toString()
        userStoppedChats.remove(chatId)
        interruptedRequests.remove(chatId)
        jobs.remove(chatId)?.cancel()
        activeAttemptTokens[chatId] = attemptToken

        _liveSessions.update { it + (chatId to initialSession) }
        _streamingChatIds.update { it + chatId }
        _thinkingChatIds.update { it - chatId }

        repository.saveAiChatLocalOnly(initialSession)
        updateHistorySnapshot(userId, initialSession)

        val lastUserImages = historyForApi.lastOrNull()?.allImagesBase64().orEmpty()
        val photoCountForQuota = if (modelConfig.supportsMedia) lastUserImages.size else 0
        val promptChars = historyForApi.sumOf { it.content.length }

        lateinit var job: Job
        job = managerScope.launch {
            launch(Dispatchers.IO) {
                repository.saveAiChat(initialSession)
            }

            val acc = StringBuilder()
            var reasoningCount: Int? = null
            var reportedTotalTokens = 0
            var hadError = false
            var completedNormally = false
            var lastLocalSaveMs = System.currentTimeMillis()

            try {
                val enhancedAi = repository.isEnhancedAi.value
                OpenRouterService.streamChat(
                    history = historyForApi,
                    mode = mode,
                    enhancedAi = enhancedAi,
                    modelConfig = modelConfig
                ).collect { event ->
                    when (event) {
                        is OpenRouterStreamEvent.Thinking -> {
                            _thinkingChatIds.update { it + chatId }
                        }

                        is OpenRouterStreamEvent.Delta -> {
                            _thinkingChatIds.update { it - chatId }
                            acc.append(event.text)
                            updateAssistantBubble(
                                chatId = chatId,
                                assistantMsgId = assistantMsgId,
                                content = acc.toString(),
                                reasoningTokens = reasoningCount
                            )
                            val now = System.currentTimeMillis()
                            if (now - lastLocalSaveMs >= 1500L) {
                                lastLocalSaveMs = now
                                _liveSessions.value[chatId]?.let { snap ->
                                    repository.saveAiChatLocalOnly(snap)
                                }
                            }
                        }

                        is OpenRouterStreamEvent.Usage -> {
                            if (event.reasoningTokens > 0) reasoningCount = event.reasoningTokens
                            if (event.totalTokens > 0) reportedTotalTokens = event.totalTokens
                            updateAssistantBubble(
                                chatId = chatId,
                                assistantMsgId = assistantMsgId,
                                content = acc.toString(),
                                reasoningTokens = reasoningCount
                            )
                        }

                        is OpenRouterStreamEvent.Error -> {
                            _thinkingChatIds.update { it - chatId }
                            hadError = true
                            val isNetworkDrop = event.message.contains("подключ", ignoreCase = true) ||
                                event.message.contains("связаться", ignoreCase = true)
                            if (isNetworkDrop && acc.isEmpty() && !userStoppedChats.contains(chatId)) {
                                interruptedRequests[chatId] = InterruptedAiRequest(
                                    userId = userId,
                                    chatId = chatId,
                                    historyForApi = historyForApi,
                                    assistantMsgId = assistantMsgId,
                                    mode = mode,
                                    modelConfig = modelConfig
                                )
                            }
                            val errText = if (acc.isEmpty()) {
                                "⚠️ ${event.message}"
                            } else {
                                "${acc}\n\n⚠️ ${event.message}"
                            }
                            updateAssistantBubble(
                                chatId = chatId,
                                assistantMsgId = assistantMsgId,
                                content = errText,
                                reasoningTokens = reasoningCount
                            )
                        }

                        is OpenRouterStreamEvent.Completed -> {
                            _thinkingChatIds.update { it - chatId }
                            completedNormally = true
                            interruptedRequests.remove(chatId)
                            if (acc.isEmpty() && !hadError) {
                                updateAssistantBubble(
                                    chatId = chatId,
                                    assistantMsgId = assistantMsgId,
                                    content = "Модель вернула пустой ответ. Попробуйте повторить запрос.",
                                    reasoningTokens = reasoningCount
                                )
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                if (!userStoppedChats.contains(chatId) && !completedNormally && acc.isEmpty()) {
                    interruptedRequests[chatId] = InterruptedAiRequest(
                        userId = userId,
                        chatId = chatId,
                        historyForApi = historyForApi,
                        assistantMsgId = assistantMsgId,
                        mode = mode,
                        modelConfig = modelConfig
                    )
                }
            } finally {
                withContext(NonCancellable) {
                    if (activeAttemptTokens[chatId] == attemptToken) {
                        activeAttemptTokens.remove(chatId)
                        jobs.remove(chatId, job)
                        _streamingChatIds.update { it - chatId }
                        _thinkingChatIds.update { it - chatId }
                    }

                    val currentSession = _liveSessions.value[chatId]
                    if (currentSession != null) {
                        val finalized = currentSession.copy(updatedAt = nowStamp())
                        _liveSessions.update { it + (chatId to finalized) }
                        repository.saveAiChatLocalOnly(finalized)
                        updateHistorySnapshot(userId, finalized)
                        repository.saveAiChat(finalized)
                    }

                    if (acc.isNotEmpty() || photoCountForQuota > 0) {
                        val tokensConsumed = if (reportedTotalTokens > 0) {
                            reportedTotalTokens
                        } else {
                            OpenRouterService.estimateTokensFallback(
                                promptChars = promptChars,
                                responseChars = acc.length,
                                imageCount = photoCountForQuota
                            )
                        }
                        if (completedNormally || acc.isNotEmpty()) {
                            repository.recordAiUsage(
                                userId = userId,
                                tokensDelta = tokensConsumed.toLong(),
                                photosDelta = photoCountForQuota
                            )
                        }
                    }
                }
            }
        }

        jobs[chatId] = job
    }

    fun stopStreaming(chatId: String, userId: Int, repository: GdzRepository) {
        userStoppedChats.add(chatId)
        interruptedRequests.remove(chatId)
        activeAttemptTokens.remove(chatId)
        val currentSession = _liveSessions.value[chatId]
        jobs.remove(chatId)?.cancel()
        _streamingChatIds.update { it - chatId }
        _thinkingChatIds.update { it - chatId }

        if (currentSession != null) {
            val cleanedMessages = currentSession.messages.mapIndexed { idx, msg ->
                if (idx == currentSession.messages.lastIndex && msg.role == "assistant" && msg.content.isBlank()) {
                    msg.copy(content = "Генерация остановлена пользователем.")
                } else {
                    msg
                }
            }
            val updated = currentSession.copy(messages = cleanedMessages, updatedAt = nowStamp())
            _liveSessions.update { it + (chatId to updated) }
            repository.saveAiChatLocalOnly(updated)
            updateHistorySnapshot(userId, updated)
            managerScope.launch {
                repository.saveAiChat(updated)
            }
        }
    }

    fun deleteChat(chatId: String, userId: Int, repository: GdzRepository) {
        userStoppedChats.add(chatId)
        interruptedRequests.remove(chatId)
        activeAttemptTokens.remove(chatId)
        jobs.remove(chatId)?.cancel()
        _streamingChatIds.update { it - chatId }
        _thinkingChatIds.update { it - chatId }
        _liveSessions.update { it - chatId }
        if (activeChatIdByUser[userId] == chatId) {
            startNewChat(userId)
        }
        _historyByUser.update { map ->
            val currentList = map[userId].orEmpty().filterNot { it.id == chatId }
            map + (userId to currentList)
        }
        managerScope.launch {
            repository.deleteAiChat(chatId, userId)
        }
    }

    private fun updateAssistantBubble(
        chatId: String,
        assistantMsgId: String,
        content: String,
        reasoningTokens: Int?
    ) {
        _liveSessions.update { map ->
            val session = map[chatId] ?: return@update map
            val updatedMsgs = session.messages.map { msg ->
                if (msg.id == assistantMsgId) {
                    msg.copy(content = content, reasoningTokens = reasoningTokens ?: msg.reasoningTokens)
                } else {
                    msg
                }
            }
            map + (chatId to session.copy(messages = updatedMsgs, updatedAt = nowStamp()))
        }
    }

    private fun updateHistorySnapshot(userId: Int, session: AiChatSession) {
        _historyByUser.update { map ->
            val existing = map[userId].orEmpty()
            map + (userId to mergeChats(existing, listOf(session)))
        }
    }

    private fun mergeChats(base: List<AiChatSession>, priority: List<AiChatSession>): List<AiChatSession> {
        val byId = LinkedHashMap<String, AiChatSession>()
        priority.forEach { byId[it.id] = it }
        base.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        return byId.values.sortedByDescending { it.updatedAt }
    }
}
