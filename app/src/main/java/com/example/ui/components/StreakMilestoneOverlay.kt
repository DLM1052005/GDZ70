package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen milestone overlay:
 * - For 10, 20, 30, 40... days: dark backdrop + branching white-yellow electric lightning arcs & sparks.
 * - For day 67: initial lightning strike morphing into two animated white hands alternating up/down ("6-7" meme).
 */
@Composable
fun StreakMilestoneOverlay(
    milestoneDay: Int?,
    onDismiss: () -> Unit
) {
    if (milestoneDay == null || milestoneDay <= 0) return

    BackHandler { onDismiss() }

    val isMeme67 = milestoneDay == 67

    val introProgress = remember(milestoneDay) { Animatable(0f) }
    LaunchedEffect(milestoneDay) {
        introProgress.snapTo(0f)
        introProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = if (isMeme67) 1400 else 1000, easing = FastOutSlowInEasing)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "streak_milestone_loop")
    val stormPhaseRad by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "storm_phase"
    )
    val handCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hand_cycle"
    )

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(200))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEB050811))
                .testTag("streak_milestone_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // Animated electric canvas / 6-7 meme hands canvas
            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * 0.40f
                val baseRadius = w.coerceAtMost(h) * 0.56f
                val breathingScale = 1f + 0.08f * sin(stormPhaseRad)
                val ambientRadius = (baseRadius * breathingScale).coerceAtLeast(10f)

                // Ambient radial golden flash breathing seamlessly
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x5EFFF59D),
                            Color(0x2EFACC15),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = ambientRadius
                    ),
                    radius = ambientRadius,
                    center = Offset(cx, cy)
                )

                val lightningFade = if (isMeme67) {
                    (1f - ((introProgress.value - 0.35f) / 0.35f)).coerceIn(0f, 1f)
                } else {
                    1f
                }

                if (lightningFade > 0.02f) {
                    drawElectricStorm(
                        center = Offset(cx, cy),
                        phaseRad = stormPhaseRad,
                        progress = introProgress.value,
                        alpha = lightningFade
                    )
                }

                if (isMeme67) {
                    val handsAlpha = ((introProgress.value - 0.3f) / 0.35f).coerceIn(0f, 1f)
                    if (handsAlpha > 0.02f) {
                        val offsetLeftY = sin(handCycle) * 38f
                        val offsetRightY = -sin(handCycle) * 38f
                        val handScale = (w.coerceAtMost(h) / 900f).coerceIn(0.65f, 1.35f)
                        drawStylizedBalancingHand(
                            center = Offset(cx - w * 0.17f, cy + offsetLeftY),
                            scale = handScale,
                            tiltDeg = -8f + sin(handCycle) * 6f,
                            alpha = handsAlpha,
                            mirror = false
                        )
                        drawStylizedBalancingHand(
                            center = Offset(cx + w * 0.17f, cy + offsetRightY),
                            scale = handScale,
                            tiltDeg = 8f - sin(handCycle) * 6f,
                            alpha = handsAlpha,
                            mirror = true
                        )
                    }
                }
            }

            // Foreground milestone card
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 260.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xE60D1426))
                        .border(
                            width = 1.5.dp,
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFFFFF59D), GoldCoin, CyanGlow)
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isMeme67) "67 ДНЕЙ!" else "СЕРИЯ $milestoneDay ДНЕЙ!",
                            color = Color(0xFFFFF59D),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.graphicsLayer {
                                val s = (0.85f + 0.15f * introProgress.value) * (1f + 0.018f * sin(stormPhaseRad))
                                scaleX = s
                                scaleY = s
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isMeme67) {
                                "Легендарная отметка 6–7! Энергия баланса разблокирована и сохранена в вашей коллекции."
                            } else {
                                "Электрический удар! Анимация юбилейной серии ($milestoneDay дн.) открыта и добавлена в профиль."
                            },
                            color = TextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ее можно пересмотреть в любой момент, нажав на аватар в настройках.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFACC15),
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("milestone_continue_button")
                ) {
                    Text(
                        text = "Продолжить",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawElectricStorm(
    center: Offset,
    phaseRad: Float,
    progress: Float,
    alpha: Float
) {
    val branches = 8
    val twoPi = (2.0 * PI).toFloat()
    val cycleFrac = (phaseRad / twoPi).coerceIn(0f, 1f)
    val maxReach = size.minDimension * 0.42f * progress.coerceAtLeast(0.2f)

    // Two smoothly expanding & fading cyclic shockwave rings (staggered by 0.5 cycle -> completely seamless)
    for (ringIdx in 0..1) {
        val frac = (cycleFrac + ringIdx * 0.5f) % 1f
        val ringRadius = (size.minDimension * 0.12f + size.minDimension * 0.34f * frac).coerceAtLeast(1f)
        val ringAlpha = sin(frac * PI).toFloat().coerceIn(0f, 1f) * 0.42f * alpha
        drawCircle(
            color = Color(0xFFFACC15).copy(alpha = ringAlpha),
            radius = ringRadius,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }

    // Orbiting energy arc ring with subtle sinusoidal shimmer
    val orbitRadius = maxReach * 0.52f
    if (orbitRadius > 8f) {
        drawCircle(
            color = Color(0xFFFFF59D).copy(alpha = (0.18f + 0.10f * sin(phaseRad * 2f)) * alpha),
            radius = orbitRadius,
            center = center,
            style = Stroke(width = 1.8f)
        )
    }

    for (i in 0 until branches) {
        val baseAngle = (i.toFloat() / branches.toFloat()) * twoPi
        // Integer-harmonic gentle sway (sin(0) == sin(2PI), zero reset jump!)
        val sway = 0.09f * sin(phaseRad + i * 0.85f) + 0.04f * cos(phaseRad * 2f - i * 1.1f)
        val angleRad = baseAngle + sway
        val branchReach = maxReach * (0.86f + 0.14f * sin(phaseRad * 2f + i * 1.4f))

        var midBranchPoint = center
        val path = Path().apply {
            moveTo(center.x, center.y)
            val steps = 5
            for (step in 1..steps) {
                val frac = step.toFloat() / steps.toFloat()
                val jitterSign = if (step % 2 == 0) 1f else -1f
                val dynJitter = jitterSign * (0.20f + 0.07f * sin(phaseRad * 2f + step + i))
                val theta = angleRad + dynJitter * (1f - frac * 0.35f)
                val r = branchReach * frac
                val px = center.x + cos(theta) * r
                val py = center.y + sin(theta) * r
                if (step == 3) {
                    midBranchPoint = Offset(px, py)
                }
                lineTo(px, py)
            }
        }

        // Secondary fork branching off step 3 for rich natural lightning silhouette
        val forkAngle = angleRad + (if (i % 2 == 0) 0.42f else -0.42f) + 0.08f * sin(phaseRad * 3f + i)
        val forkPath = Path().apply {
            moveTo(midBranchPoint.x, midBranchPoint.y)
            val f1 = branchReach * 0.22f
            val f2 = branchReach * 0.38f
            lineTo(
                midBranchPoint.x + cos(forkAngle - 0.12f) * f1,
                midBranchPoint.y + sin(forkAngle - 0.12f) * f1
            )
            lineTo(
                midBranchPoint.x + cos(forkAngle + 0.15f) * f2,
                midBranchPoint.y + sin(forkAngle + 0.15f) * f2
            )
        }

        val branchGlowAlpha = (0.26f + 0.14f * sin(phaseRad * 3f + i * 0.9f)) * alpha
        val coreAlpha = (0.78f + 0.20f * sin(phaseRad * 3f + i * 0.9f)) * alpha

        drawPath(
            path = path,
            color = Color(0xFFFACC15).copy(alpha = branchGlowAlpha),
            style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = Color(0xFFFFFDE7).copy(alpha = coreAlpha),
            style = Stroke(width = 3.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawPath(
            path = forkPath,
            color = Color(0xFFFACC15).copy(alpha = branchGlowAlpha * 0.7f),
            style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = forkPath,
            color = Color(0xFFFFFDE7).copy(alpha = coreAlpha * 0.85f),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Traveling plasma spark looping smoothly along each branch (sin envelope = seamless wrap!)
        val sparkFrac = (cycleFrac * 2f + i * 0.125f) % 1f
        val sparkAlpha = sin(sparkFrac * PI).toFloat().coerceIn(0f, 1f) * alpha
        val sparkRadius = branchReach * sparkFrac
        val sparkPos = Offset(
            center.x + cos(angleRad) * sparkRadius,
            center.y + sin(angleRad) * sparkRadius
        )
        drawCircle(
            color = Color(0xFFFACC15).copy(alpha = 0.45f * sparkAlpha),
            radius = 9f,
            center = sparkPos
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.95f * sparkAlpha),
            radius = 3.5f,
            center = sparkPos
        )
    }

    // Center iconic jagged white-yellow lightning bolt with smooth harmonic pulse
    val boltPulse = 1f + 0.045f * sin(phaseRad * 2f)
    val bw = 112f * boltPulse
    val bh = 162f * boltPulse
    val left = center.x - bw / 2f
    val top = center.y - bh / 2f
    val bolt = Path().apply {
        moveTo(left + bw * 0.58f, top)
        lineTo(left + bw * 0.16f, top + bh * 0.54f)
        lineTo(left + bw * 0.48f, top + bh * 0.54f)
        lineTo(left + bw * 0.34f, top + bh)
        lineTo(left + bw * 0.84f, top + bh * 0.44f)
        lineTo(left + bw * 0.54f, top + bh * 0.44f)
        close()
    }
    drawPath(
        path = bolt,
        color = Color(0xFFFACC15).copy(alpha = (0.42f + 0.16f * sin(phaseRad * 2f)) * alpha),
        style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = bolt,
        brush = Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = alpha),
                Color(0xFFFFF59D).copy(alpha = alpha),
                Color(0xFFFACC15).copy(alpha = alpha)
            )
        )
    )
}

private fun DrawScope.drawStylizedBalancingHand(
    center: Offset,
    scale: Float,
    tiltDeg: Float,
    alpha: Float,
    mirror: Boolean
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val dir = if (mirror) -1f else 1f
        val palmW = 86f * scale
        val palmH = 54f * scale
        val palmLeft = center.x - palmW / 2f
        val palmTop = center.y - palmH / 2f

        // Outer electric yellow glow around stylized white hand
        drawRoundRect(
            color = Color(0xFFFACC15).copy(alpha = 0.30f * alpha),
            topLeft = Offset(palmLeft - 6f * scale, palmTop - 6f * scale),
            size = Size(palmW + 12f * scale, palmH + 12f * scale),
            cornerRadius = CornerRadius(24f * scale, 24f * scale)
        )

        // Palm upward-facing white silhouette
        drawRoundRect(
            color = Color.White.copy(alpha = 0.96f * alpha),
            topLeft = Offset(palmLeft, palmTop),
            size = Size(palmW, palmH),
            cornerRadius = CornerRadius(20f * scale, 20f * scale)
        )

        // Four fingers curled gracefully on top/side of palm
        for (idx in 0 until 4) {
            val fx = palmLeft + (10f + idx * 18f) * scale
            val fy = palmTop - 22f * scale - (if (idx == 1 || idx == 2) 6f else 0f) * scale
            drawRoundRect(
                color = Color(0xFFF8FAFC).copy(alpha = 0.95f * alpha),
                topLeft = Offset(fx, fy),
                size = Size(13f * scale, 30f * scale),
                cornerRadius = CornerRadius(6f * scale, 6f * scale)
            )
        }

        // Thumb extending outward
        drawRoundRect(
            color = Color(0xFFFFF59D).copy(alpha = 0.95f * alpha),
            topLeft = Offset(center.x + dir * (palmW * 0.36f) - 10f * scale, palmTop + 8f * scale),
            size = Size(24f * scale, 16f * scale),
            cornerRadius = CornerRadius(8f * scale, 8f * scale)
        )

        // Crisp wrist cuff
        drawRoundRect(
            color = Color(0xFFE2E8F0).copy(alpha = 0.90f * alpha),
            topLeft = Offset(center.x - 22f * scale, palmTop + palmH - 2f * scale),
            size = Size(44f * scale, 26f * scale),
            cornerRadius = CornerRadius(10f * scale, 10f * scale)
        )
    }
}
