package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SnowflakeParticle(
    val xFraction: Float,
    val initialYFraction: Float,
    val radiusDp: Float,
    val speedFractionPerSec: Float,
    val swayAmplitudeDp: Float,
    val swayFrequencyHz: Float,
    val swayPhaseRad: Float,
    val initialAngleRad: Float,
    val rotationSpeedRadPerSec: Float,
    val alpha: Float,
    val shapeType: Int // 0..7 -> 8 distinct snowflake designs
)

private val SNOW_BRANCH_FRACS = floatArrayOf(0.48f, 0.76f)
private val SNOW_RING_FRACS = floatArrayOf(0.35f, 0.74f)
private val SNOW_FERN_STEPS = floatArrayOf(0.34f, 0.56f, 0.78f)
private val SNOW_FERN_LENS = floatArrayOf(0.36f, 0.27f, 0.18f)

/**
 * Full-screen non-interactive snowfall overlay featuring 8 distinct small crystal snowflake designs.
 * Uses pre-allocated scratch Path and zero per-frame object allocation for smooth 60/120fps rendering.
 */
@Composable
fun SnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 40
) {
    val particles = remember(flakeCount) {
        val rng = Random(20261231)
        List(flakeCount) { index ->
            SnowflakeParticle(
                xFraction = rng.nextFloat(),
                initialYFraction = rng.nextFloat(),
                radiusDp = 4.5f + rng.nextFloat() * 4.2f,
                speedFractionPerSec = 0.045f + rng.nextFloat() * 0.055f,
                swayAmplitudeDp = 6f + rng.nextFloat() * 12f,
                swayFrequencyHz = 0.25f + rng.nextFloat() * 0.40f,
                swayPhaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                initialAngleRad = rng.nextFloat() * (2f * PI.toFloat()),
                rotationSpeedRadPerSec = (rng.nextFloat() - 0.5f) * 0.9f,
                alpha = 0.26f + rng.nextFloat() * 0.30f,
                shapeType = index % 8
            )
        }
    }

    val elapsedNanosState = remember { mutableLongStateOf(0L) }
    val scratchPath = remember { Path() }

    LaunchedEffect(Unit) {
        var startNanos = 0L
        while (true) {
            withFrameNanos { frameTimeNanos ->
                if (startNanos == 0L) {
                    startNanos = frameTimeNanos
                }
                elapsedNanosState.longValue = frameTimeNanos - startNanos
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("snowfall_overlay")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = (elapsedNanosState.longValue.toDouble() / 1_000_000_000.0).toFloat()
        val pad = 12.dp.toPx()
        val spanH = h + pad * 2f
        val oneDpPx = 1.dp.toPx()

        for (i in particles.indices) {
            val p = particles[i]
            val rPx = p.radiusDp * oneDpPx
            val swayPx = (p.swayAmplitudeDp * oneDpPx) *
                sin(t * p.swayFrequencyHz * (2f * PI.toFloat()) + p.swayPhaseRad)
            val cx = ((p.xFraction * w + swayPx) % w + w) % w
            val yProgress = (p.initialYFraction + t * p.speedFractionPerSec) % 1f
            val cy = -pad + yProgress * spanH
            val angle = p.initialAngleRad + t * p.rotationSpeedRadPerSec
            val color = Color.White.copy(alpha = p.alpha)

            drawSnowflakeByType(
                shapeType = p.shapeType,
                center = Offset(cx, cy),
                radius = rPx,
                angleRad = angle,
                color = color,
                scratchPath = scratchPath
            )
        }
    }
}

/**
 * Renders one of 8 distinct geometric snowflake designs using a reused scratch Path.
 */
internal fun DrawScope.drawSnowflakeByType(
    shapeType: Int,
    center: Offset,
    radius: Float,
    angleRad: Float,
    color: Color,
    scratchPath: Path = Path()
) {
    val strokeW = (radius * 0.14f).coerceAtLeast(1.1f)
    val thinStrokeW = (radius * 0.10f).coerceAtLeast(0.9f)
    val thinStroke = Stroke(width = thinStrokeW)

    when (shapeType and 7) {
        0 -> {
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val cosA = cos(a)
                val sinA = sin(a)
                drawLine(
                    color,
                    center,
                    Offset(center.x + cosA * radius, center.y + sinA * radius),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )

                for (k in SNOW_BRANCH_FRACS.indices) {
                    val frac = SNOW_BRANCH_FRACS[k]
                    val ox = center.x + cosA * radius * frac
                    val oy = center.y + sinA * radius * frac
                    val bOrigin = Offset(ox, oy)
                    val branchLen = radius * (if (frac < 0.6f) 0.34f else 0.24f)
                    val ba1 = a - 0.62f
                    val ba2 = a + 0.62f
                    drawLine(
                        color = color,
                        start = bOrigin,
                        end = Offset(ox + cos(ba1) * branchLen, oy + sin(ba1) * branchLen),
                        strokeWidth = thinStrokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = color,
                        start = bOrigin,
                        end = Offset(ox + cos(ba2) * branchLen, oy + sin(ba2) * branchLen),
                        strokeWidth = thinStrokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        1 -> {
            val innerR = radius * 0.36f
            scratchPath.reset()
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val px = center.x + cos(a) * innerR
                val py = center.y + sin(a) * innerR
                if (i == 0) scratchPath.moveTo(px, py) else scratchPath.lineTo(px, py)
            }
            scratchPath.close()
            drawPath(scratchPath, color, style = thinStroke)

            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val cosA = cos(a)
                val sinA = sin(a)
                val perpX = -sinA
                val perpY = cosA
                val bx = center.x + cosA * radius * 0.62f
                val by = center.y + sinA * radius * 0.62f
                val mx = center.x + cosA * radius * 0.80f
                val my = center.y + sinA * radius * 0.80f
                val tx = center.x + cosA * radius
                val ty = center.y + sinA * radius
                drawLine(color, center, Offset(bx, by), strokeWidth = strokeW, cap = StrokeCap.Round)

                scratchPath.reset()
                scratchPath.moveTo(bx, by)
                scratchPath.lineTo(mx + perpX * radius * 0.16f, my + perpY * radius * 0.16f)
                scratchPath.lineTo(tx, ty)
                scratchPath.lineTo(mx - perpX * radius * 0.16f, my - perpY * radius * 0.16f)
                scratchPath.close()
                drawPath(scratchPath, color, style = thinStroke)
            }
        }

        2 -> {
            for (k in SNOW_RING_FRACS.indices) {
                val r = radius * SNOW_RING_FRACS[k]
                scratchPath.reset()
                for (i in 0 until 6) {
                    val a = angleRad + i * (PI.toFloat() / 3f)
                    val px = center.x + cos(a) * r
                    val py = center.y + sin(a) * r
                    if (i == 0) scratchPath.moveTo(px, py) else scratchPath.lineTo(px, py)
                }
                scratchPath.close()
                drawPath(scratchPath, color, style = thinStroke)
            }
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                drawLine(
                    color,
                    center,
                    Offset(center.x + cos(a) * radius, center.y + sin(a) * radius),
                    strokeWidth = thinStrokeW,
                    cap = StrokeCap.Round
                )
            }
        }

        3 -> {
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val cosA = cos(a)
                val sinA = sin(a)
                drawLine(
                    color,
                    center,
                    Offset(center.x + cosA * radius, center.y + sinA * radius),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )

                for (k in SNOW_FERN_STEPS.indices) {
                    val ox = center.x + cosA * radius * SNOW_FERN_STEPS[k]
                    val oy = center.y + sinA * radius * SNOW_FERN_STEPS[k]
                    val origin = Offset(ox, oy)
                    val bLen = radius * SNOW_FERN_LENS[k]
                    val ba1 = a - 0.82f
                    val ba2 = a + 0.82f
                    drawLine(color, origin, Offset(ox + cos(ba1) * bLen, oy + sin(ba1) * bLen), strokeWidth = thinStrokeW, cap = StrokeCap.Round)
                    drawLine(color, origin, Offset(ox + cos(ba2) * bLen, oy + sin(ba2) * bLen), strokeWidth = thinStrokeW, cap = StrokeCap.Round)
                }
            }
        }

        4 -> {
            for (i in 0 until 8) {
                val a = angleRad + i * (PI.toFloat() / 4f)
                val isPrimary = i % 2 == 0
                val armLen = if (isPrimary) radius * 0.82f else radius * 0.62f
                val ax = center.x + cos(a) * armLen
                val ay = center.y + sin(a) * armLen
                val armEnd = Offset(ax, ay)
                drawLine(color, center, armEnd, strokeWidth = if (isPrimary) strokeW else thinStrokeW, cap = StrokeCap.Round)

                if (isPrimary) {
                    val forkLen = radius * 0.28f
                    val fa1 = a - 0.55f
                    val fa2 = a + 0.55f
                    drawLine(color, armEnd, Offset(ax + cos(fa1) * forkLen, ay + sin(fa1) * forkLen), strokeWidth = thinStrokeW, cap = StrokeCap.Round)
                    drawLine(color, armEnd, Offset(ax + cos(fa2) * forkLen, ay + sin(fa2) * forkLen), strokeWidth = thinStrokeW, cap = StrokeCap.Round)
                } else {
                    val crossbar = radius * 0.15f
                    val perpX = -sin(a)
                    val perpY = cos(a)
                    val mx = center.x + cos(a) * radius * 0.45f
                    val my = center.y + sin(a) * radius * 0.45f
                    drawLine(
                        color,
                        Offset(mx - perpX * crossbar, my - perpY * crossbar),
                        Offset(mx + perpX * crossbar, my + perpY * crossbar),
                        strokeWidth = thinStrokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        5 -> {
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val cosA = cos(a)
                val sinA = sin(a)
                val sx = center.x + cosA * radius * 0.60f
                val sy = center.y + sinA * radius * 0.60f
                val splitPt = Offset(sx, sy)
                drawLine(color, center, Offset(center.x + cosA * radius, center.y + sinA * radius), strokeWidth = strokeW, cap = StrokeCap.Round)

                val ta1 = a - 0.58f
                val ta2 = a + 0.58f
                drawLine(color, splitPt, Offset(sx + cos(ta1) * radius * 0.34f, sy + sin(ta1) * radius * 0.34f), strokeWidth = thinStrokeW, cap = StrokeCap.Round)
                drawLine(color, splitPt, Offset(sx + cos(ta2) * radius * 0.34f, sy + sin(ta2) * radius * 0.34f), strokeWidth = thinStrokeW, cap = StrokeCap.Round)

                val mx = center.x + cosA * radius * 0.30f
                val my = center.y + sinA * radius * 0.30f
                val bar = radius * 0.14f
                drawLine(
                    color,
                    Offset(mx + sinA * bar, my - cosA * bar),
                    Offset(mx - sinA * bar, my + cosA * bar),
                    strokeWidth = thinStrokeW,
                    cap = StrokeCap.Round
                )
            }
        }

        6 -> {
            val innerR = radius * 0.58f
            for (tri in 0..1) {
                val offset = tri * (PI.toFloat() / 3f)
                scratchPath.reset()
                for (v in 0 until 3) {
                    val a = angleRad + offset + v * (2f * PI.toFloat() / 3f)
                    val px = center.x + cos(a) * innerR
                    val py = center.y + sin(a) * innerR
                    if (v == 0) scratchPath.moveTo(px, py) else scratchPath.lineTo(px, py)
                }
                scratchPath.close()
                drawPath(scratchPath, color, style = thinStroke)
            }
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                drawLine(
                    color,
                    Offset(center.x + cos(a) * radius * 0.45f, center.y + sin(a) * radius * 0.45f),
                    Offset(center.x + cos(a) * radius, center.y + sin(a) * radius),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }

        else -> {
            for (i in 0 until 6) {
                val a = angleRad + i * (PI.toFloat() / 3f)
                val cosA = cos(a)
                val sinA = sin(a)
                val perpX = -sinA
                val perpY = cosA
                drawLine(
                    color,
                    center,
                    Offset(center.x + cosA * radius, center.y + sinA * radius),
                    strokeWidth = thinStrokeW,
                    cap = StrokeCap.Round
                )

                val peakX = center.x + cosA * radius * 0.72f
                val peakY = center.y + sinA * radius * 0.72f
                val ctrlSpan = radius * 0.26f
                val ctrlDist = radius * 0.42f
                scratchPath.reset()
                scratchPath.moveTo(center.x, center.y)
                scratchPath.quadraticTo(
                    center.x + cosA * ctrlDist + perpX * ctrlSpan,
                    center.y + sinA * ctrlDist + perpY * ctrlSpan,
                    peakX,
                    peakY
                )
                scratchPath.quadraticTo(
                    center.x + cosA * ctrlDist - perpX * ctrlSpan,
                    center.y + sinA * ctrlDist - perpY * ctrlSpan,
                    center.x,
                    center.y
                )
                drawPath(scratchPath, color, style = thinStroke)
            }
        }
    }
}
