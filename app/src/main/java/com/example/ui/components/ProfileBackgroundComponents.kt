package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.BackgroundPlacementCrops
import com.example.data.model.BackgroundPlacementSlot
import com.example.data.model.ProfileBackgroundItem
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedBackgroundMedia(
    val mimeType: String,
    val base64: String,
    val isAnimated: Boolean,
    val widthPx: Int,
    val heightPx: Int
)

object ProfileBackgroundMediaHelper {
    private const val MAX_GIF_BYTES = 4 * 1024 * 1024 // 4 MB raw limit for GIF/animated WebP
    private const val MAX_STATIC_DIM_PX = 1440

    private val rawBytesCache = object : LruCache<String, ByteArray>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1024)
    }

    fun getOrDecodeBytes(base64: String): ByteArray? {
        if (base64.isBlank()) return null
        val key = "${base64.length}:${base64.hashCode()}"
        rawBytesCache.get(key)?.let { return it }
        return try {
            val decoded = Base64.decode(base64, Base64.DEFAULT)
            if (decoded.isEmpty()) null else {
                rawBytesCache.put(key, decoded)
                decoded
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun isGifHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 6) return false
        val h = String(bytes, 0, 6, Charsets.US_ASCII)
        return h == "GIF87a" || h == "GIF89a"
    }

    private fun isAnimatedWebpHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 24) return false
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val webp = String(bytes, 8, 4, Charsets.US_ASCII)
        if (riff != "RIFF" || webp != "WEBP") return false
        val chunk = String(bytes, 12, 4, Charsets.US_ASCII)
        if (chunk != "VP8X") return false
        val flags = bytes[20].toInt() and 0xFF
        return (flags and 0x02) != 0
    }

    fun encodeBackgroundMediaFromUri(context: Context, uri: Uri): Result<EncodedBackgroundMedia> {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Не удалось открыть выбранный файл"))
            if (rawBytes.isEmpty()) {
                return Result.failure(IllegalStateException("Выбранный файл пуст"))
            }

            val detectedMime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val isGif = isGifHeader(rawBytes) || detectedMime.contains("gif")
            val isAnimatedWebp = isAnimatedWebpHeader(rawBytes)

            if (isGif || isAnimatedWebp) {
                if (rawBytes.size > MAX_GIF_BYTES) {
                    return Result.failure(IllegalStateException("Анимация слишком тяжёлая (макс. 4 МБ)"))
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                val finalMime = if (isGif) "image/gif" else "image/webp"
                val b64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                return Result.success(
                    EncodedBackgroundMedia(
                        mimeType = finalMime,
                        base64 = b64,
                        isAnimated = true,
                        widthPx = bounds.outWidth.coerceAtLeast(1),
                        heightPx = bounds.outHeight.coerceAtLeast(1)
                    )
                )
            }

            // Static image: downsample safely and scale preserving aspect ratio
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                while (bounds.outWidth / sampleSize > MAX_STATIC_DIM_PX * 2 ||
                    bounds.outHeight / sampleSize > MAX_STATIC_DIM_PX * 2
                ) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return Result.failure(IllegalStateException("Не удалось декодировать изображение"))

            val maxEdge = max(decoded.width, decoded.height).coerceAtLeast(1)
            val scaled = if (maxEdge > MAX_STATIC_DIM_PX) {
                val ratio = MAX_STATIC_DIM_PX.toFloat() / maxEdge.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, baos)
            val outBytes = baos.toByteArray()
            val finalW = scaled.width
            val finalH = scaled.height
            if (scaled !== decoded) decoded.recycle()
            Result.success(
                EncodedBackgroundMedia(
                    mimeType = "image/jpeg",
                    base64 = Base64.encodeToString(outBytes, Base64.NO_WRAP),
                    isAnimated = false,
                    widthPx = finalW,
                    heightPx = finalH
                )
            )
        } catch (t: Throwable) {
            Result.failure(Exception("Ошибка обработки изображения: ${t.localizedMessage ?: "неизвестно"}", t))
        }
    }
}

@Composable
fun CroppedProfileBackgroundLayer(
    background: ProfileBackgroundItem?,
    cropSpec: BackgroundCropSpec,
    modifier: Modifier = Modifier,
    scrimAlpha: Float = 0.50f
) {
    if (background == null || background.mediaBase64.isBlank()) return
    val isAnimated = background.isAnimatedMedia() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val safeSpec = cropSpec.clamped()

        if (isAnimated) {
            val animDrawable by produceState<Drawable?>(
                initialValue = null,
                key1 = background.id,
                key2 = background.mediaBase64
            ) {
                value = withContext(Dispatchers.Default) {
                    try {
                        val bytes = ProfileBackgroundMediaHelper.getOrDecodeBytes(background.mediaBase64)
                            ?: return@withContext null
                        val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                        ImageDecoder.decodeDrawable(source)
                    } catch (_: Throwable) {
                        null
                    }
                }
            }

            val drawable = animDrawable
            if (drawable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val imgW = drawable.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: boxW.coerceAtLeast(1f)
                val imgH = drawable.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: boxH.coerceAtLeast(1f)
                val layout = BackgroundCropSpec.computeCoverLayout(boxW, boxH, imgW, imgH, safeSpec)

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.MATRIX
                            setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.start()
                        }
                    },
                    update = { iv ->
                        if (iv.drawable !== drawable) {
                            iv.setImageDrawable(drawable)
                            (drawable as? AnimatedImageDrawable)?.start()
                        } else if (drawable is AnimatedImageDrawable && !drawable.isRunning) {
                            drawable.start()
                        }
                        val matrix = Matrix().apply {
                            postScale(layout.drawWidth / imgW, layout.drawHeight / imgH)
                            val dx = (boxW - layout.drawWidth) / 2f + layout.offsetX
                            val dy = (boxH - layout.drawHeight) / 2f + layout.offsetY
                            postTranslate(dx, dy)
                        }
                        iv.imageMatrix = matrix
                    }
                )
            } else {
                StaticBitmapCoverCanvas(
                    mediaBase64 = background.mediaBase64,
                    cropSpec = safeSpec,
                    boxW = boxW,
                    boxH = boxH
                )
            }
        } else {
            StaticBitmapCoverCanvas(
                mediaBase64 = background.mediaBase64,
                cropSpec = safeSpec,
                boxW = boxW,
                boxH = boxH
            )
        }

        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = (scrimAlpha * 0.88f).coerceIn(0f, 0.92f)),
                                Color.Black.copy(alpha = scrimAlpha.coerceIn(0f, 0.92f)),
                                Color.Black.copy(alpha = (scrimAlpha * 1.15f).coerceIn(0f, 0.94f))
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun StaticBitmapCoverCanvas(
    mediaBase64: String,
    cropSpec: BackgroundCropSpec,
    boxW: Float,
    boxH: Float
) {
    val bmp = rememberCachedBase64Bitmap(base64 = mediaBase64, maxDimPx = 1080) ?: return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val imgW = bmp.width.toFloat().coerceAtLeast(1f)
        val imgH = bmp.height.toFloat().coerceAtLeast(1f)
        val layout = BackgroundCropSpec.computeCoverLayout(w, h, imgW, imgH, cropSpec)
        val dx = ((w - layout.drawWidth) / 2f + layout.offsetX).roundToInt()
        val dy = ((h - layout.drawHeight) / 2f + layout.offsetY).roundToInt()
        drawImage(
            image = bmp,
            dstOffset = IntOffset(dx, dy),
            dstSize = IntSize(
                width = layout.drawWidth.roundToInt().coerceAtLeast(1),
                height = layout.drawHeight.roundToInt().coerceAtLeast(1)
            )
        )
    }
}

@Composable
fun BackgroundCropEditorDialog(
    background: ProfileBackgroundItem,
    initialCrops: BackgroundPlacementCrops,
    onSave: (BackgroundPlacementCrops) -> Unit,
    onDismiss: () -> Unit
) {
    var crops by remember(background.id, initialCrops) { mutableStateOf(initialCrops) }
    var selectedSlot by remember { mutableStateOf(BackgroundPlacementSlot.SETTINGS_CARD) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    val currentSpec = crops.specFor(selectedSlot)

    // Measure intrinsic size safely for accurate drag sensitivity
    val staticBmp = rememberCachedBase64Bitmap(base64 = background.mediaBase64, maxDimPx = 720)
    val imgRatio = remember(background.id, staticBmp) {
        if (staticBmp != null && staticBmp.height > 0) {
            staticBmp.width.toFloat() / staticBmp.height.toFloat()
        } else {
            16f / 9f
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .border(1.dp, CyanGlow.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Crop, contentDescription = null, tint = CyanGlow)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Настройка кусочков фона",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = background.title,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            crops = crops.withUpdated(selectedSlot, BackgroundCropSpec())
                        },
                        modifier = Modifier.testTag("bg_crop_reset_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Сброс", fontSize = 12.sp)
                    }
                }

                // Slot selector row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackgroundPlacementSlot.entries.forEach { slot ->
                        val active = slot == selectedSlot
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) IndigoAura.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (active) CyanGlow else Color.White.copy(alpha = 0.14f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedSlot = slot }
                                .testTag("bg_crop_slot_${slot.name.lowercase()}")
                        ) {
                            Text(
                                text = slot.title,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) CyanGlow else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "${selectedSlot.description} • перетаскивайте фон пальцем и двигайте масштаб",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Interactive aspect-ratio preview box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(selectedSlot.previewAspectRatio)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0E1324))
                        .border(1.5.dp, CyanGlow.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .onSizeChanged { previewBoxSize = it }
                        .pointerInput(selectedSlot, currentSpec.zoom, imgRatio) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val bw = previewBoxSize.width.toFloat().coerceAtLeast(1f)
                                val bh = previewBoxSize.height.toFloat().coerceAtLeast(1f)
                                val imgH = 1000f
                                val imgW = (imgH * imgRatio).coerceAtLeast(1f)
                                val prevLayout = BackgroundCropSpec.computeCoverLayout(
                                    boxWidth = bw,
                                    boxHeight = bh,
                                    imageWidth = imgW,
                                    imageHeight = imgH,
                                    spec = currentSpec
                                )
                                val maxShiftX = max(1f, (prevLayout.drawWidth - bw) / 2f)
                                val maxShiftY = max(1f, (prevLayout.drawHeight - bh) / 2f)
                                val dCx = if (prevLayout.drawWidth > bw + 1f) {
                                    -dragAmount.x / (2f * maxShiftX)
                                } else 0f
                                val dCy = if (prevLayout.drawHeight > bh + 1f) {
                                    -dragAmount.y / (2f * maxShiftY)
                                } else 0f
                                val updatedSpec = currentSpec.copy(
                                    centerX = (currentSpec.centerX + dCx).coerceIn(0f, 1f),
                                    centerY = (currentSpec.centerY + dCy).coerceIn(0f, 1f)
                                ).clamped()
                                crops = crops.withUpdated(selectedSlot, updatedSpec)
                            }
                        }
                        .testTag("bg_crop_preview_box"),
                    contentAlignment = Alignment.Center
                ) {
                    CroppedProfileBackgroundLayer(
                        background = background,
                        cropSpec = currentSpec,
                        modifier = Modifier.fillMaxSize(),
                        scrimAlpha = 0.42f
                    )
                    Text(
                        text = when (selectedSlot) {
                            BackgroundPlacementSlot.SETTINGS_CARD -> "Карточка профиля • Имя Фамилия"
                            BackgroundPlacementSlot.GREETING_BANNER -> "Привет, Имя 👋"
                            BackgroundPlacementSlot.CHAT_HEADER -> "Имя • был(а) в 14:20 МСК"
                            BackgroundPlacementSlot.CHAT_PROFILE -> "Профиль собеседника в чате"
                        },
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Zoom slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Масштаб", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${"%.2f".format(currentSpec.zoom)}x",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = GoldCoin
                        )
                    }
                    Slider(
                        value = currentSpec.zoom,
                        onValueChange = { nextZoom ->
                            crops = crops.withUpdated(selectedSlot, currentSpec.copy(zoom = nextZoom))
                        },
                        valueRange = 1f..4f,
                        colors = SliderDefaults.colors(
                            thumbColor = CyanGlow,
                            activeTrackColor = CyanGlow
                        ),
                        modifier = Modifier.testTag("bg_crop_zoom_slider")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bg_crop_cancel_button")
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = { onSave(crops) },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoAura),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bg_crop_save_button")
                    ) {
                        Text("Сохранить", color = Color.White)
                    }
                }
            }
        }
    }
}
