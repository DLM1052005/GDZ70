package com.example.data.ai

import com.example.BuildConfig
import com.example.data.model.AiMessage
import com.example.data.model.AiModelConfig
import com.example.data.model.AiResponseMode
import com.example.data.network.ResilientDnsResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.TlsVersion
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil

sealed class OpenRouterStreamEvent {
    data object Thinking : OpenRouterStreamEvent()
    data class Delta(val text: String) : OpenRouterStreamEvent()
    data class Usage(val reasoningTokens: Int, val totalTokens: Int = 0) : OpenRouterStreamEvent()
    data object Completed : OpenRouterStreamEvent()
    data class Error(val message: String) : OpenRouterStreamEvent()
}

object OpenRouterService {
    private const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
    private const val OPENROUTER_HOST = "openrouter.ai"
    const val MODEL_ID = AiModelConfig.ID_NEMOTRON_35_SUPER_VL
    val SUPPORTED_MODELS: List<AiModelConfig> = AiModelConfig.DEFAULT_MODELS
    private const val DEFAULT_KEY_PLACEHOLDER = "OPENROUTER_API_KEY_DEFAULT_VALUE"
    private const val CLIENT_UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val primaryClient = OkHttpClient.Builder()
        .dns(ResilientDnsResolver)
        .retryOnConnectionFailure(true)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectTimeout(22, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val tls12Http1Spec = ConnectionSpec.Builder(ConnectionSpec.COMPATIBLE_TLS)
        .tlsVersions(TlsVersion.TLS_1_2)
        .build()

    private val fallbackHttp1Client = OkHttpClient.Builder()
        .dns(ResilientDnsResolver)
        .retryOnConnectionFailure(true)
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionSpecs(listOf(tls12Http1Spec, ConnectionSpec.MODERN_TLS))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val CJK_CHAR_REGEX = Regex("[\\u3400-\\u4DBF\\u4E00-\\u9FFF\\uF900-\\uFAFF\\u3040-\\u30FF\\uAC00-\\uD7AF]")
    private val CJK_INTENT_REGEX = Regex("китай|иероглиф|япон|корей|chinese|japanese|korean|hanzi|kanji|pinyin", RegexOption.IGNORE_CASE)

    internal fun shouldAllowCjkInResponse(history: List<AiMessage>): Boolean {
        return history.any { msg ->
            msg.role == "user" && (CJK_CHAR_REGEX.containsMatchIn(msg.content) || CJK_INTENT_REGEX.containsMatchIn(msg.content))
        }
    }

    internal fun sanitizeAssistantDelta(deltaText: String, allowCjk: Boolean): String {
        if (allowCjk || deltaText.isEmpty()) return deltaText
        if (!CJK_CHAR_REGEX.containsMatchIn(deltaText)) return deltaText
        return CJK_CHAR_REGEX.replace(deltaText, "")
    }

    fun estimateTokensFallback(promptChars: Int, responseChars: Int, imageCount: Int = 0): Int {
        val textEst = ceil((promptChars + responseChars).coerceAtLeast(1) / 3.5).toInt()
        val imgEst = imageCount.coerceAtLeast(0) * 850
        return (textEst + imgEst).coerceAtLeast(1)
    }

    internal fun buildRequestPayload(
        history: List<AiMessage>,
        mode: AiResponseMode,
        enhancedAi: Boolean = false,
        model: String = MODEL_ID,
        supportsMedia: Boolean = true,
        platform: String = "APK"
    ): JSONObject {
        val messagesArray = JSONArray()
        val routing = AiPromptRouter.detectRouting(history)
        val systemPromptText = AiPromptRouter.assemblePrompt(
            domains = routing.domains,
            mode = mode,
            enhancedAi = enhancedAi,
            isBlindPhoto = routing.isBlindPhoto,
            platform = platform
        )

        messagesArray.put(
            JSONObject().apply {
                put("role", "system")
                put("content", systemPromptText)
            }
        )

        val lastImageMsgIdx = if (supportsMedia) {
            history.indexOfLast { it.role == "user" && it.allImagesBase64().isNotEmpty() }
        } else {
            -1
        }

        history.forEachIndexed { idx, msg ->
            val msgObj = JSONObject()
            msgObj.put("role", msg.role)
            val imgs = if (supportsMedia && msg.role == "user") msg.allImagesBase64() else emptyList()
            if (imgs.isNotEmpty()) {
                val contentParts = JSONArray()
                val userPrompt = msg.content.trim()
                val baseText = userPrompt.ifBlank {
                    "Внимательно прочитай весь текст условия на изображении, точно проанализируй элементы и дай правильное решение."
                }
                val finalPromptText = if (idx == lastImageMsgIdx) {
                    buildImagePromptAppendix(baseText, routing)
                } else {
                    baseText
                }
                contentParts.put(
                    JSONObject().apply {
                        put("type", "text")
                        put("text", finalPromptText)
                    }
                )
                imgs.forEach { imgBase64 ->
                    contentParts.put(
                        JSONObject().apply {
                            put("type", "image_url")
                            put(
                                "image_url",
                                JSONObject()
                                    .put("url", "data:image/jpeg;base64,$imgBase64")
                                    .put("detail", "high")
                            )
                        }
                    )
                }
                msgObj.put("content", contentParts)
            } else {
                msgObj.put("content", msg.content)
            }
            messagesArray.put(msgObj)
        }

        return JSONObject().apply {
            put("model", model)
            put("messages", messagesArray)
            put("temperature", 0.08)
            put("top_p", 0.80)
            put("stream", true)
            put("stream_options", JSONObject().put("include_usage", true))
        }
    }

    private fun buildImagePromptAppendix(
        baseText: String,
        routing: AiPromptRouter.RoutingResult
    ): String {
        val includeGeoGrid = routing.isBlindPhoto || AiSubjectDomain.GEOMETRY in routing.domains
        val includeRussian = AiSubjectDomain.RUSSIAN in routing.domains
        val includeGeography = AiSubjectDomain.GEOGRAPHY in routing.domains

        val commonPhotoPrecision = """
                - РАЗДЕЛЕНИЕ ВАРИАНТОВ: если на фото(графиях) 2+ варианта или колонки («Вариант 1», «Вариант 2», таблицы рядом), сначала чётко отдели условия, таблицы и рисунки каждого варианта. НИКОГДА не смешивай числа и команды между Вариантом 1 и Вариантом 2! Если запрошены оба — подпиши каждый блок (`Вариант 1`, `Вариант 2`) и реши ВСЕ пункты до конца.
                - ТОЧНОЕ ЧТЕНИЕ И СЧЁТ: посимвольно сверь каждую команду/букву (не путая кириллицу и латиницу: А/A, В/B, Е/E, К/K, М/M, Н/H, О/O, Р/P, С/C, Т/T, Х/X), числа в таблицах, цену деления шкал и единицы измерения (бит/байт, мин/с, г/см³ ↔ кг/м³). Перепроверь арифметику перед финальным ответом.
                - Если пользователь просил «только ответы / без решения» — выведи строго пронумерованный список точных ответов на ВСЕ заданные пункты без длинных выкладок.
        """.trimIndent()

        return when {
            includeGeoGrid -> """
                $baseText

                [Строгие требования к пониманию задачи и анализу фото:
                1. ПЕРЕД началом решения ДОСЛОВНО прочитай ВЕСЬ текст условия прямо на картинке (заголовок, вариант, всю формулировку до последнего слова, все оговорки вроде «с вершинами в отмеченных точках», «отрезки являлись его диагоналями») и объедини с текстом пользователя. Запрещено упускать вторую часть условия!
                $commonPhotoPrecision
                2. На клетчатой сетке (1 клетка = 1) пересчитай координаты КАЖДОЙ отмеченной точки по линиям сетки, длины отрезков и расстояния в клетках. Если концы отрезков разделены клетками — это РАЗНЫЕ точки.
                3. Если это геометрическая/координатная задача на построение — одна замкнутая фигура РОВНО по всем отмеченным точкам, без самопересечений, построй чертёж на Python (`plt.show()`). (Если задача НЕ геометрическая — не придумывай лишних чертежей.)
                4. Пиши СТРОГО НА РУССКОМ ЯЗЫКЕ без иероглифов и лишних английских слов.]
            """.trimIndent()

            includeRussian -> """
                $baseText

                [Строгие требования к фото по русскому языку:
                1. ДОСЛОВНО прочитай ВЕСЬ текст задания, вариант, слова и все знаки препинания на фото.
                $commonPhotoPrecision
                2. По логике задания сам добавь нужные визуальные блоки (```rus_syntax``` со стрелками `Связи:`, ```rus_morpheme``` с суффиксами и основой или ```rus_parse```) даже без прямой просьбы «подчеркни/нарисуй»!]
            """.trimIndent()

            includeGeography -> """
                $baseText

                [Строгие требования к фото по географии:
                1. ДОСЛОВНО прочитай ВЕСЬ текст задания и подписи на фото.
                $commonPhotoPrecision
                2. Выбери нужную карту (`WORLD` или один из 6 материков), выведи ```geo_map``` с нумерованными метками 1, 2, 3... и расшифруй каждый номер в тексте!]
            """.trimIndent()

            else -> """
                $baseText

                [Строгие требования к анализу фото:
                1. ДОСЛОВНО прочитай ВЕСЬ текст условия, таблицы и схемы на фото и выполни 100% его требований, отвечай строго на русском языке.
                $commonPhotoPrecision]
            """.trimIndent()
        }
    }

    fun streamChat(
        history: List<AiMessage>,
        mode: AiResponseMode,
        enhancedAi: Boolean = false,
        modelConfig: AiModelConfig = AiModelConfig.DEFAULT_MODELS.first(),
        platform: String = "APK"
    ): Flow<OpenRouterStreamEvent> = callbackFlow {
        val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
        if (apiKey.isBlank() || apiKey == DEFAULT_KEY_PLACEHOLDER) {
            trySend(
                OpenRouterStreamEvent.Error(
                    "Сервис ИИ временно недоступен. Попробуйте позже."
                )
            )
            close()
            return@callbackFlow
        }

        val activeCallRef = AtomicReference<Call?>(null)
        val completionHandle = coroutineContext[Job]?.invokeOnCompletion {
            activeCallRef.get()?.cancel()
        }

        val allowCjk = shouldAllowCjkInResponse(history)
        var emittedContent = false
        var lastErrorMessage: String? = null

        fun executeAttempt(httpClient: OkHttpClient, request: Request): Boolean {
            val currentCall = httpClient.newCall(request)
            activeCallRef.set(currentCall)
            currentCall.execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    val parsedMsg = try {
                        JSONObject(errBody).optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                    lastErrorMessage = parsedMsg ?: "Не удалось получить ответ от ИИ (код ${response.code}). Попробуйте позже."
                    return false
                }

                val body = response.body
                if (body == null) {
                    lastErrorMessage = "Сервер ИИ вернул пустой ответ. Попробуйте ещё раз."
                    return false
                }

                var finishReasonSeen = false
                try {
                    BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isBlank() || !line.startsWith("data:")) continue

                            val data = line.removePrefix("data:").trim()
                            if (data == "[DONE]") {
                                finishReasonSeen = true
                                break
                            }

                            try {
                                val chunk = JSONObject(data)

                                val apiError = chunk.optJSONObject("error")
                                if (apiError != null) {
                                    lastErrorMessage = apiError.optString("message", "Не удалось обработать запрос. Попробуйте снова.")
                                    return emittedContent
                                }

                                val choices = chunk.optJSONArray("choices")
                                if (choices != null && choices.length() > 0) {
                                    val firstChoice = choices.getJSONObject(0)
                                    val finishReason = firstChoice.optString("finish_reason", "")
                                    if (finishReason.isNotBlank() && finishReason != "null") {
                                        finishReasonSeen = true
                                    }
                                    val delta = firstChoice.optJSONObject("delta")
                                    val content = delta?.optString("content", "")
                                    if (!content.isNullOrEmpty() && content != "null") {
                                        val cleaned = sanitizeAssistantDelta(content, allowCjk)
                                        if (cleaned.isNotEmpty()) {
                                            emittedContent = true
                                            trySend(OpenRouterStreamEvent.Delta(cleaned))
                                        }
                                    } else {
                                        val reasoningChunk = delta?.optString("reasoning", "")
                                            ?.takeIf { it.isNotEmpty() && it != "null" }
                                            ?: delta?.optString("reasoning_content", "")
                                                ?.takeIf { it.isNotEmpty() && it != "null" }
                                        if (reasoningChunk != null) {
                                            trySend(OpenRouterStreamEvent.Thinking)
                                        }
                                    }
                                }

                                val usage = chunk.optJSONObject("usage")
                                if (usage != null) {
                                    val promptTokens = usage.optInt("prompt_tokens", 0)
                                    val completionTokens = usage.optInt("completion_tokens", 0)
                                    val totalTokens = usage.optInt("total_tokens", 0)
                                        .takeIf { it > 0 } ?: (promptTokens + completionTokens)
                                    val details = usage.optJSONObject("completion_tokens_details")
                                    val reasoningTokens = details?.optInt("reasoning_tokens", 0) ?: 0
                                    if (totalTokens > 0 || reasoningTokens > 0) {
                                        trySend(
                                            OpenRouterStreamEvent.Usage(
                                                reasoningTokens = reasoningTokens,
                                                totalTokens = totalTokens
                                            )
                                        )
                                    }
                                }
                            } catch (_: Exception) {
                                // Skip malformed/keepalive SSE comment lines
                            }
                        }
                    }
                } catch (streamIoErr: IOException) {
                    if (!finishReasonSeen) {
                        throw streamIoErr
                    }
                }

                if (!emittedContent) {
                    lastErrorMessage = "Сервер ИИ вернул пустой ответ. Попробуйте ещё раз."
                    return false
                }
                return true
            }
        }

        try {
            val payloadJson = buildRequestPayload(
                history = history,
                mode = mode,
                enhancedAi = enhancedAi,
                model = modelConfig.id,
                supportsMedia = modelConfig.supportsMedia,
                platform = platform
            ).toString()
            val request = Request.Builder()
                .url(ENDPOINT)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "text/event-stream")
                .addHeader("User-Agent", CLIENT_UA)
                .addHeader("HTTP-Referer", "https://gdzai.app")
                .addHeader("X-Title", "GDZai")
                .post(payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val completedSuccess = try {
                try {
                    executeAttempt(primaryClient, request)
                } catch (primaryErr: Throwable) {
                    if (activeCallRef.get()?.isCanceled() == true) {
                        throw primaryErr
                    }
                    if (primaryErr is IOException && !emittedContent) {
                        ResilientDnsResolver.rotateHostOrder(OPENROUTER_HOST)
                        executeAttempt(fallbackHttp1Client, request)
                    } else {
                        throw primaryErr
                    }
                }
            } catch (attemptErr: Throwable) {
                if (activeCallRef.get()?.isCanceled() == true) {
                    throw attemptErr
                }
                if (!emittedContent) {
                    lastErrorMessage = "Не удалось связаться с сервисом ИИ. Проверьте подключение к интернету."
                    false
                } else {
                    throw attemptErr
                }
            }

            if (completedSuccess || emittedContent) {
                trySend(OpenRouterStreamEvent.Completed)
            } else if (activeCallRef.get()?.isCanceled() != true) {
                trySend(
                    OpenRouterStreamEvent.Error(
                        lastErrorMessage ?: "Модель ${modelConfig.customName} временно недоступна. Попробуйте другую модель."
                    )
                )
            }
        } catch (t: Throwable) {
            if (activeCallRef.get()?.isCanceled() != true) {
                trySend(
                    OpenRouterStreamEvent.Error(
                        lastErrorMessage ?: "Не удалось связаться с сервисом ИИ. Проверьте подключение к интернету."
                    )
                )
            }
        } finally {
            completionHandle?.dispose()
        }

        close()
        awaitClose {
            activeCallRef.get()?.cancel()
        }
    }.flowOn(Dispatchers.IO)
}
