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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import android.widget.Toast
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AiChatSession
import com.example.data.model.AiChatSummary
import com.example.data.model.AiMessage
import com.example.data.model.AiResponseMode
import java.util.UUID
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.ForceEditNotificationMode
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.ProfileChangeAudit
import com.example.data.model.SubscriptionTier
import com.example.data.model.TonConstants
import com.example.data.model.User
import com.example.data.model.UserNotification
import com.example.data.model.UserOnlineSession
import com.example.data.model.UserPermissions
import com.example.data.model.UserRole
import com.example.data.model.UserWarning
import com.example.data.repository.GdzRepository
import com.example.ui.components.CroppedProfileBackgroundLayer
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.RolePrefixBadge
import com.example.ui.components.UserAvatarView
import kotlinx.coroutines.delay
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.resolveAvatarAccentColor
import com.example.util.TimeUtils
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun AdminUsersScreen(
    currentUser: User,
    repository: GdzRepository,
    onBackToMenu: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var usersList by remember { mutableStateOf(repository.getCachedUsersSnapshot("")) }
    var isLoading by remember { mutableStateOf(usersList.isEmpty()) }
    val canAccessScreen = currentUser.canOpenUsersScreen()
    val canViewUserInfo = currentUser.canViewUserListInfo()
    val canViewOnlineHistory = currentUser.canViewUserOnlineHistory()

    var selectedUserForAudit by remember { mutableStateOf<User?>(null) }

    fun refreshUsers() {
        if (!canAccessScreen) {
            isLoading = false
            return
        }
        scope.launch {
            if (usersList.isEmpty()) isLoading = true
            val fetched = repository.getUsers(searchQuery)
            if (fetched.isNotEmpty() || repository.hasActiveNetwork()) {
                usersList = fetched
            }
            isLoading = false
        }
    }

    LaunchedEffect(searchQuery, canAccessScreen) {
        if (!canAccessScreen) {
            isLoading = false
            return@LaunchedEffect
        }
        val cached = repository.getCachedUsersSnapshot(searchQuery)
        if (cached.isNotEmpty()) {
            usersList = cached
            isLoading = false
        }
        if (searchQuery.isNotBlank()) {
            delay(220L)
        }
        val fetched = repository.getUsers(searchQuery)
        if (fetched.isNotEmpty() || repository.hasActiveNetwork()) {
            usersList = fetched
        }
        isLoading = false
    }

    val outlineColor = MaterialTheme.colorScheme.outline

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
            if (onBackToMenu != null) {
                IconButton(
                    onClick = onBackToMenu,
                    modifier = Modifier.testTag("admin_users_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад в админку",
                        tint = CyanGlow
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ученики",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (currentUser.isAdmin) {
                        "Полный контроль ролей, кастомных прав, монет, истории и чатов"
                    } else {
                        "Доступные инструменты контроля и просмотра пользователей"
                    },
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        if (!canAccessScreen) {
            Spacer(modifier = Modifier.height(24.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Нет доступа к разделу", color = GoldCoin, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Администратор не выдал права на просмотр или управление учениками.", color = TextSecondary, fontSize = 13.sp)
                }
            }
            return@Column
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Поиск по имени, фамилии, логину или классу...") },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = CyanGlow)
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Очистить", tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_user_search_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanGlow,
                unfocusedBorderColor = outlineColor,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = CyanGlow
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CyanGlow)
            }
        } else if (usersList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Пользователи не найдены", color = TextSecondary, fontSize = 15.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(usersList, key = { it.id }) { user ->
                    UserCardItem(
                        user = user,
                        viewerIsAdmin = currentUser.isAdmin,
                        canViewUserInfo = canViewUserInfo,
                        canViewOnlineHistory = canViewOnlineHistory,
                        onClick = { selectedUserForAudit = user }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    if (selectedUserForAudit != null) {
        UserAuditDetailDialog(
            targetUser = selectedUserForAudit!!,
            currentUser = currentUser,
            repository = repository,
            onDismiss = { selectedUserForAudit = null },
            onUserDataChanged = { updatedUser ->
                selectedUserForAudit = updatedUser
                refreshUsers()
            }
        )
    }
}

@Composable
internal fun UserCardItem(
    user: User,
    viewerIsAdmin: Boolean,
    canViewUserInfo: Boolean,
    canViewOnlineHistory: Boolean = false,
    onClick: () -> Unit
) {
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val avatarColor = resolveAvatarAccentColor(user.avatarAccent)
    val customCount = remember(user.role, user.permissionsJson) {
        if (!user.isAdmin) user.effectivePermissions().activePermissionsCount() else 0
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        onClick = onClick,
        glowAccentColor = avatarColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarView(
                avatarBase64 = user.avatarBase64,
                avatarAccent = user.avatarAccent,
                role = user.role,
                size = 44.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user.fullName.ifBlank { user.login },
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    RolePrefixBadge(
                        targetRole = user.role,
                        targetHidePrefix = user.hideRolePrefix,
                        viewerIsAdmin = viewerIsAdmin
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (user.role) {
                                    UserRole.ADMIN -> Color(0xFFEF4444).copy(alpha = 0.22f)
                                    UserRole.MODERATOR -> Color(0xFF10B981).copy(alpha = 0.22f)
                                    UserRole.STUDENT -> surfaceVariant
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when (user.role) {
                                UserRole.ADMIN -> "ADMIN"
                                UserRole.MODERATOR -> "MODERATOR"
                                UserRole.STUDENT -> "УЧЕНИК"
                            },
                            color = when (user.role) {
                                UserRole.ADMIN -> Color(0xFFFF6B6B)
                                UserRole.MODERATOR -> Color(0xFF34D399)
                                UserRole.STUDENT -> TextSecondary
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (user.isCurrentlyBanned()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEF4444).copy(alpha = 0.24f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "БАН",
                                color = Color(0xFFFCA5A5),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (user.warningCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(GoldCoin.copy(alpha = 0.20f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${user.warningCount}/3",
                                color = GoldCoin,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!user.isAdmin && user.role == UserRole.STUDENT && customCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(IndigoAura.copy(alpha = 0.24f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ПРАВА ($customCount)",
                                color = IndigoAura,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!viewerIsAdmin && user.isAdmin) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Защищён от модерации",
                            tint = GoldCoin,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Класс: ${user.schoolClass}", color = TextSecondary, fontSize = 12.sp)
                    Text(text = "•", color = TextSecondary, fontSize = 12.sp)
                    Text(text = "@${user.login}", color = TextSecondary, fontSize = 12.sp)
                }

                if (canViewOnlineHistory) {
                    Spacer(modifier = Modifier.height(4.dp))
                    if (user.isOnlineNow) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(GeometryEmerald.copy(alpha = 0.20f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                .testTag("user_online_badge_${user.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(GeometryEmerald)
                            )
                            Text(
                                text = "online",
                                color = GeometryEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        val lastSeenLabel = if (user.lastSeenAt.isBlank()) {
                            "Был(а): ещё не входил(а)"
                        } else {
                            "Был(а): ${TimeUtils.formatServerTimestampMsk(user.lastSeenAt)} МСК"
                        }
                        Text(
                            text = lastSeenLabel,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.testTag("user_last_seen_${user.id}")
                        )
                    }
                }
            }

            if (canViewUserInfo) {
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(text = "${user.premiumCoins}", color = GoldCoin, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    val activeTier = user.effectiveSubscriptionTier()
                    if (activeTier != SubscriptionTier.NONE) {
                        Text(text = activeTier.displayName.uppercase(), color = GoldCoin, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private enum class UserAuditTab {
    AI_CHATS,
    WARNINGS,
    NOTIFICATIONS,
    PROFILE_HISTORY,
    ONLINE_HISTORY
}

private fun formatCooldownDuration(ms: Long): String {
    val totalMinutes = ((ms + 59_999L) / 60_000L).coerceAtLeast(1L)
    val hrs = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return if (hrs > 0L) "${hrs} ч ${mins} мин" else "${mins} мин"
}

@Composable
internal fun UserAuditDetailDialog(
    targetUser: User,
    currentUser: User,
    repository: GdzRepository,
    initialOnlineSessions: List<UserOnlineSession>? = null,
    onDismiss: () -> Unit,
    onUserDataChanged: (User) -> Unit
) {
    val scope = rememberCoroutineScope()
    val systemSettings by repository.systemSettings.collectAsState()
    val isProtectedFromModerator = !currentUser.isAdmin && targetUser.isAdmin

    val canViewUserInfo = currentUser.canViewUserListInfo()
    val canViewAiChatsTab = currentUser.canViewUserAiChats()
    val canViewWarningsTab = currentUser.canViewUserWarnings()
    val canViewProfileTab = currentUser.canViewUserProfileHistory()
    val canViewOnlineTab = currentUser.canViewUserOnlineHistory()

    val isSelfTarget = targetUser.id == currentUser.id
    val canGrantPremium = currentUser.canGrantPremium() && (currentUser.isAdmin || (!isSelfTarget && !targetUser.isAdmin))
    val canGrantModerator = currentUser.canGrantModerator() && !isSelfTarget && !targetUser.isAdmin
    val canManageCoins = currentUser.canManageCoins() && (currentUser.isAdmin || (!isSelfTarget && !targetUser.isAdmin))
    val canIssueWarnings = currentUser.canIssueWarnings() && (currentUser.isAdmin || (!isSelfTarget && !targetUser.isModerator))
    val canBanUsers = currentUser.canBanUsers() && (currentUser.isAdmin || (!isSelfTarget && !targetUser.isModerator))
    val canSendMessages = currentUser.canSendUserMessages() && !isSelfTarget && (currentUser.isAdmin || !targetUser.isAdmin)
    val isSanctionBlockedOnModerator = !currentUser.isAdmin && !isSelfTarget && targetUser.role == UserRole.MODERATOR &&
        (currentUser.canIssueWarnings() || currentUser.canBanUsers())
    val isSelfRewardBlocked = !currentUser.isAdmin && isSelfTarget &&
        (currentUser.canGrantPremium() || currentUser.canManageCoins())
    val hasAnyActions = currentUser.isAdmin || canGrantPremium || canGrantModerator || canManageCoins ||
        canIssueWarnings || canBanUsers || canSendMessages || isSanctionBlockedOnModerator || isSelfRewardBlocked

    val availableTabs = remember(
        currentUser.isAdmin,
        canViewAiChatsTab,
        canViewWarningsTab,
        canViewProfileTab,
        canViewOnlineTab
    ) {
        buildList {
            if (canViewAiChatsTab) add(UserAuditTab.AI_CHATS)
            if (canViewWarningsTab) add(UserAuditTab.WARNINGS)
            if (currentUser.isAdmin) add(UserAuditTab.NOTIFICATIONS)
            if (canViewProfileTab) add(UserAuditTab.PROFILE_HISTORY)
            if (canViewOnlineTab) add(UserAuditTab.ONLINE_HISTORY)
        }
    }

    var adminChats by remember { mutableStateOf<List<AiChatSession>>(emptyList()) }
    var modChatSummaries by remember { mutableStateOf<List<AiChatSummary>>(emptyList()) }
    var isLoadingChats by remember { mutableStateOf(canViewAiChatsTab) }

    var liveTargetUser by remember(targetUser.id) { mutableStateOf(targetUser) }
    LaunchedEffect(targetUser) { liveTargetUser = targetUser }

    var profileChanges by remember { mutableStateOf<List<ProfileChangeAudit>>(emptyList()) }
    var isLoadingProfileChanges by remember { mutableStateOf(canViewProfileTab) }

    var onlineSessions by remember { mutableStateOf(initialOnlineSessions ?: emptyList()) }
    var isLoadingOnlineSessions by remember { mutableStateOf(canViewOnlineTab && initialOnlineSessions == null) }

    var warningsList by remember { mutableStateOf<List<UserWarning>>(emptyList()) }
    var isLoadingWarnings by remember { mutableStateOf(canViewWarningsTab || canIssueWarnings) }
    var warningCooldownRemainingMs by remember { mutableLongStateOf(0L) }

    var userNotifications by remember { mutableStateOf<List<UserNotification>>(emptyList()) }
    var isLoadingNotifications by remember { mutableStateOf(currentUser.isAdmin) }
    var noticeToDelete by remember { mutableStateOf<UserNotification?>(null) }

    var selectedTab by remember(availableTabs) { mutableStateOf(availableTabs.firstOrNull()) }
    var openedChatForAdmin by remember { mutableStateOf<AiChatSession?>(null) }

    var showWarnDialog by remember { mutableStateOf(false) }
    var warningToRemove by remember { mutableStateOf<UserWarning?>(null) }
    var showBanDialog by remember { mutableStateOf(false) }
    var showSendMessageDialog by remember { mutableStateOf(false) }
    var showForceEditDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showGrantBackgroundDialog by remember { mutableStateOf(false) }
    var pendingPremiumAction by remember { mutableStateOf<Boolean?>(null) }
    var pendingRoleAction by remember { mutableStateOf<UserRole?>(null) }
    var isModerationBusy by remember { mutableStateOf(false) }

    var customCoinText by remember { mutableStateOf("") }
    var customStreakText by remember(targetUser.streakDays) { mutableStateOf(targetUser.streakDays.toString()) }
    var actionMessage by remember { mutableStateOf<String?>(null) }

    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    LaunchedEffect(targetUser.id, isProtectedFromModerator) {
        if (isProtectedFromModerator) {
            isLoadingChats = false
            isLoadingProfileChanges = false
            isLoadingOnlineSessions = false
            isLoadingWarnings = false
            warningCooldownRemainingMs = 0L
            return@LaunchedEffect
        }
        isLoadingWarnings = canViewWarningsTab || canIssueWarnings
        isLoadingChats = canViewAiChatsTab
        isLoadingProfileChanges = canViewProfileTab
        isLoadingOnlineSessions = canViewOnlineTab && initialOnlineSessions == null

        coroutineScope {
            val warningsJob = if (canViewWarningsTab) {
                async { repository.getUserWarnings(currentUser, targetUser.id) }
            } else null
            val cooldownJob = if (canIssueWarnings && targetUser.id != currentUser.id) {
                async { repository.getWarningCooldownRemainingMs(currentUser, targetUser.id) }
            } else null
            val adminChatsJob = if (canViewAiChatsTab && currentUser.isAdmin) {
                async { repository.getUserAiChatsForAdmin(currentUser, targetUser.id) }
            } else null
            val modChatsJob = if (canViewAiChatsTab && !currentUser.isAdmin) {
                async { repository.getUserAiChatSummariesForModerator(currentUser, targetUser) }
            } else null
            val profileJob = if (canViewProfileTab) {
                async { repository.getUserProfileChanges(currentUser, targetUser.id) }
            } else null
            val sessionsJob = if (canViewOnlineTab && initialOnlineSessions == null) {
                async { repository.getUserOnlineSessions(currentUser, targetUser) }
            } else null
            val noticesJob = if (currentUser.isAdmin) {
                async { repository.getAllUserNotifications(targetUser.id) }
            } else null

            if (warningsJob != null) {
                warningsList = warningsJob.await()
            }
            isLoadingWarnings = false
            warningCooldownRemainingMs = cooldownJob?.await() ?: 0L
            if (adminChatsJob != null) {
                adminChats = adminChatsJob.await()
            }
            if (modChatsJob != null) {
                modChatSummaries = modChatsJob.await()
            }
            isLoadingChats = false
            if (profileJob != null) {
                profileChanges = profileJob.await()
                isLoadingProfileChanges = false
            }
            if (sessionsJob != null) {
                onlineSessions = sessionsJob.await()
                isLoadingOnlineSessions = false
            }
            if (noticesJob != null) {
                userNotifications = noticesJob.await()
                isLoadingNotifications = false
            }
        }
    }

    fun applyCoinDelta(delta: Int) {
        if (!canManageCoins || delta == 0) return
        scope.launch {
            val ok = repository.addCoins(targetUser.id, delta, actor = currentUser)
            if (ok) {
                val newBalance = (targetUser.premiumCoins + delta).coerceAtLeast(0)
                actionMessage = if (delta > 0) {
                    "+$delta монет начислено (баланс: $newBalance)"
                } else {
                    "Списано ${-delta} монет (баланс: $newBalance)"
                }
                onUserDataChanged(targetUser.copy(premiumCoins = newBalance))
            } else {
                actionMessage = "Не удалось обновить баланс монет"
            }
        }
    }

    fun applyStreakDays(newDays: Int) {
        if (!currentUser.isAdmin || isModerationBusy) return
        val safeDays = newDays.coerceIn(0, 100_000)
        isModerationBusy = true
        scope.launch {
            val res = repository.adminSetUserStreakDays(currentUser, targetUser.id, safeDays)
            isModerationBusy = false
            res.onSuccess { updated ->
                customStreakText = updated.streakDays.toString()
                actionMessage = "Серия пользователя установлена: ${updated.streakDays} дн."
                onUserDataChanged(updated)
            }.onFailure { err ->
                actionMessage = err.localizedMessage ?: "Не удалось обновить серию дней"
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatarView(
                                avatarBase64 = targetUser.avatarBase64,
                                avatarAccent = targetUser.avatarAccent,
                                role = targetUser.role,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = targetUser.fullName.ifBlank { targetUser.login },
                                        color = TextPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    RolePrefixBadge(
                                        targetRole = targetUser.role,
                                        targetHidePrefix = targetUser.hideRolePrefix,
                                        viewerIsAdmin = currentUser.isAdmin
                                    )
                                }
                                Text(
                                    text = "@${targetUser.login} • Класс: ${targetUser.schoolClass}",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Moderator cannot access or act on Admin at all
                    if (isProtectedFromModerator) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(GoldCoin.copy(alpha = 0.14f))
                                .padding(18.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Аккаунт администратора защищён",
                                    color = GoldCoin,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Модератор не может изменять параметры администратора, просматривать его историю материалов или список его чатов с ИИ.",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                        return@Column
                    }

                    // Stats summary card (shown only when viewer has user info access)
                    if (canViewUserInfo) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(surfaceVariant)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Ранг", color = TextSecondary, fontSize = 11.sp)
                                Text(
                                    text = when (targetUser.role) {
                                        UserRole.ADMIN -> "Администратор"
                                        UserRole.MODERATOR -> "Модератор"
                                        UserRole.STUDENT -> "Ученик"
                                    },
                                    color = when (targetUser.role) {
                                        UserRole.ADMIN -> GoldCoin
                                        UserRole.MODERATOR -> CyanGlow
                                        UserRole.STUDENT -> TextPrimary
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Баланс", color = TextSecondary, fontSize = 11.sp)
                                Text(
                                    text = "${targetUser.premiumCoins} монет",
                                    color = GoldCoin,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Преды", color = TextSecondary, fontSize = 11.sp)
                                val shownWarns = warningsList.size.coerceAtLeast(targetUser.warningCount)
                                Text(
                                    text = "$shownWarns/3",
                                    color = if (shownWarns > 0) GoldCoin else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Серия", color = TextSecondary, fontSize = 11.sp)
                                Text(
                                    text = "${targetUser.streakDays} дн.",
                                    color = if (targetUser.streakDays > 0) Color(0xFFFFF59D) else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (targetUser.isCurrentlyBanned()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.16f))
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "ПОЛЬЗОВАТЕЛЬ ЗАБАНЕН",
                                            color = Color(0xFFFCA5A5),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Причина: ${targetUser.banReason.ifBlank { "Не указана" }}",
                                        color = TextPrimary,
                                        fontSize = 13.sp
                                    )
                                    val until = targetUser.banUntilEpochMs
                                    Text(
                                        text = if (until == null) {
                                            "Срок: Навсегда"
                                        } else {
                                            "Срок: До ${formatBanUntilDateTime(until)}"
                                        },
                                        color = GoldCoin,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        if (targetUser.bio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "О себе: ${targetUser.bio}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }

                        if (currentUser.isAdmin) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(surfaceVariant)
                                    .padding(12.dp)
                                    .testTag("admin_user_device_info_card"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Устройство ученика (для проверки рефералов)",
                                    color = CyanGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Модель: ${liveTargetUser.deviceModel.ifBlank { "—" }}",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Имя устройства: ${liveTargetUser.deviceCustomName.ifBlank { "—" }}",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "ОС: ${liveTargetUser.deviceOs.ifBlank { "—" }}",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Оболочка: ${liveTargetUser.deviceShell.ifBlank { "—" }}",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                val lastNet = liveTargetUser.lastWifiSsid.ifBlank { "—" }
                                val knownSsids = remember(liveTargetUser.wifiHistoryJson, liveTargetUser.lastWifiSsid) {
                                    liveTargetUser.knownWifiSsids()
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Wifi,
                                        contentDescription = "Wi-Fi",
                                        tint = CyanGlow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Сеть / Wi-Fi: $lastNet",
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.testTag("admin_user_wifi_last_text")
                                    )
                                }
                                if (knownSsids.isNotEmpty()) {
                                    Text(
                                        text = "Все Wi-Fi сети: ${knownSsids.joinToString(", ")}",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.testTag("admin_user_wifi_history_text")
                                    )
                                }
                            }
                        }
                    }

                    // Granular Actions Section
                    if (hasAnyActions) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (currentUser.isAdmin) "Действия Администратора:" else "Доступные действия:",
                            color = CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (canGrantPremium || (canGrantModerator && !targetUser.isAdmin && targetUser.id != currentUser.id)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canGrantPremium) {
                                    val targetHasPrem = targetUser.hasActivePremium()
                                    Button(
                                        onClick = {
                                            pendingPremiumAction = !targetHasPrem
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (targetHasPrem) surfaceVariant else GoldCoin,
                                            contentColor = if (targetHasPrem) GoldCoin else VoidBlack
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (targetHasPrem) "Снять Premium" else "Выдать Premium",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (canGrantModerator && !targetUser.isAdmin && targetUser.id != currentUser.id) {
                                    Button(
                                        onClick = {
                                            pendingRoleAction = if (targetUser.isModerator) {
                                                UserRole.STUDENT
                                            } else {
                                                UserRole.MODERATOR
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (targetUser.isModerator) surfaceVariant else CyanGlow,
                                            contentColor = if (targetUser.isModerator) CyanGlow else VoidBlack
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = if (targetUser.isModerator) "Снять модератора" else "Дать модератора",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (currentUser.isAdmin && !targetUser.isAdmin && targetUser.id != currentUser.id) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val targetPerms = targetUser.effectivePermissions()
                            Button(
                                onClick = { showPermissionsDialog = true },
                                enabled = !isModerationBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IndigoAura.copy(alpha = 0.24f),
                                    contentColor = IndigoAura
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_edit_permissions_button")
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Кастомные права (${targetPerms.activePermissionsCount()})" +
                                        if (targetPerms.fastConnect) " • FastConnect" else "",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (canManageCoins) {
                            Spacer(modifier = Modifier.height(10.dp))

                            // Grant Coins Quick Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Начислить:", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                                listOf(5, 10, 50, 100).forEach { coinAmt ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(GoldCoin.copy(alpha = 0.20f))
                                            .clickable { applyCoinDelta(coinAmt) }
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                            .testTag("admin_add_coins_$coinAmt")
                                    ) {
                                        Text("+$coinAmt", color = GoldCoin, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Subtract Coins Quick Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Списать:", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                                listOf(5, 10, 50, 100).forEach { coinAmt ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFEF4444).copy(alpha = 0.20f))
                                            .clickable { applyCoinDelta(-coinAmt) }
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                            .testTag("admin_sub_coins_$coinAmt")
                                    ) {
                                        Text("-$coinAmt", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Custom coin add / subtract
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customCoinText,
                                    onValueChange = { value ->
                                        customCoinText = value.filter { it.isDigit() }.take(6)
                                    },
                                    placeholder = { Text("Кол-во", fontSize = 12.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_custom_coins_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CyanGlow,
                                        unfocusedBorderColor = outlineColor,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                        cursorColor = CyanGlow
                                    )
                                )
                                Button(
                                    onClick = {
                                        val amt = customCoinText.toIntOrNull()
                                        if (amt != null && amt > 0) {
                                            applyCoinDelta(amt)
                                            customCoinText = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldCoin.copy(alpha = 0.22f),
                                        contentColor = GoldCoin
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("+ Выдать", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        val amt = customCoinText.toIntOrNull()
                                        if (amt != null && amt > 0) {
                                            applyCoinDelta(-amt)
                                            customCoinText = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFEF4444).copy(alpha = 0.22f),
                                        contentColor = Color(0xFFFCA5A5)
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_custom_sub_coins_button")
                                ) {
                                    Text("- Списать", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (currentUser.isAdmin) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Серия активности: ${targetUser.streakDays} дн.",
                                color = Color(0xFFFFF59D),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Быстро:", color = TextSecondary, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                                listOf(
                                    "0 дн." to 0,
                                    "+1" to (targetUser.streakDays + 1),
                                    "+10" to (targetUser.streakDays + 10),
                                    "67" to 67
                                ).forEach { (label, targetDays) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFFACC15).copy(alpha = 0.20f))
                                            .clickable(enabled = !isModerationBusy) { applyStreakDays(targetDays) }
                                            .padding(horizontal = 9.dp, vertical = 6.dp)
                                            .testTag("admin_quick_streak_$label")
                                    ) {
                                        Text(label, color = Color(0xFFFFF59D), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customStreakText,
                                    onValueChange = { value ->
                                        customStreakText = value.filter { it.isDigit() }.take(5)
                                    },
                                    placeholder = { Text("Дни серии", fontSize = 12.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_streak_days_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFFFF59D),
                                        unfocusedBorderColor = outlineColor,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary,
                                        cursorColor = Color(0xFFFFF59D)
                                    )
                                )
                                Button(
                                    onClick = {
                                        val daysVal = customStreakText.toIntOrNull()
                                        if (daysVal != null && daysVal >= 0) {
                                            applyStreakDays(daysVal)
                                        }
                                    },
                                    enabled = !isModerationBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFACC15).copy(alpha = 0.24f),
                                        contentColor = Color(0xFFFFF59D)
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_set_streak_button")
                                ) {
                                    Text("Выдать серию", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (isSelfRewardBlocked) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Выдача Premium и монет самому себе запрещена — доступно только для других пользователей.",
                                color = GoldCoin,
                                fontSize = 11.sp
                            )
                        }

                        if (isSanctionBlockedOnModerator) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Предупреждения и бан модераторов может выдавать только администратор.",
                                color = GoldCoin,
                                fontSize = 11.sp
                            )
                        }

                        if (!targetUser.isAdmin && !isSelfTarget && (canIssueWarnings || canBanUsers)) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val shownWarns = warningsList.size.coerceAtLeast(targetUser.warningCount)
                            val warnCooldownActive = warningCooldownRemainingMs > 0L

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (canIssueWarnings) {
                                    Button(
                                        onClick = { showWarnDialog = true },
                                        enabled = !isModerationBusy && !warnCooldownActive,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldCoin.copy(alpha = 0.22f),
                                            contentColor = GoldCoin
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_warn_user_button")
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (warnCooldownActive) {
                                                "КД ${formatCooldownDuration(warningCooldownRemainingMs)}"
                                            } else {
                                                "Пред ($shownWarns/3)"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (canBanUsers) {
                                    if (targetUser.isCurrentlyBanned()) {
                                        Button(
                                            onClick = {
                                                isModerationBusy = true
                                                scope.launch {
                                                    val ok = repository.unbanUser(currentUser, targetUser.id, clearWarnings = true)
                                                    isModerationBusy = false
                                                    if (ok) {
                                                        warningsList = emptyList()
                                                        actionMessage = "Пользователь разбанен, предупреждения сброшены"
                                                        onUserDataChanged(
                                                            targetUser.copy(
                                                                isBanned = false,
                                                                banReason = "",
                                                                banUntilEpochMs = null,
                                                                warningCount = 0
                                                            )
                                                        )
                                                    } else {
                                                        actionMessage = "Не удалось разбанить пользователя"
                                                    }
                                                }
                                            },
                                            enabled = !isModerationBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF10B981).copy(alpha = 0.24f),
                                                contentColor = Color(0xFF6EE7B7)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_unban_user_button")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Разбанить",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = { showBanDialog = true },
                                            enabled = !isModerationBusy,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFEF4444).copy(alpha = 0.24f),
                                                contentColor = Color(0xFFFCA5A5)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_ban_user_button")
                                        ) {
                                            Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Забанить",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (canIssueWarnings && warnCooldownActive) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Ограничение на выдачу предупреждения этому ученику: осталось ${formatCooldownDuration(warningCooldownRemainingMs)}",
                                    color = GoldCoin,
                                    fontSize = 11.sp
                                )
                            }

                            if (currentUser.isAdmin && warningsList.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        warningToRemove = warningsList.lastOrNull()
                                    },
                                    enabled = !isModerationBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF10B981).copy(alpha = 0.18f),
                                        contentColor = Color(0xFF6EE7B7)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_remove_warn_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Снять предупреждение (${warningsList.size}/3)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (canSendMessages && targetUser.id != currentUser.id && (!targetUser.isAdmin || currentUser.isAdmin)) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { showSendMessageDialog = true },
                                enabled = !isModerationBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanGlow.copy(alpha = 0.22f),
                                    contentColor = CyanGlow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_send_message_button")
                            ) {
                                Icon(Icons.Default.Mail, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Написать сообщение",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (currentUser.isAdmin) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { showGrantBackgroundDialog = true },
                                enabled = !isModerationBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = IndigoAura.copy(alpha = 0.24f),
                                    contentColor = IndigoAura
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_user_grant_bg_button")
                            ) {
                                Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Выдать фон",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { showForceEditDialog = true },
                                enabled = !isModerationBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldCoin.copy(alpha = 0.18f),
                                    contentColor = GoldCoin
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_force_edit_user_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Принудительно изменить данные",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (currentUser.isAdmin || currentUser.canManageSubscriptions()) {
                            val currentPeriod = TimeUtils.currentMskMonth()
                            val todayDate = TimeUtils.todayMskDate()
                            val tier = liveTargetUser.effectiveSubscriptionTier()
                            val usedTokens = liveTargetUser.effectiveTokensUsed(currentPeriod)
                            val totalBudget = liveTargetUser.totalTokenBudget(systemSettings)
                            val usedPhotos = liveTargetUser.effectivePhotosToday(todayDate)
                            val remPhotos = liveTargetUser.remainingDailyPhotos(systemSettings, todayDate)
                            val photoLimitLabel = if (remPhotos == null) "безлимит" else "$usedPhotos/${usedPhotos + remPhotos}"
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceVariant)
                                    .padding(12.dp)
                                    .testTag("admin_user_ai_quota_card"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Лимиты ИИ • Тариф ${tier.displayName}",
                                    color = CyanGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (totalBudget == null) {
                                        "Токены за $currentPeriod: $usedTokens / Безлимит"
                                    } else {
                                        "Токены за $currentPeriod: $usedTokens / $totalBudget (доп: +${liveTargetUser.aiTokensBonus})"
                                    },
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Фото за сегодня: $photoLimitLabel",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Button(
                                    onClick = {
                                        isModerationBusy = true
                                        scope.launch {
                                            val res = repository.adminResetUserAiTokens(currentUser, liveTargetUser.id)
                                            isModerationBusy = false
                                            res.onSuccess { updatedUser ->
                                                liveTargetUser = updatedUser
                                                actionMessage = "Лимит токенов ИИ пользователя сброшен"
                                                onUserDataChanged(updatedUser)
                                            }.onFailure { err ->
                                                actionMessage = err.localizedMessage ?: "Не удалось сбросить лимит токенов"
                                            }
                                        }
                                    },
                                    enabled = !isModerationBusy,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanGlow.copy(alpha = 0.22f),
                                        contentColor = CyanGlow
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_reset_ai_tokens_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Сбросить лимит токенов ИИ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (actionMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(actionMessage ?: "", color = CyanGlow, fontSize = 12.sp)
                    }

                    if (availableTabs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(18.dp))

                        val chatsCount = if (currentUser.isAdmin) adminChats.size else modChatSummaries.size
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_user_audit_tabs_row")
                                .clip(RoundedCornerShape(12.dp))
                                .background(surfaceVariant)
                                .padding(4.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            availableTabs.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val (title, tabColor, tag) = when (tab) {
                                    UserAuditTab.AI_CHATS -> Triple("Чаты ИИ ($chatsCount)", GoldCoin, "admin_user_ai_chats_tab")
                                    UserAuditTab.WARNINGS -> Triple("Преды (${warningsList.size})", Color(0xFFFCA5A5), "admin_user_warnings_tab")
                                    UserAuditTab.NOTIFICATIONS -> Triple("Уведомления (${userNotifications.size})", GoldCoin, "admin_user_notifications_tab")
                                    UserAuditTab.PROFILE_HISTORY -> Triple("Профиль (${profileChanges.size})", IndigoAura, "admin_user_profile_history_tab")
                                    UserAuditTab.ONLINE_HISTORY -> Triple("Онлайн (${onlineSessions.size})", GeometryEmerald, "admin_user_online_tab")
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (isSelected) tabColor.copy(alpha = 0.22f) else Color.Transparent)
                                        .clickable { selectedTab = tab }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag(tag),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        color = if (isSelected) tabColor else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (selectedTab == UserAuditTab.AI_CHATS) {
                        // AI Chats Tab
                        if (isLoadingChats) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(24.dp))
                            }
                        } else if (currentUser.isAdmin) {
                            // Admin: can open and read full chats
                            if (adminChats.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(surfaceVariant)
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("У пользователя пока нет чатов с ИИ", color = TextSecondary, fontSize = 13.sp)
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    adminChats.forEach { chat ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(surfaceVariant)
                                                .clickable { openedChatForAdmin = chat }
                                                .padding(12.dp)
                                                .testTag("admin_open_chat_${chat.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = GoldCoin,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = chat.title,
                                                    color = TextPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "${chat.mode.displayTitle} • ${chat.effectiveMessageCount} сообщ. • ${TimeUtils.formatServerTimestampMsk(chat.updatedAt)}",
                                                    color = TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text(
                                                text = "Открыть",
                                                color = CyanGlow,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Moderator: ONLY topic, mode, and date/time list; cannot open chat!
                            if (modChatSummaries.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(surfaceVariant)
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("У пользователя пока нет чатов с ИИ", color = TextSecondary, fontSize = 13.sp)
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Отображаются только тема и время общения. Содержимое переписки скрыто для модераторов.",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    modChatSummaries.forEach { summary ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(surfaceVariant)
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Содержимое скрыто",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = summary.title,
                                                    color = TextPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Режим: ${summary.mode.displayTitle}",
                                                    color = if (summary.mode == AiResponseMode.BRIEF) GoldCoin else CyanGlow,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text(
                                                text = TimeUtils.formatServerTimestampMsk(summary.updatedAt),
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (selectedTab == UserAuditTab.WARNINGS) {
                        // Warnings & Violations Tab
                        if (isLoadingWarnings) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(24.dp))
                            }
                        } else if (warningsList.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceVariant)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "У пользователя нет активных предупреждений",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                warningsList.forEachIndexed { idx, warning ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(surfaceVariant)
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(GoldCoin.copy(alpha = 0.22f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}/3",
                                                        color = GoldCoin,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = formatWarningDate(warning.issuedAt),
                                                    color = TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = warning.reason,
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            )
                                            if (warning.issuedByName.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Выдал: ${warning.issuedByName}",
                                                    color = TextSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        if (currentUser.isAdmin) {
                                            IconButton(
                                                onClick = {
                                                    warningToRemove = warning
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Снять предупреждение",
                                                    tint = Color(0xFFFCA5A5),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (selectedTab == UserAuditTab.PROFILE_HISTORY) {
                        // Admin-only Profile Settings Change History
                        if (isLoadingProfileChanges) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = IndigoAura, modifier = Modifier.size(24.dp))
                            }
                        } else if (profileChanges.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceVariant)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Пользователь пока не изменял настройки профиля",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                profileChanges.forEach { change ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(surfaceVariant)
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(IndigoAura.copy(alpha = 0.22f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = change.fieldName,
                                                    color = IndigoAura,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = TimeUtils.formatServerTimestampMsk(change.changedAt),
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Было: ${change.oldValue.ifBlank { "—" }}",
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "Стало: ${change.newValue.ifBlank { "—" }}",
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    } else if (selectedTab == UserAuditTab.ONLINE_HISTORY) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(surfaceVariant)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (targetUser.isOnlineNow) {
                                            "Статус: сейчас в сети (online)"
                                        } else if (targetUser.lastSeenAt.isBlank()) {
                                            "Последний визит: ещё не входил(а)"
                                        } else {
                                            "Был(а) в сети: ${TimeUtils.formatServerTimestampMsk(targetUser.lastSeenAt)} МСК"
                                        },
                                        color = if (targetUser.isOnlineNow) GeometryEmerald else TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Все входы и выходы указаны по времени МСК",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (targetUser.isOnlineNow) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(GeometryEmerald.copy(alpha = 0.22f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "online",
                                            color = GeometryEmerald,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (isLoadingOnlineSessions) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = GeometryEmerald, modifier = Modifier.size(24.dp))
                                }
                            } else if (onlineSessions.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(surfaceVariant)
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "История входов в сеть пока пуста",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                onlineSessions.forEachIndexed { idx, session ->
                                    val sessionNumber = onlineSessions.size - idx
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(surfaceVariant)
                                            .padding(12.dp)
                                            .testTag("online_session_item_${session.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (session.isActive) GeometryEmerald.copy(alpha = 0.22f)
                                                        else CyanGlow.copy(alpha = 0.16f)
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = if (session.isActive) "СЕЙЧАС В СЕТИ" else "Сессия #$sessionNumber",
                                                    color = if (session.isActive) GeometryEmerald else CyanGlow,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "В сети: ${TimeUtils.formatDurationRu(session.durationSeconds.toLong())}",
                                                color = GoldCoin,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Зашёл: ${TimeUtils.formatServerTimestampMsk(session.startedAt, includeSeconds = true)} МСК",
                                            color = TextPrimary,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = if (session.isActive) {
                                                "Вышел: ещё в сети"
                                            } else {
                                                "Вышел: ${TimeUtils.formatServerTimestampMsk(session.endedAt, includeSeconds = true)} МСК"
                                            },
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        if (currentUser.isAdmin) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Сеть / Wi-Fi: ${session.wifiSsid.ifBlank { "—" }}",
                                                color = CyanGlow,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.testTag("online_session_wifi_${session.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (selectedTab == UserAuditTab.NOTIFICATIONS && currentUser.isAdmin) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isLoadingNotifications) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(120.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(24.dp))
                                }
                            } else if (userNotifications.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(surfaceVariant)
                                        .padding(20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "У пользователя нет уведомлений в истории",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                userNotifications.forEach { notice ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(surfaceVariant)
                                            .padding(12.dp)
                                            .testTag("admin_user_notice_row_${notice.id}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Notifications,
                                                    contentDescription = null,
                                                    tint = GoldCoin,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = notice.title.ifBlank { notice.type.name },
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            if (notice.message.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = notice.message,
                                                    color = TextSecondary,
                                                    fontSize = 12.sp,
                                                    lineHeight = 16.sp
                                                )
                                            }
                                            if (notice.reason.isNotBlank()) {
                                                Text(
                                                    text = "Причина: ${notice.reason}",
                                                    color = Color(0xFFFCA5A5),
                                                    fontSize = 11.sp
                                                )
                                            }
                                            val senderText = notice.issuedByName.ifBlank { "Система" }
                                            val timeText = TimeUtils.formatServerTimestampMsk(notice.issuedAt)
                                            val seenText = if (notice.isSeen) "Прочитано" else "Не прочитано"
                                            Text(
                                                text = "$senderText • $seenText" + if (timeText.isNotBlank()) " • $timeText МСК" else "",
                                                color = TextSecondary.copy(alpha = 0.8f),
                                                fontSize = 10.sp
                                            )
                                        }
                                        IconButton(
                                            onClick = { noticeToDelete = notice },
                                            modifier = Modifier.testTag("admin_delete_notice_${notice.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Удалить уведомление",
                                                tint = Color(0xFFEF4444)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }

    if (showWarnDialog && canIssueWarnings) {
        IssueWarningDialog(
            targetUser = targetUser,
            currentWarningsCount = warningsList.size.coerceAtLeast(targetUser.warningCount),
            onDismiss = { showWarnDialog = false },
            onConfirm = { reason, notifyUser ->
                showWarnDialog = false
                isModerationBusy = true
                scope.launch {
                    val res = repository.issueWarning(
                        actor = currentUser,
                        targetUser = targetUser,
                        reason = reason,
                        notifyUser = notifyUser
                    )
                    isModerationBusy = false
                    res.onSuccess { updatedUser ->
                        if (canViewWarningsTab) {
                            warningsList = repository.getUserWarnings(currentUser, targetUser.id)
                        }
                        warningCooldownRemainingMs = repository.getWarningCooldownRemainingMs(currentUser, targetUser.id)
                        actionMessage = if (updatedUser.isBanned) {
                            "Выдано 3/3 предупреждений — пользователь автоматически забанен!"
                        } else {
                            "Предупреждение выдано (${updatedUser.warningCount}/3)"
                        }
                        onUserDataChanged(updatedUser)
                    }.onFailure { err ->
                        warningCooldownRemainingMs = repository.getWarningCooldownRemainingMs(currentUser, targetUser.id)
                        actionMessage = err.localizedMessage ?: "Не удалось выдать предупреждение"
                    }
                }
            }
        )
    }

    if (warningToRemove != null && currentUser.isAdmin) {
        val targetWarning = warningToRemove!!
        RemoveWarningDialog(
            targetUser = targetUser,
            warning = targetWarning,
            onDismiss = { warningToRemove = null },
            onConfirm = { removeReason, notifyUser ->
                warningToRemove = null
                isModerationBusy = true
                scope.launch {
                    val ok = repository.deleteUserWarning(
                        actor = currentUser,
                        warningId = targetWarning.id,
                        targetUserId = targetUser.id,
                        notifyUser = notifyUser,
                        reason = removeReason
                    )
                    isModerationBusy = false
                    if (ok) {
                        warningsList = repository.getUserWarnings(currentUser, targetUser.id)
                        val autoUnbanned = targetUser.banReason == "3/3 предупреждений" && warningsList.size < 3
                        actionMessage = if (autoUnbanned) {
                            "Предупреждение снято, бан 3/3 отменён"
                        } else {
                            "Предупреждение снято"
                        }
                        onUserDataChanged(
                            targetUser.copy(
                                warningCount = warningsList.size,
                                isBanned = if (autoUnbanned) false else targetUser.isBanned,
                                banReason = if (autoUnbanned) "" else targetUser.banReason,
                                banUntilEpochMs = if (autoUnbanned) null else targetUser.banUntilEpochMs
                            )
                        )
                    } else {
                        actionMessage = "Не удалось снять предупреждение"
                    }
                }
            }
        )
    }

    if (noticeToDelete != null && currentUser.isAdmin) {
        val deletingNotice = noticeToDelete!!
        LiquidGlassDialogSurface(
            onDismissRequest = { noticeToDelete = null },
            accentGlow = Color(0xFFEF4444)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Удалить уведомление?",
                    color = Color(0xFFEF4444),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Уведомление «${deletingNotice.title.ifBlank { deletingNotice.message.take(40) }}» будет безвозвратно удалено из профиля пользователя.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { noticeToDelete = null }) {
                        Text("Отмена", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            noticeToDelete = null
                            isModerationBusy = true
                            scope.launch {
                                val ok = repository.deleteUserNotificationForAdmin(
                                    actor = currentUser,
                                    targetUserId = targetUser.id,
                                    noticeId = deletingNotice.id
                                )
                                isModerationBusy = false
                                if (ok) {
                                    userNotifications = userNotifications.filterNot { it.id == deletingNotice.id }
                                    actionMessage = "Уведомление удалено из профиля"
                                } else {
                                    actionMessage = "Не удалось удалить уведомление"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.testTag("confirm_delete_user_notice_button")
                    ) {
                        Text("Удалить", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (pendingPremiumAction != null && canGrantPremium) {
        val grantPremium = pendingPremiumAction!!
        if (grantPremium) {
            GrantPremiumConfirmDialog(
                targetUser = targetUser,
                onDismiss = { pendingPremiumAction = null },
                onConfirm = { chosenTier, notifyUser, durationDays, simulatePurchase, simulatedRub ->
                    pendingPremiumAction = null
                    isModerationBusy = true
                    scope.launch {
                        val ok = repository.updateUserPremium(
                            userId = targetUser.id,
                            isPremium = true,
                            notifyUser = notifyUser,
                            actor = currentUser,
                            durationDays = durationDays,
                            simulatePurchase = simulatePurchase,
                            simulatedRubAmount = simulatedRub,
                            subscriptionTier = chosenTier
                        )
                        isModerationBusy = false
                        if (ok) {
                            if (currentUser.isAdmin) {
                                userNotifications = repository.getAllUserNotifications(targetUser.id)
                            }
                            val nextUntil = durationDays?.takeIf { it > 0 }?.let {
                                System.currentTimeMillis() + it.toLong() * 86_400_000L
                            }
                            actionMessage = buildString {
                                append("Подписка ${chosenTier.displayName} выдана")
                                if (durationDays != null && durationDays > 0) append(" на $durationDays дн.") else append(" навсегда")
                                if (simulatePurchase) append(" (с имитацией покупки)")
                            }
                            onUserDataChanged(
                                targetUser.copy(
                                    isPremium = true,
                                    subscriptionTier = chosenTier,
                                    premiumUntilEpochMs = nextUntil
                                )
                            )
                        } else {
                            actionMessage = "Не удалось выдать подписку"
                        }
                    }
                }
            )
        } else {
            NotifyActionConfirmDialog(
                title = "Снять подписку?",
                description = "Подписка будет снята с аккаунта ${targetUser.fullName.ifBlank { targetUser.login }}.",
                confirmLabel = "Снять",
                accentColor = Color(0xFFFCA5A5),
                onDismiss = { pendingPremiumAction = null },
                onConfirm = { notifyUser ->
                    pendingPremiumAction = null
                    isModerationBusy = true
                    scope.launch {
                        val ok = repository.updateUserPremium(
                            userId = targetUser.id,
                            isPremium = false,
                            notifyUser = notifyUser,
                            actor = currentUser,
                            subscriptionTier = SubscriptionTier.NONE
                        )
                        isModerationBusy = false
                        if (ok) {
                            if (currentUser.isAdmin) {
                                userNotifications = repository.getAllUserNotifications(targetUser.id)
                            }
                            actionMessage = "Подписка снята!"
                            onUserDataChanged(
                                targetUser.copy(
                                    isPremium = false,
                                    subscriptionTier = SubscriptionTier.NONE,
                                    premiumUntilEpochMs = null
                                )
                            )
                        } else {
                            actionMessage = "Не удалось снять подписку"
                        }
                    }
                }
            )
        }
    }

    if (pendingRoleAction != null && canGrantModerator) {
        val targetRole = pendingRoleAction!!
        val grantModerator = targetRole == UserRole.MODERATOR
        if (grantModerator) {
            GrantModeratorConfirmDialog(
                targetUser = targetUser,
                onDismiss = { pendingRoleAction = null },
                onConfirm = { notifyUser, grantFastConnect ->
                    pendingRoleAction = null
                    isModerationBusy = true
                    scope.launch {
                        val ok = repository.updateUserRole(
                            userId = targetUser.id,
                            role = targetRole,
                            notifyUser = notifyUser,
                            actor = currentUser,
                            grantFastConnect = grantFastConnect
                        )
                        isModerationBusy = false
                        if (ok) {
                            val newPermsJson = UserPermissions.moderatorDefault(fastConnect = grantFastConnect).toJson()
                            actionMessage = if (grantFastConnect) {
                                "Назначен модератором с FastConnect!"
                            } else {
                                "Назначен модератором!"
                            }
                            onUserDataChanged(targetUser.copy(role = targetRole, permissionsJson = newPermsJson))
                        } else {
                            actionMessage = "Не удалось изменить роль пользователя"
                        }
                    }
                }
            )
        } else {
            NotifyActionConfirmDialog(
                title = "Снять пост Модератора?",
                description = "Полномочия модератора у ${targetUser.fullName.ifBlank { targetUser.login }} будут сняты.",
                confirmLabel = "Снять",
                accentColor = Color(0xFFFCA5A5),
                onDismiss = { pendingRoleAction = null },
                onConfirm = { notifyUser ->
                    pendingRoleAction = null
                    isModerationBusy = true
                    scope.launch {
                        val ok = repository.updateUserRole(
                            userId = targetUser.id,
                            role = targetRole,
                            notifyUser = notifyUser,
                            actor = currentUser,
                            grantFastConnect = false
                        )
                        isModerationBusy = false
                        if (ok) {
                            actionMessage = "Пост модератора снят!"
                            onUserDataChanged(targetUser.copy(role = targetRole, permissionsJson = UserPermissions().toJson()))
                        } else {
                            actionMessage = "Не удалось изменить роль пользователя"
                        }
                    }
                }
            )
        }
    }

    if (showPermissionsDialog && currentUser.isAdmin && !targetUser.isAdmin) {
        CustomPermissionsDialog(
            targetUser = targetUser,
            isSaving = isModerationBusy,
            onDismiss = { showPermissionsDialog = false },
            onSave = { updatedPerms ->
                isModerationBusy = true
                scope.launch {
                    val ok = repository.updateUserPermissions(
                        actor = currentUser,
                        targetUser = targetUser,
                        permissions = updatedPerms
                    )
                    isModerationBusy = false
                    showPermissionsDialog = false
                    if (ok) {
                        actionMessage = "Кастомные права обновлены (${updatedPerms.activePermissionsCount()})"
                        onUserDataChanged(targetUser.copy(permissionsJson = updatedPerms.toJson()))
                    } else {
                        actionMessage = "Не удалось сохранить кастомные права"
                    }
                }
            }
        )
    }

    if (showSendMessageDialog && canSendMessages) {
        SendUserMessageDialog(
            targetUser = targetUser,
            onDismiss = { showSendMessageDialog = false },
            onConfirm = { title, message ->
                showSendMessageDialog = false
                isModerationBusy = true
                scope.launch {
                    val res = repository.sendUserNotificationMessage(
                        actor = currentUser,
                        targetUser = targetUser,
                        message = message,
                        title = title
                    )
                    isModerationBusy = false
                    res.onSuccess {
                        actionMessage = "Сообщение отправлено пользователю!"
                    }.onFailure { err ->
                        actionMessage = err.localizedMessage ?: "Не удалось отправить сообщение"
                    }
                }
            }
        )
    }

    if (showBanDialog && canBanUsers) {
        BanUserDialog(
            targetUser = targetUser,
            onDismiss = { showBanDialog = false },
            onConfirm = { reason, untilMs ->
                showBanDialog = false
                isModerationBusy = true
                scope.launch {
                    val ok = repository.banUser(currentUser, targetUser, reason, untilMs)
                    isModerationBusy = false
                    if (ok) {
                        actionMessage = if (untilMs == null) {
                            "Пользователь забанен навсегда"
                        } else {
                            "Пользователь забанен до ${formatBanUntilDateTime(untilMs)}"
                        }
                        onUserDataChanged(
                            targetUser.copy(
                                isBanned = true,
                                banReason = reason.trim(),
                                banUntilEpochMs = untilMs
                            )
                        )
                    } else {
                        actionMessage = "Не удалось забанить пользователя"
                    }
                }
            }
        )
    }

    if (openedChatForAdmin != null && currentUser.isAdmin) {
        AdminAiChatViewerDialog(
            currentUser = currentUser,
            ownerUser = targetUser,
            chat = openedChatForAdmin!!,
            repository = repository,
            viewerIsAdmin = currentUser.isAdmin,
            onChatUpdated = { updated ->
                openedChatForAdmin = updated
                adminChats = adminChats.map { if (it.id == updated.id) updated else it }
            },
            onDismiss = { openedChatForAdmin = null }
        )
    }

    if (showForceEditDialog && currentUser.isAdmin) {
        AdminForceEditUserDialog(
            targetUser = targetUser,
            onDismiss = { showForceEditDialog = false },
            onConfirm = { login, username, firstName, lastName, schoolClass, bio, clearAvatar, notifyMode ->
                showForceEditDialog = false
                isModerationBusy = true
                scope.launch {
                    val res = repository.adminForceUpdateUser(
                        actor = currentUser,
                        targetUserId = targetUser.id,
                        login = login,
                        chatUsername = username,
                        firstName = firstName,
                        lastName = lastName,
                        schoolClass = schoolClass,
                        bio = bio,
                        clearAvatar = clearAvatar,
                        notificationMode = notifyMode
                    )
                    isModerationBusy = false
                    res.onSuccess { updatedUser ->
                        if (canViewProfileTab) {
                            profileChanges = repository.getUserProfileChanges(currentUser, targetUser.id)
                        }
                        actionMessage = "Данные пользователя принудительно обновлены"
                        onUserDataChanged(updatedUser)
                    }.onFailure { err ->
                        actionMessage = err.localizedMessage ?: "Не удалось обновить данные пользователя"
                    }
                }
            }
        )
    }

    if (showGrantBackgroundDialog && currentUser.isAdmin) {
        AdminGrantBackgroundDialog(
            targetUser = targetUser,
            repository = repository,
            onDismiss = { showGrantBackgroundDialog = false },
            onGranted = { grantedBg ->
                showGrantBackgroundDialog = false
                actionMessage = "Фон «${grantedBg.title}» выдан пользователю @${targetUser.login}"
            }
        )
    }
}

@Composable
private fun AdminGrantBackgroundDialog(
    targetUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit,
    onGranted: (ProfileBackgroundItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog by repository.shopBackgrounds.collectAsState()
    var isLoading by remember { mutableStateOf(false) }
    var busyBgId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(Unit) {
        isLoading = true
        repository.refreshShopBackgrounds(includeInactive = true)
        isLoading = false
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = IndigoAura,
        modifier = Modifier.testTag("admin_grant_bg_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Wallpaper, contentDescription = null, tint = IndigoAura, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Выдать фон пользователю",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${targetUser.fullName.ifBlank { targetUser.login }} (@${targetUser.login})",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            if (isLoading && catalog.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = CyanGlow, strokeWidth = 2.dp)
                }
            } else if (catalog.isEmpty()) {
                Text(
                    text = "В базе пока нет ни одного фона. Сначала добавьте фон в «Магазин фонов».",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(catalog, key = { it.id }) { bg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            ) {
                                CroppedProfileBackgroundLayer(
                                    background = bg,
                                    cropSpec = BackgroundCropSpec(),
                                    modifier = Modifier.fillMaxSize(),
                                    scrimAlpha = 0.15f
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bg.title.ifBlank { "Фон #${bg.id}" },
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    bg.attributeLabels().forEach { lbl ->
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (lbl == "ЛИМИТНЫЙ") GoldCoin.copy(alpha = 0.25f) else CyanGlow.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = lbl,
                                                color = if (lbl == "ЛИМИТНЫЙ") GoldCoin else CyanGlow,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (!bg.isActive) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFEF4444).copy(alpha = 0.25f)) {
                                            Text(
                                                text = "СКРЫТ",
                                                color = Color(0xFFFCA5A5),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    } else if (bg.isScheduledPending()) {
                                        Surface(shape = RoundedCornerShape(4.dp), color = IndigoAura.copy(alpha = 0.3f)) {
                                            Text(
                                                text = "ОТЛОЖЕН",
                                                color = CyanGlow,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    busyBgId = bg.id
                                    scope.launch {
                                        val res = repository.adminGrantBackgroundToUser(targetUser.id, bg.id)
                                        busyBgId = null
                                        res.onSuccess { granted ->
                                            Toast.makeText(context, "Фон «${granted.title}» выдан!", Toast.LENGTH_SHORT).show()
                                            onGranted(granted)
                                        }.onFailure { err ->
                                            Toast.makeText(context, err.localizedMessage ?: "Ошибка выдачи", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = busyBgId == null,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                                modifier = Modifier.testTag("admin_grant_bg_pick_${bg.id}")
                            ) {
                                Text(if (busyBgId == bg.id) "..." else "Выдать", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminForceEditUserDialog(
    targetUser: User,
    onDismiss: () -> Unit,
    onConfirm: (
        login: String,
        chatUsername: String,
        firstName: String,
        lastName: String,
        schoolClass: String,
        bio: String,
        clearAvatar: Boolean,
        notifyMode: ForceEditNotificationMode
    ) -> Unit
) {
    var login by remember { mutableStateOf(targetUser.login) }
    var firstName by remember { mutableStateOf(targetUser.firstName) }
    var lastName by remember { mutableStateOf(targetUser.lastName) }
    var schoolClass by remember { mutableStateOf(targetUser.schoolClass) }
    var bio by remember { mutableStateOf(targetUser.bio) }
    var clearAvatar by remember { mutableStateOf(false) }
    var notifyMode by remember { mutableStateOf(ForceEditNotificationMode.STANDARD) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = GoldCoin,
        modifier = Modifier.testTag("admin_force_edit_dialog")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                Text(
                    text = "Принудительное редактирование",
                    color = GoldCoin,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Админ может изменить данные профиля без ограничения в 3 символа.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = login,
                    onValueChange = {
                        login = it
                        errorText = null
                    },
                    label = { Text("Логин") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_edit_login_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldCoin,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("Имя") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("force_edit_first_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldCoin,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Фамилия") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("force_edit_last_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldCoin,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = schoolClass,
                    onValueChange = { schoolClass = it },
                    label = { Text("Класс") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_edit_class_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldCoin,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("О себе") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("force_edit_bio_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldCoin,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                if (!targetUser.avatarBase64.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                            .clickable { clearAvatar = !clearAvatar }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("force_edit_clear_avatar_checkbox"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = clearAvatar,
                            onCheckedChange = { clearAvatar = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color(0xFFEF4444),
                                checkmarkColor = TextPrimary
                            )
                        )
                        Text(
                            text = "Сбросить аватарку пользователя",
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Режим уведомления пользователя:",
                    color = CyanGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))

                val modes = listOf(
                    Triple(
                        ForceEditNotificationMode.SILENT,
                        "Скрытно (без уведомления)",
                        "force_edit_mode_silent"
                    ),
                    Triple(
                        ForceEditNotificationMode.RULE_VIOLATION,
                        "Нарушение правил GDZai",
                        "force_edit_mode_rule_violation"
                    ),
                    Triple(
                        ForceEditNotificationMode.STANDARD,
                        "Обычное уведомление от администратора",
                        "force_edit_mode_standard"
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.forEach { (mode, label, tag) ->
                        val selected = notifyMode == mode
                        val accent = when (mode) {
                            ForceEditNotificationMode.SILENT -> TextSecondary
                            ForceEditNotificationMode.RULE_VIOLATION -> Color(0xFFFCA5A5)
                            ForceEditNotificationMode.STANDARD -> CyanGlow
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.20f)
                                    else MaterialTheme.colorScheme.background.copy(alpha = 0.50f)
                                )
                                .clickable { notifyMode = mode }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag(tag)
                        ) {
                            Text(
                                text = (if (selected) "● " else "○ ") + label,
                                color = if (selected) accent else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorText ?: "", color = Color(0xFFEF4444), fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleanLogin = login.trim()
                        if (cleanLogin.isEmpty()) {
                            errorText = "Логин не может быть пустым"
                            return@Button
                        }
                        onConfirm(
                            cleanLogin,
                            cleanLogin,
                            firstName.trim(),
                            lastName.trim(),
                            schoolClass.trim().ifBlank { targetUser.schoolClass },
                            bio.trim(),
                            clearAvatar,
                            notifyMode
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldCoin,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier.testTag("force_edit_confirm_button")
                ) {
                    Text("Применить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GrantModeratorConfirmDialog(
    targetUser: User,
    onDismiss: () -> Unit,
    onConfirm: (notifyUser: Boolean, grantFastConnect: Boolean) -> Unit
) {
    var notifyUser by remember { mutableStateOf(true) }
    var grantFastConnect by remember { mutableStateOf(true) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Назначить Модератором?",
                color = CyanGlow,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Пользователь ${targetUser.fullName.ifBlank { targetUser.login }} получит стандартный пресет прав модератора. Вы также можете сразу выдать ему FastConnect (вход при тех. работах).",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                    .clickable { grantFastConnect = !grantFastConnect }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("grant_moderator_fastconnect_checkbox"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = grantFastConnect,
                    onCheckedChange = { grantFastConnect = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = GoldCoin,
                        checkmarkColor = VoidBlack,
                        uncheckedColor = TextSecondary
                    )
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Выдать FastConnect",
                    color = GoldCoin,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            NotifyCheckboxRow(
                checked = notifyUser,
                onCheckedChange = { notifyUser = it },
                accentColor = CyanGlow,
                testTag = "action_notify_checkbox"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(notifyUser, grantFastConnect) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = VoidBlack
                    )
                ) {
                    Text("Назначить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NotifyCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    testTag: String,
    label: String = "Показать уведомление пользователю"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = accentColor,
                checkmarkColor = VoidBlack,
                uncheckedColor = TextSecondary
            )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun IssueWarningDialog(
    targetUser: User,
    currentWarningsCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, notifyUser: Boolean) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var notifyUser by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = GoldCoin
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Предупреждение (${(currentWarningsCount + 1).coerceAtMost(3)}/3)",
                color = GoldCoin,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (currentWarningsCount >= 2) {
                    "Это 3-е предупреждение для ${targetUser.fullName.ifBlank { targetUser.login }}. После выдачи аккаунт будет автоматически забанен по причине «3/3 предупреждений»."
                } else {
                    "Укажите причину предупреждения для ${targetUser.fullName.ifBlank { targetUser.login }}. При 3/3 предупреждений сработает автобан."
                },
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = {
                    reason = it
                    errorText = null
                },
                label = { Text("Причина предупреждения") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("warn_reason_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldCoin,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = GoldCoin
                )
            )
            if (currentWarningsCount < 2) {
                Spacer(modifier = Modifier.height(10.dp))
                NotifyCheckboxRow(
                    checked = notifyUser,
                    onCheckedChange = { notifyUser = it },
                    accentColor = GoldCoin,
                    testTag = "warn_notify_checkbox"
                )
            }
            if (errorText != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(errorText ?: "", color = Color(0xFFEF4444), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (reason.isBlank()) {
                            errorText = "Обязательно укажите причину"
                        } else {
                            onConfirm(reason.trim(), notifyUser)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldCoin,
                        contentColor = VoidBlack
                    )
                ) {
                    Text("Выдать", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RemoveWarningDialog(
    targetUser: User,
    warning: UserWarning,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, notifyUser: Boolean) -> Unit
) {
    var comment by remember { mutableStateOf("") }
    var notifyUser by remember { mutableStateOf(true) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = GeometryEmerald
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Снять предупреждение?",
                color = Color(0xFF6EE7B7),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Пользователь: ${targetUser.fullName.ifBlank { targetUser.login }}",
                color = TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                    .padding(10.dp)
            ) {
                Column {
                    Text(
                        text = "Дата: ${formatWarningDate(warning.issuedAt)}",
                        color = GoldCoin,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Причина: ${warning.reason}",
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                label = { Text("Причина / комментарий снятия (необязательно)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remove_warn_reason_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF6EE7B7),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = Color(0xFF6EE7B7)
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            NotifyCheckboxRow(
                checked = notifyUser,
                onCheckedChange = { notifyUser = it },
                accentColor = Color(0xFF10B981),
                testTag = "remove_warn_notify_checkbox"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(comment.trim(), notifyUser) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = VoidBlack
                    )
                ) {
                    Text("Снять", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NotifyActionConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (notifyUser: Boolean) -> Unit
) {
    var notifyUser by remember { mutableStateOf(true) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = accentColor
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = accentColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            NotifyCheckboxRow(
                checked = notifyUser,
                onCheckedChange = { notifyUser = it },
                accentColor = accentColor,
                testTag = "action_notify_checkbox"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirm(notifyUser) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = VoidBlack
                    )
                ) {
                    Text(confirmLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GrantPremiumConfirmDialog(
    targetUser: User,
    onDismiss: () -> Unit,
    onConfirm: (tier: SubscriptionTier, notifyUser: Boolean, durationDays: Int?, simulatePurchase: Boolean, simulatedRub: Double?) -> Unit
) {
    var selectedTier by remember {
        mutableStateOf(
            when (targetUser.effectiveSubscriptionTier()) {
                SubscriptionTier.PLUS -> SubscriptionTier.PLUS
                else -> SubscriptionTier.ULTRA
            }
        )
    }
    var notifyUser by remember { mutableStateOf(true) }
    var isPermanent by remember { mutableStateOf(false) }
    var selectedDaysText by remember { mutableStateOf("30") }
    var simulatePurchase by remember { mutableStateOf(false) }
    var simulatedRubText by remember { mutableStateOf("") }

    val parsedDays = if (isPermanent) null else selectedDaysText.toIntOrNull()?.takeIf { it > 0 }
    val defaultRub = if (selectedTier == SubscriptionTier.PLUS) 99.0 else TonConstants.DEFAULT_30D_RUB
    val resolvedRub = simulatedRubText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0.0 } ?: defaultRub

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = if (selectedTier == SubscriptionTier.PLUS) CyanGlow else GoldCoin
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Выдать подписку",
                color = if (selectedTier == SubscriptionTier.PLUS) CyanGlow else GoldCoin,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Пользователь: ${targetUser.fullName.ifBlank { targetUser.login }}",
                color = TextSecondary,
                fontSize = 13.sp
            )

            Text(
                text = "Тариф подписки:",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(SubscriptionTier.PLUS, SubscriptionTier.ULTRA).forEach { tierOpt ->
                    val active = selectedTier == tierOpt
                    val tierColor = if (tierOpt == SubscriptionTier.PLUS) CyanGlow else GoldCoin
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) tierColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, if (active) tierColor else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .clickable { selectedTier = tierOpt }
                            .padding(vertical = 9.dp)
                            .testTag("grant_tier_${tierOpt.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tierOpt.displayName,
                            color = if (active) tierColor else TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Text(
                text = "Срок действия:",
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(null to "Навсегда", 1 to "1 дн.", 3 to "3 дн.", 7 to "7 дн.", 10 to "10 дн.", 30 to "30 дн.").forEach { (daysOpt, label) ->
                    val active = (daysOpt == null && isPermanent) || (daysOpt != null && !isPermanent && selectedDaysText == daysOpt.toString())
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) GoldCoin.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, if (active) GoldCoin else Color.White.copy(alpha = 0.14f), RoundedCornerShape(9.dp))
                            .clickable {
                                if (daysOpt == null) {
                                    isPermanent = true
                                } else {
                                    isPermanent = false
                                    selectedDaysText = daysOpt.toString()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("grant_premium_preset_${daysOpt ?: "perm"}")
                    ) {
                        Text(
                            text = label,
                            color = if (active) GoldCoin else TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (!isPermanent) {
                OutlinedTextField(
                    value = selectedDaysText,
                    onValueChange = { selectedDaysText = it.filter { c -> c.isDigit() } },
                    label = { Text("Количество дней (временно)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_premium_days_input")
                )
            }

            NotifyCheckboxRow(
                checked = simulatePurchase,
                onCheckedChange = { simulatePurchase = it },
                label = "Имитировать покупку (как будто купил сам)",
                accentColor = CyanGlow,
                testTag = "grant_premium_simulate_checkbox"
            )

            if (simulatePurchase) {
                Text(
                    text = "Пользователь увидит анимацию успешной покупки со звуком и уведомление без упоминания администратора.",
                    color = CyanGlow,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                OutlinedTextField(
                    value = simulatedRubText,
                    onValueChange = { simulatedRubText = it },
                    label = { Text("Сумма в чеке (₽)") },
                    placeholder = { Text(PremiumPricingCalculator.formatRub(defaultRub)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_premium_sim_rub_input")
                )
            } else {
                NotifyCheckboxRow(
                    checked = notifyUser,
                    onCheckedChange = { notifyUser = it },
                    accentColor = GoldCoin,
                    testTag = "action_notify_checkbox"
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val effectiveDays = if (isPermanent) null else (parsedDays ?: 30)
                        onConfirm(
                            selectedTier,
                            notifyUser || simulatePurchase,
                            effectiveDays,
                            simulatePurchase,
                            if (simulatePurchase) resolvedRub else null
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTier == SubscriptionTier.PLUS) CyanGlow else GoldCoin,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier.testTag("grant_premium_confirm_button")
                ) {
                    Text("Выдать ${selectedTier.displayName}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun SendUserMessageDialog(
    targetUser: User,
    onDismiss: () -> Unit,
    onConfirm: (title: String, message: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Mail, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(22.dp))
                Text(
                    text = "Сообщение пользователю",
                    color = CyanGlow,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Получатель: ${targetUser.fullName.ifBlank { targetUser.login }} (@${targetUser.login})",
                color = TextSecondary,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                label = { Text("Тема (необязательно)") },
                placeholder = { Text("Например: Важное объявление") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("send_user_message_title_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CyanGlow
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    errorText = null
                },
                label = { Text("Текст сообщения") },
                placeholder = { Text("Введите текст уведомления...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("send_user_message_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanGlow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CyanGlow
                )
            )
            if (errorText != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(errorText ?: "", color = Color(0xFFEF4444), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleanMsg = message.trim()
                        if (cleanMsg.isBlank()) {
                            errorText = "Введите текст сообщения"
                        } else {
                            onConfirm(title.trim(), cleanMsg)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier.testTag("send_user_message_confirm")
                ) {
                    Text("Отправить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BanUserDialog(
    targetUser: User,
    onDismiss: () -> Unit,
    onConfirm: (reason: String, banUntilEpochMs: Long?) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var isPermanent by remember { mutableStateOf(true) }
    var hoursText by remember { mutableStateOf("24") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val presets = listOf(
        1 to "1 ч",
        12 to "12 ч",
        24 to "1 д",
        72 to "3 д",
        168 to "7 д",
        720 to "30 д"
    )

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = Color(0xFFEF4444)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Забанить пользователя",
                color = Color(0xFFFCA5A5),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Аккаунт: ${targetUser.fullName.ifBlank { targetUser.login }} (@${targetUser.login})",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorText = null
                    },
                    label = { Text("Причина бана") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ban_reason_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFEF4444),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Color(0xFFEF4444)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text("Срок бана:", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isPermanent) Color(0xFFEF4444).copy(alpha = 0.28f)
                                else MaterialTheme.colorScheme.background
                            )
                            .clickable { isPermanent = true }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Навсегда",
                            color = if (isPermanent) Color(0xFFFCA5A5) else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (!isPermanent) GoldCoin.copy(alpha = 0.24f)
                                else MaterialTheme.colorScheme.background
                            )
                            .clickable { isPermanent = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "На время",
                            color = if (!isPermanent) GoldCoin else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (!isPermanent) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (hrs, label) ->
                            val selected = hoursText == hrs.toString()
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) GoldCoin.copy(alpha = 0.28f)
                                        else MaterialTheme.colorScheme.background
                                    )
                                    .clickable {
                                        hoursText = hrs.toString()
                                        errorText = null
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) GoldCoin else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { value ->
                            hoursText = value.filter { it.isDigit() }.take(5)
                            errorText = null
                        },
                        label = { Text("Длительность (в часах)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldCoin,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = GoldCoin
                        )
                    )
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(errorText ?: "", color = Color(0xFFEF4444), fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleanReason = reason.trim()
                        if (cleanReason.isBlank()) {
                            errorText = "Укажите причину бана"
                            return@Button
                        }
                        if (isPermanent) {
                            onConfirm(cleanReason, null)
                        } else {
                            val hours = hoursText.toLongOrNull()
                            if (hours == null || hours <= 0L) {
                                errorText = "Укажите длительность в часах (> 0)"
                                return@Button
                            }
                            val untilMs = System.currentTimeMillis() + hours * 3_600_000L
                            onConfirm(cleanReason, untilMs)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = TextPrimary
                    )
                ) {
                    Text("Забанить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun AdminAiChatViewerDialog(
    currentUser: User,
    ownerUser: User,
    chat: AiChatSession,
    repository: GdzRepository,
    viewerIsAdmin: Boolean = true,
    onChatUpdated: (AiChatSession) -> Unit = {},
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val canAdminIntervene = viewerIsAdmin && currentUser.isAdmin
    var localChat by remember(chat.id) { mutableStateOf(chat) }
    var isLoadingDetail by remember(chat.id) {
        mutableStateOf(chat.messages.isEmpty() && chat.effectiveMessageCount > 0)
    }
    var isMutating by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    // Composer: role = "assistant" or "user"
    var sendAsRole by remember { mutableStateOf("assistant") }
    var composerText by remember { mutableStateOf("") }

    // In-place edit dialog for existing AI answers
    var editingMessage by remember { mutableStateOf<AiMessage?>(null) }
    var editMessageText by remember { mutableStateOf("") }

    LaunchedEffect(chat.id, chat.updatedAt) {
        if (chat.messages.isNotEmpty()) {
            localChat = chat
            isLoadingDetail = false
        } else if (chat.effectiveMessageCount > 0 && canAdminIntervene) {
            isLoadingDetail = true
            val loaded = repository.getUserAiChatDetailForAdmin(currentUser, ownerUser.id, chat.id)
            if (loaded != null) {
                localChat = loaded
                onChatUpdated(loaded)
            }
            isLoadingDetail = false
        } else {
            isLoadingDetail = false
        }
    }

    fun applyMutation(updatedMessages: List<AiMessage>, successLabel: String) {
        if (!canAdminIntervene || isMutating) return
        isMutating = true
        statusNotice = null
        scope.launch {
            val res = repository.adminMutateUserAiChat(
                actor = currentUser,
                targetUserId = ownerUser.id,
                chat = localChat,
                updatedMessages = updatedMessages
            )
            isMutating = false
            res.onSuccess { saved ->
                localChat = saved
                onChatUpdated(saved)
                statusNotice = successLabel
            }.onFailure { err ->
                statusNotice = err.localizedMessage ?: "Не удалось сохранить изменения"
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = localChat.title,
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${ownerUser.fullName.ifBlank { ownerUser.login }} (@${ownerUser.login}) • ${TimeUtils.formatServerTimestampMsk(localChat.updatedAt)}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    if (!statusNotice.isNullOrBlank()) {
                        Text(statusNotice ?: "", color = CyanGlow, fontSize = 11.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isLoadingDetail) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(30.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Загрузка переписки...", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(localChat.messages, key = { it.id }) { msg ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AiMessageBubble(
                                        message = msg,
                                        isCurrentlyStreaming = false,
                                        canViewPythonCode = canAdminIntervene,
                                        onCopy = {
                                            clipboardManager.setText(AnnotatedString(msg.content))
                                            statusNotice = "Текст скопирован"
                                        }
                                    )
                                    if (canAdminIntervene && msg.role == "assistant") {
                                        Row(
                                            modifier = Modifier
                                                .padding(start = 6.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(GoldCoin.copy(alpha = 0.16f))
                                                .clickable(enabled = !isMutating) {
                                                    editingMessage = msg
                                                    editMessageText = msg.content
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                                .testTag("admin_edit_ai_msg_${msg.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Изменить ответ ИИ",
                                                tint = GoldCoin,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Изменить ответ ИИ",
                                                color = GoldCoin,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (canAdminIntervene && !isLoadingDetail) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                                .border(1.dp, GoldCoin.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isAiRole = sendAsRole == "assistant"
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isAiRole) CyanGlow.copy(alpha = 0.24f) else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isAiRole) CyanGlow else CardBorderSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { sendAsRole = "assistant" }
                                        .padding(vertical = 7.dp)
                                        .testTag("admin_ai_role_assistant"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "От имени ИИ",
                                        color = if (isAiRole) CyanGlow else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (!isAiRole) GoldCoin.copy(alpha = 0.24f) else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (!isAiRole) GoldCoin else CardBorderSubtle,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { sendAsRole = "user" }
                                        .padding(vertical = 7.dp)
                                        .testTag("admin_ai_role_user"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "От имени пользователя",
                                        color = if (!isAiRole) GoldCoin else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = composerText,
                                    onValueChange = { composerText = it },
                                    placeholder = {
                                        Text(
                                            text = if (sendAsRole == "assistant") {
                                                "Новое сообщение от имени ИИ..."
                                            } else {
                                                "Новое сообщение от имени пользователя..."
                                            },
                                            fontSize = 12.sp
                                        )
                                    },
                                    maxLines = 4,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_ai_composer_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = GoldCoin,
                                        unfocusedBorderColor = CardBorderSubtle,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    )
                                )
                                Button(
                                    onClick = {
                                        val clean = composerText.trim()
                                        if (clean.isBlank()) return@Button
                                        val newMsg = AiMessage(
                                            id = UUID.randomUUID().toString(),
                                            role = sendAsRole,
                                            content = clean,
                                            modeUsed = localChat.mode,
                                            timestamp = TimeUtils.nowMskTimeShort()
                                        )
                                        composerText = ""
                                        applyMutation(
                                            updatedMessages = localChat.messages + newMsg,
                                            successLabel = if (sendAsRole == "assistant") {
                                                "Ответ от имени ИИ добавлен"
                                            } else {
                                                "Сообщение от имени пользователя добавлено"
                                            }
                                        )
                                    },
                                    enabled = !isMutating && composerText.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldCoin,
                                        contentColor = VoidBlack
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_ai_composer_send")
                                ) {
                                    if (isMutating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = VoidBlack,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Отправить в чат ИИ",
                                            modifier = Modifier.size(18.dp)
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

    if (editingMessage != null && canAdminIntervene) {
        val targetMsg = editingMessage!!
        Dialog(onDismissRequest = { if (!isMutating) editingMessage = null }) {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Редактировать ответ ИИ",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = editMessageText,
                        onValueChange = { editMessageText = it },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_edit_ai_msg_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldCoin,
                            unfocusedBorderColor = CardBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { editingMessage = null },
                            enabled = !isMutating
                        ) {
                            Text("Отмена", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val updatedText = editMessageText.trim()
                                if (updatedText.isBlank()) return@Button
                                val updatedList = localChat.messages.map { m ->
                                    if (m.id == targetMsg.id) m.copy(content = updatedText) else m
                                }
                                editingMessage = null
                                applyMutation(updatedList, "Ответ ИИ обновлён")
                            },
                            enabled = !isMutating && editMessageText.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                            modifier = Modifier.testTag("admin_edit_ai_msg_save")
                        ) {
                            Text("Сохранить", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
