package com.example.data.model

import android.util.Base64
import org.json.JSONArray
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object TonConstants {
    const val ADMIN_WALLET_ADDRESS = "UQAHJCUpqxg3b34QAGBuVLWA2UR9sc7FmJxkr_ueGuP7Hqzi"
    const val SANDBOX_WALLET_ADDRESS = "0:53414e44424f5800000000000000000000000000000000000000000000000001"
    const val SANDBOX_DEFAULT_SENDER = "0:746573745f73656e646572000000000000000000000000000000000000000002"
    const val GRAM_DECIMALS = 9
    const val NANO_PER_GRAM = 1_000_000_000L

    const val COINS_PRICE_10D = 100
    const val COINS_PRICE_30D = 190
    const val DEFAULT_30D_RUB = 199.0
    const val DEFAULT_10D_RUB = 89.0
    const val DEFAULT_GRAM_RUB_RATE = 350.0
    const val DEFAULT_COINS_PER_RUB = 1.5
    const val ORDER_KIND_PREMIUM = "PREMIUM"
    const val ORDER_KIND_COINS = "COINS"
    const val ORDER_KIND_BACKGROUND = "BACKGROUND"
    const val MIN_TEST_RUB = 0.000001
    const val MIN_TEST_GRAM = 0.000000001

    const val PAYER_GIFT_BONUS_COINS = 15
    const val REQUEST_ITEM_PREMIUM_10 = "PREMIUM_10"
    const val REQUEST_ITEM_PREMIUM_30 = "PREMIUM_30"
    const val REQUEST_ITEM_COINS = "COINS"
}

object StarsConstants {
    const val RUB_PER_STAR = 1.3
    const val DEFAULT_10D_STARS = 50
    const val DEFAULT_30D_STARS = 100
    const val DEFAULT_COINS_PER_STAR = 5.0

    const val ITEM_PREMIUM_10 = "PREMIUM_10"
    const val ITEM_PREMIUM_30 = "PREMIUM_30"
    const val ITEM_PLUS_1M = "PLUS_1M"
    const val ITEM_PLUS_3M = "PLUS_3M"
    const val ITEM_PLUS_6M = "PLUS_6M"
    const val ITEM_ULTRA_1M = "ULTRA_1M"
    const val ITEM_ULTRA_3M = "ULTRA_3M"
    const val ITEM_ULTRA_6M = "ULTRA_6M"
    const val ITEM_COINS = "COINS"
    const val ITEM_BACKGROUND = "BACKGROUND"

    fun starsFromRubCeil(rub: Double): Int {
        if (!rub.isFinite() || rub <= 0.0) return 0
        return kotlin.math.ceil(rub / RUB_PER_STAR).toInt().coerceAtLeast(1)
    }

    fun buildBotDeepLink(botUsername: String, payCode: String = ""): String {
        val cleanUser = botUsername.trim().removePrefix("@").trim()
        if (cleanUser.isBlank()) return ""
        val cleanCode = payCode.trim().uppercase()
        return if (cleanCode.isNotBlank()) {
            "https://t.me/$cleanUser?start=pay_$cleanCode"
        } else {
            "https://t.me/$cleanUser"
        }
    }

    fun coinsFromStars(stars: Int, coinsPerStar: Double = DEFAULT_COINS_PER_STAR): Int {
        if (stars <= 0) return 0
        val rate = if (coinsPerStar.isFinite() && coinsPerStar > 0.0) coinsPerStar else DEFAULT_COINS_PER_STAR
        return (stars.toDouble() * rate).roundToInt().coerceAtLeast(1)
    }

    fun starsFromCoins(coins: Int, coinsPerStar: Double = DEFAULT_COINS_PER_STAR): Int {
        if (coins <= 0) return 1
        val rate = if (coinsPerStar.isFinite() && coinsPerStar > 0.0) coinsPerStar else DEFAULT_COINS_PER_STAR
        return kotlin.math.ceil(coins.toDouble() / rate).toInt().coerceAtLeast(1)
    }

    fun subscriptionItemKind(tier: SubscriptionTier, months: Int): String {
        val prefix = if (tier == SubscriptionTier.PLUS) "PLUS" else "ULTRA"
        val m = when (months) {
            3 -> "3M"
            6 -> "6M"
            else -> "1M"
        }
        return "${prefix}_$m"
    }

    fun parseTierFromKind(kind: String?): SubscriptionTier? {
        val upper = kind?.trim()?.uppercase().orEmpty()
        return when {
            upper.startsWith("PLUS") -> SubscriptionTier.PLUS
            upper.startsWith("ULTRA") || upper.startsWith("PREMIUM") -> SubscriptionTier.ULTRA
            else -> null
        }
    }
}

data class StarsOrder(
    val id: Int = 0,
    val payCode: String = "",
    val buyerUserId: Int = 0,
    val buyerLogin: String = "",
    val itemKind: String = StarsConstants.ITEM_PREMIUM_30,
    val planDays: Int = 0,
    val coinsAmount: Int = 0,
    val targetBackgroundId: Int = 0,
    val backgroundTitle: String = "",
    val starsAmount: Int = 0,
    val status: String = "PENDING",
    val telegramUserId: Long = 0L,
    val uiCelebrated: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val paidAtEpochMs: Long? = null
) {
    fun isPending(): Boolean = status.equals("PENDING", ignoreCase = true)
    fun isPaid(): Boolean = status.equals("PAID", ignoreCase = true)
    fun isBackgroundOrder(): Boolean = itemKind.equals(StarsConstants.ITEM_BACKGROUND, ignoreCase = true)

    fun displayItemSummary(): String = when {
        itemKind.equals(StarsConstants.ITEM_BACKGROUND, ignoreCase = true) ->
            "Фон «${backgroundTitle.ifBlank { "#$targetBackgroundId" }}»"
        itemKind.equals(StarsConstants.ITEM_COINS, ignoreCase = true) ->
            "$coinsAmount монет"
        StarsConstants.parseTierFromKind(itemKind) != null && planDays > 0 -> {
            val tierName = StarsConstants.parseTierFromKind(itemKind)?.displayName ?: "Ultra"
            "GDZai $tierName на $planDays дн."
        }
        planDays > 0 ->
            "Подписка на $planDays дн."
        else ->
            "Заказ Telegram Stars"
    }
}

/**
 * Normalizes any TON user-friendly (UQ.../EQ..., base64 or base64url) or raw ("0:<64 hex>")
 * address into canonical raw form `"<workchain>:<64 lowercase hex>"` so comparisons never fail
 * across bounceable vs non-bounceable formats.
 */
object TonAddressUtils {
    private val RAW_REGEX = Regex("^(-?\\d+):([0-9a-fA-F]{64})$")

    fun normalizeToRaw(address: String?): String {
        val clean = address?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        val rawMatch = RAW_REGEX.matchEntire(clean)
        if (rawMatch != null) {
            return "${rawMatch.groupValues[1]}:${rawMatch.groupValues[2].lowercase()}"
        }
        return try {
            val std = clean
                .replace('-', '+')
                .replace('_', '/')
            val padded = when (std.length % 4) {
                2 -> "$std=="
                3 -> "$std="
                else -> std
            }
            val bytes = Base64.decode(padded, Base64.DEFAULT)
            if (bytes.size != 36) return clean.lowercase()
            val workchain = bytes[1].toInt() // signed byte: 0 for basechain, -1 for masterchain
            val hex = bytes.slice(2 until 34).joinToString("") { b ->
                "%02x".format(b.toInt() and 0xFF)
            }
            "$workchain:$hex"
        } catch (_: Throwable) {
            clean.lowercase()
        }
    }

    fun isSameAddress(a: String?, b: String?): Boolean {
        val na = normalizeToRaw(a)
        val nb = normalizeToRaw(b)
        return na.isNotBlank() && na == nb
    }

    fun formatCompact(address: String?): String {
        val clean = address?.trim().orEmpty()
        if (clean.length <= 16) return clean
        return "${clean.take(6)}...${clean.takeLast(6)}"
    }
}

object PremiumPricingCalculator {
    fun gramFromRub(rub: Double, gramRubRate: Double): Double {
        val safeRate = if (gramRubRate > 0.00000001) gramRubRate else TonConstants.DEFAULT_GRAM_RUB_RATE
        return (rub.coerceAtLeast(0.0) / safeRate)
    }

    fun rubFromGram(gram: Double, gramRubRate: Double): Double {
        val safeRate = if (gramRubRate > 0.00000001) gramRubRate else TonConstants.DEFAULT_GRAM_RUB_RATE
        return (gram.coerceAtLeast(0.0) * safeRate)
    }

    fun applyDiscount(baseValue: Double, discountPercent: Int): Double {
        val safePct = discountPercent.coerceIn(0, 99)
        return (baseValue.coerceAtLeast(0.0) * (100 - safePct) / 100.0)
    }

    fun gramToNano(gram: Double): Long {
        if (gram <= 0.0 || !gram.isFinite()) return 0L
        return (gram * TonConstants.NANO_PER_GRAM).roundToLong().coerceAtLeast(1L)
    }

    fun nanoToGram(nano: Long): Double {
        return nano.toDouble() / TonConstants.NANO_PER_GRAM.toDouble()
    }

    fun formatExactNanoAsGram(nano: Long): String {
        if (nano <= 0L) return "0"
        return java.math.BigDecimal.valueOf(nano)
            .movePointLeft(TonConstants.GRAM_DECIMALS)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun formatGram(gram: Double): String {
        if (!gram.isFinite() || gram <= 0.0) return "0"
        val scale = if (gram >= 1.0) 4 else 9
        return java.math.BigDecimal.valueOf(gram)
            .setScale(scale, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun coinsFromRub(
        rub: Double,
        coinsPerRub: Double = TonConstants.DEFAULT_COINS_PER_RUB
    ): Int {
        if (!rub.isFinite() || rub <= 0.0) return 0
        val safeRate = if (coinsPerRub.isFinite() && coinsPerRub > 0.0) coinsPerRub else TonConstants.DEFAULT_COINS_PER_RUB
        return java.math.BigDecimal.valueOf(rub)
            .multiply(java.math.BigDecimal.valueOf(safeRate))
            .setScale(0, java.math.RoundingMode.HALF_UP)
            .toInt()
            .coerceAtLeast(1)
    }

    fun rubFromCoins(
        coins: Int,
        coinsPerRub: Double = TonConstants.DEFAULT_COINS_PER_RUB
    ): Double {
        if (coins <= 0) return 0.0
        val safeRate = if (coinsPerRub.isFinite() && coinsPerRub > 0.0) coinsPerRub else TonConstants.DEFAULT_COINS_PER_RUB
        return (coins.toDouble() / safeRate).coerceAtLeast(TonConstants.MIN_TEST_RUB)
    }

    fun formatRub(rub: Double): String {
        if (!rub.isFinite() || rub <= 0.0) return "0"
        val scale = if (rub >= 1.0) 2 else 8
        return java.math.BigDecimal.valueOf(rub)
            .setScale(scale, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }
}

data class CryptoOrder(
    val id: Int = 0,
    val buyerUserId: Int = 0,
    val beneficiaryUserId: Int = 0,
    val paymentRequestId: Int = 0,
    val planDays: Int = 30,
    val planTier: String = "ULTRA",
    val orderKind: String = TonConstants.ORDER_KIND_PREMIUM,
    val coinsAmount: Int = 0,
    val targetBackgroundId: Int = 0,
    val walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
    val amountGramNano: Long = 0L,
    val expectedRub: Double = 0.0,
    val discountPercent: Int = 0,
    val memoTag: String = "",
    val status: String = "PENDING",
    val txHash: String = "",
    val senderAddress: String = "",
    val expectedSenderAddress: String = "",
    val userTxHash: String = "",
    val isSandbox: Boolean = false,
    val createdAt: String = "",
    val createdAtEpochMs: Long = 0L,
    val expiresAtEpochMs: Long = 0L,
    val confirmedAt: String = ""
) {
    val amountGram: Double
        get() = PremiumPricingCalculator.nanoToGram(amountGramNano)

    val exactAmountText: String
        get() = PremiumPricingCalculator.formatExactNanoAsGram(amountGramNano)

    val resolvedBeneficiaryUserId: Int
        get() = if (beneficiaryUserId > 0) beneficiaryUserId else buyerUserId

    fun resolvedSubscriptionTier(): SubscriptionTier =
        SubscriptionTier.fromString(planTier, fallbackIsPremium = true)

    fun isCoinsOrder(): Boolean =
        orderKind.equals(TonConstants.ORDER_KIND_COINS, ignoreCase = true) || coinsAmount > 0

    fun isBackgroundOrder(): Boolean =
        orderKind.equals(TonConstants.ORDER_KIND_BACKGROUND, ignoreCase = true) || targetBackgroundId > 0

    fun isPaid(): Boolean =
        status.equals("PAID", ignoreCase = true) || status.equals("CONFIRMED", ignoreCase = true)
}

data class ChatPaymentRequest(
    val id: Int = 0,
    val roomId: Int = 0,
    val messageId: Int = 0,
    val requesterUserId: Int = 0,
    val requesterLogin: String = "",
    val requesterName: String = "",
    val itemKind: String = TonConstants.REQUEST_ITEM_PREMIUM_30,
    val planDays: Int = 30,
    val coinsAmount: Int = 0,
    val coinCost: Int = TonConstants.COINS_PRICE_30D,
    val expectedRub: Double = TonConstants.DEFAULT_30D_RUB,
    val status: String = "PENDING",
    val paidByUserId: Int = 0,
    val paidByLogin: String = "",
    val paidByName: String = "",
    val paidAt: String = "",
    val recipientNotified: Boolean = false,
    val createdAt: String = ""
) {
    val isPaid: Boolean
        get() = status.equals("PAID", ignoreCase = true)

    val isCoinsRequest: Boolean
        get() = itemKind.equals(TonConstants.REQUEST_ITEM_COINS, ignoreCase = true)

    fun itemTitle(): String = when {
        isCoinsRequest -> "$coinsAmount монет"
        planDays == 10 -> "Premium на 10 дней"
        else -> "Premium на 30 дней"
    }

    fun resolvedCoinCost(settings: SystemSettings? = null): Int = when {
        isPaid && coinCost > 0 -> coinCost
        isCoinsRequest -> coinsAmount.coerceAtLeast(1)
        planDays == 10 -> TonConstants.COINS_PRICE_10D
        planDays == 30 -> TonConstants.COINS_PRICE_30D
        coinCost > 0 -> coinCost
        else -> TonConstants.COINS_PRICE_30D
    }

    fun resolvedRub(settings: SystemSettings): Double = when {
        isPaid && expectedRub > 0.0 -> expectedRub
        isCoinsRequest -> {
            val rate = if (settings.coinsPerRub > 0.0) settings.coinsPerRub else TonConstants.DEFAULT_COINS_PER_RUB
            PremiumPricingCalculator.rubFromCoins(coinsAmount.coerceAtLeast(1), rate)
        }
        planDays == 10 -> settings.effective10dRub()
        else -> settings.effective30dRub()
    }

    fun resolvedGram(settings: SystemSettings): Double = when {
        isPaid && expectedRub > 0.0 -> PremiumPricingCalculator.gramFromRub(expectedRub, settings.gramRubRate)
        isCoinsRequest -> PremiumPricingCalculator.gramFromRub(resolvedRub(settings), settings.gramRubRate)
        planDays == 10 -> settings.effective10dGram()
        else -> settings.effective30dGram()
    }
}

data class SandboxDepositReceipt(
    val eventId: String,
    val walletAddress: String,
    val amountNano: Long,
    val newWalletBalanceGram: Double,
    val comment: String,
    val isConfirmedOk: Boolean,
    val rawEventJson: String
)

data class TonTransactionItem(
    val txHash: String = "",
    val senderAddress: String = "",
    val recipientAddress: String = "",
    val jettonMaster: String = "",
    val jettonSymbol: String = "GRAM",
    val amountNano: Long = 0L,
    val timestampSec: Long = 0L,
    val comment: String = "",
    val isConfirmedOk: Boolean = true,
    val isIncoming: Boolean = true
) {
    val amountGram: Double
        get() = PremiumPricingCalculator.nanoToGram(amountNano)
}

data class TonWalletOverview(
    val walletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
    val tonBalance: Double = 0.0,
    val gramBalance: Double = 0.0,
    val gramRubRate: Double = TonConstants.DEFAULT_GRAM_RUB_RATE,
    val recentTransactions: List<TonTransactionItem> = emptyList(),
    val statusError: String? = null
)

data class DeviceFingerprint(
    val model: String = "",
    val osVersion: String = "",
    val kernelVersion: String = "",
    val customName: String = "",
    val shellVersion: String = ""
) {
    fun countMatchingAttributes(other: DeviceFingerprint): Int {
        var matches = 0
        if (norm(model).isNotEmpty() && norm(model) == norm(other.model)) matches++
        if (norm(osVersion).isNotEmpty() && norm(osVersion) == norm(other.osVersion)) matches++
        if (norm(kernelVersion).isNotEmpty() && norm(kernelVersion) == norm(other.kernelVersion)) matches++
        return matches
    }

    fun isSuspiciousDuplicateOf(other: DeviceFingerprint): Boolean {
        return countMatchingAttributes(other) >= 2
    }

    private fun norm(raw: String): String = raw.trim().lowercase().replace(Regex("\\s+"), " ")
}

data class ReferralEntry(
    val userId: Int = 0,
    val login: String = "",
    val fullName: String = "",
    val avatarBase64: String = "",
    val avatarAccent: String = "cyan",
    val streakDays: Int = 0,
    val lastStreakDate: String = "",
    val referredAt: String = "",
    val referredAtEpochMs: Long = 0L,
    val earnedFromUserCoins: Int = 0,
    val isFiveDaysPassed: Boolean = false,
    val dailyStreakRateCoins: Int = 0,
    val fourDayPremiumGranted: Boolean = false
)

data class ReferralSummary(
    val myReferralCode: String = "",
    val referredByLogin: String = "",
    val referrals: List<ReferralEntry> = emptyList(),
    val totalDailyCoinsFromReferrals: Int = 0,
    val totalAllTimeEarnedCoins: Int = 0
)

object StreakAndReferralEconomics {
    const val REQUIRED_DAILY_ACTIVE_SECONDS = 180
    const val PREMIUM_DAILY_BONUS_COINS = 3
    const val REFERRAL_COMMISSION_PERCENT = 20
    const val REFERRAL_PREMIUM_BONUS_COINS = 30
    const val REFERRAL_FIVE_DAY_WAIT_DAYS = 5L
    const val REFERRAL_FIVE_DAY_PREMIUM_DAYS = 4

    fun dailyStreakCoinsForUser(streakDays: Int): Int = when {
        streakDays > 40 -> 2
        streakDays > 15 -> 1
        else -> 0
    }

    fun inviterDailyCoinsForReferral(referralStreakDays: Int, fiveDaysElapsed: Boolean): Int {
        if (!fiveDaysElapsed) return 0
        return when {
            referralStreakDays >= 30 -> 3
            referralStreakDays >= 10 -> 2
            referralStreakDays >= 3 -> 1
            else -> 0
        }
    }

    fun computeCommissionAndRemainder(
        spentCoins: Int,
        previousRemainderUnits: Int
    ): Pair<Int, Int> {
        if (spentCoins <= 0) return 0 to previousRemainderUnits.coerceIn(0, 99)
        val totalUnits = previousRemainderUnits.coerceAtLeast(0) + spentCoins * REFERRAL_COMMISSION_PERCENT
        val payout = totalUnits / 100
        val nextRemainder = totalUnits % 100
        return payout to nextRemainder
    }

    fun isMilestoneDay(streakDays: Int): Boolean {
        return streakDays > 0 && (streakDays % 10 == 0 || streakDays == 3 || streakDays == 67)
    }

    fun boundMilestones(days: Collection<Int>): List<Int> {
        if (days.isEmpty()) return emptyList()
        val specials = days.filter { it in setOf(3, 10, 20, 30, 67) }
        val recentTens = days.filter { it > 0 && it % 10 == 0 }.distinct().sorted().takeLast(25)
        return (specials + recentTens).distinct().sorted()
    }

    fun milestonesUpTo(streakDays: Int): List<Int> {
        if (streakDays <= 0) return emptyList()
        val specials = listOf(3, 10, 20, 30, 67).filter { it <= streakDays }
        val maxTen = (streakDays / 10) * 10
        val recentTens = if (maxTen >= 10) {
            val minTen = maxOf(10, maxTen - 240)
            buildList {
                var d = minTen
                while (d <= maxTen) {
                    add(d)
                    d += 10
                }
            }
        } else {
            emptyList()
        }
        return (specials + recentTens).distinct().sorted()
    }

    fun parseMilestonesJson(raw: String?): List<Int> {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(clean)
            val rawDays = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val v = arr.optInt(i, -1)
                    if (v > 0) add(v)
                }
            }
            boundMilestones(rawDays)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun toMilestonesJson(days: List<Int>): String {
        val arr = JSONArray()
        boundMilestones(days).forEach { arr.put(it) }
        return arr.toString()
    }
}

object NickColorPalette {
    val swatches: List<Pair<String, String>> = listOf(
        "" to "Обычный (Белый)",
        "#22D3EE" to "Неон голубой",
        "#FACC15" to "Золото",
        "#34D399" to "Изумруд",
        "#F472B6" to "Розовый",
        "#A78BFA" to "Фиолетовый",
        "#FB923C" to "Оранжевый",
        "#F87171" to "Алый",
        "#60A5FA" to "Небесный",
        "#A3E635" to "Лайм"
    )

    fun parseColorIntOrNull(hex: String?): Long? {
        val clean = hex?.trim().orEmpty()
        if (!clean.startsWith("#")) return null
        val body = clean.drop(1)
        return try {
            when (body.length) {
                6 -> ("FF$body").toLong(16)
                8 -> body.toLong(16)
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
