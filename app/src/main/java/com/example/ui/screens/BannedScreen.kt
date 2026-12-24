package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.data.model.User
import com.example.data.model.UserWarning
import com.example.data.repository.GdzRepository
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BanCrimson = Color(0xFFEF4444)
private val BanCrimsonSoft = Color(0xFFFCA5A5)

@Composable
fun BannedScreen(
    currentUser: User,
    repository: GdzRepository,
    initialWarnings: List<UserWarning> = emptyList()
) {
    val scope = rememberCoroutineScope()
    val isThreeWarningsBan = remember(currentUser.banReason, currentUser.warningCount) {
        currentUser.banReason.contains("3/3", ignoreCase = true) || currentUser.warningCount >= 3
    }

    var warnings by remember(currentUser.id, initialWarnings) { mutableStateOf(initialWarnings) }
    var isLoadingWarnings by remember(currentUser.id) {
        mutableStateOf(isThreeWarningsBan && initialWarnings.isEmpty())
    }
    var expandedWarningIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var isRefreshingStatus by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(currentUser.id, isThreeWarningsBan) {
        if (isThreeWarningsBan && initialWarnings.isEmpty()) {
            isLoadingWarnings = true
            warnings = repository.getUserWarnings(currentUser, currentUser.id)
            isLoadingWarnings = false
        }
    }

    LaunchedEffect(currentUser.id, currentUser.banUntilEpochMs) {
        val until = currentUser.banUntilEpochMs ?: return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= until) {
                repository.refreshCurrentUser(force = true)
                break
            }
            delay(15_000L)
        }
    }

    AmbientGlowBackground(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(36.dp))

                // Glowing Glass Shield Emblem
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        BanCrimson.copy(alpha = 0.34f),
                                        BanCrimson.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        BanCrimson.copy(alpha = 0.24f),
                                        CardSurfaceDark.copy(alpha = 0.90f)
                                    )
                                )
                            )
                            .border(1.5.dp, BanCrimson.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Аккаунт заблокирован",
                            tint = BanCrimsonSoft,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Вы забанены",
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("banned_screen_title")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = buildString {
                        append(currentUser.fullName.ifBlank { currentUser.login })
                        if (currentUser.login.isNotBlank()) {
                            append(" (@${currentUser.login})")
                        }
                    },
                    color = TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Main Ban Reason & Duration Card
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    glowAccentColor = BanCrimson,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "ПРИЧИНА БЛОКИРОВКИ",
                            color = BanCrimsonSoft,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = currentUser.banReason.ifBlank { "Нарушение правил сервиса" },
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 23.sp,
                            modifier = Modifier.testTag("banned_reason_text")
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(CardBorderSubtle.copy(alpha = 0.7f))
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "СРОК ДЕЙСТВИЯ",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        val untilMs = currentUser.banUntilEpochMs
                        if (untilMs == null) {
                            Text(
                                text = "Навсегда",
                                color = BanCrimsonSoft,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("banned_duration_text")
                            )
                        } else {
                            Text(
                                text = "До ${formatBanUntilDateTime(untilMs)}",
                                color = GoldCoin,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("banned_duration_text")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatRemainingTime(untilMs - nowMs),
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Expandable Warnings List for 3/3 warnings ban
                if (isThreeWarningsBan) {
                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = GoldCoin,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "История предупреждений (3/3)",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Нажмите на предупреждение, чтобы увидеть дату выдачи и причину",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isLoadingWarnings) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(24.dp))
                        }
                    } else if (warnings.isEmpty()) {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(16.dp),
                            glowAccentColor = GoldCoin,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Блокировка выдана автоматически после 3 предупреждений.",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            warnings.forEachIndexed { index, warning ->
                                val isExpanded = expandedWarningIds.contains(warning.id)
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(16.dp),
                                    glowAccentColor = GoldCoin,
                                    onClick = {
                                        expandedWarningIds = if (isExpanded) {
                                            expandedWarningIds - warning.id
                                        } else {
                                            expandedWarningIds + warning.id
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("banned_warning_item_$index")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(GoldCoin.copy(alpha = 0.20f))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "${index + 1}/3",
                                                        color = GoldCoin,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = "Предупреждение #${index + 1}",
                                                    color = TextPrimary,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }

                                            Icon(
                                                imageVector = if (isExpanded) {
                                                    Icons.Default.KeyboardArrowUp
                                                } else {
                                                    Icons.Default.KeyboardArrowDown
                                                },
                                                contentDescription = if (isExpanded) "Свернуть" else "Раскрыть",
                                                tint = GoldCoin
                                            )
                                        }

                                        AnimatedVisibility(visible = isExpanded) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(1.dp)
                                                        .background(CardBorderSubtle.copy(alpha = 0.5f))
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))

                                                Text(
                                                    text = "Дата выдачи: ${formatWarningDate(warning.issuedAt)}",
                                                    color = CyanGlow,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Причина: ${warning.reason}",
                                                    color = TextPrimary,
                                                    fontSize = 14.sp,
                                                    lineHeight = 20.sp
                                                )
                                                if (warning.issuedByName.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "Выдал: ${warning.issuedByName}",
                                                        color = TextSecondary,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (statusNotice != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = statusNotice ?: "",
                        color = GoldCoin,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        scope.launch {
                            isRefreshingStatus = true
                            statusNotice = null
                            val updated = repository.refreshCurrentUser(force = true)
                            isRefreshingStatus = false
                            if (updated != null && updated.isCurrentlyBanned()) {
                                statusNotice = "Блокировка всё ещё активна"
                            }
                        }
                    },
                    enabled = !isRefreshingStatus,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("banned_refresh_button")
                ) {
                    if (isRefreshingStatus) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = VoidBlack,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Проверить статус",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { repository.logout() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("banned_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выйти из аккаунта", fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

internal fun formatBanUntilDateTime(epochMs: Long): String {
    return TimeUtils.formatEpochMsk(epochMs, "dd.MM.yyyy 'в' HH:mm")
}

internal fun formatRemainingTime(remainingMs: Long): String {
    if (remainingMs <= 0L) return "Срок блокировки истёк"
    val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(1L)
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes % (24L * 60L)) / 60L
    val minutes = totalMinutes % 60L
    val parts = mutableListOf<String>()
    if (days > 0) parts.add("$days дн.")
    if (hours > 0) parts.add("$hours ч.")
    if (days == 0L && minutes > 0) parts.add("$minutes мин.")
    return "Осталось: ${parts.joinToString(" ").ifBlank { "менее 1 мин." }}"
}

internal fun formatWarningDate(rawTimestamp: String): String {
    return TimeUtils.formatServerTimestampMsk(rawTimestamp)
}
