package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.LocalLiquidGlassEnabled
import com.example.ui.theme.PinkNova
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Оптимизированная полупрозрачная карточка iOS 26 Liquid Glass:
 * верхний блик запечён в основной фон-градиент, без лишних clip saveLayer на некликабельных карточках.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderWidth: Dp = 1.dp,
    glowAccentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isLiquidGlass = LocalLiquidGlassEnabled.current
    val fallbackCard = MaterialTheme.colorScheme.surfaceVariant
    val fallbackBorder = MaterialTheme.colorScheme.outline

    val pressModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.98f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "liquid_press_scale"
        )
        Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = glowAccentColor ?: CyanGlow)
            ) { onClick() }
    } else {
        Modifier
    }

    val backgroundBrush = remember(isLiquidGlass, fallbackCard) {
        if (isLiquidGlass) {
            Brush.verticalGradient(
                0f to Color(0x47FFFFFF),
                0.35f to Color(0x20D9ECFF),
                1f to Color(0x280D1B30)
            )
        } else {
            Brush.linearGradient(colors = listOf(fallbackCard, fallbackCard))
        }
    }

    val borderBrush = remember(isLiquidGlass, glowAccentColor, fallbackBorder) {
        if (isLiquidGlass) {
            val topBorder = glowAccentColor?.copy(alpha = 0.80f) ?: Color(0x78FFFFFF)
            val midBorder = Color(0x2EFFFFFF)
            val bottomBorder = glowAccentColor?.copy(alpha = 0.25f) ?: Color(0x1CFFFFFF)
            Brush.verticalGradient(listOf(topBorder, midBorder, bottomBorder))
        } else {
            Brush.linearGradient(listOf(fallbackBorder, fallbackBorder))
        }
    }

    val glowOverlayModifier = if (isLiquidGlass && glowAccentColor != null) {
        Modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) {
                onDrawBehind { }
            } else {
                val glowRadius = (w * 0.50f).coerceAtLeast(1f)
                val glowCenter = Offset(w * 0.85f, 0f)
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        glowAccentColor.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                )
                onDrawBehind {
                    drawCircle(brush = glowBrush, radius = glowRadius, center = glowCenter)
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(pressModifier)
            .background(backgroundBrush, shape)
            .then(glowOverlayModifier)
            .border(borderWidth, borderBrush, shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Глубокий тёмный фон с закэшированными объёмными сияниями без покадровой перерисовки GPU.
 */
@Composable
fun AmbientGlowBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBg = MaterialTheme.colorScheme.background
    val glowStrength = 0.18f

    Box(
        modifier = modifier
            .background(baseBg)
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) {
                    onDrawBehind { }
                } else {
                    val c1 = Offset(w * 0.28f, h * 0.18f)
                    val r1 = (w * 0.78f).coerceAtLeast(1f)
                    val b1 = Brush.radialGradient(
                        colors = listOf(CyanGlow.copy(alpha = glowStrength), Color.Transparent),
                        center = c1,
                        radius = r1
                    )

                    val c2 = Offset(w * 0.74f, h * 0.52f)
                    val r2 = (w * 0.85f).coerceAtLeast(1f)
                    val b2 = Brush.radialGradient(
                        colors = listOf(IndigoAura.copy(alpha = glowStrength * 0.85f), Color.Transparent),
                        center = c2,
                        radius = r2
                    )

                    val c3 = Offset(w * 0.45f, h * 0.84f)
                    val r3 = (w * 0.68f).coerceAtLeast(1f)
                    val b3 = Brush.radialGradient(
                        colors = listOf(PinkNova.copy(alpha = glowStrength * 0.55f), Color.Transparent),
                        center = c3,
                        radius = r3
                    )

                    onDrawBehind {
                        drawCircle(brush = b1, radius = r1, center = c1)
                        drawCircle(brush = b2, radius = r2, center = c2)
                        drawCircle(brush = b3, radius = r3, center = c3)
                    }
                }
            }
    ) {
        content()
    }
}

@Immutable
data class LiquidGlassSegment(
    val label: String,
    val testTag: String,
    val accentColor: Color? = null,
    val enabled: Boolean = true,
    val icon: ImageVector? = null
)

/**
 * Сегментный переключатель iOS 26 Liquid Glass:
 * - Нажатие на сегмент переключает его сразу.
 * - Зажатие и перетягивание позволяет бесконечно свободно водить стеклянной капсулой по всей длине;
 *   фактическое переключение происходит только в момент отпускания пальца над нужным сегментом.
 */
@Composable
fun LiquidGlassSegmentedSlider(
    segments: List<LiquidGlassSegment>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    containerCornerRadius: Dp = 24.dp,
    defaultAccentColor: Color = Color(0xFF2997FF)
) {
    if (segments.isEmpty()) return

    val safeSelected = selectedIndex.coerceIn(0, segments.lastIndex)
    val latestSegments by rememberUpdatedState(segments)
    val latestSelected by rememberUpdatedState(safeSelected)
    val latestOnSelect by rememberUpdatedState(onSelectIndex)

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var dragHoveredIdx by remember { mutableIntStateOf(-1) }
    val thumbIndexAnim = remember { Animatable(safeSelected.toFloat()) }
    val dragStretchAnim = remember { Animatable(0f) }

    LaunchedEffect(safeSelected, isDragging) {
        if (!isDragging) {
            thumbIndexAnim.animateTo(
                targetValue = safeSelected.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = 620f
                )
            )
        }
    }

    val trackBgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xC40D1526),
                Color(0xCC09101E)
            )
        )
    }
    val trackBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x68FFFFFF),
                Color(0x1EFFFFFF),
                Color(0x36FFFFFF)
            )
        )
    }

    val visualIndex = if (isDragging && dragHoveredIdx in segments.indices) dragHoveredIdx else safeSelected
    val activeAccent = segments.getOrNull(visualIndex)?.accentColor ?: defaultAccentColor

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = height)
            .height(height)
            .background(trackBgBrush, RoundedCornerShape(containerCornerRadius))
            .border(1.dp, trackBorderBrush, RoundedCornerShape(containerCornerRadius))
            .padding(3.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(segments.size) {
                    val count = segments.size
                    if (count <= 1) return@pointerInput
                    var pointerX = 0f
                    var lastHapticSlot = -1
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            pointerX = offset.x.coerceIn(0f, size.width.toFloat())
                            val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                            val initialPos = ((pointerX / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            val hovered = initialPos.roundToInt().coerceIn(0, count - 1)
                            lastHapticSlot = hovered
                            dragHoveredIdx = hovered
                            scope.launch {
                                thumbIndexAnim.snapTo(initialPos)
                                dragStretchAnim.snapTo(0.05f)
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                            pointerX = change.position.x.coerceIn(0f, size.width.toFloat())
                            val nextPos = ((pointerX / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            val nextStretch = (0.03f + abs(dragAmount) / 28f).coerceIn(0.03f, 0.14f)
                            scope.launch {
                                thumbIndexAnim.snapTo(nextPos)
                                dragStretchAnim.snapTo(nextStretch)
                            }

                            val hovered = nextPos.roundToInt().coerceIn(0, count - 1)
                            if (hovered != lastHapticSlot) {
                                lastHapticSlot = hovered
                                dragHoveredIdx = hovered
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val currentSegs = latestSegments
                            val nearest = thumbIndexAnim.value.roundToInt().coerceIn(0, currentSegs.lastIndex)
                            val target = if (currentSegs[nearest].enabled) nearest else latestSelected
                            isDragging = false
                            dragHoveredIdx = -1
                            if (target != latestSelected && currentSegs[target].enabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestOnSelect(target)
                            }
                            scope.launch {
                                launch {
                                    dragStretchAnim.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f)
                                    )
                                }
                                thumbIndexAnim.animateTo(
                                    targetValue = target.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.74f,
                                        stiffness = 620f
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            val fallback = latestSelected
                            isDragging = false
                            dragHoveredIdx = -1
                            scope.launch {
                                launch {
                                    dragStretchAnim.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f)
                                    )
                                }
                                thumbIndexAnim.animateTo(
                                    targetValue = fallback.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.74f,
                                        stiffness = 620f
                                    )
                                )
                            }
                        }
                    )
                }
        ) {
            val count = segments.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(density) { slotWidth.toPx() }
            val thumbCorner = (containerCornerRadius - 3.dp).coerceAtLeast(14.dp)

            val thumbBgBrush = remember(activeAccent) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x4CFFFFFF),
                        activeAccent.copy(alpha = 0.28f),
                        Color(0x24FFFFFF)
                    )
                )
            }
            val thumbBorderBrush = remember(activeAccent) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xAEFFFFFF),
                        activeAccent.copy(alpha = 0.55f),
                        Color(0x48FFFFFF)
                    )
                )
            }

            // Floating translucent glass thumb on GPU layer
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val s = dragStretchAnim.value
                        translationX = thumbIndexAnim.value * slotWidthPx
                        scaleX = 1f + s
                        scaleY = 1f - (s * 0.40f)
                    }
                    .background(thumbBgBrush, RoundedCornerShape(thumbCorner))
                    .border(1.dp, thumbBorderBrush, RoundedCornerShape(thumbCorner))
            )

            // Segment labels row
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segments.forEachIndexed { index, segment ->
                    val isSelected = index == visualIndex
                    val itemAccent = segment.accentColor ?: defaultAccentColor
                    val tint by animateColorAsState(
                        targetValue = when {
                            !segment.enabled -> Color(0x6694A3B8)
                            isSelected -> itemAccent
                            else -> Color(0xFFEAF2FF)
                        },
                        animationSpec = tween(140),
                        label = "segment_tint_$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(thumbCorner))
                            .clickable(
                                enabled = segment.enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (index != safeSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectIndex(index)
                                }
                            }
                            .testTag(segment.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            if (segment.icon != null) {
                                Icon(
                                    imageVector = segment.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = segment.label,
                                color = tint,
                                fontSize = 12.sp,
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
