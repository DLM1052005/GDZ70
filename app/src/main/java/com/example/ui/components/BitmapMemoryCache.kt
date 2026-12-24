package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared bounded LruCache for decoded Base64 ImageBitmaps (avatars & chat thumbnails).
 * Eliminates UI-thread Base64/BitmapFactory decoding lag when switching tabs or scrolling LazyColumns.
 */
object BitmapMemoryCache {
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024 // 24 MiB

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.width * value.height * 4
            return bytes.coerceAtLeast(1024)
        }
    }

    internal fun keyFor(base64: String, maxDimPx: Int): String {
        return "${maxDimPx}:${base64.length}:${base64.hashCode()}"
    }

    fun getCached(base64: String, maxDimPx: Int = 512): ImageBitmap? {
        if (base64.isBlank()) return null
        return cache.get(keyFor(base64, maxDimPx))
    }

    fun decodeAndCacheSync(base64: String, maxDimPx: Int = 512): ImageBitmap? {
        if (base64.isBlank()) return null
        val key = keyFor(base64, maxDimPx)
        cache.get(key)?.let { return it }
        val decoded = decodeSampledImageBitmap(base64, maxDimPx) ?: return null
        cache.put(key, decoded)
        return decoded
    }

    fun clearForTest() {
        cache.evictAll()
    }

    private fun decodeSampledImageBitmap(base64: String, maxDimPx: Int): ImageBitmap? {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            if (maxDimPx > 0 && bytes.size > 16_384) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                var w = bounds.outWidth
                var h = bounds.outHeight
                if (w > 0 && h > 0) {
                    while (w / sampleSize > maxDimPx * 2 || h / sampleSize > maxDimPx * 2) {
                        sampleSize *= 2
                    }
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            } else {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Remembers a cached Base64 ImageBitmap instantly on cache hit, and offloads large uncached
 * Base64 decoding to Dispatchers.Default so scrolling and tab transitions stay jitter-free.
 */
@Composable
fun rememberCachedBase64Bitmap(
    base64: String?,
    maxDimPx: Int = 360
): ImageBitmap? {
    val clean = base64?.takeIf { it.isNotBlank() } ?: return null
    val immediate = remember(clean, maxDimPx) {
        BitmapMemoryCache.getCached(clean, maxDimPx)
            ?: if (clean.length <= 16_000) BitmapMemoryCache.decodeAndCacheSync(clean, maxDimPx) else null
    }
    val asyncState = produceState<ImageBitmap?>(initialValue = immediate, key1 = clean, key2 = maxDimPx) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                BitmapMemoryCache.decodeAndCacheSync(clean, maxDimPx)
            }
        }
    }
    return immediate ?: asyncState.value
}
