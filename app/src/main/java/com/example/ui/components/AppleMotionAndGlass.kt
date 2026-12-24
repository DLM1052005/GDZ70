package com.example.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.LocalLiquidGlassEnabled
import kotlin.math.abs

/**
 * Хранит экранную (window) координату последнего нажатия пользователя,
 * чтобы любое модальное окно или меню формировалось «водяной каплей» прямо из нажатой кнопки.
 */
object DropletOriginTracker {
    @Volatile
    var lastTapWindowOffset: Offset? = null
        private set

    @Volatile
    var lastTapEpochMs: Long = 0L
        private set

    fun recordTapInWindow(offset: Offset) {
        lastTapWindowOffset = offset
        lastTapEpochMs = System.currentTimeMillis()
    }

    fun consumeFreshOriginOrNull(maxAgeMs: Long = 1600L): Offset? {
        val off = lastTapWindowOffset ?: return null
        val age = System.currentTimeMillis() - lastTapEpochMs
        return if (age in 0L..maxAgeMs) {
            lastTapWindowOffset = null
            off
        } else {
            null
        }
    }

    fun peekFreshOriginOrNull(maxAgeMs: Long = 1600L): Offset? {
        val off = lastTapWindowOffset ?: return null
        val age = System.currentTimeMillis() - lastTapEpochMs
        return if (age in 0L..maxAgeMs) off else null
    }

    fun clearForTest() {
        lastTapWindowOffset = null
        lastTapEpochMs = 0L
    }
}

/**
 * Неперехватывающий наблюдатель нажатий для фиксации координат нажатой кнопки в окне.
 */
fun Modifier.trackDropletOriginWindow(): Modifier = composed {
    val rootWindowOriginRef = remember { java.util.concurrent.atomic.AtomicReference(Offset.Zero) }
    this
        .onGloballyPositioned { coords ->
            rootWindowOriginRef.set(coords.positionInWindow())
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial
                )
                DropletOriginTracker.recordTapInWindow(rootWindowOriginRef.get() + down.position)
                do {
                    val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                } while (ev.changes.any { it.pressed })
            }
        }
}

/**
 * Максимально лёгкий переход без одновременного рендера тяжёлого сдвига двух экранов.
 */
fun <S> appleDirectionalTransitionSpec(
    @Suppress("UNUSED_PARAMETER") indexOf: (S) -> Int
): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
    fadeIn(tween(durationMillis = 75)) togetherWith fadeOut(tween(durationMillis = 45))
}

fun <S> applePushPopTransitionSpec(
    @Suppress("UNUSED_PARAMETER") depthOf: (S) -> Int
): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
    fadeIn(tween(durationMillis = 85)) togetherWith fadeOut(tween(durationMillis = 55))
}

/**
 * Диалог в эстетике iOS 26 Liquid Glass:
 * если был клик по кнопке, окно «вытягивается» в виде водяной капли прямо из её координат
 * и упруго раскрывается в карточку с преломляющей кромкой.
 */
@Composable
fun LiquidGlassDialogSurface(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 520.dp,
    accentGlow: Color = CyanGlow,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val surfaceColor = MaterialTheme.colorScheme.surface

    val originInWindow = remember { DropletOriginTracker.consumeFreshOriginOrNull() }
    var dialogCenterInWindow by remember { mutableStateOf<Offset?>(null) }
    val morphT = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        morphT.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 600f
            )
        )
    }

    val shape = remember { RoundedCornerShape(26.dp) }
    val bgBrush = remember(isLiquidGlass, surfaceColor) {
        if (isLiquidGlass) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xF0182640),
                    Color(0xF20E182B),
                    Color(0xF609101E)
                )
            )
        } else {
            Brush.linearGradient(listOf(surfaceColor, surfaceColor))
        }
    }
    val borderBrush = remember(accentGlow) {
        Brush.verticalGradient(
            colors = listOf(
                accentGlow.copy(alpha = 0.80f),
                Color(0x56FFFFFF),
                IndigoAura.copy(alpha = 0.35f)
            )
        )
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .trackDropletOriginWindow()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            // Separate scrim layer animated via graphicsLayer so the dialog body never recomposes during open
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = morphT.value.coerceIn(0f, 1f) }
                    .background(Color(0x99040814))
                    .pointerInput(onDismissRequest) {
                        detectTapGestures { onDismissRequest() }
                    }
            )
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth)
                    .onGloballyPositioned { coords ->
                        if (dialogCenterInWindow == null) {
                            val winPos = coords.positionInWindow()
                            dialogCenterInWindow = Offset(
                                x = winPos.x + coords.size.width / 2f,
                                y = winPos.y + coords.size.height / 2f
                            )
                        }
                    }
                    .graphicsLayer {
                        val t = morphT.value.coerceIn(0f, 1.15f)
                        val clampedT = t.coerceIn(0f, 1f)
                        val center = dialogCenterInWindow
                        if (originInWindow != null && center != null) {
                            val delta = originInWindow - center
                            val inv = 1f - t
                            translationX = delta.x * inv
                            translationY = delta.y * inv

                            val stretch = (1f - clampedT) * (if (abs(delta.y) >= abs(delta.x)) -0.10f else 0.10f)
                            val baseScale = 0.25f + 0.75f * t
                            scaleX = (baseScale + stretch).coerceAtLeast(0.18f)
                            scaleY = (baseScale - stretch).coerceAtLeast(0.18f)
                            alpha = (0.45f + 0.55f * clampedT).coerceIn(0f, 1f)
                        } else {
                            transformOrigin = TransformOrigin(0.5f, 0.38f)
                            val baseScale = 0.88f + 0.12f * t
                            scaleX = baseScale
                            scaleY = baseScale
                            translationY = -16f * (1f - clampedT)
                            alpha = (0.78f + 0.22f * clampedT).coerceIn(0f, 1f)
                        }
                    }
                    .clip(shape)
                    .background(bgBrush, shape)
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) {
                            onDrawBehind { }
                        } else {
                            val glowCenter = Offset(w * 0.85f, 0f)
                            val glowRadius = (w * 0.65f).coerceAtLeast(1f)
                            val glowRadial = Brush.radialGradient(
                                colors = listOf(
                                    accentGlow.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = glowCenter,
                                radius = glowRadius
                            )
                            onDrawBehind {
                                drawCircle(
                                    brush = glowRadial,
                                    radius = glowRadius,
                                    center = glowCenter
                                )
                            }
                        }
                    }
                    .border(1.1.dp, borderBrush, shape)
                    .padding(contentPadding)
                    .pointerInput(Unit) {
                        detectTapGestures { /* consume backdrop taps inside dialog */ }
                    },
                content = content
            )
        }
    }
}

/**
 * Меню действий в стиле iOS 26 Liquid Glass, формирующееся каплей от кнопки вызова.
 */
@Composable
fun LiquidGlassMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 6.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val dropT = remember { Animatable(0f) }
    var originPivotX by remember { mutableStateOf(0.18f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            val tapOff = DropletOriginTracker.consumeFreshOriginOrNull()
            originPivotX = if (tapOff != null && tapOff.x > 650f) 0.84f else 0.16f
            dropT.snapTo(0f)
            dropT.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = 580f
                )
            )
        }
    }

    val topSheenBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0x6EFFFFFF),
                Color.Transparent
            )
        )
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        modifier = modifier.widthIn(min = 190.dp, max = 300.dp),
        shape = RoundedCornerShape(22.dp),
        containerColor = Color(0xF00D172B),
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color(0x6EFFFFFF))
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                val t = dropT.value.coerceIn(0f, 1.15f)
                val clampedT = t.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(originPivotX, 0f)
                scaleX = (0.24f + 0.76f * t).coerceAtLeast(0.20f)
                scaleY = (0.20f + 0.80f * t).coerceAtLeast(0.18f)
                translationY = -14f * (1f - clampedT)
                alpha = (0.55f + 0.45f * clampedT).coerceIn(0f, 1f)
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(topSheenBrush)
            )
            content()
        }
    }
}
