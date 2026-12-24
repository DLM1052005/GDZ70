package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NickColorPalette
import com.example.data.model.UserRole
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Renders a user's avatar with optional darkened overlay + glowing white-yellow lightning streak badge.
 */
@Composable
fun StreakAvatarView(
    avatarBase64: String,
    avatarAccent: String,
    role: UserRole = UserRole.STUDENT,
    streakDays: Int = 0,
    darkenForStreak: Boolean = false,
    size: Dp = 56.dp,
    borderWidth: Dp = 1.5.dp,
    onClick: (() -> Unit)? = null,
    testTag: String = "streak_avatar_view",
    modifier: Modifier = Modifier
) {
    val clickableMod = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(clickableMod)
            .testTag(testTag)
            .semantics {
                contentDescription = if (streakDays > 0) {
                    "Аватар профиля, серия $streakDays дн."
                } else {
                    "Аватар профиля"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        UserAvatarView(
            avatarBase64 = avatarBase64,
            avatarAccent = avatarAccent,
            role = role,
            isGroup = false,
            size = size,
            borderWidth = borderWidth,
            contentDescription = null
        )

        if (darkenForStreak) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        if (darkenForStreak || streakDays > 0) {
            val boltColor = if (streakDays > 0) Color(0xFFFFF59D) else Color(0xFFFDE047).copy(alpha = 0.72f)
            val glowColor = if (streakDays > 0) Color(0xFFFACC15) else Color(0xFFFACC15).copy(alpha = 0.45f)
            val phaseState: State<Float> = if (streakDays > 0) {
                val loop = rememberInfiniteTransition(label = "streak_avatar_loop")
                loop.animateFloat(
                    initialValue = 0f,
                    targetValue = (2.0 * kotlin.math.PI).toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2400, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "streak_avatar_phase"
                )
            } else {
                rememberUpdatedState(0f)
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (streakDays > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val sweepBrush = Brush.sweepGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xFFFACC15).copy(alpha = 0.75f),
                                        Color(0xFFFFFDE7).copy(alpha = 0.95f),
                                        Color.Transparent
                                    )
                                )
                                val arcStroke = Stroke(width = 3.2f, cap = StrokeCap.Round)
                                onDrawBehind {
                                    val startAngle = Math.toDegrees(phaseState.value.toDouble()).toFloat()
                                    drawArc(
                                        brush = sweepBrush,
                                        startAngle = startAngle,
                                        sweepAngle = 110f,
                                        useCenter = false,
                                        style = arcStroke
                                    )
                                }
                            }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(size * 0.44f)
                        .drawWithCache {
                            val w = this.size.width
                            val h = this.size.height
                            val boltPath = Path().apply {
                                moveTo(w * 0.58f, h * 0.05f)
                                lineTo(w * 0.22f, h * 0.54f)
                                lineTo(w * 0.49f, h * 0.54f)
                                lineTo(w * 0.38f, h * 0.95f)
                                lineTo(w * 0.78f, h * 0.44f)
                                lineTo(w * 0.52f, h * 0.44f)
                                close()
                            }
                            val glowStroke = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            val fillBrush = Brush.verticalGradient(
                                colors = listOf(Color.White, boltColor, glowColor)
                            )
                            onDrawBehind {
                                val glowStrength = if (streakDays > 0) {
                                    0.32f + 0.16f * kotlin.math.sin(phaseState.value.toDouble()).toFloat()
                                } else {
                                    0.28f
                                }
                                drawPath(
                                    path = boltPath,
                                    color = glowColor.copy(alpha = glowStrength),
                                    style = glowStroke
                                )
                                drawPath(
                                    path = boltPath,
                                    brush = fillBrush
                                )
                            }
                        }
                )

                // Numeric streak pill at bottom edge of the darkened avatar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xD90A0F1D))
                        .border(0.8.dp, glowColor.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 5.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = "$streakDays",
                        color = if (streakDays > 0) Color(0xFFFFF59D) else TextSecondary,
                        fontSize = if (size >= 56.dp) 10.sp else 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (size >= 56.dp) 12.sp else 10.sp
                    )
                }
            }
        }
    }
}

/**
 * Renders user nicknames with optional Premium solid color or 2-color horizontal gradient.
 */
@Composable
fun ColoredNicknameText(
    text: String,
    isPremium: Boolean,
    nickColor1: String,
    nickColor2: String,
    modifier: Modifier = Modifier,
    defaultColor: Color = TextPrimary,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    letterSpacing: TextUnit = TextUnit.Unspecified
) {
    val c1Int = if (isPremium) NickColorPalette.parseColorIntOrNull(nickColor1) else null
    val c2Int = if (isPremium) NickColorPalette.parseColorIntOrNull(nickColor2) else null

    val c1 = c1Int?.let { Color(it) }
    val c2 = c2Int?.let { Color(it) }

    val baseStyle = LocalTextStyle.current.merge(
        TextStyle(
            fontSize = fontSize,
            fontWeight = fontWeight,
            letterSpacing = letterSpacing
        )
    )

    val resolvedStyle = when {
        c1 != null && c2 != null -> baseStyle.copy(
            brush = Brush.horizontalGradient(colors = listOf(c1, c2))
        )
        c1 != null -> baseStyle.copy(color = c1)
        c2 != null -> baseStyle.copy(color = c2)
        else -> baseStyle.copy(color = defaultColor)
    }

    Text(
        text = text,
        style = resolvedStyle,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}

/**
 * Read-only 7-digit referral code display styled like AdminSecurityCodeScreen digit boxes.
 */
@Composable
fun SevenDigitCodeBoxesRow(
    code: String,
    accentColor: Color = GoldCoin,
    modifier: Modifier = Modifier
) {
    val cleanDigits = code.filter { it.isDigit() }.take(7).padEnd(7, '0')
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("referral_code_boxes_row"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        cleanDigits.forEachIndexed { index, ch ->
            if (index == 3) {
                Text(
                    text = "–",
                    color = TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            } else if (index > 0) {
                Spacer(modifier = Modifier.width(4.dp))
            }

            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 46.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(DeepObsidian)
                    .border(1.2.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(11.dp))
                    .testTag("referral_display_slot_$index"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ch.toString(),
                    color = accentColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Interactive 7-digit referral code entry row matching AdminSecurityCodeScreen box styling.
 */
@Composable
fun SevenDigitCodeInputRow(
    onCodeChanged: (String) -> Unit,
    onDone: (String) -> Unit = {},
    accentColor: Color = CyanGlow,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val slots = remember { mutableStateListOf("", "", "", "", "", "", "") }
    val focusRequesters = remember { List(7) { FocusRequester() } }
    var focusedSlot by remember { mutableStateOf(-1) }

    fun notifyChange() {
        onCodeChanged(slots.joinToString(""))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("referral_code_input_row"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        (0 until 7).forEach { index ->
            val value = slots[index]
            val isFocused = focusedSlot == index
            val borderColor = when {
                isFocused -> accentColor
                value.isNotEmpty() -> accentColor.copy(alpha = 0.75f)
                else -> CardBorderSubtle
            }

            if (index == 3) {
                Text(
                    text = "–",
                    color = TextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            } else if (index > 0) {
                Spacer(modifier = Modifier.width(4.dp))
            }

            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 48.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (value.isNotEmpty()) DeepObsidian else CardSurfaceDark)
                    .border(
                        width = if (isFocused) 2.dp else 1.2.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(11.dp)
                    )
                    .clickable { focusRequesters[index].requestFocus() },
                contentAlignment = Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "0",
                        color = TextSecondary.copy(alpha = 0.25f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = { incoming ->
                        if (incoming.isEmpty()) {
                            slots[index] = ""
                            notifyChange()
                            return@BasicTextField
                        }
                        val digits = incoming.filter { it.isDigit() }
                        if (digits.isEmpty()) return@BasicTextField

                        // Support pasting 7-digit code
                        if (digits.length > 1 && incoming != value) {
                            val fillCount = minOf(digits.length, 7 - index)
                            for (offset in 0 until fillCount) {
                                slots[index + offset] = digits[offset].toString()
                            }
                            notifyChange()
                            val nextIdx = index + fillCount
                            if (nextIdx < 7) {
                                focusRequesters[nextIdx].requestFocus()
                            } else {
                                focusManager.clearFocus()
                                onDone(slots.joinToString(""))
                            }
                            return@BasicTextField
                        }

                        val candidate = if (value.isNotEmpty() && digits.length >= 2) {
                            digits.replaceFirst(value, "").lastOrNull() ?: digits.last()
                        } else {
                            digits.last()
                        }
                        if (candidate.isDigit()) {
                            slots[index] = candidate.toString()
                            notifyChange()
                            if (index < 6) {
                                focusRequesters[index + 1].requestFocus()
                            } else {
                                focusManager.clearFocus()
                                onDone(slots.joinToString(""))
                            }
                        }
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(accentColor),
                    textStyle = TextStyle(
                        color = accentColor,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = if (index == 6) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            if (index < 6) focusRequesters[index + 1].requestFocus()
                        },
                        onDone = {
                            focusManager.clearFocus()
                            onDone(slots.joinToString(""))
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequesters[index])
                        .onFocusChanged { state ->
                            if (state.isFocused) focusedSlot = index
                            else if (focusedSlot == index) focusedSlot = -1
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Backspace) {
                                if (slots[index].isEmpty() && index > 0) {
                                    slots[index - 1] = ""
                                    notifyChange()
                                    focusRequesters[index - 1].requestFocus()
                                    true
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        }
                        .testTag("referral_input_slot_$index")
                )
            }
        }
    }
}
