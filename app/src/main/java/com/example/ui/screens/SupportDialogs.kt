package com.example.ui.screens

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AiChatSession
import com.example.data.model.SupportReplyUtils
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.model.User
import com.example.data.model.UserWarning
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.launch

sealed class SupportReasonOption {
    abstract val title: String

    data class WarningOption(val warning: UserWarning) : SupportReasonOption() {
        override val title: String = "Предупреждение: ${warning.reason}"
    }

    data class StandardOption(override val title: String) : SupportReasonOption()

    data class AiChatOption(val chat: AiChatSession) : SupportReasonOption() {
        override val title: String = "Чат с ИИ: ${chat.title}"
    }
}

/**
 * Builds dropdown options strictly in requested order:
 * 1) User's warnings AT THE TOP
 * 2) Standard support reasons IN THE MIDDLE
 * 3) Saved AI chats AT THE BOTTOM
 */
fun buildOrderedSupportReasonOptions(
    warnings: List<UserWarning>,
    aiChats: List<AiChatSession>
): List<SupportReasonOption> {
    return buildList {
        warnings.forEach { add(SupportReasonOption.WarningOption(it)) }
        SupportReplyUtils.standardReasons.forEach { add(SupportReasonOption.StandardOption(it)) }
        aiChats.forEach { add(SupportReasonOption.AiChatOption(it)) }
    }
}

internal fun statusBadgeColor(status: SupportTicketStatus): Color = when (status) {
    SupportTicketStatus.PENDING -> Color(0xFF64748B)
    SupportTicketStatus.IN_REVIEW -> Color(0xFF3B82F6)
    SupportTicketStatus.APPROVED -> Color(0xFF10B981)
    SupportTicketStatus.REJECTED -> Color(0xFFEF4444)
    SupportTicketStatus.TECH_SECTION -> Color(0xFF8B5CF6)
}

internal fun statusBackgroundBrush(status: SupportTicketStatus): Brush = when (status) {
    SupportTicketStatus.PENDING -> Brush.verticalGradient(
        listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF1E293B))
    )
    SupportTicketStatus.IN_REVIEW -> Brush.verticalGradient(
        listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF0F172A))
    )
    SupportTicketStatus.APPROVED -> Brush.verticalGradient(
        listOf(Color(0xFF062C22), Color(0xFF065F46), Color(0xFF062C22))
    )
    SupportTicketStatus.REJECTED -> Brush.verticalGradient(
        listOf(Color(0xFF2C0B0E), Color(0xFF7F1D1D), Color(0xFF2C0B0E))
    )
    SupportTicketStatus.TECH_SECTION -> Brush.verticalGradient(
        listOf(Color(0xFF1E1038), Color(0xFF5B21B6), Color(0xFF1E1038))
    )
}

@Composable
internal fun AnimatedStatusBlurredBackground(
    status: SupportTicketStatus,
    modifier: Modifier = Modifier,
    alphaScale: Float = 1f
) {
    val palette = remember(status) {
        when (status) {
            SupportTicketStatus.PENDING -> Triple(Color(0xFF0F172A), Color(0xFF475569), Color(0xFF64748B))
            SupportTicketStatus.IN_REVIEW -> Triple(Color(0xFF08142C), Color(0xFF2563EB), Color(0xFF38BDF8))
            SupportTicketStatus.APPROVED -> Triple(Color(0xFF052018), Color(0xFF10B981), Color(0xFF34D399))
            SupportTicketStatus.REJECTED -> Triple(Color(0xFF23080D), Color(0xFFEF4444), Color(0xFFFB7185))
            SupportTicketStatus.TECH_SECTION -> Triple(Color(0xFF160B2E), Color(0xFF8B5CF6), Color(0xFFC084FC))
        }
    }
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "support_bg_flow")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(
                durationMillis = 8500,
                easing = androidx.compose.animation.core.LinearEasing
            ),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "support_bg_phase"
    )
    val shimmer by inf.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(
                durationMillis = 5600,
                easing = androidx.compose.animation.core.LinearEasing
            ),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "support_bg_shimmer"
    )
    val sAlpha = alphaScale.coerceIn(0.1f, 1f)

    androidx.compose.foundation.Canvas(modifier = modifier.background(palette.first)) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cosP = kotlin.math.cos(phase.toDouble()).toFloat()
        val sinP = kotlin.math.sin(phase.toDouble()).toFloat()

        val c1 = androidx.compose.ui.geometry.Offset(w * (0.28f + 0.22f * cosP), h * (0.22f + 0.14f * sinP))
        val r1 = (w.coerceAtLeast(h) * 0.72f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.second.copy(alpha = 0.56f * sAlpha), palette.second.copy(alpha = 0.18f * sAlpha), Color.Transparent),
                center = c1,
                radius = r1
            ),
            radius = r1,
            center = c1
        )

        val c2 = androidx.compose.ui.geometry.Offset(w * (0.74f - 0.20f * sinP), h * (0.68f + 0.16f * cosP))
        val r2 = (w.coerceAtLeast(h) * 0.68f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.third.copy(alpha = 0.48f * sAlpha), palette.third.copy(alpha = 0.14f * sAlpha), Color.Transparent),
                center = c2,
                radius = r2
            ),
            radius = r2,
            center = c2
        )

        val c3 = androidx.compose.ui.geometry.Offset(w * (0.50f + 0.18f * sinP), h * (0.45f - 0.15f * cosP))
        val r3 = (w.coerceAtLeast(h) * 0.55f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.second.copy(alpha = 0.34f * sAlpha), Color.Transparent),
                center = c3,
                radius = r3
            ),
            radius = r3,
            center = c3
        )

        val sx = w * shimmer
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, palette.third.copy(alpha = 0.16f * sAlpha), Color.Transparent),
                start = androidx.compose.ui.geometry.Offset(sx - w * 0.45f, 0f),
                end = androidx.compose.ui.geometry.Offset(sx + w * 0.45f, h)
            )
        )
    }
}

@Composable
fun UserSupportDialog(
    currentUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit,
    initialWarnings: List<UserWarning>? = null,
    initialAiChats: List<AiChatSession>? = null,
    initialTickets: List<SupportTicket>? = null,
    initialShowCreateForm: Boolean = false,
    initialStandardReason: String? = null,
    initialMessageDraft: String = "",
    enforceByAiFooter: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var myTickets by remember { mutableStateOf(initialTickets ?: emptyList()) }
    var warnings by remember { mutableStateOf(initialWarnings ?: emptyList()) }
    var aiChats by remember { mutableStateOf(initialAiChats ?: emptyList()) }
    var isLoading by remember { mutableStateOf(initialTickets == null) }

    var showCreateForm by remember(initialShowCreateForm) { mutableStateOf(initialShowCreateForm) }
    var selectedOption by remember { mutableStateOf<SupportReasonOption?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var messageInput by remember(initialMessageDraft) { mutableStateOf(initialMessageDraft) }
    var isSubmitting by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var selectedTicketDetail by remember { mutableStateOf<SupportTicket?>(null) }

    val orderedOptions = remember(warnings, aiChats) {
        buildOrderedSupportReasonOptions(warnings, aiChats)
    }

    LaunchedEffect(orderedOptions, initialStandardReason) {
        if (orderedOptions.isNotEmpty() && selectedOption == null) {
            val preferred = if (!initialStandardReason.isNullOrBlank()) {
                orderedOptions.firstOrNull {
                    it is SupportReasonOption.StandardOption &&
                        it.title.equals(initialStandardReason.trim(), ignoreCase = true)
                }
            } else {
                null
            }
            selectedOption = preferred ?: orderedOptions.first()
        }
    }

    suspend fun reloadAll() {
        isLoading = true
        if (initialTickets == null) {
            myTickets = repository.getMySupportTickets()
        }
        if (initialWarnings == null) {
            warnings = repository.getOwnWarningsForSupport(currentUser.id)
        }
        if (initialAiChats == null) {
            aiChats = repository.getAiChats(currentUser.id)
        }
        isLoading = false
    }

    LaunchedEffect(currentUser.id) {
        reloadAll()
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxHeight(0.86f)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(CyanGlow.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.SupportAgent, contentDescription = "Поддержка", tint = CyanGlow, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    text = "Поддержка и жалобы",
                                    color = TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Обращения к администрации (время МСК)",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("support_dialog_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            showCreateForm = !showCreateForm
                            statusNotice = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("support_toggle_create_button")
                    ) {
                        Icon(
                            imageVector = if (showCreateForm) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = null,
                            tint = CyanGlow
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showCreateForm) "Скрыть форму обращения" else "Подать жалобу / обращение",
                            color = CyanGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!statusNotice.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CyanGlow.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(statusNotice ?: "", color = CyanGlow, fontSize = 12.sp)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showCreateForm) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark.copy(alpha = 0.88f))
                                    .border(1.dp, CyanGlow.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "1. Причина обращения",
                                    color = CyanGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(VoidBlack.copy(alpha = 0.55f))
                                            .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                                            .clickable { dropdownExpanded = true }
                                            .padding(horizontal = 12.dp, vertical = 12.dp)
                                            .testTag("support_reason_dropdown_trigger"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedOption?.title ?: "Выберите причину",
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Выбрать причину", tint = CyanGlow)
                                    }

                                    DropdownMenu(
                                        expanded = dropdownExpanded,
                                        onDismissRequest = { dropdownExpanded = false },
                                        modifier = Modifier.fillMaxWidth(0.84f)
                                    ) {
                                        orderedOptions.forEachIndexed { idx, opt ->
                                            val itemColor = when (opt) {
                                                is SupportReasonOption.WarningOption -> GoldCoin
                                                is SupportReasonOption.AiChatOption -> IndigoAura
                                                is SupportReasonOption.StandardOption -> TextPrimary
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        when (opt) {
                                                            is SupportReasonOption.WarningOption -> Icon(
                                                                Icons.Default.Warning,
                                                                contentDescription = null,
                                                                tint = GoldCoin,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            is SupportReasonOption.AiChatOption -> Icon(
                                                                Icons.Default.AutoAwesome,
                                                                contentDescription = null,
                                                                tint = IndigoAura,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            is SupportReasonOption.StandardOption -> Unit
                                                        }
                                                        Text(
                                                            text = opt.title,
                                                            color = itemColor,
                                                            fontSize = 13.sp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    selectedOption = opt
                                                    dropdownExpanded = false
                                                },
                                                modifier = Modifier.testTag("support_reason_option_$idx")
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "2. Опишите ситуацию подробно",
                                    color = CyanGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                OutlinedTextField(
                                    value = messageInput,
                                    onValueChange = { messageInput = it },
                                    placeholder = { Text("Напишите суть жалобы или вопроса...", fontSize = 13.sp) },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("support_message_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CyanGlow,
                                        unfocusedBorderColor = CardBorderSubtle,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    )
                                )

                                if (enforceByAiFooter) {
                                    Text(
                                        text = "При отправке внизу обращения автоматически добавится пометка «by AI».",
                                        color = GoldCoin,
                                        fontSize = 11.sp
                                    )
                                }

                                Button(
                                    onClick = {
                                        val opt = selectedOption ?: return@Button
                                        val cleanMsg = messageInput.trim()
                                        if (cleanMsg.isBlank()) {
                                            statusNotice = "Введите описание проблемы"
                                            return@Button
                                        }
                                        val finalMsg = if (enforceByAiFooter && !cleanMsg.endsWith("by AI", ignoreCase = true)) {
                                            "$cleanMsg\n\nby AI"
                                        } else {
                                            cleanMsg
                                        }
                                        isSubmitting = true
                                        scope.launch {
                                            val warn = (opt as? SupportReasonOption.WarningOption)?.warning
                                            val aiChat = (opt as? SupportReasonOption.AiChatOption)?.chat
                                            val res = repository.createSupportTicket(
                                                reasonCategory = opt.title,
                                                userMessage = finalMsg,
                                                attachedWarning = warn,
                                                attachedAiChat = aiChat
                                            )
                                            isSubmitting = false
                                            res.onSuccess { created ->
                                                myTickets = listOf(created) + myTickets
                                                messageInput = ""
                                                showCreateForm = false
                                                statusNotice = "Обращение #${created.id} отправлено в поддержку"
                                            }.onFailure { err ->
                                                statusNotice = err.localizedMessage ?: "Не удалось отправить обращение"
                                            }
                                        }
                                    },
                                    enabled = !isSubmitting && selectedOption != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("support_submit_button")
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VoidBlack, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Отправить в поддержку", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.45f))

                        Text(
                            text = "Мои обращения (${myTickets.size})",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CyanGlow, modifier = Modifier.size(26.dp))
                            }
                        } else if (myTickets.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardSurfaceDark.copy(alpha = 0.6f))
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("У вас пока нет обращений в поддержку.", color = TextSecondary, fontSize = 13.sp)
                            }
                        } else {
                            myTickets.forEach { ticket ->
                                val stColor = statusBadgeColor(ticket.status)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, stColor.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
                                        .clickable { selectedTicketDetail = ticket }
                                        .testTag("support_my_ticket_${ticket.id}")
                                ) {
                                    AnimatedStatusBlurredBackground(
                                        status = ticket.status,
                                        alphaScale = 0.55f,
                                        modifier = Modifier.matchParentSize()
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(stColor.copy(alpha = 0.22f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = ticket.status.displayLabel,
                                                color = stColor,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (ticket.createdAt.isNotBlank()) {
                                            Text(
                                                text = "${TimeUtils.formatServerTimestampMsk(ticket.createdAt)} МСК",
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }

                                    Text(
                                        text = ticket.reasonCategory,
                                        color = CyanGlow,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = ticket.userMessage,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (ticket.adminReply.isNotBlank()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(stColor.copy(alpha = 0.14f))
                                                .padding(9.dp)
                                        ) {
                                            Text(
                                                text = "Ответ (${ticket.reviewerName.ifBlank { "Поддержка GDZai" }}):",
                                                color = stColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = ticket.adminReply,
                                                color = TextPrimary,
                                                fontSize = 12.sp,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Text(
                                        text = "Нажмите, чтобы открыть полностью",
                                        color = stColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
        }
    }
    }

    val openedTicket = selectedTicketDetail
    if (openedTicket != null) {
        UserSupportTicketDetailDialog(
            ticket = openedTicket,
            onDismiss = { selectedTicketDetail = null }
        )
    }
}

@Composable
private fun UserSupportTicketDetailDialog(
    ticket: SupportTicket,
    onDismiss: () -> Unit
) {
    val stColor = statusBadgeColor(ticket.status)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("support_ticket_detail_fullscreen_${ticket.id}")
        ) {
            AnimatedStatusBlurredBackground(
                status = ticket.status,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Обращение #${ticket.id}",
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (ticket.createdAt.isNotBlank()) {
                            Text(
                                text = "Создано: ${TimeUtils.formatServerTimestampMsk(ticket.createdAt)} МСК",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("support_ticket_detail_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(stColor.copy(alpha = 0.25f))
                        .border(1.dp, stColor.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = ticket.status.displayLabel,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VoidBlack.copy(alpha = 0.45f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Причина: ${ticket.reasonCategory}",
                            color = CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ticket.userMessage,
                            color = TextPrimary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }

                    if (ticket.attachedWarningSummary.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GoldCoin.copy(alpha = 0.16f))
                                .border(1.dp, GoldCoin.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Прикреплённое предупреждение", color = GoldCoin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(ticket.attachedWarningSummary, color = TextPrimary, fontSize = 13.sp)
                        }
                    }

                    if (ticket.attachedAiChatTitle.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(IndigoAura.copy(alpha = 0.18f))
                                .border(1.dp, IndigoAura.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Прикреплённый чат ИИ", color = IndigoAura, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(ticket.attachedAiChatTitle, color = TextPrimary, fontSize = 13.sp)
                        }
                    }

                    if (ticket.adminReply.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(VoidBlack.copy(alpha = 0.52f))
                                .border(1.dp, stColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Ответ (${ticket.reviewerName.ifBlank { "Поддержка GDZai" }}):",
                                color = stColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ticket.adminReply,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = stColor, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Закрыть", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
