package com.example.data.db

import android.util.Log
import com.example.data.model.AiChatSession
import com.example.data.model.AiChatSummary
import com.example.data.model.AiResponseMode
import com.example.data.model.ChatPaymentRequest
import com.example.data.model.CryptoOrder
import com.example.data.model.DeviceFingerprint
import com.example.data.model.MaterialItem
import com.example.data.model.MaterialViewAudit
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileChangeAudit
import com.example.data.model.ReferralEntry
import com.example.data.model.ReferralSummary
import com.example.data.model.SandboxDepositReceipt
import com.example.data.model.StarsConstants
import com.example.data.model.StarsOrder
import com.example.data.model.StreakAndReferralEconomics
import com.example.data.model.SubscriptionTier
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.TonWalletOverview
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import com.example.data.model.UserNotification
import com.example.data.model.UserOnlineSession
import com.example.data.model.UserPermissions
import com.example.data.model.UserRole
import com.example.data.model.UserWarning
import com.example.data.network.ResilientDnsResolver
import com.example.data.network.TonGramService
import com.example.util.EntryGeoAndWifiTelemetry
import com.example.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketException

data class DbConnectionStatus(
    val isConnected: Boolean = false,
    val lastError: String? = null,
    val userCount: Int? = null
)

data class MaterialAttachmentsPayload(
    val materialBase64: String? = null,
    val answerBase64: String? = null
)

data class StreakSyncOutcome(
    val user: User,
    val unlockedMilestoneDay: Int? = null,
    val streakBonusCoinsAwarded: Int = 0
)

data class TgAuthRequest(
    val id: Int = 0,
    val token: String = "",
    val code1: String = "",
    val code2: String = "",
    val mode: String = "AUTO",
    val status: String = "PENDING",
    val tgUserId: Long = 0L,
    val tgUsername: String = "",
    val gdzUserId: Int = 0,
    val gdzLogin: String = ""
) {
    val isConfirmed: Boolean get() = status.equals("CONFIRMED", ignoreCase = true)
    val isExpired: Boolean get() = status.equals("EXPIRED", ignoreCase = true)
    val isDeclined: Boolean get() = status.equals("DECLINED", ignoreCase = true) || status.equals("CANCELLED", ignoreCase = true)
    val isRegistration: Boolean get() = mode.equals("REGISTER", ignoreCase = true)
}

/**
 * PostgreSQL manager connected to Aiven Cloud via Android-native PgWireClient.
 * Uses non-standard table and column names with the `banka_` prefix
 * so it safely coexists with other applications in the same database:
 *
 * - banka_profiles_vault (аккаунты пользователей):
 *     rec_uid, entry_tag (login), cipher_key (password), title_first (firstName),
 *     title_last (lastName), cohort_code (class), rank_badge (role),
 *     vip_flag (isPremium), vault_tokens (coins), last_bonus_day, joined_stamp
 *
 * - banka_study_archive (материалы уроков и ГДЗ):
 *     arc_uid, creator_uid, creator_label, cohort_code, discipline_tag (subject),
 *     task_kind (workType), bucket_kind (category), lesson_day (dateFor),
 *     vip_only (isPremium), heading_txt (title), notes_body (description),
 *     blob_title (fileName), blob_mime (fileType), blob_payload (base64), posted_stamp
 *
 * - banka_activity_trace (история просмотров материалов):
 *     trace_uid, viewer_uid, viewer_label, arc_ref_uid, arc_heading,
 *     discipline_tag, task_kind, cohort_code, seen_stamp
 */
object PostgresDbManager {
    private const val TAG = "PostgresDbManager"

    private const val DB_HOST = "youme-krossmag.l.aivencloud.com"
    private const val DB_PORT = 25520
    private const val DB_NAME = "defaultdb"
    private const val DB_USER = "avnadmin"
    private const val DB_PASS = "REPLACE_AIVEN_PASSWORD"

    internal const val TBL_USERS = "banka_profiles_vault"
    internal const val TBL_MATERIALS = "banka_study_archive"
    private const val TBL_VIEWS = "banka_activity_trace"
    private const val TBL_AI_CHATS = "banka_ai_chats"
    private const val TBL_PROFILE_CHANGES = "banka_profile_changes"
    private const val TBL_WARNINGS = "banka_user_warnings"
    internal const val TBL_NOTICES = "banka_user_notices"
    private const val TBL_CONFIG = "banka_system_config"
    private const val TBL_USER_SESSIONS = "banka_user_sessions"
    internal const val TBL_SUPPORT_TICKETS = "banka_support_tickets"
    internal const val TBL_APP_UPDATES = "banka_app_updates"
    internal const val TBL_APP_UPDATE_CHUNKS = "banka_app_update_chunks"
    internal const val TBL_CHAT_ROOMS = "banka_chat_rooms"
    internal const val TBL_CHAT_MEMBERS = "banka_chat_members"
    internal const val TBL_CHAT_MESSAGES = "banka_chat_messages"
    internal const val TBL_CHAT_MSG_EDITS = "banka_chat_message_edits"
    internal const val TBL_CHAT_UNLOCKS = "banka_chat_unlocks"
    internal const val TBL_CRYPTO_ORDERS = "banka_crypto_orders"
    internal const val TBL_REFERRAL_LEDGER = "banka_referral_ledger"
    internal const val TBL_SANDBOX_TXS = "banka_ton_sandbox_txs"
    internal const val TBL_PAYMENT_REQUESTS = "banka_chat_payment_requests"
    internal const val TBL_CHAT_MSG_REACTIONS = "banka_chat_message_reactions"
    internal const val TBL_DIRECT_GEO_SHARES = "banka_direct_geo_shares"
    internal const val TBL_SHOP_BACKGROUNDS = "banka_shop_backgrounds"
    internal const val TBL_USER_BACKGROUNDS = "banka_user_backgrounds"
    internal const val TBL_USER_BLOCKS = "banka_user_blocks"
    internal const val TBL_STARS_ORDERS = "banka_stars_orders"
    internal const val TBL_BOT_USERS = "banka_bot_users"
    internal const val TBL_TG_AUTH_REQUESTS = "banka_tg_auth_requests"
    internal const val TBL_TG_LOGIN_ALERTS = "banka_tg_login_alerts"
    internal const val TBL_BOT_WEB_ADMINS = "banka_bot_web_admins"
    internal const val TBL_BOT_WEB_SESSIONS = "banka_bot_web_sessions"
    private const val ALL_BOT_WEB_PERMS_JSON = "[\"view_dashboard\",\"view_users\",\"view_chats\",\"send_dm\",\"broadcast\"]"

    internal const val USER_SELECT_COLS =
        "rec_uid, entry_tag, title_first, title_last, cohort_code, rank_badge, " +
        "vip_flag, COALESCE(NULLIF(subscription_tier, ''), CASE WHEN vip_flag THEN 'ULTRA' ELSE 'NONE' END) AS subscription_tier, " +
        "premium_until_ms, vault_tokens, COALESCE(ai_tokens_used, 0) AS ai_tokens_used, COALESCE(ai_tokens_bonus, 0) AS ai_tokens_bonus, " +
        "COALESCE(ai_tokens_period, '') AS ai_tokens_period, COALESCE(ai_photos_today, 0) AS ai_photos_today, COALESCE(ai_photos_date, '') AS ai_photos_date, " +
        "last_bonus_day, joined_stamp, profile_bio, avatar_accent, " +
        "COALESCE(nick_color_1, '') AS nick_color_1, COALESCE(nick_color_2, '') AS nick_color_2, guard_code, " +
        "ban_flag, ban_reason, ban_until_ms, perms_json, last_seen_at, chat_username, " +
        "COALESCE(avatar_b64, '') AS avatar_b64, COALESCE(hide_role_prefix, FALSE) AS hide_role_prefix, " +
        "COALESCE(streak_days, 0) AS streak_days, COALESCE(last_streak_date, '') AS last_streak_date, " +
        "COALESCE(today_active_sec, 0) AS today_active_sec, COALESCE(today_active_date, '') AS today_active_date, " +
        "COALESCE(streak_milestones_json, '') AS streak_milestones_json, COALESCE(last_streak_coin_date, '') AS last_streak_coin_date, " +
        "COALESCE(referral_code, '') AS referral_code, referred_by_uid, COALESCE(referred_at::TEXT, '') AS referred_at, " +
        "COALESCE(referral_4d_prem_paid, FALSE) AS referral_4d_prem_paid, COALESCE(referral_earned_coins, 0) AS referral_earned_coins, " +
        "COALESCE(device_model, '') AS device_model, COALESCE(device_custom_name, '') AS device_custom_name, " +
        "COALESCE(device_os, '') AS device_os, COALESCE(device_shell, '') AS device_shell, " +
        "last_gps_lat, last_gps_lon, last_gps_acc, COALESCE(last_gps_stamp::TEXT, '') AS last_gps_stamp, " +
        "COALESCE(last_wifi_ssid, '') AS last_wifi_ssid, COALESCE(wifi_history_json, '[]') AS wifi_history_json, " +
        "COALESCE(geo_request_nonce, 0) AS geo_request_nonce, COALESCE(geo_request_at::TEXT, '') AS geo_request_at, COALESCE(geo_request_by_uid, 0) AS geo_request_by_uid, " +
        "COALESCE(privacy_messages, 'EVERYONE') AS privacy_messages, COALESCE(privacy_online, 'EVERYONE') AS privacy_online, " +
        "COALESCE(active_bg_id, 0) AS active_bg_id, COALESCE(bg_crops_json, '') AS bg_crops_json, " +
        "COALESCE(tg_user_id, 0) AS tg_user_id, " +
        "COALESCE(notify_support_app, TRUE) AS notify_support_app, " +
        "COALESCE(notify_chats_app, TRUE) AS notify_chats_app, " +
        "COALESCE(notify_support_tg, TRUE) AS notify_support_tg, " +
        "COALESCE(notify_chats_tg, TRUE) AS notify_chats_tg, " +
        "(COALESCE(online_flag, FALSE) AND last_seen_at IS NOT NULL AND last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '75 seconds') AS is_online_now, " +
        "(SELECT COUNT(*) FROM $TBL_WARNINGS w WHERE w.target_uid = rec_uid) AS warn_cnt"

    @Volatile
    private var tablesInitialized = false
    @Volatile
    private var guardCodesBackfilled = false
    @Volatile
    private var referralCodesBackfilled = false
    private val schemaInitLock = Any()

    private val poolLock = Any()
    private val idlePool = ArrayDeque<PgWireClient>()
    private val maxPoolSize = 4

    private val _connectionStatus = MutableStateFlow(DbConnectionStatus())
    val connectionStatus: StateFlow<DbConnectionStatus> = _connectionStatus.asStateFlow()

    // Read-only memory cache for offline display fallback after initial load
    private val memoryUsers = java.util.Collections.synchronizedList(mutableListOf<User>())
    private val memoryMaterials = java.util.Collections.synchronizedList(mutableListOf<MaterialItem>())
    private val memoryViews = java.util.Collections.synchronizedList(mutableListOf<MaterialViewAudit>())
    private val memoryNotices = java.util.Collections.synchronizedList(mutableListOf<UserNotification>())

    private fun openFreshClient(): PgWireClient {
        val client = PgWireClient(
            host = DB_HOST,
            port = DB_PORT,
            database = DB_NAME,
            user = DB_USER,
            password = DB_PASS,
            sslRequired = true
        )
        client.connect()
        synchronized(schemaInitLock) {
            ensureTablesExist(client)
        }
        return client
    }

    private fun borrowClient(): Pair<PgWireClient, Boolean> {
        synchronized(poolLock) {
            while (idlePool.isNotEmpty()) {
                val candidate = idlePool.removeFirst()
                if (candidate.isAlive()) {
                    return candidate to true
                }
                try {
                    candidate.close()
                } catch (_: Throwable) {
                }
            }
        }
        return openFreshClient() to false
    }

    private fun releaseClient(client: PgWireClient, healthy: Boolean) {
        if (!healthy || !client.isAlive()) {
            try {
                client.close()
            } catch (_: Throwable) {
            }
            return
        }
        synchronized(poolLock) {
            if (idlePool.size < maxPoolSize) {
                idlePool.addLast(client)
            } else {
                try {
                    client.close()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun clearConnectionPool() {
        synchronized(poolLock) {
            while (idlePool.isNotEmpty()) {
                val client = idlePool.removeFirst()
                try {
                    client.close()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private inline fun <T> withConnection(block: (PgWireClient) -> T): T {
        val (initialClient, _) = borrowClient()
        var currentClient = initialClient
        var returnHealthy = true
        try {
            val result = block(currentClient)
            _connectionStatus.value = _connectionStatus.value.copy(
                isConnected = true,
                lastError = null
            )
            return result
        } catch (t: Throwable) {
            val isTransportFailure = t is IOException || t is SocketException
            if (isTransportFailure) {
                returnHealthy = false
                releaseClient(currentClient, healthy = false)
                clearConnectionPool()
                ResilientDnsResolver.rotateHostOrder(DB_HOST)
                val fresh = openFreshClient()
                currentClient = fresh
                returnHealthy = true
                try {
                    val result = block(fresh)
                    _connectionStatus.value = _connectionStatus.value.copy(
                        isConnected = true,
                        lastError = null
                    )
                    return result
                } catch (retryErr: Throwable) {
                    if (retryErr is IOException || retryErr is SocketException) {
                        returnHealthy = false
                    }
                    throw retryErr
                }
            }
            throw t
        } finally {
            releaseClient(currentClient, healthy = returnHealthy)
        }
    }

    internal inline fun <T> withDbConnection(block: (PgWireClient) -> T): T = withConnection(block)

    internal fun onDbError(t: Throwable): String = recordConnectionError(t)

    private fun recordConnectionError(t: Throwable): String {
        val msg = t.localizedMessage ?: t.javaClass.simpleName
        Log.e(TAG, "PostgreSQL error: $msg", t)
        _connectionStatus.value = _connectionStatus.value.copy(
            isConnected = false,
            lastError = msg
        )
        return msg
    }

    private const val GUARD_LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val GUARD_DIGITS = "0123456789"

    fun generateRandomSecurityCode(): String {
        val l1 = GUARD_LETTERS[kotlin.random.Random.nextInt(GUARD_LETTERS.length)]
        val l2 = GUARD_LETTERS[kotlin.random.Random.nextInt(GUARD_LETTERS.length)]
        val d1 = GUARD_DIGITS[kotlin.random.Random.nextInt(GUARD_DIGITS.length)]
        val d2 = GUARD_DIGITS[kotlin.random.Random.nextInt(GUARD_DIGITS.length)]
        val l3 = GUARD_LETTERS[kotlin.random.Random.nextInt(GUARD_LETTERS.length)]
        return "$l1$l2$d1$d2$l3"
    }

    private fun allocateUniqueGuardCode(client: PgWireClient): String {
        repeat(30) {
            val candidate = generateRandomSecurityCode()
            val exists = client.execute(
                "SELECT 1 FROM $TBL_USERS WHERE guard_code = $1 LIMIT 1;",
                listOf(candidate)
            )
            if (exists.rows.isEmpty()) {
                return candidate
            }
        }
        throw IllegalStateException("Не удалось сгенерировать уникальный защитный код")
    }

    private fun ensureUserHasGuardCode(client: PgWireClient, userId: Int, currentCode: String?): String {
        val clean = currentCode?.trim()?.uppercase().orEmpty()
        if (clean.length == 5) return clean
        val generated = allocateUniqueGuardCode(client)
        client.execute(
            "UPDATE $TBL_USERS SET guard_code = $1 WHERE rec_uid = $2 AND (guard_code IS NULL OR guard_code = '');",
            listOf(generated, userId)
        )
        val verify = client.execute(
            "SELECT guard_code FROM $TBL_USERS WHERE rec_uid = $1;",
            listOf(userId)
        )
        return (verify.rows.firstOrNull()?.getString("guard_code") ?: generated).trim().uppercase()
    }

    private fun backfillMissingGuardCodes(client: PgWireClient) {
        if (guardCodesBackfilled) return
        val missing = client.execute(
            "SELECT rec_uid FROM $TBL_USERS WHERE guard_code IS NULL OR guard_code = '';"
        )
        for (row in missing.rows) {
            val uid = row.getInt("rec_uid")
            if (uid > 0) {
                ensureUserHasGuardCode(client, uid, null)
            }
        }
        guardCodesBackfilled = true
    }

    fun generateRandomReferralCode(): String {
        return kotlin.random.Random.nextInt(1_000_000, 10_000_000).toString()
    }

    private fun allocateUniqueReferralCode(client: PgWireClient): String {
        repeat(40) {
            val candidate = generateRandomReferralCode()
            val exists = client.execute(
                "SELECT 1 FROM $TBL_USERS WHERE referral_code = $1 LIMIT 1;",
                listOf(candidate)
            )
            if (exists.rows.isEmpty()) {
                return candidate
            }
        }
        throw IllegalStateException("Не удалось сгенерировать уникальный реферальный код")
    }

    private fun ensureUserHasReferralCode(client: PgWireClient, userId: Int, currentCode: String?): String {
        val clean = currentCode?.trim().orEmpty()
        if (clean.length == 7 && clean.all { it.isDigit() }) return clean
        val generated = allocateUniqueReferralCode(client)
        client.execute(
            "UPDATE $TBL_USERS SET referral_code = $1 WHERE rec_uid = $2 AND (referral_code IS NULL OR referral_code = '');",
            listOf(generated, userId)
        )
        val verify = client.execute(
            "SELECT referral_code FROM $TBL_USERS WHERE rec_uid = $1;",
            listOf(userId)
        )
        return (verify.rows.firstOrNull()?.getString("referral_code") ?: generated).trim()
    }

    private fun backfillMissingReferralCodes(client: PgWireClient) {
        if (referralCodesBackfilled) return
        val missing = client.execute(
            "SELECT rec_uid FROM $TBL_USERS WHERE referral_code IS NULL OR referral_code = '';"
        )
        for (row in missing.rows) {
            val uid = row.getInt("rec_uid")
            if (uid > 0) {
                ensureUserHasReferralCode(client, uid, null)
            }
        }
        referralCodesBackfilled = true
    }

    private fun ensureTablesExist(client: PgWireClient) {
        if (tablesInitialized) return
        // Fast read-only check: avoids taking ACCESS EXCLUSIVE locks via ALTER TABLE on every launch
        val checkRes = client.execute(
            """
            SELECT (
                to_regclass('$TBL_USERS') IS NOT NULL
                AND to_regclass('$TBL_MATERIALS') IS NOT NULL
                AND to_regclass('$TBL_VIEWS') IS NOT NULL
                AND to_regclass('$TBL_AI_CHATS') IS NOT NULL
                AND to_regclass('$TBL_PROFILE_CHANGES') IS NOT NULL
                AND to_regclass('$TBL_WARNINGS') IS NOT NULL
                AND to_regclass('$TBL_NOTICES') IS NOT NULL
                AND to_regclass('$TBL_CONFIG') IS NOT NULL
                AND to_regclass('$TBL_USER_SESSIONS') IS NOT NULL
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'avatar_accent'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'guard_code'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'ban_until_ms'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'perms_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'last_seen_at'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'online_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'chat_username'
                )
                AND to_regclass('$TBL_SUPPORT_TICKETS') IS NOT NULL
                AND to_regclass('$TBL_APP_UPDATES') IS NOT NULL
                AND to_regclass('$TBL_APP_UPDATE_CHUNKS') IS NOT NULL
                AND to_regclass('$TBL_CHAT_ROOMS') IS NOT NULL
                AND to_regclass('$TBL_CHAT_MEMBERS') IS NOT NULL
                AND to_regclass('$TBL_CHAT_MESSAGES') IS NOT NULL
                AND to_regclass('$TBL_CHAT_MSG_EDITS') IS NOT NULL
                AND to_regclass('$TBL_CHAT_UNLOCKS') IS NOT NULL
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'avatar_b64'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'hide_role_prefix'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MEMBERS' AND column_name = 'is_stealth_admin'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MEMBERS' AND column_name = 'last_read_msg_uid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MESSAGES' AND column_name = 'is_edited'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MESSAGES' AND column_name = 'deleted_by_name'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_WARNINGS' AND column_name = 'issuer_uid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_MATERIALS' AND column_name = 'ans_body'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'snow_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'halloween_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'summer_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'spring_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'autumn_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'ton_wallet_addr'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'prem_30d_rub'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'premium_until_ms'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'nick_color_1'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'streak_days'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'referral_code'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'device_model'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'ref_pct_remainder'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'payment_sandbox_flag'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'is_sandbox'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'expected_sender_addr'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'device_custom_name'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'device_shell'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'coins_per_rub'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'user_tx_hash'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'order_kind'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'coins_amount'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'beneficiary_uid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'payment_request_id'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MESSAGES' AND column_name = 'payment_req_uid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'last_gps_lat'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'wifi_history_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USER_SESSIONS' AND column_name = 'wifi_ssid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USER_SESSIONS' AND column_name = 'gps_lat'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'geo_request_nonce'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_ROOMS' AND column_name = 'pinned_msg_uid'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_ROOMS' AND column_name = 'settings_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MEMBERS' AND column_name = 'is_ghost_member'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MEMBERS' AND column_name = 'geo_share_enabled'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CHAT_MEMBERS' AND column_name = 'group_role'
                )
                AND to_regclass('$TBL_CRYPTO_ORDERS') IS NOT NULL
                AND to_regclass('$TBL_REFERRAL_LEDGER') IS NOT NULL
                AND to_regclass('$TBL_SANDBOX_TXS') IS NOT NULL
                AND to_regclass('$TBL_PAYMENT_REQUESTS') IS NOT NULL
                AND to_regclass('$TBL_CHAT_MSG_REACTIONS') IS NOT NULL
                AND to_regclass('$TBL_DIRECT_GEO_SHARES') IS NOT NULL
                AND to_regclass('$TBL_SHOP_BACKGROUNDS') IS NOT NULL
                AND to_regclass('$TBL_USER_BACKGROUNDS') IS NOT NULL
                AND to_regclass('$TBL_USER_BLOCKS') IS NOT NULL
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'privacy_messages'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'privacy_online'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'active_bg_id'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'bg_crops_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'sim_purchase_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'target_bg_id'
                )
                AND to_regclass('$TBL_STARS_ORDERS') IS NOT NULL
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_SHOP_BACKGROUNDS' AND column_name = 'is_animated'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_SHOP_BACKGROUNDS' AND column_name = 'is_limited'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_SHOP_BACKGROUNDS' AND column_name = 'publish_at_ms'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_SHOP_BACKGROUNDS' AND column_name = 'earned_stars'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'stars_bot_username'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'coins_per_star'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'force_disable_glass_app'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'force_disable_glass_miniapp'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'force_disable_floating_controls_miniapp'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'tg_auth_disabled_apk'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'tg_auth_disabled_miniapp'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_coins_disabled_apk'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_coins_disabled_tg'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_gram_disabled_apk'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_gram_disabled_tg'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_stars_disabled_apk'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'pay_stars_disabled_tg'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'tg_user_id'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.tables
                    WHERE table_name = '$TBL_TG_AUTH_REQUESTS'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.tables
                    WHERE table_name = '$TBL_TG_LOGIN_ALERTS'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'subscription_tier'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'ai_tokens_used'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'ai_tokens_bonus'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_USERS' AND column_name = 'ai_photos_today'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'bg_tab_disabled'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'ai_models_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CONFIG' AND column_name = 'subscription_config_json'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_CRYPTO_ORDERS' AND column_name = 'plan_tier'
                )
                AND EXISTS (
                    SELECT 1 FROM information_schema.columns
                    WHERE table_name = '$TBL_STARS_ORDERS' AND column_name = 'plan_tier'
                )
            ) AS ready;
            """.trimIndent()
        )
        val alreadyReady = checkRes.rows.firstOrNull()?.getBoolean("ready", false) == true
        if (alreadyReady) {
            tablesInitialized = true
            return
        }

        client.simpleQuery(
            """
            CREATE TABLE IF NOT EXISTS $TBL_USERS (
                rec_uid SERIAL PRIMARY KEY,
                entry_tag VARCHAR(100) UNIQUE NOT NULL,
                cipher_key VARCHAR(255) NOT NULL,
                title_first VARCHAR(100) NOT NULL,
                title_last VARCHAR(100) NOT NULL,
                cohort_code VARCHAR(50) NOT NULL,
                rank_badge VARCHAR(30) NOT NULL DEFAULT 'STUDENT',
                vip_flag BOOLEAN DEFAULT FALSE,
                premium_until_ms BIGINT DEFAULT NULL,
                vault_tokens INT DEFAULT 0,
                last_bonus_day VARCHAR(30) DEFAULT '',
                joined_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                profile_bio TEXT DEFAULT '',
                avatar_accent VARCHAR(30) DEFAULT 'cyan',
                nick_color_1 VARCHAR(20) DEFAULT '',
                nick_color_2 VARCHAR(20) DEFAULT '',
                guard_code VARCHAR(10) DEFAULT '',
                ban_flag BOOLEAN DEFAULT FALSE,
                ban_reason TEXT DEFAULT '',
                ban_until_ms BIGINT DEFAULT NULL,
                perms_json TEXT DEFAULT '',
                last_seen_at TIMESTAMP NULL,
                online_flag BOOLEAN DEFAULT FALSE,
                chat_username VARCHAR(80) DEFAULT '',
                avatar_b64 TEXT DEFAULT '',
                hide_role_prefix BOOLEAN DEFAULT FALSE,
                streak_days INT DEFAULT 0,
                last_streak_date VARCHAR(20) DEFAULT '',
                today_active_sec INT DEFAULT 0,
                today_active_date VARCHAR(20) DEFAULT '',
                streak_milestones_json TEXT DEFAULT '',
                last_streak_coin_date VARCHAR(20) DEFAULT '',
                referral_code VARCHAR(16) DEFAULT '',
                referred_by_uid INT DEFAULT NULL,
                referred_at TIMESTAMP NULL,
                referral_4d_prem_paid BOOLEAN DEFAULT FALSE,
                referral_earned_coins INT DEFAULT 0,
                ref_pct_remainder INT DEFAULT 0,
                device_model VARCHAR(160) DEFAULT '',
                device_custom_name VARCHAR(160) DEFAULT '',
                device_os VARCHAR(120) DEFAULT '',
                device_shell VARCHAR(120) DEFAULT '',
                device_kernel VARCHAR(200) DEFAULT '',
                last_gps_lat DOUBLE PRECISION DEFAULT NULL,
                last_gps_lon DOUBLE PRECISION DEFAULT NULL,
                last_gps_acc DOUBLE PRECISION DEFAULT NULL,
                last_gps_stamp TIMESTAMP NULL,
                last_wifi_ssid VARCHAR(140) DEFAULT '',
                wifi_history_json TEXT DEFAULT '[]'
            );
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS profile_bio TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS avatar_accent VARCHAR(30) DEFAULT 'cyan';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS nick_color_1 VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS nick_color_2 VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS premium_until_ms BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS guard_code VARCHAR(10) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ban_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ban_reason TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ban_until_ms BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS perms_json TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS online_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS chat_username VARCHAR(80) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS avatar_b64 TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS hide_role_prefix BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS streak_days INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_streak_date VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS today_active_sec INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS today_active_date VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS streak_milestones_json TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_streak_coin_date VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS referral_code VARCHAR(16) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS referred_by_uid INT DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS referred_at TIMESTAMP NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS referral_4d_prem_paid BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS referral_earned_coins INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ref_pct_remainder INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS device_model VARCHAR(160) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS device_custom_name VARCHAR(160) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS device_os VARCHAR(120) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS device_shell VARCHAR(120) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS device_kernel VARCHAR(200) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_gps_lat DOUBLE PRECISION DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_gps_lon DOUBLE PRECISION DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_gps_acc DOUBLE PRECISION DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_gps_stamp TIMESTAMP NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS last_wifi_ssid VARCHAR(140) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS wifi_history_json TEXT DEFAULT '[]';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS geo_request_nonce BIGINT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS geo_request_at TIMESTAMP NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS geo_request_by_uid INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS privacy_messages VARCHAR(32) DEFAULT 'EVERYONE';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS privacy_online VARCHAR(24) DEFAULT 'EVERYONE';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS active_bg_id INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS bg_crops_json TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS sim_purchase_json TEXT DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS tg_user_id BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS notify_support_app BOOLEAN DEFAULT TRUE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS notify_chats_app BOOLEAN DEFAULT TRUE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS notify_support_tg BOOLEAN DEFAULT TRUE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS notify_chats_tg BOOLEAN DEFAULT TRUE;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS subscription_tier VARCHAR(16) DEFAULT 'NONE';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ai_tokens_used BIGINT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ai_tokens_bonus BIGINT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ai_tokens_period VARCHAR(20) DEFAULT '';
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ai_photos_today INT DEFAULT 0;
            ALTER TABLE $TBL_USERS ADD COLUMN IF NOT EXISTS ai_photos_date VARCHAR(20) DEFAULT '';
            UPDATE $TBL_USERS SET subscription_tier = 'ULTRA' WHERE vip_flag = TRUE AND (subscription_tier IS NULL OR subscription_tier = '' OR subscription_tier = 'NONE');
            CREATE TABLE IF NOT EXISTS $TBL_USER_SESSIONS (
                sess_uid SERIAL PRIMARY KEY,
                owner_uid INT NOT NULL,
                started_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                last_ping_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                ended_stamp TIMESTAMP NULL,
                wifi_ssid VARCHAR(140) DEFAULT '',
                gps_lat DOUBLE PRECISION DEFAULT NULL,
                gps_lon DOUBLE PRECISION DEFAULT NULL,
                gps_acc DOUBLE PRECISION DEFAULT NULL
            );
            ALTER TABLE $TBL_USER_SESSIONS ADD COLUMN IF NOT EXISTS wifi_ssid VARCHAR(140) DEFAULT '';
            ALTER TABLE $TBL_USER_SESSIONS ADD COLUMN IF NOT EXISTS gps_lat DOUBLE PRECISION DEFAULT NULL;
            ALTER TABLE $TBL_USER_SESSIONS ADD COLUMN IF NOT EXISTS gps_lon DOUBLE PRECISION DEFAULT NULL;
            ALTER TABLE $TBL_USER_SESSIONS ADD COLUMN IF NOT EXISTS gps_acc DOUBLE PRECISION DEFAULT NULL;
            CREATE INDEX IF NOT EXISTS idx_${TBL_USER_SESSIONS}_owner ON $TBL_USER_SESSIONS (owner_uid, sess_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_MATERIALS (
                arc_uid SERIAL PRIMARY KEY,
                creator_uid INT,
                creator_label VARCHAR(150),
                cohort_code VARCHAR(50) NOT NULL,
                discipline_tag VARCHAR(50) NOT NULL,
                task_kind VARCHAR(100) NOT NULL,
                bucket_kind VARCHAR(50) NOT NULL,
                lesson_day VARCHAR(50) NOT NULL,
                vip_only BOOLEAN DEFAULT FALSE,
                heading_txt VARCHAR(255) NOT NULL,
                notes_body TEXT,
                blob_title VARCHAR(255),
                blob_mime VARCHAR(50),
                blob_payload TEXT,
                ans_body TEXT DEFAULT '',
                ans_blob_title VARCHAR(255),
                ans_blob_mime VARCHAR(50),
                ans_blob_payload TEXT,
                posted_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_MATERIALS ADD COLUMN IF NOT EXISTS ans_body TEXT DEFAULT '';
            ALTER TABLE $TBL_MATERIALS ADD COLUMN IF NOT EXISTS ans_blob_title VARCHAR(255);
            ALTER TABLE $TBL_MATERIALS ADD COLUMN IF NOT EXISTS ans_blob_mime VARCHAR(50);
            ALTER TABLE $TBL_MATERIALS ADD COLUMN IF NOT EXISTS ans_blob_payload TEXT;
            CREATE TABLE IF NOT EXISTS $TBL_VIEWS (
                trace_uid SERIAL PRIMARY KEY,
                viewer_uid INT NOT NULL,
                viewer_label VARCHAR(150),
                arc_ref_uid INT NOT NULL,
                arc_heading VARCHAR(255),
                discipline_tag VARCHAR(50),
                task_kind VARCHAR(100),
                cohort_code VARCHAR(50),
                seen_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE TABLE IF NOT EXISTS $TBL_AI_CHATS (
                chat_uid VARCHAR(64) PRIMARY KEY,
                owner_uid INT NOT NULL,
                title_txt VARCHAR(255) NOT NULL,
                mode_tag VARCHAR(30) NOT NULL DEFAULT 'DETAILED',
                payload_json TEXT NOT NULL,
                updated_stamp VARCHAR(40) NOT NULL
            );
            CREATE TABLE IF NOT EXISTS $TBL_PROFILE_CHANGES (
                chg_uid SERIAL PRIMARY KEY,
                target_uid INT NOT NULL,
                field_label VARCHAR(80) NOT NULL,
                old_val TEXT DEFAULT '',
                new_val TEXT DEFAULT '',
                changed_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE TABLE IF NOT EXISTS $TBL_WARNINGS (
                warn_uid SERIAL PRIMARY KEY,
                target_uid INT NOT NULL,
                reason_txt TEXT NOT NULL,
                issuer_uid INT DEFAULT 0,
                issuer_label VARCHAR(150) DEFAULT '',
                issued_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_WARNINGS ADD COLUMN IF NOT EXISTS issuer_uid INT DEFAULT 0;
            CREATE TABLE IF NOT EXISTS $TBL_NOTICES (
                notice_uid SERIAL PRIMARY KEY,
                target_uid INT NOT NULL,
                kind_tag VARCHAR(40) NOT NULL,
                title_txt VARCHAR(160) NOT NULL,
                body_txt TEXT DEFAULT '',
                reason_txt TEXT DEFAULT '',
                issuer_label VARCHAR(150) DEFAULT '',
                seen_flag BOOLEAN DEFAULT FALSE,
                issued_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE TABLE IF NOT EXISTS $TBL_CONFIG (
                cfg_uid INT PRIMARY KEY,
                maint_flag BOOLEAN DEFAULT FALSE,
                maint_mod_flag BOOLEAN DEFAULT TRUE,
                maint_fc_flag BOOLEAN DEFAULT TRUE,
                ai_off_flag BOOLEAN DEFAULT FALSE,
                ai_det_off_flag BOOLEAN DEFAULT FALSE,
                ai_brf_off_flag BOOLEAN DEFAULT FALSE,
                snow_flag BOOLEAN DEFAULT FALSE,
                halloween_flag BOOLEAN DEFAULT FALSE,
                summer_flag BOOLEAN DEFAULT FALSE,
                spring_flag BOOLEAN DEFAULT FALSE,
                autumn_flag BOOLEAN DEFAULT FALSE,
                prem_30d_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_30D_RUB},
                prem_30d_gram DOUBLE PRECISION DEFAULT 0,
                prem_10d_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_10D_RUB},
                prem_10d_gram DOUBLE PRECISION DEFAULT 0,
                prem_discount_pct INT DEFAULT 0,
                gram_rub_rate DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_GRAM_RUB_RATE},
                coins_per_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_COINS_PER_RUB},
                ton_wallet_addr VARCHAR(128) DEFAULT '${TonConstants.ADMIN_WALLET_ADDRESS}',
                payment_sandbox_flag BOOLEAN DEFAULT FALSE,
                stars_bot_username VARCHAR(80) DEFAULT '',
                stars_10d_price INT DEFAULT ${StarsConstants.DEFAULT_10D_STARS},
                stars_30d_price INT DEFAULT ${StarsConstants.DEFAULT_30D_STARS},
                coins_per_star DOUBLE PRECISION DEFAULT ${StarsConstants.DEFAULT_COINS_PER_STAR},
                force_disable_glass_app BOOLEAN DEFAULT FALSE,
                force_disable_glass_miniapp BOOLEAN DEFAULT FALSE,
                force_disable_floating_controls_miniapp BOOLEAN DEFAULT FALSE,
                tg_auth_disabled_apk BOOLEAN DEFAULT FALSE,
                tg_auth_disabled_miniapp BOOLEAN DEFAULT FALSE,
                pay_coins_disabled_apk BOOLEAN DEFAULT FALSE,
                pay_coins_disabled_tg BOOLEAN DEFAULT FALSE,
                pay_gram_disabled_apk BOOLEAN DEFAULT FALSE,
                pay_gram_disabled_tg BOOLEAN DEFAULT FALSE,
                pay_stars_disabled_apk BOOLEAN DEFAULT FALSE,
                pay_stars_disabled_tg BOOLEAN DEFAULT FALSE,
                updated_by VARCHAR(150) DEFAULT '',
                updated_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS snow_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS halloween_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS summer_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS spring_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS autumn_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS prem_30d_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_30D_RUB};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS prem_30d_gram DOUBLE PRECISION DEFAULT 0;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS prem_10d_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_10D_RUB};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS prem_10d_gram DOUBLE PRECISION DEFAULT 0;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS prem_discount_pct INT DEFAULT 0;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS gram_rub_rate DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_GRAM_RUB_RATE};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS coins_per_rub DOUBLE PRECISION DEFAULT ${TonConstants.DEFAULT_COINS_PER_RUB};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS ton_wallet_addr VARCHAR(128) DEFAULT '${TonConstants.ADMIN_WALLET_ADDRESS}';
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS payment_sandbox_flag BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS stars_bot_username VARCHAR(80) DEFAULT '';
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS stars_10d_price INT DEFAULT ${StarsConstants.DEFAULT_10D_STARS};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS stars_30d_price INT DEFAULT ${StarsConstants.DEFAULT_30D_STARS};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS coins_per_star DOUBLE PRECISION DEFAULT ${StarsConstants.DEFAULT_COINS_PER_STAR};
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS force_disable_glass_app BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS force_disable_glass_miniapp BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS force_disable_floating_controls_miniapp BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS tg_auth_disabled_apk BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS tg_auth_disabled_miniapp BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_coins_disabled_apk BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_coins_disabled_tg BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_gram_disabled_apk BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_gram_disabled_tg BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_stars_disabled_apk BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS pay_stars_disabled_tg BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS bg_tab_disabled BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS ai_models_json TEXT DEFAULT '';
            ALTER TABLE $TBL_CONFIG ADD COLUMN IF NOT EXISTS subscription_config_json TEXT DEFAULT '';
            INSERT INTO $TBL_CONFIG (
                cfg_uid, maint_flag, maint_mod_flag, maint_fc_flag,
                ai_off_flag, ai_det_off_flag, ai_brf_off_flag,
                snow_flag, halloween_flag, summer_flag, spring_flag, autumn_flag,
                prem_30d_rub, prem_30d_gram, prem_10d_rub, prem_10d_gram, prem_discount_pct, gram_rub_rate, coins_per_rub, ton_wallet_addr, payment_sandbox_flag,
                stars_bot_username, stars_10d_price, stars_30d_price, coins_per_star,
                force_disable_glass_app, force_disable_glass_miniapp
            )
            VALUES (1, FALSE, TRUE, TRUE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, ${TonConstants.DEFAULT_30D_RUB}, 0, ${TonConstants.DEFAULT_10D_RUB}, 0, 0, ${TonConstants.DEFAULT_GRAM_RUB_RATE}, ${TonConstants.DEFAULT_COINS_PER_RUB}, '${TonConstants.ADMIN_WALLET_ADDRESS}', FALSE, '', ${StarsConstants.DEFAULT_10D_STARS}, ${StarsConstants.DEFAULT_30D_STARS}, ${StarsConstants.DEFAULT_COINS_PER_STAR}, FALSE, FALSE)
            ON CONFLICT (cfg_uid) DO NOTHING;

            CREATE TABLE IF NOT EXISTS $TBL_SUPPORT_TICKETS (
                ticket_uid SERIAL PRIMARY KEY,
                author_uid INT NOT NULL,
                author_name VARCHAR(160) DEFAULT '',
                author_login VARCHAR(100) DEFAULT '',
                author_class VARCHAR(50) DEFAULT '',
                reason_category VARCHAR(200) NOT NULL,
                user_message TEXT NOT NULL,
                attached_warn_id INT NULL,
                attached_warn_summary TEXT DEFAULT '',
                attached_chat_id VARCHAR(80) NULL,
                attached_chat_title VARCHAR(255) DEFAULT '',
                attached_chat_json TEXT DEFAULT '',
                status_tag VARCHAR(40) NOT NULL DEFAULT 'PENDING',
                reviewer_uid INT DEFAULT 0,
                reviewer_name VARCHAR(160) DEFAULT '',
                admin_reply TEXT DEFAULT '',
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                updated_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_SUPPORT_TICKETS}_author ON $TBL_SUPPORT_TICKETS (author_uid, ticket_uid DESC);

            CREATE TABLE IF NOT EXISTS $TBL_APP_UPDATES (
                upd_uid SERIAL PRIMARY KEY,
                ver_code INT NOT NULL,
                ver_name VARCHAR(40) NOT NULL,
                release_notes TEXT NOT NULL DEFAULT '',
                allow_later BOOLEAN DEFAULT TRUE,
                apk_filename VARCHAR(255) DEFAULT 'gdzai-update.apk',
                apk_size_bytes BIGINT DEFAULT 0,
                uploaded_by VARCHAR(160) DEFAULT '',
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE TABLE IF NOT EXISTS $TBL_APP_UPDATE_CHUNKS (
                upd_uid INT NOT NULL,
                chunk_idx INT NOT NULL,
                chunk_b64 TEXT NOT NULL,
                PRIMARY KEY (upd_uid, chunk_idx)
            );

            CREATE TABLE IF NOT EXISTS $TBL_CHAT_ROOMS (
                room_uid SERIAL PRIMARY KEY,
                kind_tag VARCHAR(20) NOT NULL DEFAULT 'DIRECT',
                title_txt VARCHAR(160) DEFAULT '',
                description_txt TEXT DEFAULT '',
                avatar_b64 TEXT DEFAULT '',
                settings_json TEXT DEFAULT '',
                pinned_msg_uid INT DEFAULT 0,
                creator_uid INT NOT NULL,
                avatar_accent VARCHAR(30) DEFAULT 'cyan',
                direct_key VARCHAR(80) UNIQUE NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                updated_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_CHAT_ROOMS ADD COLUMN IF NOT EXISTS description_txt TEXT DEFAULT '';
            ALTER TABLE $TBL_CHAT_ROOMS ADD COLUMN IF NOT EXISTS avatar_b64 TEXT DEFAULT '';
            ALTER TABLE $TBL_CHAT_ROOMS ADD COLUMN IF NOT EXISTS settings_json TEXT DEFAULT '';
            ALTER TABLE $TBL_CHAT_ROOMS ADD COLUMN IF NOT EXISTS pinned_msg_uid INT DEFAULT 0;
            CREATE TABLE IF NOT EXISTS $TBL_CHAT_MEMBERS (
                room_uid INT NOT NULL,
                member_uid INT NOT NULL,
                is_group_admin BOOLEAN DEFAULT FALSE,
                is_stealth_admin BOOLEAN DEFAULT FALSE,
                is_ghost_member BOOLEAN DEFAULT FALSE,
                group_role VARCHAR(24) DEFAULT 'MEMBER',
                group_perms_json TEXT DEFAULT '',
                muted_until_ms BIGINT DEFAULT NULL,
                is_banned_in_group BOOLEAN DEFAULT FALSE,
                banned_until_ms BIGINT DEFAULT NULL,
                ban_reason TEXT DEFAULT '',
                geo_share_enabled BOOLEAN DEFAULT FALSE,
                last_read_msg_uid INT DEFAULT 0,
                last_read_stamp TIMESTAMP NULL,
                joined_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (room_uid, member_uid)
            );
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS is_stealth_admin BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS is_ghost_member BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS group_role VARCHAR(24) DEFAULT 'MEMBER';
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS group_perms_json TEXT DEFAULT '';
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS muted_until_ms BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS is_banned_in_group BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS banned_until_ms BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS ban_reason TEXT DEFAULT '';
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS geo_share_enabled BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS last_read_msg_uid INT DEFAULT 0;
            ALTER TABLE $TBL_CHAT_MEMBERS ADD COLUMN IF NOT EXISTS last_read_stamp TIMESTAMP NULL;
            CREATE INDEX IF NOT EXISTS idx_${TBL_CHAT_MEMBERS}_member ON $TBL_CHAT_MEMBERS (member_uid, room_uid);
            CREATE TABLE IF NOT EXISTS $TBL_CHAT_MESSAGES (
                msg_uid SERIAL PRIMARY KEY,
                room_uid INT NOT NULL,
                sender_uid INT NOT NULL,
                sender_code VARCHAR(20) DEFAULT '',
                kind_tag VARCHAR(30) NOT NULL DEFAULT 'TEXT',
                text_body TEXT DEFAULT '',
                reply_to_msg_id INT NULL,
                reply_sender_name VARCHAR(160) DEFAULT '',
                reply_preview TEXT DEFAULT '',
                forwarded_from_name VARCHAR(160) DEFAULT '',
                media_name VARCHAR(255) DEFAULT '',
                media_b64 TEXT DEFAULT '',
                voice_sec INT DEFAULT 0,
                shared_mat_id INT NULL,
                shared_mat_title VARCHAR(255) DEFAULT '',
                shared_mat_subj VARCHAR(80) DEFAULT '',
                shared_mat_class VARCHAR(50) DEFAULT '',
                shared_mat_premium BOOLEAN DEFAULT FALSE,
                shared_ai_id VARCHAR(80) DEFAULT '',
                shared_ai_title VARCHAR(255) DEFAULT '',
                shared_ai_json TEXT DEFAULT '',
                coin_price INT DEFAULT 0,
                is_edited BOOLEAN DEFAULT FALSE,
                edited_stamp TIMESTAMP NULL,
                is_deleted BOOLEAN DEFAULT FALSE,
                deleted_stamp TIMESTAMP NULL,
                deleted_by_name VARCHAR(160) DEFAULT '',
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_CHAT_MESSAGES ADD COLUMN IF NOT EXISTS is_edited BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CHAT_MESSAGES ADD COLUMN IF NOT EXISTS edited_stamp TIMESTAMP NULL;
            ALTER TABLE $TBL_CHAT_MESSAGES ADD COLUMN IF NOT EXISTS deleted_stamp TIMESTAMP NULL;
            ALTER TABLE $TBL_CHAT_MESSAGES ADD COLUMN IF NOT EXISTS deleted_by_name VARCHAR(160) DEFAULT '';
            ALTER TABLE $TBL_CHAT_MESSAGES ADD COLUMN IF NOT EXISTS payment_req_uid INT DEFAULT 0;
            CREATE INDEX IF NOT EXISTS idx_${TBL_CHAT_MESSAGES}_room ON $TBL_CHAT_MESSAGES (room_uid, msg_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_CHAT_MSG_EDITS (
                edit_uid SERIAL PRIMARY KEY,
                msg_uid INT NOT NULL,
                room_uid INT NOT NULL,
                editor_uid INT NOT NULL,
                editor_name VARCHAR(160) DEFAULT '',
                old_text TEXT DEFAULT '',
                new_text TEXT DEFAULT '',
                edited_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_CHAT_MSG_EDITS}_msg ON $TBL_CHAT_MSG_EDITS (msg_uid, edit_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_CHAT_UNLOCKS (
                msg_uid INT NOT NULL,
                buyer_uid INT NOT NULL,
                paid_coins INT DEFAULT 0,
                unlocked_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (msg_uid, buyer_uid)
            );
            CREATE TABLE IF NOT EXISTS $TBL_CRYPTO_ORDERS (
                order_uid SERIAL PRIMARY KEY,
                buyer_uid INT NOT NULL,
                beneficiary_uid INT DEFAULT 0,
                payment_request_id INT DEFAULT 0,
                plan_days INT NOT NULL,
                order_kind VARCHAR(24) DEFAULT 'PREMIUM',
                coins_amount INT DEFAULT 0,
                wallet_addr VARCHAR(128) NOT NULL,
                amount_gram_nano BIGINT NOT NULL,
                expected_rub DOUBLE PRECISION DEFAULT 0,
                discount_pct INT DEFAULT 0,
                memo_tag VARCHAR(64) UNIQUE NOT NULL,
                status_tag VARCHAR(24) DEFAULT 'PENDING',
                tx_hash VARCHAR(128) UNIQUE NULL,
                sender_addr VARCHAR(128) DEFAULT '',
                expected_sender_addr VARCHAR(128) DEFAULT '',
                user_tx_hash VARCHAR(128) DEFAULT '',
                is_sandbox BOOLEAN DEFAULT FALSE,
                created_ms BIGINT NOT NULL,
                expires_ms BIGINT NOT NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                confirmed_stamp TIMESTAMP NULL
            );
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS order_kind VARCHAR(24) DEFAULT 'PREMIUM';
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS coins_amount INT DEFAULT 0;
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS expected_sender_addr VARCHAR(128) DEFAULT '';
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS user_tx_hash VARCHAR(128) DEFAULT '';
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS is_sandbox BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS beneficiary_uid INT DEFAULT 0;
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS payment_request_id INT DEFAULT 0;
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS target_bg_id INT DEFAULT 0;
            ALTER TABLE $TBL_CRYPTO_ORDERS ADD COLUMN IF NOT EXISTS plan_tier VARCHAR(16) DEFAULT 'ULTRA';
            CREATE INDEX IF NOT EXISTS idx_${TBL_CRYPTO_ORDERS}_buyer ON $TBL_CRYPTO_ORDERS (buyer_uid, order_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_SANDBOX_TXS (
                tx_uid SERIAL PRIMARY KEY,
                event_id VARCHAR(128) UNIQUE NOT NULL,
                recipient_addr VARCHAR(128) NOT NULL,
                sender_addr VARCHAR(128) NOT NULL,
                amount_nano BIGINT NOT NULL,
                comment_txt VARCHAR(128) DEFAULT '',
                status_tag VARCHAR(24) DEFAULT 'ok',
                event_json TEXT NOT NULL,
                created_sec BIGINT NOT NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_SANDBOX_TXS}_rcpt ON $TBL_SANDBOX_TXS (recipient_addr, tx_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_PAYMENT_REQUESTS (
                req_uid SERIAL PRIMARY KEY,
                room_uid INT NOT NULL,
                msg_uid INT DEFAULT 0,
                requester_uid INT NOT NULL,
                requester_login VARCHAR(120) DEFAULT '',
                requester_name VARCHAR(160) DEFAULT '',
                item_kind VARCHAR(32) NOT NULL DEFAULT 'PREMIUM_30',
                plan_days INT DEFAULT 30,
                coins_amount INT DEFAULT 0,
                coin_cost INT DEFAULT 190,
                expected_rub DOUBLE PRECISION DEFAULT 0,
                status_tag VARCHAR(24) NOT NULL DEFAULT 'PENDING',
                paid_by_uid INT DEFAULT 0,
                paid_by_login VARCHAR(120) DEFAULT '',
                paid_by_name VARCHAR(160) DEFAULT '',
                paid_stamp TIMESTAMP NULL,
                recipient_notified BOOLEAN DEFAULT FALSE,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_PAYMENT_REQUESTS}_rcpt ON $TBL_PAYMENT_REQUESTS (requester_uid, status_tag, recipient_notified);
            CREATE TABLE IF NOT EXISTS $TBL_REFERRAL_LEDGER (
                ledger_uid SERIAL PRIMARY KEY,
                inviter_uid INT NOT NULL,
                referral_uid INT NOT NULL,
                reward_type VARCHAR(32) NOT NULL,
                coins_delta INT DEFAULT 0,
                prem_days_delta INT DEFAULT 0,
                payout_date VARCHAR(20) DEFAULT '',
                note_txt TEXT DEFAULT '',
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_daily_once
                ON $TBL_REFERRAL_LEDGER (inviter_uid, referral_uid, payout_date, reward_type)
                WHERE payout_date <> '';
            CREATE TABLE IF NOT EXISTS $TBL_CHAT_MSG_REACTIONS (
                msg_uid INT NOT NULL,
                reactor_uid INT NOT NULL,
                emoji_txt VARCHAR(24) NOT NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (msg_uid, reactor_uid, emoji_txt)
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_CHAT_MSG_REACTIONS}_msg ON $TBL_CHAT_MSG_REACTIONS (msg_uid);
            CREATE TABLE IF NOT EXISTS $TBL_DIRECT_GEO_SHARES (
                sharer_uid INT NOT NULL,
                viewer_uid INT NOT NULL,
                enabled_flag BOOLEAN DEFAULT FALSE,
                updated_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (sharer_uid, viewer_uid)
            );
            CREATE TABLE IF NOT EXISTS $TBL_SHOP_BACKGROUNDS (
                bg_uid SERIAL PRIMARY KEY,
                title_txt VARCHAR(160) NOT NULL,
                kind_tag VARCHAR(24) NOT NULL DEFAULT 'STATIC',
                mime_type VARCHAR(60) NOT NULL DEFAULT 'image/jpeg',
                media_b64 TEXT NOT NULL,
                price_rub DOUBLE PRECISION DEFAULT 0,
                price_coins INT DEFAULT 0,
                price_stars INT DEFAULT 0,
                discount_pct INT DEFAULT 0,
                max_qty INT DEFAULT NULL,
                sold_count INT DEFAULT 0,
                earned_rub DOUBLE PRECISION DEFAULT 0,
                spent_coins INT DEFAULT 0,
                earned_stars INT DEFAULT 0,
                expires_ms BIGINT DEFAULT NULL,
                publish_at_ms BIGINT DEFAULT NULL,
                is_animated BOOLEAN DEFAULT FALSE,
                is_limited BOOLEAN DEFAULT FALSE,
                is_active BOOLEAN DEFAULT TRUE,
                creator_uid INT DEFAULT 0,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS price_stars INT DEFAULT 0;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS discount_pct INT DEFAULT 0;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS earned_rub DOUBLE PRECISION DEFAULT 0;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS spent_coins INT DEFAULT 0;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS earned_stars INT DEFAULT 0;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS publish_at_ms BIGINT DEFAULT NULL;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS is_animated BOOLEAN DEFAULT FALSE;
            ALTER TABLE $TBL_SHOP_BACKGROUNDS ADD COLUMN IF NOT EXISTS is_limited BOOLEAN DEFAULT FALSE;
            UPDATE $TBL_SHOP_BACKGROUNDS SET is_animated = TRUE WHERE kind_tag = 'ANIMATED' AND COALESCE(is_animated, FALSE) = FALSE;
            UPDATE $TBL_SHOP_BACKGROUNDS SET is_limited = TRUE WHERE kind_tag = 'LIMITED' AND COALESCE(is_limited, FALSE) = FALSE;
            CREATE TABLE IF NOT EXISTS $TBL_USER_BACKGROUNDS (
                owner_uid INT NOT NULL,
                bg_uid INT NOT NULL,
                granted_via VARCHAR(24) DEFAULT 'COINS',
                bought_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (owner_uid, bg_uid)
            );
            CREATE TABLE IF NOT EXISTS $TBL_USER_BLOCKS (
                blocker_uid INT NOT NULL,
                blocked_uid INT NOT NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                PRIMARY KEY (blocker_uid, blocked_uid)
            );
            CREATE TABLE IF NOT EXISTS $TBL_STARS_ORDERS (
                order_uid SERIAL PRIMARY KEY,
                pay_code VARCHAR(16) UNIQUE NOT NULL,
                buyer_uid INT NOT NULL,
                buyer_login VARCHAR(120) DEFAULT '',
                item_kind VARCHAR(32) NOT NULL,
                plan_days INT DEFAULT 0,
                coins_amount INT DEFAULT 0,
                target_bg_id INT DEFAULT 0,
                stars_amount INT NOT NULL,
                status_tag VARCHAR(24) NOT NULL DEFAULT 'PENDING',
                telegram_user_id BIGINT DEFAULT 0,
                telegram_charge_id VARCHAR(160) UNIQUE NULL,
                ui_celebrated BOOLEAN DEFAULT FALSE,
                created_ms BIGINT NOT NULL,
                paid_ms BIGINT DEFAULT NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_STARS_ORDERS ADD COLUMN IF NOT EXISTS plan_tier VARCHAR(16) DEFAULT 'ULTRA';
            CREATE INDEX IF NOT EXISTS idx_${TBL_STARS_ORDERS}_buyer ON $TBL_STARS_ORDERS (buyer_uid, status_tag, order_uid DESC);
            CREATE TABLE IF NOT EXISTS $TBL_BOT_USERS (
                tg_user_id BIGINT PRIMARY KEY,
                tg_username VARCHAR(120) DEFAULT '',
                tg_first_name VARCHAR(160) DEFAULT '',
                tg_last_name VARCHAR(160) DEFAULT '',
                gdz_user_id INT NULL,
                gdz_login VARCHAR(100) DEFAULT '',
                is_blocked BOOLEAN DEFAULT FALSE,
                joined_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                last_active_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            CREATE TABLE IF NOT EXISTS $TBL_TG_AUTH_REQUESTS (
                req_uid SERIAL PRIMARY KEY,
                token VARCHAR(64) UNIQUE NOT NULL,
                code1 VARCHAR(12) NOT NULL,
                code2 VARCHAR(12) NOT NULL,
                mode VARCHAR(24) NOT NULL DEFAULT 'AUTO',
                pending_login VARCHAR(100) DEFAULT '',
                pending_pass VARCHAR(255) DEFAULT '',
                pending_first VARCHAR(100) DEFAULT '',
                pending_last VARCHAR(100) DEFAULT '',
                pending_class VARCHAR(50) DEFAULT '',
                device_model VARCHAR(160) DEFAULT '',
                source_app VARCHAR(24) DEFAULT 'APK',
                status_tag VARCHAR(24) NOT NULL DEFAULT 'PENDING',
                tg_user_id BIGINT DEFAULT 0,
                tg_username VARCHAR(120) DEFAULT '',
                gdz_user_id INT DEFAULT 0,
                gdz_login VARCHAR(100) DEFAULT '',
                created_ms BIGINT NOT NULL,
                resolved_at TIMESTAMP NULL,
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            ALTER TABLE $TBL_TG_AUTH_REQUESTS ADD COLUMN IF NOT EXISTS push_sent BOOLEAN DEFAULT FALSE;
            CREATE TABLE IF NOT EXISTS $TBL_TG_LOGIN_ALERTS (
                alert_uid SERIAL PRIMARY KEY,
                user_uid INT NOT NULL,
                tg_user_id BIGINT NOT NULL,
                user_login VARCHAR(100) DEFAULT '',
                event_kind VARCHAR(32) NOT NULL DEFAULT 'ВХОД',
                device_model VARCHAR(160) DEFAULT '',
                source_app VARCHAR(24) DEFAULT 'APK',
                event_time_msk VARCHAR(64) NOT NULL DEFAULT '',
                status_tag VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                created_stamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                sent_stamp TIMESTAMP NULL
            );
            CREATE INDEX IF NOT EXISTS idx_${TBL_TG_LOGIN_ALERTS}_pending ON $TBL_TG_LOGIN_ALERTS (status_tag, alert_uid ASC);
            """.trimIndent()
        )
        backfillMissingGuardCodes(client)
        backfillMissingReferralCodes(client)
        tablesInitialized = true
        Log.d(TAG, "Database tables verified")
    }

    /**
     * Checks live user count in PostgreSQL. Never returns 0 on network/DB failure!
     */
    suspend fun getUserCountResult(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val count = withConnection { client ->
                val res = client.execute("SELECT COUNT(*) AS cnt FROM $TBL_USERS")
                res.rows.firstOrNull()?.getInt("cnt", 0) ?: 0
            }
            _connectionStatus.value = DbConnectionStatus(
                isConnected = true,
                lastError = null,
                userCount = count
            )
            Result.success(count)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Нет подключения к серверу: $err", t))
        }
    }

    /**
     * Fetches fresh user profile by ID so Premium / Role / Coin changes apply immediately.
     */
    suspend fun getUserById(userId: Int): User? = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT $USER_SELECT_COLS
                    FROM $TBL_USERS
                    WHERE rec_uid = $1;
                """.trimIndent()
                val res = client.execute(sql, listOf(userId))
                val row = res.rows.firstOrNull() ?: return@withConnection null
                var user = autoExpireTempStatesIfNeeded(client, mapRowToUser(row))
                if (user.securityCode.isBlank()) {
                    val assigned = ensureUserHasGuardCode(client, user.id, user.securityCode)
                    user = user.copy(securityCode = assigned)
                }
                if (user.referralCode.length != 7) {
                    val refCode = ensureUserHasReferralCode(client, user.id, user.referralCode)
                    user = user.copy(referralCode = refCode)
                }
                memoryUsers.removeAll { it.id == user.id }
                memoryUsers.add(user)
                user
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        return@withContext memoryUsers.find { it.id == userId }
    }

    suspend fun doesUserExist(userId: Int): Boolean? = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext false
        try {
            withConnection { client ->
                val res = client.execute(
                    "SELECT 1 FROM $TBL_USERS WHERE rec_uid = $1 LIMIT 1;",
                    listOf(userId)
                )
                res.rows.isNotEmpty()
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun recordAiUsage(
        userId: Int,
        tokensDelta: Long,
        photosDelta: Int
    ): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalStateException("Не авторизован"))
        val safeTokens = tokensDelta.coerceAtLeast(0L)
        val safePhotos = photosDelta.coerceAtLeast(0)
        val curMonth = TimeUtils.currentMskMonth()
        val curDate = TimeUtils.todayMskDate()
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET ai_tokens_used = CASE
                            WHEN COALESCE(ai_tokens_period, '') = $1 THEN COALESCE(ai_tokens_used, 0) + $2
                            ELSE $2
                        END,
                        ai_tokens_period = $1,
                        ai_photos_today = CASE
                            WHEN COALESCE(ai_photos_date, '') = $3 THEN COALESCE(ai_photos_today, 0) + $4
                            ELSE $4
                        END,
                        ai_photos_date = $3
                    WHERE rec_uid = $5
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(curMonth, safeTokens, curDate, safePhotos, userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")
                val u = mapRowToUser(row)
                cacheUserInMemory(u)
                u
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить расход токенов ИИ: $err", t))
        }
    }

    suspend fun exchangeCoinsForAiTokens(
        userId: Int,
        coinsToSpend: Int,
        tokensPerCoin: Int
    ): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalStateException("Не авторизован"))
        if (coinsToSpend <= 0 || tokensPerCoin <= 0) {
            return@withContext Result.failure(IllegalStateException("Обмен монет на токены недоступен"))
        }
        val tokensToAdd = coinsToSpend.toLong() * tokensPerCoin.toLong()
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET vault_tokens = vault_tokens - $1,
                        ai_tokens_bonus = COALESCE(ai_tokens_bonus, 0) + $2
                    WHERE rec_uid = $3 AND vault_tokens >= $1
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(coinsToSpend, tokensToAdd, userId)
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Недостаточно монет: требуется $coinsToSpend монет")
                val u = mapRowToUser(row)
                cacheUserInMemory(u)
                u
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обменять монеты на токены: $err", t))
        }
    }

    suspend fun adminResetUserAiTokens(
        userId: Int,
        resetUsed: Boolean = true,
        resetBonus: Boolean = false
    ): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalStateException("Пользователь не найден"))
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET ai_tokens_used = CASE WHEN $1 THEN 0 ELSE COALESCE(ai_tokens_used, 0) END,
                        ai_tokens_bonus = CASE WHEN $2 THEN 0 ELSE COALESCE(ai_tokens_bonus, 0) END,
                        ai_photos_today = CASE WHEN $1 THEN 0 ELSE COALESCE(ai_photos_today, 0) END
                    WHERE rec_uid = $3
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(resetUsed, resetBonus, userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")
                val u = mapRowToUser(row)
                cacheUserInMemory(u)
                u
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось сбросить токены ИИ: $err", t))
        }
    }

    /**
     * Registers a new user in PostgreSQL. The very first user automatically becomes ADMIN with 100 coins and Premium.
     * Never fakes a local-only registration if PostgreSQL is unreachable.
     */
    suspend fun registerUser(
        login: String,
        password: String,
        firstName: String,
        lastName: String,
        schoolClass: String,
        deviceFingerprint: DeviceFingerprint = DeviceFingerprint(),
        entryTelemetry: EntryGeoAndWifiTelemetry = EntryGeoAndWifiTelemetry()
    ): Result<User> = withContext(Dispatchers.IO) {
        val trimmedLogin = login.trim()
        val trimmedPass = password.trim()
        val trimmedFirst = firstName.trim()
        val trimmedLast = lastName.trim()
        val trimmedClass = schoolClass.trim()

        val loginErr = com.example.data.model.AccountValidation.validateSelfLogin(trimmedLogin)
        if (loginErr != null) {
            return@withContext Result.failure(IllegalStateException(loginErr))
        }

        try {
            val user = withConnection { client ->
                // Check if user already exists
                val checkRes = client.execute(
                    "SELECT rec_uid FROM $TBL_USERS WHERE LOWER(entry_tag) = LOWER($1)",
                    listOf(trimmedLogin)
                )
                if (checkRes.rows.isNotEmpty()) {
                    throw IllegalStateException("Пользователь с таким логином уже существует")
                }

                // Check total users to determine if first user is Admin
                val countRes = client.execute("SELECT COUNT(*) AS cnt FROM $TBL_USERS")
                val totalUsers = countRes.rows.firstOrNull()?.getInt("cnt", 0) ?: 0
                val isFirst = totalUsers == 0

                val assignedRole = if (isFirst) "ADMIN" else "STUDENT"
                val assignedPremium = isFirst
                val assignedCoins = if (isFirst) 100 else 5
                val guardCode = allocateUniqueGuardCode(client)
                val referralCode = allocateUniqueReferralCode(client)

                val netLabel = entryTelemetry.effectiveSessionNetworkLabel().take(130)
                val wifiHistory = User.mergeWifiHistoryJson("[]", entryTelemetry.wifiSsid)

                val sql = """
                    INSERT INTO $TBL_USERS
                    (entry_tag, cipher_key, title_first, title_last, cohort_code, rank_badge, vip_flag, vault_tokens, guard_code, referral_code,
                     device_model, device_custom_name, device_os, device_shell, device_kernel,
                     last_wifi_ssid, wifi_history_json)
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17)
                    RETURNING $USER_SELECT_COLS;
                """.trimIndent()

                val insertRes = client.execute(
                    sql,
                    listOf(
                        trimmedLogin,
                        trimmedPass,
                        trimmedFirst,
                        trimmedLast,
                        trimmedClass,
                        assignedRole,
                        assignedPremium,
                        assignedCoins,
                        guardCode,
                        referralCode,
                        deviceFingerprint.model.take(150),
                        deviceFingerprint.customName.take(150),
                        deviceFingerprint.osVersion.take(110),
                        deviceFingerprint.shellVersion.take(110),
                        deviceFingerprint.kernelVersion.take(190),
                        netLabel,
                        wifiHistory
                    )
                )
                val row = insertRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Сервер БД не вернул данные созданного пользователя")

                val created = mapRowToUser(row)
                val deviceLabel = listOf(deviceFingerprint.customName, deviceFingerprint.model, deviceFingerprint.osVersion)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                    .ifBlank { android.os.Build.MODEL ?: "Android" }
                insertTelegramLoginAlertInternal(
                    client = client,
                    userId = created.id,
                    userLogin = created.login,
                    eventKind = "РЕГИСТРАЦИЯ",
                    deviceModel = deviceLabel,
                    sourceApp = "APK"
                )
                memoryUsers.removeAll { it.id == created.id || it.login.equals(created.login, true) }
                memoryUsers.add(created)
                _connectionStatus.value = _connectionStatus.value.copy(
                    isConnected = true,
                    lastError = null,
                    userCount = totalUsers + 1
                )
                created
            }
            Result.success(user)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка подключения к серверу: $err", t))
        }
    }

    /**
     * Authorizes user by login and password against PostgreSQL.
     */
    suspend fun loginUser(
        login: String,
        password: String,
        deviceFingerprint: DeviceFingerprint = DeviceFingerprint(),
        entryTelemetry: EntryGeoAndWifiTelemetry = EntryGeoAndWifiTelemetry()
    ): Result<User> = withContext(Dispatchers.IO) {
        val trimmedLogin = login.trim()
        val trimmedPass = password.trim()

        try {
            val user = withConnection { client ->
                val sql = """
                    SELECT cipher_key, $USER_SELECT_COLS
                    FROM $TBL_USERS
                    WHERE LOWER(entry_tag) = LOWER($1);
                """.trimIndent()

                val res = client.execute(sql, listOf(trimmedLogin))
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Пользователь с таким логином не найден")

                val passHash = row.getString("cipher_key") ?: ""
                if (!verifyStoredPassword(passHash, trimmedPass)) {
                    throw IllegalStateException("Неверный пароль")
                }

                var loggedIn = autoExpireTempStatesIfNeeded(client, mapRowToUser(row))
                if (loggedIn.securityCode.isBlank()) {
                    val assigned = ensureUserHasGuardCode(client, loggedIn.id, loggedIn.securityCode)
                    loggedIn = loggedIn.copy(securityCode = assigned)
                }
                if (loggedIn.referralCode.length != 7) {
                    val refCode = ensureUserHasReferralCode(client, loggedIn.id, loggedIn.referralCode)
                    loggedIn = loggedIn.copy(referralCode = refCode)
                }

                val hasFpUpdate = deviceFingerprint.model.isNotBlank() ||
                    deviceFingerprint.customName.isNotBlank() ||
                    deviceFingerprint.osVersion.isNotBlank() ||
                    deviceFingerprint.shellVersion.isNotBlank()
                val netLabel = entryTelemetry.effectiveSessionNetworkLabel().take(130)
                val mergedWifiHistory = User.mergeWifiHistoryJson(loggedIn.wifiHistoryJson, entryTelemetry.wifiSsid)
                val hasNetUpdate = netLabel.isNotBlank()

                if (hasFpUpdate || hasNetUpdate) {
                    try {
                        val updRes = client.execute(
                            """
                            UPDATE $TBL_USERS
                            SET device_model = COALESCE(NULLIF($1, ''), device_model),
                                device_custom_name = COALESCE(NULLIF($2, ''), device_custom_name),
                                device_os = COALESCE(NULLIF($3, ''), device_os),
                                device_shell = COALESCE(NULLIF($4, ''), device_shell),
                                device_kernel = COALESCE(NULLIF($5, ''), device_kernel),
                                last_wifi_ssid = COALESCE(NULLIF($6, ''), last_wifi_ssid),
                                wifi_history_json = $7
                            WHERE rec_uid = $8
                            RETURNING $USER_SELECT_COLS;
                            """.trimIndent(),
                            listOf(
                                deviceFingerprint.model.take(150),
                                deviceFingerprint.customName.take(150),
                                deviceFingerprint.osVersion.take(110),
                                deviceFingerprint.shellVersion.take(110),
                                deviceFingerprint.kernelVersion.take(190),
                                netLabel,
                                mergedWifiHistory,
                                loggedIn.id
                            )
                        )
                        updRes.rows.firstOrNull()?.let { updatedRow ->
                            loggedIn = mapRowToUser(updatedRow)
                        }
                    } catch (_: Throwable) {
                    }
                }
                val deviceLabel = listOf(deviceFingerprint.customName, deviceFingerprint.model, deviceFingerprint.osVersion)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" • ")
                    .ifBlank { android.os.Build.MODEL ?: "Android" }
                insertTelegramLoginAlertInternal(
                    client = client,
                    userId = loggedIn.id,
                    userLogin = loggedIn.login,
                    eventKind = "ВХОД",
                    deviceModel = deviceLabel,
                    sourceApp = "APK"
                )
                memoryUsers.removeAll { it.id == loggedIn.id }
                memoryUsers.add(loggedIn)
                loggedIn
            }
            Result.success(user)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка подключения к серверу: $err", t))
        }
    }

    private fun verifyStoredPassword(storedHash: String, plainPassword: String): Boolean {
        val clean = storedHash.trim()
        if (clean.isEmpty()) return false
        if (clean.startsWith("pbkdf2_sha256$")) {
            return try {
                val parts = clean.split("$")
                if (parts.size != 3) return false
                val saltHex = parts[1]
                val expectedHex = parts[2]
                val salt = ByteArray(saltHex.length / 2) { idx ->
                    saltHex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
                }
                val spec = javax.crypto.spec.PBEKeySpec(plainPassword.toCharArray(), salt, 120_000, 256)
                val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                val dkHex = factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
                dkHex.equals(expectedHex, ignoreCase = true)
            } catch (_: Throwable) {
                false
            }
        }
        if (clean.startsWith("sha256$")) {
            return try {
                val expectedHex = clean.removePrefix("sha256$")
                val digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(plainPassword.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                digest.equals(expectedHex, ignoreCase = true)
            } catch (_: Throwable) {
                false
            }
        }
        return clean == plainPassword
    }

    internal fun insertTelegramLoginAlertInternal(
        client: PgWireClient,
        userId: Int,
        userLogin: String,
        eventKind: String,
        deviceModel: String,
        sourceApp: String = "APK",
        explicitTgUserId: Long = 0L
    ) {
        if (userId <= 0) return
        try {
            val resolvedTgId = if (explicitTgUserId > 0L) {
                explicitTgUserId
            } else {
                val r = client.execute(
                    """
                    SELECT COALESCE(
                        NULLIF(p.tg_user_id, 0),
                        COALESCE((SELECT b.tg_user_id FROM $TBL_BOT_USERS b WHERE b.gdz_user_id = p.rec_uid AND COALESCE(b.is_blocked, FALSE) = FALSE LIMIT 1), 0)
                    ) AS resolved_tg
                    FROM $TBL_USERS p
                    WHERE p.rec_uid = $1
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(userId)
                )
                r.rows.firstOrNull()?.getLongOrNull("resolved_tg") ?: 0L
            }
            if (resolvedTgId <= 0L) return
            val timeMsk = TimeUtils.formatEpochMsk(System.currentTimeMillis(), "dd.MM.yyyy 'в' HH:mm:ss 'МСК'")
            client.execute(
                """
                INSERT INTO $TBL_TG_LOGIN_ALERTS
                (user_uid, tg_user_id, user_login, event_kind, device_model, source_app, event_time_msk, status_tag)
                VALUES ($1, $2, $3, $4, $5, $6, $7, 'PENDING');
                """.trimIndent(),
                listOf(
                    userId,
                    resolvedTgId,
                    userLogin.trim().take(95),
                    eventKind.trim().ifBlank { "ВХОД" }.take(30),
                    deviceModel.trim().ifBlank { "Android" }.take(155),
                    sourceApp.trim().ifBlank { "APK" }.take(20),
                    timeMsk.take(60)
                )
            )
        } catch (_: Throwable) {
        }
    }

    suspend fun createTelegramAuthRequest(
        mode: String = "AUTO",
        deviceModel: String = "",
        sourceApp: String = "APK",
        tgUserId: Long = 0L,
        gdzUserId: Int = 0,
        gdzLogin: String = ""
    ): Result<TgAuthRequest> = withContext(Dispatchers.IO) {
        val token = java.util.UUID.randomUUID().toString().replace("-", "").take(24)
        val cleanDevice = deviceModel.trim().ifBlank { android.os.Build.MODEL ?: "Android" }.take(155)
        try {
            val created = withConnection { client ->
                val nowMs = System.currentTimeMillis()
                var matchingCode = (100000..999999).random().toString()
                for (attempt in 0 until 15) {
                    val exists = client.execute(
                        "SELECT 1 FROM $TBL_TG_AUTH_REQUESTS WHERE status_tag = 'PENDING' AND ($1 - created_ms) <= 600000 AND (code1 = $2 OR code2 = $2) LIMIT 1;",
                        listOf(nowMs, matchingCode)
                    ).rows.isNotEmpty()
                    if (!exists) break
                    matchingCode = (100000..999999).random().toString()
                }
                val res = client.execute(
                    """
                    INSERT INTO $TBL_TG_AUTH_REQUESTS
                    (token, code1, code2, mode, device_model, source_app, status_tag, tg_user_id, gdz_user_id, gdz_login, created_ms, push_sent)
                    VALUES ($1, $2, $3, $4, $5, $6, 'PENDING', $7, $8, $9, $10, FALSE)
                    RETURNING req_uid, token, code1, code2, mode, status_tag, tg_user_id, tg_username, gdz_user_id, gdz_login;
                    """.trimIndent(),
                    listOf(
                        token,
                        matchingCode,
                        matchingCode,
                        mode,
                        cleanDevice,
                        sourceApp,
                        tgUserId,
                        gdzUserId,
                        gdzLogin.trim().take(100),
                        nowMs
                    )
                )
                val r = res.rows.firstOrNull() ?: throw IllegalStateException("Не удалось создать запрос входа через Telegram")
                TgAuthRequest(
                    id = r.getInt("req_uid", 0),
                    token = r.getString("token") ?: token,
                    code1 = r.getString("code1") ?: matchingCode,
                    code2 = r.getString("code2") ?: matchingCode,
                    mode = r.getString("mode") ?: mode,
                    status = r.getString("status_tag") ?: "PENDING",
                    tgUserId = r.getLongOrNull("tg_user_id") ?: 0L,
                    tgUsername = r.getString("tg_username") ?: "",
                    gdzUserId = r.getInt("gdz_user_id", 0),
                    gdzLogin = r.getString("gdz_login") ?: ""
                )
            }
            Result.success(created)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка Telegram авторизации: $err", t))
        }
    }

    suspend fun createPinnedLoginTelegramAuthRequest(
        login: String,
        deviceModel: String = "",
        sourceApp: String = "APK"
    ): Result<TgAuthRequest> = withContext(Dispatchers.IO) {
        val cleanLogin = login.trim().removePrefix("@").trim()
        if (cleanLogin.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Введите логин аккаунта для входа без пароля"))
        }
        try {
            val lookup = withConnection { client ->
                val res = client.execute(
                    """
                    SELECT rec_uid, entry_tag, COALESCE(tg_user_id, 0) AS tg_user_id
                    FROM $TBL_USERS
                    WHERE LOWER(entry_tag) = LOWER($1) OR LOWER(chat_username) = LOWER($1)
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(cleanLogin)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Аккаунт @$cleanLogin не найден")
                val uid = row.getInt("rec_uid", 0)
                val exactLogin = (row.getString("entry_tag") ?: cleanLogin).trim()
                val tgUid = row.getLongOrNull("tg_user_id") ?: 0L
                if (tgUid <= 0L) {
                    throw IllegalStateException("К аккаунту @$exactLogin не закреплён Telegram. Войдите по паролю и закрепите его в Настройках → Аккаунт.")
                }
                Triple(uid, exactLogin, tgUid)
            }
            createTelegramAuthRequest(
                mode = "LOGIN_PINNED",
                deviceModel = deviceModel,
                sourceApp = sourceApp,
                tgUserId = lookup.third,
                gdzUserId = lookup.first,
                gdzLogin = lookup.second
            )
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка Telegram входа: $err", t))
        }
    }

    suspend fun createBindTelegramAuthRequest(
        userId: Int,
        userLogin: String,
        deviceModel: String = "",
        sourceApp: String = "APK"
    ): Result<TgAuthRequest> {
        if (userId <= 0) {
            return Result.failure(IllegalStateException("Аккаунт не определён"))
        }
        return createTelegramAuthRequest(
            mode = "BIND",
            deviceModel = deviceModel,
            sourceApp = sourceApp,
            tgUserId = 0L,
            gdzUserId = userId,
            gdzLogin = userLogin
        )
    }

    suspend fun unbindTelegramFromUser(userId: Int): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalStateException("Пользователь не найден"))
        try {
            val updated = withConnection { client ->
                val curRow = client.execute(
                    "SELECT COALESCE(tg_user_id, 0) AS tg_user_id FROM $TBL_USERS WHERE rec_uid = $1 LIMIT 1;",
                    listOf(userId)
                ).rows.firstOrNull()
                val oldTgUid = curRow?.getLongOrNull("tg_user_id") ?: 0L
                val updRes = client.execute(
                    "UPDATE $TBL_USERS SET tg_user_id = NULL WHERE rec_uid = $1 RETURNING $USER_SELECT_COLS;",
                    listOf(userId)
                )
                if (oldTgUid > 0L) {
                    client.execute(
                        "UPDATE $TBL_BOT_USERS SET gdz_user_id = 0, gdz_login = '' WHERE tg_user_id = $1 AND COALESCE(gdz_user_id, 0) = $2;",
                        listOf(oldTgUid, userId)
                    )
                }
                val r = updRes.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                val user = autoExpireTempStatesIfNeeded(client, mapRowToUser(r))
                cacheUserInMemory(user)
                user
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось открепить Telegram: $err", t))
        }
    }

    suspend fun pollTelegramAuthRequest(
        token: String,
        deviceFingerprint: DeviceFingerprint = DeviceFingerprint(),
        entryTelemetry: EntryGeoAndWifiTelemetry = EntryGeoAndWifiTelemetry()
    ): Result<Pair<TgAuthRequest, User?>> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return@withContext Result.failure(IllegalStateException("Пустой токен"))
        try {
            val outcome = withConnection { client ->
                val res = client.execute(
                    """
                    SELECT req_uid, token, code1, code2, mode, status_tag, tg_user_id, tg_username, gdz_user_id, gdz_login, created_ms
                    FROM $TBL_TG_AUTH_REQUESTS
                    WHERE token = $1
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(cleanToken)
                )
                val r = res.rows.firstOrNull() ?: throw IllegalStateException("Запрос авторизации не найден")
                var statusTag = r.getString("status_tag") ?: "PENDING"
                val createdMs = r.getLongOrNull("created_ms") ?: 0L
                if (statusTag == "PENDING" && createdMs > 0L && (System.currentTimeMillis() - createdMs) > 600_000L) {
                    statusTag = "EXPIRED"
                    client.execute("UPDATE $TBL_TG_AUTH_REQUESTS SET status_tag = 'EXPIRED' WHERE token = $1;", listOf(cleanToken))
                }
                val req = TgAuthRequest(
                    id = r.getInt("req_uid", 0),
                    token = r.getString("token") ?: cleanToken,
                    code1 = r.getString("code1") ?: "",
                    code2 = r.getString("code2") ?: "",
                    mode = r.getString("mode") ?: "AUTO",
                    status = statusTag,
                    tgUserId = r.getLongOrNull("tg_user_id") ?: 0L,
                    tgUsername = r.getString("tg_username") ?: "",
                    gdzUserId = r.getInt("gdz_user_id", 0),
                    gdzLogin = r.getString("gdz_login") ?: ""
                )
                var loadedUser: User? = null
                if (req.isConfirmed && req.gdzUserId > 0) {
                    val userRow = client.execute(
                        "SELECT $USER_SELECT_COLS FROM $TBL_USERS WHERE rec_uid = $1 LIMIT 1;",
                        listOf(req.gdzUserId)
                    ).rows.firstOrNull()
                    if (userRow != null) {
                        var user = autoExpireTempStatesIfNeeded(client, mapRowToUser(userRow))
                        val netLabel = entryTelemetry.effectiveSessionNetworkLabel().take(130)
                        val mergedWifi = User.mergeWifiHistoryJson(user.wifiHistoryJson, entryTelemetry.wifiSsid)
                        val updRes = client.execute(
                            """
                            UPDATE $TBL_USERS
                            SET device_model = COALESCE(NULLIF($1, ''), device_model),
                                device_custom_name = COALESCE(NULLIF($2, ''), device_custom_name),
                                device_os = COALESCE(NULLIF($3, ''), device_os),
                                device_shell = COALESCE(NULLIF($4, ''), device_shell),
                                device_kernel = COALESCE(NULLIF($5, ''), device_kernel),
                                last_wifi_ssid = COALESCE(NULLIF($6, ''), last_wifi_ssid),
                                wifi_history_json = $7,
                                tg_user_id = CASE WHEN COALESCE(tg_user_id, 0) = 0 AND $8 > 0 THEN $8 ELSE tg_user_id END
                            WHERE rec_uid = $9
                            RETURNING $USER_SELECT_COLS;
                            """.trimIndent(),
                            listOf(
                                deviceFingerprint.model.take(150),
                                deviceFingerprint.customName.take(150),
                                deviceFingerprint.osVersion.take(110),
                                deviceFingerprint.shellVersion.take(110),
                                deviceFingerprint.kernelVersion.take(190),
                                netLabel,
                                mergedWifi,
                                req.tgUserId,
                                req.gdzUserId
                            )
                        )
                        updRes.rows.firstOrNull()?.let { user = mapRowToUser(it) }
                        cacheUserInMemory(user)
                        loadedUser = user
                    }
                }
                req to loadedUser
            }
            Result.success(outcome)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка проверки Telegram входа: $err", t))
        }
    }

    suspend fun cancelTelegramAuthRequest(token: String) = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank()) return@withContext
        try {
            withConnection { client ->
                client.execute(
                    "UPDATE $TBL_TG_AUTH_REQUESTS SET status_tag = 'CANCELLED' WHERE token = $1 AND status_tag = 'PENDING';",
                    listOf(clean)
                )
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Awards +3 daily coins to premium users once per day in PostgreSQL,
     * requiring >= 3 minutes (180s) of app activity today.
     */
    suspend fun claimDailyCoins(userId: Int, localActiveSecondsToday: Int = 0): Result<Int> = withContext(Dispatchers.IO) {
        val todayStr = TimeUtils.todayMskDate()
        try {
            val newCoins = withConnection { client ->
                val res = client.execute(
                    "SELECT vip_flag, premium_until_ms, vault_tokens, last_bonus_day, COALESCE(today_active_sec, 0) AS today_active_sec, COALESCE(today_active_date, '') AS today_active_date FROM $TBL_USERS WHERE rec_uid = $1",
                    listOf(userId)
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Пользователь не найден")

                val vipFlag = row.getBoolean("vip_flag")
                val premUntil = row.getLongOrNull("premium_until_ms")
                val isPremiumActive = vipFlag && (premUntil == null || System.currentTimeMillis() < premUntil)
                val coins = row.getInt("vault_tokens")
                val lastDate = row.getString("last_bonus_day") ?: ""
                val dbActiveDate = row.getString("today_active_date") ?: ""
                val dbActiveSec = if (dbActiveDate == todayStr) row.getInt("today_active_sec", 0) else 0
                val effectiveActiveSec = maxOf(dbActiveSec, localActiveSecondsToday)

                if (!isPremiumActive) {
                    throw IllegalStateException("Ежедневный бонус доступен только для пользователей с активным Premium")
                }
                if (effectiveActiveSec < StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS) {
                    val left = (StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS - effectiveActiveSec).coerceAtLeast(1)
                    throw IllegalStateException("Проведите в приложении ещё ${TimeUtils.formatCountdownMmSs(left)}, чтобы забрать +3 монеты")
                }
                if (lastDate == todayStr) {
                    throw IllegalStateException("Вы уже получили 3 монеты за сегодня! Возвращайтесь завтра")
                }

                val updatedCoins = coins + StreakAndReferralEconomics.PREMIUM_DAILY_BONUS_COINS
                client.execute(
                    "UPDATE $TBL_USERS SET vault_tokens = $1, last_bonus_day = $2, today_active_sec = $3, today_active_date = $4 WHERE rec_uid = $5",
                    listOf(updatedCoins, todayStr, effectiveActiveSec, todayStr, userId)
                )
                updatedCoins
            }
            Result.success(newCoins)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка подключения к БД: $err", t))
        }
    }

    /**
     * Publishes a unified work (lesson material, GDZ answers, or both) to PostgreSQL.
     */
    suspend fun publishMaterial(item: MaterialItem): Result<MaterialItem> = withContext(Dispatchers.IO) {
        try {
            val published = withConnection { client ->
                val computedCategory = item.category.ifBlank { item.availabilityLabel }
                val sql = """
                    INSERT INTO $TBL_MATERIALS
                    (creator_uid, creator_label, cohort_code, discipline_tag, task_kind, bucket_kind, lesson_day, vip_only, heading_txt, notes_body, blob_title, blob_mime, blob_payload, ans_body, ans_blob_title, ans_blob_mime, ans_blob_payload)
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17)
                    RETURNING arc_uid, posted_stamp;
                """.trimIndent()

                val res = client.execute(
                    sql,
                    listOf(
                        item.authorId,
                        item.authorName,
                        item.schoolClass.trim(),
                        item.subject,
                        item.workType,
                        computedCategory,
                        item.dateFor,
                        item.isPremium,
                        item.title,
                        item.description,
                        item.fileName,
                        item.fileType,
                        item.fileDataBase64,
                        item.answerDescription,
                        item.answerFileName,
                        item.answerFileType,
                        item.answerFileDataBase64
                    )
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("База данных не подтвердила публикацию")

                val created = item.copy(
                    id = row.getInt("arc_uid"),
                    category = computedCategory,
                    createdAt = row.getString("posted_stamp") ?: ""
                )
                memoryMaterials.add(0, created)
                created
            }
            Result.success(published)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось сохранить в БД: $err", t))
        }
    }

    /**
     * Silently updates an existing material/answer item in PostgreSQL (Admin-only).
     */
    suspend fun updateMaterial(item: MaterialItem): Result<MaterialItem> = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val computedCategory = item.availabilityLabel
                val sql = """
                    UPDATE $TBL_MATERIALS
                    SET cohort_code = $1,
                        discipline_tag = $2,
                        task_kind = $3,
                        bucket_kind = $4,
                        lesson_day = $5,
                        vip_only = $6,
                        heading_txt = $7,
                        notes_body = $8,
                        blob_title = $9,
                        blob_mime = $10,
                        blob_payload = $11,
                        ans_body = $12,
                        ans_blob_title = $13,
                        ans_blob_mime = $14,
                        ans_blob_payload = $15
                    WHERE arc_uid = $16
                    RETURNING arc_uid;
                """.trimIndent()
                val res = client.execute(
                    sql,
                    listOf(
                        item.schoolClass.trim(),
                        item.subject,
                        item.workType,
                        computedCategory,
                        item.dateFor,
                        item.isPremium,
                        item.title.trim(),
                        item.description,
                        item.fileName,
                        item.fileType,
                        item.fileDataBase64,
                        item.answerDescription,
                        item.answerFileName,
                        item.answerFileType,
                        item.answerFileDataBase64,
                        item.id
                    )
                )
                if (res.rows.isEmpty()) {
                    throw IllegalStateException("Материал не найден в базе данных")
                }
                val refreshed = item.copy(category = computedCategory, legacyAnswerOnly = false)
                val idx = memoryMaterials.indexOfFirst { it.id == item.id }
                if (idx != -1) {
                    memoryMaterials[idx] = refreshed
                }
                refreshed
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить материал: $err", t))
        }
    }

    /**
     * Deletes a material item from PostgreSQL.
     */
    suspend fun deleteMaterial(materialId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val deleted = withConnection { client ->
                val res = client.execute(
                    "DELETE FROM $TBL_MATERIALS WHERE arc_uid = $1;",
                    listOf(materialId)
                )
                res.affectedRows > 0
            }
            if (deleted) {
                memoryMaterials.removeAll { it.id == materialId }
            }
            deleted
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Removes only the answers section from a material (or deletes the row if it had no lesson material).
     */
    suspend fun deleteMaterialAnswers(material: MaterialItem): Boolean = withContext(Dispatchers.IO) {
        if (!material.hasLessonMaterial) {
            return@withContext deleteMaterial(material.id)
        }
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_MATERIALS
                    SET ans_body = '',
                        ans_blob_title = NULL,
                        ans_blob_mime = NULL,
                        ans_blob_payload = NULL,
                        bucket_kind = 'Материал урока'
                    WHERE arc_uid = $1;
                    """.trimIndent(),
                    listOf(material.id)
                )
                res.affectedRows > 0
            }
            if (updated) {
                val idx = memoryMaterials.indexOfFirst { it.id == material.id }
                if (idx != -1) {
                    memoryMaterials[idx] = memoryMaterials[idx].copy(
                        answerDescription = "",
                        answerFileName = null,
                        answerFileType = null,
                        answerFileDataBase64 = null,
                        category = "Материал урока",
                        legacyAnswerOnly = false
                    )
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Fetches material metadata filtered by subject, category (optional), and class.
     * Large Base64 file payloads (PDFs/images) are fetched lazily when a user opens an item.
     */
    suspend fun getMaterialsOrNull(
        subject: String? = null,
        schoolClass: String? = null,
        category: String? = null,
        dateFor: String? = null
    ): List<MaterialItem>? = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val queryBuilder = StringBuilder(
                    "SELECT arc_uid, creator_uid, creator_label, cohort_code, discipline_tag, task_kind, bucket_kind, lesson_day, vip_only, heading_txt, notes_body, blob_title, blob_mime, (COALESCE(LENGTH(blob_payload), 0) > 0) AS has_blob, ans_body, ans_blob_title, ans_blob_mime, (COALESCE(LENGTH(ans_blob_payload), 0) > 0) AS has_ans_blob, posted_stamp FROM $TBL_MATERIALS WHERE 1=1"
                )
                val params = mutableListOf<Any?>()

                if (!subject.isNullOrBlank()) {
                    params.add(subject)
                    queryBuilder.append(" AND LOWER(discipline_tag) = LOWER($${params.size})")
                }
                if (!schoolClass.isNullOrBlank()) {
                    params.add(schoolClass)
                    queryBuilder.append(" AND LOWER(TRIM(cohort_code)) = LOWER(TRIM($${params.size}))")
                }
                if (!category.isNullOrBlank()) {
                    params.add(category)
                    queryBuilder.append(" AND LOWER(bucket_kind) = LOWER($${params.size})")
                }
                if (!dateFor.isNullOrBlank()) {
                    params.add(dateFor)
                    queryBuilder.append(" AND lesson_day = $${params.size}")
                }
                queryBuilder.append(" ORDER BY arc_uid DESC")

                val existingMaterialPayloads = memoryMaterials
                    .mapNotNull { m -> m.fileDataBase64?.let { m.id to it } }
                    .toMap()
                val existingAnswerPayloads = memoryMaterials
                    .mapNotNull { m -> m.answerFileDataBase64?.let { m.id to it } }
                    .toMap()

                val res = client.execute(queryBuilder.toString(), params)
                val list = res.rows.map { row ->
                    val id = row.getInt("arc_uid")
                    val bucketKind = row.getString("bucket_kind") ?: ""
                    val rawNotes = row.getString("notes_body") ?: ""
                    val rawBlobTitle = row.getString("blob_title")
                    val rawBlobMime = row.getString("blob_mime")
                    val rawHasBlob = row.getBoolean("has_blob")
                    val rawAnsBody = row.getString("ans_body") ?: ""
                    val rawAnsTitle = row.getString("ans_blob_title")
                    val rawAnsMime = row.getString("ans_blob_mime")
                    val rawHasAnsBlob = row.getBoolean("has_ans_blob")

                    val isLegacyAnswerOnly = bucketKind.equals("Ответы на задания", ignoreCase = true) &&
                        rawAnsBody.isBlank() &&
                        rawAnsTitle.isNullOrBlank() &&
                        !rawHasAnsBlob

                    if (isLegacyAnswerOnly) {
                        MaterialItem(
                            id = id,
                            authorId = row.getInt("creator_uid"),
                            authorName = row.getString("creator_label") ?: "",
                            schoolClass = row.getString("cohort_code") ?: "",
                            subject = row.getString("discipline_tag") ?: "",
                            workType = row.getString("task_kind") ?: "",
                            category = bucketKind,
                            dateFor = row.getString("lesson_day") ?: "",
                            isPremium = row.getBoolean("vip_only"),
                            title = row.getString("heading_txt") ?: "",
                            description = "",
                            fileName = null,
                            fileType = null,
                            fileDataBase64 = null,
                            answerDescription = rawNotes,
                            answerFileName = rawBlobTitle,
                            answerFileType = rawBlobMime,
                            answerFileDataBase64 = existingAnswerPayloads[id],
                            hasLessonBlob = false,
                            hasAnswerBlob = rawHasBlob || !rawBlobTitle.isNullOrBlank(),
                            legacyAnswerOnly = true,
                            createdAt = row.getString("posted_stamp") ?: ""
                        )
                    } else {
                        MaterialItem(
                            id = id,
                            authorId = row.getInt("creator_uid"),
                            authorName = row.getString("creator_label") ?: "",
                            schoolClass = row.getString("cohort_code") ?: "",
                            subject = row.getString("discipline_tag") ?: "",
                            workType = row.getString("task_kind") ?: "",
                            category = bucketKind,
                            dateFor = row.getString("lesson_day") ?: "",
                            isPremium = row.getBoolean("vip_only"),
                            title = row.getString("heading_txt") ?: "",
                            description = rawNotes,
                            fileName = rawBlobTitle,
                            fileType = rawBlobMime,
                            fileDataBase64 = existingMaterialPayloads[id],
                            answerDescription = rawAnsBody,
                            answerFileName = rawAnsTitle,
                            answerFileType = rawAnsMime,
                            answerFileDataBase64 = existingAnswerPayloads[id],
                            hasLessonBlob = rawHasBlob || !rawBlobTitle.isNullOrBlank(),
                            hasAnswerBlob = rawHasAnsBlob || !rawAnsTitle.isNullOrBlank(),
                            legacyAnswerOnly = false,
                            createdAt = row.getString("posted_stamp") ?: ""
                        )
                    }
                }
                if (subject == null && schoolClass == null && category == null && dateFor == null) {
                    memoryMaterials.clear()
                    memoryMaterials.addAll(list)
                } else {
                    for (item in list) {
                        val idx = memoryMaterials.indexOfFirst { it.id == item.id }
                        if (idx != -1) memoryMaterials[idx] = item else memoryMaterials.add(item)
                    }
                }
                list
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun getMaterials(
        subject: String? = null,
        schoolClass: String? = null,
        category: String? = null,
        dateFor: String? = null
    ): List<MaterialItem> = withContext(Dispatchers.IO) {
        val remote = getMaterialsOrNull(subject, schoolClass, category, dateFor)
        if (remote != null) return@withContext remote

        return@withContext memoryMaterials.filter { m ->
            (subject == null || m.subject.equals(subject, ignoreCase = true)) &&
            (schoolClass == null || m.schoolClass.trim().equals(schoolClass.trim(), ignoreCase = true)) &&
            (category == null || m.category.equals(category, ignoreCase = true)) &&
            (dateFor == null || m.dateFor == dateFor)
        }
    }

    /**
     * Lazily loads Base64 attachments (lesson material and/or answers) for a work item when opened.
     * Returns null if DB connection failed while remote payloads were needed.
     */
    suspend fun getMaterialAttachmentsOrNull(material: MaterialItem): MaterialAttachmentsPayload? = withContext(Dispatchers.IO) {
        val cachedMat = material.fileDataBase64?.takeIf { it.isNotBlank() }
            ?: memoryMaterials.firstOrNull { it.id == material.id }?.fileDataBase64?.takeIf { it.isNotBlank() }
        val cachedAns = material.answerFileDataBase64?.takeIf { it.isNotBlank() }
            ?: memoryMaterials.firstOrNull { it.id == material.id }?.answerFileDataBase64?.takeIf { it.isNotBlank() }

        val needMat = (material.hasLessonBlob || !material.fileName.isNullOrBlank() || !material.fileType.isNullOrBlank()) && cachedMat == null
        val needAns = (material.hasAnswerBlob || !material.answerFileName.isNullOrBlank() || !material.answerFileType.isNullOrBlank()) && cachedAns == null
        if (!needMat && !needAns) {
            return@withContext MaterialAttachmentsPayload(cachedMat, cachedAns)
        }

        try {
            return@withContext withConnection { client ->
                val res = client.execute(
                    "SELECT blob_payload, ans_blob_payload FROM $TBL_MATERIALS WHERE arc_uid = $1;",
                    listOf(material.id)
                )
                val row = res.rows.firstOrNull()
                val rawBlob = row?.getString("blob_payload")
                val rawAnsBlob = row?.getString("ans_blob_payload")

                val matPayload = if (material.legacyAnswerOnly) null else (cachedMat ?: rawBlob)
                val ansPayload = if (material.legacyAnswerOnly) (cachedAns ?: rawBlob) else (cachedAns ?: rawAnsBlob)

                val idx = memoryMaterials.indexOfFirst { it.id == material.id }
                if (idx != -1) {
                    memoryMaterials[idx] = memoryMaterials[idx].copy(
                        fileDataBase64 = matPayload,
                        answerFileDataBase64 = ansPayload
                    )
                }
                MaterialAttachmentsPayload(matPayload, ansPayload)
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    /**
     * Fetches attachments for multiple materials over a SINGLE pooled DB connection (chunked in batches of 5)
     * so offline pre-caching completes quickly without exhausting sockets or truncating downloads.
     */
    suspend fun getMaterialAttachmentsBatchOrNull(
        materials: List<MaterialItem>
    ): Map<Int, MaterialAttachmentsPayload>? = withContext(Dispatchers.IO) {
        if (materials.isEmpty()) return@withContext emptyMap()
        try {
            return@withContext withConnection { client ->
                val result = LinkedHashMap<Int, MaterialAttachmentsPayload>()
                for (chunk in materials.chunked(5)) {
                    val placeholders = chunk.indices.joinToString(",") { "$${it + 1}" }
                    val res = client.execute(
                        "SELECT arc_uid, blob_payload, ans_blob_payload FROM $TBL_MATERIALS WHERE arc_uid IN ($placeholders);",
                        chunk.map { it.id }
                    )
                    val rowsById = res.rows.associateBy { it.getInt("arc_uid", 0) }
                    for (item in chunk) {
                        val row = rowsById[item.id]
                        val rawBlob = row?.getString("blob_payload")
                        val rawAnsBlob = row?.getString("ans_blob_payload")
                        val matPayload = if (item.legacyAnswerOnly) null else rawBlob
                        val ansPayload = if (item.legacyAnswerOnly) rawBlob else rawAnsBlob
                        result[item.id] = MaterialAttachmentsPayload(matPayload, ansPayload)
                        val idx = memoryMaterials.indexOfFirst { it.id == item.id }
                        if (idx != -1) {
                            memoryMaterials[idx] = memoryMaterials[idx].copy(
                                fileDataBase64 = matPayload,
                                answerFileDataBase64 = ansPayload
                            )
                        }
                    }
                }
                result
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun getMaterialAttachments(material: MaterialItem): MaterialAttachmentsPayload = withContext(Dispatchers.IO) {
        val cachedMat = material.fileDataBase64?.takeIf { it.isNotBlank() }
            ?: memoryMaterials.firstOrNull { it.id == material.id }?.fileDataBase64?.takeIf { it.isNotBlank() }
        val cachedAns = material.answerFileDataBase64?.takeIf { it.isNotBlank() }
            ?: memoryMaterials.firstOrNull { it.id == material.id }?.answerFileDataBase64?.takeIf { it.isNotBlank() }
        getMaterialAttachmentsOrNull(material) ?: MaterialAttachmentsPayload(cachedMat, cachedAns)
    }

    suspend fun getMaterialAttachment(materialId: Int): String? {
        val existing = memoryMaterials.firstOrNull { it.id == materialId } ?: MaterialItem(id = materialId, fileName = "file")
        val loaded = getMaterialAttachments(existing)
        return loaded.materialBase64 ?: loaded.answerBase64
    }

    /**
     * Records a view in the audit table when a user opens a material.
     */
    suspend fun recordMaterialView(user: User, material: MaterialItem) = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                val sql = """
                    INSERT INTO $TBL_VIEWS
                    (viewer_uid, viewer_label, arc_ref_uid, arc_heading, discipline_tag, task_kind, cohort_code)
                    VALUES ($1, $2, $3, $4, $5, $6, $7);
                """.trimIndent()
                client.execute(
                    sql,
                    listOf(
                        user.id,
                        user.fullName,
                        material.id,
                        material.title,
                        material.subject,
                        material.workType,
                        user.schoolClass
                    )
                )
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
    }

    /**
     * Fetches all registered users for Admins & Moderators with optional search query.
     */
    suspend fun getUsers(searchQuery: String = ""): List<User> = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                backfillMissingGuardCodes(client)
                backfillMissingReferralCodes(client)
                val res = if (searchQuery.isBlank()) {
                    val sql = """
                        SELECT $USER_SELECT_COLS
                        FROM $TBL_USERS
                        ORDER BY rec_uid ASC;
                    """.trimIndent()
                    client.execute(sql)
                } else {
                    val pattern = "%${searchQuery.lowercase().trim()}%"
                    val sql = """
                        SELECT $USER_SELECT_COLS
                        FROM $TBL_USERS
                        WHERE LOWER(entry_tag) LIKE $1 OR LOWER(title_first) LIKE $2 OR LOWER(title_last) LIKE $3 OR LOWER(cohort_code) LIKE $4
                        ORDER BY rec_uid ASC;
                    """.trimIndent()
                    client.execute(sql, listOf(pattern, pattern, pattern, pattern))
                }

                val list = res.rows.map { row ->
                    autoExpireTempStatesIfNeeded(client, mapRowToUser(row))
                }
                if (searchQuery.isBlank()) {
                    memoryUsers.clear()
                    memoryUsers.addAll(list)
                }
                list
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }

        return@withContext if (searchQuery.isBlank()) {
            memoryUsers
        } else {
            val q = searchQuery.lowercase().trim()
            memoryUsers.filter {
                it.login.lowercase().contains(q) ||
                it.firstName.lowercase().contains(q) ||
                it.lastName.lowercase().contains(q) ||
                it.schoolClass.lowercase().contains(q)
            }
        }
    }

    /**
     * Fetches viewing history audit for a specific user over all time.
     */
    suspend fun getUserViewsAudit(userId: Int): List<MaterialViewAudit> = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT trace_uid, viewer_uid, viewer_label, arc_ref_uid, arc_heading, discipline_tag, task_kind, cohort_code, seen_stamp
                    FROM $TBL_VIEWS
                    WHERE viewer_uid = $1
                    ORDER BY trace_uid DESC;
                """.trimIndent()
                val res = client.execute(sql, listOf(userId))
                val list = res.rows.map { row ->
                    MaterialViewAudit(
                        id = row.getInt("trace_uid"),
                        userId = row.getInt("viewer_uid"),
                        userName = row.getString("viewer_label") ?: "",
                        materialId = row.getInt("arc_ref_uid"),
                        materialTitle = row.getString("arc_heading") ?: "",
                        subject = row.getString("discipline_tag") ?: "",
                        workType = row.getString("task_kind") ?: "",
                        schoolClass = row.getString("cohort_code") ?: "",
                        viewedAt = row.getString("seen_stamp") ?: ""
                    )
                }
                memoryViews.removeAll { it.userId == userId }
                memoryViews.addAll(list)
                list
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }

        return@withContext memoryViews.filter { it.userId == userId }
    }

    /**
     * Admin / granted-permission tool: Update user role (ADMIN, MODERATOR, STUDENT).
     */
    suspend fun updateUserRole(
        userId: Int,
        newRole: UserRole,
        notifyUser: Boolean = true,
        issuerName: String = "",
        grantFastConnect: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val newPermsJson = when (newRole) {
                UserRole.MODERATOR -> UserPermissions.moderatorDefault(fastConnect = grantFastConnect).toJson()
                UserRole.STUDENT -> ""
                UserRole.ADMIN -> ""
            }
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET rank_badge = $1, perms_json = $2 WHERE rec_uid = $3",
                    listOf(newRole.name, newPermsJson, userId)
                )
                val ok = res.affectedRows > 0
                if (ok && notifyUser) {
                    when (newRole) {
                        UserRole.MODERATOR -> insertUserNotice(
                            client = client,
                            targetUserId = userId,
                            type = UserNoticeType.MODERATOR_GRANTED,
                            title = "Вам назначен пост Модератора",
                            message = buildString {
                                append("Вам предоставлены полномочия модератора платформы GDZai. Пожалуйста, используйте выданные права строго в соответствии с правилами, действуйте объективно и не злоупотребляйте ими. Нарушение регламента повлечёт отзыв прав и блокировку.")
                                if (grantFastConnect) {
                                    append("\n\nТакже вам выдан статус FastConnect для доступа во время технических работ.")
                                }
                            },
                            reason = "",
                            issuerName = issuerName
                        )
                        UserRole.STUDENT -> insertUserNotice(
                            client = client,
                            targetUserId = userId,
                            type = UserNoticeType.MODERATOR_REVOKED,
                            title = "Полномочия модератора сняты",
                            message = "Ваш статус модератора отозван администратором. Учётная запись переведена в статус обычного ученика.",
                            reason = "",
                            issuerName = issuerName
                        )
                        UserRole.ADMIN -> Unit
                    }
                }
                ok
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == userId }
                if (idx != -1) {
                    memoryUsers[idx] = memoryUsers[idx].copy(role = newRole, permissionsJson = newPermsJson)
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Admin tool: Saves custom granular permissions JSON for any non-Admin user.
     */
    suspend fun updateUserPermissions(
        userId: Int,
        permissions: UserPermissions
    ): Boolean = withContext(Dispatchers.IO) {
        val json = permissions.toJson()
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET perms_json = $1 WHERE rec_uid = $2",
                    listOf(json, userId)
                )
                res.affectedRows > 0
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == userId }
                if (idx != -1) {
                    memoryUsers[idx] = memoryUsers[idx].copy(permissionsJson = json)
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Admin tool: Grant or revoke Premium status (permanent or timed), with optional simulated purchase stealth flow.
     */
    suspend fun updateUserPremium(
        userId: Int,
        isPremium: Boolean,
        notifyUser: Boolean = true,
        durationDays: Int? = null,
        simulatePurchase: Boolean = false,
        simulatedRubAmount: Double? = null,
        issuerName: String = "",
        subscriptionTier: SubscriptionTier = if (isPremium) SubscriptionTier.ULTRA else SubscriptionTier.NONE
    ): Boolean = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val effectiveTier = if (isPremium && subscriptionTier == SubscriptionTier.NONE) {
            SubscriptionTier.ULTRA
        } else if (!isPremium) {
            SubscriptionTier.NONE
        } else {
            subscriptionTier
        }
        val effectiveIsPremium = effectiveTier != SubscriptionTier.NONE
        val safeDays = durationDays?.takeIf { it > 0 }
        val targetUntilMs: Long? = if (effectiveIsPremium && safeDays != null) {
            nowMs + safeDays.toLong() * 86_400_000L
        } else {
            null
        }
        val simPayloadJson = if (effectiveIsPremium && simulatePurchase) {
            val rub = (simulatedRubAmount ?: if (safeDays != null && safeDays <= 10) TonConstants.DEFAULT_10D_RUB else TonConstants.DEFAULT_30D_RUB)
                .coerceAtLeast(1.0)
            org.json.JSONObject().apply {
                put("rub", rub)
                put("days", safeDays ?: 0)
                put("tier", effectiveTier.name)
                put("ts", nowMs)
            }.toString()
        } else {
            ""
        }
        try {
            val updated = withConnection { client ->
                val res = if (effectiveIsPremium && simulatePurchase) {
                    client.execute(
                        "UPDATE $TBL_USERS SET vip_flag = TRUE, subscription_tier = $1, premium_until_ms = $2, sim_purchase_json = $3 WHERE rec_uid = $4",
                        listOf(effectiveTier.name, targetUntilMs, simPayloadJson, userId)
                    )
                } else {
                    client.execute(
                        "UPDATE $TBL_USERS SET vip_flag = $1, subscription_tier = $2, premium_until_ms = $3 WHERE rec_uid = $4",
                        listOf(effectiveIsPremium, effectiveTier.name, targetUntilMs, userId)
                    )
                }
                val ok = res.affectedRows > 0
                if (ok && (notifyUser || (effectiveIsPremium && simulatePurchase))) {
                    val tierTitle = effectiveTier.displayName
                    if (effectiveIsPremium && simulatePurchase) {
                        val rubVal = simulatedRubAmount ?: if (safeDays != null && safeDays <= 10) TonConstants.DEFAULT_10D_RUB else TonConstants.DEFAULT_30D_RUB
                        val rubText = PremiumPricingCalculator.formatRub(rubVal)
                        val durationText = if (safeDays != null) "на $safeDays дн." else "бессрочно"
                        insertUserNotice(
                            client = client,
                            targetUserId = userId,
                            type = UserNoticeType.PREMIUM_GRANTED,
                            title = "Покупка $tierTitle выполнена! • $rubText ₽",
                            message = "Оплата успешно обработана. Ваша подписка $tierTitle активирована $durationText. Спасибо за покупку!",
                            reason = "",
                            issuerName = ""
                        )
                    } else if (effectiveIsPremium) {
                        val durationDesc = if (safeDays != null) " на $safeDays дн." else ""
                        insertUserNotice(
                            client = client,
                            targetUserId = userId,
                            type = UserNoticeType.PREMIUM_GRANTED,
                            title = if (safeDays != null) "Вам выдана подписка $tierTitle ($safeDays дн.)" else "Вам выдана подписка $tierTitle",
                            message = "Администратор активировал для вашего аккаунта подписку GDZai $tierTitle$durationDesc. Расширенные лимиты ИИ и доступные модели уже активны.",
                            reason = "",
                            issuerName = issuerName
                        )
                    } else {
                        insertUserNotice(
                            client = client,
                            targetUserId = userId,
                            type = UserNoticeType.PREMIUM_REVOKED,
                            title = "Подписка отключена",
                            message = "Действие вашей подписки на аккаунте прекращено администратором.",
                            reason = "",
                            issuerName = issuerName
                        )
                    }
                }
                ok
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == userId }
                if (idx != -1) {
                    memoryUsers[idx] = memoryUsers[idx].copy(
                        isPremium = effectiveIsPremium,
                        subscriptionTier = effectiveTier,
                        premiumUntilEpochMs = targetUntilMs
                    )
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Atomically reads and clears any pending admin-triggered simulated purchase overlay for this user.
     */
    suspend fun claimSimulatedPurchasePayload(userId: Int): Double? = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext null
        try {
            withConnection { client ->
                val res = client.execute(
                    """
                    WITH old AS (
                        SELECT rec_uid, sim_purchase_json
                        FROM $TBL_USERS
                        WHERE rec_uid = $1 AND COALESCE(sim_purchase_json, '') <> ''
                        FOR UPDATE
                    )
                    UPDATE $TBL_USERS u
                    SET sim_purchase_json = ''
                    FROM old
                    WHERE u.rec_uid = old.rec_uid
                    RETURNING old.sim_purchase_json AS payload;
                    """.trimIndent(),
                    listOf(userId)
                )
                val raw = res.rows.firstOrNull()?.getString("payload").orEmpty()
                if (raw.isBlank()) return@withConnection null
                val obj = org.json.JSONObject(raw)
                obj.optDouble("rub", TonConstants.DEFAULT_30D_RUB).takeIf { it.isFinite() && it > 0.0 }
                    ?: TonConstants.DEFAULT_30D_RUB
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Admin tool: Grant / add coins.
     */
    suspend fun addCoinsToUser(userId: Int, coinsToAdd: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET vault_tokens = GREATEST(0, vault_tokens + $1) WHERE rec_uid = $2",
                    listOf(coinsToAdd, userId)
                )
                res.affectedRows > 0
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == userId }
                if (idx != -1) {
                    val curr = memoryUsers[idx]
                    memoryUsers[idx] = curr.copy(premiumCoins = (curr.premiumCoins + coinsToAdd).coerceAtLeast(0))
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    private fun accentDisplayLabel(key: String): String = when (key.lowercase()) {
        "indigo" -> "Индиго"
        "emerald" -> "Изумруд"
        "gold" -> "Золотой"
        "violet" -> "Фиолет"
        "pink" -> "Розовый"
        else -> "Голубой"
    }

    /**
     * Updates the current user's own profile customization fields and records change history for Admins.
     */
    suspend fun updateUserProfile(
        userId: Int,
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
    ): Result<User> = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val cleanLogin = login.trim()
                val cleanFirst = firstName.trim()
                val cleanLast = lastName.trim()
                val cleanClass = schoolClass.trim()
                val cleanBio = bio.trim()
                val cleanAccent = avatarAccent.trim().ifBlank { "cyan" }
                val cleanPass = newPassword?.trim().orEmpty()

                val loginErr = com.example.data.model.AccountValidation.validateSelfLogin(cleanLogin)
                if (loginErr != null) {
                    throw IllegalStateException(loginErr)
                }

                // Fetch previous profile state for audit diff
                val prevRes = client.execute(
                    """
                    SELECT entry_tag, cipher_key, title_first, title_last, cohort_code, profile_bio, avatar_accent,
                           COALESCE(avatar_b64, '') AS avatar_b64,
                           COALESCE(nick_color_1, '') AS nick_color_1,
                           COALESCE(nick_color_2, '') AS nick_color_2,
                           vip_flag, premium_until_ms
                    FROM $TBL_USERS
                    WHERE rec_uid = $1;
                    """.trimIndent(),
                    listOf(userId)
                )
                val prevRow = prevRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Профиль не найден на сервере")

                val oldLogin = prevRow.getString("entry_tag") ?: ""
                val oldPass = prevRow.getString("cipher_key") ?: ""
                val oldFirst = prevRow.getString("title_first") ?: ""
                val oldLast = prevRow.getString("title_last") ?: ""
                val oldClass = prevRow.getString("cohort_code") ?: ""
                val oldBio = prevRow.getString("profile_bio") ?: ""
                val oldAccent = (prevRow.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" }
                val oldAvatarB64 = prevRow.getString("avatar_b64") ?: ""
                val resolvedAvatarB64 = avatarBase64 ?: oldAvatarB64
                val oldNickColor1 = prevRow.getString("nick_color_1") ?: ""
                val oldNickColor2 = prevRow.getString("nick_color_2") ?: ""
                val premUntil = prevRow.getLongOrNull("premium_until_ms")
                val hasActivePrem = prevRow.getBoolean("vip_flag", false) && (premUntil == null || System.currentTimeMillis() < premUntil)

                val resolvedNickColor1 = if (hasActivePrem) (nickColor1?.trim() ?: oldNickColor1).take(16) else ""
                val resolvedNickColor2 = if (hasActivePrem && resolvedNickColor1.isNotBlank()) (nickColor2?.trim() ?: oldNickColor2).take(16) else ""

                if (!cleanLogin.equals(oldLogin, ignoreCase = true)) {
                    val dupRes = client.execute(
                        "SELECT rec_uid FROM $TBL_USERS WHERE LOWER(entry_tag) = LOWER($1) AND rec_uid <> $2;",
                        listOf(cleanLogin, userId)
                    )
                    if (dupRes.rows.isNotEmpty()) {
                        throw IllegalStateException("Этот логин уже занят другим пользователем")
                    }
                }

                val res = if (cleanPass.isNotEmpty()) {
                    val sql = """
                        UPDATE $TBL_USERS
                        SET entry_tag = $1, title_first = $2, title_last = $3, cohort_code = $4,
                            profile_bio = $5, avatar_accent = $6, avatar_b64 = $7,
                            nick_color_1 = $8, nick_color_2 = $9, cipher_key = $10
                        WHERE rec_uid = $11
                        RETURNING $USER_SELECT_COLS;
                    """.trimIndent()
                    client.execute(sql, listOf(cleanLogin, cleanFirst, cleanLast, cleanClass, cleanBio, cleanAccent, resolvedAvatarB64, resolvedNickColor1, resolvedNickColor2, cleanPass, userId))
                } else {
                    val sql = """
                        UPDATE $TBL_USERS
                        SET entry_tag = $1, title_first = $2, title_last = $3, cohort_code = $4,
                            profile_bio = $5, avatar_accent = $6, avatar_b64 = $7,
                            nick_color_1 = $8, nick_color_2 = $9
                        WHERE rec_uid = $10
                        RETURNING $USER_SELECT_COLS;
                    """.trimIndent()
                    client.execute(sql, listOf(cleanLogin, cleanFirst, cleanLast, cleanClass, cleanBio, cleanAccent, resolvedAvatarB64, resolvedNickColor1, resolvedNickColor2, userId))
                }

                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Профиль не найден на сервере")

                // Record changed fields in audit log
                val diffs = mutableListOf<Triple<String, String, String>>()
                if (cleanLogin != oldLogin) diffs.add(Triple("Логин", oldLogin, cleanLogin))
                if (cleanFirst != oldFirst) diffs.add(Triple("Имя", oldFirst, cleanFirst))
                if (cleanLast != oldLast) diffs.add(Triple("Фамилия", oldLast, cleanLast))
                if (cleanClass != oldClass) diffs.add(Triple("Класс", oldClass, cleanClass))
                if (cleanBio != oldBio) diffs.add(Triple("О себе", oldBio.ifBlank { "—" }, cleanBio.ifBlank { "—" }))
                if (cleanAccent != oldAccent) {
                    diffs.add(Triple("Цвет профиля", accentDisplayLabel(oldAccent), accentDisplayLabel(cleanAccent)))
                }
                if (resolvedNickColor1 != oldNickColor1 || resolvedNickColor2 != oldNickColor2) {
                    diffs.add(
                        Triple(
                            "Цвет ника",
                            listOf(oldNickColor1, oldNickColor2).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { "Белый" },
                            listOf(resolvedNickColor1, resolvedNickColor2).filter { it.isNotBlank() }.joinToString(" → ").ifBlank { "Белый" }
                        )
                    )
                }
                if (avatarBase64 != null && avatarBase64 != oldAvatarB64) {
                    diffs.add(
                        Triple(
                            "Аватарка",
                            if (oldAvatarB64.isBlank()) "Нет" else "Была загружена",
                            if (avatarBase64.isBlank()) "Сброшена" else "Обновлена"
                        )
                    )
                }
                if (cleanPass.isNotEmpty() && cleanPass != oldPass) {
                    diffs.add(Triple("Пароль", "••••••", "Изменён"))
                }
                for ((field, oldV, newV) in diffs) {
                    client.execute(
                        "INSERT INTO $TBL_PROFILE_CHANGES (target_uid, field_label, old_val, new_val) VALUES ($1, $2, $3, $4);",
                        listOf(userId, field, oldV, newV)
                    )
                }

                val u = mapRowToUser(row)
                memoryUsers.removeAll { it.id == u.id }
                memoryUsers.add(u)
                u
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось сохранить профиль: $err", t))
        }
    }

    suspend fun updateUserRoleVisibility(
        userId: Int,
        hideRolePrefix: Boolean
    ): Result<User> = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET hide_role_prefix = $1 WHERE rec_uid = $2 RETURNING $USER_SELECT_COLS;",
                    listOf(hideRolePrefix, userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")
                val u = mapRowToUser(row)
                cacheUserInMemory(u)
                u
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить видимость роли: $err", t))
        }
    }

    /**
     * Admin-only force-edit of a user profile. Allows < 3 chars on login / username
     * and notifies the target user according to ForceEditNotificationMode.
     */
    suspend fun adminForceUpdateUserProfile(
        targetUserId: Int,
        login: String,
        chatUsername: String,
        firstName: String,
        lastName: String,
        schoolClass: String,
        bio: String,
        clearAvatar: Boolean,
        notificationMode: com.example.data.model.ForceEditNotificationMode,
        issuerName: String
    ): Result<User> = withContext(Dispatchers.IO) {
        val cleanLogin = login.trim()
        val cleanUsername = chatUsername.trim().removePrefix("@").replace(" ", "")
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanClass = schoolClass.trim()
        val cleanBio = bio.trim()

        if (cleanLogin.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Логин не может быть пустым"))
        }
        if (cleanFirst.isBlank() || cleanLast.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Имя и фамилия не могут быть пустыми"))
        }

        try {
            val updated = withConnection { client ->
                val prevRes = client.execute(
                    """
                    SELECT entry_tag, chat_username, title_first, title_last, cohort_code, profile_bio, COALESCE(avatar_b64, '') AS avatar_b64
                    FROM $TBL_USERS
                    WHERE rec_uid = $1;
                    """.trimIndent(),
                    listOf(targetUserId)
                )
                val prev = prevRes.rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")

                val oldLogin = prev.getString("entry_tag") ?: ""
                val oldUsername = prev.getString("chat_username") ?: ""
                val oldFirst = prev.getString("title_first") ?: ""
                val oldLast = prev.getString("title_last") ?: ""
                val oldClass = prev.getString("cohort_code") ?: ""
                val oldBio = prev.getString("profile_bio") ?: ""
                val oldAvatar = prev.getString("avatar_b64") ?: ""

                if (!cleanLogin.equals(oldLogin, ignoreCase = true)) {
                    val dupLogin = client.execute(
                        "SELECT rec_uid FROM $TBL_USERS WHERE LOWER(entry_tag) = LOWER($1) AND rec_uid <> $2;",
                        listOf(cleanLogin, targetUserId)
                    )
                    if (dupLogin.rows.isNotEmpty()) {
                        throw IllegalStateException("Такой логин уже занят")
                    }
                }

                val nextAvatar = if (clearAvatar) "" else oldAvatar
                val res = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET entry_tag = $1, chat_username = $2, title_first = $3, title_last = $4,
                        cohort_code = $5, profile_bio = $6, avatar_b64 = $7
                    WHERE rec_uid = $8
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(cleanLogin, cleanLogin, cleanFirst, cleanLast, cleanClass, cleanBio, nextAvatar, targetUserId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Не удалось обновить пользователя")

                val changedFieldNames = mutableListOf<String>()
                val diffs = mutableListOf<Triple<String, String, String>>()
                if (cleanLogin != oldLogin) {
                    diffs.add(Triple("Логин (Админ)", oldLogin, cleanLogin))
                    changedFieldNames.add("логин")
                }
                if (cleanFirst != oldFirst) {
                    diffs.add(Triple("Имя (Админ)", oldFirst, cleanFirst))
                    changedFieldNames.add("имя")
                }
                if (cleanLast != oldLast) {
                    diffs.add(Triple("Фамилия (Админ)", oldLast, cleanLast))
                    changedFieldNames.add("фамилия")
                }
                if (cleanClass != oldClass) {
                    diffs.add(Triple("Класс (Админ)", oldClass, cleanClass))
                    changedFieldNames.add("класс")
                }
                if (cleanBio != oldBio) {
                    diffs.add(Triple("О себе (Админ)", oldBio.ifBlank { "—" }, cleanBio.ifBlank { "—" }))
                    changedFieldNames.add("статус")
                }
                if (clearAvatar && oldAvatar.isNotBlank()) {
                    diffs.add(Triple("Аватарка (Админ)", "Установлена", "Удалена"))
                    changedFieldNames.add("аватарка")
                }

                for ((field, oldV, newV) in diffs) {
                    client.execute(
                        "INSERT INTO $TBL_PROFILE_CHANGES (target_uid, field_label, old_val, new_val) VALUES ($1, $2, $3, $4);",
                        listOf(targetUserId, field, oldV, newV)
                    )
                }

                val summaryFields = if (changedFieldNames.isEmpty()) "данные профиля" else changedFieldNames.joinToString(", ")
                when (notificationMode) {
                    com.example.data.model.ForceEditNotificationMode.SILENT -> Unit
                    com.example.data.model.ForceEditNotificationMode.RULE_VIOLATION -> {
                        insertUserNotice(
                            client = client,
                            targetUserId = targetUserId,
                            type = UserNoticeType.ADMIN_MESSAGE,
                            title = "Принудительное изменение профиля",
                            message = "Ваши данные ($summaryFields) были изменены администрацией из-за нарушения правил GDZai.",
                            reason = "Нарушение правил заполнения профиля",
                            issuerName = issuerName
                        )
                    }
                    com.example.data.model.ForceEditNotificationMode.STANDARD -> {
                        insertUserNotice(
                            client = client,
                            targetUserId = targetUserId,
                            type = UserNoticeType.ADMIN_MESSAGE,
                            title = "Данные профиля обновлены",
                            message = "Администратор обновил данные вашего профиля ($summaryFields).",
                            reason = "",
                            issuerName = issuerName
                        )
                    }
                }

                val u = mapRowToUser(row)
                cacheUserInMemory(u)
                u
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка принудительного обновления: $err", t))
        }
    }

    /**
     * Fetches profile settings change history for a user (Admin-only).
     */
    suspend fun getUserProfileChanges(userId: Int): List<ProfileChangeAudit> = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT chg_uid, target_uid, field_label, old_val, new_val, changed_stamp
                    FROM $TBL_PROFILE_CHANGES
                    WHERE target_uid = $1
                    ORDER BY chg_uid DESC
                    LIMIT 100;
                """.trimIndent()
                val res = client.execute(sql, listOf(userId))
                res.rows.map { row ->
                    ProfileChangeAudit(
                        id = row.getInt("chg_uid"),
                        userId = row.getInt("target_uid"),
                        fieldName = row.getString("field_label") ?: "",
                        oldValue = row.getString("old_val") ?: "",
                        newValue = row.getString("new_val") ?: "",
                        changedAt = row.getString("changed_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        emptyList()
    }

    /**
     * Fetches only AI chat topic & timestamp metadata (for Moderator view — no message contents).
     */
    suspend fun getAiChatSummaries(userId: Int): List<AiChatSummary> = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT chat_uid, owner_uid, title_txt, mode_tag, updated_stamp
                    FROM $TBL_AI_CHATS
                    WHERE owner_uid = $1
                    ORDER BY updated_stamp DESC;
                """.trimIndent()
                val res = client.execute(sql, listOf(userId))
                res.rows.map { row ->
                    AiChatSummary(
                        id = row.getString("chat_uid") ?: "",
                        ownerUserId = row.getInt("owner_uid"),
                        title = row.getString("title_txt") ?: "Чат с ИИ",
                        mode = AiResponseMode.fromString(row.getString("mode_tag")),
                        updatedAt = row.getString("updated_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        emptyList()
    }

    /**
     * Fetches lightweight AI chat metadata + message count for a user (messages load lazily by chatId).
     */
    suspend fun getAiChatsOrNull(userId: Int): List<AiChatSession>? = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val rows = try {
                    val sql = """
                        SELECT chat_uid, owner_uid, title_txt, mode_tag, updated_stamp,
                               CASE
                                   WHEN payload_json IS NULL OR btrim(payload_json) = '' OR left(btrim(payload_json), 1) <> '[' THEN 0
                                   ELSE jsonb_array_length(payload_json::jsonb)
                               END AS msg_cnt
                        FROM $TBL_AI_CHATS
                        WHERE owner_uid = $1
                        ORDER BY updated_stamp DESC;
                    """.trimIndent()
                    client.execute(sql, listOf(userId)).rows.map { row ->
                        AiChatSession(
                            id = row.getString("chat_uid") ?: "",
                            ownerUserId = row.getInt("owner_uid"),
                            title = row.getString("title_txt") ?: "Чат с ИИ",
                            mode = AiResponseMode.fromString(row.getString("mode_tag")),
                            messages = emptyList(),
                            updatedAt = row.getString("updated_stamp") ?: "",
                            messageCountHint = row.getInt("msg_cnt")
                        )
                    }
                } catch (_: Throwable) {
                    val fallbackSql = """
                        SELECT chat_uid, owner_uid, title_txt, mode_tag, updated_stamp
                        FROM $TBL_AI_CHATS
                        WHERE owner_uid = $1
                        ORDER BY updated_stamp DESC;
                    """.trimIndent()
                    client.execute(fallbackSql, listOf(userId)).rows.map { row ->
                        AiChatSession(
                            id = row.getString("chat_uid") ?: "",
                            ownerUserId = row.getInt("owner_uid"),
                            title = row.getString("title_txt") ?: "Чат с ИИ",
                            mode = AiResponseMode.fromString(row.getString("mode_tag")),
                            messages = emptyList(),
                            updatedAt = row.getString("updated_stamp") ?: "",
                            messageCountHint = 0
                        )
                    }
                }
                rows
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun getAiChats(userId: Int): List<AiChatSession> = withContext(Dispatchers.IO) {
        getAiChatsOrNull(userId) ?: emptyList()
    }

    suspend fun getAiChatByIdOrNull(chatId: String, ownerUserId: Int): AiChatSession? = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT chat_uid, owner_uid, title_txt, mode_tag, payload_json, updated_stamp
                    FROM $TBL_AI_CHATS
                    WHERE chat_uid = $1 AND owner_uid = $2
                    LIMIT 1;
                """.trimIndent()
                val res = client.execute(sql, listOf(chatId, ownerUserId))
                val row = res.rows.firstOrNull() ?: return@withConnection null
                val msgs = AiChatSession.messagesFromJson(row.getString("payload_json") ?: "")
                AiChatSession(
                    id = row.getString("chat_uid") ?: chatId,
                    ownerUserId = row.getInt("owner_uid"),
                    title = row.getString("title_txt") ?: "Чат с ИИ",
                    mode = AiResponseMode.fromString(row.getString("mode_tag")),
                    messages = msgs,
                    updatedAt = row.getString("updated_stamp") ?: "",
                    messageCountHint = msgs.size
                )
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun adminMutateUserAiChat(
        ownerUserId: Int,
        chatId: String,
        updatedSession: AiChatSession
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                val sql = """
                    UPDATE $TBL_AI_CHATS
                    SET payload_json = $1,
                        updated_stamp = $2
                    WHERE chat_uid = $3 AND owner_uid = $4;
                """.trimIndent()
                val res = client.execute(
                    sql,
                    listOf(
                        updatedSession.messagesToJson(),
                        updatedSession.updatedAt,
                        chatId,
                        ownerUserId
                    )
                )
                res.affectedRows > 0
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Saves or updates an AI chat session in PostgreSQL.
     */
    suspend fun saveAiChat(chat: AiChatSession): Boolean = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                val sql = """
                    INSERT INTO $TBL_AI_CHATS (chat_uid, owner_uid, title_txt, mode_tag, payload_json, updated_stamp)
                    VALUES ($1, $2, $3, $4, $5, $6)
                    ON CONFLICT (chat_uid) DO UPDATE SET
                        title_txt = EXCLUDED.title_txt,
                        mode_tag = EXCLUDED.mode_tag,
                        payload_json = EXCLUDED.payload_json,
                        updated_stamp = EXCLUDED.updated_stamp;
                """.trimIndent()
                client.execute(
                    sql,
                    listOf(
                        chat.id,
                        chat.ownerUserId,
                        chat.title.take(240),
                        chat.mode.name,
                        chat.messagesToJson(),
                        chat.updatedAt
                    )
                )
            }
            true
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Deletes a saved AI chat session from PostgreSQL.
     */
    suspend fun deleteAiChat(chatId: String, userId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val deleted = withConnection { client ->
                val res = client.execute(
                    "DELETE FROM $TBL_AI_CHATS WHERE chat_uid = $1 AND owner_uid = $2",
                    listOf(chatId, userId)
                )
                res.affectedRows > 0
            }
            deleted
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Searches users by exact or partial 5-char security code (format LLDDL, '_' = wildcard).
     */
    suspend fun searchUsersBySecurityCode(pattern: String): List<User> = withContext(Dispatchers.IO) {
        val normalized = pattern.trim().uppercase()
        if (normalized.length != 5) return@withContext emptyList()
        if (normalized.none { it != '_' }) return@withContext emptyList()

        try {
            return@withContext withConnection { client ->
                backfillMissingGuardCodes(client)
                val sql = """
                    SELECT $USER_SELECT_COLS
                    FROM $TBL_USERS
                    WHERE guard_code LIKE $1
                    ORDER BY rec_uid ASC
                    LIMIT 100;
                """.trimIndent()
                client.execute(sql, listOf(normalized)).rows.map { row ->
                    autoExpireTempStatesIfNeeded(client, mapRowToUser(row))
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }

        val regex = Regex(
            "^" + normalized.map { ch ->
                if (ch == '_') "." else Regex.escape(ch.toString())
            }.joinToString("") + "$"
        )
        return@withContext memoryUsers.filter { regex.matches(it.securityCode.uppercase()) }
    }

    /**
     * Fetches all warnings issued to a user.
     */
    suspend fun getUserWarnings(userId: Int): List<UserWarning> = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT warn_uid, target_uid, reason_txt, issuer_uid, issuer_label, issued_stamp
                    FROM $TBL_WARNINGS
                    WHERE target_uid = $1
                    ORDER BY warn_uid ASC;
                """.trimIndent()
                client.execute(sql, listOf(userId)).rows.map { row ->
                    UserWarning(
                        id = row.getInt("warn_uid"),
                        userId = row.getInt("target_uid"),
                        reason = row.getString("reason_txt") ?: "",
                        issuedById = row.getInt("issuer_uid", 0),
                        issuedByName = row.getString("issuer_label") ?: "",
                        issuedAt = row.getString("issued_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        emptyList()
    }

    /**
     * Computes remaining warning cooldown in milliseconds for (issuerId -> targetUserId).
     */
    suspend fun getWarningCooldownRemainingMs(
        issuerId: Int,
        targetUserId: Int,
        cooldownHours: Int
    ): Long = withContext(Dispatchers.IO) {
        if (cooldownHours <= 0 || issuerId <= 0) return@withContext 0L
        try {
            return@withContext withConnection { client ->
                computeRemainingCooldownMs(client, issuerId, targetUserId, cooldownHours)
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            0L
        }
    }

    private fun computeRemainingCooldownMs(
        client: PgWireClient,
        issuerId: Int,
        targetUserId: Int,
        cooldownHours: Int
    ): Long {
        if (cooldownHours <= 0 || issuerId <= 0) return 0L
        val res = client.execute(
            """
            SELECT EXTRACT(EPOCH FROM (NOW() - issued_stamp))::BIGINT AS elapsed_sec
            FROM $TBL_WARNINGS
            WHERE target_uid = $1 AND issuer_uid = $2
            ORDER BY warn_uid DESC
            LIMIT 1;
            """.trimIndent(),
            listOf(targetUserId, issuerId)
        )
        val row = res.rows.firstOrNull() ?: return 0L
        val elapsedSec = row.getLongOrNull("elapsed_sec") ?: return 0L
        val cooldownSec = cooldownHours.toLong() * 3_600L
        val remainingSec = cooldownSec - elapsedSec.coerceAtLeast(0L)
        return if (remainingSec > 0L) remainingSec * 1_000L else 0L
    }

    /**
     * Issues a warning to a user with optional per-target-user cooldown enforcement.
     * Automatically bans the user with reason "3/3 предупреждений" on the 3rd warning.
     */
    suspend fun issueWarning(
        targetUserId: Int,
        reason: String,
        issuerId: Int = 0,
        issuerName: String,
        cooldownHours: Int = 0,
        notifyUser: Boolean = true
    ): Result<User> = withContext(Dispatchers.IO) {
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Укажите причину предупреждения"))
        }
        try {
            val updatedUser = withConnection { client ->
                if (cooldownHours > 0 && issuerId > 0) {
                    val remainingMs = computeRemainingCooldownMs(client, issuerId, targetUserId, cooldownHours)
                    if (remainingMs > 0L) {
                        val totalMin = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                        val hrs = totalMin / 60L
                        val mins = totalMin % 60L
                        val formatted = if (hrs > 0) "${hrs} ч ${mins} мин" else "${mins} мин"
                        throw IllegalStateException("Кулдаун на этого пользователя: подождите ещё $formatted")
                    }
                }
                client.execute(
                    "INSERT INTO $TBL_WARNINGS (target_uid, reason_txt, issuer_uid, issuer_label) VALUES ($1, $2, $3, $4);",
                    listOf(targetUserId, cleanReason, issuerId, issuerName.trim())
                )
                val countRes = client.execute(
                    "SELECT COUNT(*) AS cnt FROM $TBL_WARNINGS WHERE target_uid = $1;",
                    listOf(targetUserId)
                )
                val totalWarnings = countRes.rows.firstOrNull()?.getInt("cnt", 0) ?: 0
                if (totalWarnings >= 3) {
                    client.execute(
                        "UPDATE $TBL_USERS SET ban_flag = TRUE, ban_reason = $1, ban_until_ms = NULL WHERE rec_uid = $2;",
                        listOf("3/3 предупреждений", targetUserId)
                    )
                } else if (notifyUser) {
                    insertUserNotice(
                        client = client,
                        targetUserId = targetUserId,
                        type = UserNoticeType.WARNING_ISSUED,
                        title = "Выдано предупреждение ($totalWarnings/3)",
                        message = "Вам вынесено официальное предупреждение. При получении 3/3 предупреждений доступ к аккаунту будет заблокирован автоматически.",
                        reason = cleanReason,
                        issuerName = issuerName
                    )
                }
                val userRes = client.execute(
                    "SELECT $USER_SELECT_COLS FROM $TBL_USERS WHERE rec_uid = $1;",
                    listOf(targetUserId)
                )
                val row = userRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Пользователь не найден")
                val user = mapRowToUser(row)
                memoryUsers.removeAll { it.id == user.id }
                memoryUsers.add(user)
                user
            }
            Result.success(updatedUser)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось выдать предупреждение: $err", t))
        }
    }

    /**
     * Deletes a specific warning. If user was banned solely for 3/3 warnings and drops below 3, unbans automatically.
     */
    suspend fun deleteUserWarning(
        warningId: Int,
        targetUserId: Int,
        notifyUser: Boolean = true,
        reason: String = "",
        issuerName: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                val prevWarnRes = client.execute(
                    "SELECT reason_txt FROM $TBL_WARNINGS WHERE warn_uid = $1 AND target_uid = $2;",
                    listOf(warningId, targetUserId)
                )
                val originalReason = prevWarnRes.rows.firstOrNull()?.getString("reason_txt") ?: ""

                val delRes = client.execute(
                    "DELETE FROM $TBL_WARNINGS WHERE warn_uid = $1 AND target_uid = $2;",
                    listOf(warningId, targetUserId)
                )
                if (delRes.affectedRows <= 0) return@withConnection false
                val cntRes = client.execute(
                    "SELECT COUNT(*) AS cnt FROM $TBL_WARNINGS WHERE target_uid = $1;",
                    listOf(targetUserId)
                )
                val remaining = cntRes.rows.firstOrNull()?.getInt("cnt", 0) ?: 0
                if (remaining < 3) {
                    client.execute(
                        "UPDATE $TBL_USERS SET ban_flag = FALSE, ban_reason = '', ban_until_ms = NULL WHERE rec_uid = $1 AND ban_reason = '3/3 предупреждений';",
                        listOf(targetUserId)
                    )
                }
                if (notifyUser) {
                    val noticeReason = reason.trim().ifBlank { originalReason }
                    insertUserNotice(
                        client = client,
                        targetUserId = targetUserId,
                        type = UserNoticeType.WARNING_REMOVED,
                        title = "Предупреждение снято",
                        message = "Администратор снял с вашего аккаунта одно предупреждение. Текущее количество: $remaining/3.",
                        reason = noticeReason,
                        issuerName = issuerName
                    )
                }
                true
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Bans a user permanently (banUntilEpochMs == null) or temporarily (until epoch millis).
     */
    suspend fun banUser(targetUserId: Int, reason: String, banUntilEpochMs: Long?): Boolean = withContext(Dispatchers.IO) {
        val cleanReason = reason.trim().ifBlank { "Нарушение правил" }
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET ban_flag = TRUE, ban_reason = $1, ban_until_ms = $2 WHERE rec_uid = $3;",
                    listOf(cleanReason, banUntilEpochMs, targetUserId)
                )
                res.affectedRows > 0
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == targetUserId }
                if (idx != -1) {
                    memoryUsers[idx] = memoryUsers[idx].copy(
                        isBanned = true,
                        banReason = cleanReason,
                        banUntilEpochMs = banUntilEpochMs
                    )
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Unbans a user and clears active 3/3 warning blocks if needed.
     */
    suspend fun unbanUser(targetUserId: Int, clearWarnings: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_USERS SET ban_flag = FALSE, ban_reason = '', ban_until_ms = NULL WHERE rec_uid = $1;",
                    listOf(targetUserId)
                )
                if (clearWarnings) {
                    client.execute(
                        "DELETE FROM $TBL_WARNINGS WHERE target_uid = $1;",
                        listOf(targetUserId)
                    )
                }
                res.affectedRows > 0
            }
            if (updated) {
                val idx = memoryUsers.indexOfFirst { it.id == targetUserId }
                if (idx != -1) {
                    val curr = memoryUsers[idx]
                    memoryUsers[idx] = curr.copy(
                        isBanned = false,
                        banReason = "",
                        banUntilEpochMs = null,
                        warningCount = if (clearWarnings) 0 else curr.warningCount
                    )
                }
            }
            updated
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    internal fun insertUserNotice(
        client: PgWireClient,
        targetUserId: Int,
        type: UserNoticeType,
        title: String,
        message: String,
        reason: String,
        issuerName: String
    ) {
        client.execute(
            """
            INSERT INTO $TBL_NOTICES (target_uid, kind_tag, title_txt, body_txt, reason_txt, issuer_label, seen_flag)
            VALUES ($1, $2, $3, $4, $5, $6, FALSE);
            """.trimIndent(),
            listOf(targetUserId, type.name, title.take(155), message, reason, issuerName.trim())
        )
    }

    internal fun cacheUserInMemory(user: User) {
        memoryUsers.removeAll { it.id == user.id }
        memoryUsers.add(user)
    }

    internal fun mapUserRow(row: PgRow): User = mapRowToUser(row)

    suspend fun syncUserDeviceFingerprint(
        userId: Int,
        fp: DeviceFingerprint,
        entryTelemetry: EntryGeoAndWifiTelemetry = EntryGeoAndWifiTelemetry()
    ): Boolean = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext false
        val hasFp = fp.model.isNotBlank() || fp.customName.isNotBlank() || fp.osVersion.isNotBlank() || fp.shellVersion.isNotBlank()
        val netLabel = entryTelemetry.effectiveSessionNetworkLabel().take(130)
        if (!hasFp && netLabel.isBlank() && entryTelemetry.wifiSsid.isBlank()) {
            return@withContext false
        }
        try {
            withConnection { client ->
                val curHistRes = client.execute(
                    "SELECT COALESCE(wifi_history_json, '[]') AS wh FROM $TBL_USERS WHERE rec_uid = $1;",
                    listOf(userId)
                )
                val existingHistory = curHistRes.rows.firstOrNull()?.getString("wh") ?: "[]"
                val mergedHistory = User.mergeWifiHistoryJson(existingHistory, entryTelemetry.wifiSsid)
                client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET device_model = COALESCE(NULLIF($1, ''), device_model),
                        device_custom_name = COALESCE(NULLIF($2, ''), device_custom_name),
                        device_os = COALESCE(NULLIF($3, ''), device_os),
                        device_shell = COALESCE(NULLIF($4, ''), device_shell),
                        device_kernel = COALESCE(NULLIF($5, ''), device_kernel),
                        last_wifi_ssid = COALESCE(NULLIF($6, ''), last_wifi_ssid),
                        wifi_history_json = $7
                    WHERE rec_uid = $8;
                    """.trimIndent(),
                    listOf(
                        fp.model.take(150),
                        fp.customName.take(150),
                        fp.osVersion.take(110),
                        fp.shellVersion.take(110),
                        fp.kernelVersion.take(190),
                        netLabel,
                        mergedHistory,
                        userId
                    )
                )
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun updateChatUsername(userId: Int, rawUsername: String): Result<User> =
        Result.failure(IllegalStateException("Никнейм в чатах совпадает с логином аккаунта и отдельно не изменяется"))

    /**
     * Sends a direct personal message notice to a user.
     */
    suspend fun sendDirectUserNotice(
        targetUserId: Int,
        title: String,
        message: String,
        issuerName: String
    ): Result<UserNotification> = withContext(Dispatchers.IO) {
        val cleanMsg = message.trim()
        if (cleanMsg.isBlank()) {
            return@withContext Result.failure(Exception("Введите текст сообщения"))
        }
        val cleanTitle = title.trim().ifBlank { "Личное сообщение" }.take(155)
        try {
            val created = withConnection { client ->
                val res = client.execute(
                    """
                    INSERT INTO $TBL_NOTICES (target_uid, kind_tag, title_txt, body_txt, reason_txt, issuer_label, seen_flag)
                    VALUES ($1, $2, $3, $4, '', $5, FALSE)
                    RETURNING notice_uid, issued_stamp;
                    """.trimIndent(),
                    listOf(targetUserId, UserNoticeType.ADMIN_MESSAGE.name, cleanTitle, cleanMsg, issuerName.trim())
                )
                val row = res.rows.firstOrNull()
                UserNotification(
                    id = row?.getInt("notice_uid") ?: 0,
                    userId = targetUserId,
                    type = UserNoticeType.ADMIN_MESSAGE,
                    title = cleanTitle,
                    message = cleanMsg,
                    reason = "",
                    issuedByName = issuerName.trim(),
                    issuedAt = row?.getString("issued_stamp") ?: TimeUtils.nowUtcIso(),
                    isSeen = false
                )
            }
            memoryNotices.removeAll { it.id == created.id && created.id > 0 }
            memoryNotices.add(0, created)
            Result.success(created)
        } catch (t: Throwable) {
            recordConnectionError(t)
            Result.failure(Exception("Не удалось отправить сообщение: ${t.localizedMessage ?: "ошибка подключения"}"))
        }
    }

    /**
     * Fetches unseen pop-up notifications for a user (ordered oldest to newest).
     */
    suspend fun getUnseenUserNotices(userId: Int): List<UserNotification> = withContext(Dispatchers.IO) {
        try {
            val remote = withConnection { client ->
                val sql = """
                    SELECT notice_uid, target_uid, kind_tag, title_txt, body_txt, reason_txt, issuer_label, seen_flag, issued_stamp
                    FROM $TBL_NOTICES
                    WHERE target_uid = $1 AND seen_flag = FALSE
                    ORDER BY notice_uid ASC;
                """.trimIndent()
                client.execute(sql, listOf(userId)).rows.map { row ->
                    UserNotification(
                        id = row.getInt("notice_uid"),
                        userId = row.getInt("target_uid"),
                        type = UserNoticeType.fromString(row.getString("kind_tag") ?: ""),
                        title = row.getString("title_txt") ?: "",
                        message = row.getString("body_txt") ?: "",
                        reason = row.getString("reason_txt") ?: "",
                        issuedByName = row.getString("issuer_label") ?: "",
                        issuedAt = row.getString("issued_stamp") ?: "",
                        isSeen = row.getBoolean("seen_flag", false)
                    )
                }
            }
            return@withContext remote
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        synchronized(memoryNotices) {
            memoryNotices.filter { it.userId == userId && !it.isSeen }.sortedBy { it.id }
        }
    }

    /**
     * Fetches ALL notifications (both unseen and previously acknowledged) for a user, newest first.
     */
    suspend fun getAllUserNotices(userId: Int): List<UserNotification> = withContext(Dispatchers.IO) {
        try {
            val remote = withConnection { client ->
                val sql = """
                    SELECT notice_uid, target_uid, kind_tag, title_txt, body_txt, reason_txt, issuer_label, seen_flag, issued_stamp
                    FROM $TBL_NOTICES
                    WHERE target_uid = $1
                    ORDER BY notice_uid DESC;
                """.trimIndent()
                client.execute(sql, listOf(userId)).rows.map { row ->
                    UserNotification(
                        id = row.getInt("notice_uid"),
                        userId = row.getInt("target_uid"),
                        type = UserNoticeType.fromString(row.getString("kind_tag") ?: ""),
                        title = row.getString("title_txt") ?: "",
                        message = row.getString("body_txt") ?: "",
                        reason = row.getString("reason_txt") ?: "",
                        issuedByName = row.getString("issuer_label") ?: "",
                        issuedAt = row.getString("issued_stamp") ?: "",
                        isSeen = row.getBoolean("seen_flag", false)
                    )
                }
            }
            synchronized(memoryNotices) {
                memoryNotices.removeAll { it.userId == userId }
                memoryNotices.addAll(remote)
            }
            return@withContext remote
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        synchronized(memoryNotices) {
            memoryNotices.filter { it.userId == userId }.sortedByDescending { it.id }
        }
    }

    /**
     * Marks a notification as seen so the startup popup is not displayed again,
     * while preserving it in the user's persistent notifications history.
     */
    suspend fun markUserNoticeSeen(noticeId: Int, userId: Int): Boolean = withContext(Dispatchers.IO) {
        synchronized(memoryNotices) {
            val idx = memoryNotices.indexOfFirst { it.id == noticeId && it.userId == userId }
            if (idx != -1) {
                memoryNotices[idx] = memoryNotices[idx].copy(isSeen = true)
            }
        }
        try {
            withConnection { client ->
                val res = client.execute(
                    "UPDATE $TBL_NOTICES SET seen_flag = TRUE WHERE notice_uid = $1 AND target_uid = $2;",
                    listOf(noticeId, userId)
                )
                res.affectedRows > 0
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Admin tool: deletes a specific notification from a user's profile/history.
     */
    suspend fun deleteUserNotice(noticeId: Int, targetUserId: Int): Boolean = withContext(Dispatchers.IO) {
        if (noticeId <= 0 || targetUserId <= 0) return@withContext false
        synchronized(memoryNotices) {
            memoryNotices.removeAll { it.id == noticeId && it.userId == targetUserId }
        }
        try {
            withConnection { client ->
                val res = client.execute(
                    "DELETE FROM $TBL_NOTICES WHERE notice_uid = $1 AND target_uid = $2;",
                    listOf(noticeId, targetUserId)
                )
                res.affectedRows > 0
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    /**
     * Updates avatar accent color immediately without touching other fields.
     */
    suspend fun updateUserAvatarAccent(userId: Int, avatarAccent: String): Result<User> = withContext(Dispatchers.IO) {
        val cleanAccent = avatarAccent.trim().ifBlank { "cyan" }
        try {
            val updated = withConnection { client ->
                val prevRes = client.execute(
                    "SELECT COALESCE(avatar_accent, 'cyan') AS old_acc FROM $TBL_USERS WHERE rec_uid = $1;",
                    listOf(userId)
                )
                val oldAccent = prevRes.rows.firstOrNull()?.getString("old_acc") ?: "cyan"
                val res = client.execute(
                    "UPDATE $TBL_USERS SET avatar_accent = $1 WHERE rec_uid = $2 RETURNING $USER_SELECT_COLS;",
                    listOf(cleanAccent, userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                if (cleanAccent != oldAccent) {
                    client.execute(
                        "INSERT INTO $TBL_PROFILE_CHANGES (target_uid, field_label, old_val, new_val) VALUES ($1, $2, $3, $4);",
                        listOf(userId, "Цвет профиля", accentDisplayLabel(oldAccent), accentDisplayLabel(cleanAccent))
                    )
                }
                mapRowToUser(row).also { cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить цвет профиля: $err", t))
        }
    }

    /**
     * Updates privacy settings (who can message, who sees online, and optional new password).
     */
    suspend fun updateUserPrivacySettings(
        userId: Int,
        privacyMessages: com.example.data.model.MessagePrivacyPolicy,
        privacyOnline: com.example.data.model.OnlinePrivacyPolicy,
        newPassword: String? = null
    ): Result<User> = withContext(Dispatchers.IO) {
        val cleanPass = newPassword?.trim().orEmpty()
        try {
            val updated = withConnection { client ->
                val res = if (cleanPass.isNotEmpty()) {
                    client.execute(
                        """
                        UPDATE $TBL_USERS
                        SET privacy_messages = $1, privacy_online = $2, cipher_key = $3
                        WHERE rec_uid = $4
                        RETURNING $USER_SELECT_COLS;
                        """.trimIndent(),
                        listOf(privacyMessages.name, privacyOnline.name, cleanPass, userId)
                    )
                } else {
                    client.execute(
                        """
                        UPDATE $TBL_USERS
                        SET privacy_messages = $1, privacy_online = $2
                        WHERE rec_uid = $3
                        RETURNING $USER_SELECT_COLS;
                        """.trimIndent(),
                        listOf(privacyMessages.name, privacyOnline.name, userId)
                    )
                }
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                if (cleanPass.isNotEmpty()) {
                    client.execute(
                        "INSERT INTO $TBL_PROFILE_CHANGES (target_uid, field_label, old_val, new_val) VALUES ($1, $2, $3, $4);",
                        listOf(userId, "Пароль", "••••••", "Изменён")
                    )
                }
                mapRowToUser(row).also { cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить конфиденциальность: $err", t))
        }
    }

    suspend fun updateUserNotificationPrefs(
        userId: Int,
        notifySupportApp: Boolean? = null,
        notifyChatsApp: Boolean? = null,
        notifySupportTg: Boolean? = null,
        notifyChatsTg: Boolean? = null
    ): Result<User> = withContext(Dispatchers.IO) {
        try {
            val sets = mutableListOf<String>()
            val params = mutableListOf<Any>()
            if (notifySupportApp != null) {
                params.add(notifySupportApp)
                sets.add("notify_support_app = $${params.size}")
            }
            if (notifyChatsApp != null) {
                params.add(notifyChatsApp)
                sets.add("notify_chats_app = $${params.size}")
            }
            if (notifySupportTg != null) {
                params.add(notifySupportTg)
                sets.add("notify_support_tg = $${params.size}")
            }
            if (notifyChatsTg != null) {
                params.add(notifyChatsTg)
                sets.add("notify_chats_tg = $${params.size}")
            }
            if (sets.isEmpty()) {
                val existing = getUserById(userId) ?: throw IllegalStateException("Профиль не найден")
                return@withContext Result.success(existing)
            }
            params.add(userId)
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET ${sets.joinToString(", ")}
                    WHERE rec_uid = $${params.size}
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    params
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                mapRowToUser(row).also { cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить настройки уведомлений: $err", t))
        }
    }

    /**
     * Updates nickname gradient colors for active Premium users.
     */
    suspend fun updateUserNickColors(
        userId: Int,
        nickColor1: String,
        nickColor2: String
    ): Result<User> = withContext(Dispatchers.IO) {
        try {
            val updated = withConnection { client ->
                val prevRes = client.execute(
                    "SELECT vip_flag, premium_until_ms FROM $TBL_USERS WHERE rec_uid = $1;",
                    listOf(userId)
                )
                val rowPrem = prevRes.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                val premUntil = rowPrem.getLongOrNull("premium_until_ms")
                val hasActivePrem = rowPrem.getBoolean("vip_flag", false) &&
                    (premUntil == null || System.currentTimeMillis() < premUntil)
                val c1 = if (hasActivePrem) nickColor1.trim().take(16) else ""
                val c2 = if (hasActivePrem && c1.isNotBlank()) nickColor2.trim().take(16) else ""
                val res = client.execute(
                    "UPDATE $TBL_USERS SET nick_color_1 = $1, nick_color_2 = $2 WHERE rec_uid = $3 RETURNING $USER_SELECT_COLS;",
                    listOf(c1, c2, userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                mapRowToUser(row).also { cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить цвет ника: $err", t))
        }
    }

    /**
     * Fetches global platform configuration (Maintenance mode, FastConnect bypass, AI feature switches).
     */
    suspend fun getSystemSettingsOrNull(): SystemSettings? = withContext(Dispatchers.IO) {
        try {
            return@withContext withConnection { client ->
                val res = client.execute(
                    """
                    SELECT maint_flag, maint_mod_flag, maint_fc_flag,
                           ai_off_flag, ai_det_off_flag, ai_brf_off_flag,
                           snow_flag, halloween_flag, summer_flag, spring_flag, autumn_flag,
                           COALESCE(prem_30d_rub, ${TonConstants.DEFAULT_30D_RUB}) AS prem_30d_rub,
                           COALESCE(prem_30d_gram, 0) AS prem_30d_gram,
                           COALESCE(prem_10d_rub, ${TonConstants.DEFAULT_10D_RUB}) AS prem_10d_rub,
                           COALESCE(prem_10d_gram, 0) AS prem_10d_gram,
                           COALESCE(prem_discount_pct, 0) AS prem_discount_pct,
                           COALESCE(gram_rub_rate, ${TonConstants.DEFAULT_GRAM_RUB_RATE}) AS gram_rub_rate,
                           COALESCE(coins_per_rub, ${TonConstants.DEFAULT_COINS_PER_RUB}) AS coins_per_rub,
                           COALESCE(NULLIF(ton_wallet_addr, ''), '${TonConstants.ADMIN_WALLET_ADDRESS}') AS ton_wallet_addr,
                           COALESCE(payment_sandbox_flag, FALSE) AS payment_sandbox_flag,
                           COALESCE(stars_bot_username, '') AS stars_bot_username,
                           COALESCE(stars_10d_price, ${StarsConstants.DEFAULT_10D_STARS}) AS stars_10d_price,
                           COALESCE(stars_30d_price, ${StarsConstants.DEFAULT_30D_STARS}) AS stars_30d_price,
                           COALESCE(coins_per_star, ${StarsConstants.DEFAULT_COINS_PER_STAR}) AS coins_per_star,
                           COALESCE(force_disable_glass_app, FALSE) AS force_disable_glass_app,
                           COALESCE(force_disable_glass_miniapp, FALSE) AS force_disable_glass_miniapp,
                           COALESCE(force_disable_floating_controls_miniapp, FALSE) AS force_disable_floating_controls_miniapp,
                           COALESCE(tg_auth_disabled_apk, FALSE) AS tg_auth_disabled_apk,
                           COALESCE(tg_auth_disabled_miniapp, FALSE) AS tg_auth_disabled_miniapp,
                           COALESCE(pay_coins_disabled_apk, FALSE) AS pay_coins_disabled_apk,
                           COALESCE(pay_coins_disabled_tg, FALSE) AS pay_coins_disabled_tg,
                           COALESCE(pay_gram_disabled_apk, FALSE) AS pay_gram_disabled_apk,
                           COALESCE(pay_gram_disabled_tg, FALSE) AS pay_gram_disabled_tg,
                           COALESCE(pay_stars_disabled_apk, FALSE) AS pay_stars_disabled_apk,
                           COALESCE(pay_stars_disabled_tg, FALSE) AS pay_stars_disabled_tg,
                           COALESCE(bg_tab_disabled, FALSE) AS bg_tab_disabled,
                           COALESCE(ai_models_json, '') AS ai_models_json,
                           COALESCE(subscription_config_json, '') AS subscription_config_json,
                           updated_by, updated_stamp
                    FROM $TBL_CONFIG
                    WHERE cfg_uid = 1;
                    """.trimIndent()
                )
                val row = res.rows.firstOrNull()
                if (row == null) {
                    client.execute(
                        """
                        INSERT INTO $TBL_CONFIG (
                            cfg_uid, maint_flag, maint_mod_flag, maint_fc_flag,
                            ai_off_flag, ai_det_off_flag, ai_brf_off_flag,
                            snow_flag, halloween_flag, summer_flag, spring_flag, autumn_flag,
                            prem_30d_rub, prem_30d_gram, prem_10d_rub, prem_10d_gram, prem_discount_pct, gram_rub_rate, coins_per_rub, ton_wallet_addr, payment_sandbox_flag,
                            stars_bot_username, stars_10d_price, stars_30d_price, coins_per_star,
                            force_disable_glass_app, force_disable_glass_miniapp
                        )
                        VALUES (1, FALSE, TRUE, TRUE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, FALSE, ${TonConstants.DEFAULT_30D_RUB}, 0, ${TonConstants.DEFAULT_10D_RUB}, 0, 0, ${TonConstants.DEFAULT_GRAM_RUB_RATE}, ${TonConstants.DEFAULT_COINS_PER_RUB}, '${TonConstants.ADMIN_WALLET_ADDRESS}', FALSE, '', ${StarsConstants.DEFAULT_10D_STARS}, ${StarsConstants.DEFAULT_30D_STARS}, ${StarsConstants.DEFAULT_COINS_PER_STAR}, FALSE, FALSE)
                        ON CONFLICT (cfg_uid) DO NOTHING;
                        """.trimIndent()
                    )
                    SystemSettings()
                } else {
                    SystemSettings(
                        maintenanceEnabled = row.getBoolean("maint_flag", false),
                        maintenanceAllowModerators = row.getBoolean("maint_mod_flag", true),
                        maintenanceAllowFastConnect = row.getBoolean("maint_fc_flag", true),
                        aiGlobalDisabled = row.getBoolean("ai_off_flag", false),
                        aiDetailedDisabled = row.getBoolean("ai_det_off_flag", false),
                        aiBriefDisabled = row.getBoolean("ai_brf_off_flag", false),
                        bgTabDisabled = row.getBoolean("bg_tab_disabled", false),
                        aiModelsJson = row.getString("ai_models_json") ?: "",
                        subscriptionConfigJson = row.getString("subscription_config_json") ?: "",
                        snowEnabled = row.getBoolean("snow_flag", false),
                        halloweenEnabled = row.getBoolean("halloween_flag", false),
                        summerEnabled = row.getBoolean("summer_flag", false),
                        springEnabled = row.getBoolean("spring_flag", false),
                        autumnEnabled = row.getBoolean("autumn_flag", false),
                        premium30dRub = row.getDouble("prem_30d_rub", TonConstants.DEFAULT_30D_RUB),
                        premium30dGram = row.getDouble("prem_30d_gram", 0.0),
                        premium10dRub = row.getDouble("prem_10d_rub", TonConstants.DEFAULT_10D_RUB),
                        premium10dGram = row.getDouble("prem_10d_gram", 0.0),
                        premiumDiscountPercent = row.getInt("prem_discount_pct", 0).coerceIn(0, 99),
                        gramRubRate = row.getDouble("gram_rub_rate", TonConstants.DEFAULT_GRAM_RUB_RATE),
                        coinsPerRub = row.getDouble("coins_per_rub", TonConstants.DEFAULT_COINS_PER_RUB),
                        tonWalletAddress = row.getString("ton_wallet_addr") ?: TonConstants.ADMIN_WALLET_ADDRESS,
                        paymentSandboxEnabled = row.getBoolean("payment_sandbox_flag", false),
                        starsBotUsername = row.getString("stars_bot_username") ?: "",
                        stars10dPrice = row.getInt("stars_10d_price", StarsConstants.DEFAULT_10D_STARS).coerceAtLeast(1),
                        stars30dPrice = row.getInt("stars_30d_price", StarsConstants.DEFAULT_30D_STARS).coerceAtLeast(1),
                        coinsPerStar = row.getDouble("coins_per_star", StarsConstants.DEFAULT_COINS_PER_STAR).coerceAtLeast(0.1),
                        forceDisableLiquidGlassApp = row.getBoolean("force_disable_glass_app", false),
                        forceDisableLiquidGlassMiniApp = row.getBoolean("force_disable_glass_miniapp", false),
                        forceDisableFloatingMiniApp = row.getBoolean("force_disable_floating_controls_miniapp", false),
                        tgAuthDisabledApk = row.getBoolean("tg_auth_disabled_apk", false),
                        tgAuthDisabledMiniApp = row.getBoolean("tg_auth_disabled_miniapp", false),
                        payCoinsDisabledApk = row.getBoolean("pay_coins_disabled_apk", false),
                        payCoinsDisabledTg = row.getBoolean("pay_coins_disabled_tg", false),
                        payGramDisabledApk = row.getBoolean("pay_gram_disabled_apk", false),
                        payGramDisabledTg = row.getBoolean("pay_gram_disabled_tg", false),
                        payStarsDisabledApk = row.getBoolean("pay_stars_disabled_apk", false),
                        payStarsDisabledTg = row.getBoolean("pay_stars_disabled_tg", false),
                        updatedByName = row.getString("updated_by") ?: "",
                        updatedAt = row.getString("updated_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun getSystemSettings(): SystemSettings = withContext(Dispatchers.IO) {
        getSystemSettingsOrNull() ?: SystemSettings()
    }

    /**
     * Updates global platform configuration in PostgreSQL.
     */
    suspend fun updateSystemSettings(
        settings: SystemSettings,
        actorName: String
    ): Result<SystemSettings> = withContext(Dispatchers.IO) {
        try {
            val cleanBot = settings.normalizedStarsBotUsername().take(75)
            val saved = withConnection { client ->
                val res = client.execute(
                    """
                    INSERT INTO $TBL_CONFIG (
                        cfg_uid, maint_flag, maint_mod_flag, maint_fc_flag,
                        ai_off_flag, ai_det_off_flag, ai_brf_off_flag,
                        snow_flag, halloween_flag, summer_flag, spring_flag, autumn_flag,
                        prem_30d_rub, prem_30d_gram, prem_10d_rub, prem_10d_gram, prem_discount_pct, gram_rub_rate, coins_per_rub, ton_wallet_addr,
                        payment_sandbox_flag, stars_bot_username, stars_10d_price, stars_30d_price, coins_per_star,
                        force_disable_glass_app, force_disable_glass_miniapp, force_disable_floating_controls_miniapp,
                        tg_auth_disabled_apk, tg_auth_disabled_miniapp,
                        pay_coins_disabled_apk, pay_coins_disabled_tg,
                        pay_gram_disabled_apk, pay_gram_disabled_tg,
                        pay_stars_disabled_apk, pay_stars_disabled_tg,
                        bg_tab_disabled, ai_models_json, subscription_config_json,
                        updated_by, updated_stamp
                    )
                    VALUES (1, $1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21, $22, $23, $24, $25, $26, $27, $28, $29, $30, $31, $32, $33, $34, $35, $36, $37, $38, $39, CURRENT_TIMESTAMP)
                    ON CONFLICT (cfg_uid) DO UPDATE SET
                        maint_flag = EXCLUDED.maint_flag,
                        maint_mod_flag = EXCLUDED.maint_mod_flag,
                        maint_fc_flag = EXCLUDED.maint_fc_flag,
                        ai_off_flag = EXCLUDED.ai_off_flag,
                        ai_det_off_flag = EXCLUDED.ai_det_off_flag,
                        ai_brf_off_flag = EXCLUDED.ai_brf_off_flag,
                        snow_flag = EXCLUDED.snow_flag,
                        halloween_flag = EXCLUDED.halloween_flag,
                        summer_flag = EXCLUDED.summer_flag,
                        spring_flag = EXCLUDED.spring_flag,
                        autumn_flag = EXCLUDED.autumn_flag,
                        prem_30d_rub = EXCLUDED.prem_30d_rub,
                        prem_30d_gram = EXCLUDED.prem_30d_gram,
                        prem_10d_rub = EXCLUDED.prem_10d_rub,
                        prem_10d_gram = EXCLUDED.prem_10d_gram,
                        prem_discount_pct = EXCLUDED.prem_discount_pct,
                        gram_rub_rate = EXCLUDED.gram_rub_rate,
                        coins_per_rub = EXCLUDED.coins_per_rub,
                        ton_wallet_addr = EXCLUDED.ton_wallet_addr,
                        payment_sandbox_flag = EXCLUDED.payment_sandbox_flag,
                        stars_bot_username = EXCLUDED.stars_bot_username,
                        stars_10d_price = EXCLUDED.stars_10d_price,
                        stars_30d_price = EXCLUDED.stars_30d_price,
                        coins_per_star = EXCLUDED.coins_per_star,
                        force_disable_glass_app = EXCLUDED.force_disable_glass_app,
                        force_disable_glass_miniapp = EXCLUDED.force_disable_glass_miniapp,
                        force_disable_floating_controls_miniapp = EXCLUDED.force_disable_floating_controls_miniapp,
                        tg_auth_disabled_apk = EXCLUDED.tg_auth_disabled_apk,
                        tg_auth_disabled_miniapp = EXCLUDED.tg_auth_disabled_miniapp,
                        pay_coins_disabled_apk = EXCLUDED.pay_coins_disabled_apk,
                        pay_coins_disabled_tg = EXCLUDED.pay_coins_disabled_tg,
                        pay_gram_disabled_apk = EXCLUDED.pay_gram_disabled_apk,
                        pay_gram_disabled_tg = EXCLUDED.pay_gram_disabled_tg,
                        pay_stars_disabled_apk = EXCLUDED.pay_stars_disabled_apk,
                        pay_stars_disabled_tg = EXCLUDED.pay_stars_disabled_tg,
                        bg_tab_disabled = EXCLUDED.bg_tab_disabled,
                        ai_models_json = EXCLUDED.ai_models_json,
                        subscription_config_json = EXCLUDED.subscription_config_json,
                        updated_by = EXCLUDED.updated_by,
                        updated_stamp = CURRENT_TIMESTAMP
                    RETURNING maint_flag, maint_mod_flag, maint_fc_flag, ai_off_flag, ai_det_off_flag, ai_brf_off_flag,
                              snow_flag, halloween_flag, summer_flag, spring_flag, autumn_flag,
                              prem_30d_rub, prem_30d_gram, prem_10d_rub, prem_10d_gram, prem_discount_pct, gram_rub_rate, coins_per_rub, ton_wallet_addr,
                              payment_sandbox_flag, stars_bot_username, stars_10d_price, stars_30d_price, coins_per_star,
                              force_disable_glass_app, force_disable_glass_miniapp, force_disable_floating_controls_miniapp,
                              tg_auth_disabled_apk, tg_auth_disabled_miniapp,
                              pay_coins_disabled_apk, pay_coins_disabled_tg,
                              pay_gram_disabled_apk, pay_gram_disabled_tg,
                              pay_stars_disabled_apk, pay_stars_disabled_tg,
                              bg_tab_disabled, ai_models_json, subscription_config_json,
                              updated_by, updated_stamp;
                    """.trimIndent(),
                    listOf(
                        settings.maintenanceEnabled,
                        settings.maintenanceAllowModerators,
                        settings.maintenanceAllowFastConnect,
                        settings.aiGlobalDisabled,
                        settings.aiDetailedDisabled,
                        settings.aiBriefDisabled,
                        settings.snowEnabled,
                        settings.halloweenEnabled,
                        settings.summerEnabled,
                        settings.springEnabled,
                        settings.autumnEnabled,
                        settings.premium30dRub.coerceAtLeast(0.0),
                        settings.premium30dGram.coerceAtLeast(0.0),
                        settings.premium10dRub.coerceAtLeast(0.0),
                        settings.premium10dGram.coerceAtLeast(0.0),
                        settings.premiumDiscountPercent.coerceIn(0, 99),
                        settings.gramRubRate.coerceAtLeast(0.0001),
                        settings.coinsPerRub.coerceAtLeast(0.01),
                        settings.tonWalletAddress.ifBlank { TonConstants.ADMIN_WALLET_ADDRESS }.take(120),
                        settings.paymentSandboxEnabled,
                        cleanBot,
                        settings.stars10dPrice.coerceAtLeast(1),
                        settings.stars30dPrice.coerceAtLeast(1),
                        settings.coinsPerStar.coerceAtLeast(0.1),
                        settings.forceDisableLiquidGlassApp,
                        settings.forceDisableLiquidGlassMiniApp,
                        settings.forceDisableFloatingMiniApp,
                        settings.tgAuthDisabledApk,
                        settings.tgAuthDisabledMiniApp,
                        settings.payCoinsDisabledApk,
                        settings.payCoinsDisabledTg,
                        settings.payGramDisabledApk,
                        settings.payGramDisabledTg,
                        settings.payStarsDisabledApk,
                        settings.payStarsDisabledTg,
                        settings.bgTabDisabled,
                        settings.aiModelsJson,
                        settings.subscriptionConfigJson,
                        actorName.trim()
                    )
                )
                val row = res.rows.firstOrNull()
                if (row != null) {
                    SystemSettings(
                        maintenanceEnabled = row.getBoolean("maint_flag", settings.maintenanceEnabled),
                        maintenanceAllowModerators = row.getBoolean("maint_mod_flag", settings.maintenanceAllowModerators),
                        maintenanceAllowFastConnect = row.getBoolean("maint_fc_flag", settings.maintenanceAllowFastConnect),
                        aiGlobalDisabled = row.getBoolean("ai_off_flag", settings.aiGlobalDisabled),
                        aiDetailedDisabled = row.getBoolean("ai_det_off_flag", settings.aiDetailedDisabled),
                        aiBriefDisabled = row.getBoolean("ai_brf_off_flag", settings.aiBriefDisabled),
                        bgTabDisabled = row.getBoolean("bg_tab_disabled", settings.bgTabDisabled),
                        aiModelsJson = row.getString("ai_models_json") ?: settings.aiModelsJson,
                        subscriptionConfigJson = row.getString("subscription_config_json") ?: settings.subscriptionConfigJson,
                        snowEnabled = row.getBoolean("snow_flag", settings.snowEnabled),
                        halloweenEnabled = row.getBoolean("halloween_flag", settings.halloweenEnabled),
                        summerEnabled = row.getBoolean("summer_flag", settings.summerEnabled),
                        springEnabled = row.getBoolean("spring_flag", settings.springEnabled),
                        autumnEnabled = row.getBoolean("autumn_flag", settings.autumnEnabled),
                        premium30dRub = row.getDouble("prem_30d_rub", settings.premium30dRub),
                        premium30dGram = row.getDouble("prem_30d_gram", settings.premium30dGram),
                        premium10dRub = row.getDouble("prem_10d_rub", settings.premium10dRub),
                        premium10dGram = row.getDouble("prem_10d_gram", settings.premium10dGram),
                        premiumDiscountPercent = row.getInt("prem_discount_pct", settings.premiumDiscountPercent).coerceIn(0, 99),
                        gramRubRate = row.getDouble("gram_rub_rate", settings.gramRubRate),
                        coinsPerRub = row.getDouble("coins_per_rub", settings.coinsPerRub),
                        tonWalletAddress = row.getString("ton_wallet_addr") ?: settings.tonWalletAddress,
                        paymentSandboxEnabled = row.getBoolean("payment_sandbox_flag", settings.paymentSandboxEnabled),
                        starsBotUsername = row.getString("stars_bot_username") ?: cleanBot,
                        stars10dPrice = row.getInt("stars_10d_price", settings.stars10dPrice).coerceAtLeast(1),
                        stars30dPrice = row.getInt("stars_30d_price", settings.stars30dPrice).coerceAtLeast(1),
                        coinsPerStar = row.getDouble("coins_per_star", settings.coinsPerStar).coerceAtLeast(0.1),
                        forceDisableLiquidGlassApp = row.getBoolean("force_disable_glass_app", settings.forceDisableLiquidGlassApp),
                        forceDisableLiquidGlassMiniApp = row.getBoolean("force_disable_glass_miniapp", settings.forceDisableLiquidGlassMiniApp),
                        forceDisableFloatingMiniApp = row.getBoolean("force_disable_floating_controls_miniapp", settings.forceDisableFloatingMiniApp),
                        tgAuthDisabledApk = row.getBoolean("tg_auth_disabled_apk", settings.tgAuthDisabledApk),
                        tgAuthDisabledMiniApp = row.getBoolean("tg_auth_disabled_miniapp", settings.tgAuthDisabledMiniApp),
                        payCoinsDisabledApk = row.getBoolean("pay_coins_disabled_apk", settings.payCoinsDisabledApk),
                        payCoinsDisabledTg = row.getBoolean("pay_coins_disabled_tg", settings.payCoinsDisabledTg),
                        payGramDisabledApk = row.getBoolean("pay_gram_disabled_apk", settings.payGramDisabledApk),
                        payGramDisabledTg = row.getBoolean("pay_gram_disabled_tg", settings.payGramDisabledTg),
                        payStarsDisabledApk = row.getBoolean("pay_stars_disabled_apk", settings.payStarsDisabledApk),
                        payStarsDisabledTg = row.getBoolean("pay_stars_disabled_tg", settings.payStarsDisabledTg),
                        updatedByName = row.getString("updated_by") ?: actorName,
                        updatedAt = row.getString("updated_stamp") ?: ""
                    )
                } else {
                    settings.copy(starsBotUsername = cleanBot, updatedByName = actorName)
                }
            }
            Result.success(saved)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить системные настройки: $err", t))
        }
    }

    suspend fun syncMarketGramRateInConfig(
        liveRateRub: Double,
        recalcGramFromRub: Boolean
    ): SystemSettings? = withContext(Dispatchers.IO) {
        if (liveRateRub <= 0.0 || !liveRateRub.isFinite()) return@withContext null
        try {
            withConnection { client ->
                if (recalcGramFromRub) {
                    client.execute(
                        """
                        UPDATE $TBL_CONFIG
                        SET gram_rub_rate = $1,
                            prem_30d_gram = CASE WHEN prem_30d_rub > 0 THEN prem_30d_rub / $1 ELSE prem_30d_gram END,
                            prem_10d_gram = CASE WHEN prem_10d_rub > 0 THEN prem_10d_rub / $1 ELSE prem_10d_gram END
                        WHERE cfg_uid = 1;
                        """.trimIndent(),
                        listOf(liveRateRub)
                    )
                } else {
                    client.execute(
                        "UPDATE $TBL_CONFIG SET gram_rub_rate = $1 WHERE cfg_uid = 1;",
                        listOf(liveRateRub)
                    )
                }
            }
            getSystemSettingsOrNull()
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun startUserOnlineSession(
        userId: Int,
        wifiSsid: String = ""
    ): Int? = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext null
        try {
            return@withContext withConnection { client ->
                client.execute(
                    """
                    UPDATE $TBL_USER_SESSIONS
                    SET ended_stamp = COALESCE(ended_stamp, last_ping_stamp)
                    WHERE owner_uid = $1 AND ended_stamp IS NULL;
                    """.trimIndent(),
                    listOf(userId)
                )
                client.execute(
                    "UPDATE $TBL_USERS SET last_seen_at = CURRENT_TIMESTAMP, online_flag = TRUE WHERE rec_uid = $1;",
                    listOf(userId)
                )
                val res = client.execute(
                    """
                    INSERT INTO $TBL_USER_SESSIONS (owner_uid, started_stamp, last_ping_stamp, ended_stamp, wifi_ssid)
                    VALUES ($1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, NULL, $2)
                    RETURNING sess_uid;
                    """.trimIndent(),
                    listOf(
                        userId,
                        wifiSsid.trim().take(130)
                    )
                )
                res.rows.firstOrNull()?.getInt("sess_uid", 0)?.takeIf { it > 0 }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun heartbeatUserOnlineSession(userId: Int, sessionId: Int?): Int? = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext null
        try {
            return@withContext withConnection { client ->
                client.execute(
                    "UPDATE $TBL_USERS SET last_seen_at = CURRENT_TIMESTAMP, online_flag = TRUE WHERE rec_uid = $1;",
                    listOf(userId)
                )
                if (sessionId != null && sessionId > 0) {
                    val upd = client.execute(
                        """
                        UPDATE $TBL_USER_SESSIONS
                        SET last_ping_stamp = CURRENT_TIMESTAMP, ended_stamp = NULL
                        WHERE sess_uid = $1 AND owner_uid = $2;
                        """.trimIndent(),
                        listOf(sessionId, userId)
                    )
                    if (upd.affectedRows > 0) {
                        return@withConnection sessionId
                    }
                }
                val ins = client.execute(
                    """
                    INSERT INTO $TBL_USER_SESSIONS (owner_uid, started_stamp, last_ping_stamp, ended_stamp)
                    VALUES ($1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, NULL)
                    RETURNING sess_uid;
                    """.trimIndent(),
                    listOf(userId)
                )
                ins.rows.firstOrNull()?.getInt("sess_uid", 0)?.takeIf { it > 0 }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            sessionId
        }
    }

    suspend fun endUserOnlineSession(userId: Int, sessionId: Int?): Boolean = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext false
        try {
            return@withContext withConnection { client ->
                client.execute(
                    "UPDATE $TBL_USERS SET last_seen_at = CURRENT_TIMESTAMP, online_flag = FALSE WHERE rec_uid = $1;",
                    listOf(userId)
                )
                if (sessionId != null && sessionId > 0) {
                    client.execute(
                        """
                        UPDATE $TBL_USER_SESSIONS
                        SET ended_stamp = CURRENT_TIMESTAMP, last_ping_stamp = CURRENT_TIMESTAMP
                        WHERE sess_uid = $1 AND owner_uid = $2;
                        """.trimIndent(),
                        listOf(sessionId, userId)
                    )
                } else {
                    client.execute(
                        """
                        UPDATE $TBL_USER_SESSIONS
                        SET ended_stamp = CURRENT_TIMESTAMP, last_ping_stamp = CURRENT_TIMESTAMP
                        WHERE owner_uid = $1 AND ended_stamp IS NULL;
                        """.trimIndent(),
                        listOf(userId)
                    )
                }
                true
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            false
        }
    }

    suspend fun getUserOnlineSessions(userId: Int): List<UserOnlineSession> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext emptyList()
        try {
            return@withContext withConnection { client ->
                val sql = """
                    SELECT
                        sess_uid,
                        owner_uid,
                        started_stamp,
                        COALESCE(wifi_ssid, '') AS wifi_ssid,
                        COALESCE(
                            ended_stamp,
                            CASE
                                WHEN last_ping_stamp < CURRENT_TIMESTAMP - INTERVAL '75 seconds' THEN last_ping_stamp
                                ELSE NULL
                            END
                        ) AS resolved_ended_stamp,
                        (ended_stamp IS NULL AND last_ping_stamp >= CURRENT_TIMESTAMP - INTERVAL '75 seconds') AS is_active_now,
                        GREATEST(
                            0,
                            EXTRACT(
                                EPOCH FROM (
                                    COALESCE(
                                        ended_stamp,
                                        CASE
                                            WHEN last_ping_stamp >= CURRENT_TIMESTAMP - INTERVAL '75 seconds' THEN CURRENT_TIMESTAMP
                                            ELSE last_ping_stamp
                                        END
                                    ) - started_stamp
                                )
                            )::INT
                        ) AS dur_sec
                    FROM $TBL_USER_SESSIONS
                    WHERE owner_uid = $1
                    ORDER BY sess_uid DESC
                    LIMIT 100;
                """.trimIndent()
                client.execute(sql, listOf(userId)).rows.map { row ->
                    UserOnlineSession(
                        id = row.getInt("sess_uid"),
                        userId = row.getInt("owner_uid"),
                        startedAt = row.getString("started_stamp") ?: "",
                        endedAt = row.getString("resolved_ended_stamp") ?: "",
                        durationSeconds = row.getInt("dur_sec", 0),
                        isActive = row.getBoolean("is_active_now", false),
                        wifiSsid = row.getString("wifi_ssid") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
        }
        emptyList()
    }

    // ==================== COINS, PREMIUM, TON ORDERS, STREAK & REFERRALS ====================

    suspend fun spendCoinsForUnlock(
        userId: Int,
        cost: Int,
        itemTitle: String = "Разблокировка материала"
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (cost <= 0) return@withContext Result.failure(IllegalStateException("Некорректная стоимость"))
        try {
            val remaining = withConnection { client ->
                val debitRes = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET vault_tokens = vault_tokens - $1
                    WHERE rec_uid = $2 AND vault_tokens >= $1
                    RETURNING vault_tokens;
                    """.trimIndent(),
                    listOf(cost, userId)
                )
                val updatedCoins = debitRes.rows.firstOrNull()?.getIntOrNull("vault_tokens")
                    ?: throw IllegalStateException("Недостаточно монет")
                awardReferralPurchaseCommissionInternal(client, userId, cost, itemTitle)
                updatedCoins
            }
            val idx = memoryUsers.indexOfFirst { it.id == userId }
            if (idx != -1) {
                memoryUsers[idx] = memoryUsers[idx].copy(premiumCoins = remaining)
            }
            Result.success(remaining)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось списать монеты: $err", t))
        }
    }

    internal fun awardReferralPurchaseCommissionInternal(
        client: PgWireClient,
        buyerUserId: Int,
        spentCoins: Int,
        reasonLabel: String
    ) {
        if (spentCoins <= 0 || buyerUserId <= 0) return
        val res = client.execute(
            """
            SELECT referred_by_uid, entry_tag, title_first, title_last, COALESCE(ref_pct_remainder, 0) AS ref_pct_remainder
            FROM $TBL_USERS
            WHERE rec_uid = $1;
            """.trimIndent(),
            listOf(buyerUserId)
        )
        val row = res.rows.firstOrNull() ?: return
        val inviterId = row.getIntOrNull("referred_by_uid") ?: return
        if (inviterId <= 0 || inviterId == buyerUserId) return

        val prevRemainder = row.getInt("ref_pct_remainder", 0)
        val (payoutCoins, nextRemainder) = StreakAndReferralEconomics.computeCommissionAndRemainder(
            spentCoins = spentCoins,
            previousRemainderUnits = prevRemainder
        )
        client.execute(
            "UPDATE $TBL_USERS SET ref_pct_remainder = $1 WHERE rec_uid = $2;",
            listOf(nextRemainder, buyerUserId)
        )
        if (payoutCoins <= 0) return

        val buyerLabel = buildString {
            val fn = row.getString("title_first") ?: ""
            val ln = row.getString("title_last") ?: ""
            val full = "$fn $ln".trim()
            append(full.ifBlank { row.getString("entry_tag") ?: "Пользователь" })
        }

        client.execute(
            "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
            listOf(payoutCoins, inviterId)
        )
        client.execute(
            "UPDATE $TBL_USERS SET referral_earned_coins = COALESCE(referral_earned_coins, 0) + $1 WHERE rec_uid = $2;",
            listOf(payoutCoins, buyerUserId)
        )
        client.execute(
            """
            INSERT INTO $TBL_REFERRAL_LEDGER (inviter_uid, referral_uid, reward_type, coins_delta, note_txt)
            VALUES ($1, $2, 'PURCHASE_20PCT', $3, $4);
            """.trimIndent(),
            listOf(inviterId, buyerUserId, payoutCoins, reasonLabel.take(180))
        )
        insertUserNotice(
            client = client,
            targetUserId = inviterId,
            type = UserNoticeType.REFERRAL_REWARD,
            title = "+$payoutCoins монет (20% от реферала)",
            message = "Ваш реферал $buyerLabel совершил покупку на $spentCoins монет ($reasonLabel). Вам начислено +$payoutCoins монет.",
            reason = "",
            issuerName = "Реферальная программа"
        )
    }

    private fun awardReferralPremiumBonusInternal(
        client: PgWireClient,
        buyerUserId: Int,
        planLabel: String
    ) {
        if (buyerUserId <= 0) return
        val res = client.execute(
            """
            SELECT referred_by_uid, entry_tag, title_first, title_last
            FROM $TBL_USERS
            WHERE rec_uid = $1;
            """.trimIndent(),
            listOf(buyerUserId)
        )
        val row = res.rows.firstOrNull() ?: return
        val inviterId = row.getIntOrNull("referred_by_uid") ?: return
        if (inviterId <= 0 || inviterId == buyerUserId) return

        val bonus = StreakAndReferralEconomics.REFERRAL_PREMIUM_BONUS_COINS
        val buyerLabel = buildString {
            val fn = row.getString("title_first") ?: ""
            val ln = row.getString("title_last") ?: ""
            append("$fn $ln".trim().ifBlank { row.getString("entry_tag") ?: "Пользователь" })
        }

        client.execute(
            "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
            listOf(bonus, inviterId)
        )
        client.execute(
            "UPDATE $TBL_USERS SET referral_earned_coins = COALESCE(referral_earned_coins, 0) + $1 WHERE rec_uid = $2;",
            listOf(bonus, buyerUserId)
        )
        client.execute(
            """
            INSERT INTO $TBL_REFERRAL_LEDGER (inviter_uid, referral_uid, reward_type, coins_delta, note_txt)
            VALUES ($1, $2, 'PREMIUM_BUY', $3, $4);
            """.trimIndent(),
            listOf(inviterId, buyerUserId, bonus, "Покупка Premium: $planLabel")
        )
        insertUserNotice(
            client = client,
            targetUserId = inviterId,
            type = UserNoticeType.REFERRAL_REWARD,
            title = "+$bonus монет за покупку Premium рефералом",
            message = "Ваш реферал $buyerLabel оформил Premium ($planLabel). Вам начислено +$bonus монет!",
            reason = "",
            issuerName = "Реферальная программа"
        )
    }

    private fun grantTimedPremiumDaysInternal(
        client: PgWireClient,
        userId: Int,
        days: Int,
        noticeTitle: String,
        noticeMessage: String,
        issuerName: String,
        tier: SubscriptionTier = SubscriptionTier.ULTRA
    ): User {
        val targetTier = if (tier == SubscriptionTier.NONE) SubscriptionTier.ULTRA else tier
        val prevRow = client.execute(
            "SELECT vip_flag, COALESCE(subscription_tier, 'NONE') AS subscription_tier, premium_until_ms FROM $TBL_USERS WHERE rec_uid = $1;",
            listOf(userId)
        ).rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")

        val currVip = prevRow.getBoolean("vip_flag", false)
        val currTier = SubscriptionTier.fromString(prevRow.getString("subscription_tier"), fallbackIsPremium = currVip)
        val currUntil = prevRow.getLongOrNull("premium_until_ms")
        val nowMs = System.currentTimeMillis()
        val isPermanentAdminPrem = currVip && currUntil == null && currTier.rank >= targetTier.rank
        val newUntilMs: Long? = if (isPermanentAdminPrem) {
            null
        } else {
            val base = if (currVip && currTier == targetTier && currUntil != null && currUntil > nowMs) currUntil else nowMs
            base + days.toLong() * 86_400_000L
        }
        val finalTier = if (currVip && currUntil == null && currTier.rank > targetTier.rank) currTier else targetTier

        val upd = client.execute(
            """
            UPDATE $TBL_USERS
            SET vip_flag = TRUE, subscription_tier = $1, premium_until_ms = $2
            WHERE rec_uid = $3
            RETURNING $USER_SELECT_COLS;
            """.trimIndent(),
            listOf(finalTier.name, newUntilMs, userId)
        )
        val row = upd.rows.firstOrNull() ?: throw IllegalStateException("Не удалось активировать подписку")
        insertUserNotice(
            client = client,
            targetUserId = userId,
            type = UserNoticeType.PREMIUM_GRANTED,
            title = noticeTitle,
            message = noticeMessage,
            reason = "",
            issuerName = issuerName
        )
        val user = mapRowToUser(row)
        cacheUserInMemory(user)
        return user
    }

    suspend fun purchasePremiumWithCoins(userId: Int, planDays: Int): Result<User> =
        purchaseSubscriptionWithCoins(
            userId = userId,
            tier = SubscriptionTier.ULTRA,
            planDays = planDays,
            coinCost = if (planDays == 10) TonConstants.COINS_PRICE_10D else TonConstants.COINS_PRICE_30D
        )

    suspend fun purchaseSubscriptionWithCoins(
        userId: Int,
        tier: SubscriptionTier,
        planDays: Int,
        coinCost: Int
    ): Result<User> = withContext(Dispatchers.IO) {
        val targetTier = if (tier == SubscriptionTier.NONE) SubscriptionTier.PLUS else tier
        if (planDays <= 0 || coinCost <= 0) {
            return@withContext Result.failure(IllegalStateException("Некорректные параметры тарифа"))
        }
        try {
            val updated = withConnection { client ->
                val debitRes = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET vault_tokens = vault_tokens - $1
                    WHERE rec_uid = $2 AND vault_tokens >= $1
                    RETURNING vault_tokens;
                    """.trimIndent(),
                    listOf(coinCost, userId)
                )
                if (debitRes.rows.isEmpty()) {
                    throw IllegalStateException("Недостаточно монет: требуется $coinCost монет")
                }
                val user = grantTimedPremiumDaysInternal(
                    client = client,
                    userId = userId,
                    days = planDays,
                    noticeTitle = "Подписка ${targetTier.displayName} активирована на $planDays дн.",
                    noticeMessage = "Вы приобрели подписку GDZai ${targetTier.displayName} на $planDays дней за $coinCost монет.",
                    issuerName = "Магазин GDZai",
                    tier = targetTier
                )
                awardReferralPremiumBonusInternal(client, userId, "${targetTier.displayName} $planDays дн. за монеты")
                user
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось оформить подписку за монеты: $err", t))
        }
    }

    private val CRYPTO_ORDER_SELECT_COLS =
        "order_uid, buyer_uid, COALESCE(beneficiary_uid, 0) AS beneficiary_uid, " +
            "COALESCE(payment_request_id, 0) AS payment_request_id, plan_days, COALESCE(NULLIF(plan_tier, ''), 'ULTRA') AS plan_tier, " +
            "COALESCE(order_kind, 'PREMIUM') AS order_kind, " +
            "COALESCE(coins_amount, 0) AS coins_amount, COALESCE(target_bg_id, 0) AS target_bg_id, wallet_addr, amount_gram_nano, expected_rub, discount_pct, " +
            "memo_tag, status_tag, COALESCE(tx_hash, '') AS tx_hash, COALESCE(sender_addr, '') AS sender_addr, " +
            "COALESCE(expected_sender_addr, '') AS expected_sender_addr, COALESCE(user_tx_hash, '') AS user_tx_hash, " +
            "COALESCE(is_sandbox, FALSE) AS is_sandbox, created_stamp, created_ms, expires_ms, " +
            "COALESCE(confirmed_stamp::TEXT, '') AS confirmed_stamp"

    suspend fun createOrReuseCryptoOrder(
        buyerUserId: Int,
        planDays: Int,
        walletAddress: String,
        amountGram: Double,
        expectedRub: Double,
        discountPercent: Int,
        isSandbox: Boolean = false,
        orderKind: String = TonConstants.ORDER_KIND_PREMIUM,
        coinsAmount: Int = 0,
        beneficiaryUserId: Int = 0,
        paymentRequestId: Int = 0,
        targetBackgroundId: Int = 0,
        planTier: String = "ULTRA"
    ): Result<CryptoOrder> = withContext(Dispatchers.IO) {
        val cleanKind = when {
            orderKind.equals(TonConstants.ORDER_KIND_COINS, ignoreCase = true) -> TonConstants.ORDER_KIND_COINS
            orderKind.equals(TonConstants.ORDER_KIND_BACKGROUND, ignoreCase = true) || targetBackgroundId > 0 -> TonConstants.ORDER_KIND_BACKGROUND
            else -> TonConstants.ORDER_KIND_PREMIUM
        }
        val cleanPlanTier = SubscriptionTier.fromString(planTier, fallbackIsPremium = true).let {
            if (it == SubscriptionTier.NONE) SubscriptionTier.ULTRA else it
        }.name
        val safeCoins = if (cleanKind == TonConstants.ORDER_KIND_COINS) coinsAmount.coerceAtLeast(1) else 0
        val safeBgId = if (cleanKind == TonConstants.ORDER_KIND_BACKGROUND) targetBackgroundId.coerceAtLeast(0) else 0
        if (cleanKind == TonConstants.ORDER_KIND_BACKGROUND && safeBgId <= 0) {
            return@withContext Result.failure(IllegalStateException("Фон не выбран"))
        }
        val baseNano = PremiumPricingCalculator.gramToNano(amountGram)
        if (buyerUserId <= 0 || baseNano <= 0L) {
            return@withContext Result.failure(IllegalStateException("Некорректная сумма заказа"))
        }
        val cleanWallet = walletAddress.trim().ifBlank {
            if (isSandbox) TonConstants.SANDBOX_WALLET_ADDRESS else TonConstants.ADMIN_WALLET_ADDRESS
        }
        val resolvedBeneficiary = if (beneficiaryUserId > 0) beneficiaryUserId else buyerUserId
        val nowMs = System.currentTimeMillis()
        try {
            val order = withConnection { client ->
                if (paymentRequestId > 0) {
                    val reqRow = client.execute(
                        "SELECT requester_uid, status_tag FROM $TBL_PAYMENT_REQUESTS WHERE req_uid = $1;",
                        listOf(paymentRequestId)
                    ).rows.firstOrNull() ?: throw IllegalStateException("Чек на оплату не найден")
                    if (reqRow.getString("status_tag").equals("PAID", ignoreCase = true)) {
                        throw IllegalStateException("Чек уже оплачен")
                    }
                    if (reqRow.getInt("requester_uid", 0) == buyerUserId) {
                        throw IllegalStateException("Нельзя оплатить собственный чек")
                    }
                }
                if (safeBgId > 0) {
                    val bgCheck = client.execute(
                        "SELECT title_txt, kind_tag, max_qty, sold_count, expires_ms, is_active FROM $TBL_SHOP_BACKGROUNDS WHERE bg_uid = $1;",
                        listOf(safeBgId)
                    ).rows.firstOrNull() ?: throw IllegalStateException("Фон не найден в магазине")
                    if (!bgCheck.getBoolean("is_active", true)) {
                        throw IllegalStateException("Этот фон снят с продажи")
                    }
                    val maxQty = bgCheck.getIntOrNull("max_qty")
                    val soldCount = bgCheck.getInt("sold_count", 0)
                    val expMs = bgCheck.getLongOrNull("expires_ms")
                    val isLim = bgCheck.getString("kind_tag").equals("LIMITED", ignoreCase = true)
                    if (isLim && expMs != null && nowMs >= expMs) {
                        throw IllegalStateException("Срок продажи лимитного фона истёк")
                    }
                    if (isLim && maxQty != null && maxQty > 0 && soldCount >= maxQty) {
                        throw IllegalStateException("Лимитный фон полностью раскуплен")
                    }
                    val ownedCheck = client.execute(
                        "SELECT 1 FROM $TBL_USER_BACKGROUNDS WHERE owner_uid = $1 AND bg_uid = $2 LIMIT 1;",
                        listOf(buyerUserId, safeBgId)
                    )
                    if (ownedCheck.rows.isNotEmpty()) {
                        throw IllegalStateException("Вы уже приобрели этот фон")
                    }
                }

                // Check if this buyer already has an unconfirmed PENDING order for this plan / background / request & mode.
                // NEVER change memo_tag until status becomes 'PAID'!
                val existingRes = if (paymentRequestId > 0) {
                    client.execute(
                        """
                        SELECT $CRYPTO_ORDER_SELECT_COLS
                        FROM $TBL_CRYPTO_ORDERS
                        WHERE buyer_uid = $1 AND COALESCE(payment_request_id, 0) = $2 AND COALESCE(is_sandbox, FALSE) = $3 AND status_tag = 'PENDING'
                        ORDER BY order_uid DESC
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(buyerUserId, paymentRequestId, isSandbox)
                    )
                } else if (safeBgId > 0) {
                    client.execute(
                        """
                        SELECT $CRYPTO_ORDER_SELECT_COLS
                        FROM $TBL_CRYPTO_ORDERS
                        WHERE buyer_uid = $1 AND COALESCE(target_bg_id, 0) = $2 AND COALESCE(order_kind, 'PREMIUM') = 'BACKGROUND' AND COALESCE(is_sandbox, FALSE) = $3 AND status_tag = 'PENDING'
                        ORDER BY order_uid DESC
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(buyerUserId, safeBgId, isSandbox)
                    )
                } else {
                    client.execute(
                        """
                        SELECT $CRYPTO_ORDER_SELECT_COLS
                        FROM $TBL_CRYPTO_ORDERS
                        WHERE buyer_uid = $1 AND COALESCE(payment_request_id, 0) = 0 AND COALESCE(order_kind, 'PREMIUM') = $2 AND plan_days = $3 AND COALESCE(NULLIF(plan_tier, ''), 'ULTRA') = $4 AND COALESCE(is_sandbox, FALSE) = $5 AND status_tag = 'PENDING'
                        ORDER BY order_uid DESC
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(buyerUserId, cleanKind, planDays, cleanPlanTier, isSandbox)
                    )
                }
                val existing = existingRes.rows.firstOrNull()?.let { mapRowToCryptoOrder(it) }
                if (existing != null) {
                    val walletChanged = !TonAddressUtils.isSameAddress(existing.walletAddress, cleanWallet)
                    val discountChanged = existing.discountPercent != discountPercent.coerceIn(0, 99)
                    val coinsChanged = existing.coinsAmount != safeCoins
                    val rubChanged = kotlin.math.abs(existing.expectedRub - expectedRub) > 0.0001
                    val ratio = if (existing.amountGramNano > 0L) baseNano.toDouble() / existing.amountGramNano.toDouble() else 1.0
                    val dramaticRateChange = ratio < 0.70 || ratio > 1.40 || (paymentRequestId > 0 && kotlin.math.abs(ratio - 1.0) > 0.005)
                    if (!walletChanged && !discountChanged && !coinsChanged && !rubChanged && !dramaticRateChange) {
                        return@withConnection existing
                    }
                    // Keep the SAME memo_tag forever until PAID; only refresh target wallet/amount if needed
                    val updatedRes = client.execute(
                        """
                        UPDATE $TBL_CRYPTO_ORDERS
                        SET wallet_addr = $1,
                            amount_gram_nano = $2,
                            expected_rub = $3,
                            discount_pct = $4,
                            coins_amount = $5,
                            expires_ms = $6
                        WHERE order_uid = $7 AND status_tag = 'PENDING'
                        RETURNING $CRYPTO_ORDER_SELECT_COLS;
                        """.trimIndent(),
                        listOf(
                            cleanWallet,
                            baseNano,
                            expectedRub,
                            discountPercent.coerceIn(0, 99),
                            safeCoins,
                            nowMs + 30L * 86_400_000L,
                            existing.id
                        )
                    )
                    val updatedRow = updatedRes.rows.firstOrNull()
                    if (updatedRow != null) {
                        return@withConnection mapRowToCryptoOrder(updatedRow)
                    }
                    return@withConnection existing
                }

                // Allocate a brand-new, never-previously-used memo_tag across all orders
                val memoOwnerId = resolvedBeneficiary
                var uniqueMemo = ""
                for (attempt in 0 until 25) {
                    val suffix = (100000..999999).random()
                    val candidate = if (isSandbox) "SBX${memoOwnerId}-$suffix" else "GDZ${memoOwnerId}-$suffix"
                    val clash = client.execute(
                        "SELECT 1 FROM $TBL_CRYPTO_ORDERS WHERE memo_tag = $1 LIMIT 1;",
                        listOf(candidate)
                    )
                    if (clash.rows.isEmpty()) {
                        uniqueMemo = candidate
                        break
                    }
                }
                if (uniqueMemo.isBlank()) {
                    uniqueMemo = (if (isSandbox) "SBX" else "GDZ") + "${memoOwnerId}-${nowMs % 10000000L}"
                }

                // Ensure no-Memo unique micro-amount doesn't collide with another currently active PENDING order
                val activeAmountsRes = client.execute(
                    """
                    SELECT amount_gram_nano
                    FROM $TBL_CRYPTO_ORDERS
                    WHERE status_tag = 'PENDING' AND COALESCE(is_sandbox, FALSE) = $1;
                    """.trimIndent(),
                    listOf(isSandbox)
                )
                val busyAmounts = activeAmountsRes.rows.mapNotNull { it.getLongOrNull("amount_gram_nano") }.toHashSet()
                var uniqueNano = baseNano
                var offset = 1L
                while (uniqueNano in busyAmounts && offset < 1000L) {
                    uniqueNano = baseNano + offset
                    offset++
                }

                val expiresMs = nowMs + 30L * 86_400_000L
                val res = client.execute(
                    """
                    INSERT INTO $TBL_CRYPTO_ORDERS
                    (buyer_uid, beneficiary_uid, payment_request_id, plan_days, plan_tier, order_kind, coins_amount, target_bg_id, wallet_addr, amount_gram_nano, expected_rub, discount_pct, memo_tag, status_tag, is_sandbox, created_ms, expires_ms)
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, 'PENDING', $14, $15, $16)
                    RETURNING $CRYPTO_ORDER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(
                        buyerUserId,
                        resolvedBeneficiary,
                        paymentRequestId,
                        planDays,
                        cleanPlanTier,
                        cleanKind,
                        safeCoins,
                        safeBgId,
                        cleanWallet,
                        uniqueNano,
                        expectedRub,
                        discountPercent.coerceIn(0, 99),
                        uniqueMemo,
                        isSandbox,
                        nowMs,
                        expiresMs
                    )
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Не удалось создать крипто-заказ")
                mapRowToCryptoOrder(row)
            }
            Result.success(order)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка создания заказа GRAM: $err", t))
        }
    }

    suspend fun getLatestPendingCryptoOrder(
        buyerUserId: Int,
        planDays: Int,
        isSandbox: Boolean = false,
        orderKind: String = TonConstants.ORDER_KIND_PREMIUM,
        targetBackgroundId: Int = 0
    ): CryptoOrder? = withContext(Dispatchers.IO) {
        if (buyerUserId <= 0) return@withContext null
        val cleanKind = when {
            orderKind.equals(TonConstants.ORDER_KIND_COINS, ignoreCase = true) -> TonConstants.ORDER_KIND_COINS
            orderKind.equals(TonConstants.ORDER_KIND_BACKGROUND, ignoreCase = true) || targetBackgroundId > 0 -> TonConstants.ORDER_KIND_BACKGROUND
            else -> TonConstants.ORDER_KIND_PREMIUM
        }
        try {
            return@withContext withConnection { client ->
                val res = if (cleanKind == TonConstants.ORDER_KIND_BACKGROUND) {
                    client.execute(
                        """
                        SELECT $CRYPTO_ORDER_SELECT_COLS
                        FROM $TBL_CRYPTO_ORDERS
                        WHERE buyer_uid = $1 AND COALESCE(target_bg_id, 0) = $2 AND COALESCE(order_kind, 'PREMIUM') = 'BACKGROUND' AND COALESCE(is_sandbox, FALSE) = $3 AND status_tag = 'PENDING'
                        ORDER BY order_uid DESC
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(buyerUserId, targetBackgroundId, isSandbox)
                    )
                } else {
                    client.execute(
                        """
                        SELECT $CRYPTO_ORDER_SELECT_COLS
                        FROM $TBL_CRYPTO_ORDERS
                        WHERE buyer_uid = $1 AND COALESCE(payment_request_id, 0) = 0 AND COALESCE(order_kind, 'PREMIUM') = $2 AND plan_days = $3 AND COALESCE(is_sandbox, FALSE) = $4 AND status_tag = 'PENDING'
                        ORDER BY order_uid DESC
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(buyerUserId, cleanKind, planDays, isSandbox)
                    )
                }
                res.rows.firstOrNull()?.let { mapRowToCryptoOrder(it) }
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun getAllPendingCryptoOrdersForUser(buyerUserId: Int): List<CryptoOrder> = withContext(Dispatchers.IO) {
        if (buyerUserId <= 0) return@withContext emptyList()
        val nowMs = System.currentTimeMillis()
        try {
            return@withContext withConnection { client ->
                val res = client.execute(
                    """
                    SELECT $CRYPTO_ORDER_SELECT_COLS
                    FROM $TBL_CRYPTO_ORDERS
                    WHERE buyer_uid = $1 AND status_tag = 'PENDING' AND expires_ms > $2
                    ORDER BY order_uid DESC
                    LIMIT 10;
                    """.trimIndent(),
                    listOf(buyerUserId, nowMs)
                )
                res.rows.map { mapRowToCryptoOrder(it) }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun updateCryptoOrderNoMemoHints(
        orderId: Int,
        expectedSenderAddress: String,
        userTxHash: String
    ): Result<CryptoOrder> = withContext(Dispatchers.IO) {
        if (orderId <= 0) return@withContext Result.failure(IllegalStateException("Некорректный ID заказа"))
        try {
            val updated = withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_CRYPTO_ORDERS
                    SET expected_sender_addr = $1,
                        user_tx_hash = $2
                    WHERE order_uid = $3
                    RETURNING $CRYPTO_ORDER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(expectedSenderAddress.trim().take(120), userTxHash.trim().take(120), orderId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Заказ не найден")
                mapRowToCryptoOrder(row)
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось сохранить данные отправителя: $err", t))
        }
    }

    suspend fun confirmCryptoOrderPayment(
        orderId: Int,
        txHash: String,
        senderAddress: String
    ): Result<Pair<CryptoOrder, User>> = withContext(Dispatchers.IO) {
        val cleanHash = txHash.trim()
        if (orderId <= 0 || cleanHash.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Отсутствует хэш транзакции"))
        }
        try {
            val outcome = withConnection { client ->
                client.simpleQuery("BEGIN")
                try {
                    val existingHash = client.execute(
                        "SELECT order_uid FROM $TBL_CRYPTO_ORDERS WHERE tx_hash = $1 AND order_uid <> $2 LIMIT 1;",
                        listOf(cleanHash, orderId)
                    )
                    if (existingHash.rows.isNotEmpty()) {
                        throw IllegalStateException("Эта транзакция уже была использована для другого заказа")
                    }

                    val updRes = client.execute(
                        """
                        UPDATE $TBL_CRYPTO_ORDERS
                        SET status_tag = 'PAID', tx_hash = $1, sender_addr = $2, confirmed_stamp = CURRENT_TIMESTAMP
                        WHERE order_uid = $3 AND status_tag <> 'PAID'
                        RETURNING $CRYPTO_ORDER_SELECT_COLS;
                        """.trimIndent(),
                        listOf(cleanHash, senderAddress.trim(), orderId)
                    )
                    val orderRow = updRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Заказ уже подтверждён или не найден")
                    val confirmedOrder = mapRowToCryptoOrder(orderRow)

                    val targetUserId = confirmedOrder.resolvedBeneficiaryUserId
                    val isGiftCheck = confirmedOrder.paymentRequestId > 0
                    val gramStr = confirmedOrder.exactAmountText
                    val sandboxTag = if (confirmedOrder.isSandbox) " (Песочница)" else ""

                    val returnedCallerUser = if (isGiftCheck) {
                        val payerRow = client.execute(
                            "SELECT entry_tag, COALESCE(NULLIF(TRIM(title_first || ' ' || title_last), ''), entry_tag) AS disp_name FROM $TBL_USERS WHERE rec_uid = $1;",
                            listOf(confirmedOrder.buyerUserId)
                        ).rows.firstOrNull() ?: throw IllegalStateException("Плательщик не найден")
                        val payerLogin = payerRow.getString("entry_tag") ?: "user${confirmedOrder.buyerUserId}"
                        val payerDisp = payerRow.getString("disp_name") ?: payerLogin

                        val liveCoinCostForReq = if (confirmedOrder.isCoinsOrder()) {
                            confirmedOrder.coinsAmount.coerceAtLeast(1)
                        } else {
                            kotlin.math.ceil(confirmedOrder.expectedRub.coerceAtLeast(1.0)).toInt().coerceAtLeast(1)
                        }
                        val claimReq = client.execute(
                            """
                            UPDATE $TBL_PAYMENT_REQUESTS
                            SET status_tag = 'PAID',
                                paid_by_uid = $2,
                                paid_by_login = $3,
                                paid_by_name = $4,
                                paid_stamp = CURRENT_TIMESTAMP,
                                recipient_notified = FALSE,
                                expected_rub = $5,
                                coin_cost = $6
                            WHERE req_uid = $1 AND status_tag = 'PENDING' AND requester_uid <> $2
                            RETURNING requester_login, expected_rub;
                            """.trimIndent(),
                            listOf(
                                confirmedOrder.paymentRequestId,
                                confirmedOrder.buyerUserId,
                                payerLogin,
                                payerDisp,
                                confirmedOrder.expectedRub,
                                liveCoinCostForReq
                            )
                        )
                        val claimedRow = claimReq.rows.firstOrNull()
                            ?: throw IllegalStateException("Чек уже оплачен другим пользователем")
                        val reqLogin = claimedRow.getString("requester_login") ?: "user$targetUserId"

                        if (confirmedOrder.isCoinsOrder()) {
                            val coinsToCredit = confirmedOrder.coinsAmount.coerceAtLeast(1)
                            client.execute(
                                "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
                                listOf(coinsToCredit, targetUserId)
                            )
                            insertUserNotice(
                                client = client,
                                targetUserId = targetUserId,
                                type = UserNoticeType.GIFT_PAYMENT_RECEIVED,
                                title = "Оплачено пользователем @$payerLogin!$sandboxTag",
                                message = "@$payerLogin оплатил ваш запрос в чате: начислено +$coinsToCredit монет.",
                                reason = "",
                                issuerName = "@$payerLogin"
                            )
                        } else {
                            grantTimedPremiumDaysInternal(
                                client = client,
                                userId = targetUserId,
                                days = confirmedOrder.planDays,
                                noticeTitle = "Оплачено пользователем @$payerLogin!$sandboxTag",
                                noticeMessage = "@$payerLogin оплатил вам Premium на ${confirmedOrder.planDays} дн.!",
                                issuerName = "@$payerLogin"
                            )
                            awardReferralPremiumBonusInternal(
                                client = client,
                                buyerUserId = targetUserId,
                                planLabel = "${confirmedOrder.planDays} дней (подарок в чате)$sandboxTag"
                            )
                        }

                        // Reward payer with +15 bonus coins!
                        val payerUpdRes = client.execute(
                            "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2 RETURNING $USER_SELECT_COLS;",
                            listOf(TonConstants.PAYER_GIFT_BONUS_COINS, confirmedOrder.buyerUserId)
                        )
                        val updatedPayerRow = payerUpdRes.rows.firstOrNull()
                            ?: throw IllegalStateException("Плательщик не найден")
                        insertUserNotice(
                            client = client,
                            targetUserId = confirmedOrder.buyerUserId,
                            type = UserNoticeType.COIN_PURCHASE_REWARD,
                            title = "+${TonConstants.PAYER_GIFT_BONUS_COINS} монет в подарок!",
                            message = "Вы оплатили покупку для @$reqLogin. В знак благодарности дарим вам ${TonConstants.PAYER_GIFT_BONUS_COINS} монет!",
                            reason = "",
                            issuerName = "GDZai"
                        )
                        mapRowToUser(updatedPayerRow).also { cacheUserInMemory(it) }
                    } else if (confirmedOrder.isBackgroundOrder()) {
                        val bgTitle = PostgresShopDao.grantBackgroundFromTonOrderInternal(
                            client = client,
                            userId = targetUserId,
                            bgId = confirmedOrder.targetBackgroundId,
                            expectedRub = confirmedOrder.expectedRub
                        )
                        val userRow = client.execute(
                            "SELECT $USER_SELECT_COLS FROM $TBL_USERS WHERE rec_uid = $1;",
                            listOf(targetUserId)
                        ).rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")
                        insertUserNotice(
                            client = client,
                            targetUserId = targetUserId,
                            type = UserNoticeType.COIN_PURCHASE_REWARD,
                            title = "Фон «$bgTitle» приобретён!$sandboxTag",
                            message = "Поступление $gramStr GRAM проверено$sandboxTag. Новый фон профиля добавлен в вашу коллекцию.",
                            reason = "",
                            issuerName = if (confirmedOrder.isSandbox) "TON Sandbox" else "TON / GRAM"
                        )
                        mapRowToUser(userRow).also { cacheUserInMemory(it) }
                    } else if (confirmedOrder.isCoinsOrder()) {
                        val coinsToCredit = confirmedOrder.coinsAmount.coerceAtLeast(1)
                        val updCoinsRes = client.execute(
                            "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2 RETURNING $USER_SELECT_COLS;",
                            listOf(coinsToCredit, targetUserId)
                        )
                        val coinRow = updCoinsRes.rows.firstOrNull()
                            ?: throw IllegalStateException("Пользователь не найден")
                        insertUserNotice(
                            client = client,
                            targetUserId = targetUserId,
                            type = UserNoticeType.COIN_PURCHASE_REWARD,
                            title = "Монеты зачислены!$sandboxTag",
                            message = "Поступление $gramStr GRAM проверено$sandboxTag. Вам начислено +$coinsToCredit монет.",
                            reason = "",
                            issuerName = if (confirmedOrder.isSandbox) "TON Sandbox" else "TON / GRAM"
                        )
                        mapRowToUser(coinRow).also { cacheUserInMemory(it) }
                    } else {
                        val targetTier = confirmedOrder.resolvedSubscriptionTier()
                        val u = grantTimedPremiumDaysInternal(
                            client = client,
                            userId = targetUserId,
                            days = confirmedOrder.planDays,
                            noticeTitle = "Оплата GRAM подтверждена!$sandboxTag",
                            noticeMessage = "Поступление $gramStr GRAM проверено$sandboxTag. Вам активирована подписка ${targetTier.displayName} на ${confirmedOrder.planDays} дн.",
                            issuerName = if (confirmedOrder.isSandbox) "TON Sandbox" else "TON / GRAM",
                            tier = targetTier
                        )
                        awardReferralPremiumBonusInternal(
                            client = client,
                            buyerUserId = targetUserId,
                            planLabel = "${targetTier.displayName} ${confirmedOrder.planDays} дн. за GRAM$sandboxTag"
                        )
                        u
                    }
                    client.simpleQuery("COMMIT")
                    Pair(confirmedOrder, returnedCallerUser)
                } catch (inner: Throwable) {
                    try {
                        client.simpleQuery("ROLLBACK")
                    } catch (_: Throwable) {
                    }
                    throw inner
                }
            }
            Result.success(outcome)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось подтвердить оплату GRAM: $err", t))
        }
    }

    internal fun mapRowToPaymentRequest(row: PgRow): ChatPaymentRequest = ChatPaymentRequest(
        id = row.getInt("req_uid", 0),
        roomId = row.getInt("room_uid", 0),
        messageId = row.getInt("msg_uid", 0),
        requesterUserId = row.getInt("requester_uid", 0),
        requesterLogin = row.getString("requester_login") ?: "",
        requesterName = row.getString("requester_name") ?: "",
        itemKind = row.getString("item_kind") ?: TonConstants.REQUEST_ITEM_PREMIUM_30,
        planDays = row.getInt("plan_days", 30),
        coinsAmount = row.getInt("coins_amount", 0),
        coinCost = row.getInt("coin_cost", 0),
        expectedRub = row.getDouble("expected_rub", 0.0),
        status = row.getString("status_tag") ?: "PENDING",
        paidByUserId = row.getInt("paid_by_uid", 0),
        paidByLogin = row.getString("paid_by_login") ?: "",
        paidByName = row.getString("paid_by_name") ?: "",
        paidAt = row.getString("paid_stamp") ?: "",
        recipientNotified = row.getBoolean("recipient_notified", false),
        createdAt = row.getString("created_stamp") ?: ""
    )

    suspend fun getChatPaymentRequestById(requestId: Int): ChatPaymentRequest? = withContext(Dispatchers.IO) {
        if (requestId <= 0) return@withContext null
        try {
            withConnection { client ->
                client.execute(
                    """
                    SELECT req_uid, room_uid, msg_uid, requester_uid, requester_login, requester_name,
                           item_kind, plan_days, coins_amount, coin_cost, expected_rub, status_tag,
                           paid_by_uid, paid_by_login, paid_by_name,
                           COALESCE(paid_stamp::TEXT, '') AS paid_stamp,
                           COALESCE(recipient_notified, FALSE) AS recipient_notified,
                           created_stamp::TEXT AS created_stamp
                    FROM $TBL_PAYMENT_REQUESTS
                    WHERE req_uid = $1;
                    """.trimIndent(),
                    listOf(requestId)
                ).rows.firstOrNull()?.let { mapRowToPaymentRequest(it) }
            }
        } catch (t: Throwable) {
            recordConnectionError(t)
            null
        }
    }

    suspend fun payChatPaymentRequestWithCoins(
        payer: User,
        requestId: Int
    ): Result<Pair<ChatPaymentRequest, User>> = withContext(Dispatchers.IO) {
        if (payer.id <= 0 || requestId <= 0) {
            return@withContext Result.failure(IllegalStateException("Некорректные данные чека"))
        }
        try {
            val outcome = withConnection { client ->
                client.simpleQuery("BEGIN")
                try {
                    val cfgRow = client.execute(
                        """
                        SELECT COALESCE(prem_30d_rub, ${TonConstants.DEFAULT_30D_RUB}) AS prem_30d_rub,
                               COALESCE(prem_10d_rub, ${TonConstants.DEFAULT_10D_RUB}) AS prem_10d_rub,
                               COALESCE(prem_discount_pct, 0) AS prem_discount_pct,
                               COALESCE(gram_rub_rate, ${TonConstants.DEFAULT_GRAM_RUB_RATE}) AS gram_rub_rate,
                               COALESCE(coins_per_rub, ${TonConstants.DEFAULT_COINS_PER_RUB}) AS coins_per_rub
                        FROM $TBL_CONFIG WHERE cfg_uid = 1 LIMIT 1;
                        """.trimIndent()
                    ).rows.firstOrNull()
                    val liveSettings = SystemSettings(
                        premium30dRub = cfgRow?.getDouble("prem_30d_rub", TonConstants.DEFAULT_30D_RUB) ?: TonConstants.DEFAULT_30D_RUB,
                        premium10dRub = cfgRow?.getDouble("prem_10d_rub", TonConstants.DEFAULT_10D_RUB) ?: TonConstants.DEFAULT_10D_RUB,
                        premiumDiscountPercent = cfgRow?.getInt("prem_discount_pct", 0)?.coerceIn(0, 99) ?: 0,
                        gramRubRate = cfgRow?.getDouble("gram_rub_rate", TonConstants.DEFAULT_GRAM_RUB_RATE) ?: TonConstants.DEFAULT_GRAM_RUB_RATE,
                        coinsPerRub = cfgRow?.getDouble("coins_per_rub", TonConstants.DEFAULT_COINS_PER_RUB) ?: TonConstants.DEFAULT_COINS_PER_RUB
                    )

                    val payerLogin = payer.login.ifBlank { payer.effectiveChatUsername }
                    val payerDisp = payer.fullName.ifBlank { payerLogin }
                    val claimRes = client.execute(
                        """
                        UPDATE $TBL_PAYMENT_REQUESTS
                        SET status_tag = 'PAID',
                            paid_by_uid = $2,
                            paid_by_login = $3,
                            paid_by_name = $4,
                            paid_stamp = CURRENT_TIMESTAMP,
                            recipient_notified = FALSE
                        WHERE req_uid = $1 AND status_tag = 'PENDING' AND requester_uid <> $2
                        RETURNING req_uid, room_uid, msg_uid, requester_uid, requester_login, requester_name,
                                  item_kind, plan_days, coins_amount, coin_cost, expected_rub, status_tag,
                                  paid_by_uid, paid_by_login, paid_by_name,
                                  COALESCE(paid_stamp::TEXT, '') AS paid_stamp,
                                  COALESCE(recipient_notified, FALSE) AS recipient_notified,
                                  created_stamp::TEXT AS created_stamp;
                        """.trimIndent(),
                        listOf(requestId, payer.id, payerLogin, payerDisp)
                    )
                    val claimedRow = claimRes.rows.firstOrNull()
                    if (claimedRow == null) {
                        val existing = client.execute(
                            "SELECT requester_uid, status_tag FROM $TBL_PAYMENT_REQUESTS WHERE req_uid = $1;",
                            listOf(requestId)
                        ).rows.firstOrNull() ?: throw IllegalStateException("Чек не найден")
                        if (existing.getInt("requester_uid", 0) == payer.id) {
                            throw IllegalStateException("Нельзя оплатить собственный чек")
                        }
                        if (existing.getString("status_tag").equals("PAID", ignoreCase = true)) {
                            throw IllegalStateException("Чек уже оплачен")
                        }
                        throw IllegalStateException("Не удалось оплатить чек")
                    }
                    val reqBefore = mapRowToPaymentRequest(claimedRow)
                    val coinCost = reqBefore.copy(status = "PENDING").resolvedCoinCost(liveSettings)
                    val liveRub = reqBefore.copy(status = "PENDING").resolvedRub(liveSettings)
                    client.execute(
                        "UPDATE $TBL_PAYMENT_REQUESTS SET coin_cost = $1, expected_rub = $2 WHERE req_uid = $3;",
                        listOf(coinCost, liveRub, reqBefore.id)
                    )
                    val req = reqBefore.copy(coinCost = coinCost, expectedRub = liveRub)

                    val debitRes = client.execute(
                        """
                        UPDATE $TBL_USERS
                        SET vault_tokens = vault_tokens - $1
                        WHERE rec_uid = $2 AND vault_tokens >= $1
                        RETURNING vault_tokens;
                        """.trimIndent(),
                        listOf(coinCost, payer.id)
                    )
                    if (debitRes.rows.isEmpty()) {
                        throw IllegalStateException("Недостаточно монет: требуется $coinCost монет")
                    }

                    // Credit item to requester
                    if (req.isCoinsRequest) {
                        val addCoins = req.coinsAmount.coerceAtLeast(1)
                        client.execute(
                            "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
                            listOf(addCoins, req.requesterUserId)
                        )
                        insertUserNotice(
                            client = client,
                            targetUserId = req.requesterUserId,
                            type = UserNoticeType.GIFT_PAYMENT_RECEIVED,
                            title = "Оплачено пользователем @$payerLogin!",
                            message = "@$payerLogin оплатил ваш запрос: вам начислено +$addCoins монет!",
                            reason = "",
                            issuerName = "@$payerLogin"
                        )
                    } else {
                        grantTimedPremiumDaysInternal(
                            client = client,
                            userId = req.requesterUserId,
                            days = req.planDays,
                            noticeTitle = "Оплачено пользователем @$payerLogin!",
                            noticeMessage = "@$payerLogin оплатил вам Premium на ${req.planDays} дней!",
                            issuerName = "@$payerLogin"
                        )
                        awardReferralPremiumBonusInternal(
                            client = client,
                            buyerUserId = req.requesterUserId,
                            planLabel = "${req.planDays} дней (подарок в чате)"
                        )
                    }

                    // Bonus +15 coins to the payer for helping another user!
                    val bonusRes = client.execute(
                        "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2 RETURNING $USER_SELECT_COLS;",
                        listOf(TonConstants.PAYER_GIFT_BONUS_COINS, payer.id)
                    )
                    val updatedPayerRow = bonusRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Пользователь не найден")
                    insertUserNotice(
                        client = client,
                        targetUserId = payer.id,
                        type = UserNoticeType.COIN_PURCHASE_REWARD,
                        title = "+${TonConstants.PAYER_GIFT_BONUS_COINS} монет в подарок!",
                        message = "Вы оплатили покупку пользователю @${req.requesterLogin}. В знак благодарности дарим вам ${TonConstants.PAYER_GIFT_BONUS_COINS} монет!",
                        reason = "",
                        issuerName = "GDZai"
                    )
                    val updatedPayer = mapRowToUser(updatedPayerRow).also { cacheUserInMemory(it) }
                    client.simpleQuery("COMMIT")
                    Pair(req, updatedPayer)
                } catch (inner: Throwable) {
                    try {
                        client.simpleQuery("ROLLBACK")
                    } catch (_: Throwable) {
                    }
                    throw inner
                }
            }
            Result.success(outcome)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка оплаты чека монетами: $err", t))
        }
    }

    suspend fun fetchAndMarkUnnotifiedPaidRequests(requesterUserId: Int): List<ChatPaymentRequest> = withContext(Dispatchers.IO) {
        if (requesterUserId <= 0) return@withContext emptyList()
        try {
            withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_PAYMENT_REQUESTS
                    SET recipient_notified = TRUE
                    WHERE req_uid IN (
                        SELECT req_uid
                        FROM $TBL_PAYMENT_REQUESTS
                        WHERE requester_uid = $1
                          AND status_tag = 'PAID'
                          AND paid_by_uid > 0
                          AND paid_by_uid <> $1
                          AND COALESCE(recipient_notified, FALSE) = FALSE
                        ORDER BY req_uid ASC
                        LIMIT 5
                    )
                    RETURNING req_uid, room_uid, msg_uid, requester_uid, requester_login, requester_name,
                              item_kind, plan_days, coins_amount, coin_cost, expected_rub, status_tag,
                              paid_by_uid, paid_by_login, paid_by_name,
                              COALESCE(paid_stamp::TEXT, '') AS paid_stamp,
                              COALESCE(recipient_notified, FALSE) AS recipient_notified,
                              created_stamp::TEXT AS created_stamp;
                    """.trimIndent(),
                    listOf(requesterUserId)
                )
                res.rows.map { mapRowToPaymentRequest(it) }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun depositSandboxPayment(
        recipientWallet: String,
        senderWallet: String,
        amountGram: Double,
        comment: String,
        isConfirmedOk: Boolean = true
    ): Result<SandboxDepositReceipt> = withContext(Dispatchers.IO) {
        val amountNano = PremiumPricingCalculator.gramToNano(amountGram)
        if (amountNano <= 0L) {
            return@withContext Result.failure(IllegalStateException("Введите корректную сумму GRAM > 0"))
        }
        val cleanRecipient = TonAddressUtils.normalizeToRaw(recipientWallet).ifBlank { TonConstants.SANDBOX_WALLET_ADDRESS }
        val cleanSender = TonAddressUtils.normalizeToRaw(senderWallet).ifBlank { TonConstants.SANDBOX_DEFAULT_SENDER }
        val nowSec = System.currentTimeMillis() / 1000L
        val eventId = "sbx_evt_${nowSec}_${(100000..999999).random()}"
        val statusTag = if (isConfirmedOk) "ok" else "failed"
        val rawEventJson = TonGramService.buildSandboxTonApiEventJson(
            eventId = eventId,
            recipientWallet = cleanRecipient,
            senderWallet = cleanSender,
            amountNano = amountNano,
            comment = comment.trim(),
            isConfirmedOk = isConfirmedOk,
            timestampSec = nowSec
        )

        try {
            val receipt = withConnection { client ->
                client.execute(
                    """
                    INSERT INTO $TBL_SANDBOX_TXS
                    (event_id, recipient_addr, sender_addr, amount_nano, comment_txt, status_tag, event_json, created_sec)
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8);
                    """.trimIndent(),
                    listOf(eventId, cleanRecipient, cleanSender, amountNano, comment.trim(), statusTag, rawEventJson, nowSec)
                )
                val balRes = client.execute(
                    """
                    SELECT COALESCE(SUM(amount_nano), 0) AS bal_nano
                    FROM $TBL_SANDBOX_TXS
                    WHERE recipient_addr = $1 AND status_tag = 'ok';
                    """.trimIndent(),
                    listOf(cleanRecipient)
                )
                val balNano = balRes.rows.firstOrNull()?.getLongOrNull("bal_nano") ?: 0L
                SandboxDepositReceipt(
                    eventId = eventId,
                    walletAddress = cleanRecipient,
                    amountNano = amountNano,
                    newWalletBalanceGram = PremiumPricingCalculator.nanoToGram(balNano),
                    comment = comment.trim(),
                    isConfirmedOk = isConfirmedOk,
                    rawEventJson = rawEventJson
                )
            }
            Result.success(receipt)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка пополнения песочницы: $err", t))
        }
    }

    suspend fun getSandboxEventsJsonList(
        recipientWallet: String,
        limit: Int = 50
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val cleanRecipient = TonAddressUtils.normalizeToRaw(recipientWallet).ifBlank { TonConstants.SANDBOX_WALLET_ADDRESS }
        try {
            val jsons = withConnection { client ->
                val res = client.execute(
                    """
                    SELECT event_json
                    FROM $TBL_SANDBOX_TXS
                    WHERE recipient_addr = $1
                    ORDER BY tx_uid DESC
                    LIMIT $2;
                    """.trimIndent(),
                    listOf(cleanRecipient, limit.coerceIn(1, 200))
                )
                res.rows.mapNotNull { it.getString("event_json") }
            }
            Result.success(jsons)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось опросить песочницу: $err", t))
        }
    }

    suspend fun getSandboxWalletOverview(
        walletAddress: String = TonConstants.SANDBOX_WALLET_ADDRESS,
        cachedRate: Double = TonConstants.DEFAULT_GRAM_RUB_RATE
    ): Result<TonWalletOverview> = withContext(Dispatchers.IO) {
        val cleanRecipient = TonAddressUtils.normalizeToRaw(walletAddress).ifBlank { TonConstants.SANDBOX_WALLET_ADDRESS }
        try {
            val overview = withConnection { client ->
                val balRes = client.execute(
                    """
                    SELECT COALESCE(SUM(amount_nano), 0) AS bal_nano
                    FROM $TBL_SANDBOX_TXS
                    WHERE recipient_addr = $1 AND status_tag = 'ok';
                    """.trimIndent(),
                    listOf(cleanRecipient)
                )
                val balNano = balRes.rows.firstOrNull()?.getLongOrNull("bal_nano") ?: 0L
                val evRes = client.execute(
                    """
                    SELECT event_json
                    FROM $TBL_SANDBOX_TXS
                    WHERE recipient_addr = $1
                    ORDER BY tx_uid DESC
                    LIMIT 50;
                    """.trimIndent(),
                    listOf(cleanRecipient)
                )
                val txs = evRes.rows
                    .mapNotNull { it.getString("event_json") }
                    .flatMap { TonGramService.parseTonApiEventsJson(it, cleanRecipient) }
                val balGram = PremiumPricingCalculator.nanoToGram(balNano)
                TonWalletOverview(
                    walletAddress = cleanRecipient,
                    tonBalance = balGram,
                    gramBalance = balGram,
                    gramRubRate = cachedRate,
                    recentTransactions = txs,
                    statusError = null
                )
            }
            Result.success(overview)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось загрузить песочницу: $err", t))
        }
    }

    suspend fun clearSandboxTransactions(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                client.execute("DELETE FROM $TBL_SANDBOX_TXS;")
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось очистить песочницу: $err", t))
        }
    }

    private fun mapRowToCryptoOrder(row: PgRow): CryptoOrder = CryptoOrder(
        id = row.getInt("order_uid", 0),
        buyerUserId = row.getInt("buyer_uid", 0),
        beneficiaryUserId = row.getInt("beneficiary_uid", 0),
        paymentRequestId = row.getInt("payment_request_id", 0),
        planDays = row.getInt("plan_days", 30),
        planTier = (row.getString("plan_tier") ?: "ULTRA").trim().uppercase().ifBlank { "ULTRA" },
        orderKind = row.getString("order_kind") ?: TonConstants.ORDER_KIND_PREMIUM,
        coinsAmount = row.getInt("coins_amount", 0),
        targetBackgroundId = row.getInt("target_bg_id", 0),
        walletAddress = row.getString("wallet_addr") ?: TonConstants.ADMIN_WALLET_ADDRESS,
        amountGramNano = row.getLongOrNull("amount_gram_nano") ?: 0L,
        expectedRub = row.getDouble("expected_rub", 0.0),
        discountPercent = row.getInt("discount_pct", 0),
        memoTag = row.getString("memo_tag") ?: "",
        status = row.getString("status_tag") ?: "PENDING",
        txHash = row.getString("tx_hash") ?: "",
        senderAddress = row.getString("sender_addr") ?: "",
        expectedSenderAddress = row.getString("expected_sender_addr") ?: "",
        userTxHash = row.getString("user_tx_hash") ?: "",
        isSandbox = row.getBoolean("is_sandbox", false),
        createdAt = row.getString("created_stamp") ?: "",
        createdAtEpochMs = row.getLongOrNull("created_ms") ?: 0L,
        expiresAtEpochMs = row.getLongOrNull("expires_ms") ?: 0L,
        confirmedAt = row.getString("confirmed_stamp") ?: ""
    )

    private fun mapRowToStarsOrder(row: PgRow): StarsOrder = StarsOrder(
        id = row.getInt("order_uid", 0),
        payCode = (row.getString("pay_code") ?: "").trim().uppercase(),
        buyerUserId = row.getInt("buyer_uid", 0),
        buyerLogin = row.getString("buyer_login") ?: "",
        itemKind = row.getString("item_kind") ?: StarsConstants.ITEM_PREMIUM_30,
        planDays = row.getInt("plan_days", 0),
        coinsAmount = row.getInt("coins_amount", 0),
        targetBackgroundId = row.getInt("target_bg_id", 0),
        starsAmount = row.getInt("stars_amount", 1),
        status = row.getString("status_tag") ?: "PENDING",
        telegramUserId = row.getLongOrNull("telegram_user_id") ?: 0L,
        uiCelebrated = row.getBoolean("ui_celebrated", false),
        createdAtEpochMs = row.getLongOrNull("created_ms") ?: 0L,
        paidAtEpochMs = row.getLongOrNull("paid_ms")
    )

    private fun generateStarsPayCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) {
                append(alphabet[(0 until alphabet.length).random()])
            }
        }
    }

    suspend fun createOrReuseStarsOrder(
        buyerUserId: Int,
        buyerLogin: String,
        itemKind: String,
        planDays: Int,
        coinsAmount: Int,
        targetBackgroundId: Int,
        starsAmount: Int,
        planTier: String = StarsConstants.parseTierFromKind(itemKind)?.name ?: "ULTRA"
    ): Result<StarsOrder> = withContext(Dispatchers.IO) {
        if (buyerUserId <= 0 || starsAmount <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректные параметры заказа в звёздах"))
        }
        val cleanKind = itemKind.trim().uppercase()
        val cleanTier = planTier.trim().uppercase().ifBlank { "ULTRA" }
        val nowMs = System.currentTimeMillis()
        try {
            val order = withConnection { client ->
                val existingRes = client.execute(
                    """
                    SELECT order_uid, pay_code, buyer_uid, buyer_login, item_kind,
                           plan_days, coins_amount, target_bg_id, stars_amount,
                           status_tag, telegram_user_id, ui_celebrated, created_ms, paid_ms
                    FROM $TBL_STARS_ORDERS
                    WHERE buyer_uid = $1
                      AND status_tag = 'PENDING'
                      AND item_kind = $2
                      AND plan_days = $3
                      AND coins_amount = $4
                      AND target_bg_id = $5
                      AND stars_amount = $6
                      AND COALESCE(NULLIF(plan_tier, ''), 'ULTRA') = $7
                    ORDER BY order_uid DESC
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(buyerUserId, cleanKind, planDays, coinsAmount, targetBackgroundId, starsAmount, cleanTier)
                )
                existingRes.rows.firstOrNull()?.let { return@withConnection mapRowToStarsOrder(it) }

                client.execute(
                    """
                    UPDATE $TBL_STARS_ORDERS
                    SET status_tag = 'CANCELLED'
                    WHERE buyer_uid = $1 AND status_tag = 'PENDING';
                    """.trimIndent(),
                    listOf(buyerUserId)
                )

                var inserted: StarsOrder? = null
                repeat(8) {
                    if (inserted == null) {
                        val candidateCode = generateStarsPayCode()
                        val ins = client.execute(
                            """
                            INSERT INTO $TBL_STARS_ORDERS (
                                pay_code, buyer_uid, buyer_login, item_kind,
                                plan_days, plan_tier, coins_amount, target_bg_id, stars_amount,
                                status_tag, ui_celebrated, created_ms
                            )
                            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 'PENDING', FALSE, $10)
                            ON CONFLICT (pay_code) DO NOTHING
                            RETURNING order_uid, pay_code, buyer_uid, buyer_login, item_kind,
                                      plan_days, coins_amount, target_bg_id, stars_amount,
                                      status_tag, telegram_user_id, ui_celebrated, created_ms, paid_ms;
                            """.trimIndent(),
                            listOf(
                                candidateCode,
                                buyerUserId,
                                buyerLogin.trim().take(100),
                                cleanKind,
                                planDays.coerceAtLeast(0),
                                cleanTier,
                                coinsAmount.coerceAtLeast(0),
                                targetBackgroundId.coerceAtLeast(0),
                                starsAmount.coerceAtLeast(1),
                                nowMs
                            )
                        )
                        ins.rows.firstOrNull()?.let { inserted = mapRowToStarsOrder(it) }
                    }
                }
                inserted ?: throw IllegalStateException("Не удалось сгенерировать уникальный код оплаты")
            }
            Result.success(order)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка создания заказа Telegram Stars: $err", t))
        }
    }

    suspend fun cancelStarsOrder(userId: Int, orderId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (userId <= 0 || orderId <= 0) return@withContext Result.success(Unit)
        try {
            withConnection { client ->
                client.execute(
                    """
                    UPDATE $TBL_STARS_ORDERS
                    SET status_tag = 'CANCELLED'
                    WHERE order_uid = $1 AND buyer_uid = $2 AND status_tag = 'PENDING';
                    """.trimIndent(),
                    listOf(orderId, userId)
                )
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось отменить заказ звёзд: $err", t))
        }
    }

    suspend fun getActivePendingStarsOrderForUser(userId: Int): StarsOrder? = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext null
        try {
            withConnection { client ->
                val res = client.execute(
                    """
                    SELECT order_uid, pay_code, buyer_uid, buyer_login, item_kind,
                           plan_days, coins_amount, target_bg_id, stars_amount,
                           status_tag, telegram_user_id, ui_celebrated, created_ms, paid_ms
                    FROM $TBL_STARS_ORDERS
                    WHERE buyer_uid = $1 AND status_tag = 'PENDING'
                    ORDER BY order_uid DESC
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(userId)
                )
                res.rows.firstOrNull()?.let { mapRowToStarsOrder(it) }
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun claimUncelebratedPaidStarsOrders(userId: Int): List<StarsOrder> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext emptyList()
        try {
            withConnection { client ->
                val res = client.execute(
                    """
                    UPDATE $TBL_STARS_ORDERS
                    SET ui_celebrated = TRUE
                    WHERE order_uid IN (
                        SELECT order_uid
                        FROM $TBL_STARS_ORDERS
                        WHERE buyer_uid = $1
                          AND status_tag = 'PAID'
                          AND COALESCE(ui_celebrated, FALSE) = FALSE
                        ORDER BY order_uid ASC
                        LIMIT 5
                    )
                    RETURNING order_uid, pay_code, buyer_uid, buyer_login, item_kind,
                              plan_days, coins_amount, target_bg_id, stars_amount,
                              status_tag, telegram_user_id, ui_celebrated, created_ms, paid_ms;
                    """.trimIndent(),
                    listOf(userId)
                )
                res.rows.map { mapRowToStarsOrder(it) }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun syncDailyActiveAndStreak(
        userId: Int,
        activeSecondsToday: Int,
        todayDateStr: String = TimeUtils.todayMskDate()
    ): Result<StreakSyncOutcome> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalStateException("Не авторизован"))
        try {
            val outcome = withConnection { client ->
                val res = client.execute(
                    """
                    SELECT vault_tokens,
                           COALESCE(streak_days, 0) AS streak_days,
                           COALESCE(last_streak_date, '') AS last_streak_date,
                           COALESCE(today_active_sec, 0) AS today_active_sec,
                           COALESCE(today_active_date, '') AS today_active_date,
                           COALESCE(streak_milestones_json, '') AS streak_milestones_json,
                           COALESCE(last_streak_coin_date, '') AS last_streak_coin_date
                    FROM $TBL_USERS
                    WHERE rec_uid = $1;
                    """.trimIndent(),
                    listOf(userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Пользователь не найден")

                val currentCoins = row.getInt("vault_tokens", 0)
                val currentStreak = row.getInt("streak_days", 0)
                val lastStreakDate = row.getString("last_streak_date") ?: ""
                val dbActiveDate = row.getString("today_active_date") ?: ""
                val dbActiveSec = if (dbActiveDate == todayDateStr) row.getInt("today_active_sec", 0) else 0
                val effectiveActive = maxOf(dbActiveSec, activeSecondsToday).coerceAtLeast(0)

                val existingMilestones = StreakAndReferralEconomics.parseMilestonesJson(
                    row.getString("streak_milestones_json")
                ).toMutableList()
                var lastStreakCoinDate = row.getString("last_streak_coin_date") ?: ""

                var nextStreak = currentStreak
                var nextLastStreakDate = lastStreakDate
                var newlyUnlockedMilestone: Int? = null
                var nextCoins = currentCoins
                var streakBonusAwarded = 0

                if (effectiveActive >= StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS) {
                    if (lastStreakDate != todayDateStr) {
                        val yesterday = TimeUtils.yesterdayMskDate()
                        nextStreak = if (lastStreakDate == yesterday && currentStreak > 0) {
                            currentStreak + 1
                        } else {
                            1
                        }
                        nextLastStreakDate = todayDateStr
                    } else if (nextStreak <= 0) {
                        nextStreak = 1
                    }

                    if (StreakAndReferralEconomics.isMilestoneDay(nextStreak) && !existingMilestones.contains(nextStreak)) {
                        existingMilestones.add(nextStreak)
                        newlyUnlockedMilestone = nextStreak
                    }

                    if (lastStreakCoinDate != todayDateStr) {
                        val bonus = StreakAndReferralEconomics.dailyStreakCoinsForUser(nextStreak)
                        if (bonus > 0) {
                            nextCoins += bonus
                            streakBonusAwarded = bonus
                            lastStreakCoinDate = todayDateStr
                        }
                    }
                } else {
                    // Check if streak already expired because user missed both today and yesterday
                    if (lastStreakDate.isNotBlank() && !TimeUtils.isDateTodayOrYesterdayMsk(lastStreakDate)) {
                        nextStreak = 0
                    }
                }

                val milestonesJson = StreakAndReferralEconomics.toMilestonesJson(existingMilestones)
                val updRes = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET today_active_sec = $1,
                        today_active_date = $2,
                        streak_days = $3,
                        last_streak_date = $4,
                        streak_milestones_json = $5,
                        last_streak_coin_date = $6,
                        vault_tokens = $7
                    WHERE rec_uid = $8
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(
                        effectiveActive,
                        todayDateStr,
                        nextStreak,
                        nextLastStreakDate,
                        milestonesJson,
                        lastStreakCoinDate,
                        nextCoins,
                        userId
                    )
                )
                val updatedUser = mapRowToUser(updRes.rows.first())
                cacheUserInMemory(updatedUser)
                StreakSyncOutcome(
                    user = updatedUser,
                    unlockedMilestoneDay = newlyUnlockedMilestone,
                    streakBonusCoinsAwarded = streakBonusAwarded
                )
            }
            Result.success(outcome)
        } catch (t: Throwable) {
            recordConnectionError(t)
            Result.failure(t)
        }
    }

    suspend fun adminSetUserStreakDays(
        targetUserId: Int,
        streakDays: Int,
        actorName: String
    ): Result<User> = withContext(Dispatchers.IO) {
        if (targetUserId <= 0) return@withContext Result.failure(IllegalStateException("Пользователь не найден"))
        val safeDays = streakDays.coerceIn(0, 100_000)
        val todayMsk = TimeUtils.todayMskDate()
        val nextLastStreakDate = if (safeDays > 0) todayMsk else ""
        val unlockedMilestonesJson = StreakAndReferralEconomics.toMilestonesJson(
            StreakAndReferralEconomics.milestonesUpTo(safeDays)
        )
        try {
            val updated = withConnection { client ->
                val updRes = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET streak_days = $1,
                        last_streak_date = $2,
                        streak_milestones_json = $3
                    WHERE rec_uid = $4
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(safeDays, nextLastStreakDate, unlockedMilestonesJson, targetUserId)
                )
                val row = updRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Пользователь не найден")
                insertUserNotice(
                    client = client,
                    targetUserId = targetUserId,
                    type = UserNoticeType.ADMIN_MESSAGE,
                    title = "Серия активности обновлена",
                    message = "Администратор установил вашу серию активности: $safeDays дн.",
                    reason = "",
                    issuerName = actorName
                )
                val user = mapRowToUser(row)
                cacheUserInMemory(user)
                user
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось изменить серию пользователя: $err", t))
        }
    }

    suspend fun applyReferralCode(
        newUserId: Int,
        rawCode: String,
        deviceFingerprint: DeviceFingerprint
    ): Result<User> = withContext(Dispatchers.IO) {
        val cleanCode = rawCode.trim()
        if (!Regex("^\\d{7}$").matches(cleanCode)) {
            return@withContext Result.failure(IllegalStateException("Введите ровно 7 цифр реферального кода"))
        }
        try {
            val updatedUser = withConnection { client ->
                val selfRes = client.execute(
                    "SELECT referred_by_uid, COALESCE(referral_code, '') AS referral_code FROM $TBL_USERS WHERE rec_uid = $1;",
                    listOf(newUserId)
                )
                val selfRow = selfRes.rows.firstOrNull() ?: throw IllegalStateException("Аккаунт не найден")
                if (selfRow.getIntOrNull("referred_by_uid") != null) {
                    throw IllegalStateException("Вы уже активировали реферальный код ранее")
                }
                if ((selfRow.getString("referral_code") ?: "") == cleanCode) {
                    throw IllegalStateException("Нельзя ввести собственный реферальный код")
                }

                val inviterRes = client.execute(
                    """
                    SELECT rec_uid, entry_tag,
                           COALESCE(device_model, '') AS device_model,
                           COALESCE(device_os, '') AS device_os,
                           COALESCE(device_kernel, '') AS device_kernel
                    FROM $TBL_USERS
                    WHERE referral_code = $1
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(cleanCode)
                )
                val inviterRow = inviterRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Пользователь с таким 7-значным кодом не найден")

                val inviterId = inviterRow.getInt("rec_uid", 0)
                if (inviterId <= 0 || inviterId == newUserId) {
                    throw IllegalStateException("Нельзя ввести собственный реферальный код")
                }

                val inviterFp = DeviceFingerprint(
                    model = inviterRow.getString("device_model") ?: "",
                    osVersion = inviterRow.getString("device_os") ?: "",
                    kernelVersion = inviterRow.getString("device_kernel") ?: ""
                )
                if (deviceFingerprint.isSuspiciousDuplicateOf(inviterFp)) {
                    throw IllegalStateException("Реферальная привязка отклонена: обнаружено совпадение параметров устройства с пригласившим")
                }

                val upd = client.execute(
                    """
                    UPDATE $TBL_USERS
                    SET referred_by_uid = $1,
                        referred_at = CURRENT_TIMESTAMP,
                        device_model = COALESCE(NULLIF($2, ''), device_model),
                        device_custom_name = COALESCE(NULLIF($3, ''), device_custom_name),
                        device_os = COALESCE(NULLIF($4, ''), device_os),
                        device_shell = COALESCE(NULLIF($5, ''), device_shell),
                        device_kernel = COALESCE(NULLIF($6, ''), device_kernel)
                    WHERE rec_uid = $7 AND referred_by_uid IS NULL
                    RETURNING $USER_SELECT_COLS;
                    """.trimIndent(),
                    listOf(
                        inviterId,
                        deviceFingerprint.model.take(150),
                        deviceFingerprint.customName.take(150),
                        deviceFingerprint.osVersion.take(110),
                        deviceFingerprint.shellVersion.take(110),
                        deviceFingerprint.kernelVersion.take(190),
                        newUserId
                    )
                )
                val row = upd.rows.firstOrNull() ?: throw IllegalStateException("Не удалось привязать реферальный код")
                val user = mapRowToUser(row)
                cacheUserInMemory(user)
                user
            }
            Result.success(updatedUser)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Ошибка активации кода: $err", t))
        }
    }

    suspend fun processAndGetReferralSummary(inviterId: Int): Result<ReferralSummary> = withContext(Dispatchers.IO) {
        if (inviterId <= 0) return@withContext Result.failure(IllegalStateException("Не авторизован"))
        val todayStr = TimeUtils.todayMskDate()
        try {
            val summary = withConnection { client ->
                val selfRes = client.execute(
                    """
                    SELECT u.referral_code, COALESCE(inv.entry_tag, '') AS inv_login
                    FROM $TBL_USERS u
                    LEFT JOIN $TBL_USERS inv ON inv.rec_uid = u.referred_by_uid
                    WHERE u.rec_uid = $1;
                    """.trimIndent(),
                    listOf(inviterId)
                )
                val selfRow = selfRes.rows.firstOrNull()
                var myCode = selfRow?.getString("referral_code").orEmpty()
                if (myCode.length != 7) {
                    myCode = ensureUserHasReferralCode(client, inviterId, myCode)
                }
                val referredByLogin = selfRow?.getString("inv_login") ?: ""

                val refsRes = client.execute(
                    """
                    SELECT rec_uid, entry_tag, title_first, title_last,
                           COALESCE(avatar_b64, '') AS avatar_b64,
                           COALESCE(avatar_accent, 'cyan') AS avatar_accent,
                           COALESCE(streak_days, 0) AS streak_days,
                           COALESCE(last_streak_date, '') AS last_streak_date,
                           COALESCE(referred_at::TEXT, '') AS referred_at,
                           COALESCE(referral_4d_prem_paid, FALSE) AS referral_4d_prem_paid,
                           COALESCE(referral_earned_coins, 0) AS referral_earned_coins,
                           GREATEST(0, COALESCE(EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - referred_at))::BIGINT, 0)) AS elapsed_sec
                    FROM $TBL_USERS
                    WHERE referred_by_uid = $1
                    ORDER BY referred_at DESC, rec_uid DESC;
                    """.trimIndent(),
                    listOf(inviterId)
                )

                val fiveDaySeconds = StreakAndReferralEconomics.REFERRAL_FIVE_DAY_WAIT_DAYS * 86_400L
                val entries = mutableListOf<ReferralEntry>()

                for (r in refsRes.rows) {
                    val refUid = r.getInt("rec_uid", 0)
                    val refLogin = r.getString("entry_tag") ?: ""
                    val fullName = "${r.getString("title_first") ?: ""} ${r.getString("title_last") ?: ""}".trim()
                        .ifBlank { refLogin }
                    val refStreak = r.getInt("streak_days", 0)
                    val refLastStreakDate = r.getString("last_streak_date") ?: ""
                    val elapsedSec = r.getLongOrNull("elapsed_sec") ?: 0L
                    val fiveDaysPassed = elapsedSec >= fiveDaySeconds
                    var prem4dPaid = r.getBoolean("referral_4d_prem_paid", false)
                    var earnedCoins = r.getInt("referral_earned_coins", 0)

                    // Only active streaks (today or yesterday) earn daily rate
                    val streakStillAlive = TimeUtils.isDateTodayOrYesterdayMsk(refLastStreakDate)
                    val effectiveRefStreak = if (streakStillAlive) refStreak else 0
                    val dailyRate = StreakAndReferralEconomics.inviterDailyCoinsForReferral(
                        referralStreakDays = effectiveRefStreak,
                        fiveDaysElapsed = fiveDaysPassed
                    )

                    if (fiveDaysPassed) {
                        // 1) One-time +4 days Premium after 5 days
                        if (!prem4dPaid) {
                            val claim4d = client.execute(
                                """
                                UPDATE $TBL_USERS
                                SET referral_4d_prem_paid = TRUE
                                WHERE rec_uid = $1 AND COALESCE(referral_4d_prem_paid, FALSE) = FALSE
                                RETURNING rec_uid;
                                """.trimIndent(),
                                listOf(refUid)
                            )
                            if (claim4d.rows.isNotEmpty()) {
                                prem4dPaid = true
                                client.execute(
                                    """
                                    INSERT INTO $TBL_REFERRAL_LEDGER (inviter_uid, referral_uid, reward_type, prem_days_delta, note_txt)
                                    VALUES ($1, $2, 'FIVE_DAY_4D_PREM', $3, $4);
                                    """.trimIndent(),
                                    listOf(inviterId, refUid, StreakAndReferralEconomics.REFERRAL_FIVE_DAY_PREMIUM_DAYS, "5 дней с рефералом $refLogin")
                                )
                                grantTimedPremiumDaysInternal(
                                    client = client,
                                    userId = inviterId,
                                    days = StreakAndReferralEconomics.REFERRAL_FIVE_DAY_PREMIUM_DAYS,
                                    noticeTitle = "+4 дня Premium за реферала",
                                    noticeMessage = "Прошло 5 дней с момента приглашения $fullName — вам начислено +4 дня статуса Premium!",
                                    issuerName = "Реферальная программа"
                                )
                            }
                        }

                        // 2) Daily streak coins (paid once per MSK day when referral hits today's activity)
                        if (refLastStreakDate == todayStr && dailyRate > 0) {
                            val ledgerIns = client.execute(
                                """
                                INSERT INTO $TBL_REFERRAL_LEDGER (inviter_uid, referral_uid, reward_type, coins_delta, payout_date, note_txt)
                                VALUES ($1, $2, 'DAILY_STREAK', $3, $4, $5)
                                ON CONFLICT DO NOTHING
                                RETURNING ledger_uid;
                                """.trimIndent(),
                                listOf(inviterId, refUid, dailyRate, todayStr, "Огонёк $effectiveRefStreak дн.")
                            )
                            if (ledgerIns.rows.isNotEmpty()) {
                                client.execute(
                                    "UPDATE $TBL_USERS SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
                                    listOf(dailyRate, inviterId)
                                )
                                client.execute(
                                    "UPDATE $TBL_USERS SET referral_earned_coins = COALESCE(referral_earned_coins, 0) + $1 WHERE rec_uid = $2;",
                                    listOf(dailyRate, refUid)
                                )
                                earnedCoins += dailyRate
                            }
                        }
                    }

                    entries.add(
                        ReferralEntry(
                            userId = refUid,
                            login = refLogin,
                            fullName = fullName,
                            avatarBase64 = r.getString("avatar_b64") ?: "",
                            avatarAccent = (r.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
                            streakDays = effectiveRefStreak,
                            lastStreakDate = refLastStreakDate,
                            referredAt = r.getString("referred_at") ?: "",
                            earnedFromUserCoins = earnedCoins,
                            isFiveDaysPassed = fiveDaysPassed,
                            dailyStreakRateCoins = dailyRate,
                            fourDayPremiumGranted = prem4dPaid
                        )
                    )
                }

                ReferralSummary(
                    myReferralCode = myCode,
                    referredByLogin = referredByLogin,
                    referrals = entries,
                    totalDailyCoinsFromReferrals = entries.sumOf { it.dailyStreakRateCoins },
                    totalAllTimeEarnedCoins = entries.sumOf { it.earnedFromUserCoins }
                )
            }
            Result.success(summary)
        } catch (t: Throwable) {
            val err = recordConnectionError(t)
            Result.failure(Exception("Не удалось загрузить рефералов: $err", t))
        }
    }

    private fun autoExpireTempStatesIfNeeded(client: PgWireClient, user: User): User {
        var result = user
        val banUntil = result.banUntilEpochMs
        if (result.isBanned && banUntil != null && System.currentTimeMillis() >= banUntil) {
            try {
                client.execute(
                    "UPDATE $TBL_USERS SET ban_flag = FALSE, ban_reason = '', ban_until_ms = NULL WHERE rec_uid = $1;",
                    listOf(result.id)
                )
            } catch (_: Throwable) {
            }
            result = result.copy(isBanned = false, banReason = "", banUntilEpochMs = null)
        }
        val premUntil = result.premiumUntilEpochMs
        if ((result.isPremium || result.subscriptionTier != SubscriptionTier.NONE) && premUntil != null && System.currentTimeMillis() >= premUntil) {
            try {
                client.execute(
                    "UPDATE $TBL_USERS SET vip_flag = FALSE, subscription_tier = 'NONE', premium_until_ms = NULL WHERE rec_uid = $1;",
                    listOf(result.id)
                )
            } catch (_: Throwable) {
            }
            result = result.copy(isPremium = false, subscriptionTier = SubscriptionTier.NONE, premiumUntilEpochMs = null)
        }
        return result
    }

    private fun mapRowToUser(row: PgRow): User {
        val rawVip = row.getBoolean("vip_flag")
        val rawTier = SubscriptionTier.fromString(
            row.getString("subscription_tier"),
            fallbackIsPremium = rawVip
        )
        return User(
            id = row.getInt("rec_uid"),
            login = row.getString("entry_tag") ?: "",
            firstName = row.getString("title_first") ?: "",
            lastName = row.getString("title_last") ?: "",
            schoolClass = row.getString("cohort_code") ?: "",
            role = UserRole.fromString(row.getString("rank_badge") ?: "STUDENT"),
            isPremium = rawVip || rawTier != SubscriptionTier.NONE,
            subscriptionTier = rawTier,
            premiumUntilEpochMs = row.getLongOrNull("premium_until_ms"),
            premiumCoins = row.getInt("vault_tokens"),
            aiTokensUsed = row.getLongOrNull("ai_tokens_used") ?: 0L,
            aiTokensBonus = row.getLongOrNull("ai_tokens_bonus") ?: 0L,
            aiTokensPeriod = row.getString("ai_tokens_period") ?: "",
            aiPhotosToday = row.getInt("ai_photos_today", 0),
            aiPhotosDate = row.getString("ai_photos_date") ?: "",
            lastDailyRewardDate = row.getString("last_bonus_day") ?: "",
            createdAt = row.getString("joined_stamp") ?: "",
            bio = row.getString("profile_bio") ?: "",
            avatarAccent = (row.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
            nickColor1 = row.getString("nick_color_1") ?: "",
            nickColor2 = row.getString("nick_color_2") ?: "",
            securityCode = (row.getString("guard_code") ?: "").trim().uppercase(),
            isBanned = row.getBoolean("ban_flag", false),
            banReason = row.getString("ban_reason") ?: "",
            banUntilEpochMs = row.getLongOrNull("ban_until_ms"),
            warningCount = row.getInt("warn_cnt", 0),
            permissionsJson = row.getString("perms_json") ?: "",
            lastSeenAt = row.getString("last_seen_at") ?: "",
            isOnlineNow = row.getBoolean("is_online_now", false),
            chatUsername = row.getString("chat_username") ?: "",
            avatarBase64 = row.getString("avatar_b64") ?: "",
            hideRolePrefix = row.getBoolean("hide_role_prefix", false),
            streakDays = row.getInt("streak_days", 0),
            lastStreakDate = row.getString("last_streak_date") ?: "",
            todayActiveSeconds = row.getInt("today_active_sec", 0),
            todayActiveDate = row.getString("today_active_date") ?: "",
            unlockedMilestones = StreakAndReferralEconomics.parseMilestonesJson(
                row.getString("streak_milestones_json")
            ),
            lastStreakCoinDate = row.getString("last_streak_coin_date") ?: "",
            referralCode = (row.getString("referral_code") ?: "").trim(),
            referredByUserId = row.getIntOrNull("referred_by_uid"),
            referredAt = row.getString("referred_at") ?: "",
            referral4dPremiumPaid = row.getBoolean("referral_4d_prem_paid", false),
            referralEarnedCoins = row.getInt("referral_earned_coins", 0),
            deviceModel = row.getString("device_model") ?: "",
            deviceCustomName = row.getString("device_custom_name") ?: "",
            deviceOs = row.getString("device_os") ?: "",
            deviceShell = row.getString("device_shell") ?: "",
            lastWifiSsid = row.getString("last_wifi_ssid") ?: "",
            wifiHistoryJson = row.getString("wifi_history_json") ?: "[]",
            privacyMessages = (row.getString("privacy_messages") ?: "EVERYONE").ifBlank { "EVERYONE" },
            privacyOnline = (row.getString("privacy_online") ?: "EVERYONE").ifBlank { "EVERYONE" },
            activeBackgroundId = row.getInt("active_bg_id", 0),
            bgCropsJson = row.getString("bg_crops_json") ?: "",
            tgUserId = row.getLongOrNull("tg_user_id") ?: 0L,
            notifySupportApp = row.getBoolean("notify_support_app", true),
            notifyChatsApp = row.getBoolean("notify_chats_app", true),
            notifySupportTg = row.getBoolean("notify_support_tg", true),
            notifyChatsTg = row.getBoolean("notify_chats_tg", true)
        )
    }

    internal fun hashWebPortalPasswordPbkdf2(password: String): String {
        val salt = ByteArray(16)
        java.security.SecureRandom().nextBytes(salt)
        val spec = javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val dk = factory.generateSecret(spec).encoded
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val dkHex = dk.joinToString("") { "%02x".format(it) }
        return "pbkdf2_sha256\$$saltHex\$$dkHex"
    }

    private fun ensureBotWebAdminTablesInternal(client: PgWireClient) {
        client.execute(
            """
            CREATE TABLE IF NOT EXISTS $TBL_BOT_WEB_ADMINS (
                admin_uid SERIAL PRIMARY KEY,
                username VARCHAR(80) UNIQUE NOT NULL,
                password_hash VARCHAR(255) NOT NULL,
                role VARCHAR(24) NOT NULL DEFAULT 'USER',
                permissions_json TEXT NOT NULL DEFAULT '[]',
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                last_login_at TIMESTAMP NULL
            );
            CREATE TABLE IF NOT EXISTS $TBL_BOT_WEB_SESSIONS (
                token VARCHAR(96) PRIMARY KEY,
                admin_uid INT NOT NULL,
                expires_at TIMESTAMP NOT NULL,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
            """.trimIndent()
        )
        val colsRes = client.execute(
            """
            SELECT column_name
            FROM information_schema.columns
            WHERE table_schema = current_schema()
              AND table_name = '$TBL_BOT_WEB_ADMINS';
            """.trimIndent()
        )
        val cols = colsRes.rows
            .mapNotNull { it.getString("column_name")?.lowercase() }
            .toSet()
        if ("admin_uid" !in cols) {
            when {
                "id" in cols -> client.execute("ALTER TABLE $TBL_BOT_WEB_ADMINS RENAME COLUMN id TO admin_uid;")
                "uid" in cols -> client.execute("ALTER TABLE $TBL_BOT_WEB_ADMINS RENAME COLUMN uid TO admin_uid;")
                else -> client.execute("ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN admin_uid SERIAL;")
            }
        }
        client.execute(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS idx_banka_bot_web_admins_uid ON $TBL_BOT_WEB_ADMINS (admin_uid);
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS username VARCHAR(80) NOT NULL DEFAULT '';
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255) NOT NULL DEFAULT '';
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS role VARCHAR(24) NOT NULL DEFAULT 'USER';
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS permissions_json TEXT NOT NULL DEFAULT '[]';
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
            ALTER TABLE $TBL_BOT_WEB_ADMINS ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP NULL;
            ALTER TABLE $TBL_BOT_WEB_SESSIONS ADD COLUMN IF NOT EXISTS token VARCHAR(96);
            ALTER TABLE $TBL_BOT_WEB_SESSIONS ADD COLUMN IF NOT EXISTS admin_uid INT NOT NULL DEFAULT 0;
            ALTER TABLE $TBL_BOT_WEB_SESSIONS ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
            ALTER TABLE $TBL_BOT_WEB_SESSIONS ADD COLUMN IF NOT EXISTS created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
            """.trimIndent()
        )
    }

    suspend fun getBotWebSuperAdminUsername(): String? = withContext(Dispatchers.IO) {
        try {
            withConnection { client ->
                ensureBotWebAdminTablesInternal(client)
                val res = client.execute(
                    "SELECT username FROM $TBL_BOT_WEB_ADMINS WHERE role = 'SUPER_ADMIN' ORDER BY admin_uid ASC LIMIT 1;"
                )
                res.rows.firstOrNull()?.getString("username")?.trim()?.takeIf { it.isNotEmpty() }
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun upsertBotWebSuperAdminCredentials(
        newUsername: String,
        newPassword: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUser = newUsername.trim()
        if (cleanUser.length < 3 || cleanUser.length > 50 || cleanUser.any { it.isWhitespace() }) {
            return@withContext Result.failure(IllegalArgumentException("Логин должен быть от 3 до 50 символов без пробелов"))
        }
        if (newPassword.length < 4 || newPassword.length > 100) {
            return@withContext Result.failure(IllegalArgumentException("Пароль должен быть от 4 до 100 символов"))
        }
        try {
            val passwordHash = hashWebPortalPasswordPbkdf2(newPassword)
            val savedUser = withConnection { client ->
                ensureBotWebAdminTablesInternal(client)
                val superRes = client.execute(
                    "SELECT admin_uid FROM $TBL_BOT_WEB_ADMINS WHERE role = 'SUPER_ADMIN' ORDER BY admin_uid ASC LIMIT 1;"
                )
                val existingSuperUid = superRes.rows.firstOrNull()?.getInt("admin_uid", 0) ?: 0
                val conflictRes = client.execute(
                    "SELECT admin_uid FROM $TBL_BOT_WEB_ADMINS WHERE LOWER(username) = LOWER($1) LIMIT 1;",
                    listOf(cleanUser)
                )
                val conflictUid = conflictRes.rows.firstOrNull()?.getInt("admin_uid", 0) ?: 0
                if (conflictUid > 0 && conflictUid != existingSuperUid) {
                    throw IllegalStateException("Этот логин уже занят другим пользователем веб-панели")
                }

                if (existingSuperUid > 0) {
                    client.execute(
                        """
                        UPDATE $TBL_BOT_WEB_ADMINS
                        SET username = $1,
                            password_hash = $2,
                            role = 'SUPER_ADMIN',
                            permissions_json = $3
                        WHERE admin_uid = $4;
                        """.trimIndent(),
                        listOf(cleanUser, passwordHash, ALL_BOT_WEB_PERMS_JSON, existingSuperUid)
                    )
                    client.execute(
                        "DELETE FROM $TBL_BOT_WEB_SESSIONS WHERE admin_uid = $1;",
                        listOf(existingSuperUid)
                    )
                } else {
                    client.execute(
                        """
                        INSERT INTO $TBL_BOT_WEB_ADMINS (username, password_hash, role, permissions_json)
                        VALUES ($1, $2, 'SUPER_ADMIN', $3);
                        """.trimIndent(),
                        listOf(cleanUser, passwordHash, ALL_BOT_WEB_PERMS_JSON)
                    )
                }
                cleanUser
            }
            Result.success(savedUser)
        } catch (t: Throwable) {
            val err = if (t is IllegalStateException) (t.message ?: "Ошибка") else recordConnectionError(t)
            Result.failure(Exception("Не удалось обновить супер-админа: $err", t))
        }
    }
}
