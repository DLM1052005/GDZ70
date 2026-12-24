package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.GroupRemove
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserNoticeType
import com.example.data.model.UserNotification
import com.example.ui.screens.formatWarningDate
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun UserNoticePopupDialog(
    notice: UserNotification,
    totalCount: Int = 1,
    isArchiveView: Boolean = false,
    onAcknowledge: (UserNotification) -> Unit
) {
    val accentColor = when (notice.type) {
        UserNoticeType.WARNING_ISSUED -> GoldCoin
        UserNoticeType.WARNING_REMOVED -> Color(0xFF10B981)
        UserNoticeType.PREMIUM_GRANTED -> GoldCoin
        UserNoticeType.PREMIUM_REVOKED -> Color(0xFFFCA5A5)
        UserNoticeType.MODERATOR_GRANTED -> CyanGlow
        UserNoticeType.MODERATOR_REVOKED -> Color(0xFFFCA5A5)
        UserNoticeType.ADMIN_MESSAGE -> CyanGlow
        UserNoticeType.SUPPORT_REPLY -> CyanGlow
        UserNoticeType.COIN_PURCHASE_REWARD -> GoldCoin
        UserNoticeType.GROUP_REMOVED -> Color(0xFFFCA5A5)
        UserNoticeType.GROUP_ADDED -> Color(0xFF10B981)
        UserNoticeType.REFERRAL_REWARD -> GoldCoin
        UserNoticeType.GIFT_PAYMENT_RECEIVED -> Color(0xFF34D399)
    }

    val iconVector = when (notice.type) {
        UserNoticeType.WARNING_ISSUED -> Icons.Default.Warning
        UserNoticeType.WARNING_REMOVED -> Icons.Default.CheckCircle
        UserNoticeType.PREMIUM_GRANTED -> Icons.Default.Star
        UserNoticeType.PREMIUM_REVOKED -> Icons.Default.StarBorder
        UserNoticeType.MODERATOR_GRANTED -> Icons.Default.Shield
        UserNoticeType.MODERATOR_REVOKED -> Icons.Default.Shield
        UserNoticeType.ADMIN_MESSAGE -> Icons.Default.Mail
        UserNoticeType.SUPPORT_REPLY -> Icons.Default.SupportAgent
        UserNoticeType.COIN_PURCHASE_REWARD -> Icons.Default.MonetizationOn
        UserNoticeType.GROUP_REMOVED -> Icons.Default.GroupRemove
        UserNoticeType.GROUP_ADDED -> Icons.Default.GroupAdd
        UserNoticeType.REFERRAL_REWARD -> Icons.Default.MonetizationOn
        UserNoticeType.GIFT_PAYMENT_RECEIVED -> Icons.Default.CheckCircle
    }

    val kindLabel = when (notice.type) {
        UserNoticeType.WARNING_ISSUED -> "ПРЕДУПРЕЖДЕНИЕ"
        UserNoticeType.WARNING_REMOVED -> "СНЯТИЕ ПРЕДУПРЕЖДЕНИЯ"
        UserNoticeType.PREMIUM_GRANTED -> "СТАТУС PREMIUM"
        UserNoticeType.PREMIUM_REVOKED -> "СТАТУС PREMIUM"
        UserNoticeType.MODERATOR_GRANTED -> "НАЗНАЧЕНИЕ"
        UserNoticeType.MODERATOR_REVOKED -> "ИЗМЕНЕНИЕ РОЛИ"
        UserNoticeType.ADMIN_MESSAGE -> "СООБЩЕНИЕ ОТ АДМИНИСТРАТОРА"
        UserNoticeType.SUPPORT_REPLY -> "ОТВЕТ ПОДДЕРЖКИ"
        UserNoticeType.COIN_PURCHASE_REWARD -> "НАЧИСЛЕНИЕ МОНЕТ"
        UserNoticeType.GROUP_REMOVED -> "ИСКЛЮЧЕНИЕ ИЗ ГРУППЫ"
        UserNoticeType.GROUP_ADDED -> "ДОБАВЛЕНИЕ В ГРУППУ"
        UserNoticeType.REFERRAL_REWARD -> "РЕФЕРАЛЬНАЯ НАГРАДА"
        UserNoticeType.GIFT_PAYMENT_RECEIVED -> "ОПЛАТА ПО ЧЕКУ"
    }

    Dialog(
        onDismissRequest = { onAcknowledge(notice) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(26.dp),
                glowAccentColor = accentColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (totalCount > 1) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CardSurfaceDark)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Новых уведомлений: $totalCount",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        // Glowing Notice Icon
                        Box(
                            modifier = Modifier.size(68.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                accentColor.copy(alpha = 0.34f),
                                                accentColor.copy(alpha = 0.08f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.20f))
                                    .border(1.5.dp, accentColor.copy(alpha = 0.60f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconVector,
                                    contentDescription = kindLabel,
                                    tint = accentColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = kindLabel,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = notice.title,
                            color = TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("user_notice_title")
                        )

                        if (notice.issuedAt.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Дата: ${formatWarningDate(notice.issuedAt)}",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.testTag("user_notice_date")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (notice.message.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardSurfaceDark.copy(alpha = 0.72f))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = notice.message,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.testTag("user_notice_message")
                                )
                            }
                        }

                        if (notice.reason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "ПРИЧИНА",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = notice.reason,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 20.sp,
                                    modifier = Modifier.testTag("user_notice_reason")
                                )
                            }
                        }

                        if (notice.issuedByName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (notice.type == UserNoticeType.ADMIN_MESSAGE) {
                                        "Отправитель: ${notice.issuedByName}"
                                    } else {
                                        "Администратор: ${notice.issuedByName}"
                                    },
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(CardBorderSubtle.copy(alpha = 0.5f))
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { onAcknowledge(notice) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("user_notice_ack_button")
                    ) {
                        Text(
                            text = when {
                                totalCount > 1 -> "Понятно (далее)"
                                isArchiveView -> "Закрыть"
                                else -> "Понятно"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
