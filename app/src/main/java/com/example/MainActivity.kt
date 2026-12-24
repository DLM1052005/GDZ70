package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import com.example.ui.screens.StarsPaymentCodeDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.data.model.SystemSettings
import com.example.data.repository.GdzRepository
import com.example.ui.components.ActiveSeasonalOverlays
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.PaymentSuccessOverlay
import com.example.ui.components.StreakMilestoneOverlay
import com.example.ui.components.UserNoticePopupDialog
import com.example.ui.components.trackDropletOriginWindow
import com.example.ui.screens.AdminHubScreen
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.AppUpdatePromptDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannedScreen
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.screens.PostRegistrationReferralDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    AI,
    SUBSCRIPTIONS,
    USERS,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: GdzRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = GdzRepository(applicationContext)

        setContent {
            val isLiquidGlass by repository.isLiquidGlass.collectAsState()
            val currentUser by repository.currentUser.collectAsState()
            val systemSettings by repository.systemSettings.collectAsState()
            val isUserSnowEnabled by repository.isUserSnowEnabled.collectAsState()
            val isUserHalloweenEnabled by repository.isUserHalloweenEnabled.collectAsState()
            val isUserSummerEnabled by repository.isUserSummerEnabled.collectAsState()
            val isUserSpringEnabled by repository.isUserSpringEnabled.collectAsState()
            val isUserAutumnEnabled by repository.isUserAutumnEnabled.collectAsState()
            val isViewingMaterial by repository.isViewingMaterialContent.collectAsState()
            val showSnow = systemSettings.snowEnabled && isUserSnowEnabled && !isViewingMaterial
            val showHalloween = systemSettings.halloweenEnabled && isUserHalloweenEnabled && !isViewingMaterial
            val showSummer = systemSettings.summerEnabled && isUserSummerEnabled && !isViewingMaterial
            val showSpring = systemSettings.springEnabled && isUserSpringEnabled && !isViewingMaterial
            val showAutumn = systemSettings.autumnEnabled && isUserAutumnEnabled && !isViewingMaterial

            MyApplicationTheme(
                liquidGlassEnabled = isLiquidGlass && !systemSettings.forceDisableLiquidGlassApp
            ) {
                val user = currentUser
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, user?.id) {
                    val uid = user?.id
                    if (uid != null && uid > 0 && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        repository.onAppForeground(uid)
                    }
                    val observer = LifecycleEventObserver { _, event ->
                        val activeUid = user?.id ?: return@LifecycleEventObserver
                        if (activeUid <= 0) return@LifecycleEventObserver
                        when (event) {
                            Lifecycle.Event.ON_START -> repository.onAppForeground(activeUid)
                            Lifecycle.Event.ON_STOP -> repository.onAppBackgroundOrLogout(activeUid)
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }
                LaunchedEffect(user?.id) {
                    if (user != null) {
                        repository.refreshCurrentUser(force = true)
                        while (true) {
                            delay(25_000L)
                            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                repository.heartbeatOnlineSession(user.id)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .trackDropletOriginWindow()
                ) {
                    if (user == null) {
                        AuthScreen(
                            repository = repository,
                            onAuthSuccess = { /* StateFlow updates automatically */ }
                        )
                    } else if (user.isCurrentlyBanned()) {
                        BannedScreen(
                            currentUser = user,
                            repository = repository
                        )
                    } else if (!user.canBypassMaintenance(systemSettings)) {
                        MaintenanceScreen(
                            currentUser = user,
                            repository = repository
                        )
                    } else {
                        MainAppContent(
                            currentUser = user,
                            repository = repository,
                            systemSettings = systemSettings
                        )
                    }

                    if (user == null || user.isCurrentlyBanned() || !user.canBypassMaintenance(systemSettings)) {
                        ActiveSeasonalOverlays(
                            showSnow = showSnow,
                            showHalloween = showHalloween,
                            showSummer = showSummer,
                            showSpring = showSpring,
                            showAutumn = showAutumn
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppContent(
    currentUser: com.example.data.model.User,
    repository: GdzRepository,
    systemSettings: SystemSettings = SystemSettings()
) {
    var currentScreen by remember { mutableStateOf(AppScreen.AI) }
    var subscriptionHighlightKey by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val pendingNotices by repository.pendingNotices.collectAsState()
    val isUserSnowEnabled by repository.isUserSnowEnabled.collectAsState()
    val isUserHalloweenEnabled by repository.isUserHalloweenEnabled.collectAsState()
    val isUserSummerEnabled by repository.isUserSummerEnabled.collectAsState()
    val isUserSpringEnabled by repository.isUserSpringEnabled.collectAsState()
    val isUserAutumnEnabled by repository.isUserAutumnEnabled.collectAsState()
    val isViewingMaterial by repository.isViewingMaterialContent.collectAsState()
    val isOffline by repository.isOffline.collectAsState()
    val availableUpdatePrompt by repository.availableUpdatePrompt.collectAsState()
    val pendingPostRegReferral by repository.pendingPostRegistrationReferral.collectAsState()
    val pendingMilestoneDay by repository.pendingMilestoneAnimation.collectAsState()
    val pendingPaymentCelebration by repository.pendingPaymentCelebration.collectAsState()
    val activePendingStarsOrder by repository.activePendingStarsOrder.collectAsState()
    val showStarsCodeDialog by repository.showStarsCodeDialog.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            com.example.sync.BackgroundSyncController.syncWithState(context)
        }
    }
    val showSnow = systemSettings.snowEnabled && isUserSnowEnabled && !isViewingMaterial
    val showHalloween = systemSettings.halloweenEnabled && isUserHalloweenEnabled && !isViewingMaterial
    val showSummer = systemSettings.summerEnabled && isUserSummerEnabled && !isViewingMaterial
    val showSpring = systemSettings.springEnabled && isUserSpringEnabled && !isViewingMaterial
    val showAutumn = systemSettings.autumnEnabled && isUserAutumnEnabled && !isViewingMaterial
    val hasAdminAccess = currentUser.hasAnyAdminHubAccess()

    LaunchedEffect(currentUser.id) {
        com.example.util.AppNotificationHelper.ensureChannels(context)
        com.example.sync.BackgroundSyncController.syncWithState(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                val p = context.getSharedPreferences("gdz_prefs", Context.MODE_PRIVATE)
                if (!p.getBoolean("asked_post_notif_perm", false)) {
                    p.edit().putBoolean("asked_post_notif_perm", true).apply()
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        launch { repository.checkLatestAppUpdate(showDialogIfNewer = true) }
        launch { repository.syncDailyActiveAndStreakNow() }
        launch { repository.refreshReferralSummary() }
        while (isActive) {
            delay(7_000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                repository.pollPendingPaymentsAndUserGlobal()
            }
        }
    }

    LaunchedEffect(currentUser.id, lifecycleOwner) {
        while (isActive) {
            delay(1000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                repository.tickDailyActiveSecond()
            }
        }
    }

    LaunchedEffect(isOffline) {
        if (!isOffline) {
            repository.checkLatestAppUpdate(showDialogIfNewer = true)
        }
    }

    LaunchedEffect(hasAdminAccess) {
        if (!hasAdminAccess && currentScreen == AppScreen.USERS) {
            currentScreen = AppScreen.AI
        }
    }

    BackHandler(enabled = currentScreen != AppScreen.AI) {
        currentScreen = AppScreen.AI
    }

    AmbientGlowBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            ),
            bottomBar = {
                MainBottomBarImeHost(
                    currentScreen = currentScreen,
                    isModeratorOrAdmin = hasAdminAccess,
                    onSelectScreen = { currentScreen = it }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (systemSettings.maintenanceEnabled) {
                    val bannerText = when {
                        currentUser.hasFastConnect() && !currentUser.isAdmin ->
                            "Ведутся технические работы, у вас fastconnect"
                        currentUser.isAdmin ->
                            "Тех. режим активен • Режим Администратора"
                        else ->
                            "Ведутся технические работы • Доступ модератора"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GoldCoin.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("fastconnect_maintenance_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Engineering,
                            contentDescription = null,
                            tint = GoldCoin,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "  $bannerText",
                            color = GoldCoin,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                var showConnectionBanner by remember { mutableStateOf(false) }
                LaunchedEffect(isOffline) {
                    if (isOffline) {
                        delay(3000L)
                        showConnectionBanner = true
                    } else {
                        showConnectionBanner = false
                    }
                }

                AnimatedVisibility(
                    visible = showConnectionBanner,
                    enter = fadeIn(tween(260)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(220)) + shrinkVertically(tween(220))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyanGlow.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("offline_status_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = CyanGlow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Соединение...",
                            color = CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                val pendingStarOrder = activePendingStarsOrder
                if (pendingStarOrder != null && !showStarsCodeDialog) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GoldCoin.copy(alpha = 0.18f))
                            .clickable { repository.openStarsCodeDialog() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("stars_pending_code_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⭐ Ожидается оплата ${pendingStarOrder.starsAmount} ★ • Код: ${pendingStarOrder.payCode}",
                            color = GoldCoin,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Открыть",
                            color = CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CyanGlow.copy(alpha = 0.14f))
                                .clickable { repository.openStarsCodeDialog() }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("stars_pending_banner_open_button")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Отменить заказ звёзд",
                            tint = Color(0xFFF87171),
                            modifier = Modifier
                                .size(22.dp)
                                .clickable {
                                    scope.launch { repository.cancelActiveStarsOrder() }
                                }
                                .testTag("stars_pending_banner_cancel_button")
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val saveableStateHolder = rememberSaveableStateHolder()
                    saveableStateHolder.SaveableStateProvider(currentScreen) {
                        when (currentScreen) {
                            AppScreen.AI -> AiTutorScreen(
                                currentUser = currentUser,
                                repository = repository,
                                onNavigateToSubscriptions = { key ->
                                    subscriptionHighlightKey = key
                                    currentScreen = AppScreen.SUBSCRIPTIONS
                                }
                            )
                            AppScreen.SUBSCRIPTIONS -> SubscriptionsScreen(
                                currentUser = currentUser,
                                repository = repository,
                                highlightKey = subscriptionHighlightKey,
                                onConsumeHighlight = { subscriptionHighlightKey = null }
                            )
                            AppScreen.USERS -> AdminHubScreen(
                                currentUser = currentUser,
                                repository = repository
                            )
                            AppScreen.SETTINGS -> SettingsScreen(
                                currentUser = currentUser,
                                repository = repository,
                                onLogout = { /* StateFlow updates automatically */ },
                                onOpenSubscriptions = { key ->
                                    subscriptionHighlightKey = key
                                    currentScreen = AppScreen.SUBSCRIPTIONS
                                }
                            )
                        }
                    }
                }
            }
        }

        if (pendingNotices.isNotEmpty()) {
            UserNoticePopupDialog(
                notice = pendingNotices.first(),
                totalCount = pendingNotices.size,
                onAcknowledge = { notice ->
                    scope.launch {
                        repository.dismissNotice(notice.id)
                    }
                }
            )
        }

        val activeUpdatePrompt = availableUpdatePrompt
        if (activeUpdatePrompt != null) {
            AppUpdatePromptDialog(
                updateInfo = activeUpdatePrompt,
                repository = repository,
                onDismissDeferred = {
                    repository.deferUpdate(activeUpdatePrompt)
                }
            )
        }

        ActiveSeasonalOverlays(
            showSnow = showSnow,
            showHalloween = showHalloween,
            showSummer = showSummer,
            showSpring = showSpring,
            showAutumn = showAutumn
        )

        if (pendingPostRegReferral) {
            PostRegistrationReferralDialog(
                repository = repository,
                onDismiss = { repository.dismissPostRegistrationReferral() }
            )
        }

        StreakMilestoneOverlay(
            milestoneDay = pendingMilestoneDay,
            onDismiss = { repository.clearPendingMilestoneAnimation() }
        )

        PaymentSuccessOverlay(
            data = pendingPaymentCelebration,
            onDismiss = { repository.clearPaymentCelebration() }
        )

        val dialogStarsOrder = activePendingStarsOrder
        if (showStarsCodeDialog && dialogStarsOrder != null) {
            StarsPaymentCodeDialog(
                order = dialogStarsOrder,
                botUsername = systemSettings.normalizedStarsBotUsername(),
                onDismiss = { repository.dismissStarsCodeDialog() },
                onCancelOrder = {
                    scope.launch {
                        repository.cancelActiveStarsOrder()
                    }
                }
            )
        }
    }
}

@Composable
private fun MainBottomBarImeHost(
    currentScreen: AppScreen,
    isModeratorOrAdmin: Boolean,
    onSelectScreen: (AppScreen) -> Unit
) {
    val density = LocalDensity.current
    val showBottomBar = WindowInsets.ime.getBottom(density) == 0
    if (showBottomBar) {
        CustomLiquidBottomBar(
            currentScreen = currentScreen,
            isModeratorOrAdmin = isModeratorOrAdmin,
            onSelectScreen = onSelectScreen
        )
    }
}

@Immutable
private data class LiquidNavTab(
    val screen: AppScreen,
    val title: String,
    val icon: ImageVector,
    val testTag: String
)

private val AppleActiveBlue = Color(0xFF2997FF)

@Composable
fun CustomLiquidBottomBar(
    currentScreen: AppScreen,
    isModeratorOrAdmin: Boolean,
    onSelectScreen: (AppScreen) -> Unit
) {
    val tabs = remember(isModeratorOrAdmin) {
        buildList {
            add(LiquidNavTab(AppScreen.AI, "ИИ", Icons.Default.AutoAwesome, "nav_ai"))
            add(LiquidNavTab(AppScreen.SUBSCRIPTIONS, "Подписки", Icons.Default.WorkspacePremium, "nav_subs"))
            if (isModeratorOrAdmin) {
                add(LiquidNavTab(AppScreen.USERS, "Админка", Icons.Default.Shield, "nav_users"))
            }
            add(LiquidNavTab(AppScreen.SETTINGS, "Настройки", Icons.Default.Settings, "nav_settings"))
        }
    }

    val selectedIndex = tabs.indexOfFirst { it.screen == currentScreen }.coerceAtLeast(0)
    val latestTabs by rememberUpdatedState(tabs)
    val latestSelectedIdx by rememberUpdatedState(selectedIndex)
    val latestOnSelectScreen by rememberUpdatedState(onSelectScreen)

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isDragging by remember { mutableStateOf(false) }
    var dragHoveredIdx by remember { mutableIntStateOf(-1) }
    val capsuleIndexAnim = remember { Animatable(selectedIndex.toFloat()) }
    val dragStretchAnim = remember { Animatable(0f) }

    LaunchedEffect(selectedIndex, tabs.size, isDragging) {
        if (!isDragging) {
            capsuleIndexAnim.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = 620f
                )
            )
        }
    }

    val dockShape = remember { RoundedCornerShape(34.dp) }
    val dockBgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xC610192B),
                Color(0xD80A1120)
            )
        )
    }
    val dockBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x78FFFFFF),
                Color(0x22FFFFFF),
                Color(0x46FFFFFF)
            )
        )
    }
    val thumbBgBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x4CFFFFFF),
                Color(0x262997FF),
                Color(0x1EFFFFFF)
            )
        )
    }
    val thumbBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xAEFFFFFF),
                Color(0x3DFFFFFF),
                Color(0x62FFFFFF)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(dockBgBrush, dockShape)
                .border(1.dp, dockBorderBrush, dockShape)
                .padding(horizontal = 5.dp, vertical = 5.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .pointerInput(tabs.size) {
                        val count = tabs.size
                        if (count <= 1) return@pointerInput
                        var pointerX = 0f
                        var lastHapticIdx = -1
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                pointerX = offset.x.coerceIn(0f, size.width.toFloat())
                                val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                                val startIdx = ((pointerX / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                                val hovered = startIdx.roundToInt().coerceIn(0, count - 1)
                                lastHapticIdx = hovered
                                dragHoveredIdx = hovered
                                scope.launch {
                                    capsuleIndexAnim.snapTo(startIdx)
                                    dragStretchAnim.snapTo(0.06f)
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val slotW = (size.width.toFloat() / count).coerceAtLeast(1f)
                                pointerX = change.position.x.coerceIn(0f, size.width.toFloat())
                                val nextPos = ((pointerX / slotW) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                                val nextStretch = (0.04f + abs(dragAmount) / 28f).coerceIn(0.04f, 0.14f)
                                scope.launch {
                                    capsuleIndexAnim.snapTo(nextPos)
                                    dragStretchAnim.snapTo(nextStretch)
                                }

                                val hovered = nextPos.roundToInt().coerceIn(0, count - 1)
                                if (hovered != lastHapticIdx) {
                                    lastHapticIdx = hovered
                                    dragHoveredIdx = hovered
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = {
                                val activeTabs = latestTabs
                                val nearest = capsuleIndexAnim.value.roundToInt().coerceIn(0, activeTabs.lastIndex)
                                isDragging = false
                                dragHoveredIdx = -1
                                if (nearest != latestSelectedIdx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnSelectScreen(activeTabs[nearest].screen)
                                }
                                scope.launch {
                                    launch {
                                        dragStretchAnim.animateTo(
                                            0f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f)
                                        )
                                    }
                                    capsuleIndexAnim.animateTo(
                                        targetValue = nearest.toFloat(),
                                        animationSpec = spring(
                                            dampingRatio = 0.74f,
                                            stiffness = 620f
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                val fallback = latestSelectedIdx
                                isDragging = false
                                dragHoveredIdx = -1
                                scope.launch {
                                    launch {
                                        dragStretchAnim.animateTo(
                                            0f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f)
                                        )
                                    }
                                    capsuleIndexAnim.animateTo(
                                        targetValue = fallback.toFloat(),
                                        animationSpec = spring(
                                            dampingRatio = 0.74f,
                                            stiffness = 620f
                                        )
                                    )
                                }
                            }
                        )
                    }
            ) {
                val count = tabs.size.coerceAtLeast(1)
                val tabWidth = maxWidth / count
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val thumbShape = remember { RoundedCornerShape(29.dp) }

                // Floating iOS 26 liquid glass capsule thumb - purely GPU layer transform, zero relayout/recomposition
                Box(
                    modifier = Modifier
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val s = dragStretchAnim.value
                            translationX = capsuleIndexAnim.value * tabWidthPx
                            scaleX = 1f + s
                            scaleY = 1f - (s * 0.40f)
                        }
                        .background(thumbBgBrush, thumbShape)
                        .border(1.dp, thumbBorderBrush, thumbShape)
                )

                val visualIdx = if (isDragging && dragHoveredIdx in tabs.indices) dragHoveredIdx else selectedIndex
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        val isHighlighted = idx == visualIdx
                        val isSelectedTab = tab.screen == currentScreen
                        BottomNavItem(
                            title = tab.title,
                            icon = tab.icon,
                            isSelected = isHighlighted,
                            onClick = {
                                if (!isSelectedTab) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectScreen(tab.screen)
                                }
                            },
                            testTag = tab.testTag,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BottomNavItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 0.97f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_item_scale"
    )
    val contentTint by animateColorAsState(
        targetValue = if (isSelected) AppleActiveBlue else Color(0xFFEAF2FF),
        animationSpec = tween(160),
        label = "nav_item_tint"
    )

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(29.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(color = AppleActiveBlue)
            ) { onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = contentTint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            color = contentTint,
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
