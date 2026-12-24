package com.example.ui.components

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

class VoiceRecorderController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    var isRecording by mutableStateOf(false)
        private set

    fun startRecording(): Result<Unit> {
        return try {
            stopAndDiscard()
            val dir = File(context.cacheDir, "voice_tmp").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000)
            mr.setAudioSamplingRate(22050)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            isRecording = true
            Result.success(Unit)
        } catch (e: Exception) {
            stopAndDiscard()
            Result.failure(e)
        }
    }

    fun stopAndEncodeBase64(): Result<Pair<String, Int>> {
        val mr = recorder
        val file = outputFile
        val elapsedSec = (((System.currentTimeMillis() - startTimeMs) + 500L) / 1000L).toInt().coerceAtLeast(1)
        isRecording = false
        recorder = null
        outputFile = null

        return try {
            mr?.stop()
            mr?.release()
            val bytes = file?.takeIf { it.exists() }?.readBytes()
                ?: return Result.failure(IllegalStateException("Запись пуста"))
            file.delete()
            if (bytes.isEmpty()) {
                Result.failure(IllegalStateException("Пустой аудиофайл"))
            } else {
                Result.success(Base64.encodeToString(bytes, Base64.NO_WRAP) to elapsedSec)
            }
        } catch (e: Exception) {
            try {
                mr?.release()
            } catch (_: Exception) {
            }
            file?.delete()
            Result.failure(e)
        }
    }

    fun stopAndDiscard() {
        isRecording = false
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}

class VoicePlayerController(private val context: Context) {
    private var player: MediaPlayer? = null

    var playingMessageId by mutableStateOf<Int?>(null)
        private set

    fun togglePlay(messageId: Int, audioBase64: String) {
        if (playingMessageId == messageId) {
            stop()
            return
        }
        stop()
        try {
            val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
            if (bytes.isEmpty()) return
            val dir = File(context.cacheDir, "voice_play").apply { mkdirs() }
            val file = File(dir, "msg_$messageId.m4a")
            file.writeBytes(bytes)

            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    playingMessageId = null
                    release()
                    player = null
                }
                prepare()
                start()
            }
            player = mp
            playingMessageId = messageId
        } catch (_: Exception) {
            stop()
        }
    }

    fun stop() {
        playingMessageId = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }
}
