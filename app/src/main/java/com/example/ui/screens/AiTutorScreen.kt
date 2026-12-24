package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.ai.AiChatManager
import com.example.data.ai.AiPromptRouter
import com.example.data.ai.SupportTicketDraft
import com.example.data.model.AiChatSession
import com.example.data.model.AiMessage
import com.example.data.model.AiModelConfig
import com.example.data.model.AiResponseMode
import com.example.data.model.SubscriptionTier
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.LiquidGlassSegment
import com.example.ui.components.LiquidGlassSegmentedSlider
import com.example.ui.components.RichMathMarkdownText
import com.example.ui.components.rememberCachedBase64Bitmap
import com.example.ui.components.stripPythonCodeBlocksForCopy
import com.example.ui.theme.AlgebraViolet
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNebula
import com.example.ui.theme.VoidBlack
import com.example.util.AudioVoiceHelper
import com.example.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiTutorScreen(
    currentUser: User,
    repository: GdzRepository,
    onNavigateToSubscriptions: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val liveSessions by AiChatManager.liveSessions.collectAsState()
    val streamingChatIds by AiChatManager.streamingChatIds.collectAsState()
    val thinkingChatIds by AiChatManager.thinkingChatIds.collectAsState()
    val loadingChatIds by AiChatManager.loadingChatIds.collectAsState()
    val historyByUser by AiChatManager.historyByUser.collectAsState()
    val isEnhancedAi by repository.isEnhancedAi.collectAsState()
    val systemSettings by repository.systemSettings.collectAsState()

    var activeChatId by remember(currentUser.id) { mutableStateOf(AiChatManager.getCurrentChatId(currentUser.id)) }
    var selectedMode by remember(currentUser.id) { mutableStateOf(AiChatManager.getSelectedMode(currentUser.id)) }

    val effectiveTier = currentUser.effectiveSubscriptionTier()
    val subConfig = remember(systemSettings.subscriptionConfigJson) {
        systemSettings.parsedSubscriptionConfig()
    }
    val tierQuota = subConfig.forTier(effectiveTier)
    val availableModels = remember(systemSettings.aiModelsJson) {
        systemSettings.parsedAiModels().filterNot { it.hidden }.ifEmpty { AiModelConfig.DEFAULT_MODELS }
    }
    var selectedModelId by remember(currentUser.id) {
        mutableStateOf(AiChatManager.getSelectedModelId(currentUser.id, availableModels))
    }
    val selectedModel = availableModels.firstOrNull { it.id == selectedModelId } ?: availableModels.first()

    val currentMonth = TimeUtils.currentMskMonth()
    val todayDate = TimeUtils.todayMskDate()
    val remainingTokens = currentUser.remainingAiTokens(systemSettings, currentMonth)
    val totalTokenBudget = currentUser.totalTokenBudget(systemSettings)
    val remainingDailyPhotos = currentUser.remainingDailyPhotos(systemSettings, todayDate)
    val isTokenQuotaExhausted = remainingTokens != null && remainingTokens <= 0L

    val aiGloballyBlocked = systemSettings.aiGlobalDisabled && !currentUser.isAdmin
    val aiTierBlocked = !currentUser.isAdmin && tierQuota.aiDisabledForTier
    val detailedDisabled = (systemSettings.aiDetailedDisabled || !tierQuota.allowDetailedMode) && !currentUser.isAdmin
    val briefDisabled = (systemSettings.aiBriefDisabled || !tierQuota.allowBriefMode) && !currentUser.isAdmin
    val allModesDisabled = detailedDisabled && briefDisabled

    val currentSession = liveSessions[activeChatId]
    val activeChatTitle = currentSession?.title ?: "Новый диалог"
    val messages = currentSession?.messages.orEmpty()
    val isStreaming = streamingChatIds.contains(activeChatId)
    val isThinking = thinkingChatIds.contains(activeChatId)
    val savedChats = historyByUser[currentUser.id].orEmpty()

    var showHistoryDialog by remember { mutableStateOf(false) }
    var supportTicketDraftForDialog by remember { mutableStateOf<SupportTicketDraft?>(null) }
    var showVoiceOverlay by remember { mutableStateOf(false) }

    val voiceHelper = remember(context) { AudioVoiceHelper(context) }
    DisposableEffect(voiceHelper) {
        onDispose { voiceHelper.destroy() }
    }

    var inputText by remember { mutableStateOf("") }
    var attachedImages by remember { mutableStateOf<List<Pair<Bitmap, String>>>(emptyList()) }
    var isProcessingImage by remember { mutableStateOf(false) }

    var statusNotice by remember { mutableStateOf<String?>(null) }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showVoiceOverlay = true
            voiceHelper.startListening()
        } else {
            statusNotice = "Для голосового ввода требуется разрешение на микрофон"
        }
    }

    fun openVoiceRecorder() {
        if (!selectedModel.supportsVoice) {
            statusNotice = "Модель «${selectedModel.customName}» не поддерживает голосовой ввод"
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showVoiceOverlay = true
            voiceHelper.startListening()
        } else {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun reloadHistory() {
        AiChatManager.refreshHistory(currentUser.id, repository)
    }

    LaunchedEffect(currentUser.id) {
        reloadHistory()
        repository.refreshSystemSettings()
    }

    LaunchedEffect(availableModels, effectiveTier, currentUser.isAdmin) {
        val current = availableModels.firstOrNull { it.id == selectedModelId }
        if (current == null || !current.isAccessibleFor(effectiveTier, currentUser.isAdmin)) {
            val fallback = availableModels.firstOrNull { it.isAccessibleFor(effectiveTier, currentUser.isAdmin) }
                ?: availableModels.firstOrNull()
            if (fallback != null && fallback.id != selectedModelId) {
                selectedModelId = fallback.id
                AiChatManager.setSelectedModelId(currentUser.id, fallback.id)
            }
        }
    }

    LaunchedEffect(selectedModel.supportsMedia) {
        if (!selectedModel.supportsMedia && attachedImages.isNotEmpty()) {
            attachedImages = emptyList()
        }
    }

    LaunchedEffect(detailedDisabled, briefDisabled, selectedMode) {
        if (detailedDisabled && !briefDisabled && selectedMode == AiResponseMode.DETAILED) {
            selectedMode = AiResponseMode.BRIEF
            AiChatManager.setSelectedMode(currentUser.id, AiResponseMode.BRIEF)
        } else if (briefDisabled && !detailedDisabled && selectedMode == AiResponseMode.BRIEF) {
            selectedMode = AiResponseMode.DETAILED
            AiChatManager.setSelectedMode(currentUser.id, AiResponseMode.DETAILED)
        }
    }

    // Auto-scroll when messages grow without spamming animateScrollToItem on every single character
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    LaunchedEffect(isThinking, messages.size) {
        if (isThinking && messages.isNotEmpty()) {
            while (isThinking) {
                if (messages.isNotEmpty()) {
                    listState.scrollToItem(messages.lastIndex, scrollOffset = Int.MAX_VALUE / 2)
                }
                kotlinx.coroutines.delay(140L)
            }
        }
    }

    fun startNewChat() {
        // Keep any previous background stream alive; switch UI to a fresh chat
        activeChatId = AiChatManager.startNewChat(currentUser.id)
        statusNotice = null
    }

    fun loadChat(session: AiChatSession) {
        AiChatManager.openExistingChat(currentUser.id, session, repository)
        activeChatId = session.id
        selectedMode = session.mode
        statusNotice = null
        showHistoryDialog = false
    }

    fun handleSelectedImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (!selectedModel.supportsMedia) {
            statusNotice = "Модель «${selectedModel.customName}» не поддерживает загрузку фото"
            return
        }
        val dailyCap = remainingDailyPhotos ?: Int.MAX_VALUE
        val allowedTotal = minOf(5, dailyCap)
        val remainingSlots = (allowedTotal - attachedImages.size).coerceAtLeast(0)
        if (remainingSlots <= 0) {
            if (dailyCap <= 0) {
                statusNotice = "Дневной лимит фото исчерпан. Откройте «Подписки», чтобы увеличить лимит."
                onNavigateToSubscriptions("photos")
            } else {
                statusNotice = "Можно прикрепить не более $allowedTotal фото"
            }
            return
        }
        val toDecode = uris.take(remainingSlots)
        scope.launch {
            isProcessingImage = true
            statusNotice = if (uris.size > remainingSlots) {
                "Добавлено $remainingSlots из ${uris.size} фото (доступно $remainingSlots)"
            } else {
                null
            }
            try {
                val decoded = withContext(Dispatchers.IO) {
                    toDecode.mapNotNull { uri ->
                        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            val source = ImageDecoder.createSource(context.contentResolver, uri)
                            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                                decoder.isMutableRequired = true
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                        val maxDim = 2048
                        val largest = max(rawBitmap.width, rawBitmap.height)
                        val scaled = when {
                            largest > maxDim -> {
                                val ratio = maxDim.toFloat() / largest.toFloat()
                                Bitmap.createScaledBitmap(
                                    rawBitmap,
                                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                                    true
                                )
                            }
                            largest in 1 until 1200 -> {
                                val ratio = minOf(2.0f, 1440f / largest.toFloat())
                                Bitmap.createScaledBitmap(
                                    rawBitmap,
                                    (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                                    (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                                    true
                                )
                            }
                            else -> rawBitmap
                        }
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        Pair(scaled, Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                    }
                }
                attachedImages = (attachedImages + decoded).take(allowedTotal)
            } catch (e: Exception) {
                statusNotice = "Не удалось загрузить фото: ${e.localizedMessage}"
            } finally {
                isProcessingImage = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) handleSelectedImages(uris)
    }

    fun resolveEffectiveMode(): AiResponseMode = when {
        detailedDisabled && !briefDisabled -> AiResponseMode.BRIEF
        briefDisabled && !detailedDisabled -> AiResponseMode.DETAILED
        else -> selectedMode
    }

    fun sendPrompt(overrideText: String? = null) {
        if (aiGloballyBlocked || aiTierBlocked || allModesDisabled) return
        if (!selectedModel.enabled) {
            statusNotice = "Модель «${selectedModel.customName}» заблокирована админом"
            return
        }
        if (!selectedModel.isAccessibleFor(effectiveTier, currentUser.isAdmin)) {
            onNavigateToSubscriptions(selectedModel.highlightKey())
            return
        }
        if (isTokenQuotaExhausted) {
            statusNotice = "Лимит токенов ИИ исчерпан. Откройте «Подписки» или обменяйте монеты на токены."
            onNavigateToSubscriptions("tokens")
            return
        }
        val effectiveMode = resolveEffectiveMode()
        val textToSend = (overrideText ?: inputText).trim()
        val imgList = if (selectedModel.supportsMedia) attachedImages.map { it.second } else emptyList()
        if ((textToSend.isBlank() && imgList.isEmpty()) || isStreaming) return

        statusNotice = null
        AiChatManager.sendMessage(
            userId = currentUser.id,
            chatId = activeChatId,
            mode = effectiveMode,
            modelConfig = selectedModel,
            promptText = textToSend,
            imageBase64 = imgList.firstOrNull(),
            repository = repository,
            extraImagesBase64 = imgList.drop(1)
        )

        if (overrideText == null) {
            inputText = ""
            attachedImages = emptyList()
        }
    }

    if (aiGloballyBlocked || aiTierBlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                glowAccentColor = Color(0xFFEF4444),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_disabled_notice")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = "Нейросеть отключена",
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (aiTierBlocked) "ИИ недоступен на тарифе «${effectiveTier.displayName}»" else "Нейросеть отключена",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (aiTierBlocked) {
                            "Перейдите на Plus или Ultra во вкладке «Подписки», чтобы разблокировать GDZai ИИ."
                        } else {
                            "Ведутся технические работы, зайдите позже."
                        },
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                    if (aiTierBlocked) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { onNavigateToSubscriptions("tokens") },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_blocked_open_subs_button")
                        ) {
                            Text("Открыть подписки", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Header Card with History & New Chat
        LiquidGlassCard(
            shape = RoundedCornerShape(15.dp),
            glowAccentColor = IndigoAura,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_header_card")
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(CyanGlow, IndigoAura, VioletNebula))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "GDZai ИИ",
                                tint = VoidBlack,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Column {
                            Text(
                                text = "GDZai ИИ",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (messages.isEmpty()) "Учебный помощник" else activeChatTitle,
                                color = TextSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // History button
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(9.dp))
                                .background(CardSurfaceDark)
                                .clickable {
                                    reloadHistory()
                                    showHistoryDialog = true
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("ai_history_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.History, contentDescription = "История чатов", tint = CyanGlow, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (savedChats.isEmpty()) "История" else "История (${savedChats.size})",
                                    color = CyanGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // New Chat button
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(9.dp))
                                .background(CyanGlow.copy(alpha = 0.20f))
                                .clickable { startNewChat() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("ai_new_chat_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.AddComment, contentDescription = "Новый чат", tint = CyanGlow, modifier = Modifier.size(14.dp))
                                Text("Новый", color = CyanGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                // Response Style Switcher (Развёрнуто / Кратко)
                val modeSegments = AiResponseMode.entries.map { mode ->
                    val isModeDisabled = if (mode == AiResponseMode.DETAILED) detailedDisabled else briefDisabled
                    val accent = if (mode == AiResponseMode.DETAILED) CyanGlow else GoldCoin
                    LiquidGlassSegment(
                        label = if (isModeDisabled) "${mode.displayTitle} (Откл.)" else mode.displayTitle,
                        testTag = if (mode == AiResponseMode.DETAILED) "ai_mode_detailed" else "ai_mode_brief",
                        accentColor = accent,
                        enabled = !isModeDisabled,
                        icon = when {
                            isModeDisabled -> Icons.Default.Lock
                            mode == AiResponseMode.DETAILED -> Icons.AutoMirrored.Filled.MenuBook
                            else -> Icons.Default.Bolt
                        }
                    )
                }
                val selectedModeIdx = AiResponseMode.entries.indexOf(selectedMode).coerceAtLeast(0)
                LiquidGlassSegmentedSlider(
                    segments = modeSegments,
                    selectedIndex = selectedModeIdx,
                    onSelectIndex = { idx ->
                        val nextMode = AiResponseMode.entries.getOrNull(idx) ?: return@LiquidGlassSegmentedSlider
                        val disabled = if (nextMode == AiResponseMode.DETAILED) detailedDisabled else briefDisabled
                        if (!disabled) {
                            selectedMode = nextMode
                            AiChatManager.setSelectedMode(currentUser.id, nextMode)
                        }
                    },
                    height = 42.dp,
                    containerCornerRadius = 16.dp
                )

                Spacer(modifier = Modifier.height(7.dp))

                // 4-Model Selector Slider below Response Mode Switcher
                AiModelSelectorSlider(
                    models = availableModels,
                    selectedModelId = selectedModel.id,
                    userTier = effectiveTier,
                    bypassTierLocks = currentUser.isAdmin,
                    onSelectAccessibleModel = { model ->
                        selectedModelId = model.id
                        AiChatManager.setSelectedModelId(currentUser.id, model.id)
                        statusNotice = null
                    },
                    onTapTierLockedModel = { model ->
                        onNavigateToSubscriptions(model.highlightKey())
                    },
                    onTapAdminDisabledModel = { model ->
                        statusNotice = "Модель «${model.customName}» заблокирована админом"
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Quotas & active model status strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tokenLabel = if (remainingTokens == null || totalTokenBudget == null) {
                        "Токены: ∞"
                    } else {
                        "Токены: ${formatTokenShort(remainingTokens)} / ${formatTokenShort(totalTokenBudget)}"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isTokenQuotaExhausted) Color(0x2EFF5252) else DeepObsidian
                            )
                            .border(
                                1.dp,
                                if (isTokenQuotaExhausted) Color(0xFFFF6B6B) else CardBorderSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onNavigateToSubscriptions("tokens") }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("ai_tokens_quota_chip")
                    ) {
                        Text(
                            text = tokenLabel,
                            color = if (isTokenQuotaExhausted) Color(0xFFFFB4AB) else CyanGlow,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val photoLabel = if (remainingDailyPhotos == null) {
                        "Фото: ∞"
                    } else {
                        "Фото: $remainingDailyPhotos/${tierQuota.dailyPhotoLimit}"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DeepObsidian)
                            .border(1.dp, CardBorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { onNavigateToSubscriptions("photos") }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("ai_photos_quota_chip")
                    ) {
                        Text(
                            text = photoLabel,
                            color = if ((remainingDailyPhotos ?: 1) == 0) Color(0xFFFFB4AB) else GoldCoin,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = if (!selectedModel.enabled) "Заблокирована админом" else selectedModel.customName,
                        color = if (!selectedModel.enabled) Color(0xFFFFB4AB) else TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                val promptHint = when {
                    allModesDisabled -> "Все режимы ИИ временно отключены администратором"
                    systemSettings.aiGlobalDisabled && currentUser.isAdmin ->
                        "ИИ отключён для учеников (вы вошли как Администратор)"
                    selectedMode == AiResponseMode.BRIEF && isEnhancedAi ->
                        "Краткие шаги и выделенные блоки формул (Расширенное ИИ)"
                    else -> selectedMode.shortHint
                }
                Text(
                    text = "Режим промпта: $promptHint",
                    color = if (allModesDisabled || (systemSettings.aiGlobalDisabled && currentUser.isAdmin)) GoldCoin else TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Messages Area or Starter Screen
        val isChatLoading = loadingChatIds.contains(activeChatId) && messages.isEmpty()
        if (isChatLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CyanGlow, modifier = Modifier.size(32.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Загружаю переписку...",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Спроси GDZai ИИ о чём угодно",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Выберите «Развёрнуто» для подробных шагов и фактов или «Кратко» — только действия решения / суть.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val precedingUserMsgId = remember(messages, msg.id) {
                        val idx = messages.indexOfFirst { it.id == msg.id }
                        if (idx > 0) messages.subList(0, idx).lastOrNull { it.role == "user" }?.id else null
                    }
                    AiMessageBubble(
                        message = msg,
                        isCurrentlyStreaming = isStreaming && msg.id == messages.lastOrNull()?.id && msg.role == "assistant",
                        isThinking = isThinking,
                        enhancedBriefBoxes = isEnhancedAi && msg.modeUsed == AiResponseMode.BRIEF,
                        canViewPythonCode = currentUser.isAdmin,
                        canRetry = !allModesDisabled && precedingUserMsgId != null,
                        onRetry = {
                            if (precedingUserMsgId != null) {
                                if (!selectedModel.enabled) {
                                    statusNotice = "Модель «${selectedModel.customName}» заблокирована админом"
                                    return@AiMessageBubble
                                }
                                if (!selectedModel.isAccessibleFor(effectiveTier, currentUser.isAdmin)) {
                                    onNavigateToSubscriptions(selectedModel.highlightKey())
                                    return@AiMessageBubble
                                }
                                if (isTokenQuotaExhausted) {
                                    statusNotice = "Лимит токенов ИИ исчерпан"
                                    onNavigateToSubscriptions("tokens")
                                    return@AiMessageBubble
                                }
                                statusNotice = null
                                AiChatManager.retryTurn(
                                    userId = currentUser.id,
                                    chatId = activeChatId,
                                    targetUserMsgId = precedingUserMsgId,
                                    mode = resolveEffectiveMode(),
                                    modelConfig = selectedModel,
                                    repository = repository
                                )
                            }
                        },
                        onCopy = {
                            val copyText = if (currentUser.isAdmin) {
                                AiPromptRouter.stripSupportTicketBlocks(msg.content)
                            } else {
                                stripPythonCodeBlocksForCopy(msg.content)
                            }
                            clipboardManager.setText(AnnotatedString(copyText))
                            statusNotice = "Ответ скопирован в буфер обмена"
                        },
                        onSendBugReport = { draft ->
                            supportTicketDraftForDialog = draft
                        }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        if (statusNotice != null) {
            Text(
                text = statusNotice ?: "",
                color = CyanGlow,
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        // Attached photo preview strip
        AnimatedVisibility(visible = attachedImages.isNotEmpty() || isProcessingImage) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardSurfaceDark)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isProcessingImage) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CyanGlow, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Подготовка фото...", color = TextSecondary, fontSize = 12.sp)
                        }
                    } else {
                        Text(
                            text = "Прикреплено фото: ${attachedImages.size}/5",
                            color = CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("ai_attached_photos_count")
                        )
                    }
                    if (attachedImages.isNotEmpty()) {
                        Text(
                            text = "Очистить все",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { attachedImages = emptyList() }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("ai_clear_all_photos")
                        )
                    }
                }

                if (attachedImages.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(attachedImages) { idx, pair ->
                            Box(modifier = Modifier.size(56.dp)) {
                                Image(
                                    bitmap = pair.first.asImageBitmap(),
                                    contentDescription = "Прикреплённое фото ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(VoidBlack.copy(alpha = 0.80f))
                                        .clickable {
                                            attachedImages = attachedImages.filterIndexed { i, _ -> i != idx }
                                        }
                                        .testTag("ai_remove_attached_photo_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Убрать фото",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Input Bar
        val canAttachPhotos = selectedModel.supportsMedia && (remainingDailyPhotos == null || remainingDailyPhotos > 0)
        LiquidGlassCard(
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        when {
                            !selectedModel.supportsMedia -> {
                                statusNotice = "Модель «${selectedModel.customName}» не поддерживает фото"
                            }
                            remainingDailyPhotos != null && remainingDailyPhotos <= 0 -> {
                                statusNotice = "Дневной лимит фото исчерпан"
                                onNavigateToSubscriptions("photos")
                            }
                            else -> {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                    },
                    enabled = !isStreaming && !isProcessingImage,
                    modifier = Modifier.testTag("ai_attach_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Прикрепить фото задачи",
                        tint = if (canAttachPhotos) CyanGlow else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (selectedModel.supportsVoice && !allModesDisabled) {
                    IconButton(
                        onClick = { openVoiceRecorder() },
                        enabled = !isStreaming,
                        modifier = Modifier.testTag("ai_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Голосовой ввод",
                            tint = CyanGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Задай вопрос или задачу...", fontSize = 13.sp) },
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = CardBorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = CyanGlow
                    )
                )

                if (isStreaming) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CyanGlow.copy(alpha = 0.20f))
                                .clickable {
                                    statusNotice = null
                                    AiChatManager.retryTurn(
                                        userId = currentUser.id,
                                        chatId = activeChatId,
                                        targetUserMsgId = null,
                                        mode = resolveEffectiveMode(),
                                        modelConfig = selectedModel,
                                        repository = repository
                                    )
                                }
                                .testTag("ai_retry_streaming_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Отменить и повторить запрос",
                                tint = CyanGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444).copy(alpha = 0.25f))
                                .clickable {
                                    AiChatManager.stopStreaming(activeChatId, currentUser.id, repository)
                                }
                                .testTag("ai_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Остановить генерацию",
                                tint = Color(0xFFFCA5A5)
                            )
                        }
                    }
                } else {
                    val canSend = !allModesDisabled && (inputText.isNotBlank() || attachedImages.isNotEmpty())
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.linearGradient(listOf(CyanGlow, IndigoAura))
                                else Brush.linearGradient(listOf(CardSurfaceDark, CardSurfaceDark))
                            )
                            .clickable(enabled = canSend) { sendPrompt() }
                            .testTag("ai_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Отправить",
                            tint = if (canSend) VoidBlack else TextSecondary
                        )
                    }
                }
            }
        }
    }

    // Chat History Dialog
    if (showHistoryDialog) {
        AiHistoryDialog(
            chats = savedChats,
            activeChatId = activeChatId,
            streamingChatIds = streamingChatIds,
            onSelectChat = { loadChat(it) },
            onDeleteChat = { chat ->
                AiChatManager.deleteChat(chat.id, currentUser.id, repository)
                if (chat.id == activeChatId) {
                    activeChatId = AiChatManager.getCurrentChatId(currentUser.id)
                }
            },
            onDismiss = { showHistoryDialog = false }
        )
    }

    if (showVoiceOverlay) {
        LiquidDropVoiceOverlay(
            voiceHelper = voiceHelper,
            onEdit = { text ->
                voiceHelper.stopListening()
                showVoiceOverlay = false
                if (text.isNotBlank()) {
                    inputText = if (inputText.isBlank()) text else "$inputText $text"
                }
            },
            onSend = { text ->
                voiceHelper.stopListening()
                showVoiceOverlay = false
                if (text.isNotBlank()) {
                    sendPrompt(overrideText = text)
                }
            },
            onDismiss = {
                voiceHelper.stopListening()
                showVoiceOverlay = false
            }
        )
    }

    supportTicketDraftForDialog?.let { draft ->
        UserSupportDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { supportTicketDraftForDialog = null },
            initialShowCreateForm = true,
            initialStandardReason = draft.category.ifBlank { "Ошибка в работе приложения" },
            initialMessageDraft = draft.message,
            enforceByAiFooter = true
        )
    }
}

@Composable
internal fun AiMessageBubble(
    message: AiMessage,
    isCurrentlyStreaming: Boolean,
    isThinking: Boolean = false,
    enhancedBriefBoxes: Boolean = false,
    canViewPythonCode: Boolean = false,
    canRetry: Boolean = false,
    onRetry: () -> Unit = {},
    onCopy: () -> Unit,
    onSendBugReport: (SupportTicketDraft) -> Unit = {}
) {
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(CyanGlow.copy(alpha = 0.25f), IndigoAura.copy(alpha = 0.30f))
                        )
                    )
                    .padding(12.dp)
            ) {
                Column {
                    val msgImages = remember(message.id, message.imageBase64, message.extraImagesBase64) {
                        message.allImagesBase64()
                    }
                    if (msgImages.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            msgImages.forEachIndexed { imgIdx, b64 ->
                                val imgBitmap = rememberCachedBase64Bitmap(base64 = b64, maxDimPx = 720)
                                if (imgBitmap != null) {
                                    Image(
                                        bitmap = imgBitmap,
                                        contentDescription = "Изображение вопроса ${imgIdx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (msgImages.size > 1) 115.dp else 140.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Text(
                        text = message.content,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    if (message.timestamp.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = message.timestamp,
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        } else {
            LiquidGlassCard(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                glowAccentColor = if (message.modeUsed == AiResponseMode.BRIEF) GoldCoin else CyanGlow,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
                modifier = Modifier.fillMaxWidth(0.97f)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(14.dp))
                            Text(
                                text = "GDZai ИИ • ${message.modeUsed.displayTitle}",
                                color = if (message.modeUsed == AiResponseMode.BRIEF) GoldCoin else CyanGlow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (message.reasoningTokens != null && message.reasoningTokens > 0) {
                                Text(
                                    text = "• ${message.reasoningTokens} ток.",
                                    color = AlgebraViolet,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (canRetry) {
                                var showRetryMenu by remember(message.id) { mutableStateOf(false) }
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CyanGlow.copy(alpha = 0.14f))
                                            .clickable { showRetryMenu = true }
                                            .testTag("ai_retry_menu_${message.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Действия с ответом ИИ",
                                            tint = CyanGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showRetryMenu,
                                        onDismissRequest = { showRetryMenu = false },
                                        modifier = Modifier.background(CardSurfaceDark)
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (isCurrentlyStreaming) "Повторить запрос" else "Повторить ответ",
                                                    color = CyanGlow,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    tint = CyanGlow,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            onClick = {
                                                showRetryMenu = false
                                                onRetry()
                                            },
                                            modifier = Modifier.testTag("ai_retry_message_${message.id}")
                                        )
                                    }
                                }
                            }

                            if (!isCurrentlyStreaming && message.content.isNotBlank()) {
                                IconButton(
                                    onClick = onCopy,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Копировать ответ",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (message.content.isBlank() && isCurrentlyStreaming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CyanGlow, strokeWidth = 2.dp)
                            Text(
                                text = if (isThinking) "Решаю задачу..." else "Получаю ответ...",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        RichMathMarkdownText(
                            rawText = if (isCurrentlyStreaming) "${message.content} ▌" else message.content,
                            textColor = TextPrimary,
                            baseFontSize = 14.sp,
                            enhancedBriefBoxes = enhancedBriefBoxes,
                            canViewPythonCode = canViewPythonCode,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!isCurrentlyStreaming) {
                            val supportDraft = remember(message.content) {
                                AiPromptRouter.extractSupportTicketDraft(message.content)
                            }
                            if (supportDraft != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { onSendBugReport(supportDraft) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldCoin.copy(alpha = 0.18f),
                                        contentColor = GoldCoin
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_send_bug_report_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SupportAgent,
                                        contentDescription = "Отправить жалобу в поддержку",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Отправить жалобу в поддержку (by AI)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiHistoryDialog(
    chats: List<AiChatSession>,
    activeChatId: String,
    streamingChatIds: Set<String>,
    onSelectChat: (AiChatSession) -> Unit,
    onDeleteChat: (AiChatSession) -> Unit,
    onDismiss: () -> Unit
) {
    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxHeight(0.82f)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "История чатов ИИ",
                                color = TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Нажмите на любой чат, чтобы продолжить диалог",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (chats.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Сохранённых чатов пока нет", color = TextSecondary, fontSize = 14.sp)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(chats, key = { it.id }) { chat ->
                                val isActive = chat.id == activeChatId
                                val isChatGenerating = streamingChatIds.contains(chat.id)
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(14.dp),
                                    glowAccentColor = if (isActive || isChatGenerating) CyanGlow else null,
                                    onClick = { onSelectChat(chat) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = chat.title,
                                                color = TextPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isChatGenerating) {
                                                    Text(
                                                        text = "Печатает...",
                                                        color = CyanGlow,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                } else {
                                                    Text(
                                                        text = chat.mode.displayTitle,
                                                        color = if (chat.mode == AiResponseMode.BRIEF) GoldCoin else CyanGlow,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = "• ${chat.effectiveMessageCount} сообщ.",
                                                    color = TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    text = "• ${com.example.util.TimeUtils.formatServerTimestampMsk(chat.updatedAt)}",
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { onDeleteChat(chat) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Удалить чат",
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
        }
    }
}

@Composable
private fun AiModelSelectorSlider(
    models: List<AiModelConfig>,
    selectedModelId: String,
    userTier: SubscriptionTier,
    bypassTierLocks: Boolean,
    onSelectAccessibleModel: (AiModelConfig) -> Unit,
    onTapTierLockedModel: (AiModelConfig) -> Unit,
    onTapAdminDisabledModel: (AiModelConfig) -> Unit
) {
    if (models.isEmpty()) return
    val selectedIdx = models.indexOfFirst { it.id == selectedModelId }.coerceAtLeast(0)
    val thumbAnim = remember { Animatable(selectedIdx.toFloat()) }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestModels by rememberUpdatedState(models)
    val latestSelectedIdx by rememberUpdatedState(selectedIdx)
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIdx, isDragging) {
        if (!isDragging) {
            thumbAnim.animateTo(
                targetValue = selectedIdx.toFloat(),
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 580f)
            )
        }
    }

    fun activateIndex(idx: Int) {
        val m = latestModels.getOrNull(idx) ?: return
        when {
            !m.enabled -> onTapAdminDisabledModel(m)
            !m.isAccessibleFor(userTier, bypassTierLocks) -> onTapTierLockedModel(m)
            else -> onSelectAccessibleModel(m)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xC40D1526))
            .border(1.dp, CardBorderSubtle, RoundedCornerShape(16.dp))
            .padding(3.dp)
            .testTag("ai_model_slider")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(models.size) {
                    val count = models.size
                    if (count <= 1) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                            val pos = ((offset.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            scope.launch { thumbAnim.snapTo(pos) }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                            val pos = ((change.position.x / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            scope.launch { thumbAnim.snapTo(pos) }
                        },
                        onDragEnd = {
                            val nearest = thumbAnim.value.roundToInt().coerceIn(0, count - 1)
                            isDragging = false
                            val targetModel = latestModels.getOrNull(nearest)
                            val canSnapToTarget = targetModel != null && targetModel.isAccessibleFor(userTier, bypassTierLocks)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            activateIndex(nearest)
                            val animTarget = if (canSnapToTarget) nearest else latestSelectedIdx
                            scope.launch {
                                thumbAnim.animateTo(
                                    targetValue = animTarget.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 580f)
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            scope.launch { thumbAnim.animateTo(latestSelectedIdx.toFloat()) }
                        }
                    )
                }
        ) {
            val count = models.size
            val slotW = maxWidth / count
            val slotWPx = with(density) { slotW.toPx() }
            val thumbOffsetPx = (thumbAnim.value * slotWPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .width(slotW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(CyanGlow.copy(alpha = 0.34f), IndigoAura.copy(alpha = 0.24f))
                        )
                    )
                    .border(1.dp, CyanGlow.copy(alpha = 0.65f), RoundedCornerShape(13.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                models.forEachIndexed { idx, model ->
                    val isAdminBlocked = !model.enabled
                    val isTierLocked = model.enabled && !model.isAccessibleFor(userTier, bypassTierLocks)
                    val isSelected = idx == selectedIdx
                    val labelColor by animateColorAsState(
                        targetValue = when {
                            isAdminBlocked -> Color(0x88F87171)
                            isTierLocked -> GoldCoin.copy(alpha = 0.88f)
                            isSelected -> TextPrimary
                            else -> TextSecondary
                        },
                        animationSpec = tween(160),
                        label = "model_tab_color_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(13.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activateIndex(idx)
                            }
                            .padding(horizontal = 3.dp)
                            .testTag("ai_model_tab_${model.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isAdminBlocked) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Заблокирована админом",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(11.dp)
                                )
                            } else if (isTierLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Нужна подписка",
                                    tint = GoldCoin,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = model.sliderLabel(),
                                color = labelColor,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidDropVoiceOverlay(
    voiceHelper: AudioVoiceHelper,
    onEdit: (String) -> Unit,
    onSend: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isListening by voiceHelper.isListening.collectAsState()
    val audioLevel by voiceHelper.audioLevel.collectAsState()
    val transcript by voiceHelper.transcript.collectAsState()
    val errorMessage by voiceHelper.errorMessage.collectAsState()

    val smoothLevel by animateFloatAsState(
        targetValue = if (isListening) audioLevel.coerceIn(0f, 1f) else 0.08f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "voice_rms_smooth"
    )
    val infinite = rememberInfiniteTransition(label = "liquid_drop_anim")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "liquid_wave_phase"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.54f)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(DeepObsidian, VoidBlack)
                        )
                    )
                    .border(
                        1.dp,
                        CyanGlow.copy(alpha = 0.45f),
                        RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("voice_liquid_drop_overlay"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isListening) "Слушаю голос..." else "Голосовой ввод",
                        color = CyanGlow,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("voice_cancel_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Отмена", tint = TextSecondary)
                    }
                }

                // Liquid Drop & Wave Visualizer
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clickable {
                            if (isListening) voiceHelper.stopListening() else voiceHelper.startListening()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val baseRadius = (size.minDimension * 0.27f) * (1f + smoothLevel * 0.35f)

                        // Sound-reactive ambient wave
                        val wavePath = Path()
                        val amp = 8f + smoothLevel * 32f
                        var x = 0f
                        while (x <= size.width) {
                            val normX = (x / size.width) * 2f * PI.toFloat()
                            val y = cy + sin(normX * 2.5f + wavePhase) * amp * sin((x / size.width) * PI.toFloat())
                            if (x == 0f) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                            x += 10f
                        }
                        drawPath(
                            path = wavePath,
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, CyanGlow.copy(alpha = 0.65f), VioletNebula.copy(alpha = 0.65f), Color.Transparent)
                            ),
                            style = Stroke(width = 4f)
                        )

                        // Outer ripple
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(CyanGlow.copy(alpha = 0.32f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = baseRadius * 1.9f
                            ),
                            radius = baseRadius * 1.9f,
                            center = Offset(cx, cy)
                        )

                        // Liquid Droplet shape
                        val dropPath = Path().apply {
                            val topY = cy - baseRadius * 1.32f
                            val bottomY = cy + baseRadius * 1.05f
                            moveTo(cx, topY)
                            cubicTo(
                                cx + baseRadius * 0.9f, cy - baseRadius * 0.35f,
                                cx + baseRadius * 1.08f, cy + baseRadius * 0.72f,
                                cx, bottomY
                            )
                            cubicTo(
                                cx - baseRadius * 1.08f, cy + baseRadius * 0.72f,
                                cx - baseRadius * 0.9f, cy - baseRadius * 0.35f,
                                cx, topY
                            )
                            close()
                        }
                        drawPath(
                            path = dropPath,
                            brush = Brush.verticalGradient(
                                listOf(CyanGlow, IndigoAura, VioletNebula)
                            )
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Микрофон",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Live transcript or prompt
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = when {
                            transcript.isNotBlank() -> transcript
                            errorMessage != null -> errorMessage.orEmpty()
                            else -> "Нажмите на каплю для паузы или произнесите задачу..."
                        },
                        color = if (errorMessage != null && transcript.isBlank()) Color(0xFFFFB4AB) else TextPrimary,
                        fontSize = 14.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onEdit(transcript.trim()) },
                        enabled = transcript.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Редактировать", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { onSend(transcript.trim()) },
                        enabled = transcript.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Отправить ИИ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun formatTokenShort(tokens: Long): String {
    return when {
        tokens >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> String.format(java.util.Locale.US, "%.0fK", tokens / 1_000.0)
        else -> tokens.toString()
    }
}
