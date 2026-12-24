package com.example.data.python

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class PythonRenderResult(
    val bitmap: Bitmap,
    val fromCache: Boolean,
    val stdout: List<String> = emptyList()
)

/**
 * Atomic persistent & in-memory cache for completed Python graphics.
 * Only completed executions are atomically committed to `<key>.png`.
 * If execution is cancelled/interrupted midway (e.g. app minimized), temporary artifacts are discarded
 * and nothing is cached, so the script runs cleanly from scratch next time.
 */
object PythonPlotCache {
    private const val CACHE_VERSION = "v1"
    private const val CACHE_DIR_NAME = "py_plot_cache"

    private val memoryCache = object : LruCache<String, Bitmap>(24) {}

    fun computeKey(code: String): String {
        val normalized = "$CACHE_VERSION|${code.replace("\r\n", "\n").trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun getCacheFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        return File(dir, "$key.png")
    }

    fun getCachedIfCompleted(context: Context, code: String): Bitmap? {
        val key = computeKey(code)
        memoryCache.get(key)?.let { return it }

        val file = getCacheFile(context, key)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                memoryCache.put(key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun executeAndCache(
        context: Context,
        code: String,
        beforeStepCheck: (() -> Unit)? = null
    ): PythonRenderResult = withContext(Dispatchers.Default) {
        val key = computeKey(code)
        getCachedIfCompleted(context, code)?.let { cached ->
            return@withContext PythonRenderResult(bitmap = cached, fromCache = true)
        }

        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val finalFile = File(dir, "$key.png")
        val tempFile = File(dir, "$key.png.tmp.${System.nanoTime()}")

        try {
            ensureActive()
            val scene = PythonInterpreter.execute(code) {
                coroutineContext.ensureActive()
                beforeStepCheck?.invoke()
            }
            ensureActive()
            val bitmap = PythonPlotRenderer.render(scene)
            ensureActive()

            FileOutputStream(tempFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("Failed to encode plot bitmap")
                }
                out.flush()
            }
            ensureActive()

            if (finalFile.exists()) {
                finalFile.delete()
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            memoryCache.put(key, bitmap)
            PythonRenderResult(bitmap = bitmap, fromCache = false, stdout = scene.stdoutLines)
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    fun clearMemoryCache() {
        memoryCache.evictAll()
    }
}
