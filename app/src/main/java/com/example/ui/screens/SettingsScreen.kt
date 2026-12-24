package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.GroupRemove
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BackgroundPlacementSlot
import com.example.data.model.NickColorPalette
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.StreakAndReferralEconomics
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import com.example.data.model.UserNotification
import com.example.data.model.UserRole
import com.example.data.model.UserWarning
import com.example.data.repository.GdzRepository
import com.example.ui.components.BackgroundCropEditorDialog
import com.example.ui.components.ColoredNicknameText
import com.example.ui.components.CroppedProfileBackgroundLayer
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.RolePrefixBadge
import com.example.ui.components.StreakAvatarView
import com.example.ui.components.UserAvatarView
import com.example.ui.components.UserNoticePopupDialog
import com.example.ui.components.compressAvatarUriToBase64
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.resolveAvatarAccentColor
import com.example.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val isHighlighted: Boolean = false,
    val showInTabBar: Boolean = true
) {
    BACKGROUNDS("Фоны", Icons.Default.Wallpaper, "settings_tab_backgrounds", showInTabBar = true),
    APPEARANCE("Оформление", Icons.Default.Palette, "settings_tab_appearance", showInTabBar = true),
    PREMIUM_COINS("Магазин", Icons.Default.WorkspacePremium, "settings_tab_premium", isHighlighted = true, showInTabBar = true),
    ACCOUNT("Аккаунт", Icons.Default.Person, "settings_tab_account", showInTabBar = false),
    PRIVACY("Конфиденциальность", Icons.Default.Lock, "settings_tab_privacy", showInTabBar = false)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    currentUser: User,
    repository: GdzRepository,
    onLogout: () -> Unit,
    onOpenSubscriptions: ((String?) -> Unit)? = null,
    initialNotifications: List<UserNotification>? = null
) {
    val isLiquidGlass by repository.isLiquidGlass.collectAsState()
    val isEnhancedAi by repository.isEnhancedAi.collectAsState()
    val systemSettings by repository.systemSettings.collectAsState()
    val isUserSnowEnabled by repository.isUserSnowEnabled.collectAsState()
    val isUserHalloweenEnabled by repository.isUserHalloweenEnabled.collectAsState()
    val isUserSummerEnabled by repository.isUserSummerEnabled.collectAsState()
    val isUserSpringEnabled by repository.isUserSpringEnabled.collectAsState()
    val isUserAutumnEnabled by repository.isUserAutumnEnabled.collectAsState()
    val shopBackgrounds by repository.shopBackgrounds.collectAsState()
    val pendingNotices by repository.pendingNotices.collectAsState()
    val deferredUpdate by repository.deferredUpdate.collectAsState()
    val referralSummary by repository.referralSummary.collectAsState()
    val repoTodayActiveSeconds by repository.todayActiveSeconds.collectAsState()
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(SettingsTab.APPEARANCE) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showProfileEditDropdown by remember { mutableStateOf(false) }
    var showMyWarningsDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showAvatarPhotoSheet by remember { mutableStateOf(false) }
    var showAvatarStreakDialog by remember { mutableStateOf(false) }
    var showPremiumStoreDialog by remember { mutableStateOf(false) }
    var showReferralHelpDialog by remember { mutableStateOf(false) }
    var showMyReferralsDialog by remember { mutableStateOf(false) }
    var tonCheckoutBg by remember { mutableStateOf<ProfileBackgroundItem?>(null) }
    var cropEditorBg by remember { mutableStateOf<ProfileBackgroundItem?>(null) }
    var isUpdatingRoleVisibility by remember { mutableStateOf(false) }
    var isUpdatingAccent by remember { mutableStateOf(false) }

    val profileAccent = resolveAvatarAccentColor(currentUser.avatarAccent)
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val hasActivePrem = currentUser.hasActivePremium()
    val canUseBgTab = currentUser.canOpenBackgroundsTab(systemSettings)
    val showProfileBgLayer = currentUser.shouldRenderProfileBackground(systemSettings)

    LaunchedEffect(canUseBgTab, selectedTab) {
        if (!canUseBgTab && selectedTab == SettingsTab.BACKGROUNDS) {
            selectedTab = SettingsTab.APPEARANCE
        }
    }

    val todayStr = TimeUtils.todayMskDate()
    val effectiveTodayActiveSeconds = maxOf(
        repoTodayActiveSeconds,
        if (currentUser.todayActiveDate == todayStr || currentUser.todayActiveDate.isBlank()) {
            currentUser.todayActiveSeconds
        } else {
            0
        }
    )
    val remainingStreakSeconds = (StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS - effectiveTodayActiveSeconds).coerceAtLeast(0)
    val isStreakCompletedNow = currentUser.lastStreakDate == todayStr ||
        effectiveTodayActiveSeconds >= StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS

    // If already completed before entering SettingsScreen, keep hidden immediately.
    // If completed live while the user is on SettingsScreen, flash briefly and smoothly fade out.
    var showStreakTimerPill by remember(currentUser.id) { mutableStateOf(!isStreakCompletedNow) }
    var streakCompletedLiveFlash by remember(currentUser.id) { mutableStateOf(false) }
    LaunchedEffect(isStreakCompletedNow, currentUser.id) {
        if (isStreakCompletedNow && showStreakTimerPill) {
            streakCompletedLiveFlash = true
            delay(900L)
            showStreakTimerPill = false
        } else if (!isStreakCompletedNow && !showStreakTimerPill) {
            streakCompletedLiveFlash = false
            showStreakTimerPill = true
        }
    }

    val activeProfileBg = remember(currentUser.activeBackgroundId, shopBackgrounds) {
        if (currentUser.activeBackgroundId > 0) {
            shopBackgrounds.firstOrNull { it.id == currentUser.activeBackgroundId }
                ?: repository.resolveBackgroundById(currentUser.activeBackgroundId)
        } else null
    }
    LaunchedEffect(currentUser.activeBackgroundId) {
        if (currentUser.activeBackgroundId > 0) {
            repository.fetchAndCacheBackgroundIfNeeded(currentUser.activeBackgroundId)
        }
    }

    val accentRow1 = listOf("cyan" to "Голубой", "indigo" to "Индиго", "emerald" to "Изумруд")
    val accentRow2 = listOf("gold" to "Золотой", "violet" to "Фиолет", "pink" to "Розовый")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        // Top Bar: SupportAgent icon (left), Title (middle), Notifications Bell (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(surfaceVariant)
                    .border(
                        width = 1.dp,
                        color = CyanGlow.copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .clickable { showSupportDialog = true }
                    .testTag("settings_support_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = "Поддержка и жалобы",
                    tint = CyanGlow,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Настройки и профиль",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Профиль, оформление и приватность",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(surfaceVariant)
                    .border(
                        width = 1.dp,
                        color = if (pendingNotices.isNotEmpty()) CyanGlow.copy(alpha = 0.7f) else outlineColor.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
                    .clickable { showNotificationsDialog = true }
                    .testTag("settings_notifications_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Уведомления и сообщения",
                    tint = if (pendingNotices.isNotEmpty()) CyanGlow else TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                if (pendingNotices.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(9.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(GoldCoin)
                            .testTag("settings_notifications_badge")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Always-Visible Top Profile Card ("основа") with Cropped Background + Avatar + Bounded Name/Edit + 3x2 Color Swatches
        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
            glowAccentColor = profileAccent,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (showProfileBgLayer && activeProfileBg != null) {
                    CroppedProfileBackgroundLayer(
                        background = activeProfileBg,
                        cropSpec = currentUser.parsedBgCrops().specFor(BackgroundPlacementSlot.SETTINGS_CARD),
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("settings_profile_bg_layer"),
                        scrimAlpha = 0.56f
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Left: Clickable Avatar -> Photo picker & Streak sheet
                        StreakAvatarView(
                            avatarBase64 = currentUser.avatarBase64,
                            avatarAccent = currentUser.avatarAccent,
                            role = currentUser.role,
                            streakDays = currentUser.streakDays,
                            darkenForStreak = true,
                            size = 58.dp,
                            onClick = { showAvatarPhotoSheet = true },
                            testTag = "settings_streak_avatar_button"
                        )

                        // Middle: Bounded Name + Surname + Pencil button + class/login/bio
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ColoredNicknameText(
                                    text = currentUser.fullName.ifBlank { currentUser.login },
                                    isPremium = hasActivePrem,
                                    nickColor1 = currentUser.nickColor1,
                                    nickColor2 = currentUser.nickColor2,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("settings_profile_fullname")
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .border(1.dp, CyanGlow.copy(alpha = 0.4f), CircleShape)
                                        .clickable { showEditNameDialog = true }
                                        .testTag("settings_edit_name_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Изменить имя и фамилию",
                                        tint = CyanGlow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Класс: ${currentUser.schoolClass} • @${currentUser.login}",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (currentUser.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = currentUser.bio,
                                    color = profileAccent,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Right: 6 Profile Accent Colors arranged 3x2
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.testTag("profile_accent_grid")
                        ) {
                            listOf(accentRow1, accentRow2).forEach { swatchRow ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    swatchRow.forEach { (key, label) ->
                                        val swatchColor = resolveAvatarAccentColor(key)
                                        val isSelected = currentUser.avatarAccent == key
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor.copy(alpha = if (isSelected) 0.95f else 0.72f))
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) Color.White else outlineColor.copy(alpha = 0.5f),
                                                    shape = CircleShape
                                                )
                                                .clickable(enabled = !isUpdatingAccent) {
                                                    if (!isSelected) {
                                                        isUpdatingAccent = true
                                                        scope.launch {
                                                            repository.updateOwnAvatarAccent(key)
                                                            isUpdatingAccent = false
                                                        }
                                                    }
                                                }
                                                .testTag("profile_accent_$key"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = label,
                                                    tint = VoidBlack,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Open breathing space above the bottom edit button so the profile background stays clearly visible
                    Spacer(modifier = Modifier.height(26.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(1.dp, profileAccent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .clickable { showProfileEditDropdown = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("settings_profile_edit_menu_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Настройки профиля",
                                tint = profileAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Изменить",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = profileAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showProfileEditDropdown,
                            onDismissRequest = { showProfileEditDropdown = false },
                            modifier = Modifier
                                .background(DeepObsidian)
                                .border(1.dp, profileAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .testTag("settings_profile_edit_dropdown")
                        ) {
                            DropdownMenuItem(
                                text = { Text("Имя, фамилия и цвет ника", color = TextPrimary, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showProfileEditDropdown = false
                                    showEditNameDialog = true
                                },
                                modifier = Modifier.testTag("settings_edit_menu_item_name")
                            )
                            DropdownMenuItem(
                                text = { Text("Фото профиля", color = TextPrimary, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = profileAccent, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showProfileEditDropdown = false
                                    showAvatarPhotoSheet = true
                                },
                                modifier = Modifier.testTag("settings_edit_menu_item_avatar")
                            )
                            DropdownMenuItem(
                                text = { Text("Аккаунт (логин, класс, о себе)", color = TextPrimary, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = IndigoAura, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showProfileEditDropdown = false
                                    selectedTab = SettingsTab.ACCOUNT
                                },
                                modifier = Modifier.testTag("settings_edit_menu_item_account")
                            )
                            DropdownMenuItem(
                                text = { Text("Оформление", color = TextPrimary, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showProfileEditDropdown = false
                                    selectedTab = SettingsTab.APPEARANCE
                                },
                                modifier = Modifier.testTag("settings_edit_menu_item_appearance")
                            )
                            if (canUseBgTab) {
                                DropdownMenuItem(
                                    text = { Text("Фон профиля", color = TextPrimary, fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showProfileEditDropdown = false
                                        selectedTab = SettingsTab.BACKGROUNDS
                                    },
                                    modifier = Modifier.testTag("settings_edit_menu_item_backgrounds")
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Конфиденциальность и пароль", color = TextPrimary, fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showProfileEditDropdown = false
                                    selectedTab = SettingsTab.PRIVACY
                                },
                                modifier = Modifier.testTag("settings_edit_menu_item_privacy")
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Role Prefix, Coins, Warnings & 3-Minute Streak Timer placed cleanly above Tabs (outside profile card background)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_status_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val roleLabel = when (currentUser.role) {
                UserRole.ADMIN -> "Главный Администратор"
                UserRole.MODERATOR -> "Модератор"
                UserRole.STUDENT -> "Ученик"
            }
            val roleBg = when (currentUser.role) {
                UserRole.ADMIN -> GoldCoin.copy(alpha = 0.22f)
                UserRole.MODERATOR -> CyanGlow.copy(alpha = 0.20f)
                UserRole.STUDENT -> surfaceVariant.copy(alpha = 0.85f)
            }
            val roleFg = when (currentUser.role) {
                UserRole.ADMIN -> GoldCoin
                UserRole.MODERATOR -> CyanGlow
                UserRole.STUDENT -> TextPrimary
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(roleBg)
                    .border(
                        width = 1.dp,
                        color = roleFg.copy(alpha = if (currentUser.role == UserRole.STUDENT) 0.28f else 0.55f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("settings_profile_role_badge")
            ) {
                Text(
                    text = roleLabel,
                    color = roleFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(GoldCoin.copy(alpha = 0.14f))
                    .border(1.dp, GoldCoin.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(14.dp))
                Text("${currentUser.premiumCoins} монет", color = GoldCoin, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            if (!currentUser.isAdmin) {
                val hasWarns = currentUser.warningCount > 0
                val warnTint = if (hasWarns) GoldCoin else TextSecondary
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (hasWarns) GoldCoin.copy(alpha = 0.16f) else surfaceVariant.copy(alpha = 0.85f))
                        .border(1.dp, warnTint.copy(alpha = if (hasWarns) 0.45f else 0.22f), RoundedCornerShape(10.dp))
                        .then(
                            if (hasWarns) {
                                Modifier.clickable { showMyWarningsDialog = true }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("profile_warnings_counter"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = warnTint, modifier = Modifier.size(13.dp))
                    Text(
                        text = "Предупреждений ${currentUser.warningCount}/3",
                        color = warnTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(
                visible = showStreakTimerPill,
                exit = fadeOut(animationSpec = tween(durationMillis = 650)) +
                    shrinkHorizontally(animationSpec = tween(durationMillis = 650)) +
                    shrinkVertically(animationSpec = tween(durationMillis = 450))
            ) {
                val timerAccent = if (streakCompletedLiveFlash) GeometryEmerald else CyanGlow
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(timerAccent.copy(alpha = 0.14f))
                        .border(1.dp, timerAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .clickable { showAvatarStreakDialog = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("settings_streak_timer_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (streakCompletedLiveFlash) Icons.Default.CheckCircle else Icons.Default.Timer,
                        contentDescription = "Таймер серии",
                        tint = timerAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (streakCompletedLiveFlash) {
                            "Серия: 3 мин пройдено ✓"
                        } else {
                            "До серии: ${TimeUtils.formatCountdownMmSs(remainingStreakSeconds)}"
                        },
                        color = timerAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Фоны | Оформление | Магазин appear in tab bar (Оформление strictly between Фоны and Магазин); Аккаунт/Конфиденциальность are inside Изменить menu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsTab.entries
                .filter { it.showInTabBar && (it != SettingsTab.BACKGROUNDS || canUseBgTab) }
                .forEach { tab ->
                val active = selectedTab == tab
                val bgColor = when {
                    tab.isHighlighted && active -> GoldCoin.copy(alpha = 0.28f)
                    tab.isHighlighted -> GoldCoin.copy(alpha = 0.14f)
                    active -> CyanGlow.copy(alpha = 0.22f)
                    else -> surfaceVariant.copy(alpha = 0.72f)
                }
                val borderColor = when {
                    tab.isHighlighted -> GoldCoin.copy(alpha = if (active) 0.95f else 0.55f)
                    active -> CyanGlow
                    else -> outlineColor.copy(alpha = 0.35f)
                }
                val contentTint = when {
                    tab.isHighlighted -> GoldCoin
                    active -> CyanGlow
                    else -> TextSecondary
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(if (active) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                        .testTag(tab.testTag),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(tab.icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = tab.label,
                        color = if (active || tab.isHighlighted) contentTint else TextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (active || tab.isHighlighted) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        when (selectedTab) {
            SettingsTab.APPEARANCE -> {
                if (currentUser.isModerator) {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(16.dp),
                        glowAccentColor = if (currentUser.hideRolePrefix) GoldCoin else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(GoldCoin.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (currentUser.hideRolePrefix) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = GoldCoin,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = "Скрывать префикс роли",
                                        color = TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (currentUser.hideRolePrefix) {
                                            "Префикс скрыт от учеников и модераторов (виден только админу)"
                                        } else {
                                            "Показывать ваш бейдж роли в приложении и профиле"
                                        },
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Switch(
                                checked = currentUser.hideRolePrefix,
                                enabled = !isUpdatingRoleVisibility,
                                onCheckedChange = { checked ->
                                    isUpdatingRoleVisibility = true
                                    scope.launch {
                                        repository.updateOwnRoleVisibility(checked)
                                        isUpdatingRoleVisibility = false
                                    }
                                },
                                modifier = Modifier.testTag("settings_hide_role_prefix_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VoidBlack,
                                    checkedTrackColor = GoldCoin
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Liquid Glass Toggle
                LiquidGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val appGlassForcedOff = systemSettings.forceDisableLiquidGlassApp
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(CyanGlow.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = "Полупрозрачное оформление",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (appGlassForcedOff) {
                                        "Принудительно отключено администратором"
                                    } else {
                                        "Полупрозрачные карточки, блики и мягкое свечение"
                                    },
                                    color = if (appGlassForcedOff) GoldCoin else TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = isLiquidGlass && !appGlassForcedOff,
                            enabled = !appGlassForcedOff,
                            onCheckedChange = { repository.setLiquidGlass(it) },
                            modifier = Modifier.testTag("liquid_glass_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = CyanGlow
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Enhanced AI Toggle
                LiquidGlassCard(
                    shape = RoundedCornerShape(16.dp),
                    glowAccentColor = if (isEnhancedAi) IndigoAura else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(IndigoAura.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = IndigoAura, modifier = Modifier.size(20.dp))
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column {
                                Text(
                                    text = "Расширенное ИИ",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Блоки формул и выделение шагов даже в кратком режиме ИИ",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = isEnhancedAi,
                            onCheckedChange = { repository.setEnhancedAi(it) },
                            modifier = Modifier.testTag("enhanced_ai_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = IndigoAura
                            )
                        )
                    }
                }

                if (systemSettings.snowEnabled) {
                    SeasonalSettingToggleCard(
                        title = "Новогодний снег",
                        subtitle = "Лёгкие падающие снежинки поверх экрана",
                        icon = Icons.Default.AcUnit,
                        accentColor = CyanGlow,
                        checked = isUserSnowEnabled,
                        cardTestTag = "settings_snow_card",
                        switchTestTag = "settings_snow_switch",
                        onCheckedChange = { repository.setUserSnowEnabled(it) }
                    )
                }

                if (systemSettings.halloweenEnabled) {
                    SeasonalSettingToggleCard(
                        title = "Хеллоуин режим",
                        subtitle = "Падающие полупрозрачные тыковки поверх экрана",
                        icon = Icons.Default.LocalFireDepartment,
                        accentColor = Color(0xFFFB923C),
                        checked = isUserHalloweenEnabled,
                        cardTestTag = "settings_halloween_card",
                        switchTestTag = "settings_halloween_switch",
                        onCheckedChange = { repository.setUserHalloweenEnabled(it) }
                    )
                }

                if (systemSettings.summerEnabled) {
                    SeasonalSettingToggleCard(
                        title = "Режим лета",
                        subtitle = "Полупрозрачные морские волны внизу приложения",
                        icon = Icons.Default.Waves,
                        accentColor = Color(0xFF38BDF8),
                        checked = isUserSummerEnabled,
                        cardTestTag = "settings_summer_card",
                        switchTestTag = "settings_summer_switch",
                        onCheckedChange = { repository.setUserSummerEnabled(it) }
                    )
                }

                if (systemSettings.springEnabled) {
                    SeasonalSettingToggleCard(
                        title = "Режим весны",
                        subtitle = "Трава и полупрозрачные листочки внизу экрана",
                        icon = Icons.Default.Grass,
                        accentColor = Color(0xFF4ADE80),
                        checked = isUserSpringEnabled,
                        cardTestTag = "settings_spring_card",
                        switchTestTag = "settings_spring_switch",
                        onCheckedChange = { repository.setUserSpringEnabled(it) }
                    )
                }

                if (systemSettings.autumnEnabled) {
                    SeasonalSettingToggleCard(
                        title = "Режим осени",
                        subtitle = "Осенние жёлто-оранжевые листики поверх экрана",
                        icon = Icons.Default.Eco,
                        accentColor = GoldCoin,
                        checked = isUserAutumnEnabled,
                        cardTestTag = "settings_autumn_card",
                        switchTestTag = "settings_autumn_switch",
                        onCheckedChange = { repository.setUserAutumnEnabled(it) }
                    )
                }
            }

            SettingsTab.BACKGROUNDS -> {
                if (canUseBgTab) {
                    BackgroundsSettingsTab(
                        currentUser = currentUser,
                        shopBackgrounds = shopBackgrounds,
                        repository = repository,
                        onOpenCropEditor = { bg -> cropEditorBg = bg },
                        onSwitchToShopTab = { selectedTab = SettingsTab.PREMIUM_COINS }
                    )
                }
            }

            SettingsTab.PREMIUM_COINS -> {
                PremiumCoinsSettingsTab(
                    currentUser = currentUser,
                    shopBackgrounds = shopBackgrounds,
                    repository = repository,
                    onOpenPremiumStore = {
                        if (onOpenSubscriptions != null) {
                            onOpenSubscriptions(null)
                        } else {
                            showPremiumStoreDialog = true
                        }
                    },
                    onOpenTonCheckout = { bg -> tonCheckoutBg = bg },
                    onSwitchToBackgroundsTab = {
                        if (canUseBgTab) {
                            selectedTab = SettingsTab.BACKGROUNDS
                        }
                    }
                )
            }

            SettingsTab.ACCOUNT -> {
                AccountSettingsTab(
                    currentUser = currentUser,
                    repository = repository
                )
            }

            SettingsTab.PRIVACY -> {
                PrivacySettingsTab(
                    currentUser = currentUser,
                    repository = repository
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        SettingsReferralCard(
            currentUser = currentUser,
            onOpenReferralHelp = { showReferralHelpDialog = true },
            onOpenMyReferrals = { showMyReferralsDialog = true }
        )

        val pendingUpdate = deferredUpdate
        if (pendingUpdate != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { repository.requestShowDeferredUpdateDialog() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanGlow.copy(alpha = 0.22f),
                    contentColor = CyanGlow
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_download_update_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Скачать обновление (v${pendingUpdate.versionName})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                repository.logout()
                onLogout()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFEF4444).copy(alpha = 0.20f),
                contentColor = Color(0xFFEF4444)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("logout_button")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Выйти из аккаунта", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    if (showEditNameDialog) {
        EditNameDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showEditNameDialog = false }
        )
    }

    if (showAvatarPhotoSheet) {
        AvatarPhotoAndStreakDialog(
            currentUser = currentUser,
            repository = repository,
            onOpenStreakDetails = {
                showAvatarPhotoSheet = false
                showAvatarStreakDialog = true
            },
            onDismiss = { showAvatarPhotoSheet = false }
        )
    }

    if (showMyWarningsDialog) {
        MyWarningsDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showMyWarningsDialog = false }
        )
    }

    if (showNotificationsDialog) {
        UserNotificationsHistoryDialog(
            currentUser = currentUser,
            repository = repository,
            initialNotifications = initialNotifications,
            onDismiss = { showNotificationsDialog = false }
        )
    }

    if (showSupportDialog) {
        UserSupportDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showSupportDialog = false }
        )
    }

    if (showAvatarStreakDialog) {
        AvatarStreakDialog(
            user = currentUser,
            todayActiveSeconds = effectiveTodayActiveSeconds,
            onReplayMilestone = { day ->
                repository.replayMilestoneAnimation(day)
            },
            onDismiss = { showAvatarStreakDialog = false }
        )
    }

    if (showPremiumStoreDialog) {
        PremiumStoreDialog(
            currentUser = currentUser,
            systemSettings = systemSettings,
            repository = repository,
            onDismiss = { showPremiumStoreDialog = false }
        )
    }

    tonCheckoutBg?.let { checkoutBg ->
        BackgroundTonCheckoutDialog(
            background = checkoutBg,
            currentUser = currentUser,
            systemSettings = systemSettings,
            repository = repository,
            onPurchased = { tonCheckoutBg = null },
            onDismiss = { tonCheckoutBg = null }
        )
    }

    cropEditorBg?.let { bgToEdit ->
        BackgroundCropEditorDialog(
            background = bgToEdit,
            initialCrops = currentUser.parsedBgCrops(),
            onSave = { newCrops ->
                cropEditorBg = null
                scope.launch {
                    if (currentUser.activeBackgroundId != bgToEdit.id) {
                        repository.equipProfileBackground(bgToEdit.id, newCrops)
                    } else {
                        repository.updateProfileBackgroundCrops(newCrops)
                    }
                }
            },
            onDismiss = { cropEditorBg = null }
        )
    }

    if (showReferralHelpDialog) {
        ReferralInfoHelpDialog(onDismiss = { showReferralHelpDialog = false })
    }

    if (showMyReferralsDialog) {
        MyReferralsDialog(
            repository = repository,
            initialSummary = referralSummary,
            onDismiss = { showMyReferralsDialog = false }
        )
    }
}

@Composable
internal fun UserNotificationsHistoryDialog(
    currentUser: User,
    repository: GdzRepository,
    initialNotifications: List<UserNotification>? = null,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pendingNotices by repository.pendingNotices.collectAsState()
    var notifications by remember { mutableStateOf(initialNotifications ?: emptyList()) }
    var isLoading by remember { mutableStateOf(initialNotifications == null) }
    var selectedNotice by remember { mutableStateOf<UserNotification?>(null) }

    LaunchedEffect(currentUser.id, pendingNotices) {
        if (initialNotifications != null) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val remoteAll = repository.getAllUserNotifications(currentUser.id)
        val merged = buildList {
            addAll(remoteAll)
            pendingNotices.forEach { p ->
                if (none { it.id == p.id && p.id != 0 }) {
                    add(p)
                }
            }
        }
        notifications = merged
        isLoading = false
    }

    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Уведомления и сообщения",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Вся история сообщений и уведомлений (МСК)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("notifications_history_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CyanGlow, modifier = Modifier.size(26.dp))
                        }
                    } else if (notifications.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(surfaceVariant)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Уведомлений и сообщений пока нет.",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            notifications.forEach { notice ->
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
                                    UserNoticeType.REFERRAL_REWARD -> Icons.Default.CardGiftcard
                                    UserNoticeType.GIFT_PAYMENT_RECEIVED -> Icons.Default.CheckCircle
                                }
                                val kindLabel = when (notice.type) {
                                    UserNoticeType.WARNING_ISSUED -> "ПРЕДУПРЕЖДЕНИЕ"
                                    UserNoticeType.WARNING_REMOVED -> "СНЯТИЕ ПРЕДУПРЕЖДЕНИЯ"
                                    UserNoticeType.PREMIUM_GRANTED -> "PREMIUM"
                                    UserNoticeType.PREMIUM_REVOKED -> "PREMIUM"
                                    UserNoticeType.MODERATOR_GRANTED -> "НАЗНАЧЕНИЕ"
                                    UserNoticeType.MODERATOR_REVOKED -> "РОЛЬ"
                                    UserNoticeType.ADMIN_MESSAGE -> "СООБЩЕНИЕ"
                                    UserNoticeType.SUPPORT_REPLY -> "ПОДДЕРЖКА"
                                    UserNoticeType.COIN_PURCHASE_REWARD -> "ПОКУПКА В ЧАТЕ"
                                    UserNoticeType.GROUP_REMOVED -> "ГРУППА"
                                    UserNoticeType.GROUP_ADDED -> "ГРУППА"
                                    UserNoticeType.REFERRAL_REWARD -> "РЕФЕРАЛ"
                                    UserNoticeType.GIFT_PAYMENT_RECEIVED -> "ПОДАРОК"
                                }
                                val previewText = notice.message.ifBlank { notice.reason }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CardSurfaceDark.copy(alpha = 0.78f))
                                        .border(
                                            width = 1.dp,
                                            color = if (!notice.isSeen) accentColor.copy(alpha = 0.55f) else outlineColor.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { selectedNotice = notice }
                                        .padding(12.dp)
                                        .testTag("notification_history_item_${notice.id}"),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = iconVector,
                                            contentDescription = kindLabel,
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = kindLabel,
                                                    color = accentColor,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (!notice.isSeen) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(GoldCoin.copy(alpha = 0.22f))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = "Новое",
                                                            color = GoldCoin,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                            if (notice.issuedAt.isNotBlank()) {
                                                Text(
                                                    text = formatWarningDate(notice.issuedAt),
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))

                                        Text(
                                            text = notice.title.ifBlank { kindLabel },
                                            color = TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (previewText.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = previewText,
                                                color = TextSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (notice.issuedByName.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = "От: ${notice.issuedByName}",
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Закрыть", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
        }
    }

    selectedNotice?.let { detail ->
        UserNoticePopupDialog(
            notice = detail,
            totalCount = 1,
            isArchiveView = detail.isSeen,
            onAcknowledge = { ack ->
                selectedNotice = null
                if (!ack.isSeen) {
                    notifications = notifications.map { item ->
                        if (item.id == ack.id) item.copy(isSeen = true) else item
                    }
                    scope.launch {
                        repository.dismissNotice(ack.id)
                    }
                }
            }
        )
    }
}

@Composable
private fun MyWarningsDialog(
    currentUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit
) {
    var warnings by remember { mutableStateOf<List<UserWarning>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(currentUser.id) {
        isLoading = true
        warnings = repository.getUserWarnings(currentUser, currentUser.id)
        isLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(
                text = "Предупреждения (${currentUser.warningCount}/3)",
                color = GoldCoin,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GoldCoin, modifier = Modifier.size(24.dp))
                }
            } else if (warnings.isEmpty()) {
                Text(
                    text = "Активных предупреждений не найдено.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    warnings.forEachIndexed { idx, w ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Предупреждение ${idx + 1}/3 • ${formatWarningDate(w.issuedAt)}",
                                color = GoldCoin,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = w.reason,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = CyanGlow, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun EditNameDialog(
    currentUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val outlineColor = MaterialTheme.colorScheme.outline
    val hasActivePrem = currentUser.hasActivePremium()
    var firstName by remember(currentUser.firstName) { mutableStateOf(currentUser.firstName) }
    var lastName by remember(currentUser.lastName) { mutableStateOf(currentUser.lastName) }
    var nickColor1 by remember(currentUser.nickColor1) { mutableStateOf(currentUser.nickColor1) }
    var nickColor2 by remember(currentUser.nickColor2) { mutableStateOf(currentUser.nickColor2) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = outlineColor,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = CyanGlow
    )

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("edit_name_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Имя, фамилия и цвет ника", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            ColoredNicknameText(
                text = "$firstName $lastName".trim().ifBlank { currentUser.login },
                isPremium = hasActivePrem,
                nickColor1 = nickColor1,
                nickColor2 = nickColor2,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = { Text("Имя") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_name_first_input")
            )

            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = { Text("Фамилия") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_name_last_input")
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, GoldCoin.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .testTag("edit_name_nick_gradient_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Градиент ника (Premium)",
                        color = GoldCoin,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!hasActivePrem) {
                    Text(
                        text = "Настройка цвета и градиента ника доступна при активном статусе Premium",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                } else {
                    Text("Первый цвет:", color = TextSecondary, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NickColorPalette.swatches) { (hex, label) ->
                            val cInt = NickColorPalette.parseColorIntOrNull(hex)
                            val swatchColor = cInt?.let { Color(it) } ?: TextPrimary
                            val isSel = nickColor1.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor.copy(alpha = if (hex.isBlank()) 0.2f else 0.85f))
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) Color.White else outlineColor, CircleShape)
                                    .clickable { nickColor1 = hex }
                                    .testTag("nick_color1_${hex.ifBlank { "default" }}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) Icon(Icons.Default.Check, contentDescription = label, tint = VoidBlack, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text("Второй цвет (для градиента):", color = TextSecondary, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NickColorPalette.swatches) { (hex, label) ->
                            val cInt = NickColorPalette.parseColorIntOrNull(hex)
                            val swatchColor = cInt?.let { Color(it) } ?: TextPrimary
                            val isSel = nickColor2.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor.copy(alpha = if (hex.isBlank()) 0.2f else 0.85f))
                                    .border(if (isSel) 2.dp else 1.dp, if (isSel) Color.White else outlineColor, CircleShape)
                                    .clickable { nickColor2 = hex }
                                    .testTag("nick_color2_${hex.ifBlank { "none" }}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) Icon(Icons.Default.Check, contentDescription = label, tint = VoidBlack, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            if (!errorMsg.isNullOrBlank()) {
                Text(errorMsg ?: "", color = Color(0xFFFCA5A5), fontSize = 12.sp)
            }

            Button(
                onClick = {
                    if (firstName.isBlank() || lastName.isBlank()) {
                        errorMsg = "Имя и фамилия не могут быть пустыми"
                        return@Button
                    }
                    isSaving = true
                    errorMsg = null
                    scope.launch {
                        val res = repository.updateOwnProfile(
                            login = currentUser.login,
                            firstName = firstName,
                            lastName = lastName,
                            schoolClass = currentUser.schoolClass,
                            bio = currentUser.bio,
                            avatarAccent = currentUser.avatarAccent,
                            newPassword = null
                        )
                        var finalError: String? = res.exceptionOrNull()?.localizedMessage
                        if (res.isSuccess && hasActivePrem &&
                            (nickColor1 != currentUser.nickColor1 || nickColor2 != currentUser.nickColor2)
                        ) {
                            val colRes = repository.updateOwnNickColors(nickColor1, nickColor2)
                            if (colRes.isFailure) {
                                finalError = colRes.exceptionOrNull()?.localizedMessage ?: "Не удалось обновить цвет ника"
                            }
                        }
                        isSaving = false
                        if (finalError == null) {
                            onDismiss()
                        } else {
                            errorMsg = finalError
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("edit_name_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Сохранить", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun AvatarPhotoAndStreakDialog(
    currentUser: User,
    repository: GdzRepository,
    onOpenStreakDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isUpdating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isUpdating = true
            errorMsg = null
            try {
                val b64 = withContext(Dispatchers.IO) {
                    compressAvatarUriToBase64(context, uri)
                }
                val res = repository.updateOwnProfile(
                    login = currentUser.login,
                    firstName = currentUser.firstName,
                    lastName = currentUser.lastName,
                    schoolClass = currentUser.schoolClass,
                    bio = currentUser.bio,
                    avatarAccent = currentUser.avatarAccent,
                    newPassword = null,
                    avatarBase64 = b64
                )
                res.onFailure { err ->
                    errorMsg = err.localizedMessage ?: "Не удалось сохранить фото"
                }
            } catch (e: Exception) {
                errorMsg = "Не удалось загрузить фото: ${e.localizedMessage}"
            }
            isUpdating = false
        }
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = resolveAvatarAccentColor(currentUser.avatarAccent),
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("avatar_photo_sheet_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Фото профиля", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            UserAvatarView(
                avatarBase64 = currentUser.avatarBase64,
                avatarAccent = currentUser.avatarAccent,
                role = currentUser.role,
                size = 86.dp,
                contentDescription = "Аватар профиля"
            )

            if (!errorMsg.isNullOrBlank()) {
                Text(errorMsg ?: "", color = Color(0xFFFCA5A5), fontSize = 12.sp)
            }

            Button(
                onClick = {
                    avatarPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isUpdating,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("profile_pick_avatar_button")
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Выбрать фото из галереи", fontWeight = FontWeight.Bold)
                }
            }

            if (currentUser.avatarBase64.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isUpdating = true
                            repository.updateOwnProfile(
                                login = currentUser.login,
                                firstName = currentUser.firstName,
                                lastName = currentUser.lastName,
                                schoolClass = currentUser.schoolClass,
                                bio = currentUser.bio,
                                avatarAccent = currentUser.avatarAccent,
                                newPassword = null,
                                avatarBase64 = ""
                            )
                            isUpdating = false
                        }
                    },
                    enabled = !isUpdating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("profile_clear_avatar_button")
                ) {
                    Text("Удалить текущее фото", color = Color(0xFFFCA5A5), fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedButton(
                onClick = onOpenStreakDetails,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("avatar_open_streak_details_button")
            ) {
                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Серия активности: ${currentUser.streakDays} дн.", color = GoldCoin, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SeasonalSettingToggleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    checked: Boolean,
    cardTestTag: String,
    switchTestTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Spacer(modifier = Modifier.height(10.dp))

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        glowAccentColor = if (checked) accentColor else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(switchTestTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = VoidBlack,
                    checkedTrackColor = accentColor
                )
            )
        }
    }
}
