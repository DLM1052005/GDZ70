package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android SpeechRecognizer wrapper providing sound-reactive RMS audio levels
 * and partial/final Russian voice transcription for the Liquid Drop voice overlay.
 */
class AudioVoiceHelper(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }
    }

    fun startListening() {
        _errorMessage.value = null
        _transcript.value = ""
        _audioLevel.value = 0f

        if (!isRecognitionAvailable()) {
            _isListening.value = false
            _errorMessage.value = "На устройстве не найдена служба распознавания речи"
            return
        }

        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _errorMessage.value = null
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _audioLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                    _audioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    _errorMessage.value = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Ошибка записи с микрофона"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Нет разрешения на использование микрофона"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Нет сети для распознавания речи"
                        SpeechRecognizer.ERROR_NO_MATCH -> if (_transcript.value.isBlank()) "Речь не распознана. Попробуйте сказать чётче." else null
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (_transcript.value.isBlank()) "Ничего не услышано" else null
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Распознавание занято, попробуйте снова"
                        else -> "Не удалось распознать речь (код $error)"
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _audioLevel.value = 0f
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = list?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        _transcript.value = best
                        _errorMessage.value = null
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = list?.firstOrNull()?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        _transcript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            speechRecognizer = recognizer

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            }
            _isListening.value = true
            recognizer.startListening(intent)
        } catch (t: Throwable) {
            _isListening.value = false
            _audioLevel.value = 0f
            _errorMessage.value = "Не удалось запустить микрофон: ${t.message ?: "ошибка"}"
        }
    }

    fun stopListening() {
        _isListening.value = false
        _audioLevel.value = 0f
        try {
            speechRecognizer?.stopListening()
        } catch (_: Throwable) {
        }
    }

    fun destroy() {
        _isListening.value = false
        _audioLevel.value = 0f
        try {
            speechRecognizer?.destroy()
        } catch (_: Throwable) {
        }
        speechRecognizer = null
    }
}
