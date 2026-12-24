package com.example.data.db

import com.example.data.model.BackgroundKind
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PostgresShopDao {

    private const val BG_SELECT_COLS = """
        bg_uid, title_txt, kind_tag, mime_type, media_b64,
        price_rub, price_coins,
        COALESCE(price_stars, 0) AS price_stars,
        COALESCE(discount_pct, 0) AS discount_pct,
        max_qty, sold_count,
        COALESCE(earned_rub, 0) AS earned_rub,
        COALESCE(spent_coins, 0) AS spent_coins,
        COALESCE(earned_stars, 0) AS earned_stars,
        expires_ms, publish_at_ms,
        COALESCE(is_animated, FALSE) AS is_animated,
        COALESCE(is_limited, FALSE) AS is_limited,
        is_active, created_stamp::TEXT AS created_stamp
    """

    private const val BG_B_SELECT_COLS = """
        b.bg_uid, b.title_txt, b.kind_tag, b.mime_type, b.media_b64,
        b.price_rub, b.price_coins,
        COALESCE(b.price_stars, 0) AS price_stars,
        COALESCE(b.discount_pct, 0) AS discount_pct,
        b.max_qty, b.sold_count,
        COALESCE(b.earned_rub, 0) AS earned_rub,
        COALESCE(b.spent_coins, 0) AS spent_coins,
        COALESCE(b.earned_stars, 0) AS earned_stars,
        b.expires_ms, b.publish_at_ms,
        COALESCE(b.is_animated, FALSE) AS is_animated,
        COALESCE(b.is_limited, FALSE) AS is_limited,
        b.is_active, b.created_stamp::TEXT AS created_stamp
    """

    private fun mapRowToBackground(row: PgRow): ProfileBackgroundItem {
        val kind = BackgroundKind.fromString(row.getString("kind_tag"))
        val isAnim = row.getBoolean("is_animated", false) || kind == BackgroundKind.ANIMATED
        val isLim = row.getBoolean("is_limited", false) || kind == BackgroundKind.LIMITED
        return ProfileBackgroundItem(
            id = row.getInt("bg_uid", 0),
            title = row.getString("title_txt") ?: "",
            kind = kind,
            isAnimated = isAnim,
            isLimited = isLim,
            mimeType = (row.getString("mime_type") ?: "image/jpeg").ifBlank { "image/jpeg" },
            mediaBase64 = row.getString("media_b64") ?: "",
            priceRub = row.getDouble("price_rub", 0.0),
            priceCoins = row.getInt("price_coins", 0),
            priceStars = row.getInt("price_stars", 0),
            discountPercent = row.getInt("discount_pct", 0).coerceIn(0, 99),
            maxQuantity = row.getIntOrNull("max_qty"),
            soldCount = row.getInt("sold_count", 0),
            earnedRub = row.getDouble("earned_rub", 0.0),
            spentCoins = row.getInt("spent_coins", 0),
            earnedStars = row.getInt("earned_stars", 0),
            expiresAtEpochMs = row.getLongOrNull("expires_ms"),
            publishAtEpochMs = row.getLongOrNull("publish_at_ms"),
            isActive = row.getBoolean("is_active", true),
            isOwned = row.getBoolean("is_owned", false),
            createdAt = row.getString("created_stamp") ?: ""
        )
    }

    private fun deriveLegacyKind(isAnimated: Boolean, isLimited: Boolean): BackgroundKind = when {
        isLimited -> BackgroundKind.LIMITED
        isAnimated -> BackgroundKind.ANIMATED
        else -> BackgroundKind.STATIC
    }

    suspend fun adminCreateBackground(
        actor: User,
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
    ): Result<ProfileBackgroundItem> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            return@withContext Result.failure(IllegalStateException("Введите название фона (минимум 2 символа)"))
        }
        val cleanMedia = mediaBase64.trim()
        if (cleanMedia.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Выберите изображение или GIF для фона"))
        }
        val safeRub = priceRub.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val safeCoins = priceCoins.coerceAtLeast(0)
        val safeStars = priceStars.coerceAtLeast(0)
        if (safeRub <= 0.0 && safeCoins <= 0 && safeStars <= 0) {
            return@withContext Result.failure(IllegalStateException("Укажите цену в ₽, монетах и/или звёздах ⭐"))
        }
        val effectiveAnim = isAnimated || kind == BackgroundKind.ANIMATED
        val effectiveLim = isLimited || kind == BackgroundKind.LIMITED
        val legacyKind = deriveLegacyKind(effectiveAnim, effectiveLim)
        val safeMaxQty = if (effectiveLim) maxQuantity?.takeIf { it > 0 } else null
        val safeExpiresMs = if (effectiveLim) expiresAtEpochMs?.takeIf { it > 0L } else null
        val safePublishAt = publishAtEpochMs?.takeIf { it > 0L }
        val safeDiscount = discountPercent.coerceIn(0, 99)
        val cleanMime = mimeType.trim().ifBlank {
            if (effectiveAnim) "image/gif" else "image/jpeg"
        }

        try {
            val created = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_SHOP_BACKGROUNDS} (
                        title_txt, kind_tag, mime_type, media_b64,
                        price_rub, price_coins, price_stars, discount_pct,
                        max_qty, sold_count, earned_rub, spent_coins, earned_stars,
                        expires_ms, publish_at_ms, is_animated, is_limited, is_active, creator_uid
                    )
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, 0, 0, 0, 0, $10, $11, $12, $13, TRUE, $14)
                    RETURNING $BG_SELECT_COLS, FALSE AS is_owned;
                    """.trimIndent(),
                    listOf(
                        cleanTitle.take(150),
                        legacyKind.name,
                        cleanMime.take(55),
                        cleanMedia,
                        safeRub,
                        safeCoins,
                        safeStars,
                        safeDiscount,
                        safeMaxQty,
                        safeExpiresMs,
                        safePublishAt,
                        effectiveAnim,
                        effectiveLim,
                        actor.id
                    )
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Не удалось сохранить фон в базе данных")
                mapRowToBackground(row)
            }
            Result.success(created)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Ошибка создания фона: $err", t))
        }
    }

    suspend fun adminUpdateBackground(
        actor: User,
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
    ): Result<ProfileBackgroundItem> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        if (bgId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный ID фона"))
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            return@withContext Result.failure(IllegalStateException("Введите название фона (минимум 2 символа)"))
        }
        val safeRub = priceRub.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val safeCoins = priceCoins.coerceAtLeast(0)
        val safeStars = priceStars.coerceAtLeast(0)
        if (safeRub <= 0.0 && safeCoins <= 0 && safeStars <= 0) {
            return@withContext Result.failure(IllegalStateException("Укажите цену в ₽, монетах и/или звёздах ⭐"))
        }
        val legacyKind = deriveLegacyKind(isAnimated, isLimited)
        val safeMaxQty = if (isLimited) maxQuantity?.takeIf { it > 0 } else null
        val safeExpiresMs = if (isLimited) expiresAtEpochMs?.takeIf { it > 0L } else null
        val safePublishAt = publishAtEpochMs?.takeIf { it > 0L }
        val safeDiscount = discountPercent.coerceIn(0, 99)

        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val cleanMedia = mediaBase64?.trim()?.takeIf { it.isNotBlank() }
                val cleanMime = mimeType?.trim()?.takeIf { it.isNotBlank() }
                val res = if (cleanMedia != null && cleanMime != null) {
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                        SET title_txt = $1,
                            kind_tag = $2,
                            is_animated = $3,
                            is_limited = $4,
                            mime_type = $5,
                            media_b64 = $6,
                            price_rub = $7,
                            price_coins = $8,
                            price_stars = $9,
                            discount_pct = $10,
                            max_qty = $11,
                            expires_ms = $12,
                            publish_at_ms = $13
                        WHERE bg_uid = $14
                        RETURNING $BG_SELECT_COLS,
                                  EXISTS (SELECT 1 FROM ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub WHERE ub.bg_uid = ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}.bg_uid AND ub.owner_uid = $15) AS is_owned;
                        """.trimIndent(),
                        listOf(
                            cleanTitle.take(150),
                            legacyKind.name,
                            isAnimated,
                            isLimited,
                            cleanMime.take(55),
                            cleanMedia,
                            safeRub,
                            safeCoins,
                            safeStars,
                            safeDiscount,
                            safeMaxQty,
                            safeExpiresMs,
                            safePublishAt,
                            bgId,
                            actor.id
                        )
                    )
                } else {
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                        SET title_txt = $1,
                            kind_tag = $2,
                            is_animated = $3,
                            is_limited = $4,
                            price_rub = $5,
                            price_coins = $6,
                            price_stars = $7,
                            discount_pct = $8,
                            max_qty = $9,
                            expires_ms = $10,
                            publish_at_ms = $11
                        WHERE bg_uid = $12
                        RETURNING $BG_SELECT_COLS,
                                  EXISTS (SELECT 1 FROM ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub WHERE ub.bg_uid = ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}.bg_uid AND ub.owner_uid = $13) AS is_owned;
                        """.trimIndent(),
                        listOf(
                            cleanTitle.take(150),
                            legacyKind.name,
                            isAnimated,
                            isLimited,
                            safeRub,
                            safeCoins,
                            safeStars,
                            safeDiscount,
                            safeMaxQty,
                            safeExpiresMs,
                            safePublishAt,
                            bgId,
                            actor.id
                        )
                    )
                }
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Фон не найден в магазине")
                mapRowToBackground(row)
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Ошибка обновления фона: $err", t))
        }
    }

    /**
     * Soft-hides or restores a background on the public storefront without ever revoking
     * ownership from users who already bought or received it.
     */
    suspend fun adminSetBackgroundVisibility(
        actor: User,
        bgId: Int,
        isActive: Boolean
    ): Result<ProfileBackgroundItem> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        if (bgId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный ID фона"))
        }
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                    SET is_active = $1
                    WHERE bg_uid = $2
                    RETURNING $BG_SELECT_COLS,
                              EXISTS (SELECT 1 FROM ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub WHERE ub.bg_uid = ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}.bg_uid AND ub.owner_uid = $3) AS is_owned;
                    """.trimIndent(),
                    listOf(isActive, bgId, actor.id)
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Фон не найден в магазине")
                mapRowToBackground(row)
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Ошибка изменения видимости фона: $err", t))
        }
    }

    suspend fun adminDeleteBackground(actor: User, bgId: Int): Result<Unit> =
        adminSetBackgroundVisibility(actor, bgId, isActive = false).map { Unit }

    suspend fun adminGrantBackgroundToUser(
        actor: User,
        targetUserId: Int,
        bgId: Int
    ): Result<ProfileBackgroundItem> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Выдача фонов доступна только главному администратору"))
        }
        if (targetUserId <= 0 || bgId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректные параметры выдачи"))
        }
        try {
            val grantedBg = PostgresDbManager.withDbConnection { client ->
                client.simpleQuery("BEGIN")
                try {
                    val bgRes = client.execute(
                        """
                        SELECT $BG_SELECT_COLS, FALSE AS is_owned
                        FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                        WHERE bg_uid = $1
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(bgId)
                    )
                    val bgRow = bgRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Фон #$bgId не найден")
                    val bg = mapRowToBackground(bgRow)

                    val userRes = client.execute(
                        "SELECT rec_uid FROM ${PostgresDbManager.TBL_USERS} WHERE rec_uid = $1 LIMIT 1;",
                        listOf(targetUserId)
                    )
                    if (userRes.rows.isEmpty()) {
                        throw IllegalStateException("Пользователь #$targetUserId не найден")
                    }

                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_USER_BACKGROUNDS} (owner_uid, bg_uid, granted_via)
                        VALUES ($1, $2, 'ADMIN')
                        ON CONFLICT (owner_uid, bg_uid) DO NOTHING;
                        """.trimIndent(),
                        listOf(targetUserId, bgId)
                    )

                    PostgresDbManager.insertUserNotice(
                        client = client,
                        targetUserId = targetUserId,
                        type = UserNoticeType.COIN_PURCHASE_REWARD,
                        title = "Вам выдан фон «${bg.title}»!",
                        message = "Администратор подарил вам фон профиля «${bg.title}». Вы можете надеть и настроить его в разделе «Фоны».",
                        reason = "",
                        issuerName = actor.fullName.ifBlank { actor.login }
                    )

                    client.simpleQuery("COMMIT")
                    bg
                } catch (inner: Throwable) {
                    try {
                        client.simpleQuery("ROLLBACK")
                    } catch (_: Throwable) {
                    }
                    throw inner
                }
            }
            Result.success(grantedBg)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось выдать фон: $err", t))
        }
    }

    suspend fun getShopBackgroundCatalog(
        viewerUserId: Int,
        includeInactive: Boolean = false
    ): List<ProfileBackgroundItem> = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        try {
            PostgresDbManager.withDbConnection { client ->
                val sql = if (includeInactive) {
                    """
                    SELECT $BG_B_SELECT_COLS,
                           (ub.bg_uid IS NOT NULL) AS is_owned
                    FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS} b
                    LEFT JOIN ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub
                        ON ub.bg_uid = b.bg_uid AND ub.owner_uid = $1
                    ORDER BY
                        (ub.bg_uid IS NOT NULL) DESC,
                        CASE WHEN COALESCE(b.is_limited, FALSE) OR b.kind_tag = 'LIMITED' THEN 0 ELSE 1 END ASC,
                        b.bg_uid DESC;
                    """.trimIndent()
                } else {
                    """
                    SELECT $BG_B_SELECT_COLS,
                           (ub.bg_uid IS NOT NULL) AS is_owned
                    FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS} b
                    LEFT JOIN ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub
                        ON ub.bg_uid = b.bg_uid AND ub.owner_uid = $1
                    WHERE (COALESCE(b.is_active, TRUE) = TRUE AND (b.publish_at_ms IS NULL OR b.publish_at_ms <= $2))
                       OR ub.bg_uid IS NOT NULL
                    ORDER BY
                        (ub.bg_uid IS NOT NULL) DESC,
                        CASE WHEN COALESCE(b.is_limited, FALSE) OR b.kind_tag = 'LIMITED' THEN 0 ELSE 1 END ASC,
                        b.bg_uid DESC;
                    """.trimIndent()
                }
                val params = if (includeInactive) {
                    listOf(viewerUserId.coerceAtLeast(0))
                } else {
                    listOf(viewerUserId.coerceAtLeast(0), nowMs)
                }
                client.execute(sql, params).rows.map { mapRowToBackground(it) }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun getBackgroundById(bgId: Int, viewerUserId: Int = 0): ProfileBackgroundItem? = withContext(Dispatchers.IO) {
        if (bgId <= 0) return@withContext null
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT $BG_B_SELECT_COLS,
                           (ub.bg_uid IS NOT NULL) AS is_owned
                    FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS} b
                    LEFT JOIN ${PostgresDbManager.TBL_USER_BACKGROUNDS} ub
                        ON ub.bg_uid = b.bg_uid AND ub.owner_uid = $2
                    WHERE b.bg_uid = $1
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(bgId, viewerUserId.coerceAtLeast(0))
                )
                res.rows.firstOrNull()?.let { mapRowToBackground(it) }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            null
        }
    }

    suspend fun buyBackgroundWithCoins(
        userId: Int,
        bgId: Int
    ): Result<Pair<User, ProfileBackgroundItem>> = withContext(Dispatchers.IO) {
        if (userId <= 0 || bgId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректные параметры покупки"))
        }
        val nowMs = System.currentTimeMillis()
        try {
            val outcome = PostgresDbManager.withDbConnection { client ->
                client.simpleQuery("BEGIN")
                try {
                    val bgRes = client.execute(
                        """
                        SELECT $BG_SELECT_COLS, FALSE AS is_owned
                        FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                        WHERE bg_uid = $1
                        FOR UPDATE;
                        """.trimIndent(),
                        listOf(bgId)
                    )
                    val bgRow = bgRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Фон не найден в магазине")
                    val bg = mapRowToBackground(bgRow)
                    if (!bg.isActive || !bg.isPublishedNow(nowMs)) {
                        throw IllegalStateException("Этот фон пока недоступен или снят с продажи")
                    }
                    val effectivePriceCoins = bg.effectiveCoinsPrice()
                    if (!bg.supportsCoinPurchase() || effectivePriceCoins <= 0) {
                        throw IllegalStateException("Этот фон не продаётся за монеты")
                    }
                    if (bg.isLimited() && bg.isExpired(nowMs)) {
                        throw IllegalStateException("Время продажи лимитного фона истекло")
                    }
                    if (bg.isLimited() && bg.isSoldOut()) {
                        throw IllegalStateException("Лимитный тираж фона уже раскуплен")
                    }

                    val ownedRes = client.execute(
                        "SELECT 1 FROM ${PostgresDbManager.TBL_USER_BACKGROUNDS} WHERE owner_uid = $1 AND bg_uid = $2 LIMIT 1;",
                        listOf(userId, bgId)
                    )
                    if (ownedRes.rows.isNotEmpty()) {
                        throw IllegalStateException("Этот фон уже есть в вашей коллекции")
                    }

                    val debitRes = client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_USERS}
                        SET vault_tokens = vault_tokens - $1
                        WHERE rec_uid = $2 AND vault_tokens >= $1
                        RETURNING ${PostgresDbManager.USER_SELECT_COLS};
                        """.trimIndent(),
                        listOf(effectivePriceCoins, userId)
                    )
                    val userRow = debitRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Недостаточно монет (требуется $effectivePriceCoins)")

                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_USER_BACKGROUNDS} (owner_uid, bg_uid, granted_via)
                        VALUES ($1, $2, 'COINS');
                        """.trimIndent(),
                        listOf(userId, bgId)
                    )
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                        SET sold_count = COALESCE(sold_count, 0) + 1,
                            spent_coins = COALESCE(spent_coins, 0) + $2
                        WHERE bg_uid = $1;
                        """.trimIndent(),
                        listOf(bgId, effectivePriceCoins)
                    )
                    PostgresDbManager.insertUserNotice(
                        client = client,
                        targetUserId = userId,
                        type = UserNoticeType.COIN_PURCHASE_REWARD,
                        title = "Фон «${bg.title}» приобретён!",
                        message = "Списано $effectivePriceCoins монет. Вы можете выбрать этот фон и настроить обрезку в разделе «Фоны».",
                        reason = "",
                        issuerName = "Магазин GDZai"
                    )

                    val user = PostgresDbManager.mapUserRow(userRow).also { PostgresDbManager.cacheUserInMemory(it) }
                    val updatedBg = bg.copy(
                        isOwned = true,
                        soldCount = bg.soldCount + 1,
                        spentCoins = bg.spentCoins + effectivePriceCoins
                    )
                    client.simpleQuery("COMMIT")
                    Pair(user, updatedBg)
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
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось купить фон: $err", t))
        }
    }

    suspend fun equipProfileBackground(
        userId: Int,
        bgId: Int,
        cropsJson: String
    ): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0 || bgId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный фон"))
        }
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val ownRes = client.execute(
                    "SELECT 1 FROM ${PostgresDbManager.TBL_USER_BACKGROUNDS} WHERE owner_uid = $1 AND bg_uid = $2 LIMIT 1;",
                    listOf(userId, bgId)
                )
                if (ownRes.rows.isEmpty()) {
                    throw IllegalStateException("Сначала приобретите этот фон")
                }
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_USERS}
                    SET active_bg_id = $1,
                        bg_crops_json = $2
                    WHERE rec_uid = $3
                    RETURNING ${PostgresDbManager.USER_SELECT_COLS};
                    """.trimIndent(),
                    listOf(bgId, cropsJson.trim(), userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                PostgresDbManager.mapUserRow(row).also { PostgresDbManager.cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось установить фон: $err", t))
        }
    }

    suspend fun unequipProfileBackground(userId: Int): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalArgumentException("Некорректный пользователь"))
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_USERS}
                    SET active_bg_id = 0
                    WHERE rec_uid = $1
                    RETURNING ${PostgresDbManager.USER_SELECT_COLS};
                    """.trimIndent(),
                    listOf(userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                PostgresDbManager.mapUserRow(row).also { PostgresDbManager.cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось снять фон: $err", t))
        }
    }

    suspend fun updateBackgroundCrops(userId: Int, cropsJson: String): Result<User> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext Result.failure(IllegalArgumentException("Некорректный пользователь"))
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_USERS}
                    SET bg_crops_json = $1
                    WHERE rec_uid = $2
                    RETURNING ${PostgresDbManager.USER_SELECT_COLS};
                    """.trimIndent(),
                    listOf(cropsJson.trim(), userId)
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Профиль не найден")
                PostgresDbManager.mapUserRow(row).also { PostgresDbManager.cacheUserInMemory(it) }
            }
            Result.success(updated)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось сохранить настройки обрезки: $err", t))
        }
    }

    /**
     * Called inside PostgresDbManager.confirmCryptoOrderPayment transaction.
     */
    internal fun grantBackgroundFromTonOrderInternal(
        client: PgWireClient,
        userId: Int,
        bgId: Int,
        expectedRub: Double = 0.0
    ): String {
        val bgRes = client.execute(
            """
            SELECT title_txt
            FROM ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
            WHERE bg_uid = $1
            FOR UPDATE;
            """.trimIndent(),
            listOf(bgId)
        )
        val bgTitle = bgRes.rows.firstOrNull()?.getString("title_txt")
            ?: throw IllegalStateException("Фон #$bgId не найден")

        val insRes = client.execute(
            """
            INSERT INTO ${PostgresDbManager.TBL_USER_BACKGROUNDS} (owner_uid, bg_uid, granted_via)
            VALUES ($1, $2, 'TON_GRAM')
            ON CONFLICT (owner_uid, bg_uid) DO NOTHING
            RETURNING bg_uid;
            """.trimIndent(),
            listOf(userId, bgId)
        )
        val safeEarned = expectedRub.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        if (insRes.rows.isNotEmpty()) {
            client.execute(
                """
                UPDATE ${PostgresDbManager.TBL_SHOP_BACKGROUNDS}
                SET sold_count = COALESCE(sold_count, 0) + 1,
                    earned_rub = COALESCE(earned_rub, 0) + $2
                WHERE bg_uid = $1;
                """.trimIndent(),
                listOf(bgId, safeEarned)
            )
        }
        return bgTitle
    }
}

