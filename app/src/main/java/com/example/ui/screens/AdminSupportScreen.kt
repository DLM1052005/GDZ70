package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.RichMathMarkdownText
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

@Composable
fun AdminSupportScreen(
    currentUser: User,
    repository: GdzRepository,
    onBackToMenu: () -> Unit,
    initialTickets: List<SupportTicket>? = null
) {
    val scope = rememberCoroutineScope()
    val hasTechTab = currentUser.canViewTechSupport()
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Жалобы, 1 = Тех. раздел
    var selectedFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }
    var tickets by remember { mutableStateOf(initialTickets ?: emptyList()) }
    var isLoading by remember { mutableStateOf(initialTickets == null) }
    var activeTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var actionNotice by remember { mutableStateOf<String?>(null) }
    var isTogglingNotify by remember { mutableStateOf(false) }

    suspend fun loadTickets() {
        if (initialTickets != null) {
            isLoading = false
            return
        }
        isLoading = true
        val techOnly = hasTechTab && selectedSubTab == 1
        tickets = repository.getSupportTicketsForStaff(
            actor = currentUser,
            techSectionOnly = techOnly,
            statusFilter = selectedFilter
        )
        isLoading = false
    }

    LaunchedEffect(currentUser.id, selectedSubTab, selectedFilter) {
        loadTickets()
    }

    val displayedTickets = remember(tickets, selectedSubTab, selectedFilter, hasTechTab) {
        val tabFiltered = if (hasTechTab && selectedSubTab == 1) {
            tickets.filter { it.status == SupportTicketStatus.TECH_SECTION }
        } else {
            tickets
        }
        val statusFiltered = if (selectedFilter != null) {
            tabFiltered.filter { it.status == selectedFilter }
        } else {
            tabFiltered
        }
        statusFiltered.sortedWith(
            compareByDescending<SupportTicket> { it.authorIsPremium }
                .thenBy {
                    when (it.status) {
                        SupportTicketStatus.PENDING -> 0
                        SupportTicketStatus.IN_REVIEW -> 1
                        else -> 2
                    }
                }
                .thenByDescending { it.id }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToMenu,
                modifier = Modifier.testTag("admin_support_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад в админку", tint = CyanGlow)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Жалобы и поддержка",
                    color = TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (hasTechTab) "Разделы: Жалобы и Тех. раздел" else "Рассмотрение обращений пользователей",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            IconButton(onClick = { scope.launch { loadTickets() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Обновить список", tint = CyanGlow)
            }
        }

        if (hasTechTab) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardSurfaceDark)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val tabs = listOf("Жалобы" to "support_subtab_complaints", "Тех. раздел" to "support_subtab_tech")
                tabs.forEachIndexed { idx, (label, tag) ->
                    val selected = selectedSubTab == idx
                    val accent = if (idx == 1) IndigoAura else CyanGlow
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { selectedSubTab = idx }
                            .padding(vertical = 8.dp)
                            .testTag(tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) accent else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CardSurfaceDark.copy(alpha = 0.85f))
                .border(1.dp, CardBorderSubtle.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("support_notifications_toggle_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (currentUser.notifySupportApp) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                contentDescription = null,
                tint = if (currentUser.notifySupportApp) CyanGlow else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Уведомления о новых жалобах",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = currentUser.notifySupportApp,
                enabled = !isTogglingNotify,
                onCheckedChange = { enabled ->
                    isTogglingNotify = true
                    scope.launch {
                        repository.updateOwnNotificationPrefs(notifySupportApp = enabled)
                        isTogglingNotify = false
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = CyanGlow
                ),
                modifier = Modifier.testTag("support_notifications_switch")
            )
        }

        if (!(hasTechTab && selectedSubTab == 1)) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filterOptions: List<Pair<String, SupportTicketStatus?>> = listOf(
                    "Все (сначала Ожидает)" to null,
                    "Ожидает" to SupportTicketStatus.PENDING,
                    "На рассмотрении" to SupportTicketStatus.IN_REVIEW,
                    "Одобрено" to SupportTicketStatus.APPROVED,
                    "Отказано" to SupportTicketStatus.REJECTED,
                    "Тех. раздел" to SupportTicketStatus.TECH_SECTION
                )
                filterOptions.forEach { (label, statusVal) ->
                    val active = selectedFilter == statusVal
                    val color = statusVal?.let { statusBadgeColor(it) } ?: CyanGlow
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) color.copy(alpha = 0.22f) else CardSurfaceDark)
                            .border(
                                width = 1.dp,
                                color = if (active) color else CardBorderSubtle.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { selectedFilter = statusVal }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("support_filter_${statusVal?.name ?: "ALL"}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (active) color else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!actionNotice.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GoldCoin.copy(alpha = 0.16f))
                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("support_staff_action_notice")
            ) {
                Text(
                    text = actionNotice ?: "",
                    color = GoldCoin,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CyanGlow)
            }
        } else if (displayedTickets.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Обращений в этой категории пока нет.", color = TextSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(displayedTickets, key = { it.id }) { ticket ->
                    val stColor = statusBadgeColor(ticket.status)
                    val isOwnBlockedTicket = !currentUser.isAdmin && ticket.authorId == currentUser.id
                    val isUrgentPremium = ticket.authorIsPremium &&
                        (ticket.status == SupportTicketStatus.PENDING || ticket.status == SupportTicketStatus.IN_REVIEW)
                    LiquidGlassCard(
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(0.dp),
                        glowAccentColor = when {
                            isOwnBlockedTicket -> GoldCoin
                            isUrgentPremium -> Color(0xFFEF4444)
                            ticket.authorIsPremium -> GoldCoin
                            else -> stColor
                        },
                        onClick = {
                            if (isOwnBlockedTicket) {
                                actionNotice = "Модератор не может рассматривать собственную жалобу"
                            } else {
                                actionNotice = null
                                scope.launch {
                                    val res = repository.openSupportTicketForReview(currentUser, ticket)
                                    res.onSuccess { updated ->
                                        tickets = tickets.map { if (it.id == updated.id) updated else it }
                                        activeTicket = updated
                                    }.onFailure { err ->
                                        actionNotice = err.localizedMessage ?: "Не удалось открыть обращение"
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_support_ticket_${ticket.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AnimatedStatusBlurredBackground(
                                status = ticket.status,
                                alphaScale = 0.46f,
                                modifier = Modifier.matchParentSize()
                            )
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isUrgentPremium) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444))
                                            .testTag("support_premium_urgent_badge_${ticket.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "!",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Text(
                                    text = "#${ticket.id} • ${ticket.authorName.ifBlank { ticket.authorLogin }} (${ticket.authorClass})",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ticket.authorIsPremium) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(GoldCoin.copy(alpha = 0.22f))
                                            .border(1.dp, GoldCoin.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "PREMIUM",
                                            color = GoldCoin,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(stColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = ticket.status.displayLabel,
                                        color = stColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = ticket.reasonCategory,
                                color = CyanGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = ticket.userMessage,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isOwnBlockedTicket) {
                                Text(
                                    text = "Ваша жалоба • рассмотрение недоступно",
                                    color = GoldCoin,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("support_own_ticket_locked_${ticket.id}")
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
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    val opened = activeTicket
    if (opened != null) {
        StaffTicketResolutionDialog(
            ticket = opened,
            currentUser = currentUser,
            repository = repository,
            onDismiss = { activeTicket = null },
            onResolved = { updated ->
                tickets = tickets.map { if (it.id == updated.id) updated else it }
                activeTicket = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffTicketResolutionDialog(
    ticket: SupportTicket,
    currentUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit,
    onResolved: (SupportTicket) -> Unit
) {
    val scope = rememberCoroutineScope()
    var replyText by remember(ticket.id) {
        val prefill = ticket.adminReply.removeSuffix(SupportReplyUtils.SIGNATURE).trim()
        mutableStateOf(prefill)
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val isOwnBlockedTicket = !currentUser.isAdmin && ticket.authorId == currentUser.id
    var showAiChatModal by remember { mutableStateOf(false) }
    var hideNickname by remember(ticket.id) { mutableStateOf(false) }

    fun submitResolution(targetStatus: SupportTicketStatus) {
        if (isOwnBlockedTicket) {
            errorMsg = "Модератор не может рассматривать собственную жалобу"
            return
        }
        if (replyText.isBlank()) {
            errorMsg = "Введите текст ответа пользователю (или выберите шаблон)"
            return
        }
        isSaving = true
        errorMsg = null
        scope.launch {
            val res = repository.resolveSupportTicket(
                actor = currentUser,
                ticketId = ticket.id,
                newStatus = targetStatus,
                replyText = replyText,
                ticketAuthorId = ticket.authorId,
                hideNickname = hideNickname
            )
            isSaving = false
            res.onSuccess { onResolved(it) }
                .onFailure { errorMsg = it.localizedMessage ?: "Ошибка сохранения ответа" }
        }
    }

    val stColor = statusBadgeColor(ticket.status)
    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("staff_ticket_fullscreen_${ticket.id}")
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isUrgentPremDlg = ticket.authorIsPremium &&
                        (ticket.status == SupportTicketStatus.PENDING || ticket.status == SupportTicketStatus.IN_REVIEW)
                    if (isUrgentPremDlg) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("!", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Обращение #${ticket.id}",
                                color = TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (ticket.authorIsPremium) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(GoldCoin.copy(alpha = 0.24f))
                                        .border(1.dp, GoldCoin.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("⭐ PREMIUM", color = GoldCoin, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            text = "${ticket.authorName.ifBlank { ticket.authorLogin }} • @${ticket.authorLogin} (${ticket.authorClass})",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(stColor.copy(alpha = 0.25f))
                            .border(1.dp, stColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = ticket.status.displayLabel,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { if (!isSaving) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Причина: ${ticket.reasonCategory}",
                            color = CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CardSurfaceDark.copy(alpha = 0.85f))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = ticket.userMessage,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                        }

                        // Attached Warning card (visible even if staff lacks global viewUserWarnings!)
                        if (ticket.attachedWarningSummary.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GoldCoin.copy(alpha = 0.14f))
                                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                                    .testTag("support_attached_warning_box")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Прикреплённое предупреждение",
                                        color = GoldCoin,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = ticket.attachedWarningSummary,
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // Attached AI chat inspection button (visible even without global viewUserAiChats!)
                        if (ticket.attachedAiChatJson.isNotBlank()) {
                            OutlinedButton(
                                onClick = { showAiChatModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("support_inspect_ai_chat_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = IndigoAura)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Просмотреть чат ИИ: ${ticket.attachedAiChatTitle.ifBlank { "Диалог" }}",
                                    color = IndigoAura,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.45f))

                        Text(
                            text = "Быстрые шаблоны ответа:",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SupportReplyUtils.quickTemplates.forEachIndexed { idx, tpl ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CardSurfaceDark)
                                        .clickable { replyText = tpl }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                        .testTag("support_template_$idx")
                                ) {
                                    Text(tpl, color = CyanGlow, fontSize = 11.sp)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            label = { Text("Ответ пользователю") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_support_reply_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanGlow,
                                unfocusedBorderColor = CardBorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )

                        Text(
                            text = "Автоматическая подпись в конце ответа: ${SupportReplyUtils.SIGNATURE}",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VoidBlack.copy(alpha = 0.42f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .clickable { hideNickname = !hideNickname }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Скрыть свой ник при ответе",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Пользователь увидит «Поддержка GDZai» вместо вашего имени",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = hideNickname,
                                onCheckedChange = { hideNickname = it },
                                modifier = Modifier.testTag("staff_support_hide_nick_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VoidBlack,
                                    checkedTrackColor = CyanGlow
                                )
                            )
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(errorMsg ?: "", color = Color(0xFFEF4444), fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isOwnBlockedTicket) {
                        Text(
                            text = "Модератор не может рассматривать собственную жалобу",
                            color = GoldCoin,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("staff_support_own_ticket_warning")
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { submitResolution(SupportTicketStatus.APPROVED) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.buttonColors(containerColor = GeometryEmerald, contentColor = VoidBlack),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("staff_support_approve_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Одобрено", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Button(
                                onClick = { submitResolution(SupportTicketStatus.REJECTED) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("staff_support_reject_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Отказано", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { submitResolution(SupportTicketStatus.TECH_SECTION) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("staff_support_tech_button")
                        ) {
                            Icon(Icons.Default.Engineering, contentDescription = null, tint = IndigoAura, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Передать в тех. раздел", color = IndigoAura, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

    if (showAiChatModal) {
        val parsedMsgs = remember(ticket.attachedAiChatJson) {
            AiChatSession.messagesFromJson(ticket.attachedAiChatJson)
        }
        Dialog(
            onDismissRequest = { showAiChatModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.84f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.background)
            ) {
                LiquidGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    glowAccentColor = IndigoAura,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ticket.attachedAiChatTitle.ifBlank { "Чат ИИ из жалобы" },
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { showAiChatModal = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(parsedMsgs, key = { it.id }) { m ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CardSurfaceDark.copy(alpha = 0.8f))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (m.role == "user") "Пользователь" else "GDZai ИИ",
                                        color = if (m.role == "user") GoldCoin else CyanGlow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    RichMathMarkdownText(
                                        rawText = m.content,
                                        canViewPythonCode = currentUser.isAdmin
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
