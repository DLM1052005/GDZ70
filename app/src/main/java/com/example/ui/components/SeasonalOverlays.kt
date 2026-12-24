package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 10 distinct color gradients progressing smoothly from bright yellow to rich autumn orange.
 */
internal val AUTUMN_LEAF_GRADIENTS: List<Pair<Color, Color>> = listOf(
    Color(0xFFFEF08A) to Color(0xFFFDE047), // 1. Pale Lemon Yellow -> Bright Yellow
    Color(0xFFFDE047) to Color(0xFFFACC15), // 2. Bright Yellow -> Sun Yellow
    Color(0xFFFACC15) to Color(0xFFEAB308), // 3. Sun Yellow -> Warm Gold
    Color(0xFFFDE047) to Color(0xFFF59E0B), // 4. Bright Yellow -> Golden Amber
    Color(0xFFFACC15) to Color(0xFFFB923C), // 5. Sun Yellow -> Light Tangerine
    Color(0xFFF59E0B) to Color(0xFFFB923C), // 6. Amber -> Tangerine
    Color(0xFFF59E0B) to Color(0xFFF97316), // 7. Amber -> Classic Orange
    Color(0xFFFB923C) to Color(0xFFF97316), // 8. Tangerine -> Vibrant Orange
    Color(0xFFF97316) to Color(0xFFEA580C), // 9. Vibrant Orange -> Deep Autumn Orange
    Color(0xFFFB923C) to Color(0xFFC2410C)  // 10. Warm Orange -> Burnt Maple Orange
)

private data class FallingSeasonalParticle(
    val xFraction: Float,
    val initialYFraction: Float,
    val sizeDp: Float,
    val speedFractionPerSec: Float,
    val swayAmplitudeDp: Float,
    val swayFrequencyHz: Float,
    val swayPhaseRad: Float,
    val initialAngleRad: Float,
    val rotationSpeedRadPerSec: Float,
    val alpha: Float,
    val variantIndex: Int
)

private const val UNIT_RADIUS = 1f

@Composable
private fun rememberFrameElapsedNanosState(): LongState {
    val elapsedState = remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (startNanos == 0L) {
                    startNanos = frameTimeNanos
                }
                elapsedState.longValue = frameTimeNanos - startNanos
            }
        }
    }
    return elapsedState
}

/**
 * Full-screen non-interactive Halloween overlay with zero per-frame Path/Brush allocations.
 */
@Composable
fun HalloweenPumpkinsOverlay(
    modifier: Modifier = Modifier,
    pumpkinCount: Int = 24
) {
    val particles = remember(pumpkinCount) {
        val rng = Random(20261031)
        List(pumpkinCount) { index ->
            FallingSeasonalParticle(
                xFraction = rng.nextFloat(),
                initialYFraction = rng.nextFloat(),
                sizeDp = 11f + rng.nextFloat() * 8f,
                speedFractionPerSec = 0.040f + rng.nextFloat() * 0.045f,
                swayAmplitudeDp = 8f + rng.nextFloat() * 14f,
                swayFrequencyHz = 0.22f + rng.nextFloat() * 0.34f,
                swayPhaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                initialAngleRad = (rng.nextFloat() - 0.5f) * 0.45f,
                rotationSpeedRadPerSec = (rng.nextFloat() - 0.5f) * 0.55f,
                alpha = 0.26f + rng.nextFloat() * 0.22f,
                variantIndex = index % 3
            )
        }
    }

    // Pre-build unit geometry and brushes once!
    val unitStemPath = remember {
        Path().apply {
            val bodyH = 0.94f
            moveTo(-0.14f, -bodyH * 0.85f)
            quadraticTo(-0.08f, -bodyH * 1.32f, 0.14f, -bodyH * 1.38f)
            lineTo(0.24f, -bodyH * 1.24f)
            quadraticTo(0.10f, -bodyH * 1.05f, 0.14f, -bodyH * 0.85f)
            close()
        }
    }
    val unitFacesPath = remember {
        Path().apply {
            val bodyW = 1.18f
            val bodyH = 0.94f
            val eyeOffsetX = bodyW * 0.36f
            val eyeY = -bodyH * 0.16f
            val eyeSize = 0.22f
            for (dir in floatArrayOf(-1f, 1f)) {
                val ex = dir * eyeOffsetX
                moveTo(ex, eyeY - eyeSize * 0.75f)
                lineTo(ex + eyeSize * 0.65f, eyeY + eyeSize * 0.55f)
                lineTo(ex - eyeSize * 0.65f, eyeY + eyeSize * 0.55f)
                close()
            }
            val smileY = bodyH * 0.24f
            moveTo(-bodyW * 0.46f, smileY)
            lineTo(-bodyW * 0.24f, smileY + bodyH * 0.28f)
            lineTo(-bodyW * 0.08f, smileY + bodyH * 0.14f)
            lineTo(bodyW * 0.08f, smileY + bodyH * 0.28f)
            lineTo(bodyW * 0.24f, smileY + bodyH * 0.14f)
            lineTo(bodyW * 0.46f, smileY)
            quadraticTo(0f, smileY + bodyH * 0.46f, -bodyW * 0.46f, smileY)
            close()
        }
    }
    val unitBrushes = remember {
        listOf(
            Brush.verticalGradient(listOf(Color(0xFFFB923C), Color(0xFFEA580C)), startY = -0.94f, endY = 0.94f),
            Brush.verticalGradient(listOf(Color(0xFFF97316), Color(0xFFC2410C)), startY = -0.94f, endY = 0.94f),
            Brush.verticalGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C)), startY = -0.94f, endY = 0.94f)
        )
    }
    val ribStroke = remember { Stroke(width = 0.09f) }

    val elapsedNanosState = rememberFrameElapsedNanosState()
    val density = LocalDensity.current.density

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("halloween_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = (elapsedNanosState.longValue.toDouble() / 1_000_000_000.0).toFloat()
        val pad = 22f * density
        val spanH = h + pad * 2f

        for (i in particles.indices) {
            val p = particles[i]
            val rPx = p.sizeDp * density
            val swayPx = (p.swayAmplitudeDp * density) *
                sin(t * p.swayFrequencyHz * (2f * PI.toFloat()) + p.swayPhaseRad)
            val cx = ((p.xFraction * w + swayPx) % w + w) % w
            val yProgress = (p.initialYFraction + t * p.speedFractionPerSec) % 1f
            val cy = -pad + yProgress * spanH
            val angleDeg = ((p.initialAngleRad + sin(t * 0.9f + p.swayPhaseRad) * 0.18f + t * p.rotationSpeedRadPerSec * 0.25f) * 180f / PI.toFloat())

            val a = p.alpha
            val brush = unitBrushes[p.variantIndex % unitBrushes.size]
            withTransform({
                translate(left = cx, top = cy)
                rotate(degrees = angleDeg, pivot = Offset.Zero)
                scale(scaleX = rPx, scaleY = rPx, pivot = Offset.Zero)
            }) {
                drawPath(unitStemPath, Color(0xFF4ADE80), alpha = a * 0.85f)
                drawOval(
                    brush = brush,
                    topLeft = Offset(-1.18f, -0.94f),
                    size = Size(2.36f, 1.88f),
                    alpha = a
                )
                drawOval(
                    color = Color(0xFF7C2D12),
                    topLeft = Offset(-1.18f * 0.56f, -0.94f * 0.96f),
                    size = Size(2.36f * 0.56f, 1.88f * 0.96f),
                    alpha = a * 0.45f,
                    style = ribStroke
                )
                drawPath(unitFacesPath, Color(0xFFFEF08A), alpha = (a * 1.2f).coerceAtMost(0.65f))
            }
        }
    }
}

/**
 * Full-screen non-interactive Autumn overlay using cached unit leaf Paths and gradient Brushes.
 */
@Composable
fun AutumnLeavesOverlay(
    modifier: Modifier = Modifier,
    leafCount: Int = 34
) {
    val particles = remember(leafCount) {
        val rng = Random(20261015)
        List(leafCount) { index ->
            FallingSeasonalParticle(
                xFraction = rng.nextFloat(),
                initialYFraction = rng.nextFloat(),
                sizeDp = 7.5f + rng.nextFloat() * 6.5f,
                speedFractionPerSec = 0.040f + rng.nextFloat() * 0.048f,
                swayAmplitudeDp = 12f + rng.nextFloat() * 18f,
                swayFrequencyHz = 0.28f + rng.nextFloat() * 0.36f,
                swayPhaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                initialAngleRad = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeedRadPerSec = (rng.nextFloat() - 0.5f) * 1.15f,
                alpha = 0.28f + rng.nextFloat() * 0.24f,
                variantIndex = index % AUTUMN_LEAF_GRADIENTS.size
            )
        }
    }
    val maplePath = remember {
        Path().apply {
            moveTo(0f, -1.05f)
            lineTo(0.28f, -0.55f)
            lineTo(0.92f, -0.35f)
            lineTo(0.52f, 0.12f)
            lineTo(0.72f, 0.52f)
            lineTo(0.16f, 0.42f)
            lineTo(0f, 0.85f)
            lineTo(-0.16f, 0.42f)
            lineTo(-0.72f, 0.52f)
            lineTo(-0.52f, 0.12f)
            lineTo(-0.92f, -0.35f)
            lineTo(-0.28f, -0.55f)
            close()
        }
    }
    val birchPath = remember {
        Path().apply {
            moveTo(0f, -1f)
            quadraticTo(0.95f, -0.15f, 0f, 0.90f)
            quadraticTo(-0.95f, -0.15f, 0f, -1f)
            close()
        }
    }
    val cachedBrushes = remember {
        AUTUMN_LEAF_GRADIENTS.map { (startC, endC) ->
            Brush.linearGradient(
                colors = listOf(startC, endC),
                start = Offset(-1f, -1f),
                end = Offset(1f, 1f)
            )
        }
    }

    val elapsedNanosState = rememberFrameElapsedNanosState()
    val density = LocalDensity.current.density

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("autumn_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = (elapsedNanosState.longValue.toDouble() / 1_000_000_000.0).toFloat()
        val pad = 18f * density
        val spanH = h + pad * 2f

        for (idx in particles.indices) {
            val p = particles[idx]
            val rPx = p.sizeDp * density
            val swayPx = (p.swayAmplitudeDp * density) *
                sin(t * p.swayFrequencyHz * (2f * PI.toFloat()) + p.swayPhaseRad)
            val cx = ((p.xFraction * w + swayPx) % w + w) % w
            val yProgress = (p.initialYFraction + t * p.speedFractionPerSec) % 1f
            val cy = -pad + yProgress * spanH
            val angleDeg = ((p.initialAngleRad + t * p.rotationSpeedRadPerSec) * 180f / PI.toFloat())
            val gradIdx = p.variantIndex % cachedBrushes.size
            val endColor = AUTUMN_LEAF_GRADIENTS[gradIdx].second
            val leafPath = if (idx % 2 == 0) maplePath else birchPath

            withTransform({
                translate(left = cx, top = cy)
                rotate(degrees = angleDeg, pivot = Offset.Zero)
                scale(scaleX = rPx, scaleY = rPx, pivot = Offset.Zero)
            }) {
                drawPath(path = leafPath, brush = cachedBrushes[gradIdx], alpha = p.alpha)
                drawLine(
                    color = endColor,
                    start = Offset(0f, -0.72f),
                    end = Offset(0f, 1.08f),
                    strokeWidth = 0.10f,
                    alpha = (p.alpha * 1.15f).coerceAtMost(0.60f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private val WAVE_HEIGHT_FRACS = floatArrayOf(0.78f, 0.56f, 0.36f)
private val WAVE_AMP_DPS = floatArrayOf(10f, 8f, 6.5f)
private val WAVE_CYCLES = floatArrayOf(1.6f, 2.1f, 2.6f)
private val WAVE_SPEEDS = floatArrayOf(1.15f, -1.55f, 2.05f)
private val WAVE_SURGE_FREQS = floatArrayOf(0.55f, 0.75f, 0.95f)
private val WAVE_ALPHAS = floatArrayOf(0.18f, 0.23f, 0.28f)
private val WAVE_PALETTES = listOf(
    Color(0xFF7DD3FC) to Color(0xFF0284C7),
    Color(0xFF38BDF8) to Color(0xFF0369A1),
    Color(0xFF67E8F9) to Color(0xFF0EA5E9)
)

/**
 * Bottom-edge non-interactive Summer overlay using drawWithCache and reused scratch Paths.
 */
@Composable
fun SummerWavesOverlay(
    modifier: Modifier = Modifier
) {
    val elapsedNanosState = rememberFrameElapsedNanosState()

    androidx.compose.foundation.layout.Spacer(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("summer_overlay")
            .drawWithCache {
                val w = size.width
                val h = size.height
                val maxBandH = 104.dp.toPx().coerceAtMost(h * 0.24f)
                val crestStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                val stepPx = 16f
                val wavePath = Path()
                val crestPath = Path()
                val ampPxList = FloatArray(3) { WAVE_AMP_DPS[it].dp.toPx() }
                val surgeAmpPx = 8.dp.toPx()
                val layerBrushes = List(3) { idx ->
                    val topY = (h - maxBandH * WAVE_HEIGHT_FRACS[idx] - ampPxList[idx] - surgeAmpPx).coerceAtLeast(0f)
                    val (c1, c2) = WAVE_PALETTES[idx]
                    val a = WAVE_ALPHAS[idx]
                    Brush.verticalGradient(
                        colors = listOf(c1.copy(alpha = a), c2.copy(alpha = a * 1.25f)),
                        startY = topY,
                        endY = h
                    )
                }

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind
                    val t = (elapsedNanosState.longValue.toDouble() / 1_000_000_000.0).toFloat()

                    for (layer in 0 until 3) {
                        val heightFrac = WAVE_HEIGHT_FRACS[layer]
                        val ampPx = ampPxList[layer]
                        val cycles = WAVE_CYCLES[layer]
                        val tideSurge = sin(t * WAVE_SURGE_FREQS[layer] + layer * 1.2f) * surgeAmpPx
                        val baseY = h - maxBandH * heightFrac + tideSurge
                        val phase = t * WAVE_SPEEDS[layer] + layer * 2.1f
                        val k = (2f * PI.toFloat() * cycles) / w

                        wavePath.reset()
                        crestPath.reset()
                        var x = 0f
                        var first = true
                        while (x <= w + stepPx) {
                            val clampedX = x.coerceAtMost(w)
                            val y = baseY +
                                sin(clampedX * k + phase) * ampPx +
                                cos(clampedX * k * 1.7f - phase * 0.7f) * (ampPx * 0.35f)
                            if (first) {
                                wavePath.moveTo(clampedX, y)
                                crestPath.moveTo(clampedX, y)
                                first = false
                            } else {
                                wavePath.lineTo(clampedX, y)
                                crestPath.lineTo(clampedX, y)
                            }
                            if (clampedX >= w) break
                            x += stepPx
                        }
                        wavePath.lineTo(w, h)
                        wavePath.lineTo(0f, h)
                        wavePath.close()

                        drawPath(path = wavePath, brush = layerBrushes[layer])
                        drawPath(
                            path = crestPath,
                            color = Color.White.copy(alpha = (WAVE_ALPHAS[layer] * 0.85f).coerceAtMost(0.32f)),
                            style = crestStroke
                        )
                    }
                }
            }
    )
}

private data class SpringBladeSeed(
    val xFraction: Float,
    val heightDp: Float,
    val leanDp: Float,
    val phaseRad: Float,
    val hasLeaf: Boolean,
    val colorIndex: Int
)

private val SPRING_GREENS = listOf(
    Color(0xFF4ADE80),
    Color(0xFF22C55E),
    Color(0xFF86EFAC),
    Color(0xFFA3E635)
)

/**
 * Bottom-edge non-interactive Spring overlay with cached brushes and reused Paths.
 */
@Composable
fun SpringGrassOverlay(
    modifier: Modifier = Modifier
) {
    val blades = remember {
        val rng = Random(20260415)
        List(38) { idx ->
            SpringBladeSeed(
                xFraction = (idx + 0.15f + rng.nextFloat() * 0.7f) / 38f,
                heightDp = 28f + rng.nextFloat() * 44f,
                leanDp = (rng.nextFloat() - 0.5f) * 16f,
                phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                hasLeaf = idx % 2 == 0,
                colorIndex = idx % 4
            )
        }
    }
    val unitLeafPath = remember {
        Path().apply {
            moveTo(0f, -1f)
            quadraticTo(0.9f, 0f, 0f, 0.85f)
            quadraticTo(-0.9f, 0f, 0f, -1f)
            close()
        }
    }
    val leafBrushes = remember {
        SPRING_GREENS.map { col ->
            Brush.linearGradient(
                colors = listOf(Color(0xFFBBF7D0), col),
                start = Offset(-1f, -1f),
                end = Offset(1f, 1f)
            )
        }
    }
    val elapsedNanosState = rememberFrameElapsedNanosState()

    androidx.compose.foundation.layout.Spacer(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("spring_overlay")
            .drawWithCache {
                val w = size.width
                val h = size.height
                val turfH = 34.dp.toPx().coerceAtMost(h * 0.12f)
                val moundBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF4ADE80).copy(alpha = 0.16f),
                        Color(0xFF15803D).copy(alpha = 0.30f)
                    ),
                    startY = (h - turfH).coerceAtLeast(0f),
                    endY = h
                )
                val oneDp = 1.dp.toPx()
                val hillAmp = 5.dp.toPx()
                val halfBase = 2.6.dp.toPx()
                val moundPath = Path()
                val bladePath = Path()

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind
                    val t = (elapsedNanosState.longValue.toDouble() / 1_000_000_000.0).toFloat()

                    moundPath.reset()
                    moundPath.moveTo(0f, h - turfH * 0.65f)
                    val step = 20f
                    var x = 0f
                    while (x <= w + step) {
                        val cx = x.coerceAtMost(w)
                        val hill = sin((cx / w) * 4f * PI.toFloat() + t * 0.4f) * hillAmp
                        moundPath.lineTo(cx, h - turfH * 0.65f + hill)
                        if (cx >= w) break
                        x += step
                    }
                    moundPath.lineTo(w, h)
                    moundPath.lineTo(0f, h)
                    moundPath.close()
                    drawPath(path = moundPath, brush = moundBrush)

                    val breezeBase = sin(t * 1.15f)
                    for (i in blades.indices) {
                        val b = blades[i]
                        val baseX = b.xFraction * w
                        val bladeH = b.heightDp * oneDp
                        val sway = (breezeBase * 5.5f + sin(t * 1.7f + b.phaseRad) * 3.5f) * oneDp
                        val tipX = baseX + b.leanDp * oneDp + sway
                        val tipY = h - bladeH
                        val bladeColor = SPRING_GREENS[b.colorIndex]

                        bladePath.reset()
                        bladePath.moveTo(baseX - halfBase, h)
                        bladePath.quadraticTo(baseX + sway * 0.45f, h - bladeH * 0.55f, tipX, tipY)
                        bladePath.quadraticTo(baseX + halfBase + sway * 0.45f, h - bladeH * 0.55f, baseX + halfBase, h)
                        bladePath.close()
                        drawPath(path = bladePath, color = bladeColor, alpha = 0.24f)

                        if (b.hasLeaf) {
                            val leafRadius = (5.5f + (b.colorIndex % 3) * 1.6f) * oneDp
                            val lx = baseX + (tipX - baseX) * 0.72f
                            val ly = h - bladeH * 0.74f
                            val leafAngle = (b.leanDp * 2.1f) + sin(t * 1.5f + b.phaseRad) * 12f
                            val brushIdx = (b.colorIndex + 1) % leafBrushes.size

                            withTransform({
                                translate(left = lx, top = ly)
                                rotate(degrees = leafAngle, pivot = Offset.Zero)
                                scale(scaleX = leafRadius, scaleY = leafRadius, pivot = Offset.Zero)
                            }) {
                                drawPath(path = unitLeafPath, brush = leafBrushes[brushIdx], alpha = 0.34f)
                                drawLine(
                                    color = Color(0xFFECFDF5),
                                    start = Offset(0f, -0.7f),
                                    end = Offset(0f, 0.95f),
                                    strokeWidth = 0.11f,
                                    alpha = 0.32f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
    )
}

/**
 * Convenience host rendering all currently active seasonal effects (when not suppressed).
 */
@Composable
fun ActiveSeasonalOverlays(
    showSnow: Boolean,
    showHalloween: Boolean,
    showSummer: Boolean,
    showSpring: Boolean,
    showAutumn: Boolean
) {
    if (showSummer) {
        SummerWavesOverlay(modifier = Modifier.fillMaxSize())
    }
    if (showSpring) {
        SpringGrassOverlay(modifier = Modifier.fillMaxSize())
    }
    if (showSnow) {
        SnowfallOverlay(modifier = Modifier.fillMaxSize())
    }
    if (showHalloween) {
        HalloweenPumpkinsOverlay(modifier = Modifier.fillMaxSize())
    }
    if (showAutumn) {
        AutumnLeavesOverlay(modifier = Modifier.fillMaxSize())
    }
}
