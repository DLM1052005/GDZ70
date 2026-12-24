package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.BuildConfig
import com.example.data.db.MaterialAttachmentsPayload
import com.example.data.db.PostgresDbManager
import com.example.data.db.PostgresMessengerDao
import com.example.data.db.PostgresShopDao
import com.example.data.db.PostgresSupportDao
import com.example.data.db.PostgresUpdatesDao
import com.example.data.db.TgAuthRequest
import com.example.data.model.AiChatSession
import com.example.data.model.AiChatSummary
import com.example.data.model.AiMessage
import com.example.data.model.AiResponseMode
import com.example.data.model.AppUpdateInfo
import com.example.data.model.AppVersionUtils
import com.example.data.model.BackgroundKind
import com.example.data.model.BackgroundPlacementCrops
import com.example.data.model.BlockedUserSummary
import com.example.data.model.ChatMember
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageEditRecord
import com.example.data.model.ChatMessageKind
import com.example.data.model.ChatMessageReactionSummary
import com.example.data.model.ChatPaymentRequest
import com.example.data.model.ChatRoom
import com.example.data.model.ChatRoomKind
import com.example.data.model.CryptoOrder
import com.example.data.model.GroupModeratorPermissions
import com.example.data.model.GroupRole
import com.example.data.model.GroupSettings
import com.example.ui.components.PaymentCelebrationData
import com.example.ui.components.PaymentCelebrationRole
import com.example.data.model.ForceEditNotificationMode
import com.example.data.model.MaterialItem
import com.example.data.model.MaterialViewAudit
import com.example.data.model.MessagePrivacyPolicy
import com.example.data.model.OnlinePrivacyPolicy
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.ProfileChangeAudit
import com.example.data.model.ReferralSummary
import com.example.data.model.SandboxDepositReceipt
import com.example.data.model.StreakAndReferralEconomics
import com.example.data.model.StarsConstants
import com.example.data.model.StarsOrder
import com.example.data.model.SubscriptionTier
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.TonTransactionItem
import com.example.data.model.TonWalletOverview
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import com.example.data.model.UserNotification
import com.example.data.model.UserOnlineSession
import com.example.data.model.UserPermissions
import com.example.data.model.UserRole
import com.example.data.model.UserWarning
import com.example.data.network.TonGramService
import com.example.ui.components.PaymentCurrency
import com.example.util.DeviceFingerprintHelper
import com.example.util.EntryGeoAndWifiTelemetry
import com.example.util.GeoAndWifiHelper
import com.example.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class GdzRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("gdz_app_prefs", Context.MODE_PRIVATE)

    private val offlineCacheDir: File by lazy {
        File(context.filesDir, "offline_cache").apply { mkdirs() }
    }
    private val blobsDir: File by lazy {
        File(offlineCacheDir, "blobs").apply { mkdirs() }
    }
    private val aiChatsDir: File by lazy {
        File(offlineCacheDir, "ai_chats").apply { mkdirs() }
    }
    private val systemSettingsFile: File by lazy { File(offlineCacheDir, "system_settings.json") }
    private val materialsIndexFile: File by lazy { File(offlineCacheDir, "materials_index.json") }
    private val blobsMetaFile: File by lazy { File(offlineCacheDir, "blobs_meta.json") }

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _isLiquidGlass = MutableStateFlow(prefs.getBoolean("pref_liquid_glass", true))
    val isLiquidGlass: StateFlow<Boolean> = _isLiquidGlass.asStateFlow()

    private val _isEnhancedAi = MutableStateFlow(prefs.getBoolean("pref_enhanced_ai", false))
    val isEnhancedAi: StateFlow<Boolean> = _isEnhancedAi.asStateFlow()

    private val _isUserSnowEnabled = MutableStateFlow(prefs.getBoolean("pref_user_snow_enabled", true))
    val isUserSnowEnabled: StateFlow<Boolean> = _isUserSnowEnabled.asStateFlow()

    private val _isUserHalloweenEnabled = MutableStateFlow(prefs.getBoolean("pref_user_halloween_enabled", true))
    val isUserHalloweenEnabled: StateFlow<Boolean> = _isUserHalloweenEnabled.asStateFlow()

    private val _isUserSummerEnabled = MutableStateFlow(prefs.getBoolean("pref_user_summer_enabled", true))
    val isUserSummerEnabled: StateFlow<Boolean> = _isUserSummerEnabled.asStateFlow()

    private val _isUserSpringEnabled = MutableStateFlow(prefs.getBoolean("pref_user_spring_enabled", true))
    val isUserSpringEnabled: StateFlow<Boolean> = _isUserSpringEnabled.asStateFlow()

    private val _isUserAutumnEnabled = MutableStateFlow(prefs.getBoolean("pref_user_autumn_enabled", true))
    val isUserAutumnEnabled: StateFlow<Boolean> = _isUserAutumnEnabled.asStateFlow()

    private val _isViewingMaterialContent = MutableStateFlow(false)
    val isViewingMaterialContent: StateFlow<Boolean> = _isViewingMaterialContent.asStateFlow()

    @Volatile
    private var materialViewerRefCount = 0

    private val _pendingNotices = MutableStateFlow<List<UserNotification>>(emptyList())
    val pendingNotices: StateFlow<List<UserNotification>> = _pendingNotices.asStateFlow()

    private val _systemSettings = MutableStateFlow(SystemSettings())
    val systemSettings: StateFlow<SystemSettings> = _systemSettings.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _deferredUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val deferredUpdate: StateFlow<AppUpdateInfo?> = _deferredUpdate.asStateFlow()

    private val _availableUpdatePrompt = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdatePrompt: StateFlow<AppUpdateInfo?> = _availableUpdatePrompt.asStateFlow()

    private val _pendingPostRegistrationReferral = MutableStateFlow(false)
    val pendingPostRegistrationReferral: StateFlow<Boolean> = _pendingPostRegistrationReferral.asStateFlow()

    private val _pendingMilestoneAnimation = MutableStateFlow<Int?>(null)
    val pendingMilestoneAnimation: StateFlow<Int?> = _pendingMilestoneAnimation.asStateFlow()

    private val _pendingPaymentCelebration = MutableStateFlow<PaymentCelebrationData?>(null)
    val pendingPaymentCelebration: StateFlow<PaymentCelebrationData?> = _pendingPaymentCelebration.asStateFlow()

    private val _todayActiveSeconds = MutableStateFlow(0)
    val todayActiveSeconds: StateFlow<Int> = _todayActiveSeconds.asStateFlow()

    private val _referralSummary = MutableStateFlow<ReferralSummary?>(null)
    val referralSummary: StateFlow<ReferralSummary?> = _referralSummary.asStateFlow()

    private val _tonWalletOverview = MutableStateFlow<TonWalletOverview?>(null)
    val tonWalletOverview: StateFlow<TonWalletOverview?> = _tonWalletOverview.asStateFlow()

    private val _shopBackgrounds = MutableStateFlow<List<ProfileBackgroundItem>>(emptyList())
    val shopBackgrounds: StateFlow<List<ProfileBackgroundItem>> = _shopBackgrounds.asStateFlow()

    private val _activePendingStarsOrder = MutableStateFlow<StarsOrder?>(null)
    val activePendingStarsOrder: StateFlow<StarsOrder?> = _activePendingStarsOrder.asStateFlow()

    private val _showStarsCodeDialog = MutableStateFlow(false)
    val showStarsCodeDialog: StateFlow<Boolean> = _showStarsCodeDialog.asStateFlow()

    private val backgroundByIdCache = ConcurrentHashMap<Int, ProfileBackgroundItem>()
    private val shopBackgroundsFile: File by lazy { File(offlineCacheDir, "shop_backgrounds_cache.json") }
    private val chatRoomsCacheFile: File by lazy { File(offlineCacheDir, "chat_rooms_cache.json") }
    private val cachedUsersFile: File by lazy { File(offlineCacheDir, "cached_users_v1.json") }
    private val chatMessagesDir: File by lazy { File(offlineCacheDir, "chat_messages").apply { mkdirs() } }
    private val chatMembersDir: File by lazy { File(offlineCacheDir, "chat_members").apply { mkdirs() } }

    @Volatile
    private var lastStreakSyncElapsedSec = -1

    @Volatile
    private var offlineOverrideForTest: Boolean? = null

    @Volatile
    private var cachedPreAuthTelemetry: EntryGeoAndWifiTelemetry? = null

    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val onlineSessionMutex = Mutex()
    private val offlineSyncMutex = Mutex()
    private val streakSyncMutex = Mutex()
    private val globalPaymentPollMutex = Mutex()
    private val cacheFileLock = Any()
    private var activeOnlineSessionId: Int? = null
    private var activeOnlineSessionUserId: Int? = null

    @Volatile
    private var memoryMaterialsSnapshot: List<MaterialItem>? = null
    @Volatile
    private var memoryUsersAllSnapshot: List<User> = emptyList()
    @Volatile
    private var memoryChatRoomsSnapshot: List<ChatRoom> = emptyList()
    @Volatile
    private var memoryGhostRoomIdsSnapshot: Set<Int> = emptySet()
    private val memoryRoomMembersMap = ConcurrentHashMap<Int, List<ChatMember>>()
    private val memoryRoomMessagesMap = ConcurrentHashMap<Int, List<ChatMessage>>()

    init {
        restoreSession()
        restoreCachedSystemSettings()
        restoreCachedShopBackgrounds()
        restoreCachedMessengerData()
        restoreDeferredUpdate()
        updateOfflineFromSystemNetwork()
        registerNetworkCallbackSafe()
    }

    private fun clearCorruptSessionPrefs() {
        val keepGlass = prefs.getBoolean("pref_liquid_glass", true)
        val keepEnhancedAi = prefs.getBoolean("pref_enhanced_ai", false)
        prefs.edit()
            .clear()
            .putBoolean("pref_liquid_glass", keepGlass)
            .putBoolean("pref_enhanced_ai", keepEnhancedAi)
            .putBoolean("pref_user_snow_enabled", true)
            .putBoolean("pref_user_halloween_enabled", true)
            .putBoolean("pref_user_summer_enabled", true)
            .putBoolean("pref_user_spring_enabled", true)
            .putBoolean("pref_user_autumn_enabled", true)
            .commit()
    }

    private fun restoreSession() {
        val savedId = prefs.getInt("user_id", -1)
        val savedLogin = (prefs.getString("user_login", "") ?: "").trim()
        if (savedId <= 0 || savedLogin.isBlank()) {
            if (savedId != -1 || prefs.contains("user_login") || prefs.contains("user_first_name")) {
                clearCorruptSessionPrefs()
            }
            return
        }
        val today = TimeUtils.todayMskDate()
        val curMonth = TimeUtils.currentMskMonth()
        val savedActiveDate = prefs.getString("user_today_active_date", "") ?: ""
        val savedActiveSec = if (savedActiveDate == today) prefs.getInt("user_today_active_sec", 0) else 0
        val savedIsPremium = prefs.getBoolean("user_is_premium", false)
        val savedSubTier = SubscriptionTier.fromString(
            prefs.getString("user_subscription_tier", null),
            fallbackIsPremium = savedIsPremium
        )
        val savedTokensPeriod = prefs.getString("user_ai_tokens_period", curMonth) ?: curMonth
        val savedTokensUsed = if (savedTokensPeriod == curMonth) prefs.getLong("user_ai_tokens_used", 0L) else 0L
        val savedPhotosDate = prefs.getString("user_ai_photos_date", today) ?: today
        val savedPhotosToday = if (savedPhotosDate == today) prefs.getInt("user_ai_photos_today", 0) else 0
        val user = User(
            id = savedId,
            login = savedLogin,
            firstName = prefs.getString("user_first_name", "") ?: "",
            lastName = prefs.getString("user_last_name", "") ?: "",
            schoolClass = prefs.getString("user_class", "") ?: "",
            role = UserRole.fromString(prefs.getString("user_role", "STUDENT") ?: "STUDENT"),
            isPremium = savedIsPremium || savedSubTier != SubscriptionTier.NONE,
            subscriptionTier = savedSubTier,
            premiumUntilEpochMs = prefs.getLong("user_premium_until_ms", -1L).let { if (it > 0L) it else null },
            premiumCoins = prefs.getInt("user_coins", 0),
            aiTokensUsed = savedTokensUsed,
            aiTokensBonus = prefs.getLong("user_ai_tokens_bonus", 0L),
            aiTokensPeriod = savedTokensPeriod,
            aiPhotosToday = savedPhotosToday,
            aiPhotosDate = savedPhotosDate,
            lastDailyRewardDate = prefs.getString("user_last_reward", "") ?: "",
            bio = prefs.getString("user_bio", "") ?: "",
            avatarAccent = prefs.getString("user_avatar_accent", "cyan") ?: "cyan",
            nickColor1 = prefs.getString("user_nick_color_1", "") ?: "",
            nickColor2 = prefs.getString("user_nick_color_2", "") ?: "",
            securityCode = prefs.getString("user_security_code", "") ?: "",
            isBanned = prefs.getBoolean("user_is_banned", false),
            banReason = prefs.getString("user_ban_reason", "") ?: "",
            banUntilEpochMs = prefs.getLong("user_ban_until_ms", -1L).let { if (it > 0L) it else null },
            warningCount = prefs.getInt("user_warning_count", 0),
            permissionsJson = prefs.getString("user_permissions_json", "") ?: "",
            chatUsername = prefs.getString("user_chat_username", "") ?: "",
            avatarBase64 = prefs.getString("user_avatar_b64", "") ?: "",
            hideRolePrefix = prefs.getBoolean("user_hide_role_prefix", false),
            streakDays = prefs.getInt("user_streak_days", 0),
            lastStreakDate = prefs.getString("user_last_streak_date", "") ?: "",
            todayActiveSeconds = savedActiveSec,
            todayActiveDate = today,
            unlockedMilestones = StreakAndReferralEconomics.parseMilestonesJson(
                prefs.getString("user_unlocked_milestones", "")
            ),
            lastStreakCoinDate = prefs.getString("user_last_streak_coin_date", "") ?: "",
            referralCode = prefs.getString("user_referral_code", "") ?: "",
            referredByUserId = prefs.getInt("user_referred_by_uid", -1).let { if (it > 0) it else null },
            referredAt = prefs.getString("user_referred_at", "") ?: "",
            referral4dPremiumPaid = prefs.getBoolean("user_ref_4d_prem_paid", false),
            referralEarnedCoins = prefs.getInt("user_ref_earned_coins", 0),
            deviceModel = prefs.getString("user_device_model", "") ?: "",
            deviceCustomName = prefs.getString("user_device_custom_name", "") ?: "",
            deviceOs = prefs.getString("user_device_os", "") ?: "",
            deviceShell = prefs.getString("user_device_shell", "") ?: "",
            lastWifiSsid = prefs.getString("user_wifi_ssid", "") ?: "",
            wifiHistoryJson = prefs.getString("user_wifi_history_json", "[]") ?: "[]",
            privacyMessages = prefs.getString("user_privacy_messages", "EVERYONE") ?: "EVERYONE",
            privacyOnline = prefs.getString("user_privacy_online", "EVERYONE") ?: "EVERYONE",
            activeBackgroundId = prefs.getInt("user_active_bg_id", 0),
            bgCropsJson = prefs.getString("user_bg_crops_json", "") ?: "",
            tgUserId = prefs.getLong("user_tg_user_id", 0L),
            notifySupportApp = prefs.getBoolean("user_notify_support_app", true),
            notifyChatsApp = prefs.getBoolean("user_notify_chats_app", true),
            notifySupportTg = prefs.getBoolean("user_notify_support_tg", true),
            notifyChatsTg = prefs.getBoolean("user_notify_chats_tg", true)
        )
        _currentUser.value = user
        _todayActiveSeconds.value = savedActiveSec
    }

    @Volatile
    private var lastUserSyncMs: Long = 0L

    private fun saveSession(user: User, markFreshSync: Boolean = true) {
        if (user.id <= 0 || user.login.isBlank()) return
        if (markFreshSync) {
            lastUserSyncMs = System.currentTimeMillis()
        }
        val today = TimeUtils.todayMskDate()
        val effectiveLocalActive = if (user.todayActiveDate == today) {
            maxOf(user.todayActiveSeconds, _todayActiveSeconds.value)
        } else {
            _todayActiveSeconds.value
        }
        _todayActiveSeconds.value = effectiveLocalActive
        val resolvedTier = if (user.subscriptionTier != SubscriptionTier.NONE) {
            user.subscriptionTier
        } else if (user.isPremium) {
            SubscriptionTier.ULTRA
        } else {
            SubscriptionTier.NONE
        }
        val resolvedIsPremium = user.isPremium || resolvedTier != SubscriptionTier.NONE
        prefs.edit()
            .putInt("user_id", user.id)
            .putString("user_login", user.login.trim())
            .putString("user_first_name", user.firstName)
            .putString("user_last_name", user.lastName)
            .putString("user_class", user.schoolClass)
            .putString("user_role", user.role.name)
            .putBoolean("user_is_premium", resolvedIsPremium)
            .putString("user_subscription_tier", resolvedTier.name)
            .putLong("user_premium_until_ms", user.premiumUntilEpochMs ?: -1L)
            .putInt("user_coins", user.premiumCoins)
            .putLong("user_ai_tokens_used", user.aiTokensUsed)
            .putLong("user_ai_tokens_bonus", user.aiTokensBonus)
            .putString("user_ai_tokens_period", user.aiTokensPeriod)
            .putInt("user_ai_photos_today", user.aiPhotosToday)
            .putString("user_ai_photos_date", user.aiPhotosDate)
            .putString("user_last_reward", user.lastDailyRewardDate)
            .putString("user_bio", user.bio)
            .putString("user_avatar_accent", user.avatarAccent)
            .putString("user_nick_color_1", user.nickColor1)
            .putString("user_nick_color_2", user.nickColor2)
            .putString("user_security_code", user.securityCode)
            .putBoolean("user_is_banned", user.isBanned)
            .putString("user_ban_reason", user.banReason)
            .putLong("user_ban_until_ms", user.banUntilEpochMs ?: -1L)
            .putInt("user_warning_count", user.warningCount)
            .putString("user_permissions_json", user.permissionsJson)
            .putString("user_chat_username", user.chatUsername)
            .putString("user_avatar_b64", user.avatarBase64)
            .putBoolean("user_hide_role_prefix", user.hideRolePrefix)
            .putInt("user_streak_days", user.streakDays)
            .putString("user_last_streak_date", user.lastStreakDate)
            .putInt("user_today_active_sec", effectiveLocalActive)
            .putString("user_today_active_date", today)
            .putString("user_unlocked_milestones", StreakAndReferralEconomics.toMilestonesJson(user.unlockedMilestones))
            .putString("user_last_streak_coin_date", user.lastStreakCoinDate)
            .putString("user_referral_code", user.referralCode)
            .putInt("user_referred_by_uid", user.referredByUserId ?: -1)
            .putString("user_referred_at", user.referredAt)
            .putBoolean("user_ref_4d_prem_paid", user.referral4dPremiumPaid)
            .putInt("user_ref_earned_coins", user.referralEarnedCoins)
            .putString("user_device_model", user.deviceModel)
            .putString("user_device_custom_name", user.deviceCustomName)
            .putString("user_device_os", user.deviceOs)
            .putString("user_device_shell", user.deviceShell)
            .putString("user_wifi_ssid", user.lastWifiSsid)
            .putString("user_wifi_history_json", user.wifiHistoryJson)
            .putString("user_privacy_messages", user.privacyMessages)
            .putString("user_privacy_online", user.privacyOnline)
            .putInt("user_active_bg_id", user.activeBackgroundId)
            .putString("user_bg_crops_json", user.bgCropsJson)
            .putLong("user_tg_user_id", user.tgUserId)
            .putBoolean("user_notify_support_app", user.notifySupportApp)
            .putBoolean("user_notify_chats_app", user.notifyChatsApp)
            .putBoolean("user_notify_support_tg", user.notifySupportTg)
            .putBoolean("user_notify_chats_tg", user.notifyChatsTg)
            .commit()
        _currentUser.value = user.copy(
            login = user.login.trim(),
            isPremium = resolvedIsPremium,
            subscriptionTier = resolvedTier,
            todayActiveSeconds = effectiveLocalActive,
            todayActiveDate = today
        )
        try {
            com.example.sync.BackgroundSyncController.syncWithState(context)
        } catch (_: Throwable) {
        }
    }

    fun setLiquidGlass(enabled: Boolean) {
        prefs.edit().putBoolean("pref_liquid_glass", enabled).apply()
        _isLiquidGlass.value = enabled
    }

    fun setEnhancedAi(enabled: Boolean) {
        prefs.edit().putBoolean("pref_enhanced_ai", enabled).apply()
        _isEnhancedAi.value = enabled
    }

    fun setUserSnowEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_user_snow_enabled", enabled).apply()
        _isUserSnowEnabled.value = enabled
    }

    fun setUserHalloweenEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_user_halloween_enabled", enabled).apply()
        _isUserHalloweenEnabled.value = enabled
    }

    fun setUserSummerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_user_summer_enabled", enabled).apply()
        _isUserSummerEnabled.value = enabled
    }

    fun setUserSpringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_user_spring_enabled", enabled).apply()
        _isUserSpringEnabled.value = enabled
    }

    fun setUserAutumnEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_user_autumn_enabled", enabled).apply()
        _isUserAutumnEnabled.value = enabled
    }

    fun setMaterialViewingActive(active: Boolean) {
        synchronized(this) {
            materialViewerRefCount = if (active) {
                materialViewerRefCount + 1
            } else {
                (materialViewerRefCount - 1).coerceAtLeast(0)
            }
            _isViewingMaterialContent.value = materialViewerRefCount > 0
        }
    }

    internal fun setOfflineForTest(offline: Boolean?) {
        offlineOverrideForTest = offline
        if (offline != null) {
            _isOffline.value = offline
        } else {
            updateOfflineFromSystemNetwork()
        }
    }

    fun hasActiveNetwork(): Boolean {
        offlineOverrideForTest?.let { return !it }
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork
            if (active != null) {
                val caps = cm.getNetworkCapabilities(active)
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true
                }
            }
            @Suppress("DEPRECATION")
            val allNets = cm.allNetworks
            allNets.any { net ->
                val caps = cm.getNetworkCapabilities(net)
                caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        } catch (_: Throwable) {
            true
        }
    }

    private fun updateOfflineFromSystemNetwork() {
        val forced = offlineOverrideForTest
        if (forced != null) {
            _isOffline.value = forced
            return
        }
        _isOffline.value = !hasActiveNetwork()
    }

    private fun markConnectionResult(dbReachable: Boolean) {
        val forced = offlineOverrideForTest
        if (forced != null) {
            _isOffline.value = forced
            return
        }
        // Only treat the app as offline when Android actually lacks an active internet network.
        // Transient 2G/weak-signal timeouts must NOT lock chats/admin/AI screens behind offline mode.
        _isOffline.value = if (dbReachable) false else !hasActiveNetwork()
    }

    private fun registerNetworkCallbackSafe() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (offlineOverrideForTest == null) {
                        _isOffline.value = false
                    }
                    sessionScope.launch {
                        PostgresDbManager.clearConnectionPool()
                        com.example.data.ai.AiChatManager.resumeInterruptedChats(this@GdzRepository)
                        refreshCurrentUser(force = true)
                    }
                }

                override fun onLost(network: Network) {
                    if (offlineOverrideForTest == null && !hasActiveNetwork()) {
                        _isOffline.value = true
                    }
                }
            })
        } catch (_: Throwable) {
        }
    }

    private fun restoreCachedSystemSettings() {
        try {
            if (!systemSettingsFile.exists()) return
            val obj = JSONObject(systemSettingsFile.readText())
            val cached = SystemSettings(
                maintenanceEnabled = obj.optBoolean("maintenanceEnabled", false),
                maintenanceAllowModerators = obj.optBoolean("maintenanceAllowModerators", true),
                maintenanceAllowFastConnect = obj.optBoolean("maintenanceAllowFastConnect", true),
                aiGlobalDisabled = obj.optBoolean("aiGlobalDisabled", false),
                aiDetailedDisabled = obj.optBoolean("aiDetailedDisabled", false),
                aiBriefDisabled = obj.optBoolean("aiBriefDisabled", false),
                bgTabDisabled = obj.optBoolean("bgTabDisabled", false),
                aiModelsJson = obj.optString("aiModelsJson", ""),
                subscriptionConfigJson = obj.optString("subscriptionConfigJson", ""),
                snowEnabled = obj.optBoolean("snowEnabled", false),
                halloweenEnabled = obj.optBoolean("halloweenEnabled", false),
                summerEnabled = obj.optBoolean("summerEnabled", false),
                springEnabled = obj.optBoolean("springEnabled", false),
                autumnEnabled = obj.optBoolean("autumnEnabled", false),
                premium30dRub = obj.optDouble("premium30dRub", TonConstants.DEFAULT_30D_RUB),
                premium30dGram = obj.optDouble("premium30dGram", 0.0),
                premium10dRub = obj.optDouble("premium10dRub", TonConstants.DEFAULT_10D_RUB),
                premium10dGram = obj.optDouble("premium10dGram", 0.0),
                premiumDiscountPercent = obj.optInt("premiumDiscountPercent", 0).coerceIn(0, 99),
                gramRubRate = obj.optDouble("gramRubRate", TonConstants.DEFAULT_GRAM_RUB_RATE),
                coinsPerRub = obj.optDouble("coinsPerRub", TonConstants.DEFAULT_COINS_PER_RUB),
                tonWalletAddress = obj.optString("tonWalletAddress", TonConstants.ADMIN_WALLET_ADDRESS)
                    .ifBlank { TonConstants.ADMIN_WALLET_ADDRESS },
                paymentSandboxEnabled = obj.optBoolean("paymentSandboxEnabled", false),
                starsBotUsername = obj.optString("starsBotUsername", ""),
                stars10dPrice = obj.optInt("stars10dPrice", StarsConstants.DEFAULT_10D_STARS).coerceAtLeast(1),
                stars30dPrice = obj.optInt("stars30dPrice", StarsConstants.DEFAULT_30D_STARS).coerceAtLeast(1),
                coinsPerStar = obj.optDouble("coinsPerStar", StarsConstants.DEFAULT_COINS_PER_STAR).coerceAtLeast(0.1),
                forceDisableLiquidGlassApp = obj.optBoolean("forceDisableLiquidGlassApp", false),
                forceDisableLiquidGlassMiniApp = obj.optBoolean("forceDisableLiquidGlassMiniApp", false),
                forceDisableFloatingMiniApp = obj.optBoolean("forceDisableFloatingMiniApp", false),
                tgAuthDisabledApk = obj.optBoolean("tgAuthDisabledApk", false),
                tgAuthDisabledMiniApp = obj.optBoolean("tgAuthDisabledMiniApp", false),
                payCoinsDisabledApk = obj.optBoolean("payCoinsDisabledApk", false),
                payCoinsDisabledTg = obj.optBoolean("payCoinsDisabledTg", false),
                payGramDisabledApk = obj.optBoolean("payGramDisabledApk", false),
                payGramDisabledTg = obj.optBoolean("payGramDisabledTg", false),
                payStarsDisabledApk = obj.optBoolean("payStarsDisabledApk", false),
                payStarsDisabledTg = obj.optBoolean("payStarsDisabledTg", false),
                updatedByName = obj.optString("updatedByName", ""),
                updatedAt = obj.optString("updatedAt", "")
            )
            applySystemSettingsSnapshot(cached)
        } catch (_: Exception) {
        }
    }

    private fun persistSystemSettingsToCache(settings: SystemSettings) {
        try {
            val obj = JSONObject().apply {
                put("maintenanceEnabled", settings.maintenanceEnabled)
                put("maintenanceAllowModerators", settings.maintenanceAllowModerators)
                put("maintenanceAllowFastConnect", settings.maintenanceAllowFastConnect)
                put("aiGlobalDisabled", settings.aiGlobalDisabled)
                put("aiDetailedDisabled", settings.aiDetailedDisabled)
                put("aiBriefDisabled", settings.aiBriefDisabled)
                put("bgTabDisabled", settings.bgTabDisabled)
                put("aiModelsJson", settings.aiModelsJson)
                put("subscriptionConfigJson", settings.subscriptionConfigJson)
                put("snowEnabled", settings.snowEnabled)
                put("halloweenEnabled", settings.halloweenEnabled)
                put("summerEnabled", settings.summerEnabled)
                put("springEnabled", settings.springEnabled)
                put("autumnEnabled", settings.autumnEnabled)
                put("premium30dRub", settings.premium30dRub)
                put("premium30dGram", settings.premium30dGram)
                put("premium10dRub", settings.premium10dRub)
                put("premium10dGram", settings.premium10dGram)
                put("premiumDiscountPercent", settings.premiumDiscountPercent)
                put("gramRubRate", settings.gramRubRate)
                put("coinsPerRub", settings.coinsPerRub)
                put("tonWalletAddress", settings.tonWalletAddress)
                put("paymentSandboxEnabled", settings.paymentSandboxEnabled)
                put("starsBotUsername", settings.starsBotUsername)
                put("stars10dPrice", settings.stars10dPrice)
                put("stars30dPrice", settings.stars30dPrice)
                put("coinsPerStar", settings.coinsPerStar)
                put("forceDisableLiquidGlassApp", settings.forceDisableLiquidGlassApp)
                put("forceDisableLiquidGlassMiniApp", settings.forceDisableLiquidGlassMiniApp)
                put("forceDisableFloatingMiniApp", settings.forceDisableFloatingMiniApp)
                put("tgAuthDisabledApk", settings.tgAuthDisabledApk)
                put("tgAuthDisabledMiniApp", settings.tgAuthDisabledMiniApp)
                put("payCoinsDisabledApk", settings.payCoinsDisabledApk)
                put("payCoinsDisabledTg", settings.payCoinsDisabledTg)
                put("payGramDisabledApk", settings.payGramDisabledApk)
                put("payGramDisabledTg", settings.payGramDisabledTg)
                put("payStarsDisabledApk", settings.payStarsDisabledApk)
                put("payStarsDisabledTg", settings.payStarsDisabledTg)
                put("updatedByName", settings.updatedByName)
                put("updatedAt", settings.updatedAt)
            }
            synchronized(cacheFileLock) {
                systemSettingsFile.writeText(obj.toString())
            }
        } catch (_: Exception) {
        }
    }

    internal fun applySystemSettingsSnapshot(settings: SystemSettings) {
        if (!settings.snowEnabled) {
            // Whenever global snow is disabled, reset local opt-out so next global enable starts ON for everyone
            if (!prefs.getBoolean("pref_user_snow_enabled", true)) {
                prefs.edit().putBoolean("pref_user_snow_enabled", true).apply()
            }
            if (!_isUserSnowEnabled.value) {
                _isUserSnowEnabled.value = true
            }
        }
        if (!settings.halloweenEnabled) {
            if (!prefs.getBoolean("pref_user_halloween_enabled", true)) {
                prefs.edit().putBoolean("pref_user_halloween_enabled", true).apply()
            }
            if (!_isUserHalloweenEnabled.value) {
                _isUserHalloweenEnabled.value = true
            }
        }
        if (!settings.summerEnabled) {
            if (!prefs.getBoolean("pref_user_summer_enabled", true)) {
                prefs.edit().putBoolean("pref_user_summer_enabled", true).apply()
            }
            if (!_isUserSummerEnabled.value) {
                _isUserSummerEnabled.value = true
            }
        }
        if (!settings.springEnabled) {
            if (!prefs.getBoolean("pref_user_spring_enabled", true)) {
                prefs.edit().putBoolean("pref_user_spring_enabled", true).apply()
            }
            if (!_isUserSpringEnabled.value) {
                _isUserSpringEnabled.value = true
            }
        }
        if (!settings.autumnEnabled) {
            if (!prefs.getBoolean("pref_user_autumn_enabled", true)) {
                prefs.edit().putBoolean("pref_user_autumn_enabled", true).apply()
            }
            if (!_isUserAutumnEnabled.value) {
                _isUserAutumnEnabled.value = true
            }
        }
        persistSystemSettingsToCache(settings)
        if (_systemSettings.value != settings) {
            _systemSettings.value = settings
        }
    }

    suspend fun refreshSystemSettings(): SystemSettings {
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return _systemSettings.value
        }
        val fetched = PostgresDbManager.getSystemSettingsOrNull()
        if (fetched != null) {
            markConnectionResult(true)
            withContext(Dispatchers.Main.immediate) {
                applySystemSettingsSnapshot(fetched)
            }
            return fetched
        }
        markConnectionResult(false)
        return _systemSettings.value
    }

    private suspend fun getFreshSystemSettings(): SystemSettings {
        if (hasActiveNetwork()) {
            val fetched = PostgresDbManager.getSystemSettingsOrNull()
            if (fetched != null) {
                markConnectionResult(true)
                withContext(Dispatchers.Main.immediate) {
                    applySystemSettingsSnapshot(fetched)
                }
                return fetched
            }
        }
        return _systemSettings.value
    }

    suspend fun updateSystemSettings(actor: User, next: SystemSettings): Result<SystemSettings> {
        val prev = _systemSettings.value
        if (next.maintenanceEnabled != prev.maintenanceEnabled ||
            next.maintenanceAllowModerators != prev.maintenanceAllowModerators ||
            next.maintenanceAllowFastConnect != prev.maintenanceAllowFastConnect
        ) {
            if (!actor.canToggleMaintenance()) {
                return Result.failure(Exception("Нет прав на управление техническим режимом"))
            }
        }
        if (next.aiGlobalDisabled != prev.aiGlobalDisabled && !actor.canToggleAiEnabled()) {
            return Result.failure(Exception("Нет прав на включение/отключение нейросети"))
        }
        if (next.aiDetailedDisabled != prev.aiDetailedDisabled && !actor.canToggleAiDetailed()) {
            return Result.failure(Exception("Нет прав на управление развёрнутым режимом ИИ"))
        }
        if (next.aiBriefDisabled != prev.aiBriefDisabled && !actor.canToggleAiBrief()) {
            return Result.failure(Exception("Нет прав на управление кратким режимом ИИ"))
        }
        if (next.bgTabDisabled != prev.bgTabDisabled && !actor.canToggleBgTabDisabled()) {
            return Result.failure(Exception("Нет прав на управление вкладкой фонов"))
        }
        if (next.aiModelsJson != prev.aiModelsJson && !actor.canManageAiModels()) {
            return Result.failure(Exception("Нет прав на управление моделями ИИ"))
        }
        if (next.subscriptionConfigJson != prev.subscriptionConfigJson && !actor.canManageSubscriptions()) {
            return Result.failure(Exception("Нет прав на управление тарифами и лимитами подписок"))
        }
        if (next.snowEnabled != prev.snowEnabled && !actor.canToggleSnowMode()) {
            return Result.failure(Exception("Нет прав на управление новогодним снегом"))
        }
        if (next.halloweenEnabled != prev.halloweenEnabled && !actor.canToggleHalloweenMode()) {
            return Result.failure(Exception("Нет прав на управление хеллоуин режимом"))
        }
        if (next.summerEnabled != prev.summerEnabled && !actor.canToggleSummerMode()) {
            return Result.failure(Exception("Нет прав на управление режимом лета"))
        }
        if (next.springEnabled != prev.springEnabled && !actor.canToggleSpringMode()) {
            return Result.failure(Exception("Нет прав на управление режимом весны"))
        }
        if (next.autumnEnabled != prev.autumnEnabled && !actor.canToggleAutumnMode()) {
            return Result.failure(Exception("Нет прав на управление режимом осени"))
        }
        if (next.forceDisableFloatingMiniApp != prev.forceDisableFloatingMiniApp &&
            !actor.canToggleFloatingMiniApp() &&
            !actor.canToggleMaintenance()
        ) {
            return Result.failure(Exception("Нет прав на управление плавающими тумблерами Mini App"))
        }
        if ((next.premium30dRub != prev.premium30dRub ||
                next.premium30dGram != prev.premium30dGram ||
                next.premium10dRub != prev.premium10dRub ||
                next.premium10dGram != prev.premium10dGram ||
                next.premiumDiscountPercent != prev.premiumDiscountPercent ||
                next.coinsPerRub != prev.coinsPerRub ||
                next.tonWalletAddress != prev.tonWalletAddress ||
                next.paymentSandboxEnabled != prev.paymentSandboxEnabled ||
                next.starsBotUsername != prev.starsBotUsername ||
                next.stars10dPrice != prev.stars10dPrice ||
                next.stars30dPrice != prev.stars30dPrice ||
                next.coinsPerStar != prev.coinsPerStar ||
                next.forceDisableLiquidGlassApp != prev.forceDisableLiquidGlassApp ||
                next.forceDisableLiquidGlassMiniApp != prev.forceDisableLiquidGlassMiniApp ||
                next.tgAuthDisabledApk != prev.tgAuthDisabledApk ||
                next.tgAuthDisabledMiniApp != prev.tgAuthDisabledMiniApp ||
                next.payCoinsDisabledApk != prev.payCoinsDisabledApk ||
                next.payCoinsDisabledTg != prev.payCoinsDisabledTg ||
                next.payGramDisabledApk != prev.payGramDisabledApk ||
                next.payGramDisabledTg != prev.payGramDisabledTg ||
                next.payStarsDisabledApk != prev.payStarsDisabledApk ||
                next.payStarsDisabledTg != prev.payStarsDisabledTg) && !actor.isAdmin
        ) {
            return Result.failure(Exception("Настройки оплаты, входа через Telegram, курса монет, скидок и жидкого стекла доступны только администратору"))
        }

        val res = PostgresDbManager.updateSystemSettings(
            settings = next,
            actorName = actor.fullName.ifBlank { actor.login }
        )
        res.getOrNull()?.let { saved ->
            markConnectionResult(true)
            withContext(Dispatchers.Main.immediate) {
                applySystemSettingsSnapshot(saved)
            }
        }
        return res
    }

    suspend fun refreshCurrentUser(force: Boolean = false): User? {
        val current = _currentUser.value ?: return null
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return current
        }
        if (!force && (System.currentTimeMillis() - lastUserSyncMs) < 5_000L) {
            return current
        }
        val fresh = PostgresDbManager.getUserById(current.id)
        val freshSettings = PostgresDbManager.getSystemSettingsOrNull()
        val dbOk = fresh != null || freshSettings != null
        markConnectionResult(dbOk)
        if (fresh == null && freshSettings != null) {
            if (PostgresDbManager.doesUserExist(current.id) == false) {
                withContext(Dispatchers.Main.immediate) {
                    logout()
                }
                return null
            }
        }

        val activeUser = fresh ?: current
        val notices = if (dbOk && !activeUser.isCurrentlyBanned()) {
            PostgresDbManager.getUnseenUserNotices(activeUser.id)
        } else {
            null
        }
        val newlyPaidChecks = if (dbOk && !activeUser.isCurrentlyBanned()) {
            PostgresDbManager.fetchAndMarkUnnotifiedPaidRequests(activeUser.id)
        } else {
            emptyList()
        }
        val simulatedPurchaseRub = if (dbOk && !activeUser.isCurrentlyBanned()) {
            PostgresDbManager.claimSimulatedPurchasePayload(activeUser.id)
        } else {
            null
        }
        if (dbOk && _shopBackgrounds.value.isEmpty()) {
            val catalog = PostgresShopDao.getShopBackgroundCatalog(activeUser.id, includeInactive = activeUser.isAdmin)
            if (catalog.isNotEmpty()) {
                cacheShopBackgrounds(catalog)
            }
        } else if (dbOk && activeUser.activeBackgroundId > 0 && backgroundByIdCache[activeUser.activeBackgroundId] == null) {
            fetchAndCacheBackgroundIfNeeded(activeUser.activeBackgroundId)
        }
        withContext(Dispatchers.Main.immediate) {
            if (fresh != null) {
                saveSession(fresh, markFreshSync = true)
            }
            if (freshSettings != null) {
                applySystemSettingsSnapshot(freshSettings)
            }
            if (notices != null) {
                _pendingNotices.value = notices
            }
            if (_pendingPaymentCelebration.value == null) {
                if (newlyPaidChecks.isNotEmpty()) {
                    val paid = newlyPaidChecks.first()
                    _pendingPaymentCelebration.value = PaymentCelebrationData(
                        rubAmount = paid.expectedRub,
                        role = PaymentCelebrationRole.FRIEND_PAID_FOR_ME,
                        counterPartyLogin = paid.paidByLogin.ifBlank { paid.paidByName },
                        bonusCoins = 0
                    )
                } else if (simulatedPurchaseRub != null) {
                    _pendingPaymentCelebration.value = PaymentCelebrationData(
                        rubAmount = simulatedPurchaseRub,
                        role = PaymentCelebrationRole.SELF_PURCHASE,
                        bonusCoins = 0
                    )
                }
            }
        }
        return activeUser
    }

    suspend fun syncPendingNotices() {
        val current = _currentUser.value ?: return
        if (current.isCurrentlyBanned() || !hasActiveNetwork()) return
        val notices = PostgresDbManager.getUnseenUserNotices(current.id)
        withContext(Dispatchers.Main.immediate) {
            if (_pendingNotices.value != notices) {
                _pendingNotices.value = notices
            }
        }
    }

    suspend fun dismissNotice(noticeId: Int) {
        val current = _currentUser.value ?: return
        _pendingNotices.value = _pendingNotices.value.filterNot { it.id == noticeId }
        PostgresDbManager.markUserNoticeSeen(noticeId, current.id)
    }

    suspend fun getAllUserNotifications(userId: Int): List<UserNotification> {
        return PostgresDbManager.getAllUserNotices(userId)
    }

    suspend fun deleteUserNotificationForAdmin(
        actor: User,
        targetUserId: Int,
        noticeId: Int
    ): Boolean {
        if (!actor.isAdmin) return false
        val ok = PostgresDbManager.deleteUserNotice(noticeId, targetUserId)
        if (ok && _currentUser.value?.id == targetUserId) {
            _pendingNotices.value = _pendingNotices.value.filterNot { it.id == noticeId }
        }
        return ok
    }

    suspend fun sendUserNotificationMessage(
        actor: User,
        targetUser: User,
        message: String,
        title: String = ""
    ): Result<UserNotification> {
        if (!actor.canSendUserMessages()) {
            return Result.failure(Exception("Нет прав на отправку сообщений пользователям"))
        }
        if (!actor.isAdmin && targetUser.isAdmin) {
            return Result.failure(Exception("Недостаточно прав для отправки сообщения администратору"))
        }
        if (targetUser.id == actor.id) {
            return Result.failure(Exception("Нельзя отправить сообщение самому себе"))
        }
        val issuerName = actor.fullName.ifBlank { actor.login }
        return PostgresDbManager.sendDirectUserNotice(
            targetUserId = targetUser.id,
            title = title,
            message = message,
            issuerName = issuerName
        )
    }

    suspend fun capturePreAuthGeoAndWifi(forceFresh: Boolean = false): EntryGeoAndWifiTelemetry {
        val existing = cachedPreAuthTelemetry
        val now = System.currentTimeMillis()
        if (!forceFresh && existing != null && (now - existing.capturedAtEpochMs) < 12_000L && existing.networkLabel.isNotBlank()) {
            return existing
        }
        val fresh = GeoAndWifiHelper.collectEntryTelemetry(context)
        cachedPreAuthTelemetry = fresh
        return fresh
    }

    suspend fun register(
        login: String,
        pass: String,
        firstName: String,
        lastName: String,
        schoolClass: String
    ): Result<User> {
        val fp = DeviceFingerprintHelper.collect(context)
        val telemetry = capturePreAuthGeoAndWifi(forceFresh = false)
        val result = PostgresDbManager.registerUser(login, pass, firstName, lastName, schoolClass, fp, telemetry)
        result.getOrNull()?.let { user ->
            markConnectionResult(true)
            val settings = PostgresDbManager.getSystemSettingsOrNull()
            withContext(Dispatchers.Main.immediate) {
                _todayActiveSeconds.value = 0
                saveSession(user)
                _pendingPostRegistrationReferral.value = true
                if (settings != null) {
                    applySystemSettingsSnapshot(settings)
                }
            }
            triggerBackgroundOfflineSync()
        }
        return result
    }

    fun dismissPostRegistrationReferral() {
        _pendingPostRegistrationReferral.value = false
    }

    suspend fun login(login: String, pass: String): Result<User> {
        val fp = DeviceFingerprintHelper.collect(context)
        val telemetry = capturePreAuthGeoAndWifi(forceFresh = false)
        val result = PostgresDbManager.loginUser(login, pass, fp, telemetry)
        result.getOrNull()?.let { user ->
            markConnectionResult(true)
            val settings = PostgresDbManager.getSystemSettingsOrNull()
            val notices = if (!user.isCurrentlyBanned()) {
                PostgresDbManager.getUnseenUserNotices(user.id)
            } else {
                null
            }
            withContext(Dispatchers.Main.immediate) {
                val today = TimeUtils.todayMskDate()
                _todayActiveSeconds.value = if (user.todayActiveDate == today) user.todayActiveSeconds else 0
                saveSession(user)
                if (settings != null) {
                    applySystemSettingsSnapshot(settings)
                }
                if (notices != null) {
                    _pendingNotices.value = notices
                }
            }
            triggerBackgroundOfflineSync()
        }
        return result
    }

    private suspend fun resolveTgAuthContext(): Triple<String, String, SystemSettings> {
        val fp = DeviceFingerprintHelper.collect(context)
        val deviceLabel = listOf(fp.customName, fp.model, fp.osVersion)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" • ")
            .ifBlank { android.os.Build.MODEL ?: "Android" }
        val freshSettings = getFreshSystemSettings()
        val botUsername = freshSettings.normalizedStarsBotUsername()
        return Triple(deviceLabel, botUsername, freshSettings)
    }

    suspend fun startTelegramAuth(): Result<Pair<TgAuthRequest, String>> {
        val (deviceLabel, botUsername, freshSettings) = resolveTgAuthContext()
        if (freshSettings.tgAuthDisabledApk) {
            return Result.failure(IllegalStateException("Вход и регистрация через Telegram для Android-приложения отключены администратором"))
        }
        val reqRes = PostgresDbManager.createTelegramAuthRequest(
            mode = "AUTO",
            deviceModel = deviceLabel,
            sourceApp = "APK"
        )
        return reqRes.map { it to botUsername }
    }

    suspend fun startPinnedLoginTelegramAuth(login: String): Result<Pair<TgAuthRequest, String>> {
        val (deviceLabel, botUsername, freshSettings) = resolveTgAuthContext()
        if (freshSettings.tgAuthDisabledApk) {
            return Result.failure(IllegalStateException("Вход и регистрация через Telegram для Android-приложения отключены администратором"))
        }
        val reqRes = PostgresDbManager.createPinnedLoginTelegramAuthRequest(
            login = login,
            deviceModel = deviceLabel,
            sourceApp = "APK"
        )
        return reqRes.map { it to botUsername }
    }

    suspend fun startBindTelegramAuth(): Result<Pair<TgAuthRequest, String>> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Сначала войдите в аккаунт"))
        val (deviceLabel, botUsername, _) = resolveTgAuthContext()
        val reqRes = PostgresDbManager.createBindTelegramAuthRequest(
            userId = user.id,
            userLogin = user.login,
            deviceModel = deviceLabel,
            sourceApp = "APK"
        )
        return reqRes.map { it to botUsername }
    }

    suspend fun unbindTelegramAccount(): Result<User> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Сначала войдите в аккаунт"))
        val res = PostgresDbManager.unbindTelegramFromUser(user.id)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun pollTelegramAuth(token: String): Result<Pair<TgAuthRequest, User?>> {
        val fp = DeviceFingerprintHelper.collect(context)
        val telemetry = capturePreAuthGeoAndWifi(forceFresh = false)
        val res = PostgresDbManager.pollTelegramAuthRequest(token, fp, telemetry)
        res.getOrNull()?.let { (req, user) ->
            if (req.isConfirmed && user != null) {
                markConnectionResult(true)
                val isBindOnly = req.mode.equals("BIND", ignoreCase = true)
                if (isBindOnly) {
                    withContext(Dispatchers.Main.immediate) {
                        saveSession(user)
                    }
                    return@let
                }
                val settings = PostgresDbManager.getSystemSettingsOrNull()
                val notices = if (!user.isCurrentlyBanned()) {
                    PostgresDbManager.getUnseenUserNotices(user.id)
                } else {
                    null
                }
                withContext(Dispatchers.Main.immediate) {
                    val today = TimeUtils.todayMskDate()
                    _todayActiveSeconds.value = if (user.todayActiveDate == today) user.todayActiveSeconds else 0
                    saveSession(user)
                    if (req.isRegistration) {
                        _pendingPostRegistrationReferral.value = true
                    }
                    if (settings != null) {
                        applySystemSettingsSnapshot(settings)
                    }
                    if (notices != null) {
                        _pendingNotices.value = notices
                    }
                }
                triggerBackgroundOfflineSync()
            }
        }
        return res
    }

    suspend fun cancelTelegramAuth(token: String) {
        PostgresDbManager.cancelTelegramAuthRequest(token)
    }

    fun logout() {
        val prevUserId = _currentUser.value?.id
        if (prevUserId != null && prevUserId > 0) {
            onAppBackgroundOrLogout(prevUserId)
        }
        val keepGlass = _isLiquidGlass.value
        val keepEnhancedAi = _isEnhancedAi.value
        prefs.edit()
            .clear()
            .putBoolean("pref_liquid_glass", keepGlass)
            .putBoolean("pref_enhanced_ai", keepEnhancedAi)
            .putBoolean("pref_user_snow_enabled", true)
            .putBoolean("pref_user_halloween_enabled", true)
            .putBoolean("pref_user_summer_enabled", true)
            .putBoolean("pref_user_spring_enabled", true)
            .putBoolean("pref_user_autumn_enabled", true)
            .commit()
        _isUserSnowEnabled.value = true
        _isUserHalloweenEnabled.value = true
        _isUserSummerEnabled.value = true
        _isUserSpringEnabled.value = true
        _isUserAutumnEnabled.value = true
        _currentUser.value = null
        try {
            com.example.sync.BackgroundSyncController.stopAll(context)
        } catch (_: Throwable) {
        }
        _pendingNotices.value = emptyList()
        _pendingPostRegistrationReferral.value = false
        _pendingMilestoneAnimation.value = null
        _pendingPaymentCelebration.value = null
        _activePendingStarsOrder.value = null
        _showStarsCodeDialog.value = false
        _todayActiveSeconds.value = 0
        _referralSummary.value = null
        cachedPreAuthTelemetry = null
        lastStreakSyncElapsedSec = -1
        memoryUsersAllSnapshot = emptyList()
        memoryChatRoomsSnapshot = emptyList()
        memoryGhostRoomIdsSnapshot = emptySet()
        memoryRoomMembersMap.clear()
        memoryRoomMessagesMap.clear()
        backgroundByIdCache.clear()
        _shopBackgrounds.value = emptyList()
        try {
            synchronized(cacheFileLock) {
                if (shopBackgroundsFile.exists()) shopBackgroundsFile.delete()
                if (chatRoomsCacheFile.exists()) chatRoomsCacheFile.delete()
                if (cachedUsersFile.exists()) cachedUsersFile.delete()
                chatMessagesDir.listFiles()?.forEach { it.delete() }
                chatMembersDir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Throwable) {
        }
    }

    fun onAppForeground(userId: Int) {
        if (userId <= 0) return
        sessionScope.launch {
            val cached = cachedPreAuthTelemetry
            val telemetry = if (cached != null && (System.currentTimeMillis() - cached.capturedAtEpochMs) < 3_500L && cached.networkLabel.isNotBlank()) {
                cached
            } else {
                GeoAndWifiHelper.collectEntryTelemetry(context).also { cachedPreAuthTelemetry = it }
            }
            if (hasActiveNetwork()) {
                val fp = DeviceFingerprintHelper.collect(context)
                PostgresDbManager.syncUserDeviceFingerprint(userId, fp, telemetry)
                com.example.data.ai.AiChatManager.resumeInterruptedChats(this@GdzRepository)
            }
            onlineSessionMutex.withLock {
                if (activeOnlineSessionUserId != userId || activeOnlineSessionId == null) {
                    val prevUser = activeOnlineSessionUserId
                    val prevSess = activeOnlineSessionId
                    if (prevUser != null && prevUser > 0 && prevUser != userId) {
                        PostgresDbManager.endUserOnlineSession(prevUser, prevSess)
                    }
                    activeOnlineSessionUserId = userId
                    activeOnlineSessionId = PostgresDbManager.startUserOnlineSession(
                        userId = userId,
                        wifiSsid = telemetry.effectiveSessionNetworkLabel()
                    )
                } else {
                    activeOnlineSessionId = PostgresDbManager.heartbeatUserOnlineSession(userId, activeOnlineSessionId)
                }
            }
        }
    }

    suspend fun heartbeatOnlineSession(userId: Int) {
        if (userId <= 0) return
        onlineSessionMutex.withLock {
            if (activeOnlineSessionUserId != userId || activeOnlineSessionId == null) {
                activeOnlineSessionUserId = userId
                activeOnlineSessionId = PostgresDbManager.startUserOnlineSession(userId)
            } else {
                activeOnlineSessionId = PostgresDbManager.heartbeatUserOnlineSession(userId, activeOnlineSessionId)
            }
        }
    }

    fun onAppBackgroundOrLogout(userId: Int? = _currentUser.value?.id) {
        sessionScope.launch {
            onlineSessionMutex.withLock {
                val targetId = userId ?: activeOnlineSessionUserId
                val sessId = if (targetId != null && targetId == activeOnlineSessionUserId) {
                    activeOnlineSessionId
                } else {
                    null
                }
                if (targetId != null && targetId > 0) {
                    PostgresDbManager.endUserOnlineSession(targetId, sessId)
                }
                if (targetId == null || targetId == activeOnlineSessionUserId) {
                    activeOnlineSessionId = null
                    activeOnlineSessionUserId = null
                }
            }
        }
    }

    suspend fun updateOwnProfile(
        login: String,
        firstName: String,
        lastName: String,
        schoolClass: String,
        bio: String,
        avatarAccent: String,
        newPassword: String?,
        avatarBase64: String? = null,
        nickColor1: String? = null,
        nickColor2: String? = null
    ): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Не авторизован"))
        val res = PostgresDbManager.updateUserProfile(
            userId = current.id,
            login = login,
            firstName = firstName,
            lastName = lastName,
            schoolClass = schoolClass,
            bio = bio,
            avatarAccent = avatarAccent,
            newPassword = newPassword,
            avatarBase64 = avatarBase64,
            nickColor1 = nickColor1,
            nickColor2 = nickColor2
        )
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun updateOwnRoleVisibility(hideRolePrefix: Boolean): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Не авторизован"))
        if (!current.isModerator) {
            return Result.failure(Exception("Доступно только модераторам и администраторам"))
        }
        val res = PostgresDbManager.updateUserRoleVisibility(current.id, hideRolePrefix)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun adminForceUpdateUser(
        actor: User,
        targetUserId: Int,
        login: String,
        chatUsername: String,
        firstName: String,
        lastName: String,
        schoolClass: String,
        bio: String,
        clearAvatar: Boolean,
        notificationMode: ForceEditNotificationMode
    ): Result<User> {
        if (!actor.isAdmin) {
            return Result.failure(Exception("Принудительное редактирование доступно только главному администратору"))
        }
        val res = PostgresDbManager.adminForceUpdateUserProfile(
            targetUserId = targetUserId,
            login = login,
            chatUsername = chatUsername,
            firstName = firstName,
            lastName = lastName,
            schoolClass = schoolClass,
            bio = bio,
            clearAvatar = clearAvatar,
            notificationMode = notificationMode,
            issuerName = actor.fullName.ifBlank { actor.login }
        )
        res.onSuccess { updated ->
            if (_currentUser.value?.id == targetUserId) {
                withContext(Dispatchers.Main.immediate) {
                    saveSession(updated)
                }
            }
        }
        return res
    }

    suspend fun claimDailyCoins(): Result<Int> {
        val user = _currentUser.value ?: return Result.failure(Exception("Не авторизован"))
        val result = PostgresDbManager.claimDailyCoins(user.id, _todayActiveSeconds.value)
        result.onSuccess { newCoins ->
            val updated = user.copy(
                premiumCoins = newCoins,
                lastDailyRewardDate = TimeUtils.todayMskDate()
            )
            saveSession(updated)
        }
        return result
    }

    private fun materialBlobSignature(item: MaterialItem): String =
        "${item.fileName.orEmpty()}|${item.fileType.orEmpty()}|${item.hasLessonBlob}|${item.answerFileName.orEmpty()}|${item.answerFileType.orEmpty()}|${item.hasAnswerBlob}|${item.createdAt}|${item.legacyAnswerOnly}"

    private fun readBlobsMetaMap(): MutableMap<Int, String> {
        val map = mutableMapOf<Int, String>()
        try {
            if (!blobsMetaFile.exists()) return map
            val obj = JSONObject(blobsMetaFile.readText())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                key.toIntOrNull()?.let { id ->
                    map[id] = obj.optString(key, "")
                }
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun writeBlobsMetaMap(map: Map<Int, String>) {
        try {
            val obj = JSONObject()
            for ((id, sig) in map) {
                obj.put(id.toString(), sig)
            }
            blobsMetaFile.writeText(obj.toString())
        } catch (_: Exception) {
        }
    }

    private fun materialBlobFile(materialId: Int): File = File(blobsDir, "mat_$materialId.b64")
    private fun answerBlobFile(materialId: Int): File = File(blobsDir, "ans_$materialId.b64")

    internal fun saveMaterialBlobsToDisk(
        item: MaterialItem,
        matBase64: String?,
        ansBase64: String?
    ) {
        if (item.id <= 0) return
        synchronized(cacheFileLock) {
            try {
                if (!matBase64.isNullOrBlank()) {
                    materialBlobFile(item.id).writeText(matBase64)
                }
                if (!ansBase64.isNullOrBlank()) {
                    answerBlobFile(item.id).writeText(ansBase64)
                }
                val meta = readBlobsMetaMap()
                meta[item.id] = materialBlobSignature(item)
                writeBlobsMetaMap(meta)
            } catch (_: Exception) {
            }
        }
    }

    private fun loadMaterialBlobsFromDisk(material: MaterialItem): MaterialAttachmentsPayload {
        if (material.id <= 0) return MaterialAttachmentsPayload(material.fileDataBase64, material.answerFileDataBase64)
        synchronized(cacheFileLock) {
            val mat = try {
                material.fileDataBase64?.takeIf { it.isNotBlank() }
                    ?: materialBlobFile(material.id).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                material.fileDataBase64
            }
            val ans = try {
                material.answerFileDataBase64?.takeIf { it.isNotBlank() }
                    ?: answerBlobFile(material.id).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                material.answerFileDataBase64
            }
            return MaterialAttachmentsPayload(mat, ans)
        }
    }

    internal fun saveMaterialsIndexToDisk(items: List<MaterialItem>, replaceAll: Boolean) {
        synchronized(cacheFileLock) {
            try {
                val merged: List<MaterialItem> = if (replaceAll) {
                    items.sortedByDescending { it.id }
                } else {
                    val existing = loadMaterialsIndexFromDisk().associateBy { it.id }.toMutableMap()
                    for (item in items) {
                        existing[item.id] = item
                    }
                    existing.values.sortedByDescending { it.id }
                }

                val arr = JSONArray()
                for (item in merged) {
                    val obj = JSONObject().apply {
                        put("id", item.id)
                        put("authorId", item.authorId)
                        put("authorName", item.authorName)
                        put("schoolClass", item.schoolClass)
                        put("subject", item.subject)
                        put("workType", item.workType)
                        put("category", item.category)
                        put("dateFor", item.dateFor)
                        put("isPremium", item.isPremium)
                        put("title", item.title)
                        put("description", item.description)
                        if (item.fileName != null) put("fileName", item.fileName)
                        if (item.fileType != null) put("fileType", item.fileType)
                        put("hasLessonBlob", item.hasLessonBlob || !item.fileDataBase64.isNullOrBlank())
                        put("answerDescription", item.answerDescription)
                        if (item.answerFileName != null) put("answerFileName", item.answerFileName)
                        if (item.answerFileType != null) put("answerFileType", item.answerFileType)
                        put("hasAnswerBlob", item.hasAnswerBlob || !item.answerFileDataBase64.isNullOrBlank())
                        put("legacyAnswerOnly", item.legacyAnswerOnly)
                        put("createdAt", item.createdAt)
                    }
                    arr.put(obj)
                }
                materialsIndexFile.writeText(arr.toString())
                memoryMaterialsSnapshot = merged

                if (replaceAll) {
                    val validIds = merged.map { it.id }.toSet()
                    blobsDir.listFiles()?.forEach { file ->
                        val num = file.name.removePrefix("mat_").removePrefix("ans_").removeSuffix(".b64").toIntOrNull()
                        if (num != null && num !in validIds) {
                            file.delete()
                        }
                    }
                    val meta = readBlobsMetaMap()
                    val filteredMeta = meta.filterKeys { it in validIds }
                    if (filteredMeta.size != meta.size) {
                        writeBlobsMetaMap(filteredMeta)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun loadMaterialsIndexFromDisk(): List<MaterialItem> {
        memoryMaterialsSnapshot?.let { return it }
        synchronized(cacheFileLock) {
            memoryMaterialsSnapshot?.let { return it }
            if (!materialsIndexFile.exists()) return emptyList()
            val parsed = try {
                val arr = JSONArray(materialsIndexFile.readText())
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            MaterialItem(
                                id = obj.optInt("id", 0),
                                authorId = obj.optInt("authorId", 0),
                                authorName = obj.optString("authorName", ""),
                                schoolClass = obj.optString("schoolClass", ""),
                                subject = obj.optString("subject", ""),
                                workType = obj.optString("workType", ""),
                                category = obj.optString("category", ""),
                                dateFor = obj.optString("dateFor", ""),
                                isPremium = obj.optBoolean("isPremium", false),
                                title = obj.optString("title", ""),
                                description = obj.optString("description", ""),
                                fileName = if (obj.has("fileName") && !obj.isNull("fileName")) obj.optString("fileName") else null,
                                fileType = if (obj.has("fileType") && !obj.isNull("fileType")) obj.optString("fileType") else null,
                                fileDataBase64 = null,
                                answerDescription = obj.optString("answerDescription", ""),
                                answerFileName = if (obj.has("answerFileName") && !obj.isNull("answerFileName")) obj.optString("answerFileName") else null,
                                answerFileType = if (obj.has("answerFileType") && !obj.isNull("answerFileType")) obj.optString("answerFileType") else null,
                                answerFileDataBase64 = null,
                                hasLessonBlob = obj.optBoolean("hasLessonBlob", obj.has("fileName") && !obj.isNull("fileName")),
                                hasAnswerBlob = obj.optBoolean("hasAnswerBlob", obj.has("answerFileName") && !obj.isNull("answerFileName")),
                                legacyAnswerOnly = obj.optBoolean("legacyAnswerOnly", false),
                                createdAt = obj.optString("createdAt", "")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
            memoryMaterialsSnapshot = parsed
            return parsed
        }
    }

    fun getCachedMaterialsSnapshot(
        subject: String?,
        schoolClass: String?,
        category: String?,
        dateFor: String?
    ): List<MaterialItem> {
        return loadMaterialsIndexFromDisk().filter { m ->
            (subject == null || m.subject.equals(subject, ignoreCase = true)) &&
                (schoolClass == null || m.schoolClass.trim().equals(schoolClass.trim(), ignoreCase = true)) &&
                (category == null || m.category.equals(category, ignoreCase = true)) &&
                (dateFor == null || m.dateFor == dateFor)
        }
    }

    private fun needsAttachmentCacheRefresh(item: MaterialItem, meta: Map<Int, String>): Boolean {
        val sig = materialBlobSignature(item)
        val sigMatches = meta[item.id] == sig
        val expectMat = item.hasLessonBlob || !item.fileName.isNullOrBlank() || !item.fileType.isNullOrBlank()
        val expectAns = item.hasAnswerBlob || !item.answerFileName.isNullOrBlank() || !item.answerFileType.isNullOrBlank()
        val needMat = expectMat && (!sigMatches || !materialBlobFile(item.id).exists())
        val needAns = expectAns && (!sigMatches || !answerBlobFile(item.id).exists())
        return needMat || needAns
    }

    fun triggerBackgroundOfflineSync() {
        sessionScope.launch {
            refreshSystemSettings()
        }
    }

    suspend fun syncAllMaterialsForOffline() = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return@withContext
        }
        offlineSyncMutex.withLock {
            if (!hasActiveNetwork()) return@withLock
            val allRemote = PostgresDbManager.getMaterialsOrNull(null, null, null, null)
            if (allRemote == null) {
                markConnectionResult(false)
                return@withLock
            }
            markConnectionResult(true)
            saveMaterialsIndexToDisk(allRemote, replaceAll = true)

            val meta = synchronized(cacheFileLock) { readBlobsMetaMap() }
            val itemsToFetch = allRemote.filter { needsAttachmentCacheRefresh(it, meta) }
            if (itemsToFetch.isNotEmpty() && hasActiveNetwork()) {
                val batch = PostgresDbManager.getMaterialAttachmentsBatchOrNull(itemsToFetch)
                if (batch != null) {
                    for (item in itemsToFetch) {
                        val payload = batch[item.id] ?: continue
                        saveMaterialBlobsToDisk(item, payload.materialBase64, payload.answerBase64)
                    }
                } else {
                    for (item in itemsToFetch) {
                        if (!hasActiveNetwork()) break
                        val payload = PostgresDbManager.getMaterialAttachmentsOrNull(item) ?: continue
                        saveMaterialBlobsToDisk(item, payload.materialBase64, payload.answerBase64)
                    }
                }
            }
        }
    }

    internal fun saveMaterialBlobsToDiskForTest(
        item: MaterialItem,
        matBase64: String?,
        ansBase64: String?
    ) {
        saveMaterialBlobsToDisk(item, matBase64, ansBase64)
    }

    suspend fun getMaterialById(materialId: Int): MaterialItem? {
        if (materialId <= 0) return null
        val local = loadMaterialsIndexFromDisk().firstOrNull { it.id == materialId }
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return local
        }
        val remote = PostgresDbManager.getMaterialsOrNull(null, null, null, null)
        if (remote != null) {
            markConnectionResult(true)
            withContext(Dispatchers.IO) {
                saveMaterialsIndexToDisk(remote, replaceAll = true)
            }
            return remote.firstOrNull { it.id == materialId } ?: local
        }
        markConnectionResult(false)
        return local
    }

    suspend fun getMaterials(
        subject: String?,
        schoolClass: String?,
        category: String?,
        dateFor: String?
    ): List<MaterialItem> {
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return getCachedMaterialsSnapshot(subject, schoolClass, category, dateFor)
        }
        val remote = PostgresDbManager.getMaterialsOrNull(subject, schoolClass, category, dateFor)
        if (remote != null) {
            markConnectionResult(true)
            val isFull = subject == null && schoolClass == null && category == null && dateFor == null
            withContext(Dispatchers.IO) {
                saveMaterialsIndexToDisk(remote, replaceAll = isFull)
            }
            triggerBackgroundOfflineSync()
            return remote
        }
        markConnectionResult(false)
        return getCachedMaterialsSnapshot(subject, schoolClass, category, dateFor)
    }

    suspend fun getMaterialAttachment(materialId: Int): String? {
        val localItem = loadMaterialsIndexFromDisk().firstOrNull { it.id == materialId }
            ?: MaterialItem(id = materialId, fileName = "file")
        val loaded = getMaterialAttachments(localItem)
        return loaded.materialBase64 ?: loaded.answerBase64
    }

    suspend fun getMaterialAttachments(material: MaterialItem): MaterialAttachmentsPayload {
        val disk = withContext(Dispatchers.IO) { loadMaterialBlobsFromDisk(material) }
        val meta = synchronized(cacheFileLock) { readBlobsMetaMap() }
        val sigOk = meta[material.id] == materialBlobSignature(material)
        val expectMat = material.hasLessonBlob || !material.fileName.isNullOrBlank() || !material.fileType.isNullOrBlank()
        val expectAns = material.hasAnswerBlob || !material.answerFileName.isNullOrBlank() || !material.answerFileType.isNullOrBlank()
        val hasMat = !expectMat || !disk.materialBase64.isNullOrBlank()
        val hasAns = !expectAns || !disk.answerBase64.isNullOrBlank()

        if (hasMat && hasAns && (sigOk || !hasActiveNetwork())) {
            return disk
        }
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return disk
        }

        val remote = PostgresDbManager.getMaterialAttachmentsOrNull(material)
        if (remote != null) {
            markConnectionResult(true)
            withContext(Dispatchers.IO) {
                saveMaterialBlobsToDisk(material, remote.materialBase64, remote.answerBase64)
            }
            return MaterialAttachmentsPayload(
                materialBase64 = remote.materialBase64 ?: disk.materialBase64,
                answerBase64 = remote.answerBase64 ?: disk.answerBase64
            )
        }
        markConnectionResult(false)
        return disk
    }

    suspend fun publishMaterial(item: MaterialItem): Result<MaterialItem> {
        val res = PostgresDbManager.publishMaterial(item)
        res.onSuccess { saved ->
            withContext(Dispatchers.IO) {
                saveMaterialsIndexToDisk(listOf(saved), replaceAll = false)
                saveMaterialBlobsToDisk(saved, item.fileDataBase64, item.answerFileDataBase64)
            }
            triggerBackgroundOfflineSync()
        }
        return res
    }

    suspend fun updateMaterial(actor: User, item: MaterialItem): Result<MaterialItem> {
        if (!actor.canEditMaterialItem(item)) {
            return Result.failure(Exception("Нет прав на редактирование этого материала"))
        }
        val res = PostgresDbManager.updateMaterial(item)
        res.onSuccess { updated ->
            withContext(Dispatchers.IO) {
                saveMaterialsIndexToDisk(listOf(updated), replaceAll = false)
                saveMaterialBlobsToDisk(updated, item.fileDataBase64, item.answerFileDataBase64)
            }
            triggerBackgroundOfflineSync()
        }
        return res
    }

    suspend fun deleteMaterial(actor: User, materialId: Int): Boolean {
        if (!actor.canDeleteAnyMaterial()) return false
        val ok = PostgresDbManager.deleteMaterial(materialId)
        if (ok) {
            withContext(Dispatchers.IO) {
                val filtered = loadMaterialsIndexFromDisk().filterNot { it.id == materialId }
                saveMaterialsIndexToDisk(filtered, replaceAll = true)
            }
        }
        return ok
    }

    suspend fun deleteMaterial(actor: User, item: MaterialItem): Boolean {
        if (!actor.canDeleteMaterialItem(item)) return false
        val ok = PostgresDbManager.deleteMaterial(item.id)
        if (ok) {
            withContext(Dispatchers.IO) {
                val filtered = loadMaterialsIndexFromDisk().filterNot { it.id == item.id }
                saveMaterialsIndexToDisk(filtered, replaceAll = true)
            }
        }
        return ok
    }

    suspend fun deleteMaterialAnswers(actor: User, item: MaterialItem): Boolean {
        if (!actor.canDeleteAnswers()) return false
        val ok = PostgresDbManager.deleteMaterialAnswers(item)
        if (ok) {
            withContext(Dispatchers.IO) {
                synchronized(cacheFileLock) {
                    answerBlobFile(item.id).delete()
                }
                if (!item.hasLessonMaterial) {
                    val filtered = loadMaterialsIndexFromDisk().filterNot { it.id == item.id }
                    saveMaterialsIndexToDisk(filtered, replaceAll = true)
                } else {
                    val updated = item.copy(
                        answerDescription = "",
                        answerFileName = null,
                        answerFileType = null,
                        answerFileDataBase64 = null,
                        hasAnswerBlob = false,
                        category = "Материал урока",
                        legacyAnswerOnly = false
                    )
                    saveMaterialsIndexToDisk(listOf(updated), replaceAll = false)
                }
            }
        }
        return ok
    }

    suspend fun recordView(material: MaterialItem) {
        val user = _currentUser.value ?: return
        if (!hasActiveNetwork()) return
        PostgresDbManager.recordMaterialView(user, material)
    }

    fun getCachedUsersSnapshot(searchQuery: String = ""): List<User> {
        val base = memoryUsersAllSnapshot
        if (base.isEmpty()) return emptyList()
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter {
            it.login.lowercase().contains(q) ||
                it.firstName.lowercase().contains(q) ||
                it.lastName.lowercase().contains(q) ||
                it.schoolClass.lowercase().contains(q)
        }
    }

    internal fun seedCachedUsersForTest(users: List<User>) {
        memoryUsersAllSnapshot = users
    }

    suspend fun getUsers(searchQuery: String): List<User> {
        val fetched = PostgresDbManager.getUsers(searchQuery)
        if (searchQuery.isBlank() && fetched.isNotEmpty()) {
            memoryUsersAllSnapshot = fetched
        }
        return if (fetched.isNotEmpty()) fetched else getCachedUsersSnapshot(searchQuery)
    }

    suspend fun getUserViewsAudit(userId: Int): List<MaterialViewAudit> {
        return PostgresDbManager.getUserViewsAudit(userId)
    }

    suspend fun updateUserRole(
        userId: Int,
        role: UserRole,
        notifyUser: Boolean = true,
        actor: User? = _currentUser.value,
        grantFastConnect: Boolean = false
    ): Boolean {
        if (actor != null && !actor.canGrantModerator()) return false
        val issuerName = actor?.let { it.fullName.ifBlank { it.login } } ?: ""
        val success = PostgresDbManager.updateUserRole(
            userId = userId,
            newRole = role,
            notifyUser = notifyUser,
            issuerName = issuerName,
            grantFastConnect = grantFastConnect
        )
        if (success && _currentUser.value?.id == userId) {
            val refreshed = PostgresDbManager.getUserById(userId)
            if (refreshed != null) {
                saveSession(refreshed)
            } else {
                _currentUser.value?.let { saveSession(it.copy(role = role)) }
            }
        }
        return success
    }

    suspend fun updateUserPermissions(
        actor: User,
        targetUser: User,
        permissions: UserPermissions
    ): Boolean {
        if (!actor.isAdmin) return false
        if (targetUser.isAdmin || targetUser.id == actor.id) return false
        val ok = PostgresDbManager.updateUserPermissions(targetUser.id, permissions)
        if (ok && _currentUser.value?.id == targetUser.id) {
            _currentUser.value?.let { saveSession(it.copy(permissionsJson = permissions.toJson())) }
        }
        return ok
    }

    suspend fun updateUserPremium(
        userId: Int,
        isPremium: Boolean,
        notifyUser: Boolean = true,
        actor: User? = _currentUser.value,
        durationDays: Int? = null,
        simulatePurchase: Boolean = false,
        simulatedRubAmount: Double? = null,
        subscriptionTier: SubscriptionTier = if (isPremium) SubscriptionTier.ULTRA else SubscriptionTier.NONE
    ): Boolean {
        if (actor != null && !actor.canGrantPremium()) return false
        if (actor != null && !actor.isAdmin && actor.id == userId) return false
        if (actor != null && !actor.isAdmin && hasActiveNetwork()) {
            val target = PostgresDbManager.getUserById(userId)
            if (target?.isAdmin == true) return false
        }
        val effectiveTier = if (isPremium && subscriptionTier == SubscriptionTier.NONE) {
            SubscriptionTier.ULTRA
        } else if (!isPremium) {
            SubscriptionTier.NONE
        } else {
            subscriptionTier
        }
        val effectivePremium = effectiveTier != SubscriptionTier.NONE
        val issuerName = actor?.let { it.fullName.ifBlank { it.login } } ?: ""
        val success = PostgresDbManager.updateUserPremium(
            userId = userId,
            isPremium = effectivePremium,
            notifyUser = notifyUser,
            durationDays = durationDays,
            simulatePurchase = simulatePurchase,
            simulatedRubAmount = simulatedRubAmount,
            issuerName = issuerName,
            subscriptionTier = effectiveTier
        )
        if (success && _currentUser.value?.id == userId) {
            val safeDays = durationDays?.takeIf { it > 0 }
            val nextUntil = if (effectivePremium && safeDays != null) {
                System.currentTimeMillis() + safeDays.toLong() * 86_400_000L
            } else {
                null
            }
            _currentUser.value?.let {
                saveSession(
                    it.copy(
                        isPremium = effectivePremium,
                        subscriptionTier = effectiveTier,
                        premiumUntilEpochMs = nextUntil
                    )
                )
            }
        }
        return success
    }

    suspend fun recordAiUsage(userId: Int, tokensDelta: Long, photosDelta: Int): Result<User> {
        val targetId = if (userId > 0) userId else (_currentUser.value?.id ?: -1)
        if (targetId <= 0) return Result.failure(Exception("Не авторизован"))
        val res = PostgresDbManager.recordAiUsage(targetId, tokensDelta, photosDelta)
        res.onSuccess { updated ->
            if (_currentUser.value?.id == updated.id) {
                withContext(Dispatchers.Main.immediate) {
                    saveSession(updated)
                }
            }
        }
        return res
    }

    suspend fun exchangeCoinsForAiTokens(coinsToSpend: Int): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (coinsToSpend <= 0) return Result.failure(Exception("Укажите количество монет > 0"))
        val settings = getFreshSystemSettings()
        val tierCfg = settings.parsedSubscriptionConfig().forTier(user.effectiveSubscriptionTier())
        val rate = tierCfg.tokensPerCoin.coerceAtLeast(0)
        if (rate <= 0) {
            return Result.failure(Exception("Для вашего тарифа обмен монет на токены сейчас отключён"))
        }
        val res = PostgresDbManager.exchangeCoinsForAiTokens(user.id, coinsToSpend, rate)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun adminResetUserAiTokens(
        actor: User,
        targetUserId: Int,
        resetUsed: Boolean = true,
        resetBonus: Boolean = false
    ): Result<User> {
        if (!actor.isAdmin && !actor.canManageSubscriptions()) {
            return Result.failure(Exception("Нет прав на сброс лимита токенов ИИ"))
        }
        val res = PostgresDbManager.adminResetUserAiTokens(targetUserId, resetUsed, resetBonus)
        res.onSuccess { updated ->
            if (_currentUser.value?.id == updated.id) {
                withContext(Dispatchers.Main.immediate) {
                    saveSession(updated)
                }
            }
        }
        return res
    }

    suspend fun addCoins(userId: Int, amount: Int, actor: User? = _currentUser.value): Boolean {
        if (actor != null && !actor.canManageCoins()) return false
        if (actor != null && !actor.isAdmin && actor.id == userId) return false
        if (actor != null && !actor.isAdmin && hasActiveNetwork()) {
            val target = PostgresDbManager.getUserById(userId)
            if (target?.isAdmin == true) return false
        }
        val success = PostgresDbManager.addCoinsToUser(userId, amount)
        if (success && _currentUser.value?.id == userId) {
            _currentUser.value?.let {
                saveSession(it.copy(premiumCoins = (it.premiumCoins + amount).coerceAtLeast(0)))
            }
        }
        return success
    }

    suspend fun spendCoinsForUnlock(
        userId: Int,
        cost: Int,
        itemTitle: String = "Разблокировка материала"
    ): Boolean {
        if (cost <= 0) return false
        if (getFreshSystemSettings().payCoinsDisabledApk) return false
        val current = _currentUser.value
        if (current != null && current.id == userId && current.premiumCoins < cost) return false
        val res = PostgresDbManager.spendCoinsForUnlock(userId, cost, itemTitle)
        val remaining = res.getOrNull() ?: return false
        if (current != null && current.id == userId) {
            saveSession(current.copy(premiumCoins = remaining))
        }
        return true
    }

    suspend fun getUserAiChatsForAdmin(actor: User, targetUserId: Int): List<AiChatSession> {
        if (!actor.canViewUserAiChats()) return emptyList()
        return PostgresDbManager.getAiChats(targetUserId)
    }

    suspend fun getUserAiChatDetailForAdmin(
        actor: User,
        targetUserId: Int,
        chatId: String
    ): AiChatSession? {
        if (!actor.isAdmin) return null
        return PostgresDbManager.getAiChatByIdOrNull(chatId, targetUserId)
    }

    suspend fun adminMutateUserAiChat(
        actor: User,
        targetUserId: Int,
        chat: AiChatSession,
        updatedMessages: List<AiMessage>
    ): Result<AiChatSession> {
        if (!actor.isAdmin) {
            return Result.failure(Exception("Только администратор может изменять переписку ИИ"))
        }
        val updatedSession = chat.copy(
            messages = updatedMessages,
            updatedAt = TimeUtils.nowUtcIso(),
            messageCountHint = updatedMessages.size
        )
        val ok = PostgresDbManager.adminMutateUserAiChat(
            ownerUserId = targetUserId,
            chatId = chat.id,
            updatedSession = updatedSession
        )
        return if (ok) {
            if (_currentUser.value?.id == targetUserId) {
                saveAiChatLocalOnly(updatedSession)
            }
            Result.success(updatedSession)
        } else {
            Result.failure(Exception("Не удалось сохранить изменения в чате ИИ"))
        }
    }

    suspend fun getUserAiChatSummariesForModerator(actor: User, targetUser: User): List<AiChatSummary> {
        if (!actor.canViewUserAiChats()) return emptyList()
        if (!actor.isAdmin && targetUser.isAdmin) return emptyList()
        return PostgresDbManager.getAiChatSummaries(targetUser.id)
    }

    suspend fun getUserProfileChanges(actor: User, targetUserId: Int): List<ProfileChangeAudit> {
        if (!actor.canViewUserProfileHistory()) return emptyList()
        return PostgresDbManager.getUserProfileChanges(targetUserId)
    }

    suspend fun getUserOnlineSessions(actor: User, targetUser: User): List<UserOnlineSession> {
        if (!actor.canViewUserOnlineHistory()) return emptyList()
        if (!actor.isAdmin && targetUser.isAdmin) return emptyList()
        return PostgresDbManager.getUserOnlineSessions(targetUser.id)
    }

    suspend fun searchUsersBySecurityCode(actor: User, pattern: String): List<User> {
        if (!actor.canViewSecurityCode()) return emptyList()
        return PostgresDbManager.searchUsersBySecurityCode(pattern)
    }

    suspend fun getUserWarnings(actor: User, targetUserId: Int): List<UserWarning> {
        if (!actor.canViewUserWarnings() && actor.id != targetUserId) return emptyList()
        return PostgresDbManager.getUserWarnings(targetUserId)
    }

    suspend fun getWarningCooldownRemainingMs(actor: User, targetUserId: Int): Long {
        if (actor.isAdmin || !actor.canIssueWarnings()) return 0L
        val cooldownHrs = actor.warningCooldownHours()
        if (cooldownHrs <= 0) return 0L
        return PostgresDbManager.getWarningCooldownRemainingMs(actor.id, targetUserId, cooldownHrs)
    }

    suspend fun issueWarning(
        actor: User,
        targetUser: User,
        reason: String,
        notifyUser: Boolean = true
    ): Result<User> {
        if (!actor.canIssueWarnings()) {
            return Result.failure(Exception("Нет прав на выдачу предупреждений"))
        }
        if (targetUser.id == actor.id) {
            return Result.failure(Exception("Нельзя выдать предупреждение самому себе"))
        }
        if (targetUser.isAdmin) {
            return Result.failure(Exception("Нельзя выдать предупреждение администратору"))
        }
        if (!actor.isAdmin && targetUser.isModerator) {
            return Result.failure(Exception("Предупреждения модераторам может выдавать только администратор"))
        }
        return PostgresDbManager.issueWarning(
            targetUserId = targetUser.id,
            reason = reason,
            issuerId = actor.id,
            issuerName = actor.fullName.ifBlank { actor.login },
            cooldownHours = actor.warningCooldownHours(),
            notifyUser = notifyUser
        )
    }

    suspend fun deleteUserWarning(
        actor: User,
        warningId: Int,
        targetUserId: Int,
        notifyUser: Boolean = true,
        reason: String = ""
    ): Boolean {
        if (!actor.isAdmin) return false
        return PostgresDbManager.deleteUserWarning(
            warningId = warningId,
            targetUserId = targetUserId,
            notifyUser = notifyUser,
            reason = reason,
            issuerName = actor.fullName.ifBlank { actor.login }
        )
    }

    suspend fun banUser(
        actor: User,
        targetUser: User,
        reason: String,
        banUntilEpochMs: Long?
    ): Boolean {
        if (!actor.canBanUsers()) return false
        if (targetUser.isAdmin || targetUser.id == actor.id) return false
        if (!actor.isAdmin && targetUser.isModerator) return false
        return PostgresDbManager.banUser(targetUser.id, reason, banUntilEpochMs)
    }

    suspend fun unbanUser(actor: User, targetUserId: Int, clearWarnings: Boolean = true): Boolean {
        if (!actor.canBanUsers()) return false
        if (!actor.isAdmin) {
            val target = PostgresDbManager.getUserById(targetUserId)
            if (target != null && (target.isModerator || target.id == actor.id)) {
                return false
            }
        }
        return PostgresDbManager.unbanUser(targetUserId, clearWarnings)
    }

    fun getLocalAiChatsSnapshot(userId: Int): List<AiChatSession> {
        return loadLocalAiChats(userId).sortedByDescending { it.updatedAt }
    }

    suspend fun getAiChats(userId: Int): List<AiChatSession> {
        val local = loadLocalAiChats(userId).sortedByDescending { it.updatedAt }
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return local
        }
        val remote = PostgresDbManager.getAiChatsOrNull(userId)
        if (remote == null) {
            markConnectionResult(false)
            return local
        }
        markConnectionResult(true)
        if (remote.isNotEmpty() || local.isNotEmpty()) {
            val localById = local.associateBy { it.id }
            val remoteIds = remote.map { it.id }.toSet()
            val merged = buildList {
                for (rem in remote) {
                    val loc = localById[rem.id]
                    if (loc != null && loc.messages.isNotEmpty() && loc.updatedAt >= rem.updatedAt) {
                        add(loc.copy(messageCountHint = maxOf(loc.messages.size, rem.messageCountHint)))
                    } else {
                        add(rem)
                    }
                }
                for (loc in local) {
                    if (loc.id !in remoteIds) {
                        add(loc)
                    }
                }
            }.sortedByDescending { it.updatedAt }
            saveLocalAiChats(userId, merged)
            return merged
        }
        return emptyList()
    }

    suspend fun getAiChatDetail(
        userId: Int,
        chatId: String,
        forceRefresh: Boolean = false
    ): AiChatSession? {
        val localMatch = loadLocalAiChats(userId).firstOrNull { it.id == chatId }
        if (!forceRefresh && localMatch != null && localMatch.messages.isNotEmpty()) {
            return localMatch
        }
        if (!hasActiveNetwork()) {
            markConnectionResult(false)
            return localMatch
        }
        val remote = PostgresDbManager.getAiChatByIdOrNull(chatId, userId)
        if (remote == null) {
            return localMatch
        }
        markConnectionResult(true)
        saveAiChatLocalOnly(remote)
        return remote
    }

    fun saveAiChatLocalOnly(chat: AiChatSession) {
        val normalized = if (chat.messages.isNotEmpty() && chat.messageCountHint < chat.messages.size) {
            chat.copy(messageCountHint = chat.messages.size)
        } else chat
        val existing = loadLocalAiChats(normalized.ownerUserId).toMutableList()
        existing.removeAll { it.id == normalized.id }
        existing.add(0, normalized)
        saveLocalAiChats(normalized.ownerUserId, existing)
    }

    suspend fun saveAiChat(chat: AiChatSession) {
        saveAiChatLocalOnly(chat)
        if (hasActiveNetwork()) {
            PostgresDbManager.saveAiChat(chat)
        }
    }

    suspend fun deleteAiChat(chatId: String, userId: Int) {
        val existing = loadLocalAiChats(userId).filterNot { it.id == chatId }
        saveLocalAiChats(userId, existing)
        if (hasActiveNetwork()) {
            PostgresDbManager.deleteAiChat(chatId, userId)
        }
    }

    private fun aiChatsFile(userId: Int): File = File(aiChatsDir, "user_$userId.json")

    private fun loadLocalAiChats(userId: Int): List<AiChatSession> {
        val file = aiChatsFile(userId)
        val raw = synchronized(cacheFileLock) {
            if (file.exists()) {
                try {
                    file.readText()
                } catch (_: Exception) {
                    null
                }
            } else {
                prefs.getString("ai_chats_user_$userId", null)?.also { legacyRaw ->
                    try {
                        file.writeText(legacyRaw)
                    } catch (_: Exception) {
                    }
                }
            }
        } ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val msgs = AiChatSession.messagesFromJson(obj.optString("messagesJson"))
                    val countHint = maxOf(msgs.size, obj.optInt("messageCountHint", 0))
                    add(
                        AiChatSession(
                            id = obj.getString("id"),
                            ownerUserId = obj.optInt("ownerUserId", userId),
                            title = obj.optString("title", "Чат с ИИ"),
                            mode = AiResponseMode.fromString(obj.optString("mode")),
                            messages = msgs,
                            updatedAt = obj.optString("updatedAt", ""),
                            messageCountHint = countHint
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLocalAiChats(userId: Int, chats: List<AiChatSession>) {
        val arr = JSONArray()
        for (chat in chats.take(60)) {
            val obj = JSONObject()
            obj.put("id", chat.id)
            obj.put("ownerUserId", chat.ownerUserId)
            obj.put("title", chat.title)
            obj.put("mode", chat.mode.name)
            obj.put("messagesJson", chat.messagesToJson())
            obj.put("updatedAt", chat.updatedAt)
            obj.put("messageCountHint", chat.effectiveMessageCount)
            arr.put(obj)
        }
        val jsonStr = arr.toString()
        synchronized(cacheFileLock) {
            try {
                aiChatsFile(userId).writeText(jsonStr)
            } catch (_: Exception) {
            }
        }
    }

    // --- Support & Appeals System ---

    suspend fun getOwnWarningsForSupport(userId: Int): List<UserWarning> {
        if (!hasActiveNetwork()) return emptyList()
        return PostgresDbManager.getUserWarnings(userId)
    }

    suspend fun createSupportTicket(
        reasonCategory: String,
        userMessage: String,
        attachedWarning: UserWarning? = null,
        attachedAiChat: AiChatSession? = null
    ): Result<SupportTicket> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val resolvedAiChat = if (attachedAiChat != null && attachedAiChat.messages.isEmpty() && attachedAiChat.effectiveMessageCount > 0) {
            getAiChatDetail(actor.id, attachedAiChat.id) ?: attachedAiChat
        } else {
            attachedAiChat
        }
        return PostgresSupportDao.createTicket(
            author = actor,
            reasonCategory = reasonCategory,
            userMessage = userMessage,
            attachedWarningId = attachedWarning?.id,
            attachedWarningSummary = attachedWarning?.let { "${it.reason} (${it.issuedAt})" }.orEmpty(),
            attachedAiChatId = resolvedAiChat?.id,
            attachedAiChatTitle = resolvedAiChat?.title.orEmpty(),
            attachedAiChatJson = resolvedAiChat?.messagesToJson().orEmpty()
        )
    }

    suspend fun getMySupportTickets(): List<SupportTicket> {
        val uid = _currentUser.value?.id ?: return emptyList()
        if (!hasActiveNetwork()) return emptyList()
        return PostgresSupportDao.getMyTickets(uid)
    }

    suspend fun getSupportTicketsForStaff(
        actor: User,
        techSectionOnly: Boolean,
        statusFilter: SupportTicketStatus?
    ): List<SupportTicket> {
        if (!actor.canAnswerSupportTickets()) return emptyList()
        if (techSectionOnly && !actor.canViewTechSupport()) return emptyList()
        return PostgresSupportDao.getTicketsForStaff(techSectionOnly, statusFilter)
    }

    suspend fun openSupportTicketForReview(actor: User, ticket: SupportTicket): Result<SupportTicket> {
        if (!actor.canAnswerSupportTickets()) {
            return Result.failure(Exception("Нет прав на рассмотрение жалоб"))
        }
        if (!actor.isAdmin && ticket.authorId == actor.id) {
            return Result.failure(Exception("Модератор не может рассматривать собственную жалобу"))
        }
        return if (ticket.status == SupportTicketStatus.PENDING) {
            PostgresSupportDao.claimTicketForReview(ticket.id, actor)
        } else {
            Result.success(ticket)
        }
    }

    suspend fun resolveSupportTicket(
        actor: User,
        ticketId: Int,
        newStatus: SupportTicketStatus,
        replyText: String,
        ticketAuthorId: Int = 0,
        hideNickname: Boolean = false
    ): Result<SupportTicket> {
        if (!actor.canAnswerSupportTickets()) {
            return Result.failure(Exception("Нет прав на ответ в поддержке"))
        }
        if (!actor.isAdmin && ticketAuthorId > 0 && ticketAuthorId == actor.id) {
            return Result.failure(Exception("Модератор не может рассматривать собственную жалобу"))
        }
        return PostgresSupportDao.resolveTicket(ticketId, actor, newStatus, replyText, hideNickname)
    }

    // --- App Updates System ---

    private fun restoreDeferredUpdate() {
        val raw = prefs.getString("deferred_app_update_json", null) ?: return
        try {
            val obj = JSONObject(raw)
            val info = AppUpdateInfo(
                id = obj.optInt("id", 0),
                versionCode = obj.optInt("versionCode", 1),
                versionName = obj.optString("versionName", "1.0"),
                releaseNotes = obj.optString("releaseNotes", ""),
                allowLater = obj.optBoolean("allowLater", true),
                apkFileName = obj.optString("apkFileName", "gdzai-update.apk"),
                apkSizeBytes = obj.optLong("apkSizeBytes", 0L),
                uploadedBy = obj.optString("uploadedBy", ""),
                createdAt = obj.optString("createdAt", "")
            )
            if (AppVersionUtils.isRemoteUpdateNewer(
                    remoteVersionCode = info.versionCode,
                    remoteVersionName = info.versionName,
                    localVersionCode = BuildConfig.VERSION_CODE,
                    localVersionName = BuildConfig.VERSION_NAME
                )
            ) {
                _deferredUpdate.value = info
            } else {
                prefs.edit().remove("deferred_app_update_json").apply()
                _deferredUpdate.value = null
            }
        } catch (_: Exception) {
        }
    }

    fun deferUpdate(info: AppUpdateInfo) {
        val obj = JSONObject().apply {
            put("id", info.id)
            put("versionCode", info.versionCode)
            put("versionName", info.versionName)
            put("releaseNotes", info.releaseNotes)
            put("allowLater", info.allowLater)
            put("apkFileName", info.apkFileName)
            put("apkSizeBytes", info.apkSizeBytes)
            put("uploadedBy", info.uploadedBy)
            put("createdAt", info.createdAt)
        }
        prefs.edit().putString("deferred_app_update_json", obj.toString()).apply()
        _deferredUpdate.value = info
        _availableUpdatePrompt.value = null
    }

    fun requestShowDeferredUpdateDialog() {
        _deferredUpdate.value?.let {
            _availableUpdatePrompt.value = it
        }
    }

    fun dismissUpdatePromptIfAllowed() {
        val current = _availableUpdatePrompt.value ?: return
        if (current.allowLater) {
            deferUpdate(current)
        }
    }

    suspend fun checkLatestAppUpdate(showDialogIfNewer: Boolean = true): AppUpdateInfo? {
        if (!hasActiveNetwork()) return _deferredUpdate.value
        val latest = PostgresUpdatesDao.getLatestUpdateOrNull() ?: return null
        val isNewer = AppVersionUtils.isRemoteUpdateNewer(
            remoteVersionCode = latest.versionCode,
            remoteVersionName = latest.versionName,
            localVersionCode = BuildConfig.VERSION_CODE,
            localVersionName = BuildConfig.VERSION_NAME
        )
        if (!isNewer) {
            prefs.edit().remove("deferred_app_update_json").apply()
            _deferredUpdate.value = null
            _availableUpdatePrompt.value = null
            return null
        }
        val currentDeferred = _deferredUpdate.value
        val wasSameVersionDeferred = currentDeferred != null &&
            currentDeferred.id == latest.id &&
            latest.allowLater
        if (wasSameVersionDeferred) {
            _deferredUpdate.value = latest
            if (showDialogIfNewer && _availableUpdatePrompt.value == null) {
                // Keep deferred pill visible at bottom of Settings without nagging on every refresh,
                // unless admin disabled allowLater.
            }
        } else {
            _deferredUpdate.value = if (latest.allowLater) latest else _deferredUpdate.value
            if (showDialogIfNewer) {
                _availableUpdatePrompt.value = latest
            }
        }
        return latest
    }

    suspend fun uploadAppUpdate(
        actor: User,
        versionCode: Int,
        versionName: String,
        releaseNotes: String,
        allowLater: Boolean,
        apkFileName: String,
        apkBytes: ByteArray,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<AppUpdateInfo> {
        if (!actor.isAdmin) {
            return Result.failure(Exception("Загружать обновления может только главный администратор"))
        }
        return PostgresUpdatesDao.uploadAppUpdate(
            actor = actor,
            versionCode = versionCode,
            versionName = versionName,
            releaseNotes = releaseNotes,
            allowLater = allowLater,
            apkFileName = apkFileName,
            apkBytes = apkBytes,
            onProgress = onProgress
        )
    }

    suspend fun downloadAppUpdateApk(
        info: AppUpdateInfo,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<File> {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.apkFileName.ifBlank { "gdzai-v${info.versionName}.apk" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(updatesDir, safeName)
        return PostgresUpdatesDao.downloadUpdateApk(info.id, destFile, onProgress)
    }

    private fun chatMessagesFile(roomId: Int): File = File(chatMessagesDir, "room_$roomId.json")

    private fun chatMembersFile(roomId: Int): File = File(chatMembersDir, "room_$roomId.json")

    private fun serializePaymentRequest(req: ChatPaymentRequest): JSONObject = JSONObject().apply {
        put("id", req.id)
        put("roomId", req.roomId)
        put("messageId", req.messageId)
        put("requesterUserId", req.requesterUserId)
        put("requesterLogin", req.requesterLogin)
        put("requesterName", req.requesterName)
        put("itemKind", req.itemKind)
        put("planDays", req.planDays)
        put("coinsAmount", req.coinsAmount)
        put("coinCost", req.coinCost)
        put("expectedRub", req.expectedRub)
        put("status", req.status)
        put("paidByUserId", req.paidByUserId)
        put("paidByLogin", req.paidByLogin)
        put("paidByName", req.paidByName)
        put("paidAt", req.paidAt)
        put("recipientNotified", req.recipientNotified)
        put("createdAt", req.createdAt)
    }

    private fun deserializePaymentRequest(obj: JSONObject?): ChatPaymentRequest? {
        obj ?: return null
        val id = obj.optInt("id", 0)
        if (id <= 0) return null
        return ChatPaymentRequest(
            id = id,
            roomId = obj.optInt("roomId", 0),
            messageId = obj.optInt("messageId", 0),
            requesterUserId = obj.optInt("requesterUserId", 0),
            requesterLogin = obj.optString("requesterLogin", ""),
            requesterName = obj.optString("requesterName", ""),
            itemKind = obj.optString("itemKind", TonConstants.REQUEST_ITEM_PREMIUM_30),
            planDays = obj.optInt("planDays", 30),
            coinsAmount = obj.optInt("coinsAmount", 0),
            coinCost = obj.optInt("coinCost", 0),
            expectedRub = obj.optDouble("expectedRub", 0.0),
            status = obj.optString("status", "PENDING"),
            paidByUserId = obj.optInt("paidByUserId", 0),
            paidByLogin = obj.optString("paidByLogin", ""),
            paidByName = obj.optString("paidByName", ""),
            paidAt = obj.optString("paidAt", ""),
            recipientNotified = obj.optBoolean("recipientNotified", false),
            createdAt = obj.optString("createdAt", "")
        )
    }

    private fun serializeChatRoom(room: ChatRoom): JSONObject = JSONObject().apply {
        put("id", room.id)
        put("kind", room.kind.name)
        put("title", room.title)
        put("description", room.description)
        put("avatarBase64", room.avatarBase64)
        put("creatorId", room.creatorId)
        put("avatarAccent", room.avatarAccent)
        put("settingsJson", room.settingsJson)
        put("pinnedMessageId", room.pinnedMessageId)
        put("pinnedMessagePreview", room.pinnedMessagePreview)
        put("pinnedMessageSenderName", room.pinnedMessageSenderName)
        put("lastMessagePreview", room.lastMessagePreview)
        put("lastMessageAt", room.lastMessageAt)
        put("peerUserId", room.peerUserId)
        put("peerFullName", room.peerFullName)
        put("peerLogin", room.peerLogin)
        put("peerChatUsername", room.peerChatUsername)
        put("peerClass", room.peerClass)
        put("peerRole", room.peerRole.name)
        put("peerIsPremium", room.peerIsPremium)
        put("peerNickColor1", room.peerNickColor1)
        put("peerNickColor2", room.peerNickColor2)
        put("peerBio", room.peerBio)
        put("peerAvatarAccent", room.peerAvatarAccent)
        put("peerAvatarBase64", room.peerAvatarBase64)
        put("peerHideRolePrefix", room.peerHideRolePrefix)
        put("peerIsOnline", room.peerIsOnline)
        put("peerLastSeenAt", room.peerLastSeenAt)
        put("peerActiveBackgroundId", room.peerActiveBackgroundId)
        put("peerBgCropsJson", room.peerBgCropsJson)
        put("membersCount", room.membersCount)
        put("unreadCount", room.unreadCount)
        put("myLastReadMsgId", room.myLastReadMsgId)
    }

    private fun deserializeChatRoom(obj: JSONObject): ChatRoom = ChatRoom(
        id = obj.optInt("id", 0),
        kind = ChatRoomKind.fromString(obj.optString("kind", "DIRECT")),
        title = obj.optString("title", ""),
        description = obj.optString("description", ""),
        avatarBase64 = obj.optString("avatarBase64", ""),
        creatorId = obj.optInt("creatorId", 0),
        avatarAccent = obj.optString("avatarAccent", "cyan"),
        settingsJson = obj.optString("settingsJson", ""),
        pinnedMessageId = obj.optInt("pinnedMessageId", 0),
        pinnedMessagePreview = obj.optString("pinnedMessagePreview", ""),
        pinnedMessageSenderName = obj.optString("pinnedMessageSenderName", ""),
        lastMessagePreview = obj.optString("lastMessagePreview", ""),
        lastMessageAt = obj.optString("lastMessageAt", ""),
        peerUserId = obj.optInt("peerUserId", 0),
        peerFullName = obj.optString("peerFullName", ""),
        peerLogin = obj.optString("peerLogin", ""),
        peerChatUsername = obj.optString("peerChatUsername", ""),
        peerClass = obj.optString("peerClass", ""),
        peerRole = UserRole.fromString(obj.optString("peerRole", "STUDENT")),
        peerIsPremium = obj.optBoolean("peerIsPremium", false),
        peerNickColor1 = obj.optString("peerNickColor1", ""),
        peerNickColor2 = obj.optString("peerNickColor2", ""),
        peerBio = obj.optString("peerBio", ""),
        peerAvatarAccent = obj.optString("peerAvatarAccent", "cyan"),
        peerAvatarBase64 = obj.optString("peerAvatarBase64", ""),
        peerHideRolePrefix = obj.optBoolean("peerHideRolePrefix", false),
        peerIsOnline = obj.optBoolean("peerIsOnline", false),
        peerLastSeenAt = obj.optString("peerLastSeenAt", ""),
        peerActiveBackgroundId = obj.optInt("peerActiveBackgroundId", 0),
        peerBgCropsJson = obj.optString("peerBgCropsJson", ""),
        membersCount = obj.optInt("membersCount", 2),
        unreadCount = obj.optInt("unreadCount", 0),
        myLastReadMsgId = obj.optInt("myLastReadMsgId", 0)
    )

    private fun serializeChatMember(m: ChatMember): JSONObject = JSONObject().apply {
        put("userId", m.userId)
        put("login", m.login)
        put("chatUsername", m.chatUsername)
        put("firstName", m.firstName)
        put("lastName", m.lastName)
        put("schoolClass", m.schoolClass)
        put("role", m.role.name)
        put("isPremium", m.isPremium)
        put("nickColor1", m.nickColor1)
        put("nickColor2", m.nickColor2)
        put("bio", m.bio)
        put("avatarAccent", m.avatarAccent)
        put("avatarBase64", m.avatarBase64)
        put("hideRolePrefix", m.hideRolePrefix)
        put("isOnlineNow", m.isOnlineNow)
        put("lastSeenAt", m.lastSeenAt)
        put("activeBackgroundId", m.activeBackgroundId)
        put("bgCropsJson", m.bgCropsJson)
        put("isGroupAdmin", m.isGroupAdmin)
        put("isStealthAdmin", m.isStealthAdmin)
        put("isGhostMember", m.isGhostMember)
        put("groupRole", m.groupRole.name)
        put("groupPermsJson", m.groupPermsJson)
        put("mutedUntilEpochMs", m.mutedUntilEpochMs ?: -1L)
        put("isBannedInGroup", m.isBannedInGroup)
        put("bannedUntilEpochMs", m.bannedUntilEpochMs ?: -1L)
        put("banReason", m.banReason)
        put("lastReadMsgId", m.lastReadMsgId)
        put("lastReadAt", m.lastReadAt)
    }

    private fun deserializeChatMember(obj: JSONObject): ChatMember = ChatMember(
        userId = obj.optInt("userId", 0),
        login = obj.optString("login", ""),
        chatUsername = obj.optString("chatUsername", ""),
        firstName = obj.optString("firstName", ""),
        lastName = obj.optString("lastName", ""),
        schoolClass = obj.optString("schoolClass", ""),
        role = UserRole.fromString(obj.optString("role", "STUDENT")),
        isPremium = obj.optBoolean("isPremium", false),
        nickColor1 = obj.optString("nickColor1", ""),
        nickColor2 = obj.optString("nickColor2", ""),
        bio = obj.optString("bio", ""),
        avatarAccent = obj.optString("avatarAccent", "cyan"),
        avatarBase64 = obj.optString("avatarBase64", ""),
        hideRolePrefix = obj.optBoolean("hideRolePrefix", false),
        isOnlineNow = obj.optBoolean("isOnlineNow", false),
        lastSeenAt = obj.optString("lastSeenAt", ""),
        activeBackgroundId = obj.optInt("activeBackgroundId", 0),
        bgCropsJson = obj.optString("bgCropsJson", ""),
        isGroupAdmin = obj.optBoolean("isGroupAdmin", false),
        isStealthAdmin = obj.optBoolean("isStealthAdmin", false),
        isGhostMember = obj.optBoolean("isGhostMember", false),
        groupRole = GroupRole.fromString(obj.optString("groupRole", "MEMBER")),
        groupPermsJson = obj.optString("groupPermsJson", ""),
        mutedUntilEpochMs = obj.optLong("mutedUntilEpochMs", -1L).takeIf { it > 0L },
        isBannedInGroup = obj.optBoolean("isBannedInGroup", false),
        bannedUntilEpochMs = obj.optLong("bannedUntilEpochMs", -1L).takeIf { it > 0L },
        banReason = obj.optString("banReason", ""),
        lastReadMsgId = obj.optInt("lastReadMsgId", 0),
        lastReadAt = obj.optString("lastReadAt", "")
    )

    private fun serializeChatMessage(msg: ChatMessage): JSONObject = JSONObject().apply {
        put("id", msg.id)
        put("roomId", msg.roomId)
        put("senderId", msg.senderId)
        put("senderName", msg.senderName)
        put("senderLogin", msg.senderLogin)
        put("senderChatUsername", msg.senderChatUsername)
        put("senderSecurityCode", msg.senderSecurityCode)
        put("senderAvatarAccent", msg.senderAvatarAccent)
        put("senderAvatarBase64", msg.senderAvatarBase64)
        put("senderRole", msg.senderRole.name)
        put("senderGroupRole", msg.senderGroupRole.name)
        put("senderHideRolePrefix", msg.senderHideRolePrefix)
        put("senderIsPremium", msg.senderIsPremium)
        put("senderNickColor1", msg.senderNickColor1)
        put("senderNickColor2", msg.senderNickColor2)
        put("kind", msg.kind.name)
        put("textContent", msg.textContent)
        put("replyToMsgId", msg.replyToMsgId ?: -1)
        put("replySenderName", msg.replySenderName)
        put("replyPreview", msg.replyPreview)
        put("forwardedFromName", msg.forwardedFromName)
        put("mediaName", msg.mediaName)
        if (msg.mediaBase64 != null) put("mediaBase64", msg.mediaBase64)
        put("voiceDurationSec", msg.voiceDurationSec)
        put("sharedMaterialId", msg.sharedMaterialId ?: -1)
        put("sharedMaterialTitle", msg.sharedMaterialTitle)
        put("sharedMaterialSubject", msg.sharedMaterialSubject)
        put("sharedMaterialClass", msg.sharedMaterialClass)
        put("sharedMaterialIsPremium", msg.sharedMaterialIsPremium)
        put("sharedAiChatId", msg.sharedAiChatId)
        put("sharedAiChatTitle", msg.sharedAiChatTitle)
        put("sharedAiChatJson", msg.sharedAiChatJson)
        put("coinPrice", msg.coinPrice)
        put("paymentRequestId", msg.paymentRequestId)
        msg.paymentRequest?.let { put("paymentRequest", serializePaymentRequest(it)) }
        put("reactions", JSONArray().apply {
            msg.reactions.forEach { r ->
                put(JSONObject().apply {
                    put("emoji", r.emoji)
                    put("count", r.count)
                    put("reactedByMe", r.reactedByMe)
                })
            }
        })
        put("isUnlockedByViewer", msg.isUnlockedByViewer)
        put("isEdited", msg.isEdited)
        put("editedAt", msg.editedAt)
        put("isDeleted", msg.isDeleted)
        put("deletedAt", msg.deletedAt)
        put("deletedByName", msg.deletedByName)
        put("isReadByPeer", msg.isReadByPeer)
        put("createdAt", msg.createdAt)
    }

    private fun deserializeChatMessage(obj: JSONObject): ChatMessage {
        val reactionsArr = obj.optJSONArray("reactions")
        val reactions = buildList {
            if (reactionsArr != null) {
                for (i in 0 until reactionsArr.length()) {
                    val r = reactionsArr.optJSONObject(i) ?: continue
                    val emoji = r.optString("emoji", "")
                    if (emoji.isNotBlank()) {
                        add(
                            ChatMessageReactionSummary(
                                emoji = emoji,
                                count = r.optInt("count", 1),
                                reactedByMe = r.optBoolean("reactedByMe", false)
                            )
                        )
                    }
                }
            }
        }
        return ChatMessage(
            id = obj.optInt("id", 0),
            roomId = obj.optInt("roomId", 0),
            senderId = obj.optInt("senderId", 0),
            senderName = obj.optString("senderName", ""),
            senderLogin = obj.optString("senderLogin", ""),
            senderChatUsername = obj.optString("senderChatUsername", ""),
            senderSecurityCode = obj.optString("senderSecurityCode", ""),
            senderAvatarAccent = obj.optString("senderAvatarAccent", "cyan"),
            senderAvatarBase64 = obj.optString("senderAvatarBase64", ""),
            senderRole = UserRole.fromString(obj.optString("senderRole", "STUDENT")),
            senderGroupRole = GroupRole.fromString(obj.optString("senderGroupRole", "MEMBER")),
            senderHideRolePrefix = obj.optBoolean("senderHideRolePrefix", false),
            senderIsPremium = obj.optBoolean("senderIsPremium", false),
            senderNickColor1 = obj.optString("senderNickColor1", ""),
            senderNickColor2 = obj.optString("senderNickColor2", ""),
            kind = ChatMessageKind.fromString(obj.optString("kind", "TEXT")),
            textContent = obj.optString("textContent", ""),
            replyToMsgId = obj.optInt("replyToMsgId", -1).takeIf { it > 0 },
            replySenderName = obj.optString("replySenderName", ""),
            replyPreview = obj.optString("replyPreview", ""),
            forwardedFromName = obj.optString("forwardedFromName", ""),
            mediaName = obj.optString("mediaName", ""),
            mediaBase64 = if (obj.has("mediaBase64") && !obj.isNull("mediaBase64")) obj.optString("mediaBase64") else null,
            voiceDurationSec = obj.optInt("voiceDurationSec", 0),
            sharedMaterialId = obj.optInt("sharedMaterialId", -1).takeIf { it > 0 },
            sharedMaterialTitle = obj.optString("sharedMaterialTitle", ""),
            sharedMaterialSubject = obj.optString("sharedMaterialSubject", ""),
            sharedMaterialClass = obj.optString("sharedMaterialClass", ""),
            sharedMaterialIsPremium = obj.optBoolean("sharedMaterialIsPremium", false),
            sharedAiChatId = obj.optString("sharedAiChatId", ""),
            sharedAiChatTitle = obj.optString("sharedAiChatTitle", ""),
            sharedAiChatJson = obj.optString("sharedAiChatJson", ""),
            coinPrice = obj.optInt("coinPrice", 0),
            paymentRequestId = obj.optInt("paymentRequestId", 0),
            paymentRequest = deserializePaymentRequest(obj.optJSONObject("paymentRequest")),
            reactions = reactions,
            isUnlockedByViewer = obj.optBoolean("isUnlockedByViewer", true),
            isEdited = obj.optBoolean("isEdited", false),
            editedAt = obj.optString("editedAt", ""),
            isDeleted = obj.optBoolean("isDeleted", false),
            deletedAt = obj.optString("deletedAt", ""),
            deletedByName = obj.optString("deletedByName", ""),
            isReadByPeer = obj.optBoolean("isReadByPeer", false),
            createdAt = obj.optString("createdAt", "")
        )
    }

    private fun serializeCachedUser(u: User): JSONObject = JSONObject().apply {
        put("id", u.id)
        put("login", u.login)
        put("firstName", u.firstName)
        put("lastName", u.lastName)
        put("schoolClass", u.schoolClass)
        put("role", u.role.name)
        put("isPremium", u.isPremium)
        put("chatUsername", u.chatUsername)
        put("avatarAccent", u.avatarAccent)
        put("avatarBase64", u.avatarBase64)
        put("nickColor1", u.nickColor1)
        put("nickColor2", u.nickColor2)
        put("bio", u.bio)
        put("hideRolePrefix", u.hideRolePrefix)
        put("activeBackgroundId", u.activeBackgroundId)
        put("bgCropsJson", u.bgCropsJson)
        put("privacyMessages", u.privacyMessages)
        put("privacyOnline", u.privacyOnline)
        put("notifySupportApp", u.notifySupportApp)
        put("notifyChatsApp", u.notifyChatsApp)
        put("notifySupportTg", u.notifySupportTg)
        put("notifyChatsTg", u.notifyChatsTg)
    }

    private fun deserializeCachedUser(obj: JSONObject): User = User(
        id = obj.optInt("id", 0),
        login = obj.optString("login", ""),
        firstName = obj.optString("firstName", ""),
        lastName = obj.optString("lastName", ""),
        schoolClass = obj.optString("schoolClass", ""),
        role = UserRole.fromString(obj.optString("role", "STUDENT")),
        isPremium = obj.optBoolean("isPremium", false),
        chatUsername = obj.optString("chatUsername", ""),
        avatarAccent = obj.optString("avatarAccent", "cyan"),
        avatarBase64 = obj.optString("avatarBase64", ""),
        nickColor1 = obj.optString("nickColor1", ""),
        nickColor2 = obj.optString("nickColor2", ""),
        bio = obj.optString("bio", ""),
        hideRolePrefix = obj.optBoolean("hideRolePrefix", false),
        activeBackgroundId = obj.optInt("activeBackgroundId", 0),
        bgCropsJson = obj.optString("bgCropsJson", ""),
        privacyMessages = obj.optString("privacyMessages", "EVERYONE"),
        privacyOnline = obj.optString("privacyOnline", "EVERYONE"),
        notifySupportApp = obj.optBoolean("notifySupportApp", true),
        notifyChatsApp = obj.optBoolean("notifyChatsApp", true),
        notifySupportTg = obj.optBoolean("notifySupportTg", true),
        notifyChatsTg = obj.optBoolean("notifyChatsTg", true)
    )

    private fun saveChatRoomsToDisk(rooms: List<ChatRoom>) {
        try {
            val arr = JSONArray()
            rooms.forEach { arr.put(serializeChatRoom(it)) }
            synchronized(cacheFileLock) {
                chatRoomsCacheFile.writeText(arr.toString())
            }
        } catch (_: Throwable) {
        }
    }

    private fun saveChatMessagesToDisk(roomId: Int, messages: List<ChatMessage>) {
        if (roomId <= 0) return
        try {
            val arr = JSONArray()
            messages.forEach { arr.put(serializeChatMessage(it)) }
            synchronized(cacheFileLock) {
                chatMessagesFile(roomId).writeText(arr.toString())
            }
        } catch (_: Throwable) {
        }
    }

    private fun saveChatMembersToDisk(roomId: Int, members: List<ChatMember>) {
        if (roomId <= 0) return
        try {
            val arr = JSONArray()
            members.forEach { arr.put(serializeChatMember(it)) }
            synchronized(cacheFileLock) {
                chatMembersFile(roomId).writeText(arr.toString())
            }
        } catch (_: Throwable) {
        }
    }

    private fun mergeUsersIntoOfflineCache(users: List<User>) {
        if (users.isEmpty()) return
        val selfId = _currentUser.value?.id ?: -1
        val mergedMap = LinkedHashMap<Int, User>()
        memoryUsersAllSnapshot.forEach { if (it.id > 0) mergedMap[it.id] = it }
        users.forEach { u ->
            if (u.id > 0 && u.id != selfId) {
                mergedMap[u.id] = u
            }
        }
        val list = mergedMap.values.toList()
        memoryUsersAllSnapshot = list
        try {
            val arr = JSONArray()
            list.take(250).forEach { arr.put(serializeCachedUser(it)) }
            synchronized(cacheFileLock) {
                cachedUsersFile.writeText(arr.toString())
            }
        } catch (_: Throwable) {
        }
    }

    private fun restoreCachedMessengerData() {
        try {
            synchronized(cacheFileLock) {
                if (chatRoomsCacheFile.exists()) {
                    val arr = JSONArray(chatRoomsCacheFile.readText())
                    val rooms = buildList(arr.length()) {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { obj ->
                                val r = deserializeChatRoom(obj)
                                if (r.id > 0) add(r)
                            }
                        }
                    }
                    if (rooms.isNotEmpty()) {
                        memoryChatRoomsSnapshot = rooms
                    }
                }
                if (cachedUsersFile.exists()) {
                    val arr = JSONArray(cachedUsersFile.readText())
                    val users = buildList(arr.length()) {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { obj ->
                                val u = deserializeCachedUser(obj)
                                if (u.id > 0) add(u)
                            }
                        }
                    }
                    if (users.isNotEmpty()) {
                        memoryUsersAllSnapshot = users
                    }
                }
                chatMessagesDir.listFiles()?.forEach { file ->
                    val roomId = file.name.removePrefix("room_").removeSuffix(".json").toIntOrNull()
                    if (roomId != null && roomId > 0) {
                        val arr = JSONArray(file.readText())
                        val msgs = buildList(arr.length()) {
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { obj ->
                                    val m = deserializeChatMessage(obj)
                                    if (m.id > 0) add(m)
                                }
                            }
                        }
                        if (msgs.isNotEmpty()) {
                            memoryRoomMessagesMap[roomId] = msgs
                        }
                    }
                }
                chatMembersDir.listFiles()?.forEach { file ->
                    val roomId = file.name.removePrefix("room_").removeSuffix(".json").toIntOrNull()
                    if (roomId != null && roomId > 0) {
                        val arr = JSONArray(file.readText())
                        val members = buildList(arr.length()) {
                            for (i in 0 until arr.length()) {
                                arr.optJSONObject(i)?.let { obj ->
                                    val m = deserializeChatMember(obj)
                                    if (m.userId > 0) add(m)
                                }
                            }
                        }
                        if (members.isNotEmpty()) {
                            memoryRoomMembersMap[roomId] = members
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    suspend fun syncAllChatsForOffline() = withContext(Dispatchers.IO) {
        val uid = _currentUser.value?.id ?: return@withContext
        if (uid <= 0 || !hasActiveNetwork()) return@withContext
        try {
            val rooms = getMyChatRooms()
            rooms.take(40).forEach { room ->
                getChatMessages(room.id)
                getChatMembers(room.id, includeGhostMembers = _currentUser.value?.isAdmin == true)
            }
        } catch (_: Throwable) {
        }
    }

    // --- Messenger System ---

    suspend fun updateChatUsername(rawUsername: String): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresDbManager.updateChatUsername(current.id, rawUsername)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun searchMessengerUsers(query: String): List<User> {
        val uid = _currentUser.value?.id ?: return emptyList()
        val clean = query.trim().removePrefix("@").lowercase()
        if (clean.length < 3) return emptyList()
        if (hasActiveNetwork()) {
            val remote = PostgresMessengerDao.searchUsersByHandle(uid, query)
            if (remote.isNotEmpty()) {
                mergeUsersIntoOfflineCache(remote)
                return remote
            }
        }
        // Offline / fallback search against cached handles, direct peers, and room members
        val pool = LinkedHashMap<Int, User>()
        memoryUsersAllSnapshot.forEach { if (it.id > 0 && it.id != uid) pool[it.id] = it }
        memoryRoomMembersMap.values.forEach { members ->
            members.forEach { m ->
                if (m.userId > 0 && m.userId != uid && !pool.containsKey(m.userId)) {
                    pool[m.userId] = m.toUser()
                }
            }
        }
        memoryChatRoomsSnapshot.forEach { room ->
            if (room.kind == ChatRoomKind.DIRECT && room.peerUserId > 0 && room.peerUserId != uid && !pool.containsKey(room.peerUserId)) {
                pool[room.peerUserId] = User(
                    id = room.peerUserId,
                    login = room.peerLogin,
                    firstName = room.peerFullName.substringBefore(' '),
                    lastName = room.peerFullName.substringAfter(' ', ""),
                    schoolClass = room.peerClass,
                    role = room.peerRole,
                    isPremium = room.peerIsPremium,
                    chatUsername = room.peerChatUsername,
                    avatarAccent = room.peerAvatarAccent,
                    avatarBase64 = room.peerAvatarBase64,
                    nickColor1 = room.peerNickColor1,
                    nickColor2 = room.peerNickColor2,
                    bio = room.peerBio,
                    hideRolePrefix = room.peerHideRolePrefix,
                    activeBackgroundId = room.peerActiveBackgroundId,
                    bgCropsJson = room.peerBgCropsJson
                )
            }
        }
        return pool.values.filter { u ->
            u.login.lowercase().contains(clean) ||
                u.chatUsername.lowercase().contains(clean) ||
                u.fullName.lowercase().contains(clean)
        }.sortedBy { if (it.login.equals(clean, ignoreCase = true) || it.chatUsername.equals(clean, ignoreCase = true)) 0 else 1 }
    }

    fun getCachedChatRoomsSnapshot(): List<ChatRoom> = memoryChatRoomsSnapshot

    fun getCachedRoomMembersSnapshot(roomId: Int): List<ChatMember> =
        memoryRoomMembersMap[roomId].orEmpty()

    fun getCachedChatMessagesSnapshot(roomId: Int): List<ChatMessage> =
        memoryRoomMessagesMap[roomId].orEmpty()

    fun isRoomGhostJoinedCached(roomId: Int): Boolean =
        memoryGhostRoomIdsSnapshot.contains(roomId)

    internal fun setCurrentUserForTest(user: User?) {
        _currentUser.value = user
    }

    internal fun seedMessengerCachesForTest(
        rooms: List<ChatRoom>? = null,
        ghostRoomIds: Set<Int>? = null,
        membersByRoom: Map<Int, List<ChatMember>>? = null,
        messagesByRoom: Map<Int, List<ChatMessage>>? = null,
        cachedUsers: List<User>? = null
    ) {
        if (rooms != null) memoryChatRoomsSnapshot = rooms
        if (ghostRoomIds != null) memoryGhostRoomIdsSnapshot = ghostRoomIds
        if (membersByRoom != null) memoryRoomMembersMap.putAll(membersByRoom)
        if (messagesByRoom != null) memoryRoomMessagesMap.putAll(messagesByRoom)
        if (cachedUsers != null) mergeUsersIntoOfflineCache(cachedUsers)
    }

    suspend fun getMyChatRooms(): List<ChatRoom> {
        val uid = _currentUser.value?.id ?: return emptyList()
        if (!hasActiveNetwork()) return memoryChatRoomsSnapshot
        val rooms = PostgresMessengerDao.getUserRooms(uid)
        if (rooms.isNotEmpty() || PostgresDbManager.connectionStatus.value.isConnected) {
            memoryChatRoomsSnapshot = rooms
            saveChatRoomsToDisk(rooms)
            val peerUsers = rooms.mapNotNull { room ->
                if (room.kind == ChatRoomKind.DIRECT && room.peerUserId > 0) {
                    User(
                        id = room.peerUserId,
                        login = room.peerLogin,
                        firstName = room.peerFullName.substringBefore(' '),
                        lastName = room.peerFullName.substringAfter(' ', ""),
                        schoolClass = room.peerClass,
                        role = room.peerRole,
                        isPremium = room.peerIsPremium,
                        chatUsername = room.peerChatUsername,
                        avatarAccent = room.peerAvatarAccent,
                        avatarBase64 = room.peerAvatarBase64,
                        nickColor1 = room.peerNickColor1,
                        nickColor2 = room.peerNickColor2,
                        bio = room.peerBio,
                        hideRolePrefix = room.peerHideRolePrefix,
                        activeBackgroundId = room.peerActiveBackgroundId,
                        bgCropsJson = room.peerBgCropsJson
                    )
                } else null
            }
            mergeUsersIntoOfflineCache(peerUsers)
            return rooms
        }
        return memoryChatRoomsSnapshot
    }

    suspend fun openOrCreateDirectChat(peer: User): Result<ChatRoom> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.openOrCreateDirectRoom(current, peer)
    }

    suspend fun createGroupChat(
        title: String,
        memberIds: List<Int>,
        kind: ChatRoomKind = ChatRoomKind.GROUP,
        description: String = "",
        avatarBase64: String = ""
    ): Result<ChatRoom> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.createGroupRoom(current, title, memberIds, kind, description, avatarBase64)
    }

    suspend fun getChatMembers(
        roomId: Int,
        includeGhostMembers: Boolean = _currentUser.value?.isAdmin == true
    ): List<ChatMember> {
        if (!hasActiveNetwork()) {
            val cached = memoryRoomMembersMap[roomId].orEmpty()
            return if (includeGhostMembers) cached else cached.filterNot { it.isGhostMember }
        }
        val viewerId = _currentUser.value?.id ?: 0
        val fetched = PostgresMessengerDao.getRoomMembers(
            roomId = roomId,
            includeGhostMembers = includeGhostMembers,
            viewerUserId = viewerId
        )
        if (fetched.isNotEmpty()) {
            if (includeGhostMembers || memoryRoomMembersMap[roomId].isNullOrEmpty()) {
                memoryRoomMembersMap[roomId] = fetched
                saveChatMembersToDisk(roomId, fetched)
            }
            mergeUsersIntoOfflineCache(fetched.map { it.toUser() })
            return fetched
        }
        val cached = memoryRoomMembersMap[roomId].orEmpty()
        return if (includeGhostMembers) cached else cached.filterNot { it.isGhostMember }
    }

    suspend fun addGroupMember(roomId: Int, targetUserId: Int): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.addGroupMember(actor, roomId, targetUserId)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun removeGroupMember(roomId: Int, targetUserId: Int): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.removeGroupMember(actor, roomId, targetUserId)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun renameGroupChat(roomId: Int, newTitle: String): Result<String> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.renameGroupRoom(actor, roomId, newTitle)
    }

    suspend fun updateGroupProfile(
        roomId: Int,
        newTitle: String,
        newDescription: String,
        newAvatarBase64: String? = null
    ): Result<Unit> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.updateGroupProfile(actor, roomId, newTitle, newDescription, newAvatarBase64)
    }

    suspend fun updateGroupSettings(roomId: Int, settings: GroupSettings): Result<GroupSettings> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.updateGroupSettings(actor, roomId, settings)
    }

    suspend fun pinChatMessage(roomId: Int, msgId: Int): Result<Int> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.pinMessage(actor, roomId, msgId)
    }

    suspend fun toggleMessageReaction(roomId: Int, msgId: Int, emoji: String): Result<List<ChatMessageReactionSummary>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.toggleMessageReaction(actor, roomId, msgId, emoji)
    }

    suspend fun muteGroupMember(roomId: Int, targetUserId: Int, untilEpochMs: Long?): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.muteGroupMember(actor, roomId, targetUserId, untilEpochMs)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun banGroupMember(roomId: Int, targetUserId: Int, untilEpochMs: Long?, reason: String): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.banGroupMember(actor, roomId, targetUserId, untilEpochMs, reason)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun unbanGroupMember(roomId: Int, targetUserId: Int): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.unbanGroupMember(actor, roomId, targetUserId)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun setGroupMemberRoleAndPerms(
        roomId: Int,
        targetUserId: Int,
        newRole: GroupRole,
        permissions: GroupModeratorPermissions
    ): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.setGroupMemberRoleAndPerms(actor, roomId, targetUserId, newRole, permissions)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun stealthJoinGroup(roomId: Int): Result<Unit> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.stealthJoinGroup(actor, roomId)
        res.onSuccess {
            memoryGhostRoomIdsSnapshot = memoryGhostRoomIdsSnapshot + roomId
            memoryRoomMembersMap.remove(roomId)
        }
        return res
    }

    suspend fun stealthLeaveGroup(roomId: Int): Result<Unit> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.stealthLeaveGroup(actor, roomId)
        res.onSuccess {
            memoryGhostRoomIdsSnapshot = memoryGhostRoomIdsSnapshot - roomId
            memoryRoomMembersMap.remove(roomId)
        }
        return res
    }

    suspend fun getGhostRoomIdsForAdmin(): Set<Int> {
        val actor = _currentUser.value ?: return emptySet()
        if (!actor.isAdmin || !hasActiveNetwork()) return if (actor.isAdmin) memoryGhostRoomIdsSnapshot else emptySet()
        val ids = PostgresMessengerDao.getGhostRoomIdsForAdmin(actor.id)
        memoryGhostRoomIdsSnapshot = ids
        return ids
    }

    suspend fun getAllGroupRoomsForAdmin(): List<ChatRoom> {
        val actor = _currentUser.value ?: return emptyList()
        if (!actor.isAdmin || !hasActiveNetwork()) return emptyList()
        return PostgresMessengerDao.getAllGroupRoomsForAdmin(actor)
    }

    suspend fun getChatMessages(roomId: Int): List<ChatMessage> {
        val uid = _currentUser.value?.id ?: return emptyList()
        if (!hasActiveNetwork()) return memoryRoomMessagesMap[roomId].orEmpty()
        val fetched = PostgresMessengerDao.getRoomMessages(roomId, uid)
        if (fetched.isNotEmpty() || PostgresDbManager.connectionStatus.value.isConnected) {
            memoryRoomMessagesMap[roomId] = fetched
            saveChatMessagesToDisk(roomId, fetched)
            return fetched
        }
        return memoryRoomMessagesMap[roomId].orEmpty()
    }

    suspend fun sendChatMessage(
        roomId: Int,
        kind: ChatMessageKind,
        textContent: String = "",
        replyToMsg: ChatMessage? = null,
        forwardedFromName: String = "",
        mediaName: String = "",
        mediaBase64: String? = null,
        voiceDurationSec: Int = 0,
        sharedMaterial: MaterialItem? = null,
        sharedAiChat: AiChatSession? = null,
        coinPrice: Int = 0
    ): Result<ChatMessage> {
        val sender = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val replyPreview = replyToMsg?.let { r ->
            when (r.kind) {
                ChatMessageKind.IMAGE -> r.textContent.ifBlank { "Фото" }
                ChatMessageKind.VOICE -> "Голосовое (${r.voiceDurationSec} с)"
                ChatMessageKind.SHARED_MATERIAL -> r.sharedMaterialTitle.ifBlank { "Материал" }
                ChatMessageKind.SHARED_AI_CHAT -> r.sharedAiChatTitle.ifBlank { "Чат с ИИ" }
                ChatMessageKind.PAYMENT_REQUEST -> "Чек: ${r.paymentRequest?.itemTitle() ?: r.textContent}"
                ChatMessageKind.TEXT -> r.textContent
            }
        }.orEmpty()
        val resolvedAiChat = if (sharedAiChat != null && sharedAiChat.messages.isEmpty() && sharedAiChat.effectiveMessageCount > 0) {
            getAiChatDetail(sharedAiChat.ownerUserId, sharedAiChat.id) ?: sharedAiChat
        } else {
            sharedAiChat
        }
        val res = PostgresMessengerDao.sendMessage(
            roomId = roomId,
            sender = sender,
            kind = kind,
            textContent = textContent,
            replyToMsgId = replyToMsg?.id,
            replySenderName = replyToMsg?.senderName.orEmpty(),
            replyPreview = replyPreview,
            forwardedFromName = forwardedFromName,
            mediaName = mediaName,
            mediaBase64 = mediaBase64,
            voiceDurationSec = voiceDurationSec,
            sharedMaterialId = sharedMaterial?.id,
            sharedMaterialTitle = sharedMaterial?.title.orEmpty(),
            sharedMaterialSubject = sharedMaterial?.subject.orEmpty(),
            sharedMaterialClass = sharedMaterial?.schoolClass.orEmpty(),
            sharedMaterialIsPremium = sharedMaterial?.isPremium ?: false,
            sharedAiChatId = resolvedAiChat?.id.orEmpty(),
            sharedAiChatTitle = resolvedAiChat?.title.orEmpty(),
            sharedAiChatJson = resolvedAiChat?.messagesToJson().orEmpty(),
            coinPrice = coinPrice
        )
        res.onSuccess { sent ->
            val prev = memoryRoomMessagesMap[roomId].orEmpty()
            if (prev.none { it.id == sent.id }) {
                val updatedList = prev + sent
                memoryRoomMessagesMap[roomId] = updatedList
                saveChatMessagesToDisk(roomId, updatedList)
            }
        }
        return res
    }

    suspend fun deleteChatMessage(roomId: Int, messageId: Int): Boolean {
        val actor = _currentUser.value ?: return false
        val ok = PostgresMessengerDao.deleteMessage(actor, roomId, messageId)
        if (ok) {
            val updatedList = memoryRoomMessagesMap[roomId].orEmpty().filterNot { it.id == messageId }
            memoryRoomMessagesMap[roomId] = updatedList
            saveChatMessagesToDisk(roomId, updatedList)
        }
        return ok
    }

    suspend fun editChatMessage(roomId: Int, messageId: Int, newText: String): Result<ChatMessage> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        val res = PostgresMessengerDao.editMessage(actor, roomId, messageId, newText)
        res.onSuccess { updated ->
            memoryRoomMessagesMap[roomId] = memoryRoomMessagesMap[roomId].orEmpty().map {
                if (it.id == updated.id) updated else it
            }
        }
        return res
    }

    suspend fun markChatRoomRead(roomId: Int, maxMsgId: Int): Boolean {
        val uid = _currentUser.value?.id ?: return false
        if (!hasActiveNetwork() || maxMsgId <= 0) return false
        return PostgresMessengerDao.markRoomRead(uid, roomId, maxMsgId)
    }

    suspend fun getMessageEditHistoryForAdmin(msgId: Int): List<ChatMessageEditRecord> {
        val actor = _currentUser.value ?: return emptyList()
        if (!actor.isAdmin || !hasActiveNetwork()) return emptyList()
        return PostgresMessengerDao.getMessageEditHistory(actor, msgId)
    }

    suspend fun getUserChatRoomsForAdmin(targetUserId: Int): List<ChatRoom> {
        val actor = _currentUser.value ?: return emptyList()
        if (!actor.isAdmin || !hasActiveNetwork()) return emptyList()
        return PostgresMessengerDao.getAllUserRoomsForAdmin(actor, targetUserId)
    }

    suspend fun getRoomMessagesForAdminAudit(roomId: Int, perspectiveUserId: Int): List<ChatMessage> {
        val actor = _currentUser.value ?: return emptyList()
        if (!actor.isAdmin || !hasActiveNetwork()) return emptyList()
        return PostgresMessengerDao.getRoomMessagesForAdminAudit(actor, roomId, perspectiveUserId)
    }

    suspend fun setSelfStealthChatAdmin(roomId: Int, enabled: Boolean): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        if (!actor.isAdmin) {
            return Result.failure(Exception("Доступно только главному администратору"))
        }
        val res = PostgresMessengerDao.setSelfStealthGroupAdmin(actor, roomId, enabled)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun setMemberStealthChatAdmin(roomId: Int, targetUserId: Int, enabled: Boolean): Result<List<ChatMember>> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        if (!actor.isAdmin) {
            return Result.failure(Exception("Доступно только главному администратору"))
        }
        val res = PostgresMessengerDao.setMemberStealthAdmin(actor, roomId, targetUserId, enabled)
        res.onSuccess { memoryRoomMembersMap[roomId] = it }
        return res
    }

    suspend fun unlockPaidChatMessage(msgId: Int): Result<Int> {
        val buyer = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        if (getFreshSystemSettings().payCoinsDisabledApk) {
            return Result.failure(Exception("Оплата монетами в приложении отключена администратором"))
        }
        val res = PostgresMessengerDao.unlockPaidMessage(buyer, msgId)
        return res.map { (newBuyerCoins, _) ->
            withContext(Dispatchers.Main.immediate) {
                _currentUser.value?.let { curr ->
                    saveSession(curr.copy(premiumCoins = newBuyerCoins))
                }
            }
            newBuyerCoins
        }
    }

    // --- 3-Minute Daily Timer, Streak & Milestone Animations ---

    fun tickDailyActiveSecond() {
        val user = _currentUser.value ?: return
        if (user.isCurrentlyBanned()) return
        val today = TimeUtils.todayMskDate()
        val prevDate = prefs.getString("user_today_active_date", "") ?: ""
        val nextSec = if (prevDate != today) 1 else (_todayActiveSeconds.value + 1)
        _todayActiveSeconds.value = nextSec
        prefs.edit()
            .putInt("user_today_active_sec", nextSec)
            .putString("user_today_active_date", today)
            .apply()

        val reachedTargetNow = nextSec == StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS &&
            user.lastStreakDate != today
        val periodic = (nextSec % 30 == 0) && (lastStreakSyncElapsedSec != nextSec)
        if (reachedTargetNow || periodic) {
            lastStreakSyncElapsedSec = nextSec
            sessionScope.launch {
                syncDailyActiveAndStreakNow()
            }
        }
    }

    suspend fun syncDailyActiveAndStreakNow() {
        val user = _currentUser.value ?: return
        if (user.id <= 0 || user.isCurrentlyBanned() || !hasActiveNetwork()) return
        streakSyncMutex.withLock {
            val res = PostgresDbManager.syncDailyActiveAndStreak(
                userId = user.id,
                activeSecondsToday = _todayActiveSeconds.value,
                todayDateStr = TimeUtils.todayMskDate()
            )
            res.onSuccess { outcome ->
                withContext(Dispatchers.Main.immediate) {
                    saveSession(outcome.user)
                    if (outcome.unlockedMilestoneDay != null) {
                        _pendingMilestoneAnimation.value = outcome.unlockedMilestoneDay
                    }
                }
            }
        }
    }

    fun clearPendingMilestoneAnimation() {
        _pendingMilestoneAnimation.value = null
    }

    fun replayMilestoneAnimation(day: Int) {
        _pendingMilestoneAnimation.value = day
    }

    fun clearPaymentCelebration() {
        _pendingPaymentCelebration.value = null
    }

    fun triggerPaymentCelebration(data: PaymentCelebrationData) {
        _pendingPaymentCelebration.value = data
    }

    // --- Timed Premium, Chat Payment Requests & TON / GRAM Payments ---

    suspend fun purchasePremiumWithCoins(planDays: Int): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (getFreshSystemSettings().payCoinsDisabledApk) {
            return Result.failure(Exception("Оплата монетами в приложении отключена администратором"))
        }
        val coinCost = if (planDays == 10) TonConstants.COINS_PRICE_10D else TonConstants.COINS_PRICE_30D
        val res = PostgresDbManager.purchasePremiumWithCoins(user.id, planDays)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
                _pendingPaymentCelebration.value = PaymentCelebrationData(
                    currency = PaymentCurrency.COINS,
                    coinsAmount = coinCost,
                    role = PaymentCelebrationRole.SELF_PURCHASE,
                    bonusCoins = 0
                )
            }
        }
        return res
    }

    suspend fun purchaseSubscriptionWithCoins(tier: SubscriptionTier, months: Int): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val settings = getFreshSystemSettings()
        if (settings.payCoinsDisabledApk) {
            return Result.failure(Exception("Оплата монетами в приложении отключена администратором"))
        }
        val targetTier = if (tier == SubscriptionTier.NONE) SubscriptionTier.PLUS else tier
        val safeMonths = when (months) {
            3 -> 3
            6 -> 6
            else -> 1
        }
        val planDays = safeMonths * 30
        val rubPrice = settings.parsedSubscriptionConfig().forTier(targetTier).priceRubForMonths(safeMonths)
        if (rubPrice <= 0.0) {
            return Result.failure(Exception("Цена подписки ${targetTier.displayName} не настроена"))
        }
        val coinCost = PremiumPricingCalculator.coinsFromRub(rubPrice, settings.coinsPerRub)
        val res = PostgresDbManager.purchaseSubscriptionWithCoins(
            userId = user.id,
            tier = targetTier,
            planDays = planDays,
            coinCost = coinCost
        )
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
                _pendingPaymentCelebration.value = PaymentCelebrationData(
                    currency = PaymentCurrency.COINS,
                    coinsAmount = coinCost,
                    role = PaymentCelebrationRole.SELF_PURCHASE,
                    bonusCoins = 0
                )
            }
        }
        return res
    }

    suspend fun sendPaymentRequestToChat(
        roomId: Int,
        itemKind: String,
        planDays: Int,
        coinsAmount: Int
    ): Result<ChatMessage> {
        val sender = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        if (roomId <= 0) return Result.failure(Exception("Выберите чат"))
        var settings = _systemSettings.value
        if (settings.gramRubRate < 20.0 && hasActiveNetwork()) {
            syncLiveMarketGramRate(force = false)
            settings = _systemSettings.value
        }
        val coinsPerRub = if (settings.coinsPerRub > 0.0) settings.coinsPerRub else TonConstants.DEFAULT_COINS_PER_RUB
        val cleanKind = when {
            itemKind.equals(TonConstants.REQUEST_ITEM_COINS, ignoreCase = true) -> TonConstants.REQUEST_ITEM_COINS
            planDays == 10 -> TonConstants.REQUEST_ITEM_PREMIUM_10
            else -> TonConstants.REQUEST_ITEM_PREMIUM_30
        }
        val safeDays = when (cleanKind) {
            TonConstants.REQUEST_ITEM_COINS -> 0
            TonConstants.REQUEST_ITEM_PREMIUM_10 -> 10
            else -> 30
        }
        val safeCoins = if (cleanKind == TonConstants.REQUEST_ITEM_COINS) {
            if (coinsAmount <= 0) return Result.failure(Exception("Укажите количество монет > 0"))
            coinsAmount
        } else 0
        val coinCost = when (cleanKind) {
            TonConstants.REQUEST_ITEM_COINS -> safeCoins
            TonConstants.REQUEST_ITEM_PREMIUM_10 -> TonConstants.COINS_PRICE_10D
            else -> TonConstants.COINS_PRICE_30D
        }
        val expectedRub = when (cleanKind) {
            TonConstants.REQUEST_ITEM_COINS -> PremiumPricingCalculator.rubFromCoins(safeCoins, coinsPerRub)
            TonConstants.REQUEST_ITEM_PREMIUM_10 -> settings.effective10dRub()
            else -> settings.effective30dRub()
        }
        return PostgresMessengerDao.sendPaymentRequestMessage(
            roomId = roomId,
            sender = sender,
            itemKind = cleanKind,
            planDays = safeDays,
            coinsAmount = safeCoins,
            coinCost = coinCost,
            expectedRub = expectedRub
        )
    }

    suspend fun getChatPaymentRequestStatus(requestId: Int): ChatPaymentRequest? {
        if (requestId <= 0 || !hasActiveNetwork()) return null
        return PostgresDbManager.getChatPaymentRequestById(requestId)
    }

    suspend fun payChatPaymentRequestWithCoins(requestId: Int): Result<ChatPaymentRequest> {
        val payer = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (getFreshSystemSettings().payCoinsDisabledApk) {
            return Result.failure(Exception("Оплата монетами в приложении отключена администратором"))
        }
        val res = PostgresDbManager.payChatPaymentRequestWithCoins(payer, requestId)
        return res.map { (paidReq, updatedPayer) ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updatedPayer)
                _pendingPaymentCelebration.value = PaymentCelebrationData(
                    currency = PaymentCurrency.COINS,
                    coinsAmount = paidReq.resolvedCoinCost(),
                    role = PaymentCelebrationRole.PAID_FOR_FRIEND,
                    counterPartyLogin = paidReq.requesterLogin.ifBlank { paidReq.requesterName },
                    bonusCoins = TonConstants.PAYER_GIFT_BONUS_COINS
                )
            }
            paidReq
        }
    }

    suspend fun createOrGetPendingOrderForPaymentRequest(
        requestId: Int,
        isSandbox: Boolean = false
    ): Result<CryptoOrder> {
        val payer = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        var settings = getFreshSystemSettings()
        if (settings.payGramDisabledApk) {
            return Result.failure(Exception("Оплата через GRAM в приложении отключена администратором"))
        }
        if (isSandbox && !(payer.isAdmin && settings.paymentSandboxEnabled)) {
            return Result.failure(Exception("Песочница отключена в спец.действиях или недоступна"))
        }
        val req = PostgresDbManager.getChatPaymentRequestById(requestId)
            ?: return Result.failure(Exception("Чек на оплату не найден"))
        if (req.isPaid) {
            return Result.failure(Exception("Чек уже оплачен"))
        }
        if (req.requesterUserId == payer.id) {
            return Result.failure(Exception("Нельзя оплатить свой собственный чек"))
        }
        if (settings.gramRubRate < 20.0) {
            syncLiveMarketGramRate(force = true)
            settings = _systemSettings.value
        }
        val wallet = if (isSandbox) {
            TonConstants.SANDBOX_WALLET_ADDRESS
        } else {
            settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        }
        val liveRub = req.resolvedRub(settings)
        val gramAmount = req.resolvedGram(settings)
        return PostgresDbManager.createOrReuseCryptoOrder(
            buyerUserId = payer.id,
            planDays = req.planDays,
            walletAddress = wallet,
            amountGram = gramAmount,
            expectedRub = liveRub,
            discountPercent = if (req.isCoinsRequest) 0 else settings.premiumDiscountPercent,
            isSandbox = isSandbox,
            orderKind = if (req.isCoinsRequest) TonConstants.ORDER_KIND_COINS else TonConstants.ORDER_KIND_PREMIUM,
            coinsAmount = req.coinsAmount,
            beneficiaryUserId = req.requesterUserId,
            paymentRequestId = req.id
        )
    }

    suspend fun syncLiveMarketGramRate(force: Boolean = false): Double? = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork()) return@withContext null
        val current = _systemSettings.value
        val liveRate = TonGramService.fetchGramRubRateOrNull() ?: return@withContext null
        val oldRate = current.gramRubRate
        val rateDiffRatio = if (oldRate > 0.0) kotlin.math.abs(liveRate - oldRate) / oldRate else 1.0
        val wasLegacyLowRate = oldRate < 20.0
        if (force || wasLegacyLowRate || rateDiffRatio >= 0.005) {
            val expectedOldGram30 = PremiumPricingCalculator.gramFromRub(current.premium30dRub, oldRate)
            val gramMatchesRub = current.premium30dGram <= 0.0 ||
                (expectedOldGram30 > 0.0 && kotlin.math.abs(current.premium30dGram - expectedOldGram30) / expectedOldGram30 < 0.03)
            val shouldRecalc = wasLegacyLowRate || gramMatchesRub
            val updated = PostgresDbManager.syncMarketGramRateInConfig(
                liveRateRub = liveRate,
                recalcGramFromRub = shouldRecalc
            )
            if (updated != null) {
                withContext(Dispatchers.Main.immediate) {
                    applySystemSettingsSnapshot(updated)
                }
            }
        }
        liveRate
    }

    suspend fun refreshLiveGramRateAndOverview(isSandbox: Boolean = false): Result<TonWalletOverview> = withContext(Dispatchers.IO) {
        val currentUser = _currentUser.value
        val settings = _systemSettings.value
        if (isSandbox) {
            if (currentUser?.isAdmin != true || !settings.paymentSandboxEnabled) {
                return@withContext Result.failure(Exception("Песочница доступна только администратору при включённом режиме тестирования"))
            }
            val liveRate = syncLiveMarketGramRate(force = false) ?: settings.gramRubRate
            return@withContext PostgresDbManager.getSandboxWalletOverview(TonConstants.SANDBOX_WALLET_ADDRESS, liveRate)
        }
        val wallet = settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        val overview = TonGramService.fetchWalletOverview(wallet, settings.gramRubRate)
        if (overview.gramRubRate > 0.0 && overview.gramRubRate != settings.gramRubRate) {
            val wasLegacyLowRate = settings.gramRubRate < 20.0
            val synced = PostgresDbManager.syncMarketGramRateInConfig(
                liveRateRub = overview.gramRubRate,
                recalcGramFromRub = wasLegacyLowRate || settings.premium30dGram <= 0.0
            )
            if (synced != null) {
                withContext(Dispatchers.Main.immediate) {
                    applySystemSettingsSnapshot(synced)
                }
            }
        }
        _tonWalletOverview.value = overview
        if (overview.statusError != null && overview.recentTransactions.isEmpty()) {
            Result.failure(Exception(overview.statusError))
        } else {
            Result.success(overview)
        }
    }

    suspend fun createOrGetPendingTonOrder(
        planDays: Int,
        isSandbox: Boolean = false
    ): Result<CryptoOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        var settings = getFreshSystemSettings()
        if (settings.payGramDisabledApk) {
            return Result.failure(Exception("Оплата через GRAM в приложении отключена администратором"))
        }
        if (isSandbox && !(user.isAdmin && settings.paymentSandboxEnabled)) {
            return Result.failure(Exception("Песочница отключена в спец.действиях или недоступна"))
        }
        if (settings.gramRubRate < 20.0) {
            syncLiveMarketGramRate(force = true)
            settings = _systemSettings.value
        }
        val wallet = if (isSandbox) {
            TonConstants.SANDBOX_WALLET_ADDRESS
        } else {
            settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        }
        val gramAmount = if (planDays == 10) settings.effective10dGram() else settings.effective30dGram()
        val rubAmount = if (planDays == 10) settings.effective10dRub() else settings.effective30dRub()

        // createOrReuseCryptoOrder guarantees memo_tag NEVER changes for a PENDING order until PAID!
        return PostgresDbManager.createOrReuseCryptoOrder(
            buyerUserId = user.id,
            planDays = planDays,
            walletAddress = wallet,
            amountGram = gramAmount,
            expectedRub = rubAmount,
            discountPercent = settings.premiumDiscountPercent,
            isSandbox = isSandbox,
            orderKind = TonConstants.ORDER_KIND_PREMIUM,
            coinsAmount = 0,
            planTier = SubscriptionTier.ULTRA.name
        )
    }

    suspend fun createOrGetPendingSubscriptionTonOrder(
        tier: SubscriptionTier,
        months: Int,
        isSandbox: Boolean = false
    ): Result<CryptoOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        var settings = getFreshSystemSettings()
        if (settings.payGramDisabledApk) {
            return Result.failure(Exception("Оплата через GRAM в приложении отключена администратором"))
        }
        if (isSandbox && !(user.isAdmin && settings.paymentSandboxEnabled)) {
            return Result.failure(Exception("Песочница отключена в спец.действиях или недоступна"))
        }
        if (settings.gramRubRate < 20.0) {
            syncLiveMarketGramRate(force = true)
            settings = _systemSettings.value
        }
        val targetTier = if (tier == SubscriptionTier.NONE) SubscriptionTier.PLUS else tier
        val safeMonths = when (months) {
            3 -> 3
            6 -> 6
            else -> 1
        }
        val planDays = safeMonths * 30
        val tierCfg = settings.parsedSubscriptionConfig().forTier(targetTier)
        val rubAmount = tierCfg.priceRubForMonths(safeMonths)
        if (rubAmount <= 0.0) {
            return Result.failure(Exception("Цена подписки ${targetTier.displayName} не настроена"))
        }
        val wallet = if (isSandbox) {
            TonConstants.SANDBOX_WALLET_ADDRESS
        } else {
            settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        }
        val gramAmount = PremiumPricingCalculator.gramFromRub(rubAmount, settings.gramRubRate)
        if (gramAmount <= 0.0) {
            return Result.failure(Exception("Не удалось рассчитать сумму в GRAM"))
        }
        return PostgresDbManager.createOrReuseCryptoOrder(
            buyerUserId = user.id,
            planDays = planDays,
            walletAddress = wallet,
            amountGram = gramAmount,
            expectedRub = rubAmount,
            discountPercent = tierCfg.discountPercentForMonths(safeMonths),
            isSandbox = isSandbox,
            orderKind = TonConstants.ORDER_KIND_PREMIUM,
            coinsAmount = 0,
            planTier = targetTier.name
        )
    }

    suspend fun createOrGetPendingCoinsOrder(
        rubAmount: Double,
        isSandbox: Boolean = false
    ): Result<CryptoOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (!rubAmount.isFinite() || rubAmount <= 0.0) {
            return Result.failure(Exception("Введите сумму в рублях больше 0"))
        }
        var settings = getFreshSystemSettings()
        if (settings.payGramDisabledApk) {
            return Result.failure(Exception("Оплата через GRAM в приложении отключена администратором"))
        }
        if (isSandbox && !(user.isAdmin && settings.paymentSandboxEnabled)) {
            return Result.failure(Exception("Песочница отключена в спец.действиях или недоступна"))
        }
        if (settings.gramRubRate < 20.0) {
            syncLiveMarketGramRate(force = true)
            settings = _systemSettings.value
        }
        val coins = PremiumPricingCalculator.coinsFromRub(rubAmount, settings.coinsPerRub)
        if (coins <= 0) {
            return Result.failure(Exception("Сумма слишком мала для покупки хотя бы 1 монеты"))
        }
        val wallet = if (isSandbox) {
            TonConstants.SANDBOX_WALLET_ADDRESS
        } else {
            settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        }
        val gramAmount = PremiumPricingCalculator.gramFromRub(rubAmount, settings.gramRubRate)
        if (gramAmount <= 0.0) {
            return Result.failure(Exception("Не удалось рассчитать сумму в GRAM"))
        }
        return PostgresDbManager.createOrReuseCryptoOrder(
            buyerUserId = user.id,
            planDays = 0,
            walletAddress = wallet,
            amountGram = gramAmount,
            expectedRub = rubAmount,
            discountPercent = 0,
            isSandbox = isSandbox,
            orderKind = TonConstants.ORDER_KIND_COINS,
            coinsAmount = coins
        )
    }

    suspend fun updateOrderNoMemoHints(
        orderId: Int,
        expectedSenderAddress: String,
        userTxHash: String
    ): Result<CryptoOrder> = PostgresDbManager.updateCryptoOrderNoMemoHints(
        orderId = orderId,
        expectedSenderAddress = expectedSenderAddress,
        userTxHash = userTxHash
    )

    suspend fun simulateSandboxDeposit(
        recipientWallet: String,
        senderWallet: String,
        amountGram: Double,
        comment: String,
        isConfirmedOk: Boolean
    ): Result<SandboxDepositReceipt> {
        val user = _currentUser.value
        val settings = _systemSettings.value
        if (user?.isAdmin != true || !settings.paymentSandboxEnabled) {
            return Result.failure(Exception("Пополнение песочницы доступно только админу при включённом режиме"))
        }
        return PostgresDbManager.depositSandboxPayment(
            recipientWallet = recipientWallet,
            senderWallet = senderWallet,
            amountGram = amountGram,
            comment = comment,
            isConfirmedOk = isConfirmedOk
        )
    }

    suspend fun clearSandboxTransactions(): Result<Unit> {
        val user = _currentUser.value
        if (user?.isAdmin != true) {
            return Result.failure(Exception("Доступно только администратору"))
        }
        return PostgresDbManager.clearSandboxTransactions()
    }

    suspend fun verifyTonGramOrder(order: CryptoOrder): Result<CryptoOrder> = withContext(Dispatchers.IO) {
        if (!hasActiveNetwork()) {
            return@withContext Result.failure(Exception("Нет подключения к интернету"))
        }
        val txs: List<TonTransactionItem> = if (order.isSandbox) {
            val currentUser = _currentUser.value
            val settings = _systemSettings.value
            if (currentUser?.isAdmin != true || !settings.paymentSandboxEnabled) {
                return@withContext Result.failure(Exception("Режим песочницы отключён или недоступен"))
            }
            val rawEventsRes = PostgresDbManager.getSandboxEventsJsonList(order.walletAddress, limit = 50)
            val rawEvents = rawEventsRes.getOrElse { err ->
                return@withContext Result.failure(err)
            }
            // Identical TonAPI v2 parser as mainnet!
            rawEvents.flatMap { json ->
                TonGramService.parseTonApiEventsJson(json, order.walletAddress)
            }
        } else {
            val recent = TonGramService.fetchIncomingGramTransactions(order.walletAddress, limit = 50).toMutableList()
            if (order.userTxHash.isNotBlank()) {
                val byHash = TonGramService.fetchTransactionByHash(order.userTxHash, order.walletAddress)
                if (byHash != null && recent.none { it.txHash.equals(byHash.txHash, ignoreCase = true) }) {
                    recent.add(0, byHash)
                }
            }
            recent
        }

        val match = TonGramService.findMatchingTransactionForOrder(order, txs)
            ?: return@withContext Result.failure(
                Exception(
                    buildString {
                        append("Платёж ${order.exactAmountText} GRAM")
                        if (order.memoTag.isNotBlank()) append(" (Memo ${order.memoTag})")
                        append(" пока не обнаружен")
                        if (order.isSandbox) append(" в песочнице TON.") else append(" в сети TON.")
                        append(" Если вы только что отправили перевод из кошелька, подождите несколько секунд.")
                    }
                )
            )
        val confirmRes = PostgresDbManager.confirmCryptoOrderPayment(
            orderId = order.id,
            txHash = match.txHash,
            senderAddress = match.senderAddress
        )
        confirmRes.map { (confirmedOrder, updatedUser) ->
            val paidReq = if (confirmedOrder.paymentRequestId > 0) {
                PostgresDbManager.getChatPaymentRequestById(confirmedOrder.paymentRequestId)
            } else null
            if (confirmedOrder.isBackgroundOrder()) {
                refreshShopBackgrounds(includeInactive = updatedUser.isAdmin)
            }
            withContext(Dispatchers.Main.immediate) {
                saveSession(updatedUser)
                if (confirmedOrder.paymentRequestId > 0) {
                    _pendingPaymentCelebration.value = PaymentCelebrationData(
                        rubAmount = paidReq?.expectedRub ?: confirmedOrder.expectedRub,
                        role = PaymentCelebrationRole.PAID_FOR_FRIEND,
                        counterPartyLogin = paidReq?.requesterLogin?.ifBlank { paidReq.requesterName } ?: "",
                        bonusCoins = TonConstants.PAYER_GIFT_BONUS_COINS
                    )
                } else {
                    _pendingPaymentCelebration.value = PaymentCelebrationData(
                        rubAmount = confirmedOrder.expectedRub,
                        role = PaymentCelebrationRole.SELF_PURCHASE,
                        bonusCoins = 0
                    )
                }
            }
            confirmedOrder
        }
    }

    /**
     * Global 7-second payment & notice poller: checks all pending GRAM orders for the current user
     * regardless of which screen is open, plus refreshes user profile, unseen notices, and friend-paid checks.
     */
    suspend fun pollPendingPaymentsAndUserGlobal() {
        val current = _currentUser.value ?: return
        if (current.id <= 0 || current.isCurrentlyBanned() || !hasActiveNetwork()) return
        globalPaymentPollMutex.withLock {
            val activeUser = _currentUser.value ?: return@withLock
            if (activeUser.id <= 0 || activeUser.isCurrentlyBanned() || !hasActiveNetwork()) return@withLock
            try {
                val settings = _systemSettings.value
                val pendingOrders = PostgresDbManager.getAllPendingCryptoOrdersForUser(activeUser.id)
                for (order in pendingOrders) {
                    if (order.isSandbox && !(activeUser.isAdmin && settings.paymentSandboxEnabled)) {
                        continue
                    }
                    verifyTonGramOrder(order)
                }
            } catch (_: Throwable) {
            }
            try {
                val paidStarOrders = PostgresDbManager.claimUncelebratedPaidStarsOrders(activeUser.id)
                if (paidStarOrders.isNotEmpty()) {
                    val paidStar = paidStarOrders.first()
                    _activePendingStarsOrder.value = null
                    _showStarsCodeDialog.value = false
                    if (paidStar.isBackgroundOrder()) {
                        refreshShopBackgrounds(includeInactive = activeUser.isAdmin)
                    }
                    withContext(Dispatchers.Main.immediate) {
                        _pendingPaymentCelebration.value = PaymentCelebrationData(
                            currency = PaymentCurrency.STARS,
                            starsAmount = paidStar.starsAmount,
                            role = PaymentCelebrationRole.SELF_PURCHASE,
                            bonusCoins = 0
                        )
                    }
                } else {
                    val pendingStar = PostgresDbManager.getActivePendingStarsOrderForUser(activeUser.id)
                    if (_activePendingStarsOrder.value != pendingStar) {
                        _activePendingStarsOrder.value = pendingStar
                    }
                }
            } catch (_: Throwable) {
            }
            try {
                refreshCurrentUser(force = true)
            } catch (_: Throwable) {
            }
            val latestUser = _currentUser.value ?: activeUser
            syncDeviceNotificationsForUser(latestUser)
        }
    }

    suspend fun pollNotificationsOnlyBackground() {
        val current = _currentUser.value ?: return
        if (current.id <= 0 || current.isCurrentlyBanned() || !hasActiveNetwork()) return
        globalPaymentPollMutex.withLock {
            val activeUser = _currentUser.value ?: return@withLock
            if (activeUser.id <= 0 || activeUser.isCurrentlyBanned() || !hasActiveNetwork()) return@withLock
            val latestUser = try {
                PostgresDbManager.getUserById(activeUser.id)?.also { fresh ->
                    withContext(Dispatchers.Main.immediate) {
                        saveSession(fresh, markFreshSync = false)
                    }
                } ?: activeUser
            } catch (_: Throwable) {
                activeUser
            }
            if (latestUser.isCurrentlyBanned()) return@withLock
            syncDeviceNotificationsForUser(latestUser)
        }
    }

    private suspend fun syncDeviceNotificationsForUser(latestUser: User) {
        // 1) Staff: New support complaints ("новая жалоба | <count>")
        try {
            if (latestUser.canAnswerSupportTickets() && latestUser.notifySupportApp) {
                val key = "last_notified_support_id_${latestUser.id}"
                val lastId = prefs.getInt(key, -1)
                val snap = PostgresSupportDao.fetchSupportNotifySnapshot(
                    actorId = latestUser.id,
                    isAdmin = latestUser.isAdmin,
                    sinceTicketId = lastId.coerceAtLeast(0)
                )
                if (snap != null) {
                    if (lastId < 0) {
                        prefs.edit().putInt(key, snap.maxTicketId).apply()
                    } else if (snap.maxTicketId > lastId) {
                        prefs.edit().putInt(key, snap.maxTicketId).apply()
                        if (snap.hasNewVisibleTicket) {
                            com.example.util.AppNotificationHelper.showSupportComplaintNotification(
                                context = context,
                                unreviewedCount = snap.unreviewedCount.coerceAtLeast(1)
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // 2) Author ONLY: Own complaint taken IN_REVIEW or given a verdict (APPROVED/REJECTED/TECH_SECTION)
        try {
            if (latestUser.notifySupportApp) {
                val myStatusKey = "my_ticket_statuses_json_${latestUser.id}"
                val rawPrev = prefs.getString(myStatusKey, null)
                val myTickets = PostgresSupportDao.fetchMyTicketStatusesForNotify(latestUser.id)
                if (myTickets != null) {
                    if (rawPrev == null) {
                        val initObj = JSONObject()
                        myTickets.forEach { initObj.put(it.ticketId.toString(), it.status.name) }
                        prefs.edit().putString(myStatusKey, initObj.toString()).apply()
                    } else {
                        val prevObj = try { JSONObject(rawPrev) } catch (_: Throwable) { JSONObject() }
                        val nextObj = JSONObject()
                        for (item in myTickets) {
                            val idStr = item.ticketId.toString()
                            nextObj.put(idStr, item.status.name)
                            val prevStatusName = if (prevObj.has(idStr)) prevObj.optString(idStr, "") else ""
                            if (item.status != SupportTicketStatus.PENDING &&
                                prevStatusName != item.status.name
                            ) {
                                com.example.util.AppNotificationHelper.showMyComplaintStatusNotification(
                                    context = context,
                                    ticketId = item.ticketId,
                                    status = item.status
                                )
                            }
                        }
                        prefs.edit().putString(myStatusKey, nextObj.toString()).apply()
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // 3) Direct messages from Admin (ADMIN_MESSAGE)
        try {
            val adminMsgKey = "last_notified_admin_msg_id_${latestUser.id}"
            val lastAdminMsgId = prefs.getInt(adminMsgKey, -1)
            val unseenAdminNotices = PostgresDbManager.getUnseenUserNotices(latestUser.id)
                .filter { it.type == UserNoticeType.ADMIN_MESSAGE }
            val maxNoticeId = unseenAdminNotices.maxOfOrNull { it.id } ?: 0
            if (lastAdminMsgId < 0) {
                prefs.edit().putInt(adminMsgKey, maxNoticeId).apply()
            } else if (maxNoticeId > lastAdminMsgId) {
                prefs.edit().putInt(adminMsgKey, maxNoticeId).apply()
                for (notice in unseenAdminNotices.filter { it.id > lastAdminMsgId }) {
                    com.example.util.AppNotificationHelper.showAdminDirectNoticeNotification(
                        context = context,
                        noticeId = notice.id,
                        title = notice.title,
                        issuerName = notice.issuedByName
                    )
                }
            }
        } catch (_: Throwable) {
        }
    }

    // --- Telegram Stars Payments ---

    fun openStarsCodeDialog() {
        if (_activePendingStarsOrder.value != null) {
            _showStarsCodeDialog.value = true
        }
    }

    fun dismissStarsCodeDialog() {
        _showStarsCodeDialog.value = false
    }

    suspend fun createOrReuseStarsOrderForPremium(planDays: Int): Result<StarsOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val settings = getFreshSystemSettings()
        if (settings.payStarsDisabledApk) {
            return Result.failure(Exception("Оплата через Telegram Stars в приложении отключена администратором"))
        }
        val itemKind = if (planDays == 10) StarsConstants.ITEM_PREMIUM_10 else StarsConstants.ITEM_PREMIUM_30
        val starsAmount = if (planDays == 10) settings.effective10dStars() else settings.effective30dStars()
        val res = PostgresDbManager.createOrReuseStarsOrder(
            buyerUserId = user.id,
            buyerLogin = user.login.ifBlank { user.effectiveChatUsername },
            itemKind = itemKind,
            planDays = planDays,
            coinsAmount = 0,
            targetBackgroundId = 0,
            starsAmount = starsAmount,
            planTier = SubscriptionTier.ULTRA.name
        )
        res.onSuccess { order ->
            _activePendingStarsOrder.value = order
            _showStarsCodeDialog.value = true
        }
        return res
    }

    suspend fun createOrReuseStarsOrderForSubscription(tier: SubscriptionTier, months: Int): Result<StarsOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val settings = getFreshSystemSettings()
        if (settings.payStarsDisabledApk) {
            return Result.failure(Exception("Оплата через Telegram Stars в приложении отключена администратором"))
        }
        val targetTier = if (tier == SubscriptionTier.NONE) SubscriptionTier.PLUS else tier
        val safeMonths = when (months) {
            3 -> 3
            6 -> 6
            else -> 1
        }
        val planDays = safeMonths * 30
        val tierCfg = settings.parsedSubscriptionConfig().forTier(targetTier)
        val rubPrice = tierCfg.priceRubForMonths(safeMonths)
        if (rubPrice <= 0.0) {
            return Result.failure(Exception("Цена подписки ${targetTier.displayName} не настроена"))
        }
        val starsAmount = StarsConstants.starsFromRubCeil(rubPrice)
        val itemKind = StarsConstants.subscriptionItemKind(targetTier, safeMonths)
        val res = PostgresDbManager.createOrReuseStarsOrder(
            buyerUserId = user.id,
            buyerLogin = user.login.ifBlank { user.effectiveChatUsername },
            itemKind = itemKind,
            planDays = planDays,
            coinsAmount = 0,
            targetBackgroundId = 0,
            starsAmount = starsAmount,
            planTier = targetTier.name
        )
        res.onSuccess { order ->
            _activePendingStarsOrder.value = order
            _showStarsCodeDialog.value = true
        }
        return res
    }

    suspend fun createOrReuseStarsOrderForCoins(starsAmount: Int): Result<StarsOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (starsAmount <= 0) return Result.failure(Exception("Укажите количество звёзд больше 0"))
        val settings = getFreshSystemSettings()
        if (settings.payStarsDisabledApk) {
            return Result.failure(Exception("Оплата через Telegram Stars в приложении отключена администратором"))
        }
        val coinsAmount = StarsConstants.coinsFromStars(starsAmount, settings.coinsPerStar)
        if (coinsAmount <= 0) return Result.failure(Exception("Слишком маленькая сумма звёзд"))
        val res = PostgresDbManager.createOrReuseStarsOrder(
            buyerUserId = user.id,
            buyerLogin = user.login.ifBlank { user.effectiveChatUsername },
            itemKind = StarsConstants.ITEM_COINS,
            planDays = 0,
            coinsAmount = coinsAmount,
            targetBackgroundId = 0,
            starsAmount = starsAmount
        )
        res.onSuccess { order ->
            _activePendingStarsOrder.value = order
            _showStarsCodeDialog.value = true
        }
        return res
    }

    suspend fun createOrReuseStarsOrderForBackground(bg: ProfileBackgroundItem): Result<StarsOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (getFreshSystemSettings().payStarsDisabledApk) {
            return Result.failure(Exception("Оплата через Telegram Stars в приложении отключена администратором"))
        }
        if (!bg.isVisibleInStorefront()) return Result.failure(Exception("Фон пока недоступен в магазине"))
        if (bg.isOwned) return Result.failure(Exception("Фон уже есть в вашей коллекции"))
        if (bg.isLimited() && bg.isExpired()) return Result.failure(Exception("Срок продажи лимитного фона истёк"))
        if (bg.isLimited() && bg.isSoldOut()) return Result.failure(Exception("Лимитный тираж фона раскуплен"))
        val starsAmount = bg.effectiveStarsPrice()
        if (!bg.supportsStarsPurchase() || starsAmount <= 0) {
            return Result.failure(Exception("Для этого фона не задана цена в звёздах ⭐"))
        }
        val res = PostgresDbManager.createOrReuseStarsOrder(
            buyerUserId = user.id,
            buyerLogin = user.login.ifBlank { user.effectiveChatUsername },
            itemKind = StarsConstants.ITEM_BACKGROUND,
            planDays = 0,
            coinsAmount = 0,
            targetBackgroundId = bg.id,
            starsAmount = starsAmount
        )
        res.onSuccess { order ->
            _activePendingStarsOrder.value = order
            _showStarsCodeDialog.value = true
        }
        return res
    }

    suspend fun cancelActiveStarsOrder(): Result<Unit> {
        val user = _currentUser.value ?: return Result.success(Unit)
        val active = _activePendingStarsOrder.value ?: return Result.success(Unit)
        val res = PostgresDbManager.cancelStarsOrder(user.id, active.id)
        res.onSuccess {
            _activePendingStarsOrder.value = null
            _showStarsCodeDialog.value = false
        }
        return res
    }

    // --- Referral Program ---

    suspend fun applyReferralCode(rawCode: String): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val fp = DeviceFingerprintHelper.collect(context)
        val res = PostgresDbManager.applyReferralCode(current.id, rawCode, fp)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
                _pendingPostRegistrationReferral.value = false
            }
        }
        return res
    }

    suspend fun refreshReferralSummary(): Result<ReferralSummary> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresDbManager.processAndGetReferralSummary(current.id)
        res.onSuccess { summary ->
            _referralSummary.value = summary
            refreshCurrentUser(force = true)
        }
        return res
    }

    suspend fun adminSetUserStreakDays(
        adminUser: User,
        targetUserId: Int,
        streakDays: Int
    ): Result<User> {
        if (!adminUser.isAdmin) {
            return Result.failure(Exception("Изменение серии дней доступно только администратору"))
        }
        val res = PostgresDbManager.adminSetUserStreakDays(
            targetUserId = targetUserId,
            streakDays = streakDays,
            actorName = adminUser.fullName.ifBlank { adminUser.login }
        )
        res.onSuccess { updated ->
            if (_currentUser.value?.id == updated.id) {
                withContext(Dispatchers.Main.immediate) {
                    saveSession(updated)
                }
            }
        }
        return res
    }

    // --- Quick Profile Styling, Privacy, Blacklist & Profile Backgrounds Shop ---

    suspend fun updateOwnAvatarAccent(avatarAccent: String): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresDbManager.updateUserAvatarAccent(current.id, avatarAccent)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun updateOwnNickColors(nickColor1: String, nickColor2: String): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresDbManager.updateUserNickColors(current.id, nickColor1, nickColor2)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun updateOwnPrivacySettings(
        privacyMessages: MessagePrivacyPolicy,
        privacyOnline: OnlinePrivacyPolicy,
        newPassword: String? = null
    ): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresDbManager.updateUserPrivacySettings(
            userId = current.id,
            privacyMessages = privacyMessages,
            privacyOnline = privacyOnline,
            newPassword = newPassword
        )
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun updateOwnNotificationPrefs(
        notifySupportApp: Boolean? = null,
        notifyChatsApp: Boolean? = null,
        notifySupportTg: Boolean? = null,
        notifyChatsTg: Boolean? = null
    ): Result<User> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresDbManager.updateUserNotificationPrefs(
            userId = current.id,
            notifySupportApp = notifySupportApp,
            notifyChatsApp = notifyChatsApp,
            notifySupportTg = notifySupportTg,
            notifyChatsTg = notifyChatsTg
        )
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun blockMessengerUser(targetUserId: Int): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.blockUser(current.id, targetUserId)
    }

    suspend fun unblockMessengerUser(targetUserId: Int): Result<Unit> {
        val current = _currentUser.value ?: return Result.failure(Exception("Требуется вход"))
        return PostgresMessengerDao.unblockUser(current.id, targetUserId)
    }

    suspend fun getBlockedUsers(): List<BlockedUserSummary> {
        val current = _currentUser.value ?: return emptyList()
        if (!hasActiveNetwork()) return emptyList()
        return PostgresMessengerDao.getBlockedUsers(current.id)
    }

    suspend fun isUserBlockedByMe(otherUserId: Int): Boolean {
        val current = _currentUser.value ?: return false
        if (!hasActiveNetwork() || otherUserId <= 0) return false
        return PostgresMessengerDao.isUserBlockedByMe(current.id, otherUserId)
    }

    suspend fun getMessengerUserProfile(targetUserId: Int): User? {
        val viewerId = _currentUser.value?.id ?: 0
        if (!hasActiveNetwork() || targetUserId <= 0) return null
        return PostgresMessengerDao.getUserByIdForViewer(viewerId, targetUserId)
    }

    private fun restoreCachedShopBackgrounds() {
        try {
            val json = synchronized(cacheFileLock) {
                if (!shopBackgroundsFile.exists()) return
                shopBackgroundsFile.readText()
            }
            if (json.isBlank()) return
            val arr = JSONArray(json)
            val parsed = mutableListOf<ProfileBackgroundItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", 0)
                if (id <= 0) continue
                val kind = BackgroundKind.fromString(obj.optString("kind", "STATIC"))
                val item = ProfileBackgroundItem(
                    id = id,
                    title = obj.optString("title", ""),
                    kind = kind,
                    isAnimated = obj.optBoolean("isAnimated", kind == BackgroundKind.ANIMATED),
                    isLimited = obj.optBoolean("isLimited", kind == BackgroundKind.LIMITED),
                    mimeType = obj.optString("mimeType", "image/jpeg"),
                    mediaBase64 = obj.optString("mediaBase64", ""),
                    priceRub = obj.optDouble("priceRub", 0.0),
                    priceCoins = obj.optInt("priceCoins", 0),
                    priceStars = obj.optInt("priceStars", 0),
                    discountPercent = obj.optInt("discountPercent", 0).coerceIn(0, 99),
                    maxQuantity = obj.optInt("maxQuantity", -1).takeIf { it > 0 },
                    soldCount = obj.optInt("soldCount", 0),
                    earnedRub = obj.optDouble("earnedRub", 0.0),
                    spentCoins = obj.optInt("spentCoins", 0),
                    earnedStars = obj.optInt("earnedStars", 0),
                    expiresAtEpochMs = obj.optLong("expiresAtEpochMs", -1L).takeIf { it > 0L },
                    publishAtEpochMs = obj.optLong("publishAtEpochMs", -1L).takeIf { it > 0L },
                    isActive = obj.optBoolean("isActive", true),
                    isOwned = obj.optBoolean("isOwned", false),
                    createdAt = obj.optString("createdAt", "")
                )
                parsed.add(item)
                backgroundByIdCache[item.id] = item
            }
            if (parsed.isNotEmpty()) {
                _shopBackgrounds.value = parsed
            }
        } catch (_: Throwable) {
        }
    }

    private fun cacheShopBackgrounds(list: List<ProfileBackgroundItem>) {
        list.forEach { backgroundByIdCache[it.id] = it }
        _shopBackgrounds.value = list
        try {
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("kind", item.kind.name)
                        put("isAnimated", item.isAnimated)
                        put("isLimited", item.isLimited)
                        put("mimeType", item.mimeType)
                        put("mediaBase64", item.mediaBase64)
                        put("priceRub", item.priceRub)
                        put("priceCoins", item.priceCoins)
                        put("priceStars", item.priceStars)
                        put("discountPercent", item.discountPercent)
                        put("maxQuantity", item.maxQuantity ?: -1)
                        put("soldCount", item.soldCount)
                        put("earnedRub", item.earnedRub)
                        put("spentCoins", item.spentCoins)
                        put("earnedStars", item.earnedStars)
                        put("expiresAtEpochMs", item.expiresAtEpochMs ?: -1L)
                        put("publishAtEpochMs", item.publishAtEpochMs ?: -1L)
                        put("isActive", item.isActive)
                        put("isOwned", item.isOwned)
                        put("createdAt", item.createdAt)
                    }
                )
            }
            synchronized(cacheFileLock) {
                shopBackgroundsFile.writeText(arr.toString())
            }
        } catch (_: Throwable) {
        }
    }

    internal fun seedShopBackgroundsForTest(items: List<ProfileBackgroundItem>) {
        items.forEach { backgroundByIdCache[it.id] = it }
        _shopBackgrounds.value = items
    }

    fun resolveBackgroundById(bgId: Int): ProfileBackgroundItem? {
        if (bgId <= 0) return null
        return backgroundByIdCache[bgId] ?: _shopBackgrounds.value.firstOrNull { it.id == bgId }
    }

    suspend fun fetchAndCacheBackgroundIfNeeded(bgId: Int): ProfileBackgroundItem? {
        if (bgId <= 0) return null
        resolveBackgroundById(bgId)?.let { return it }
        if (!hasActiveNetwork()) return null
        val viewerId = _currentUser.value?.id ?: 0
        val fetched = PostgresShopDao.getBackgroundById(bgId, viewerId) ?: return null
        backgroundByIdCache[fetched.id] = fetched
        val currentList = _shopBackgrounds.value
        if (currentList.none { it.id == fetched.id }) {
            _shopBackgrounds.value = currentList + fetched
        }
        return fetched
    }

    suspend fun refreshShopBackgrounds(includeInactive: Boolean = _currentUser.value?.isAdmin == true): List<ProfileBackgroundItem> {
        if (!hasActiveNetwork()) return _shopBackgrounds.value
        val viewerId = _currentUser.value?.id ?: 0
        val list = PostgresShopDao.getShopBackgroundCatalog(viewerId, includeInactive = includeInactive)
        if (list.isNotEmpty() || PostgresDbManager.connectionStatus.value.isConnected) {
            cacheShopBackgrounds(list)
        }
        return list
    }

    suspend fun adminCreateShopBackground(
        title: String,
        kind: BackgroundKind,
        mimeType: String,
        mediaBase64: String,
        priceRub: Double,
        priceCoins: Int,
        maxQuantity: Int? = null,
        expiresAtEpochMs: Long? = null,
        isAnimated: Boolean = (kind == BackgroundKind.ANIMATED),
        isLimited: Boolean = (kind == BackgroundKind.LIMITED),
        priceStars: Int = 0,
        discountPercent: Int = 0,
        publishAtEpochMs: Long? = null
    ): Result<ProfileBackgroundItem> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.adminCreateBackground(
            actor = actor,
            title = title,
            kind = kind,
            mimeType = mimeType,
            mediaBase64 = mediaBase64,
            priceRub = priceRub,
            priceCoins = priceCoins,
            maxQuantity = maxQuantity,
            expiresAtEpochMs = expiresAtEpochMs,
            isAnimated = isAnimated,
            isLimited = isLimited,
            priceStars = priceStars,
            discountPercent = discountPercent,
            publishAtEpochMs = publishAtEpochMs
        )
        res.onSuccess { created ->
            cacheShopBackgrounds(listOf(created) + _shopBackgrounds.value.filterNot { it.id == created.id })
        }
        return res
    }

    suspend fun adminUpdateShopBackground(
        bgId: Int,
        title: String,
        mimeType: String? = null,
        mediaBase64: String? = null,
        isAnimated: Boolean,
        isLimited: Boolean,
        priceRub: Double,
        priceCoins: Int,
        priceStars: Int,
        discountPercent: Int,
        maxQuantity: Int?,
        expiresAtEpochMs: Long?,
        publishAtEpochMs: Long?
    ): Result<ProfileBackgroundItem> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.adminUpdateBackground(
            actor = actor,
            bgId = bgId,
            title = title,
            mimeType = mimeType,
            mediaBase64 = mediaBase64,
            isAnimated = isAnimated,
            isLimited = isLimited,
            priceRub = priceRub,
            priceCoins = priceCoins,
            priceStars = priceStars,
            discountPercent = discountPercent,
            maxQuantity = maxQuantity,
            expiresAtEpochMs = expiresAtEpochMs,
            publishAtEpochMs = publishAtEpochMs
        )
        res.onSuccess { updated ->
            backgroundByIdCache[updated.id] = updated
            cacheShopBackgrounds(_shopBackgrounds.value.map { if (it.id == updated.id) updated else it })
        }
        return res
    }

    suspend fun adminSetShopBackgroundVisibility(bgId: Int, isActive: Boolean): Result<ProfileBackgroundItem> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.adminSetBackgroundVisibility(actor, bgId, isActive)
        res.onSuccess { updated ->
            backgroundByIdCache[updated.id] = updated
            cacheShopBackgrounds(_shopBackgrounds.value.map { if (it.id == updated.id) updated else it })
        }
        return res
    }

    suspend fun adminDeleteShopBackground(bgId: Int): Result<Unit> =
        adminSetShopBackgroundVisibility(bgId, isActive = false).map { Unit }

    suspend fun adminGrantBackgroundToUser(targetUserId: Int, bgId: Int): Result<ProfileBackgroundItem> {
        val actor = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.adminGrantBackgroundToUser(actor, targetUserId, bgId)
        res.onSuccess { granted ->
            if (targetUserId == actor.id) {
                val updated = granted.copy(isOwned = true)
                backgroundByIdCache[updated.id] = updated
                val next = _shopBackgrounds.value.map { if (it.id == updated.id) updated else it }
                cacheShopBackgrounds(if (next.any { it.id == updated.id }) next else listOf(updated) + next)
            }
        }
        return res
    }

    suspend fun buyShopBackgroundWithCoins(bgId: Int): Result<ProfileBackgroundItem> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        if (getFreshSystemSettings().payCoinsDisabledApk) {
            return Result.failure(Exception("Оплата монетами в приложении отключена администратором"))
        }
        val res = PostgresShopDao.buyBackgroundWithCoins(user.id, bgId)
        return res.map { (updatedUser, updatedBg) ->
            backgroundByIdCache[updatedBg.id] = updatedBg
            val nextList = _shopBackgrounds.value.map { if (it.id == updatedBg.id) updatedBg else it }
            cacheShopBackgrounds(if (nextList.any { it.id == updatedBg.id }) nextList else listOf(updatedBg) + nextList)
            withContext(Dispatchers.Main.immediate) {
                saveSession(updatedUser)
                _pendingPaymentCelebration.value = PaymentCelebrationData(
                    currency = PaymentCurrency.COINS,
                    coinsAmount = updatedBg.effectiveCoinsPrice(),
                    role = PaymentCelebrationRole.SELF_PURCHASE,
                    bonusCoins = 0
                )
            }
            updatedBg
        }
    }

    suspend fun createBackgroundTonOrder(
        bg: ProfileBackgroundItem,
        isSandbox: Boolean = false
    ): Result<CryptoOrder> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        var settings = getFreshSystemSettings()
        if (settings.payGramDisabledApk) {
            return Result.failure(Exception("Оплата через GRAM в приложении отключена администратором"))
        }
        if (!bg.isVisibleInStorefront()) return Result.failure(Exception("Этот фон пока недоступен в магазине"))
        if (bg.isOwned) return Result.failure(Exception("Фон уже в вашей коллекции"))
        val rubPrice = bg.effectiveRubPrice()
        if (!bg.supportsRubPurchase() || rubPrice <= 0.0) return Result.failure(Exception("Для этого фона не задана цена в ₽"))
        if (bg.isLimited() && bg.isExpired()) return Result.failure(Exception("Срок продажи лимитного фона истёк"))
        if (bg.isLimited() && bg.isSoldOut()) return Result.failure(Exception("Лимитный тираж фона раскуплен"))

        if (isSandbox && !(user.isAdmin && settings.paymentSandboxEnabled)) {
            return Result.failure(Exception("Песочница отключена в спец.действиях или недоступна"))
        }
        if (settings.gramRubRate < 20.0) {
            syncLiveMarketGramRate(force = true)
            settings = _systemSettings.value
        }
        val wallet = if (isSandbox) {
            TonConstants.SANDBOX_WALLET_ADDRESS
        } else {
            settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }
        }
        val gramAmount = PremiumPricingCalculator.gramFromRub(rubPrice, settings.gramRubRate)
        if (gramAmount <= 0.0) {
            return Result.failure(Exception("Не удалось рассчитать сумму в GRAM"))
        }
        return PostgresDbManager.createOrReuseCryptoOrder(
            buyerUserId = user.id,
            planDays = 0,
            walletAddress = wallet,
            amountGram = gramAmount,
            expectedRub = rubPrice,
            discountPercent = bg.effectiveDiscountPercent(),
            isSandbox = isSandbox,
            orderKind = TonConstants.ORDER_KIND_BACKGROUND,
            coinsAmount = 0,
            targetBackgroundId = bg.id
        )
    }

    suspend fun equipProfileBackground(bgId: Int, crops: BackgroundPlacementCrops): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.equipProfileBackground(user.id, bgId, crops.toJson())
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun unequipProfileBackground(): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.unequipProfileBackground(user.id)
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun updateProfileBackgroundCrops(crops: BackgroundPlacementCrops): Result<User> {
        val user = _currentUser.value ?: return Result.failure(Exception("Требуется авторизация"))
        val res = PostgresShopDao.updateBackgroundCrops(user.id, crops.toJson())
        res.onSuccess { updated ->
            withContext(Dispatchers.Main.immediate) {
                saveSession(updated)
            }
        }
        return res
    }

    suspend fun getBotWebSuperAdminUsername(actor: User): String? {
        if (!actor.isAdmin || !hasActiveNetwork()) return null
        return PostgresDbManager.getBotWebSuperAdminUsername()
    }

    suspend fun updateBotWebSuperAdminCredentials(
        actor: User,
        newUsername: String,
        newPassword: String
    ): Result<String> {
        if (!actor.isAdmin) {
            return Result.failure(Exception("Только администратор может менять логин и пароль супер-админа"))
        }
        val res = PostgresDbManager.upsertBotWebSuperAdminCredentials(
            newUsername = newUsername,
            newPassword = newPassword
        )
        markConnectionResult(res.isSuccess)
        return res
    }
}
