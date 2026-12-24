package com.example.data.model

import org.json.JSONObject
import kotlin.math.max

enum class MessagePrivacyPolicy(val label: String, val subtitle: String) {
    EVERYONE("Все", "Любой пользователь может написать вам в ЛС"),
    CLASSMATES_AND_GROUPS("Одноклассники и группы", "Только ученики вашего класса и участники общих групп"),
    NOBODY("Никто", "Никто не может начать с вами новый личный чат или писать в ЛС");

    companion object {
        fun fromString(raw: String?): MessagePrivacyPolicy {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EVERYONE
        }
    }
}

enum class OnlinePrivacyPolicy(val label: String, val subtitle: String) {
    EVERYONE("Все", "Статус «в сети» и время последнего визита видны собеседникам"),
    NOBODY("Никто", "Скрыть статус «в сети» и время последнего визита в чатах");

    companion object {
        fun fromString(raw: String?): OnlinePrivacyPolicy {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EVERYONE
        }
    }
}

enum class BackgroundKind(val displayLabel: String) {
    STATIC("Статичный"),
    ANIMATED("Анимированный"),
    LIMITED("Лимитный");

    companion object {
        fun fromString(raw: String?): BackgroundKind {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: STATIC
        }
    }
}

enum class BackgroundPlacementSlot(
    val title: String,
    val description: String,
    val previewAspectRatio: Float
) {
    SETTINGS_CARD("Карточка профиля", "Профиль в Настройках", 1.55f),
    GREETING_BANNER("Шапка ИИ", "Верхняя панель в ИИ", 3.1f),
    CHAT_HEADER("Панель подписок", "Карточка подписки", 4.4f),
    CHAT_PROFILE("Окно профиля", "Окно профиля пользователя", 1.25f);

    companion object {
        fun fromString(raw: String?): BackgroundPlacementSlot {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SETTINGS_CARD
        }
    }
}

data class CoverDrawLayout(
    val drawWidth: Float,
    val drawHeight: Float,
    val offsetX: Float,
    val offsetY: Float
)

data class BackgroundCropSpec(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val zoom: Float = 1f
) {
    fun clamped(): BackgroundCropSpec = BackgroundCropSpec(
        centerX = (if (centerX.isFinite()) centerX else 0.5f).coerceIn(0f, 1f),
        centerY = (if (centerY.isFinite()) centerY else 0.5f).coerceIn(0f, 1f),
        zoom = (if (zoom.isFinite()) zoom else 1f).coerceIn(1f, 4f)
    )

    companion object {
        /**
         * Computes aspect-ratio-preserving cover dimensions & clamped translation offsets
         * so images are NEVER stretched/squished and NEVER leave blank borders.
         */
        fun computeCoverLayout(
            boxWidth: Float,
            boxHeight: Float,
            imageWidth: Float,
            imageHeight: Float,
            spec: BackgroundCropSpec
        ): CoverDrawLayout {
            if (boxWidth <= 0f || boxHeight <= 0f || imageWidth <= 0f || imageHeight <= 0f) {
                return CoverDrawLayout(boxWidth.coerceAtLeast(0f), boxHeight.coerceAtLeast(0f), 0f, 0f)
            }
            val safe = spec.clamped()
            val scale = max(boxWidth / imageWidth, boxHeight / imageHeight) * safe.zoom
            val drawW = imageWidth * scale
            val drawH = imageHeight * scale
            val maxShiftX = max(0f, (drawW - boxWidth) / 2f)
            val maxShiftY = max(0f, (drawH - boxHeight) / 2f)
            val tx = -(safe.centerX - 0.5f) * 2f * maxShiftX
            val ty = -(safe.centerY - 0.5f) * 2f * maxShiftY
            return CoverDrawLayout(
                drawWidth = drawW,
                drawHeight = drawH,
                offsetX = tx.coerceIn(-maxShiftX, maxShiftX),
                offsetY = ty.coerceIn(-maxShiftY, maxShiftY)
            )
        }
    }
}

data class BackgroundPlacementCrops(
    val slots: Map<BackgroundPlacementSlot, BackgroundCropSpec> = emptyMap()
) {
    fun specFor(slot: BackgroundPlacementSlot): BackgroundCropSpec =
        (slots[slot] ?: BackgroundCropSpec()).clamped()

    fun withUpdated(slot: BackgroundPlacementSlot, spec: BackgroundCropSpec): BackgroundPlacementCrops {
        val next = slots.toMutableMap()
        next[slot] = spec.clamped()
        return BackgroundPlacementCrops(next)
    }

    fun toJson(): String {
        val obj = JSONObject()
        BackgroundPlacementSlot.entries.forEach { slot ->
            val spec = specFor(slot)
            val sObj = JSONObject().apply {
                put("cx", spec.centerX.toDouble())
                put("cy", spec.centerY.toDouble())
                put("z", spec.zoom.toDouble())
            }
            obj.put(slot.name, sObj)
        }
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): BackgroundPlacementCrops {
            if (raw.isNullOrBlank()) return BackgroundPlacementCrops()
            return try {
                val obj = JSONObject(raw)
                val map = mutableMapOf<BackgroundPlacementSlot, BackgroundCropSpec>()
                BackgroundPlacementSlot.entries.forEach { slot ->
                    val sObj = obj.optJSONObject(slot.name)
                    if (sObj != null) {
                        map[slot] = BackgroundCropSpec(
                            centerX = sObj.optDouble("cx", 0.5).toFloat(),
                            centerY = sObj.optDouble("cy", 0.5).toFloat(),
                            zoom = sObj.optDouble("z", 1.0).toFloat()
                        ).clamped()
                    }
                }
                BackgroundPlacementCrops(map)
            } catch (_: Throwable) {
                BackgroundPlacementCrops()
            }
        }
    }
}

data class ProfileBackgroundItem(
    val id: Int = 0,
    val title: String = "",
    val kind: BackgroundKind = BackgroundKind.STATIC,
    val isAnimated: Boolean = false,
    val isLimited: Boolean = false,
    val mimeType: String = "image/jpeg",
    val mediaBase64: String = "",
    val priceRub: Double = 0.0,
    val priceCoins: Int = 0,
    val priceStars: Int = 0,
    val discountPercent: Int = 0,
    val maxQuantity: Int? = null,
    val soldCount: Int = 0,
    val earnedRub: Double = 0.0,
    val spentCoins: Int = 0,
    val earnedStars: Int = 0,
    val expiresAtEpochMs: Long? = null,
    val publishAtEpochMs: Long? = null,
    val isActive: Boolean = true,
    val isOwned: Boolean = false,
    val createdAt: String = ""
) {
    fun hasLimitedAttribute(): Boolean =
        isLimited || kind == BackgroundKind.LIMITED

    fun hasAnimatedAttribute(): Boolean =
        isAnimated ||
            kind == BackgroundKind.ANIMATED ||
            mimeType.equals("image/gif", ignoreCase = true) ||
            mimeType.equals("image/webp", ignoreCase = true)

    fun hasStaticAttribute(): Boolean = !hasAnimatedAttribute()

    @JvmName("resolveIsLimited")
    fun isLimited(): Boolean = hasLimitedAttribute()

    fun isAnimatedMedia(): Boolean = hasAnimatedAttribute()

    fun attributeLabels(): List<String> = buildList {
        if (hasAnimatedAttribute()) add("АНИМИРОВАННЫЙ") else add("СТАТИЧНЫЙ")
        if (hasLimitedAttribute()) add("ЛИМИТНЫЙ")
    }

    fun isScheduledPending(nowMs: Long = System.currentTimeMillis()): Boolean {
        val pub = publishAtEpochMs ?: return false
        return pub > 0L && nowMs < pub
    }

    fun isPublishedNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        val pub = publishAtEpochMs ?: return true
        return pub <= 0L || nowMs >= pub
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAtEpochMs ?: return false
        return nowMs >= exp
    }

    fun remainingQuantity(): Int? {
        val maxQ = maxQuantity ?: return null
        if (maxQ <= 0) return null
        return (maxQ - soldCount).coerceAtLeast(0)
    }

    fun isSoldOut(): Boolean {
        val maxQ = maxQuantity ?: return false
        return maxQ > 0 && soldCount >= maxQ
    }

    fun effectiveDiscountPercent(): Int = discountPercent.coerceIn(0, 99)

    fun effectiveRubPrice(): Double {
        if (!supportsRubPurchase()) return 0.0
        val disc = effectiveDiscountPercent()
        return if (disc > 0) {
            PremiumPricingCalculator.applyDiscount(priceRub, disc).coerceAtLeast(TonConstants.MIN_TEST_RUB)
        } else {
            priceRub
        }
    }

    fun effectiveCoinsPrice(): Int {
        if (!supportsCoinPurchase()) return 0
        val disc = effectiveDiscountPercent()
        return if (disc > 0) {
            kotlin.math.ceil(priceCoins * (100 - disc) / 100.0).toInt().coerceAtLeast(1)
        } else {
            priceCoins
        }
    }

    fun effectiveStarsPrice(): Int {
        if (!supportsStarsPurchase()) return 0
        val disc = effectiveDiscountPercent()
        return if (disc > 0) {
            kotlin.math.ceil(priceStars * (100 - disc) / 100.0).toInt().coerceAtLeast(1)
        } else {
            priceStars
        }
    }

    fun isVisibleInStorefront(nowMs: Long = System.currentTimeMillis()): Boolean {
        return isActive && isPublishedNow(nowMs)
    }

    fun isAvailableToBuy(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isVisibleInStorefront(nowMs)) return false
        if (isLimited() && isExpired(nowMs)) return false
        if (isLimited() && isSoldOut()) return false
        return supportsRubPurchase() || supportsCoinPurchase() || supportsStarsPurchase()
    }

    fun supportsRubPurchase(): Boolean = priceRub > 0.0000001
    fun supportsCoinPurchase(): Boolean = priceCoins > 0
    fun supportsStarsPurchase(): Boolean = priceStars > 0
}

data class BlockedUserSummary(
    val userId: Int = 0,
    val login: String = "",
    val fullName: String = "",
    val avatarAccent: String = "cyan",
    val avatarBase64: String = "",
    val blockedAt: String = ""
)
