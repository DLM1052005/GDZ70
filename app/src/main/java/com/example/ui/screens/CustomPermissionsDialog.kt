package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.User
import com.example.data.model.UserPermissions
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomPermissionsDialog(
    targetUser: User,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (UserPermissions) -> Unit
) {
    var edited by remember(targetUser.id, targetUser.permissionsJson) {
        mutableStateOf(targetUser.effectivePermissions())
    }
    var selectedMainTab by remember { mutableIntStateOf(0) } // 0 = Админка, 1 = Общие
    var selectedAdminSubTab by remember { mutableIntStateOf(0) } // 0 = Действия, 1 = Просмотр профиля
    var cooldownText by remember(targetUser.id, targetUser.permissionsJson) {
        mutableStateOf(targetUser.effectivePermissions().warningCooldownHours.toString())
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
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
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = CyanGlow,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Кастомные права",
                                    color = TextPrimary,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${targetUser.fullName.ifBlank { targetUser.login }} • Активно: ${edited.activePermissionsCount()}",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = { if (!isSaving) onDismiss() },
                            enabled = !isSaving
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Presets Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CyanGlow.copy(alpha = 0.18f))
                                .border(1.dp, CyanGlow.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable(enabled = !isSaving) {
                                    val preset = UserPermissions.moderatorDefault(fastConnect = edited.fastConnect)
                                    edited = preset
                                    cooldownText = preset.warningCooldownHours.toString()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .testTag("perms_preset_moderator"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Пресет Модератора",
                                    color = CyanGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurfaceDark)
                                .clickable(enabled = !isSaving) {
                                    edited = UserPermissions()
                                    cooldownText = "24"
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("perms_preset_clear"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Сбросить всё",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Main 2 Tabs: Админка | Общие
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurfaceDark)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf(
                            Triple(0, "Админка", "perms_tab_admin"),
                            Triple(1, "Общие", "perms_tab_general")
                        )
                        tabs.forEach { (idx, label, tag) ->
                            val isSelected = selectedMainTab == idx
                            val tabAccent = if (idx == 0) GoldCoin else IndigoAura
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) tabAccent.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { selectedMainTab = idx }
                                    .padding(vertical = 9.dp)
                                    .testTag(tag),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) tabAccent else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (selectedMainTab == 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurfaceDark.copy(alpha = 0.7f))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val subTabs = listOf(
                                Triple(0, "Действия и разделы", "perms_subtab_actions"),
                                Triple(1, "Просмотр вкладок ученика", "perms_subtab_views")
                            )
                            subTabs.forEach { (idx, label, tag) ->
                                val selected = selectedAdminSubTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) GoldCoin.copy(alpha = 0.22f) else Color.Transparent)
                                        .clickable { selectedAdminSubTab = idx }
                                        .padding(vertical = 8.dp)
                                        .testTag(tag),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) GoldCoin else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Scrollable permissions list
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (selectedMainTab) {
                            0 -> {
                                // TAB 1: Админка
                                if (selectedAdminSubTab == 0) {
                                    PermissionSwitchTile(
                                        title = "Код",
                                        subtitle = "Поиск владельца по 5-значному защитному коду с фото",
                                        isModeratorDefault = true,
                                        checked = edited.viewSecurityCode,
                                        accentColor = GoldCoin,
                                        testTag = "perm_security_code",
                                        onCheckedChange = { edited = edited.copy(viewSecurityCode = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Список учеников и вся информация",
                                        subtitle = "Доступ к списку участников, балансу, рангу и статусу",
                                        isModeratorDefault = true,
                                        checked = edited.viewUsersList,
                                        accentColor = CyanGlow,
                                        testTag = "perm_view_users",
                                        onCheckedChange = { edited = edited.copy(viewUsersList = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Выдача / снятие Premium",
                                        subtitle = "Управление статусом Premium у других пользователей",
                                        isModeratorDefault = false,
                                        checked = edited.grantPremium,
                                        accentColor = GoldCoin,
                                        testTag = "perm_grant_premium",
                                        onCheckedChange = { edited = edited.copy(grantPremium = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Выдача / снятие Модератора",
                                        subtitle = "Назначение и снятие роли модератора (кроме админа)",
                                        isModeratorDefault = false,
                                        checked = edited.grantModerator,
                                        accentColor = CyanGlow,
                                        testTag = "perm_grant_moderator",
                                        onCheckedChange = { edited = edited.copy(grantModerator = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Выдача бана и разбан",
                                        subtitle = "Временная и постоянная блокировка аккаунтов",
                                        isModeratorDefault = false,
                                        checked = edited.banUsers,
                                        accentColor = Color(0xFFFCA5A5),
                                        testTag = "perm_ban_users",
                                        onCheckedChange = { edited = edited.copy(banUsers = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Выдача / списание монет",
                                        subtitle = "Начисление и убавление монет у пользователей",
                                        isModeratorDefault = false,
                                        checked = edited.manageCoins,
                                        accentColor = GoldCoin,
                                        testTag = "perm_manage_coins",
                                        onCheckedChange = { edited = edited.copy(manageCoins = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Отправка сообщений пользователям",
                                        subtitle = "Личные уведомления-сообщения от имени администрации",
                                        isModeratorDefault = false,
                                        checked = edited.sendUserMessages,
                                        accentColor = CyanGlow,
                                        testTag = "perm_send_user_messages",
                                        onCheckedChange = { edited = edited.copy(sendUserMessages = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Ответы на жалобы (Поддержка)",
                                        subtitle = "Открывает раздел «Жалобы» в Админке (доступно и ученикам)",
                                        isModeratorDefault = true,
                                        checked = edited.answerSupportTickets,
                                        accentColor = CyanGlow,
                                        testTag = "perm_answer_support",
                                        onCheckedChange = { edited = edited.copy(answerSupportTickets = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Доступ к «Тех. раздел» в жалобах",
                                        subtitle = "Просмотр обращений, переданных в технический отдел",
                                        isModeratorDefault = false,
                                        checked = edited.viewTechSupport,
                                        accentColor = IndigoAura,
                                        testTag = "perm_view_tech_support",
                                        onCheckedChange = { edited = edited.copy(viewTechSupport = it) }
                                    )

                                    // Issue Warnings + per-target cooldown config
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CardSurfaceDark.copy(alpha = 0.72f))
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Выдача предупреждений",
                                                        color = TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    ModPresetChip()
                                                }
                                                Text(
                                                    text = "Выдача предов с КД на 1 человека (защита от слива 3/3)",
                                                    color = TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Switch(
                                                checked = edited.issueWarnings,
                                                onCheckedChange = { on ->
                                                    edited = edited.copy(issueWarnings = on)
                                                },
                                                modifier = Modifier.testTag("perm_issue_warnings"),
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = VoidBlack,
                                                    checkedTrackColor = GoldCoin
                                                )
                                            )
                                        }

                                        if (edited.issueWarnings) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Timer,
                                                    contentDescription = null,
                                                    tint = GoldCoin,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "КД на одного человека (ч):",
                                                    color = GoldCoin,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            val cooldownPresets = listOf(
                                                0 to "Без КД",
                                                1 to "1 ч",
                                                6 to "6 ч",
                                                12 to "12 ч",
                                                24 to "24 ч (МОД)",
                                                48 to "48 ч"
                                            )
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                cooldownPresets.forEach { (hrs, label) ->
                                                    val selected = edited.warningCooldownHours == hrs
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(
                                                                if (selected) GoldCoin.copy(alpha = 0.24f)
                                                                else MaterialTheme.colorScheme.background
                                                            )
                                                            .clickable {
                                                                edited = edited.copy(warningCooldownHours = hrs)
                                                                cooldownText = hrs.toString()
                                                            }
                                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                                            .testTag("perm_warn_cd_$hrs")
                                                    ) {
                                                        Text(
                                                            text = label,
                                                            color = if (selected) GoldCoin else TextSecondary,
                                                            fontSize = 11.sp,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            OutlinedTextField(
                                                value = cooldownText,
                                                onValueChange = { raw ->
                                                    val digits = raw.filter { it.isDigit() }.take(4)
                                                    cooldownText = digits
                                                    edited = edited.copy(
                                                        warningCooldownHours = digits.toIntOrNull()?.coerceAtLeast(0) ?: 0
                                                    )
                                                },
                                                label = { Text("Своё КД (часов, 0 = без КД)", fontSize = 11.sp) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("perm_warn_cd_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = GoldCoin,
                                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                                    focusedTextColor = TextPrimary,
                                                    unfocusedTextColor = TextPrimary,
                                                    cursorColor = GoldCoin
                                                )
                                            )
                                        }
                                    }
                                } else {
                                    // Sub-tab: Просмотр вкладок ученика
                                    PermissionSwitchTile(
                                        title = "Просмотр ИИ-чатов",
                                        subtitle = "Вкладка тем и времени общения ученика с ИИ",
                                        isModeratorDefault = false,
                                        checked = edited.viewUserAiChats,
                                        accentColor = GoldCoin,
                                        testTag = "perm_view_user_ai_chats",
                                        onCheckedChange = { edited = edited.copy(viewUserAiChats = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Просмотр предупреждений (Преды)",
                                        subtitle = "Вкладка выданных предупреждений и причин",
                                        isModeratorDefault = true,
                                        checked = edited.viewUserWarnings,
                                        accentColor = Color(0xFFFCA5A5),
                                        testTag = "perm_view_user_warnings",
                                        onCheckedChange = { edited = edited.copy(viewUserWarnings = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Просмотр истории профиля",
                                        subtitle = "Вкладка всех изменений логина, класса, имени и био",
                                        isModeratorDefault = false,
                                        checked = edited.viewUserProfileHistory,
                                        accentColor = IndigoAura,
                                        testTag = "perm_view_user_profile_history",
                                        onCheckedChange = { edited = edited.copy(viewUserProfileHistory = it) }
                                    )

                                    PermissionSwitchTile(
                                        title = "Последний онлайн и история входов",
                                        subtitle = "Значок online, время последнего визита и журнал входов/выходов",
                                        isModeratorDefault = false,
                                        checked = edited.viewUserOnlineHistory,
                                        accentColor = GeometryEmerald,
                                        testTag = "perm_view_user_online",
                                        onCheckedChange = { edited = edited.copy(viewUserOnlineHistory = it) }
                                    )
                                }
                            }

                            else -> {
                                // TAB 3: Общие
                                PermissionSwitchTile(
                                    title = "Тех. режим",
                                    subtitle = "Право включать и настраивать экран технических работ",
                                    isModeratorDefault = false,
                                    checked = edited.toggleMaintenance,
                                    accentColor = GoldCoin,
                                    testTag = "perm_toggle_maintenance",
                                    onCheckedChange = { edited = edited.copy(toggleMaintenance = it) }
                                )

                                PermissionSwitchTile(
                                    title = "FastConnect",
                                    subtitle = "Вход в приложение во время тех. работ с уведомлением сверху",
                                    isModeratorDefault = true,
                                    checked = edited.fastConnect,
                                    accentColor = CyanGlow,
                                    testTag = "perm_fastconnect",
                                    onCheckedChange = { edited = edited.copy(fastConnect = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Выключить «Развёрнутый» режим ИИ",
                                    subtitle = "Право блокировать подробный режим ИИ для всех в Спец.действиях",
                                    isModeratorDefault = false,
                                    checked = edited.toggleAiDetailedMode,
                                    accentColor = CyanGlow,
                                    testTag = "perm_toggle_ai_detailed",
                                    onCheckedChange = { edited = edited.copy(toggleAiDetailedMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Выключить «Краткий» режим ИИ",
                                    subtitle = "Право блокировать краткий режим ИИ для всех в Спец.действиях",
                                    isModeratorDefault = false,
                                    checked = edited.toggleAiBriefMode,
                                    accentColor = GoldCoin,
                                    testTag = "perm_toggle_ai_brief",
                                    onCheckedChange = { edited = edited.copy(toggleAiBriefMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Выключить нейросеть",
                                    subtitle = "Право полностью отключать ИИ для пользователей в Спец.действиях",
                                    isModeratorDefault = false,
                                    checked = edited.toggleAiDisabled,
                                    accentColor = Color(0xFFFCA5A5),
                                    testTag = "perm_toggle_ai_disabled",
                                    onCheckedChange = { edited = edited.copy(toggleAiDisabled = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Новогодний снег",
                                    subtitle = "Право включать и выключать режим снега для всех в Спец.действиях",
                                    isModeratorDefault = false,
                                    checked = edited.toggleSnowMode,
                                    accentColor = CyanGlow,
                                    testTag = "perm_toggle_snow",
                                    onCheckedChange = { edited = edited.copy(toggleSnowMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Хеллоуин режим",
                                    subtitle = "Право включать падающие полупрозрачные тыковки для всех",
                                    isModeratorDefault = false,
                                    checked = edited.toggleHalloweenMode,
                                    accentColor = Color(0xFFFB923C),
                                    testTag = "perm_toggle_halloween",
                                    onCheckedChange = { edited = edited.copy(toggleHalloweenMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Режим лета",
                                    subtitle = "Право включать полупрозрачные волны внизу экрана для всех",
                                    isModeratorDefault = false,
                                    checked = edited.toggleSummerMode,
                                    accentColor = Color(0xFF38BDF8),
                                    testTag = "perm_toggle_summer",
                                    onCheckedChange = { edited = edited.copy(toggleSummerMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Режим весны",
                                    subtitle = "Право включать траву и полупрозрачные листочки внизу для всех",
                                    isModeratorDefault = false,
                                    checked = edited.toggleSpringMode,
                                    accentColor = GeometryEmerald,
                                    testTag = "perm_toggle_spring",
                                    onCheckedChange = { edited = edited.copy(toggleSpringMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Режим осени",
                                    subtitle = "Право включать осенний листопад (10 оттенков) для всех",
                                    isModeratorDefault = false,
                                    checked = edited.toggleAutumnMode,
                                    accentColor = GoldCoin,
                                    testTag = "perm_toggle_autumn",
                                    onCheckedChange = { edited = edited.copy(toggleAutumnMode = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Откл. плавающие тумблеры (ТГ)",
                                    subtitle = "Право принудительно отключать плавающие тумблеры и слайдеры в Mini App",
                                    isModeratorDefault = false,
                                    checked = edited.toggleFloatingMiniApp,
                                    accentColor = CyanGlow,
                                    testTag = "perm_toggle_floating_miniapp",
                                    onCheckedChange = { edited = edited.copy(toggleFloatingMiniApp = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Скрытие вкладки «Фоны»",
                                    subtitle = "Право отключать вкладку фонов и фоны профиля в Спец.действиях",
                                    isModeratorDefault = false,
                                    checked = edited.toggleBgTabDisabled,
                                    accentColor = IndigoAura,
                                    testTag = "perm_toggle_bg_tab",
                                    onCheckedChange = { edited = edited.copy(toggleBgTabDisabled = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Управление моделями ИИ",
                                    subtitle = "Право настраивать названия, тарифы и доступ 4 моделей ИИ",
                                    isModeratorDefault = false,
                                    checked = edited.manageAiModels,
                                    accentColor = CyanGlow,
                                    testTag = "perm_manage_ai_models",
                                    onCheckedChange = { edited = edited.copy(manageAiModels = it) }
                                )

                                PermissionSwitchTile(
                                    title = "Управление подписками и токенами",
                                    subtitle = "Право редактировать цены, скидки, лимиты токенов и фото тарифов",
                                    isModeratorDefault = false,
                                    checked = edited.manageSubscriptions,
                                    accentColor = GoldCoin,
                                    testTag = "perm_manage_subscriptions",
                                    onCheckedChange = { edited = edited.copy(manageSubscriptions = it) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = { onSave(edited) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("perms_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = VoidBlack,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Сохранить права",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModPresetChip() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(GeometryEmerald.copy(alpha = 0.22f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = "MODERATOR",
            color = Color(0xFF34D399),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PermissionSwitchTile(
    title: String,
    subtitle: String,
    isModeratorDefault: Boolean,
    checked: Boolean,
    accentColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurfaceDark.copy(alpha = 0.72f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (isModeratorDefault) {
                    ModPresetChip()
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun PermissionScopeTile(
    title: String,
    subtitle: String,
    isModeratorDefault: Boolean,
    enabled: Boolean,
    allScopeSelected: Boolean,
    ownModBadge: Boolean,
    accentColor: Color,
    switchTestTag: String,
    ownTestTag: String,
    allTestTag: String,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectScope: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurfaceDark.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isModeratorDefault) {
                        ModPresetChip()
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag(switchTestTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = accentColor
                )
            )
        }

        if (enabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (!allScopeSelected) accentColor.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.background
                        )
                        .clickable { onSelectScope(false) }
                        .padding(vertical = 8.dp)
                        .testTag(ownTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (ownModBadge) "Только свои (МОД)" else "Только свои",
                        color = if (!allScopeSelected) accentColor else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (!allScopeSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (allScopeSelected) GoldCoin.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.background
                        )
                        .clickable { onSelectScope(true) }
                        .padding(vertical = 8.dp)
                        .testTag(allTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Все",
                        color = if (allScopeSelected) GoldCoin else TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (allScopeSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
