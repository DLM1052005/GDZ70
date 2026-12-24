package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class UserRole {
    ADMIN,
    MODERATOR,
    STUDENT;

    companion object {
        fun fromString(value: String): UserRole {
            return when (value.uppercase()) {
                "ADMIN" -> ADMIN
                "MODERATOR" -> MODERATOR
                else -> STUDENT
            }
        }
    }
}

enum class SubscriptionTier(val displayName: String, val rank: Int) {
    NONE("Обычный", 0),
    PLUS("Plus", 1),
    ULTRA("Ultra", 2);

    companion object {
        fun fromString(raw: String?, fallbackIsPremium: Boolean = false): SubscriptionTier {
            return when (raw?.trim()?.uppercase()) {
                "ULTRA", "PREMIUM" -> ULTRA
                "PLUS" -> PLUS
                "NONE", "FREE", "REGULAR", "" -> if (fallbackIsPremium) ULTRA else NONE
                else -> if (fallbackIsPremium) ULTRA else NONE
            }
        }
    }
}

enum class AiModelAccessTier(val displayName: String, val rank: Int) {
    ALL("Все", 0),
    PLUS("Plus и Ultra", 1),
    ULTRA("Только Ultra", 2);

    companion object {
        fun fromString(raw: String?): AiModelAccessTier {
            return when (raw?.trim()?.uppercase()) {
                "PLUS" -> PLUS
                "ULTRA", "PREMIUM" -> ULTRA
                else -> ALL
            }
        }
    }
}

data class AiModelConfig(
    val id: String,
    val customName: String,
    val enabled: Boolean = true,
    val hidden: Boolean = false,
    val minTier: AiModelAccessTier = AiModelAccessTier.ALL,
    val supportsText: Boolean = true,
    val supportsMedia: Boolean = false,
    val supportsVoice: Boolean = false
) {
    fun sliderLabel(): String {
        val trimmed = customName.trim()
        return trimmed
            .replace(Regex("^(?:GDZai|GDZgo|GDZ)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { trimmed.ifBlank { id } }
    }

    fun isAccessibleFor(tier: SubscriptionTier, bypassLocks: Boolean = false): Boolean {
        if (!enabled) return false
        if (bypassLocks) return true
        return tier.rank >= minTier.rank
    }

    fun highlightKey(): String = "model_$id"

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("customName", customName)
        put("enabled", enabled)
        put("hidden", hidden)
        put("minTier", minTier.name)
        put("supportsText", supportsText)
        put("supportsMedia", supportsMedia)
        put("supportsVoice", supportsVoice)
    }

    companion object {
        const val ID_NEMOTRON_35_SUPER_VL = "nvidia/nemotron-3.5-super-vl:free"
        const val ID_NEMOTRON_3_ULTRA = "nvidia/nemotron-3-ultra-550b-a55b:free"
        const val ID_NEMOTRON_35_LIGHTNING = "nvidia/nemotron-3.5-lightning:free"
        const val ID_NEMOTRON_3_NANO_OMNI = "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free"

        val DEFAULT_MODELS: List<AiModelConfig> = listOf(
            AiModelConfig(
                id = ID_NEMOTRON_35_SUPER_VL,
                customName = "GDZ 3.5 Ultra",
                enabled = true,
                hidden = false,
                minTier = AiModelAccessTier.ALL,
                supportsText = true,
                supportsMedia = true,
                supportsVoice = true
            ),
            AiModelConfig(
                id = ID_NEMOTRON_3_ULTRA,
                customName = "GDZ 3 Ultra",
                enabled = true,
                hidden = false,
                minTier = AiModelAccessTier.ALL,
                supportsText = true,
                supportsMedia = false,
                supportsVoice = false
            ),
            AiModelConfig(
                id = ID_NEMOTRON_35_LIGHTNING,
                customName = "GDZ 3.5 Lite",
                enabled = true,
                hidden = false,
                minTier = AiModelAccessTier.ALL,
                supportsText = true,
                supportsMedia = false,
                supportsVoice = false
            ),
            AiModelConfig(
                id = ID_NEMOTRON_3_NANO_OMNI,
                customName = "GDZ 3 Lite",
                enabled = true,
                hidden = false,
                minTier = AiModelAccessTier.ALL,
                supportsText = true,
                supportsMedia = true,
                supportsVoice = true
            )
        )

        fun parseList(rawJson: String?): List<AiModelConfig> {
            val clean = rawJson?.trim().orEmpty()
            if (clean.isBlank()) return DEFAULT_MODELS
            return try {
                val arr = JSONArray(clean)
                val byId = linkedMapOf<String, AiModelConfig>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    if (id.isBlank()) continue
                    val fallback = DEFAULT_MODELS.firstOrNull { it.id == id }
                    byId[id] = AiModelConfig(
                        id = id,
                        customName = obj.optString("customName", fallback?.customName ?: id)
                            .trim()
                            .ifBlank { fallback?.customName ?: id },
                        enabled = obj.optBoolean("enabled", fallback?.enabled ?: true),
                        hidden = obj.optBoolean("hidden", fallback?.hidden ?: false),
                        minTier = AiModelAccessTier.fromString(obj.optString("minTier", fallback?.minTier?.name ?: "ALL")),
                        supportsText = obj.optBoolean("supportsText", fallback?.supportsText ?: true),
                        supportsMedia = obj.optBoolean("supportsMedia", fallback?.supportsMedia ?: false),
                        supportsVoice = obj.optBoolean("supportsVoice", fallback?.supportsVoice ?: false)
                    )
                }
                DEFAULT_MODELS.map { def -> byId[def.id] ?: def }
            } catch (_: Throwable) {
                DEFAULT_MODELS
            }
        }

        fun toJson(models: List<AiModelConfig>): String {
            val arr = JSONArray()
            models.forEach { arr.put(it.toJsonObject()) }
            return arr.toString()
        }
    }
}

data class SubscriptionTierQuotaConfig(
    val monthlyRubPrice: Double = 0.0,
    val discount3mPercent: Int = 0,
    val discount6mPercent: Int = 0,
    val tokenLimit: Long = 50_000L,
    val unlimitedTokens: Boolean = false,
    val aiDisabledForTier: Boolean = false,
    val dailyPhotoLimit: Int = 10,
    val unlimitedPhotos: Boolean = false,
    val tokensPerCoin: Int = 500,
    val allowDetailedMode: Boolean = true,
    val allowBriefMode: Boolean = true
) {
    fun discountPercentForMonths(months: Int): Int = when (months) {
        3 -> discount3mPercent.coerceIn(0, 99)
        6 -> discount6mPercent.coerceIn(0, 99)
        else -> 0
    }

    fun priceRubForMonths(months: Int): Double {
        val safeMonths = months.coerceAtLeast(1)
        val base = monthlyRubPrice.coerceAtLeast(0.0) * safeMonths
        if (base <= 0.0) return 0.0
        val disc = discountPercentForMonths(safeMonths)
        return PremiumPricingCalculator.applyDiscount(base, disc)
    }

    fun effectiveMonthlyRubForMonths(months: Int): Double {
        val safeMonths = months.coerceAtLeast(1)
        return priceRubForMonths(safeMonths) / safeMonths.toDouble()
    }

    fun starsForMonths(months: Int): Int {
        val rub = priceRubForMonths(months)
        return StarsConstants.starsFromRubCeil(rub)
    }

    fun gramForMonths(months: Int, gramRubRate: Double): Double {
        val rub = priceRubForMonths(months)
        return PremiumPricingCalculator.gramFromRub(rub, gramRubRate)
    }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("monthlyRubPrice", monthlyRubPrice.coerceAtLeast(0.0))
        put("discount3mPercent", discount3mPercent.coerceIn(0, 99))
        put("discount6mPercent", discount6mPercent.coerceIn(0, 99))
        put("tokenLimit", tokenLimit.coerceAtLeast(0L))
        put("unlimitedTokens", unlimitedTokens)
        put("aiDisabledForTier", aiDisabledForTier)
        put("dailyPhotoLimit", dailyPhotoLimit.coerceAtLeast(0))
        put("unlimitedPhotos", unlimitedPhotos)
        put("tokensPerCoin", tokensPerCoin.coerceAtLeast(0))
        put("allowDetailedMode", allowDetailedMode)
        put("allowBriefMode", allowBriefMode)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject?, fallback: SubscriptionTierQuotaConfig): SubscriptionTierQuotaConfig {
            if (obj == null) return fallback
            return SubscriptionTierQuotaConfig(
                monthlyRubPrice = obj.optDouble("monthlyRubPrice", fallback.monthlyRubPrice).coerceAtLeast(0.0),
                discount3mPercent = obj.optInt("discount3mPercent", fallback.discount3mPercent).coerceIn(0, 99),
                discount6mPercent = obj.optInt("discount6mPercent", fallback.discount6mPercent).coerceIn(0, 99),
                tokenLimit = obj.optLong("tokenLimit", fallback.tokenLimit).coerceAtLeast(0L),
                unlimitedTokens = obj.optBoolean("unlimitedTokens", fallback.unlimitedTokens),
                aiDisabledForTier = obj.optBoolean("aiDisabledForTier", fallback.aiDisabledForTier),
                dailyPhotoLimit = obj.optInt("dailyPhotoLimit", fallback.dailyPhotoLimit).coerceAtLeast(0),
                unlimitedPhotos = obj.optBoolean("unlimitedPhotos", fallback.unlimitedPhotos),
                tokensPerCoin = obj.optInt("tokensPerCoin", fallback.tokensPerCoin).coerceAtLeast(0),
                allowDetailedMode = obj.optBoolean("allowDetailedMode", fallback.allowDetailedMode),
                allowBriefMode = obj.optBoolean("allowBriefMode", fallback.allowBriefMode)
            )
        }
    }
}

data class SubscriptionConfig(
    val none: SubscriptionTierQuotaConfig = DEFAULT_NONE,
    val plus: SubscriptionTierQuotaConfig = DEFAULT_PLUS,
    val ultra: SubscriptionTierQuotaConfig = DEFAULT_ULTRA
) {
    fun forTier(tier: SubscriptionTier): SubscriptionTierQuotaConfig = when (tier) {
        SubscriptionTier.NONE -> none
        SubscriptionTier.PLUS -> plus
        SubscriptionTier.ULTRA -> ultra
    }

    fun toJson(): String = JSONObject().apply {
        put("NONE", none.toJsonObject())
        put("PLUS", plus.toJsonObject())
        put("ULTRA", ultra.toJsonObject())
    }.toString()

    companion object {
        val DEFAULT_NONE = SubscriptionTierQuotaConfig(
            monthlyRubPrice = 0.0,
            discount3mPercent = 0,
            discount6mPercent = 0,
            tokenLimit = 50_000L,
            unlimitedTokens = false,
            aiDisabledForTier = false,
            dailyPhotoLimit = 10,
            unlimitedPhotos = false,
            tokensPerCoin = 500,
            allowDetailedMode = true,
            allowBriefMode = true
        )

        val DEFAULT_PLUS = SubscriptionTierQuotaConfig(
            monthlyRubPrice = 129.0,
            discount3mPercent = 10,
            discount6mPercent = 20,
            tokenLimit = 350_000L,
            unlimitedTokens = false,
            aiDisabledForTier = false,
            dailyPhotoLimit = 50,
            unlimitedPhotos = false,
            tokensPerCoin = 1000,
            allowDetailedMode = true,
            allowBriefMode = true
        )

        val DEFAULT_ULTRA = SubscriptionTierQuotaConfig(
            monthlyRubPrice = 249.0,
            discount3mPercent = 15,
            discount6mPercent = 25,
            tokenLimit = 1_500_000L,
            unlimitedTokens = false,
            aiDisabledForTier = false,
            dailyPhotoLimit = 0,
            unlimitedPhotos = true,
            tokensPerCoin = 2000,
            allowDetailedMode = true,
            allowBriefMode = true
        )

        val DEFAULT = SubscriptionConfig(
            none = DEFAULT_NONE,
            plus = DEFAULT_PLUS,
            ultra = DEFAULT_ULTRA
        )

        fun fromJson(rawJson: String?): SubscriptionConfig {
            val clean = rawJson?.trim().orEmpty()
            if (clean.isBlank()) return DEFAULT
            return try {
                val obj = JSONObject(clean)
                SubscriptionConfig(
                    none = SubscriptionTierQuotaConfig.fromJsonObject(obj.optJSONObject("NONE"), DEFAULT_NONE),
                    plus = SubscriptionTierQuotaConfig.fromJsonObject(obj.optJSONObject("PLUS"), DEFAULT_PLUS),
                    ultra = SubscriptionTierQuotaConfig.fromJsonObject(obj.optJSONObject("ULTRA"), DEFAULT_ULTRA)
                )
            } catch (_: Throwable) {
                DEFAULT
            }
        }
    }
}

data class UserPermissions(
    // Исторические поля прав (сохранены для обратной совместимости JSON)
    val publishMaterials: Boolean = false,
    val publishAnswers: Boolean = false,
    val editOwnContent: Boolean = false,
    val editAllContent: Boolean = false,
    val deleteOwnMaterials: Boolean = false,
    val deleteAllMaterials: Boolean = false,
    val deleteAnswers: Boolean = false,

    // Вкладка: Админка
    val viewSecurityCode: Boolean = false,
    val viewUsersList: Boolean = false,
    val grantPremium: Boolean = false,
    val grantModerator: Boolean = false,
    val banUsers: Boolean = false,
    val issueWarnings: Boolean = false,
    val warningCooldownHours: Int = 24,
    val manageCoins: Boolean = false,
    val viewUserMaterials: Boolean = false,
    val viewUserAiChats: Boolean = false,
    val viewUserWarnings: Boolean = false,
    val viewUserProfileHistory: Boolean = false,
    val viewUserOnlineHistory: Boolean = false,
    val sendUserMessages: Boolean = false,
    val answerSupportTickets: Boolean = false,
    val viewTechSupport: Boolean = false,

    // Вкладка: Спец. действия
    val toggleMaintenance: Boolean = false,
    val fastConnect: Boolean = false,
    val toggleAiDetailedMode: Boolean = false,
    val toggleAiBriefMode: Boolean = false,
    val toggleAiDisabled: Boolean = false,
    val toggleBgTabDisabled: Boolean = false,
    val manageAiModels: Boolean = false,
    val manageSubscriptions: Boolean = false,
    val toggleSnowMode: Boolean = false,
    val toggleHalloweenMode: Boolean = false,
    val toggleSummerMode: Boolean = false,
    val toggleSpringMode: Boolean = false,
    val toggleAutumnMode: Boolean = false,
    val toggleFloatingMiniApp: Boolean = false
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("custom", true)
        obj.put("publishMaterials", publishMaterials)
        obj.put("publishAnswers", publishAnswers)
        obj.put("editOwnContent", editOwnContent)
        obj.put("editAllContent", editAllContent)
        obj.put("deleteOwnMaterials", deleteOwnMaterials)
        obj.put("deleteAllMaterials", deleteAllMaterials)
        obj.put("deleteAnswers", deleteAnswers)

        obj.put("viewSecurityCode", viewSecurityCode)
        obj.put("viewUsersList", viewUsersList)
        obj.put("grantPremium", grantPremium)
        obj.put("grantModerator", grantModerator)
        obj.put("banUsers", banUsers)
        obj.put("issueWarnings", issueWarnings)
        obj.put("warningCooldownHours", warningCooldownHours.coerceAtLeast(0))
        obj.put("manageCoins", manageCoins)
        obj.put("viewUserMaterials", viewUserMaterials)
        obj.put("viewUserAiChats", viewUserAiChats)
        obj.put("viewUserWarnings", viewUserWarnings)
        obj.put("viewUserProfileHistory", viewUserProfileHistory)
        obj.put("viewUserOnlineHistory", viewUserOnlineHistory)
        obj.put("sendUserMessages", sendUserMessages)
        obj.put("answerSupportTickets", answerSupportTickets)
        obj.put("viewTechSupport", viewTechSupport)

        obj.put("toggleMaintenance", toggleMaintenance)
        obj.put("fastConnect", fastConnect)
        obj.put("toggleAiDetailedMode", toggleAiDetailedMode)
        obj.put("toggleAiBriefMode", toggleAiBriefMode)
        obj.put("toggleAiDisabled", toggleAiDisabled)
        obj.put("toggleBgTabDisabled", toggleBgTabDisabled)
        obj.put("manageAiModels", manageAiModels)
        obj.put("manageSubscriptions", manageSubscriptions)
        obj.put("toggleSnowMode", toggleSnowMode)
        obj.put("toggleHalloweenMode", toggleHalloweenMode)
        obj.put("toggleSummerMode", toggleSummerMode)
        obj.put("toggleSpringMode", toggleSpringMode)
        obj.put("toggleAutumnMode", toggleAutumnMode)
        obj.put("toggleFloatingMiniApp", toggleFloatingMiniApp)
        return obj.toString()
    }

    fun activePermissionsCount(): Int {
        var count = 0
        if (viewSecurityCode) count++
        if (viewUsersList) count++
        if (grantPremium) count++
        if (grantModerator) count++
        if (banUsers) count++
        if (issueWarnings) count++
        if (manageCoins) count++
        if (viewUserAiChats) count++
        if (viewUserWarnings) count++
        if (viewUserProfileHistory) count++
        if (viewUserOnlineHistory) count++
        if (sendUserMessages) count++
        if (answerSupportTickets) count++
        if (viewTechSupport) count++
        if (toggleMaintenance) count++
        if (fastConnect) count++
        if (toggleAiDetailedMode) count++
        if (toggleAiBriefMode) count++
        if (toggleAiDisabled) count++
        if (toggleBgTabDisabled) count++
        if (manageAiModels) count++
        if (manageSubscriptions) count++
        if (toggleSnowMode) count++
        if (toggleHalloweenMode) count++
        if (toggleSummerMode) count++
        if (toggleSpringMode) count++
        if (toggleAutumnMode) count++
        if (toggleFloatingMiniApp) count++
        return count
    }

    fun hasAnyUserDetailTab(): Boolean =
        viewUserAiChats || viewUserWarnings || viewUserProfileHistory || viewUserOnlineHistory

    fun hasAnyUsersSectionAccess(): Boolean =
        viewUsersList || grantPremium || grantModerator || banUsers || issueWarnings || manageCoins || sendUserMessages || hasAnyUserDetailTab()

    fun hasAnyMaterialsManageAccess(): Boolean = false

    fun hasAnySpecialActionsAccess(): Boolean =
        toggleMaintenance || toggleAiDetailedMode || toggleAiBriefMode || toggleAiDisabled ||
            toggleBgTabDisabled || manageAiModels || manageSubscriptions ||
            toggleSnowMode || toggleHalloweenMode || toggleSummerMode || toggleSpringMode || toggleAutumnMode ||
            toggleFloatingMiniApp

    fun hasAnySupportAccess(): Boolean =
        answerSupportTickets || viewTechSupport

    fun hasAnyAdminHubAccess(): Boolean =
        hasAnyUsersSectionAccess() || viewSecurityCode || hasAnySpecialActionsAccess() || hasAnySupportAccess()

    companion object {
        fun moderatorDefault(fastConnect: Boolean = false): UserPermissions = UserPermissions(
            viewSecurityCode = true,
            viewUsersList = true,
            issueWarnings = true,
            warningCooldownHours = 24,
            viewUserWarnings = true,
            answerSupportTickets = true,
            viewTechSupport = false,
            fastConnect = fastConnect
        )

        fun adminFull(): UserPermissions = UserPermissions(
            publishMaterials = false,
            publishAnswers = false,
            editOwnContent = false,
            editAllContent = false,
            deleteOwnMaterials = false,
            deleteAllMaterials = false,
            deleteAnswers = false,
            viewSecurityCode = true,
            viewUsersList = true,
            grantPremium = true,
            grantModerator = true,
            banUsers = true,
            issueWarnings = true,
            warningCooldownHours = 0,
            manageCoins = true,
            viewUserMaterials = false,
            viewUserAiChats = true,
            viewUserWarnings = true,
            viewUserProfileHistory = true,
            viewUserOnlineHistory = true,
            sendUserMessages = true,
            answerSupportTickets = true,
            viewTechSupport = true,
            toggleMaintenance = true,
            fastConnect = true,
            toggleAiDetailedMode = true,
            toggleAiBriefMode = true,
            toggleAiDisabled = true,
            toggleBgTabDisabled = true,
            manageAiModels = true,
            manageSubscriptions = true,
            toggleSnowMode = true,
            toggleHalloweenMode = true,
            toggleSummerMode = true,
            toggleSpringMode = true,
            toggleAutumnMode = true,
            toggleFloatingMiniApp = true
        )

        fun fromJsonOrNull(raw: String?): UserPermissions? {
            val clean = raw?.trim().orEmpty()
            if (clean.isBlank()) return null
            return try {
                val obj = JSONObject(clean)
                UserPermissions(
                    publishMaterials = obj.optBoolean("publishMaterials", false),
                    publishAnswers = obj.optBoolean("publishAnswers", false),
                    editOwnContent = obj.optBoolean("editOwnContent", false),
                    editAllContent = obj.optBoolean("editAllContent", false),
                    deleteOwnMaterials = obj.optBoolean("deleteOwnMaterials", false),
                    deleteAllMaterials = obj.optBoolean("deleteAllMaterials", false),
                    deleteAnswers = obj.optBoolean("deleteAnswers", false),
                    viewSecurityCode = obj.optBoolean("viewSecurityCode", false),
                    viewUsersList = obj.optBoolean("viewUsersList", false),
                    grantPremium = obj.optBoolean("grantPremium", false),
                    grantModerator = obj.optBoolean("grantModerator", false),
                    banUsers = obj.optBoolean("banUsers", false),
                    issueWarnings = obj.optBoolean("issueWarnings", false),
                    warningCooldownHours = obj.optInt("warningCooldownHours", 24).coerceAtLeast(0),
                    manageCoins = obj.optBoolean("manageCoins", false),
                    viewUserMaterials = obj.optBoolean("viewUserMaterials", false),
                    viewUserAiChats = obj.optBoolean("viewUserAiChats", false),
                    viewUserWarnings = obj.optBoolean("viewUserWarnings", false),
                    viewUserProfileHistory = obj.optBoolean("viewUserProfileHistory", false),
                    viewUserOnlineHistory = obj.optBoolean("viewUserOnlineHistory", false),
                    sendUserMessages = obj.optBoolean("sendUserMessages", false),
                    answerSupportTickets = obj.optBoolean("answerSupportTickets", false),
                    viewTechSupport = obj.optBoolean("viewTechSupport", false),
                    toggleMaintenance = obj.optBoolean("toggleMaintenance", false),
                    fastConnect = obj.optBoolean("fastConnect", false),
                    toggleAiDetailedMode = obj.optBoolean("toggleAiDetailedMode", false),
                    toggleAiBriefMode = obj.optBoolean("toggleAiBriefMode", false),
                    toggleAiDisabled = obj.optBoolean("toggleAiDisabled", false),
                    toggleBgTabDisabled = obj.optBoolean("toggleBgTabDisabled", false),
                    manageAiModels = obj.optBoolean("manageAiModels", false),
                    manageSubscriptions = obj.optBoolean("manageSubscriptions", false),
                    toggleSnowMode = obj.optBoolean("toggleSnowMode", false),
                    toggleHalloweenMode = obj.optBoolean("toggleHalloweenMode", false),
                    toggleSummerMode = obj.optBoolean("toggleSummerMode", false),
                    toggleSpringMode = obj.optBoolean("toggleSpringMode", false),
                    toggleAutumnMode = obj.optBoolean("toggleAutumnMode", false),
                    toggleFloatingMiniApp = obj.optBoolean("toggleFloatingMiniApp", false)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class SystemSettings(
    val maintenanceEnabled: Boolean = false,
    val maintenanceAllowModerators: Boolean = true,
    val maintenanceAllowFastConnect: Boolean = true,
    val aiGlobalDisabled: Boolean = false,
    val aiDetailedDisabled: Boolean = false,
    val aiBriefDisabled: Boolean = false,
    val bgTabDisabled: Boolean = false,
    val aiModelsJson: String = "",
    val subscriptionConfigJson: String = "",
    val snowEnabled: Boolean = false,
    val halloweenEnabled: Boolean = false,
    val summerEnabled: Boolean = false,
    val springEnabled: Boolean = false,
    val autumnEnabled: Boolean = false,
    val premium30dRub: Double = TonConstants.DEFAULT_30D_RUB,
    val premium30dGram: Double = 0.0,
    val premium10dRub: Double = TonConstants.DEFAULT_10D_RUB,
    val premium10dGram: Double = 0.0,
    val premiumDiscountPercent: Int = 0,
    val gramRubRate: Double = TonConstants.DEFAULT_GRAM_RUB_RATE,
    val coinsPerRub: Double = TonConstants.DEFAULT_COINS_PER_RUB,
    val tonWalletAddress: String = TonConstants.ADMIN_WALLET_ADDRESS,
    val paymentSandboxEnabled: Boolean = false,
    val starsBotUsername: String = "",
    val stars10dPrice: Int = StarsConstants.DEFAULT_10D_STARS,
    val stars30dPrice: Int = StarsConstants.DEFAULT_30D_STARS,
    val coinsPerStar: Double = StarsConstants.DEFAULT_COINS_PER_STAR,
    val forceDisableLiquidGlassApp: Boolean = false,
    val forceDisableLiquidGlassMiniApp: Boolean = false,
    val forceDisableFloatingMiniApp: Boolean = false,
    val tgAuthDisabledApk: Boolean = false,
    val tgAuthDisabledMiniApp: Boolean = false,
    val payCoinsDisabledApk: Boolean = false,
    val payCoinsDisabledTg: Boolean = false,
    val payGramDisabledApk: Boolean = false,
    val payGramDisabledTg: Boolean = false,
    val payStarsDisabledApk: Boolean = false,
    val payStarsDisabledTg: Boolean = false,
    val updatedByName: String = "",
    val updatedAt: String = ""
) {
    fun parsedAiModels(): List<AiModelConfig> = AiModelConfig.parseList(aiModelsJson)

    fun parsedSubscriptionConfig(): SubscriptionConfig = SubscriptionConfig.fromJson(subscriptionConfigJson)

    fun effective30dGram(): Double {
        val raw = if (premium30dGram > 0.0) premium30dGram else PremiumPricingCalculator.gramFromRub(premium30dRub, gramRubRate)
        return PremiumPricingCalculator.applyDiscount(raw, premiumDiscountPercent)
    }

    fun effective10dGram(): Double {
        val raw = if (premium10dGram > 0.0) premium10dGram else PremiumPricingCalculator.gramFromRub(premium10dRub, gramRubRate)
        return PremiumPricingCalculator.applyDiscount(raw, premiumDiscountPercent)
    }

    fun effective30dRub(): Double = PremiumPricingCalculator.applyDiscount(premium30dRub, premiumDiscountPercent)

    fun effective10dRub(): Double = PremiumPricingCalculator.applyDiscount(premium10dRub, premiumDiscountPercent)

    fun effective10dStars(): Int {
        val rub = effective10dRub()
        return if (rub > 0.0) StarsConstants.starsFromRubCeil(rub) else stars10dPrice.coerceAtLeast(1)
    }

    fun effective30dStars(): Int {
        val rub = effective30dRub()
        return if (rub > 0.0) StarsConstants.starsFromRubCeil(rub) else stars30dPrice.coerceAtLeast(1)
    }

    fun normalizedStarsBotUsername(): String = starsBotUsername.trim().removePrefix("@").trim()
}

data class User(
    val id: Int = 0,
    val login: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val schoolClass: String = "",
    val role: UserRole = UserRole.STUDENT,
    val isPremium: Boolean = false,
    val subscriptionTier: SubscriptionTier = SubscriptionTier.NONE,
    val premiumUntilEpochMs: Long? = null,
    val premiumCoins: Int = 0,
    val aiTokensUsed: Long = 0L,
    val aiTokensBonus: Long = 0L,
    val aiTokensPeriod: String = "",
    val aiPhotosToday: Int = 0,
    val aiPhotosDate: String = "",
    val lastDailyRewardDate: String = "",
    val createdAt: String = "",
    val bio: String = "",
    val avatarAccent: String = "cyan",
    val nickColor1: String = "",
    val nickColor2: String = "",
    val securityCode: String = "",
    val isBanned: Boolean = false,
    val banReason: String = "",
    val banUntilEpochMs: Long? = null,
    val warningCount: Int = 0,
    val permissionsJson: String = "",
    val lastSeenAt: String = "",
    val isOnlineNow: Boolean = false,
    val chatUsername: String = "",
    val avatarBase64: String = "",
    val hideRolePrefix: Boolean = false,
    val streakDays: Int = 0,
    val lastStreakDate: String = "",
    val todayActiveSeconds: Int = 0,
    val todayActiveDate: String = "",
    val unlockedMilestones: List<Int> = emptyList(),
    val lastStreakCoinDate: String = "",
    val referralCode: String = "",
    val referredByUserId: Int? = null,
    val referredAt: String = "",
    val referral4dPremiumPaid: Boolean = false,
    val referralEarnedCoins: Int = 0,
    val deviceModel: String = "",
    val deviceCustomName: String = "",
    val deviceOs: String = "",
    val deviceShell: String = "",
    val lastWifiSsid: String = "",
    val wifiHistoryJson: String = "",
    val privacyMessages: String = "EVERYONE",
    val privacyOnline: String = "EVERYONE",
    val activeBackgroundId: Int = 0,
    val bgCropsJson: String = "",
    val tgUserId: Long = 0L,
    val notifySupportApp: Boolean = true,
    val notifyChatsApp: Boolean = true,
    val notifySupportTg: Boolean = true,
    val notifyChatsTg: Boolean = true
) {
    val fullName: String
        get() = "$firstName $lastName".trim()

    val effectiveChatUsername: String
        get() = login.trim().ifBlank { chatUsername.trim() }

    val isAdmin: Boolean
        get() = role == UserRole.ADMIN

    val isModerator: Boolean
        get() = role == UserRole.MODERATOR || role == UserRole.ADMIN

    fun isCurrentlyBanned(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isBanned) return false
        val until = banUntilEpochMs ?: return true
        return nowMs < until
    }

    fun effectiveSubscriptionTier(nowMs: Long = System.currentTimeMillis()): SubscriptionTier {
        val rawTier = if (subscriptionTier != SubscriptionTier.NONE) {
            subscriptionTier
        } else if (isPremium) {
            SubscriptionTier.ULTRA
        } else {
            SubscriptionTier.NONE
        }
        if (rawTier == SubscriptionTier.NONE) return SubscriptionTier.NONE
        val until = premiumUntilEpochMs ?: return rawTier
        return if (nowMs < until) rawTier else SubscriptionTier.NONE
    }

    fun hasActivePremium(nowMs: Long = System.currentTimeMillis()): Boolean {
        return effectiveSubscriptionTier(nowMs) != SubscriptionTier.NONE
    }

    fun effectiveTokensUsed(currentPeriod: String): Long {
        if (aiTokensPeriod.isNotBlank() && aiTokensPeriod != currentPeriod) return 0L
        return aiTokensUsed.coerceAtLeast(0L)
    }

    fun effectivePhotosToday(currentDate: String): Int {
        if (aiPhotosDate.isNotBlank() && aiPhotosDate != currentDate) return 0
        return aiPhotosToday.coerceAtLeast(0)
    }

    fun totalTokenBudget(settings: SystemSettings, nowMs: Long = System.currentTimeMillis()): Long? {
        val tierCfg = settings.parsedSubscriptionConfig().forTier(effectiveSubscriptionTier(nowMs))
        if (tierCfg.unlimitedTokens) return null
        return tierCfg.tokenLimit.coerceAtLeast(0L) + aiTokensBonus.coerceAtLeast(0L)
    }

    fun remainingAiTokens(
        settings: SystemSettings,
        currentPeriod: String,
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        val budget = totalTokenBudget(settings, nowMs) ?: return null
        return (budget - effectiveTokensUsed(currentPeriod)).coerceAtLeast(0L)
    }

    fun remainingDailyPhotos(
        settings: SystemSettings,
        currentDate: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int? {
        val tierCfg = settings.parsedSubscriptionConfig().forTier(effectiveSubscriptionTier(nowMs))
        if (tierCfg.unlimitedPhotos) return null
        return (tierCfg.dailyPhotoLimit.coerceAtLeast(0) - effectivePhotosToday(currentDate)).coerceAtLeast(0)
    }

    fun canOpenBackgroundsTab(settings: SystemSettings): Boolean = isAdmin || !settings.bgTabDisabled

    fun shouldRenderProfileBackground(settings: SystemSettings): Boolean =
        canOpenBackgroundsTab(settings) && activeBackgroundId > 0

    fun knownWifiSsids(): List<String> {
        val seen = linkedSetOf<String>()
        if (wifiHistoryJson.isNotBlank()) {
            try {
                val arr = JSONArray(wifiHistoryJson)
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (isRealWifiSsidName(s)) {
                        seen.add(s)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        val cleanLast = lastWifiSsid.trim()
        if (isRealWifiSsidName(cleanLast)) {
            seen.add(cleanLast)
        }
        return seen.toList()
    }

    companion object {
        fun isRealWifiSsidName(raw: String?): Boolean {
            val s = raw?.trim()?.removePrefix("\"")?.removeSuffix("\"").orEmpty()
            if (s.isBlank()) return false
            val low = s.lowercase()
            return low != "<unknown ssid>" &&
                low != "unknown ssid" &&
                low != "0x" &&
                !low.startsWith("мобильная сеть") &&
                !low.startsWith("wi-fi (") &&
                low != "нет сети" &&
                low != "—"
        }

        fun mergeWifiHistoryJson(existingJson: String, newSsid: String): String {
            val merged = linkedSetOf<String>()
            val cleanNew = newSsid.trim()
            if (isRealWifiSsidName(cleanNew)) {
                merged.add(cleanNew)
            }
            if (existingJson.isNotBlank()) {
                try {
                    val arr = JSONArray(existingJson)
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "").trim()
                        if (isRealWifiSsidName(s)) {
                            merged.add(s)
                        }
                    }
                } catch (_: Throwable) {
                }
            }
            val arr = JSONArray()
            merged.take(30).forEach { arr.put(it) }
            return arr.toString()
        }
    }

    fun effectivePermissions(): UserPermissions {
        if (isAdmin) return UserPermissions.adminFull()
        val parsed = UserPermissions.fromJsonOrNull(permissionsJson)
        if (parsed != null) return parsed
        return if (role == UserRole.MODERATOR) {
            UserPermissions.moderatorDefault(fastConnect = false)
        } else {
            UserPermissions()
        }
    }

    fun canPublishMaterial(): Boolean = false
    fun canPublishAnswers(): Boolean = false
    fun canEditAnyMaterial(): Boolean = false
    fun canEditOwnMaterial(): Boolean = false
    fun canEditMaterialItem(item: MaterialItem): Boolean = false
    fun canDeleteAnyMaterial(): Boolean = false
    fun canDeleteOwnMaterial(): Boolean = false
    fun canDeleteMaterialItem(item: MaterialItem): Boolean = false
    fun canDeleteAnswers(): Boolean = false

    fun canViewSecurityCode(): Boolean = isAdmin || effectivePermissions().viewSecurityCode
    fun canOpenUsersScreen(): Boolean = isAdmin || effectivePermissions().hasAnyUsersSectionAccess()
    fun canViewUserListInfo(): Boolean = isAdmin || effectivePermissions().viewUsersList
    fun canGrantPremium(): Boolean = isAdmin || effectivePermissions().grantPremium
    fun canGrantModerator(): Boolean = isAdmin || effectivePermissions().grantModerator
    fun canBanUsers(): Boolean = isAdmin || effectivePermissions().banUsers
    fun canIssueWarnings(): Boolean = isAdmin || effectivePermissions().issueWarnings
    fun warningCooldownHours(): Int = if (isAdmin) 0 else effectivePermissions().warningCooldownHours
    fun canManageCoins(): Boolean = isAdmin || effectivePermissions().manageCoins
    fun canViewUserMaterials(): Boolean = false
    fun canViewUserAiChats(): Boolean = isAdmin || effectivePermissions().viewUserAiChats
    fun canViewUserWarnings(): Boolean = isAdmin || effectivePermissions().viewUserWarnings
    fun canViewUserProfileHistory(): Boolean = isAdmin || effectivePermissions().viewUserProfileHistory
    fun canViewUserOnlineHistory(): Boolean = isAdmin || effectivePermissions().viewUserOnlineHistory
    fun canSendUserMessages(): Boolean = isAdmin || effectivePermissions().sendUserMessages
    fun canAnswerSupportTickets(): Boolean = isAdmin || effectivePermissions().hasAnySupportAccess()
    fun canViewTechSupport(): Boolean = isAdmin || effectivePermissions().viewTechSupport

    fun canToggleMaintenance(): Boolean = isAdmin || effectivePermissions().toggleMaintenance
    fun hasFastConnect(): Boolean = isAdmin || effectivePermissions().fastConnect
    fun canToggleAiDetailed(): Boolean = isAdmin || effectivePermissions().toggleAiDetailedMode
    fun canToggleAiBrief(): Boolean = isAdmin || effectivePermissions().toggleAiBriefMode
    fun canToggleAiEnabled(): Boolean = isAdmin || effectivePermissions().toggleAiDisabled
    fun canToggleBgTabDisabled(): Boolean = isAdmin || effectivePermissions().toggleBgTabDisabled
    fun canManageAiModels(): Boolean = isAdmin || effectivePermissions().manageAiModels
    fun canManageSubscriptions(): Boolean = isAdmin || effectivePermissions().manageSubscriptions
    fun canToggleSnowMode(): Boolean = isAdmin || effectivePermissions().toggleSnowMode
    fun canToggleHalloweenMode(): Boolean = isAdmin || effectivePermissions().toggleHalloweenMode
    fun canToggleSummerMode(): Boolean = isAdmin || effectivePermissions().toggleSummerMode
    fun canToggleSpringMode(): Boolean = isAdmin || effectivePermissions().toggleSpringMode
    fun canToggleAutumnMode(): Boolean = isAdmin || effectivePermissions().toggleAutumnMode
    fun canToggleFloatingMiniApp(): Boolean = isAdmin || effectivePermissions().toggleFloatingMiniApp

    fun canOpenMaterialsManageScreen(): Boolean = false
    fun canOpenSpecialActionsScreen(): Boolean = isAdmin || effectivePermissions().hasAnySpecialActionsAccess()
    fun hasAnyAdminHubAccess(): Boolean = isAdmin || effectivePermissions().hasAnyAdminHubAccess()

    fun canBypassMaintenance(settings: SystemSettings): Boolean {
        if (!settings.maintenanceEnabled) return true
        if (isAdmin) return true
        val modPass = settings.maintenanceAllowModerators && role == UserRole.MODERATOR
        val fastPass = settings.maintenanceAllowFastConnect && effectivePermissions().fastConnect
        return modPass || fastPass
    }

    fun effectiveMessagePrivacy(): MessagePrivacyPolicy = MessagePrivacyPolicy.fromString(privacyMessages)

    fun effectiveOnlinePrivacy(): OnlinePrivacyPolicy = OnlinePrivacyPolicy.fromString(privacyOnline)

    fun parsedBgCrops(): BackgroundPlacementCrops = BackgroundPlacementCrops.fromJson(bgCropsJson)
}

data class UserWarning(
    val id: Int = 0,
    val userId: Int = 0,
    val reason: String = "",
    val issuedById: Int = 0,
    val issuedByName: String = "",
    val issuedAt: String = ""
)

data class ProfileChangeAudit(
    val id: Int = 0,
    val userId: Int = 0,
    val fieldName: String = "",
    val oldValue: String = "",
    val newValue: String = "",
    val changedAt: String = ""
)

enum class UserNoticeType {
    WARNING_ISSUED,
    WARNING_REMOVED,
    PREMIUM_GRANTED,
    PREMIUM_REVOKED,
    MODERATOR_GRANTED,
    MODERATOR_REVOKED,
    ADMIN_MESSAGE,
    SUPPORT_REPLY,
    COIN_PURCHASE_REWARD,
    GROUP_REMOVED,
    GROUP_ADDED,
    REFERRAL_REWARD,
    GIFT_PAYMENT_RECEIVED;

    companion object {
        fun fromString(value: String): UserNoticeType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WARNING_ISSUED
        }
    }
}

data class UserNotification(
    val id: Int = 0,
    val userId: Int = 0,
    val type: UserNoticeType = UserNoticeType.WARNING_ISSUED,
    val title: String = "",
    val message: String = "",
    val reason: String = "",
    val issuedByName: String = "",
    val issuedAt: String = "",
    val isSeen: Boolean = false
)

data class UserOnlineSession(
    val id: Int = 0,
    val userId: Int = 0,
    val startedAt: String = "",
    val endedAt: String = "",
    val durationSeconds: Int = 0,
    val isActive: Boolean = false,
    val wifiSsid: String = ""
)

enum class ForceEditNotificationMode {
    SILENT,
    RULE_VIOLATION,
    STANDARD
}

data class RoleBadgeInfo(
    val label: String,
    val isAdminRole: Boolean,
    val isStealthHidden: Boolean
)

object RoleBadgeHelper {
    fun resolveBadge(
        targetRole: UserRole,
        targetHidePrefix: Boolean,
        viewerIsAdmin: Boolean
    ): RoleBadgeInfo? {
        if (targetRole == UserRole.STUDENT) return null
        if (targetHidePrefix && !viewerIsAdmin) return null
        return when (targetRole) {
            UserRole.ADMIN -> RoleBadgeInfo(
                label = "ADMIN",
                isAdminRole = true,
                isStealthHidden = targetHidePrefix
            )
            UserRole.MODERATOR -> RoleBadgeInfo(
                label = "MODERATOR",
                isAdminRole = false,
                isStealthHidden = targetHidePrefix
            )
            UserRole.STUDENT -> null
        }
    }
}

object AccountValidation {
    const val MIN_LOGIN_OR_USERNAME_LENGTH = 3

    fun validateSelfLogin(login: String): String? {
        val clean = login.trim()
        if (clean.isEmpty()) return "Введите логин"
        if (clean.length < MIN_LOGIN_OR_USERNAME_LENGTH) {
            return "Логин должен содержать минимум $MIN_LOGIN_OR_USERNAME_LENGTH символа"
        }
        return null
    }

    fun validateSelfChatUsername(raw: String): String? {
        val normalized = raw.trim().removePrefix("@").replace(" ", "")
        if (normalized.length < MIN_LOGIN_OR_USERNAME_LENGTH || normalized.length > 32) {
            return "Юзернейм должен содержать от $MIN_LOGIN_OR_USERNAME_LENGTH до 32 символов"
        }
        val validRegex = Regex("^[A-Za-z0-9_.]+$")
        if (!validRegex.matches(normalized)) {
            return "Допустимы только латинские буквы, цифры, '_' и '.'"
        }
        return null
    }
}
