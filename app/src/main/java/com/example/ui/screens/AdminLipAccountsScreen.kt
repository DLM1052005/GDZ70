package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.RolePrefixBadge
import com.example.ui.components.UserAvatarView
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.GeoAndWifiHelper
import com.example.util.LipAccountPair
import kotlinx.coroutines.launch

@Composable
fun AdminLipAccountsScreen(
    currentUser: User,
    repository: GdzRepository,
    initialUsersForTest: List<User>? = null,
    onBackToMenu: () -> Unit
) {
    if (!currentUser.isAdmin) {
        onBackToMenu()
        return
    }

    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf(initialUsersForTest ?: emptyList()) }
    var isLoading by remember { mutableStateOf(initialUsersForTest == null) }
    var selectedUserForAudit by remember { mutableStateOf<User?>(null) }

    fun reloadUsers() {
        scope.launch {
            isLoading = true
            users = repository.getUsers("")
            isLoading = false
        }
    }

    LaunchedEffect(currentUser.id) {
        if (initialUsersForTest == null) {
            reloadUsers()
        }
    }

    val wifiUsersCount = remember(users) { users.count { it.knownWifiSsids().isNotEmpty() } }
    val wifiPairs = remember(users) {
        GeoAndWifiHelper.findWifiLipAccountPairs(users)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("admin_lip_accounts_screen")
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToMenu) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад в меню админки",
                        tint = CyanGlow
                    )
                }
                Column {
                    Text(
                        text = "lip-аккаунты",
                        color = TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Поиск клонов по общему Wi-Fi и модели устройства",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            IconButton(
                onClick = { reloadUsers() },
                enabled = !isLoading
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Обновить список",
                    tint = CyanGlow
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LiquidGlassCard(
            glowAccentColor = Color(0xFFEF4444),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Подозрительных пар: ${wifiPairs.size}",
                    color = if (wifiPairs.isNotEmpty()) Color(0xFFFCA5A5) else GeometryEmerald,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("lip_accounts_count_text")
                )
                Text(
                    text = "Профилей с Wi-Fi: $wifiUsersCount из ${users.size}",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CyanGlow)
            }
        } else if (wifiPairs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = GeometryEmerald,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = "Совпадений по Wi-Fi не найдено",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Здесь появляются пары аккаунтов, которые заходили с одной и той же Wi-Fi сети.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(wifiPairs, key = { "${it.userA.id}_${it.userB.id}" }) { pair ->
                    LipAccountPairCard(
                        pair = pair,
                        currentUser = currentUser,
                        onOpenUser = { selectedUserForAudit = it }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(90.dp))
                }
            }
        }
    }

    val openedUser = selectedUserForAudit
    if (openedUser != null) {
        UserAuditDetailDialog(
            currentUser = currentUser,
            targetUser = openedUser,
            repository = repository,
            onDismiss = { selectedUserForAudit = null },
            onUserDataChanged = { updated ->
                users = users.map { if (it.id == updated.id) updated else it }
                if (selectedUserForAudit?.id == updated.id) {
                    selectedUserForAudit = updated
                }
            }
        )
    }
}

@Composable
private fun LipAccountPairCard(
    pair: LipAccountPair,
    currentUser: User,
    onOpenUser: (User) -> Unit
) {
    val accent = if (pair.sameDeviceModel) Color(0xFFEF4444) else Color(0xFFF97316)

    LiquidGlassCard(
        glowAccentColor = accent,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lip_pair_${pair.userA.id}_${pair.userB.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Общий Wi-Fi: ${pair.sharedWifiSsids.joinToString(", ")}",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (pair.sameDeviceModel) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GoldCoin.copy(alpha = 0.20f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Одинаковая модель",
                            color = GoldCoin,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LipPairMemberRow(
                label = "Аккаунт #1",
                user = pair.userA,
                currentUser = currentUser,
                onClick = { onOpenUser(pair.userA) }
            )

            LipPairMemberRow(
                label = "Аккаунт #2",
                user = pair.userB,
                currentUser = currentUser,
                onClick = { onOpenUser(pair.userB) }
            )
        }
    }
}

@Composable
private fun LipPairMemberRow(
    label: String,
    user: User,
    currentUser: User,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("lip_pair_user_${user.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatarView(
            avatarBase64 = user.avatarBase64,
            avatarAccent = user.avatarAccent,
            role = user.role,
            size = 38.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = user.fullName.ifBlank { user.login },
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                RolePrefixBadge(
                    targetRole = user.role,
                    targetHidePrefix = user.hideRolePrefix,
                    viewerIsAdmin = currentUser.isAdmin
                )
            }
            Text(
                text = "@${user.login} • ${user.schoolClass.ifBlank { "—" }} • $label",
                color = CyanGlow,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val wifiLabel = user.lastWifiSsid.ifBlank { "Wi-Fi —" }
            val modelLabel = user.deviceModel.ifBlank { "Модель —" }
            Text(
                text = "$modelLabel • Сеть: $wifiLabel",
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
