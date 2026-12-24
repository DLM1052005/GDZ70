package com.example.ui.components

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.PremiumPricingCalculator
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PaymentCelebrationRole {
    SELF_PURCHASE,
    PAID_FOR_FRIEND,
    FRIEND_PAID_FOR_ME
}

enum class PaymentCurrency {
    RUB,
    COINS,
    STARS
}

data class PaymentCelebrationData(
    val rubAmount: Double = 0.0,
    val role: PaymentCelebrationRole,
    val counterPartyLogin: String = "",
    val bonusCoins: Int = 0,
    val currency: PaymentCurrency = PaymentCurrency.RUB,
    val coinsAmount: Int = 0,
    val starsAmount: Int = 0
)

private data class VortexParticle(
    val startAngle: Float,
    val startRadiusFrac: Float,
    val targetRadiusFrac: Float,
    val sizeDp: Float,
    val alpha: Float,
    val isBrightSpark: Boolean
)

/**
 * Full-screen emerald swirling vortex payment confirmation overlay.
 * Follows a ~1-second (1000 ms) swirling spiral convergence animation, white rounded checkmark,
 * bold RUB amount, role-specific gratitude/payer text, bottom "powered by GDZai" and white "Понятно" CTA.
 */
@Composable
fun PaymentSuccessOverlay(
    data: PaymentCelebrationData?,
    onDismiss: () -> Unit
) {
    if (data == null) return

    val context = LocalContext.current
    val swirlProgress = remember(data) { Animatable(0f) }
    LaunchedEffect(data) {
        swirlProgress.snapTo(0f)
        swirlProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing)
        )
    }

    DisposableEffect(data) {
        var player: MediaPlayer? = null
        try {
            player = MediaPlayer.create(context, R.raw.payment_success)
            player?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setOnCompletionListener { mp ->
                    try {
                        mp.release()
                    } catch (_: Throwable) {
                    }
                    if (player === mp) player = null
                }
                start()
            }
        } catch (_: Throwable) {
            try {
                player?.release()
            } catch (_: Throwable) {
            }
            player = null
        }
        onDispose {
            try {
                if (player?.isPlaying == true) {
                    player?.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                player?.release()
            } catch (_: Throwable) {
            }
            player = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "vortex_shimmer_loop")
    val continuousSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "continuous_spin"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val particles = remember {
        val list = mutableListOf<VortexParticle>()
        for (i in 0 until 64) {
            val frac = i / 64f
            list.add(
                VortexParticle(
                    startAngle = (i * 2.39996f) % (2f * PI.toFloat()),
                    startRadiusFrac = 0.25f + (i % 11) * 0.085f,
                    targetRadiusFrac = 0.14f + (frac * 0.78f),
                    sizeDp = 1.4f + (i % 4) * 1.1f,
                    alpha = 0.42f + (i % 5) * 0.11f,
                    isBrightSpark = i % 3 == 0
                )
            )
        }
        list
    }

    val cleanCounterParty = data.counterPartyLogin.trim().removePrefix("@").ifBlank { "пользователь" }
    val displayAmountText = when (data.currency) {
        PaymentCurrency.COINS -> formatCoinCountLabel(data.coinsAmount)
        PaymentCurrency.STARS -> "⭐ ${formatWholeInt(data.starsAmount)}"
        PaymentCurrency.RUB -> "${formatVortexRubText(data.rubAmount)} ₽"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        BackHandler { onDismiss() }

        val checkScale = remember(swirlProgress.value) {
            val t = swirlProgress.value
            when {
                t < 0.25f -> 0.35f
                t < 0.80f -> 0.35f + ((t - 0.25f) / 0.55f) * 0.77f
                else -> 1.12f - ((t - 0.80f) / 0.20f) * 0.12f
            }
        }
        val textAlpha = ((swirlProgress.value - 0.20f) / 0.55f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A321F))
                .testTag("payment_success_vortex_overlay")
        ) {
            // 1. Swirling emerald vortex canvas background
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawEmeraldVortex(
                    progress = swirlProgress.value,
                    continuousSpin = continuousSpin,
                    glowPulse = glowPulse,
                    particles = particles
                )
            }

            // 2. Safe-area constrained flex column so bottom "Понятно" CTA NEVER clips off screen
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Center hero stack (checkmark + RUB sum + subtitle)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                Canvas(
                    modifier = Modifier
                        .size(72.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                            alpha = ((swirlProgress.value - 0.10f) / 0.45f).coerceIn(0f, 1f)
                        }
                        .testTag("payment_vortex_checkmark")
                ) {
                    val strokePx = 11.dp.toPx()
                    val path = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.28f)
                    }
                    // Subtle soft glow behind checkmark
                    drawPath(
                        path = path,
                        color = Color(0x44FFFFFF),
                        style = Stroke(
                            width = strokePx + 6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = displayAmountText,
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .graphicsLayer { alpha = textAlpha }
                        .testTag("payment_vortex_amount_text")
                )

                Spacer(modifier = Modifier.height(8.dp))

                when (data.role) {
                    PaymentCelebrationRole.SELF_PURCHASE -> {
                        Text(
                            text = "Спасибо за покупку!",
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .graphicsLayer { alpha = textAlpha }
                                .testTag("payment_vortex_subtitle_text")
                        )
                    }
                    PaymentCelebrationRole.PAID_FOR_FRIEND -> {
                        Text(
                            text = "Вы оплатили пользователю: @$cleanCounterParty",
                            color = Color.White.copy(alpha = 0.95f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .graphicsLayer { alpha = textAlpha }
                                .testTag("payment_vortex_subtitle_text")
                        )
                        if (data.bonusCoins > 0) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "В знак благодарности за оплату другому пользователю дарим вам ${data.bonusCoins} монет!",
                                color = Color(0xFFDCFCE7),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 19.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .graphicsLayer { alpha = textAlpha }
                                    .testTag("payment_vortex_bonus_text")
                            )
                        }
                    }
                    PaymentCelebrationRole.FRIEND_PAID_FOR_ME -> {
                        Text(
                            text = "Оплачено пользователем: @$cleanCounterParty",
                            color = Color.White.copy(alpha = 0.96f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .graphicsLayer { alpha = textAlpha }
                                .testTag("payment_vortex_subtitle_text")
                        )
                    }
                }
                }

                // 3. Pinned bottom branding + white CTA button safely inside screen bounds
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "powered by GDZai",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("payment_vortex_branding_text")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0A2A1A)
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("payment_vortex_dismiss_button")
                    ) {
                        Text(
                            text = "Понятно",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawEmeraldVortex(
    progress: Float,
    continuousSpin: Float,
    glowPulse: Float,
    particles: List<VortexParticle>
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.49f
    val maxR = sqrt(w * w + h * h) * 0.62f

    // Base rich emerald gradient backdrop
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF2FA15B),
                Color(0xFF17663D),
                Color(0xFF092F1E)
            ),
            center = Offset(cx, cy),
            radius = maxR
        )
    )

    // 1-second swirl convergence angle + gentle endless rotation
    val introTwist = (1f - (1f - progress).pow(2)) * (PI.toFloat() * 1.65f)
    val baseRotation = introTwist + continuousSpin * (2f * PI.toFloat())

    // Draw broad translucent spiral vortex arms fanning out from the bright center
    val armCount = 5
    for (arm in 0 until armCount) {
        val armBaseAngle = baseRotation + arm * ((2f * PI.toFloat()) / armCount)
        val armPath = Path()
        val steps = 26
        val innerPoints = ArrayList<Offset>(steps)
        val outerPoints = ArrayList<Offset>(steps)
        for (s in 0 until steps) {
            val t = s / (steps - 1f)
            val r = maxR * (0.04f + t * 1.05f) * (0.45f + 0.55f * progress)
            // Logarithmic-like spiral bend
            val spiralBend = t * 1.85f
            val widthAngle = 0.24f + t * 0.28f
            val thetaMid = armBaseAngle - spiralBend
            innerPoints.add(
                Offset(
                    x = cx + cos(thetaMid - widthAngle) * r,
                    y = cy + sin(thetaMid - widthAngle) * r
                )
            )
            outerPoints.add(
                Offset(
                    x = cx + cos(thetaMid + widthAngle) * r,
                    y = cy + sin(thetaMid + widthAngle) * r
                )
            )
        }
        armPath.moveTo(innerPoints.first().x, innerPoints.first().y)
        for (i in 1 until steps) {
            armPath.lineTo(innerPoints[i].x, innerPoints[i].y)
        }
        for (i in steps - 1 downTo 0) {
            armPath.lineTo(outerPoints[i].x, outerPoints[i].y)
        }
        armPath.close()

        val armColor = when (arm % 3) {
            0 -> Color(0x5288F096)
            1 -> Color(0x3E5CD67A)
            else -> Color(0x36B4F8B0)
        }
        drawPath(
            path = armPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    armColor.copy(alpha = armColor.alpha * 1.35f),
                    armColor,
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = maxR * 0.95f
            )
        )
    }

    // Bright soft luminous aura below center check + RUB amount (just like reference image)
    val glowCenter = Offset(cx, cy + h * 0.07f)
    val glowRadius = (w.coerceAtMost(h) * 0.44f * glowPulse).coerceAtLeast(24f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x99BFF8B2),
                Color(0x5575DF85),
                Color(0x18257A49),
                Color.Transparent
            ),
            center = glowCenter,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = glowCenter
    )

    // Swirling light-green & glowing white sparkles converging over 1s
    val sparkleBaseRot = baseRotation * 1.15f
    particles.forEach { p ->
        val radiusFrac = p.startRadiusFrac * (1f - progress) + p.targetRadiusFrac * progress
        val r = maxR * radiusFrac * 0.86f
        val theta = p.startAngle + sparkleBaseRot - radiusFrac * 1.45f
        val px = cx + cos(theta) * r
        val py = cy + sin(theta) * r
        val particleAlpha = (p.alpha * (0.35f + 0.65f * progress)).coerceIn(0f, 1f)
        val dotColor = if (p.isBrightSpark) {
            Color.White.copy(alpha = particleAlpha)
        } else {
            Color(0xFFB7F8B4).copy(alpha = particleAlpha)
        }
        drawCircle(
            color = dotColor,
            radius = p.sizeDp.dp.toPx(),
            center = Offset(px, py)
        )
    }
}

internal fun formatVortexRubText(rub: Double): String {
    if (!rub.isFinite() || rub <= 0.0) return "0"
    val roundedInt = rub.toLong()
    val isWhole = kotlin.math.abs(rub - roundedInt.toDouble()) < 0.0001
    if (isWhole && roundedInt >= 1L) {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("ru-RU")).apply {
            groupingSeparator = ' '
        }
        return DecimalFormat("#,###", symbols).format(roundedInt)
    }
    return PremiumPricingCalculator.formatRub(rub)
}

internal fun formatWholeInt(value: Int): String {
    val safe = value.coerceAtLeast(0)
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("ru-RU")).apply {
        groupingSeparator = ' '
    }
    return DecimalFormat("#,###", symbols).format(safe)
}

internal fun formatCoinCountLabel(coins: Int): String {
    val absVal = kotlin.math.abs(coins)
    val mod100 = absVal % 100
    val mod10 = absVal % 10
    val word = when {
        mod100 in 11..14 -> "монет"
        mod10 == 1 -> "монета"
        mod10 in 2..4 -> "монеты"
        else -> "монет"
    }
    return "${formatWholeInt(coins)} $word"
}
