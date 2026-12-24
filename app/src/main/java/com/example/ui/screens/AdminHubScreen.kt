package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class AdminHubSection {
    MENU,
    USERS,
    LIP_ACCOUNTS,
    SECURITY_CODE,
    SHOP,
    SUPPORT,
    SPECIAL_ACTIONS
}

@Composable
fun AdminHubScreen(
    currentUser: User,
    repository: GdzRepository
) {
    var section by remember { mutableStateOf(AdminHubSection.MENU) }

    val canUsers = currentUser.canOpenUsersScreen()
    val canLipAccounts = currentUser.isAdmin
    val canCode = currentUser.canViewSecurityCode()
    val canShop = currentUser.isAdmin
    val canSupport = currentUser.canAnswerSupportTickets()
    val canSpecial = currentUser.canOpenSpecialActionsScreen()

    LaunchedEffect(currentUser, canUsers, canLipAccounts, canCode, canShop, canSupport, canSpecial) {
        if ((section == AdminHubSection.USERS && !canUsers) ||
            (section == AdminHubSection.LIP_ACCOUNTS && !canLipAccounts) ||
            (section == AdminHubSection.SECURITY_CODE && !canCode) ||
            (section == AdminHubSection.SHOP && !canShop) ||
            (section == AdminHubSection.SUPPORT && !canSupport) ||
            (section == AdminHubSection.SPECIAL_ACTIONS && !canSpecial)
        ) {
            section = AdminHubSection.MENU
        }
    }

    BackHandler(enabled = section != AdminHubSection.MENU) {
        section = AdminHubSection.MENU
    }

    val saveableStateHolder = rememberSaveableStateHolder()
    saveableStateHolder.SaveableStateProvider(section) {
        when (section) {
            AdminHubSection.MENU -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Админка",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (currentUser.isAdmin) {
                        "Выберите раздел управления и контроля"
                    } else {
                        "Доступные разделы управления"
                    },
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (canUsers) {
                        AdminMenuTileCard(
                            title = "Ученики",
                            subtitle = if (currentUser.isAdmin) {
                                "Список пользователей, роли, кастомные права, монеты и история"
                            } else {
                                "Список пользователей и доступные инструменты управления"
                            },
                            icon = Icons.Default.People,
                            accentColor = CyanGlow,
                            onClick = { section = AdminHubSection.USERS },
                            modifier = Modifier.testTag("admin_menu_users")
                        )
                    }

                    if (canLipAccounts) {
                        AdminMenuTileCard(
                            title = "lip-аккаунты",
                            subtitle = "Пары аккаунтов с общим Wi-Fi и похожими устройствами",
                            icon = Icons.Default.Wifi,
                            accentColor = Color(0xFFEF4444),
                            onClick = { section = AdminHubSection.LIP_ACCOUNTS },
                            modifier = Modifier.testTag("admin_menu_lip_accounts")
                        )
                    }

                    if (canCode) {
                        AdminMenuTileCard(
                            title = "Код",
                            subtitle = "Поиск владельца по полному или частичному защитному коду с фото",
                            icon = Icons.Default.QrCode2,
                            accentColor = GoldCoin,
                            onClick = { section = AdminHubSection.SECURITY_CODE },
                            modifier = Modifier.testTag("admin_menu_code")
                        )
                    }

                    if (canShop) {
                        AdminMenuTileCard(
                            title = "Магазин",
                            subtitle = "Загрузка статичных, GIF и лимитных фонов профиля (₽ / монеты)",
                            icon = Icons.Default.Storefront,
                            accentColor = GoldCoin,
                            onClick = { section = AdminHubSection.SHOP },
                            modifier = Modifier.testTag("admin_menu_shop")
                        )
                    }

                    if (canSupport) {
                        AdminMenuTileCard(
                            title = "Жалобы",
                            subtitle = if (currentUser.canViewTechSupport()) {
                                "Обращения пользователей, апелляции и Тех. раздел"
                            } else {
                                "Рассмотрение жалоб, апелляций и ответы пользователям"
                            },
                            icon = Icons.Default.SupportAgent,
                            accentColor = Color(0xFF10B981),
                            onClick = { section = AdminHubSection.SUPPORT },
                            modifier = Modifier.testTag("admin_menu_support")
                        )
                    }

                    if (canSpecial) {
                        AdminMenuTileCard(
                            title = "Спец.действия",
                            subtitle = "Технический режим, FastConnect и управление режимами ИИ",
                            icon = Icons.Default.Tune,
                            accentColor = IndigoAura,
                            onClick = { section = AdminHubSection.SPECIAL_ACTIONS },
                            modifier = Modifier.testTag("admin_menu_special_actions")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(90.dp))
            }
        }

        AdminHubSection.USERS -> {
            AdminUsersScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }

        AdminHubSection.LIP_ACCOUNTS -> {
            AdminLipAccountsScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }

        AdminHubSection.SECURITY_CODE -> {
            AdminSecurityCodeScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }

        AdminHubSection.SHOP -> {
            AdminShopScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }

        AdminHubSection.SUPPORT -> {
            AdminSupportScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }

        AdminHubSection.SPECIAL_ACTIONS -> {
            AdminSpecialActionsScreen(
                currentUser = currentUser,
                repository = repository,
                onBackToMenu = { section = AdminHubSection.MENU }
            )
        }
        }
    }
}

@Composable
private fun AdminMenuTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
        glowAccentColor = accentColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.18f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Открыть $title",
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
