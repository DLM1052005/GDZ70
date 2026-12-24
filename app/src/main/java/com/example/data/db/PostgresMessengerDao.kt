package com.example.data.db

import com.example.data.model.BlockedUserSummary
import com.example.data.model.ChatCoinEconomics
import com.example.data.model.ChatMember
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageEditRecord
import com.example.data.model.ChatMessageKind
import com.example.data.model.ChatMessageReactionSummary
import com.example.data.model.ChatPaymentRequest
import com.example.data.model.ChatRoom
import com.example.data.model.ChatRoomKind
import com.example.data.model.GroupModeratorPermissions
import com.example.data.model.GroupRole
import com.example.data.model.GroupSettings
import com.example.data.model.MessagePrivacyPolicy
import com.example.data.model.OnlinePrivacyPolicy
import com.example.data.model.TonConstants
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PostgresMessengerDao {

    suspend fun searchUsersByHandle(currentUserId: Int, rawQuery: String): List<User> = withContext(Dispatchers.IO) {
        val clean = rawQuery.trim().removePrefix("@").lowercase()
        if (clean.length < 3) return@withContext emptyList()
        val pattern = "%$clean%"
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT ${PostgresDbManager.USER_SELECT_COLS}
                    FROM ${PostgresDbManager.TBL_USERS}
                    WHERE rec_uid <> $1
                      AND (
                        LOWER(entry_tag) LIKE $2
                        OR LOWER(title_first || ' ' || title_last) LIKE $2
                      )
                    ORDER BY
                      CASE WHEN LOWER(entry_tag) = $3 THEN 0 ELSE 1 END ASC,
                      rec_uid ASC
                    LIMIT 40;
                    """.trimIndent(),
                    listOf(currentUserId, pattern, clean)
                )
                res.rows.map { row ->
                    val u = PostgresDbManager.mapUserRow(row)
                    if (u.id != currentUserId && u.effectiveOnlinePrivacy() == OnlinePrivacyPolicy.NOBODY) {
                        u.copy(isOnlineNow = false, lastSeenAt = "")
                    } else {
                        u
                    }
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun getUserByIdForViewer(viewerId: Int, targetUserId: Int): User? = withContext(Dispatchers.IO) {
        if (targetUserId <= 0) return@withContext null
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT ${PostgresDbManager.USER_SELECT_COLS}
                    FROM ${PostgresDbManager.TBL_USERS}
                    WHERE rec_uid = $1
                    LIMIT 1;
                    """.trimIndent(),
                    listOf(targetUserId)
                )
                val u = res.rows.firstOrNull()?.let { PostgresDbManager.mapUserRow(it) } ?: return@withDbConnection null
                if (viewerId != targetUserId && u.effectiveOnlinePrivacy() == OnlinePrivacyPolicy.NOBODY) {
                    u.copy(isOnlineNow = false, lastSeenAt = "")
                } else {
                    u
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            null
        }
    }

    suspend fun blockUser(blockerId: Int, blockedUserId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (blockerId <= 0 || blockedUserId <= 0 || blockerId == blockedUserId) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный пользователь"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_USER_BLOCKS} (blocker_uid, blocked_uid)
                    VALUES ($1, $2)
                    ON CONFLICT (blocker_uid, blocked_uid) DO NOTHING;
                    """.trimIndent(),
                    listOf(blockerId, blockedUserId)
                )
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось заблокировать пользователя: $err", t))
        }
    }

    suspend fun unblockUser(blockerId: Int, blockedUserId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (blockerId <= 0 || blockedUserId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректный пользователь"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    "DELETE FROM ${PostgresDbManager.TBL_USER_BLOCKS} WHERE blocker_uid = $1 AND blocked_uid = $2;",
                    listOf(blockerId, blockedUserId)
                )
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось разблокировать пользователя: $err", t))
        }
    }

    suspend fun getBlockedUsers(blockerId: Int): List<BlockedUserSummary> = withContext(Dispatchers.IO) {
        if (blockerId <= 0) return@withContext emptyList()
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT u.rec_uid, u.entry_tag,
                           COALESCE(NULLIF(TRIM(u.title_first || ' ' || u.title_last), ''), u.entry_tag, '') AS full_name,
                           COALESCE(u.avatar_accent, 'cyan') AS avatar_accent,
                           COALESCE(u.avatar_b64, '') AS avatar_b64,
                           COALESCE(b.created_stamp::TEXT, '') AS blocked_at
                    FROM ${PostgresDbManager.TBL_USER_BLOCKS} b
                    INNER JOIN ${PostgresDbManager.TBL_USERS} u ON u.rec_uid = b.blocked_uid
                    WHERE b.blocker_uid = $1
                    ORDER BY b.created_stamp DESC, u.rec_uid DESC;
                    """.trimIndent(),
                    listOf(blockerId)
                )
                res.rows.map { row ->
                    BlockedUserSummary(
                        userId = row.getInt("rec_uid", 0),
                        login = row.getString("entry_tag") ?: "",
                        fullName = row.getString("full_name") ?: "",
                        avatarAccent = (row.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
                        avatarBase64 = row.getString("avatar_b64") ?: "",
                        blockedAt = row.getString("blocked_at") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun isUserBlockedByMe(meId: Int, otherId: Int): Boolean = withContext(Dispatchers.IO) {
        if (meId <= 0 || otherId <= 0 || meId == otherId) return@withContext false
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    "SELECT 1 FROM ${PostgresDbManager.TBL_USER_BLOCKS} WHERE blocker_uid = $1 AND blocked_uid = $2 LIMIT 1;",
                    listOf(meId, otherId)
                ).rows.isNotEmpty()
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun checkDirectMessagingAllowedInternal(
        client: PgWireClient,
        senderId: Int,
        recipientId: Int
    ) {
        val blockRows = client.execute(
            """
            SELECT blocker_uid, blocked_uid
            FROM ${PostgresDbManager.TBL_USER_BLOCKS}
            WHERE (blocker_uid = $1 AND blocked_uid = $2)
               OR (blocker_uid = $2 AND blocked_uid = $1);
            """.trimIndent(),
            listOf(senderId, recipientId)
        ).rows
        if (blockRows.any { it.getInt("blocker_uid", 0) == recipientId }) {
            throw IllegalStateException("Вы находитесь в чёрном списке этого пользователя")
        }
        if (blockRows.any { it.getInt("blocker_uid", 0) == senderId }) {
            throw IllegalStateException("Вы добавили этого пользователя в чёрный список")
        }

        val usersRes = client.execute(
            """
            SELECT rec_uid, COALESCE(cohort_code, '') AS cohort_code, COALESCE(privacy_messages, 'EVERYONE') AS privacy_messages
            FROM ${PostgresDbManager.TBL_USERS}
            WHERE rec_uid IN ($1, $2);
            """.trimIndent(),
            listOf(senderId, recipientId)
        ).rows
        val senderRow = usersRes.firstOrNull { it.getInt("rec_uid", 0) == senderId }
        val peerRow = usersRes.firstOrNull { it.getInt("rec_uid", 0) == recipientId } ?: return
        val peerPrivacy = MessagePrivacyPolicy.fromString(peerRow.getString("privacy_messages"))
        when (peerPrivacy) {
            MessagePrivacyPolicy.EVERYONE -> Unit
            MessagePrivacyPolicy.NOBODY -> {
                throw IllegalStateException("Пользователь запретил отправку ему личных сообщений в настройках конфиденциальности")
            }
            MessagePrivacyPolicy.CLASSMATES_AND_GROUPS -> {
                val senderClass = (senderRow?.getString("cohort_code") ?: "").trim()
                val peerClass = (peerRow.getString("cohort_code") ?: "").trim()
                val sameClass = senderClass.isNotBlank() && senderClass.equals(peerClass, ignoreCase = true)
                if (!sameClass) {
                    val sharedGroup = client.execute(
                        """
                        SELECT 1
                        FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} cm1
                        INNER JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} cm2 ON cm2.room_uid = cm1.room_uid
                        INNER JOIN ${PostgresDbManager.TBL_CHAT_ROOMS} r ON r.room_uid = cm1.room_uid
                        WHERE cm1.member_uid = $1
                          AND cm2.member_uid = $2
                          AND r.kind_tag IN ('GROUP', 'GEO_GROUP')
                          AND COALESCE(cm1.is_ghost_member, FALSE) = FALSE
                          AND COALESCE(cm2.is_ghost_member, FALSE) = FALSE
                          AND COALESCE(cm1.is_banned_in_group, FALSE) = FALSE
                          AND COALESCE(cm2.is_banned_in_group, FALSE) = FALSE
                        LIMIT 1;
                        """.trimIndent(),
                        listOf(senderId, recipientId)
                    ).rows.isNotEmpty()
                    if (!sharedGroup) {
                        throw IllegalStateException("Пользователь принимает сообщения только от одноклассников и участников общих групп")
                    }
                }
            }
        }
    }

    suspend fun getUserRooms(userId: Int, includeDeletedPreview: Boolean = false): List<ChatRoom> = withContext(Dispatchers.IO) {
        if (userId <= 0) return@withContext emptyList()
        val deletedClause = if (includeDeletedPreview) "" else "AND m.is_deleted = FALSE"
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val sql = """
                    SELECT
                        r.room_uid,
                        r.kind_tag,
                        r.title_txt,
                        COALESCE(r.description_txt, '') AS description_txt,
                        COALESCE(r.avatar_b64, '') AS room_avatar_b64,
                        COALESCE(r.settings_json, '') AS settings_json,
                        COALESCE(r.pinned_msg_uid, 0) AS pinned_msg_uid,
                        COALESCE(
                            CASE
                                WHEN pm.msg_uid IS NULL OR pm.is_deleted THEN ''
                                WHEN pm.kind_tag = 'IMAGE' THEN '📷 Фото'
                                WHEN pm.kind_tag = 'VOICE' THEN '🎤 Голосовое'
                                WHEN pm.kind_tag = 'SHARED_MATERIAL' THEN '📚 ' || COALESCE(pm.shared_mat_title, 'Материал')
                                WHEN pm.kind_tag = 'SHARED_AI_CHAT' THEN '🤖 ИИ-чат: ' || COALESCE(pm.shared_ai_title, 'Диалог')
                                WHEN pm.kind_tag = 'PAYMENT_REQUEST' THEN '🧾 Чек: ' || COALESCE(NULLIF(pm.text_body, ''), 'Запрос оплаты')
                                ELSE pm.text_body
                            END,
                            ''
                        ) AS pinned_preview,
                        COALESCE(NULLIF(TRIM(pu.title_first || ' ' || pu.title_last), ''), pu.entry_tag, '') AS pinned_sender_name,
                        r.creator_uid,
                        r.avatar_accent,
                        r.updated_stamp,
                        COALESCE(my_m.last_read_msg_uid, 0) AS my_last_read_msg_uid,
                        (
                            SELECT COUNT(*)
                            FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} mc
                            WHERE mc.room_uid = r.room_uid
                              AND COALESCE(mc.is_ghost_member, FALSE) = FALSE
                              AND COALESCE(mc.is_banned_in_group, FALSE) = FALSE
                        ) AS members_cnt,
                        (
                            SELECT COUNT(*)
                            FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} mu
                            WHERE mu.room_uid = r.room_uid
                              AND mu.is_deleted = FALSE
                              AND mu.sender_uid <> $1
                              AND mu.msg_uid > COALESCE(my_m.last_read_msg_uid, 0)
                        ) AS unread_cnt,
                        COALESCE(
                            (SELECT CASE
                                WHEN m.is_deleted THEN '🗑 [Удалено] ' || COALESCE(NULLIF(m.text_body, ''), m.kind_tag)
                                WHEN m.kind_tag = 'IMAGE' THEN '📷 Фото'
                                WHEN m.kind_tag = 'VOICE' THEN '🎤 Голосовое (' || COALESCE(m.voice_sec, 0) || ' с)'
                                WHEN m.kind_tag = 'SHARED_MATERIAL' THEN '📚 ' || COALESCE(m.shared_mat_title, 'Материал')
                                WHEN m.kind_tag = 'SHARED_AI_CHAT' THEN '🤖 ИИ-чат: ' || COALESCE(m.shared_ai_title, 'Диалог')
                                WHEN m.kind_tag = 'PAYMENT_REQUEST' THEN '🧾 Чек: ' || COALESCE(NULLIF(m.text_body, ''), 'Запрос оплаты')
                                ELSE m.text_body
                             END
                             FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} m
                             WHERE m.room_uid = r.room_uid $deletedClause
                             ORDER BY m.msg_uid DESC LIMIT 1),
                            ''
                        ) AS last_preview,
                        COALESCE(
                            (SELECT m.created_stamp::TEXT FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} m
                             WHERE m.room_uid = r.room_uid $deletedClause
                             ORDER BY m.msg_uid DESC LIMIT 1),
                            r.updated_stamp::TEXT
                        ) AS last_msg_stamp,
                        peer.rec_uid AS peer_uid,
                        COALESCE(TRIM(peer.title_first || ' ' || peer.title_last), '') AS peer_fullname,
                        COALESCE(peer.entry_tag, '') AS peer_login,
                        COALESCE(peer.chat_username, '') AS peer_chat_username,
                        COALESCE(peer.cohort_code, '') AS peer_class,
                        COALESCE(peer.rank_badge, 'STUDENT') AS peer_role,
                        (COALESCE(peer.vip_flag, FALSE) AND (peer.premium_until_ms IS NULL OR peer.premium_until_ms > (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT)) AS peer_vip,
                        COALESCE(peer.nick_color_1, '') AS peer_nick_color_1,
                        COALESCE(peer.nick_color_2, '') AS peer_nick_color_2,
                        COALESCE(peer.profile_bio, '') AS peer_bio,
                        COALESCE(peer.avatar_accent, 'cyan') AS peer_accent,
                        COALESCE(peer.avatar_b64, '') AS peer_avatar_b64,
                        COALESCE(peer.hide_role_prefix, FALSE) AS peer_hide_role_prefix,
                        peer.last_seen_at AS peer_last_seen,
                        COALESCE(peer.privacy_online, 'EVERYONE') AS peer_privacy_online,
                        COALESCE(peer.active_bg_id, 0) AS peer_active_bg_id,
                        COALESCE(peer.bg_crops_json, '') AS peer_bg_crops_json,
                        (peer.rec_uid IS NOT NULL AND COALESCE(peer.online_flag, FALSE) AND peer.last_seen_at IS NOT NULL AND peer.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '75 seconds') AS peer_online
                    FROM ${PostgresDbManager.TBL_CHAT_ROOMS} r
                    INNER JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} my_m
                        ON my_m.room_uid = r.room_uid AND my_m.member_uid = $1
                    LEFT JOIN ${PostgresDbManager.TBL_CHAT_MESSAGES} pm
                        ON pm.msg_uid = r.pinned_msg_uid AND pm.room_uid = r.room_uid
                    LEFT JOIN ${PostgresDbManager.TBL_USERS} pu
                        ON pu.rec_uid = pm.sender_uid
                    LEFT JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} peer_m
                        ON r.kind_tag = 'DIRECT' AND peer_m.room_uid = r.room_uid AND peer_m.member_uid <> $1
                    LEFT JOIN ${PostgresDbManager.TBL_USERS} peer
                        ON peer.rec_uid = peer_m.member_uid
                    ORDER BY last_msg_stamp DESC, r.room_uid DESC;
                """.trimIndent()
                client.execute(sql, listOf(userId)).rows.map { row ->
                    val kind = ChatRoomKind.fromString(row.getString("kind_tag"))
                    val hidePeerOnline = OnlinePrivacyPolicy.fromString(row.getString("peer_privacy_online")) == OnlinePrivacyPolicy.NOBODY
                    ChatRoom(
                        id = row.getInt("room_uid", 0),
                        kind = kind,
                        title = row.getString("title_txt") ?: "",
                        description = row.getString("description_txt") ?: "",
                        avatarBase64 = row.getString("room_avatar_b64") ?: "",
                        creatorId = row.getInt("creator_uid", 0),
                        avatarAccent = (row.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
                        settingsJson = row.getString("settings_json") ?: "",
                        pinnedMessageId = row.getInt("pinned_msg_uid", 0),
                        pinnedMessagePreview = row.getString("pinned_preview") ?: "",
                        pinnedMessageSenderName = row.getString("pinned_sender_name") ?: "",
                        lastMessagePreview = row.getString("last_preview") ?: "",
                        lastMessageAt = row.getString("last_msg_stamp") ?: "",
                        peerUserId = row.getInt("peer_uid", 0),
                        peerFullName = row.getString("peer_fullname") ?: "",
                        peerLogin = row.getString("peer_login") ?: "",
                        peerChatUsername = row.getString("peer_chat_username") ?: "",
                        peerClass = row.getString("peer_class") ?: "",
                        peerRole = UserRole.fromString(row.getString("peer_role") ?: "STUDENT"),
                        peerIsPremium = row.getBoolean("peer_vip", false),
                        peerNickColor1 = row.getString("peer_nick_color_1") ?: "",
                        peerNickColor2 = row.getString("peer_nick_color_2") ?: "",
                        peerBio = row.getString("peer_bio") ?: "",
                        peerAvatarAccent = (row.getString("peer_accent") ?: "cyan").ifBlank { "cyan" },
                        peerAvatarBase64 = row.getString("peer_avatar_b64") ?: "",
                        peerHideRolePrefix = row.getBoolean("peer_hide_role_prefix", false),
                        peerIsOnline = if (hidePeerOnline) false else row.getBoolean("peer_online", false),
                        peerLastSeenAt = if (hidePeerOnline) "" else (row.getString("peer_last_seen") ?: ""),
                        peerActiveBackgroundId = row.getInt("peer_active_bg_id", 0),
                        peerBgCropsJson = row.getString("peer_bg_crops_json") ?: "",
                        membersCount = row.getInt("members_cnt", 1),
                        unreadCount = row.getInt("unread_cnt", 0),
                        myLastReadMsgId = row.getInt("my_last_read_msg_uid", 0)
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun getAllUserRoomsForAdmin(actor: User, targetUserId: Int): List<ChatRoom> {
        if (!actor.isAdmin || targetUserId <= 0) return emptyList()
        return getUserRooms(targetUserId, includeDeletedPreview = true)
    }

    suspend fun getAllGroupRoomsForAdmin(actor: User): List<ChatRoom> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) return@withContext emptyList()
        try {
            PostgresDbManager.withDbConnection { client ->
                val sql = """
                    SELECT
                        r.room_uid, r.kind_tag, r.title_txt,
                        COALESCE(r.description_txt, '') AS description_txt,
                        COALESCE(r.avatar_b64, '') AS room_avatar_b64,
                        COALESCE(r.settings_json, '') AS settings_json,
                        COALESCE(r.pinned_msg_uid, 0) AS pinned_msg_uid,
                        r.creator_uid, r.avatar_accent, r.updated_stamp,
                        (SELECT COUNT(*) FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} mc WHERE mc.room_uid = r.room_uid AND COALESCE(mc.is_ghost_member, FALSE) = FALSE AND COALESCE(mc.is_banned_in_group, FALSE) = FALSE) AS members_cnt
                    FROM ${PostgresDbManager.TBL_CHAT_ROOMS} r
                    WHERE r.kind_tag IN ('GROUP', 'GEO_GROUP')
                    ORDER BY r.updated_stamp DESC, r.room_uid DESC
                    LIMIT 100;
                """.trimIndent()
                client.execute(sql).rows.map { row ->
                    ChatRoom(
                        id = row.getInt("room_uid", 0),
                        kind = ChatRoomKind.fromString(row.getString("kind_tag")),
                        title = row.getString("title_txt") ?: "",
                        description = row.getString("description_txt") ?: "",
                        avatarBase64 = row.getString("room_avatar_b64") ?: "",
                        creatorId = row.getInt("creator_uid", 0),
                        avatarAccent = (row.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
                        settingsJson = row.getString("settings_json") ?: "",
                        pinnedMessageId = row.getInt("pinned_msg_uid", 0),
                        lastMessageAt = row.getString("updated_stamp") ?: "",
                        membersCount = row.getInt("members_cnt", 1)
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun openOrCreateDirectRoom(currentUser: User, peerUser: User): Result<ChatRoom> = withContext(Dispatchers.IO) {
        if (currentUser.id <= 0 || peerUser.id <= 0 || currentUser.id == peerUser.id) {
            return@withContext Result.failure(IllegalStateException("Некорректный собеседник"))
        }
        val minId = minOf(currentUser.id, peerUser.id)
        val maxId = maxOf(currentUser.id, peerUser.id)
        val directKey = "${minId}_$maxId"
        try {
            val roomId = PostgresDbManager.withDbConnection { client ->
                val existingRoom = client.execute(
                    "SELECT room_uid FROM ${PostgresDbManager.TBL_CHAT_ROOMS} WHERE direct_key = $1 LIMIT 1;",
                    listOf(directKey)
                ).rows.firstOrNull()?.getInt("room_uid", 0) ?: 0
                if (existingRoom <= 0) {
                    checkDirectMessagingAllowedInternal(client, currentUser.id, peerUser.id)
                }
                val res = client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_ROOMS} (kind_tag, title_txt, creator_uid, avatar_accent, direct_key)
                    VALUES ('DIRECT', '', $1, $2, $3)
                    ON CONFLICT (direct_key) DO UPDATE SET updated_stamp = CURRENT_TIMESTAMP
                    RETURNING room_uid;
                    """.trimIndent(),
                    listOf(currentUser.id, peerUser.avatarAccent, directKey)
                )
                val rId = res.rows.firstOrNull()?.getInt("room_uid", 0)
                    ?: throw IllegalStateException("Не удалось создать личный чат")
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (room_uid, member_uid, is_group_admin)
                    VALUES ($1, $2, TRUE), ($1, $3, TRUE)
                    ON CONFLICT (room_uid, member_uid) DO NOTHING;
                    """.trimIndent(),
                    listOf(rId, currentUser.id, peerUser.id)
                )
                rId
            }
            val hidePeerOnline = peerUser.effectiveOnlinePrivacy() == OnlinePrivacyPolicy.NOBODY
            val loaded = getUserRooms(currentUser.id).firstOrNull { it.id == roomId }
                ?: ChatRoom(
                    id = roomId,
                    kind = ChatRoomKind.DIRECT,
                    creatorId = currentUser.id,
                    peerUserId = peerUser.id,
                    peerFullName = peerUser.fullName,
                    peerLogin = peerUser.login,
                    peerChatUsername = peerUser.chatUsername,
                    peerClass = peerUser.schoolClass,
                    peerRole = peerUser.role,
                    peerIsPremium = peerUser.hasActivePremium(),
                    peerNickColor1 = peerUser.nickColor1,
                    peerNickColor2 = peerUser.nickColor2,
                    peerBio = peerUser.bio,
                    peerAvatarAccent = peerUser.avatarAccent,
                    peerAvatarBase64 = peerUser.avatarBase64,
                    peerHideRolePrefix = peerUser.hideRolePrefix,
                    peerIsOnline = if (hidePeerOnline) false else peerUser.isOnlineNow,
                    peerLastSeenAt = if (hidePeerOnline) "" else peerUser.lastSeenAt,
                    peerActiveBackgroundId = peerUser.activeBackgroundId,
                    peerBgCropsJson = peerUser.bgCropsJson,
                    membersCount = 2
                )
            Result.success(loaded)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось открыть чат: $err", t))
        }
    }

    suspend fun createGroupRoom(
        creator: User,
        title: String,
        memberIds: List<Int>,
        kind: ChatRoomKind = ChatRoomKind.GROUP,
        description: String = "",
        avatarBase64: String = ""
    ): Result<ChatRoom> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            return@withContext Result.failure(IllegalStateException("Введите название группы (от 2 символов)"))
        }
        val effectiveKind = ChatRoomKind.GROUP
        val defaultSettingsJson = GroupSettings().toJson()
        val creatorName = creator.fullName.ifBlank { creator.login }
        try {
            val roomId = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_ROOMS} (
                        kind_tag, title_txt, description_txt, avatar_b64, settings_json, creator_uid, avatar_accent, direct_key
                    )
                    VALUES ($1, $2, $3, $4, $5, $6, $7, NULL)
                    RETURNING room_uid;
                    """.trimIndent(),
                    listOf(
                        effectiveKind.name,
                        cleanTitle.take(150),
                        description.trim().take(1000),
                        avatarBase64.trim(),
                        defaultSettingsJson,
                        creator.id,
                        creator.avatarAccent
                    )
                )
                val rId = res.rows.firstOrNull()?.getInt("room_uid", 0)
                    ?: throw IllegalStateException("Не удалось создать группу")
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (
                        room_uid, member_uid, is_group_admin, group_role, geo_share_enabled
                    )
                    VALUES ($1, $2, TRUE, 'CREATOR', FALSE)
                    ON CONFLICT (room_uid, member_uid) DO UPDATE
                    SET is_group_admin = TRUE, group_role = 'CREATOR', geo_share_enabled = FALSE;
                    """.trimIndent(),
                    listOf(rId, creator.id)
                )
                for (mId in memberIds.distinct().filter { it > 0 && it != creator.id }) {
                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (
                            room_uid, member_uid, is_group_admin, group_role, geo_share_enabled
                        )
                        VALUES ($1, $2, FALSE, 'MEMBER', FALSE)
                        ON CONFLICT (room_uid, member_uid) DO NOTHING;
                        """.trimIndent(),
                        listOf(rId, mId)
                    )
                    PostgresDbManager.insertUserNotice(
                        client = client,
                        targetUserId = mId,
                        type = UserNoticeType.GROUP_ADDED,
                        title = "Вас добавили в группу",
                        message = "Вы добавлены в групповой чат «$cleanTitle».",
                        reason = "",
                        issuerName = creatorName
                    )
                }
                rId
            }
            val loaded = getUserRooms(creator.id).firstOrNull { it.id == roomId }
                ?: ChatRoom(
                    id = roomId,
                    kind = effectiveKind,
                    title = cleanTitle,
                    description = description.trim(),
                    avatarBase64 = avatarBase64.trim(),
                    settingsJson = defaultSettingsJson,
                    creatorId = creator.id,
                    avatarAccent = creator.avatarAccent,
                    membersCount = memberIds.distinct().count { it > 0 && it != creator.id } + 1
                )
            Result.success(loaded)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось создать группу: $err", t))
        }
    }

    suspend fun getRoomMembers(
        roomId: Int,
        includeGhostMembers: Boolean = false,
        viewerUserId: Int = 0
    ): List<ChatMember> = withContext(Dispatchers.IO) {
        if (roomId <= 0) return@withContext emptyList()
        val ghostClause = if (includeGhostMembers) "" else "AND COALESCE(cm.is_ghost_member, FALSE) = FALSE"
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT
                        u.rec_uid, u.entry_tag, u.chat_username, u.title_first, u.title_last,
                        u.cohort_code, u.rank_badge,
                        (COALESCE(u.vip_flag, FALSE) AND (u.premium_until_ms IS NULL OR u.premium_until_ms > (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT)) AS is_prem_active,
                        COALESCE(u.nick_color_1, '') AS nick_color_1,
                        COALESCE(u.nick_color_2, '') AS nick_color_2,
                        u.profile_bio, u.avatar_accent,
                        COALESCE(u.avatar_b64, '') AS avatar_b64,
                        COALESCE(u.hide_role_prefix, FALSE) AS hide_role_prefix,
                        u.last_seen_at,
                        COALESCE(u.privacy_online, 'EVERYONE') AS privacy_online,
                        COALESCE(u.active_bg_id, 0) AS active_bg_id,
                        COALESCE(u.bg_crops_json, '') AS bg_crops_json,
                        (COALESCE(u.online_flag, FALSE) AND u.last_seen_at IS NOT NULL AND u.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '75 seconds') AS is_online_now,
                        u.last_gps_lat, u.last_gps_lon, u.last_gps_acc,
                        COALESCE(u.last_gps_stamp::TEXT, '') AS last_gps_stamp,
                        cm.is_group_admin,
                        COALESCE(cm.is_stealth_admin, FALSE) AS is_stealth_admin,
                        COALESCE(cm.is_ghost_member, FALSE) AS is_ghost_member,
                        COALESCE(NULLIF(cm.group_role, ''), CASE WHEN cm.is_group_admin THEN 'ADMIN' ELSE 'MEMBER' END) AS group_role,
                        COALESCE(cm.group_perms_json, '') AS group_perms_json,
                        cm.muted_until_ms,
                        COALESCE(cm.is_banned_in_group, FALSE) AS is_banned_in_group,
                        cm.banned_until_ms,
                        COALESCE(cm.ban_reason, '') AS ban_reason,
                        COALESCE(cm.geo_share_enabled, FALSE) AS geo_share_enabled,
                        COALESCE(cm.last_read_msg_uid, 0) AS last_read_msg_uid,
                        cm.last_read_stamp
                    FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} cm
                    INNER JOIN ${PostgresDbManager.TBL_USERS} u ON u.rec_uid = cm.member_uid
                    WHERE cm.room_uid = $1 $ghostClause
                    ORDER BY cm.is_group_admin DESC, u.title_first ASC;
                    """.trimIndent(),
                    listOf(roomId)
                )
                res.rows.map { row ->
                    val memberId = row.getInt("rec_uid", 0)
                    val isLegacyAdmin = row.getBoolean("is_group_admin", false)
                    val gRole = GroupRole.fromString(row.getString("group_role"), fallbackIsAdmin = isLegacyAdmin)
                    val hideOnline = viewerUserId > 0 &&
                        memberId != viewerUserId &&
                        OnlinePrivacyPolicy.fromString(row.getString("privacy_online")) == OnlinePrivacyPolicy.NOBODY
                    ChatMember(
                        userId = memberId,
                        login = row.getString("entry_tag") ?: "",
                        chatUsername = row.getString("chat_username") ?: "",
                        firstName = row.getString("title_first") ?: "",
                        lastName = row.getString("title_last") ?: "",
                        schoolClass = row.getString("cohort_code") ?: "",
                        role = UserRole.fromString(row.getString("rank_badge") ?: "STUDENT"),
                        isPremium = row.getBoolean("is_prem_active", false),
                        nickColor1 = row.getString("nick_color_1") ?: "",
                        nickColor2 = row.getString("nick_color_2") ?: "",
                        bio = row.getString("profile_bio") ?: "",
                        avatarAccent = (row.getString("avatar_accent") ?: "cyan").ifBlank { "cyan" },
                        avatarBase64 = row.getString("avatar_b64") ?: "",
                        hideRolePrefix = row.getBoolean("hide_role_prefix", false),
                        isOnlineNow = if (hideOnline) false else row.getBoolean("is_online_now", false),
                        lastSeenAt = if (hideOnline) "" else (row.getString("last_seen_at") ?: ""),
                        activeBackgroundId = row.getInt("active_bg_id", 0),
                        bgCropsJson = row.getString("bg_crops_json") ?: "",
                        isGroupAdmin = isLegacyAdmin,
                        isStealthAdmin = row.getBoolean("is_stealth_admin", false),
                        isGhostMember = row.getBoolean("is_ghost_member", false),
                        groupRole = gRole,
                        groupPermsJson = row.getString("group_perms_json") ?: "",
                        mutedUntilEpochMs = row.getLongOrNull("muted_until_ms"),
                        isBannedInGroup = row.getBoolean("is_banned_in_group", false),
                        bannedUntilEpochMs = row.getLongOrNull("banned_until_ms"),
                        banReason = row.getString("ban_reason") ?: "",
                        lastReadMsgId = row.getInt("last_read_msg_uid", 0),
                        lastReadAt = row.getString("last_read_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    private data class MemberPriv(
        val isMember: Boolean = false,
        val isVisibleAdmin: Boolean = false,
        val isStealthAdmin: Boolean = false,
        val isGhostMember: Boolean = false,
        val groupRole: GroupRole = GroupRole.MEMBER,
        val permissions: GroupModeratorPermissions = GroupModeratorPermissions(),
        val mutedUntilMs: Long? = null,
        val isBanned: Boolean = false,
        val bannedUntilMs: Long? = null,
        val banReason: String = "",
        val roomKind: ChatRoomKind = ChatRoomKind.DIRECT,
        val settings: GroupSettings = GroupSettings()
    ) {
        val hasAdminAuthority: Boolean
            get() = isVisibleAdmin || isStealthAdmin || groupRole == GroupRole.CREATOR || groupRole == GroupRole.ADMIN

        val hasModAuthority: Boolean
            get() = hasAdminAuthority || groupRole == GroupRole.MODERATOR

        fun isCurrentlyMuted(nowMs: Long = System.currentTimeMillis()): Boolean {
            val until = mutedUntilMs ?: return false
            return until < 0L || nowMs < until
        }

        fun isCurrentlyBanned(nowMs: Long = System.currentTimeMillis()): Boolean {
            if (!isBanned) return false
            val until = bannedUntilMs ?: return true
            return until < 0L || nowMs < until
        }
    }

    private fun getMemberPriv(client: PgWireClient, roomId: Int, userId: Int): MemberPriv {
        val row = client.execute(
            """
            SELECT
                r.kind_tag,
                COALESCE(r.settings_json, '') AS settings_json,
                cm.member_uid,
                cm.is_group_admin,
                COALESCE(cm.is_stealth_admin, FALSE) AS is_stealth_admin,
                COALESCE(cm.is_ghost_member, FALSE) AS is_ghost_member,
                COALESCE(NULLIF(cm.group_role, ''), CASE WHEN cm.is_group_admin THEN 'ADMIN' ELSE 'MEMBER' END) AS group_role,
                COALESCE(cm.group_perms_json, '') AS group_perms_json,
                cm.muted_until_ms,
                COALESCE(cm.is_banned_in_group, FALSE) AS is_banned_in_group,
                cm.banned_until_ms,
                COALESCE(cm.ban_reason, '') AS ban_reason
            FROM ${PostgresDbManager.TBL_CHAT_ROOMS} r
            LEFT JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} cm
                ON cm.room_uid = r.room_uid AND cm.member_uid = $2
            WHERE r.room_uid = $1;
            """.trimIndent(),
            listOf(roomId, userId)
        ).rows.firstOrNull() ?: return MemberPriv()

        val roomKind = ChatRoomKind.fromString(row.getString("kind_tag"))
        val settings = GroupSettings.fromJson(row.getString("settings_json"))
        val memberUid = row.getIntOrNull("member_uid")
        if (memberUid == null) {
            return MemberPriv(isMember = false, roomKind = roomKind, settings = settings)
        }
        val isVisAdmin = row.getBoolean("is_group_admin", false)
        val isStealth = row.getBoolean("is_stealth_admin", false)
        val isGhost = row.getBoolean("is_ghost_member", false)
        val role = GroupRole.fromString(row.getString("group_role"), fallbackIsAdmin = isVisAdmin)
        val perms = if (isVisAdmin || isStealth || role == GroupRole.CREATOR || role == GroupRole.ADMIN) {
            GroupModeratorPermissions.ALL
        } else if (role == GroupRole.MODERATOR) {
            GroupModeratorPermissions.fromJson(row.getString("group_perms_json"))
        } else {
            GroupModeratorPermissions()
        }
        return MemberPriv(
            isMember = true,
            isVisibleAdmin = isVisAdmin,
            isStealthAdmin = isStealth,
            isGhostMember = isGhost,
            groupRole = role,
            permissions = perms,
            mutedUntilMs = row.getLongOrNull("muted_until_ms"),
            isBanned = row.getBoolean("is_banned_in_group", false),
            bannedUntilMs = row.getLongOrNull("banned_until_ms"),
            banReason = row.getString("ban_reason") ?: "",
            roomKind = roomKind,
            settings = settings
        )
    }

    private fun hasRoomAdminRight(client: PgWireClient, roomId: Int, actor: User): Boolean {
        val priv = getMemberPriv(client, roomId, actor.id)
        return priv.isMember && priv.hasAdminAuthority
    }

    suspend fun addGroupMember(actor: User, roomId: Int, targetUserId: Int): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                val roomRes = client.execute(
                    "SELECT kind_tag, title_txt, creator_uid FROM ${PostgresDbManager.TBL_CHAT_ROOMS} WHERE room_uid = $1;",
                    listOf(roomId)
                )
                val rRow = roomRes.rows.firstOrNull() ?: throw IllegalStateException("Чат не найден")
                val roomKind = ChatRoomKind.fromString(rRow.getString("kind_tag"))
                if (!roomKind.isGroupKind) throw IllegalStateException("Участников можно добавлять только в группу")
                val groupTitle = rRow.getString("title_txt") ?: "Группа"
                val priv = getMemberPriv(client, roomId, actor.id)
                val canInvite = priv.isMember && (priv.hasModAuthority || priv.settings.allowMembersInviteUsers)
                if (!canInvite) {
                    throw IllegalStateException("Добавлять участников в эту группу может только администрация")
                }

                val targetPriv = getMemberPriv(client, roomId, targetUserId)
                if (targetPriv.isMember && targetPriv.isCurrentlyBanned()) {
                    throw IllegalStateException("Пользователь заблокирован в группе. Сначала снимите бан.")
                }

                val geoDefault = roomKind == ChatRoomKind.GEO_GROUP
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (
                        room_uid, member_uid, is_group_admin, group_role, geo_share_enabled,
                        is_banned_in_group, banned_until_ms, ban_reason
                    )
                    VALUES ($1, $2, FALSE, 'MEMBER', $3, FALSE, NULL, '')
                    ON CONFLICT (room_uid, member_uid) DO UPDATE
                    SET is_banned_in_group = FALSE, banned_until_ms = NULL, ban_reason = '';
                    """.trimIndent(),
                    listOf(roomId, targetUserId, geoDefault)
                )
                PostgresDbManager.insertUserNotice(
                    client = client,
                    targetUserId = targetUserId,
                    type = UserNoticeType.GROUP_ADDED,
                    title = if (geoDefault) "Вас добавили в гео-группу" else "Вас добавили в группу",
                    message = "Вы приглашены в группу «$groupTitle».",
                    reason = "",
                    issuerName = actor.fullName.ifBlank { actor.login }
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось добавить участника: $err", t))
        }
    }

    suspend fun removeGroupMember(actor: User, roomId: Int, targetUserId: Int): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (targetUserId == actor.id) {
            return@withContext Result.failure(IllegalStateException("Используйте выход из группы или выберите другого участника"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val roomRes = client.execute(
                    "SELECT kind_tag, title_txt FROM ${PostgresDbManager.TBL_CHAT_ROOMS} WHERE room_uid = $1;",
                    listOf(roomId)
                )
                val rRow = roomRes.rows.firstOrNull() ?: throw IllegalStateException("Группа не найдена")
                val groupTitle = rRow.getString("title_txt") ?: "Группа"
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val targetPriv = getMemberPriv(client, roomId, targetUserId)
                val isSuperActor = actor.isAdmin || actorPriv.isStealthAdmin
                val canKick = isSuperActor ||
                    actorPriv.hasAdminAuthority ||
                    (actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.banUsers && !targetPriv.hasAdminAuthority)
                if (!canKick) {
                    throw IllegalStateException("Недостаточно прав для удаления этого участника")
                }
                if (targetPriv.groupRole == GroupRole.CREATOR && !isSuperActor) {
                    throw IllegalStateException("Создателя группы нельзя исключить")
                }

                val del = client.execute(
                    "DELETE FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} WHERE room_uid = $1 AND member_uid = $2;",
                    listOf(roomId, targetUserId)
                )
                if (del.affectedRows > 0 && !targetPriv.isGhostMember) {
                    PostgresDbManager.insertUserNotice(
                        client = client,
                        targetUserId = targetUserId,
                        type = UserNoticeType.GROUP_REMOVED,
                        title = "Исключение из группы",
                        message = "Вы были удалены из группового чата «$groupTitle».",
                        reason = "",
                        issuerName = actor.fullName.ifBlank { actor.login }
                    )
                }
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось удалить участника: $err", t))
        }
    }

    suspend fun renameGroupRoom(actor: User, roomId: Int, newTitle: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = newTitle.trim()
        if (clean.length < 2) {
            return@withContext Result.failure(IllegalStateException("Название слишком короткое"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val priv = getMemberPriv(client, roomId, actor.id)
                val canEdit = priv.hasAdminAuthority ||
                    (priv.groupRole == GroupRole.MODERATOR && priv.permissions.changeGroupInfo) ||
                    priv.settings.allowMembersChangeInfo
                if (!canEdit) {
                    throw IllegalStateException("Недостаточно прав для изменения названия группы")
                }
                client.execute(
                    "UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS} SET title_txt = $1, updated_stamp = CURRENT_TIMESTAMP WHERE room_uid = $2;",
                    listOf(clean.take(150), roomId)
                )
            }
            Result.success(clean)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось переименовать группу: $err", t))
        }
    }

    /**
     * Toggles stealth chat admin mode for the Project Admin inside a room.
     * When enabled: grants full group-admin authority (`is_stealth_admin = TRUE`) with NO visible `is_group_admin` badge.
     * When disabled: sets `is_group_admin = FALSE, is_stealth_admin = FALSE` so Project Admin acts as an ordinary participant.
     */
    suspend fun setSelfStealthGroupAdmin(
        actor: User,
        roomId: Int,
        enabled: Boolean
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (room_uid, member_uid, is_group_admin, is_stealth_admin)
                    VALUES ($1, $2, FALSE, $3)
                    ON CONFLICT (room_uid, member_uid) DO UPDATE
                    SET is_group_admin = FALSE, is_stealth_admin = $3;
                    """.trimIndent(),
                    listOf(roomId, actor.id, enabled)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось переключить скрытое управление чатом: $err", t))
        }
    }

    /**
     * Grants/revokes stealth group admin to any member inside a room. Strictly Project Admin only.
     * Invisible to regular members and moderators.
     */
    suspend fun setMemberStealthAdmin(
        actor: User,
        roomId: Int,
        targetUserId: Int,
        enabled: Boolean
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET is_stealth_admin = $1
                    WHERE room_uid = $2 AND member_uid = $3;
                    """.trimIndent(),
                    listOf(enabled, roomId, targetUserId)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось изменить скрытые права участника: $err", t))
        }
    }

    suspend fun getRoomMessages(
        roomId: Int,
        viewerId: Int,
        includeDeleted: Boolean = false
    ): List<ChatMessage> = withContext(Dispatchers.IO) {
        if (roomId <= 0) return@withContext emptyList()
        val deletedClause = if (includeDeleted) "" else "AND m.is_deleted = FALSE"
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val sql = """
                    SELECT
                        m.msg_uid, m.room_uid, m.sender_uid, m.sender_code, m.kind_tag, m.text_body,
                        m.reply_to_msg_id, m.reply_sender_name, m.reply_preview, m.forwarded_from_name,
                        m.media_name, m.media_b64, m.voice_sec,
                        m.shared_mat_id, m.shared_mat_title, m.shared_mat_subj, m.shared_mat_class, m.shared_mat_premium,
                        m.shared_ai_id, m.shared_ai_title, m.shared_ai_json,
                        COALESCE(m.coin_price, 0) AS coin_price,
                        COALESCE(m.payment_req_uid, 0) AS payment_req_uid,
                        pr.req_uid AS pr_req_uid,
                        pr.room_uid AS pr_room_uid,
                        pr.msg_uid AS pr_msg_uid,
                        pr.requester_uid AS pr_requester_uid,
                        pr.requester_login AS pr_requester_login,
                        pr.requester_name AS pr_requester_name,
                        pr.item_kind AS pr_item_kind,
                        pr.plan_days AS pr_plan_days,
                        pr.coins_amount AS pr_coins_amount,
                        pr.coin_cost AS pr_coin_cost,
                        pr.expected_rub AS pr_expected_rub,
                        pr.status_tag AS pr_status_tag,
                        pr.paid_by_uid AS pr_paid_by_uid,
                        pr.paid_by_login AS pr_paid_by_login,
                        pr.paid_by_name AS pr_paid_by_name,
                        COALESCE(pr.paid_stamp::TEXT, '') AS pr_paid_stamp,
                        COALESCE(pr.recipient_notified, FALSE) AS pr_recipient_notified,
                        COALESCE(pr.created_stamp::TEXT, '') AS pr_created_stamp,
                        COALESCE(m.is_edited, FALSE) AS is_edited,
                        m.edited_stamp,
                        m.is_deleted,
                        m.deleted_stamp,
                        COALESCE(m.deleted_by_name, '') AS deleted_by_name,
                        m.created_stamp,
                        COALESCE(NULLIF(TRIM(u.title_first || ' ' || u.title_last), ''), u.entry_tag, 'Пользователь') AS sender_name,
                        COALESCE(u.entry_tag, '') AS sender_login,
                        COALESCE(u.chat_username, '') AS sender_username,
                        COALESCE(NULLIF(m.sender_code, ''), NULLIF(u.guard_code, ''), '') AS resolved_sender_code,
                        COALESCE(u.avatar_accent, 'cyan') AS sender_accent,
                        COALESCE(u.avatar_b64, '') AS sender_avatar_b64,
                        COALESCE(u.rank_badge, 'STUDENT') AS sender_role,
                        COALESCE(u.hide_role_prefix, FALSE) AS sender_hide_role_prefix,
                        (COALESCE(u.vip_flag, FALSE) AND (u.premium_until_ms IS NULL OR u.premium_until_ms > (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT)) AS sender_is_prem,
                        COALESCE(u.nick_color_1, '') AS sender_nick_color_1,
                        COALESCE(u.nick_color_2, '') AS sender_nick_color_2,
                        COALESCE(cm_s.is_stealth_admin, FALSE) AS sender_is_stealth,
                        COALESCE(cm_s.is_ghost_member, FALSE) AS sender_is_ghost,
                        COALESCE(cm_s.is_group_admin, FALSE) AS sender_is_group_admin,
                        COALESCE(NULLIF(cm_s.group_role, ''), CASE WHEN COALESCE(cm_s.is_group_admin, FALSE) THEN 'ADMIN' ELSE 'MEMBER' END) AS sender_group_role,
                        COALESCE(
                            (SELECT MAX(COALESCE(cm2.last_read_msg_uid, 0))
                             FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} cm2
                             WHERE cm2.room_uid = $1
                               AND cm2.member_uid <> $2
                               AND COALESCE(cm2.is_ghost_member, FALSE) = FALSE),
                            0
                        ) AS max_other_read_uid,
                        (m.coin_price <= 0 OR m.sender_uid = $2 OR EXISTS (
                            SELECT 1 FROM ${PostgresDbManager.TBL_CHAT_UNLOCKS} cu
                            WHERE cu.msg_uid = m.msg_uid AND cu.buyer_uid = $2
                        )) AS unlocked_for_viewer
                    FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} m
                    LEFT JOIN ${PostgresDbManager.TBL_USERS} u ON u.rec_uid = m.sender_uid
                    LEFT JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} cm_s ON cm_s.room_uid = m.room_uid AND cm_s.member_uid = m.sender_uid
                    LEFT JOIN ${PostgresDbManager.TBL_PAYMENT_REQUESTS} pr ON pr.req_uid = m.payment_req_uid
                    WHERE m.room_uid = $1 $deletedClause
                    ORDER BY m.msg_uid ASC
                    LIMIT 250;
                """.trimIndent()
                val reactionRows = client.execute(
                    """
                    SELECT r.msg_uid, r.emoji_txt, COUNT(*) AS cnt, BOOL_OR(r.reactor_uid = $2) AS by_me
                    FROM ${PostgresDbManager.TBL_CHAT_MSG_REACTIONS} r
                    INNER JOIN ${PostgresDbManager.TBL_CHAT_MESSAGES} m ON m.msg_uid = r.msg_uid
                    WHERE m.room_uid = $1
                    GROUP BY r.msg_uid, r.emoji_txt
                    ORDER BY MIN(r.created_stamp) ASC;
                    """.trimIndent(),
                    listOf(roomId, viewerId)
                ).rows
                val reactionsByMsg = reactionRows.groupBy { it.getInt("msg_uid", 0) }
                    .mapValues { (_, list) ->
                        list.map { rr ->
                            ChatMessageReactionSummary(
                                emoji = rr.getString("emoji_txt") ?: "",
                                count = rr.getInt("cnt", 1),
                                reactedByMe = rr.getBoolean("by_me", false)
                            )
                        }.filter { it.emoji.isNotBlank() && it.count > 0 }
                    }
                client.execute(sql, listOf(roomId, viewerId)).rows.map { row ->
                    val unlocked = row.getBoolean("unlocked_for_viewer", true)
                    val kind = ChatMessageKind.fromString(row.getString("kind_tag"))
                    val msgId = row.getInt("msg_uid", 0)
                    val senderId = row.getInt("sender_uid", 0)
                    val maxOtherReadUid = row.getInt("max_other_read_uid", 0)
                    val showMedia = unlocked || includeDeleted
                    val payReqId = row.getInt("payment_req_uid", 0)
                    val prUid = row.getInt("pr_req_uid", 0)
                    val isSenderStealthOrGhost = row.getBoolean("sender_is_ghost", false) ||
                        (row.getBoolean("sender_is_stealth", false) && !row.getBoolean("sender_is_group_admin", false))
                    val resolvedGroupRole = if (isSenderStealthOrGhost) {
                        GroupRole.MEMBER
                    } else {
                        GroupRole.fromString(
                            row.getString("sender_group_role"),
                            fallbackIsAdmin = row.getBoolean("sender_is_group_admin", false)
                        )
                    }
                    val payReq = if (prUid > 0) {
                        ChatPaymentRequest(
                            id = prUid,
                            roomId = row.getInt("pr_room_uid", roomId),
                            messageId = row.getInt("pr_msg_uid", msgId),
                            requesterUserId = row.getInt("pr_requester_uid", senderId),
                            requesterLogin = row.getString("pr_requester_login") ?: "",
                            requesterName = row.getString("pr_requester_name") ?: "",
                            itemKind = row.getString("pr_item_kind") ?: TonConstants.REQUEST_ITEM_PREMIUM_30,
                            planDays = row.getInt("pr_plan_days", 30),
                            coinsAmount = row.getInt("pr_coins_amount", 0),
                            coinCost = row.getInt("pr_coin_cost", 0),
                            expectedRub = row.getDouble("pr_expected_rub", 0.0),
                            status = row.getString("pr_status_tag") ?: "PENDING",
                            paidByUserId = row.getInt("pr_paid_by_uid", 0),
                            paidByLogin = row.getString("pr_paid_by_login") ?: "",
                            paidByName = row.getString("pr_paid_by_name") ?: "",
                            paidAt = row.getString("pr_paid_stamp") ?: "",
                            recipientNotified = row.getBoolean("pr_recipient_notified", false),
                            createdAt = row.getString("pr_created_stamp") ?: ""
                        )
                    } else null
                    ChatMessage(
                        id = msgId,
                        roomId = row.getInt("room_uid", roomId),
                        senderId = senderId,
                        senderName = row.getString("sender_name") ?: "Пользователь",
                        senderLogin = row.getString("sender_login") ?: "",
                        senderChatUsername = row.getString("sender_username") ?: "",
                        senderSecurityCode = row.getString("resolved_sender_code") ?: "",
                        senderAvatarAccent = (row.getString("sender_accent") ?: "cyan").ifBlank { "cyan" },
                        senderAvatarBase64 = row.getString("sender_avatar_b64") ?: "",
                        senderRole = UserRole.fromString(row.getString("sender_role") ?: "STUDENT"),
                        senderGroupRole = resolvedGroupRole,
                        senderHideRolePrefix = row.getBoolean("sender_hide_role_prefix", false),
                        senderIsPremium = row.getBoolean("sender_is_prem", false),
                        senderNickColor1 = row.getString("sender_nick_color_1") ?: "",
                        senderNickColor2 = row.getString("sender_nick_color_2") ?: "",
                        kind = kind,
                        textContent = row.getString("text_body") ?: "",
                        replyToMsgId = row.getIntOrNull("reply_to_msg_id"),
                        replySenderName = row.getString("reply_sender_name") ?: "",
                        replyPreview = row.getString("reply_preview") ?: "",
                        forwardedFromName = row.getString("forwarded_from_name") ?: "",
                        mediaName = row.getString("media_name") ?: "",
                        mediaBase64 = if (showMedia) row.getString("media_b64")?.takeIf { it.isNotBlank() } else null,
                        voiceDurationSec = row.getInt("voice_sec", 0),
                        sharedMaterialId = row.getIntOrNull("shared_mat_id"),
                        sharedMaterialTitle = row.getString("shared_mat_title") ?: "",
                        sharedMaterialSubject = row.getString("shared_mat_subj") ?: "",
                        sharedMaterialClass = row.getString("shared_mat_class") ?: "",
                        sharedMaterialIsPremium = row.getBoolean("shared_mat_premium", false),
                        sharedAiChatId = row.getString("shared_ai_id") ?: "",
                        sharedAiChatTitle = row.getString("shared_ai_title") ?: "",
                        sharedAiChatJson = if (showMedia) (row.getString("shared_ai_json") ?: "") else "",
                        coinPrice = row.getInt("coin_price", 0),
                        paymentRequestId = payReqId,
                        paymentRequest = payReq,
                        reactions = reactionsByMsg[msgId].orEmpty(),
                        isUnlockedByViewer = unlocked,
                        isEdited = row.getBoolean("is_edited", false),
                        editedAt = row.getString("edited_stamp") ?: "",
                        isDeleted = row.getBoolean("is_deleted", false),
                        deletedAt = row.getString("deleted_stamp") ?: "",
                        deletedByName = row.getString("deleted_by_name") ?: "",
                        isReadByPeer = senderId == viewerId && msgId > 0 && msgId <= maxOtherReadUid,
                        createdAt = row.getString("created_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun getRoomMessagesForAdminAudit(
        actor: User,
        roomId: Int,
        perspectiveUserId: Int
    ): List<ChatMessage> {
        if (!actor.isAdmin || roomId <= 0) return emptyList()
        return getRoomMessages(roomId = roomId, viewerId = perspectiveUserId, includeDeleted = true)
    }

    suspend fun markRoomRead(userId: Int, roomId: Int, maxMsgId: Int): Boolean = withContext(Dispatchers.IO) {
        if (userId <= 0 || roomId <= 0 || maxMsgId <= 0) return@withContext false
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET last_read_msg_uid = GREATEST(COALESCE(last_read_msg_uid, 0), $1),
                        last_read_stamp = CURRENT_TIMESTAMP
                    WHERE room_uid = $2
                      AND member_uid = $3
                      AND COALESCE(last_read_msg_uid, 0) < $1;
                    """.trimIndent(),
                    listOf(maxMsgId, roomId, userId)
                )
                res.affectedRows > 0
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            false
        }
    }

    suspend fun sendMessage(
        roomId: Int,
        sender: User,
        kind: ChatMessageKind,
        textContent: String = "",
        replyToMsgId: Int? = null,
        replySenderName: String = "",
        replyPreview: String = "",
        forwardedFromName: String = "",
        mediaName: String = "",
        mediaBase64: String? = null,
        voiceDurationSec: Int = 0,
        sharedMaterialId: Int? = null,
        sharedMaterialTitle: String = "",
        sharedMaterialSubject: String = "",
        sharedMaterialClass: String = "",
        sharedMaterialIsPremium: Boolean = false,
        sharedAiChatId: String = "",
        sharedAiChatTitle: String = "",
        sharedAiChatJson: String = "",
        coinPrice: Int = 0
    ): Result<ChatMessage> = withContext(Dispatchers.IO) {
        val safePrice = coinPrice.coerceAtLeast(0)
        try {
            val saved = PostgresDbManager.withDbConnection { client ->
                val priv = getMemberPriv(client, roomId, sender.id)
                if (priv.roomKind.isGroupKind) {
                    if (!priv.isMember) {
                        throw IllegalStateException("Вы не являетесь участником этой группы")
                    }
                    if (priv.isCurrentlyBanned()) {
                        val reasonSuffix = priv.banReason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        throw IllegalStateException("Вы заблокированы в этой группе$reasonSuffix")
                    }
                    if (priv.isCurrentlyMuted() && !priv.hasAdminAuthority) {
                        throw IllegalStateException("Вам ограничен доступ к отправке сообщений (мут)")
                    }
                    if (!priv.hasModAuthority) {
                        if (!priv.settings.allowMembersSendMessages) {
                            throw IllegalStateException("Отправка сообщений в группе временно закрыта")
                        }
                        val isMedia = kind == ChatMessageKind.IMAGE || kind == ChatMessageKind.VOICE
                        if (isMedia && !priv.settings.allowMembersSendMedia) {
                            throw IllegalStateException("Отправка фото и голосовых в группе запрещена")
                        }
                        if (priv.settings.slowModeSeconds > 0) {
                            val secAgo = client.execute(
                                """
                                SELECT COALESCE(EXTRACT(EPOCH FROM (CURRENT_TIMESTAMP - MAX(created_stamp)))::INT, 999999) AS sec_ago
                                FROM ${PostgresDbManager.TBL_CHAT_MESSAGES}
                                WHERE room_uid = $1 AND sender_uid = $2 AND is_deleted = FALSE;
                                """.trimIndent(),
                                listOf(roomId, sender.id)
                            ).rows.firstOrNull()?.getInt("sec_ago", 999999) ?: 999999
                            val remaining = priv.settings.slowModeSeconds - secAgo
                            if (remaining > 0) {
                                throw IllegalStateException("Медленный режим: подождите ещё $remaining сек.")
                            }
                        }
                    }
                } else {
                    val peerId = client.execute(
                        "SELECT member_uid FROM ${PostgresDbManager.TBL_CHAT_MEMBERS} WHERE room_uid = $1 AND member_uid <> $2 LIMIT 1;",
                        listOf(roomId, sender.id)
                    ).rows.firstOrNull()?.getInt("member_uid", 0) ?: 0
                    if (peerId > 0) {
                        checkDirectMessagingAllowedInternal(client, sender.id, peerId)
                    }
                }
                val senderCode = sender.securityCode.trim().ifBlank {
                    client.execute(
                        "SELECT guard_code FROM ${PostgresDbManager.TBL_USERS} WHERE rec_uid = $1;",
                        listOf(sender.id)
                    ).rows.firstOrNull()?.getString("guard_code") ?: ""
                }
                val res = client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MESSAGES} (
                        room_uid, sender_uid, sender_code, kind_tag, text_body,
                        reply_to_msg_id, reply_sender_name, reply_preview, forwarded_from_name,
                        media_name, media_b64, voice_sec,
                        shared_mat_id, shared_mat_title, shared_mat_subj, shared_mat_class, shared_mat_premium,
                        shared_ai_id, shared_ai_title, shared_ai_json, coin_price
                    )
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14, $15, $16, $17, $18, $19, $20, $21)
                    RETURNING msg_uid, created_stamp;
                    """.trimIndent(),
                    listOf(
                        roomId,
                        sender.id,
                        senderCode,
                        kind.name,
                        textContent,
                        replyToMsgId,
                        replySenderName.take(150),
                        replyPreview.take(180),
                        forwardedFromName.take(150),
                        mediaName.take(240),
                        mediaBase64.orEmpty(),
                        voiceDurationSec.coerceAtLeast(0),
                        sharedMaterialId,
                        sharedMaterialTitle.take(240),
                        sharedMaterialSubject.take(75),
                        sharedMaterialClass.take(45),
                        sharedMaterialIsPremium,
                        sharedAiChatId.take(75),
                        sharedAiChatTitle.take(240),
                        sharedAiChatJson,
                        safePrice
                    )
                )
                val row = res.rows.firstOrNull() ?: throw IllegalStateException("Сообщение не сохранено")
                val msgId = row.getInt("msg_uid", 0)
                client.execute(
                    "UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS} SET updated_stamp = CURRENT_TIMESTAMP WHERE room_uid = $1;",
                    listOf(roomId)
                )
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET last_read_msg_uid = GREATEST(COALESCE(last_read_msg_uid, 0), $1),
                        last_read_stamp = CURRENT_TIMESTAMP
                    WHERE room_uid = $2 AND member_uid = $3;
                    """.trimIndent(),
                    listOf(msgId, roomId, sender.id)
                )
                ChatMessage(
                    id = msgId,
                    roomId = roomId,
                    senderId = sender.id,
                    senderName = sender.fullName.ifBlank { sender.login },
                    senderLogin = sender.login,
                    senderChatUsername = sender.chatUsername,
                    senderSecurityCode = senderCode,
                    senderAvatarAccent = sender.avatarAccent,
                    senderAvatarBase64 = sender.avatarBase64,
                    senderRole = sender.role,
                    senderHideRolePrefix = sender.hideRolePrefix,
                    senderIsPremium = sender.hasActivePremium(),
                    senderNickColor1 = sender.nickColor1,
                    senderNickColor2 = sender.nickColor2,
                    kind = kind,
                    textContent = textContent,
                    replyToMsgId = replyToMsgId,
                    replySenderName = replySenderName,
                    replyPreview = replyPreview,
                    forwardedFromName = forwardedFromName,
                    mediaName = mediaName,
                    mediaBase64 = mediaBase64,
                    voiceDurationSec = voiceDurationSec,
                    sharedMaterialId = sharedMaterialId,
                    sharedMaterialTitle = sharedMaterialTitle,
                    sharedMaterialSubject = sharedMaterialSubject,
                    sharedMaterialClass = sharedMaterialClass,
                    sharedMaterialIsPremium = sharedMaterialIsPremium,
                    sharedAiChatId = sharedAiChatId,
                    sharedAiChatTitle = sharedAiChatTitle,
                    sharedAiChatJson = sharedAiChatJson,
                    coinPrice = safePrice,
                    isUnlockedByViewer = true,
                    createdAt = row.getString("created_stamp") ?: ""
                )
            }
            Result.success(saved)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось отправить сообщение: $err", t))
        }
    }

    suspend fun editMessage(
        actor: User,
        roomId: Int,
        messageId: Int,
        newText: String
    ): Result<ChatMessage> = withContext(Dispatchers.IO) {
        val cleanText = newText.trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Текст сообщения не может быть пустым"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val row = client.execute(
                    """
                    SELECT sender_uid, text_body, is_deleted
                    FROM ${PostgresDbManager.TBL_CHAT_MESSAGES}
                    WHERE msg_uid = $1 AND room_uid = $2;
                    """.trimIndent(),
                    listOf(messageId, roomId)
                ).rows.firstOrNull() ?: throw IllegalStateException("Сообщение не найдено")

                val senderId = row.getInt("sender_uid", 0)
                val isDeleted = row.getBoolean("is_deleted", false)
                val oldText = row.getString("text_body") ?: ""
                if (senderId != actor.id) {
                    throw IllegalStateException("Редактировать можно только свои сообщения")
                }
                if (isDeleted) {
                    throw IllegalStateException("Удалённое сообщение нельзя редактировать")
                }
                if (cleanText != oldText) {
                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_CHAT_MSG_EDITS} (msg_uid, room_uid, editor_uid, editor_name, old_text, new_text)
                        VALUES ($1, $2, $3, $4, $5, $6);
                        """.trimIndent(),
                        listOf(messageId, roomId, actor.id, actor.fullName.ifBlank { actor.login }.take(150), oldText, cleanText)
                    )
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_CHAT_MESSAGES}
                        SET text_body = $1, is_edited = TRUE, edited_stamp = CURRENT_TIMESTAMP
                        WHERE msg_uid = $2 AND room_uid = $3;
                        """.trimIndent(),
                        listOf(cleanText, messageId, roomId)
                    )
                }
            }
            val updatedMsg = getRoomMessages(roomId, actor.id).firstOrNull { it.id == messageId }
                ?: throw IllegalStateException("Не удалось загрузить обновлённое сообщение")
            Result.success(updatedMsg)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось изменить сообщение: $err", t))
        }
    }

    suspend fun getMessageEditHistory(actor: User, msgId: Int): List<ChatMessageEditRecord> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin || msgId <= 0) return@withContext emptyList()
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT edit_uid, msg_uid, room_uid, editor_uid, editor_name, old_text, new_text, edited_stamp
                    FROM ${PostgresDbManager.TBL_CHAT_MSG_EDITS}
                    WHERE msg_uid = $1
                    ORDER BY edit_uid DESC
                    LIMIT 50;
                    """.trimIndent(),
                    listOf(msgId)
                )
                res.rows.map { row ->
                    ChatMessageEditRecord(
                        id = row.getInt("edit_uid", 0),
                        msgId = row.getInt("msg_uid", msgId),
                        roomId = row.getInt("room_uid", 0),
                        editorUserId = row.getInt("editor_uid", 0),
                        editorName = row.getString("editor_name") ?: "",
                        oldText = row.getString("old_text") ?: "",
                        newText = row.getString("new_text") ?: "",
                        editedAt = row.getString("edited_stamp") ?: ""
                    )
                }
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun deleteMessage(actor: User, roomId: Int, messageId: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                val msgRow = client.execute(
                    "SELECT sender_uid FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} WHERE msg_uid = $1 AND room_uid = $2;",
                    listOf(messageId, roomId)
                ).rows.firstOrNull() ?: return@withDbConnection false
                val senderId = msgRow.getInt("sender_uid", 0)
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val canDelete = senderId == actor.id ||
                    actorPriv.hasAdminAuthority ||
                    (actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.deleteMessages)
                if (!canDelete) {
                    return@withDbConnection false
                }
                val deleterLabel = actor.fullName.ifBlank { actor.login }.take(150)
                // Soft delete: preserve original text_body, media_b64, shared_ai_json for Project Admin audit!
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MESSAGES}
                    SET is_deleted = TRUE, deleted_stamp = CURRENT_TIMESTAMP, deleted_by_name = $3
                    WHERE msg_uid = $1 AND room_uid = $2;
                    """.trimIndent(),
                    listOf(messageId, roomId, deleterLabel)
                )
                res.affectedRows > 0
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            false
        }
    }

    /**
     * Unlocks a coin-priced shared message:
     * - Deducts `coin_price` from buyer's balance
     * - Credits `(coin_price + 1) / 2` coins (50% commission rounded IN FAVOR of seller) to seller
     * - Records unlock so buyer isn't charged again
     * - Sends COIN_PURCHASE_REWARD UserNotification to the seller
     * Returns Pair(buyerRemainingCoins, sellerEarnedCoins).
     */
    suspend fun unlockPaidMessage(buyer: User, msgId: Int): Result<Pair<Int, Int>> = withContext(Dispatchers.IO) {
        try {
            val outcome = PostgresDbManager.withDbConnection { client ->
                val mRes = client.execute(
                    """
                    SELECT msg_uid, sender_uid, kind_tag, coin_price, shared_mat_title, shared_ai_title, text_body
                    FROM ${PostgresDbManager.TBL_CHAT_MESSAGES}
                    WHERE msg_uid = $1 AND is_deleted = FALSE;
                    """.trimIndent(),
                    listOf(msgId)
                )
                val mRow = mRes.rows.firstOrNull()
                    ?: throw IllegalStateException("Сообщение не найдено")
                val senderId = mRow.getInt("sender_uid", 0)
                val coinPrice = mRow.getInt("coin_price", 0)
                val kind = ChatMessageKind.fromString(mRow.getString("kind_tag"))
                val itemLabel = when (kind) {
                    ChatMessageKind.SHARED_MATERIAL -> mRow.getString("shared_mat_title")?.ifBlank { "Материал" } ?: "Материал"
                    ChatMessageKind.SHARED_AI_CHAT -> mRow.getString("shared_ai_title")?.ifBlank { "Чат с ИИ" } ?: "Чат с ИИ"
                    ChatMessageKind.IMAGE -> "Фотография"
                    else -> "Контент"
                }

                if (coinPrice <= 0 || senderId == buyer.id) {
                    val bCoins = client.execute(
                        "SELECT vault_tokens FROM ${PostgresDbManager.TBL_USERS} WHERE rec_uid = $1;",
                        listOf(buyer.id)
                    ).rows.firstOrNull()?.getInt("vault_tokens", buyer.premiumCoins) ?: buyer.premiumCoins
                    return@withDbConnection Pair(bCoins, 0)
                }

                val already = client.execute(
                    "SELECT 1 FROM ${PostgresDbManager.TBL_CHAT_UNLOCKS} WHERE msg_uid = $1 AND buyer_uid = $2;",
                    listOf(msgId, buyer.id)
                ).rows.isNotEmpty()
                if (already) {
                    val bCoins = client.execute(
                        "SELECT vault_tokens FROM ${PostgresDbManager.TBL_USERS} WHERE rec_uid = $1;",
                        listOf(buyer.id)
                    ).rows.firstOrNull()?.getInt("vault_tokens", buyer.premiumCoins) ?: buyer.premiumCoins
                    return@withDbConnection Pair(bCoins, 0)
                }

                val debitRes = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_USERS}
                    SET vault_tokens = vault_tokens - $1
                    WHERE rec_uid = $2 AND vault_tokens >= $1
                    RETURNING vault_tokens;
                    """.trimIndent(),
                    listOf(coinPrice, buyer.id)
                )
                val buyerRemaining = debitRes.rows.firstOrNull()?.getIntOrNull("vault_tokens")
                    ?: throw IllegalStateException("Недостаточно монет (нужно $coinPrice монет)")

                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_UNLOCKS} (msg_uid, buyer_uid, paid_coins)
                    VALUES ($1, $2, $3)
                    ON CONFLICT (msg_uid, buyer_uid) DO NOTHING;
                    """.trimIndent(),
                    listOf(msgId, buyer.id, coinPrice)
                )

                val sellerEarned = ChatCoinEconomics.computeSellerShare(coinPrice)
                if (sellerEarned > 0 && senderId > 0) {
                    client.execute(
                        "UPDATE ${PostgresDbManager.TBL_USERS} SET vault_tokens = vault_tokens + $1 WHERE rec_uid = $2;",
                        listOf(sellerEarned, senderId)
                    )
                    val buyerTag = buyer.fullName.ifBlank { "@${buyer.effectiveChatUsername}" }
                    PostgresDbManager.insertUserNotice(
                        client = client,
                        targetUserId = senderId,
                        type = UserNoticeType.COIN_PURCHASE_REWARD,
                        title = "+$sellerEarned монет за покупку в чате",
                        message = "$buyerTag открыл(а) ваш платный контент «$itemLabel» за $coinPrice монет. Вам начислено +$sellerEarned монет (с учётом комиссии 50%).",
                        reason = "",
                        issuerName = "GDZai Маркет"
                    )
                }

                // 20% referral commission for inviter (fractional remainder accumulated cleanly)
                PostgresDbManager.awardReferralPurchaseCommissionInternal(
                    client = client,
                    buyerUserId = buyer.id,
                    spentCoins = coinPrice,
                    reasonLabel = "Покупка в чате: $itemLabel"
                )

                Pair(buyerRemaining, sellerEarned)
            }
            Result.success(outcome)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Ошибка оплаты монетами: $err", t))
        }
    }

    suspend fun sendPaymentRequestMessage(
        roomId: Int,
        sender: User,
        itemKind: String,
        planDays: Int,
        coinsAmount: Int,
        coinCost: Int,
        expectedRub: Double
    ): Result<ChatMessage> = withContext(Dispatchers.IO) {
        if (roomId <= 0 || sender.id <= 0) {
            return@withContext Result.failure(IllegalStateException("Некорректные данные чата"))
        }
        val title = when {
            itemKind == TonConstants.REQUEST_ITEM_COINS -> "$coinsAmount монет"
            planDays == 10 -> "Premium на 10 дней"
            else -> "Premium на 30 дней"
        }
        try {
            val savedMsg = PostgresDbManager.withDbConnection { client ->
                client.simpleQuery("BEGIN")
                try {
                    val senderCode = sender.securityCode.trim().ifBlank {
                        client.execute(
                            "SELECT guard_code FROM ${PostgresDbManager.TBL_USERS} WHERE rec_uid = $1;",
                            listOf(sender.id)
                        ).rows.firstOrNull()?.getString("guard_code") ?: ""
                    }
                    val reqLogin = sender.login.ifBlank { sender.effectiveChatUsername }
                    val reqName = sender.fullName.ifBlank { reqLogin }

                    val msgRes = client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_CHAT_MESSAGES} (
                            room_uid, sender_uid, sender_code, kind_tag, text_body, coin_price
                        )
                        VALUES ($1, $2, $3, 'PAYMENT_REQUEST', $4, 0)
                        RETURNING msg_uid, created_stamp;
                        """.trimIndent(),
                        listOf(roomId, sender.id, senderCode, title)
                    )
                    val msgRow = msgRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Не удалось создать сообщение чека")
                    val msgId = msgRow.getInt("msg_uid", 0)
                    val createdStamp = msgRow.getString("created_stamp") ?: ""

                    val prRes = client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_PAYMENT_REQUESTS} (
                            room_uid, msg_uid, requester_uid, requester_login, requester_name,
                            item_kind, plan_days, coins_amount, coin_cost, expected_rub, status_tag
                        )
                        VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, 'PENDING')
                        RETURNING req_uid, room_uid, msg_uid, requester_uid, requester_login, requester_name,
                                  item_kind, plan_days, coins_amount, coin_cost, expected_rub, status_tag,
                                  paid_by_uid, paid_by_login, paid_by_name,
                                  COALESCE(paid_stamp::TEXT, '') AS paid_stamp,
                                  COALESCE(recipient_notified, FALSE) AS recipient_notified,
                                  created_stamp::TEXT AS created_stamp;
                        """.trimIndent(),
                        listOf(
                            roomId,
                            msgId,
                            sender.id,
                            reqLogin,
                            reqName,
                            itemKind,
                            planDays,
                            coinsAmount,
                            coinCost,
                            expectedRub
                        )
                    )
                    val prRow = prRes.rows.firstOrNull()
                        ?: throw IllegalStateException("Не удалось создать чек")
                    val payReq = PostgresDbManager.mapRowToPaymentRequest(prRow)

                    client.execute(
                        "UPDATE ${PostgresDbManager.TBL_CHAT_MESSAGES} SET payment_req_uid = $1 WHERE msg_uid = $2;",
                        listOf(payReq.id, msgId)
                    )
                    client.execute(
                        "UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS} SET updated_stamp = CURRENT_TIMESTAMP WHERE room_uid = $1;",
                        listOf(roomId)
                    )
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                        SET last_read_msg_uid = GREATEST(COALESCE(last_read_msg_uid, 0), $1),
                            last_read_stamp = CURRENT_TIMESTAMP
                        WHERE room_uid = $2 AND member_uid = $3;
                        """.trimIndent(),
                        listOf(msgId, roomId, sender.id)
                    )
                    client.simpleQuery("COMMIT")
                    ChatMessage(
                        id = msgId,
                        roomId = roomId,
                        senderId = sender.id,
                        senderName = reqName,
                        senderLogin = reqLogin,
                        senderChatUsername = sender.chatUsername,
                        senderSecurityCode = senderCode,
                        senderAvatarAccent = sender.avatarAccent,
                        senderAvatarBase64 = sender.avatarBase64,
                        senderRole = sender.role,
                        senderHideRolePrefix = sender.hideRolePrefix,
                        senderIsPremium = sender.hasActivePremium(),
                        senderNickColor1 = sender.nickColor1,
                        senderNickColor2 = sender.nickColor2,
                        kind = ChatMessageKind.PAYMENT_REQUEST,
                        textContent = title,
                        paymentRequestId = payReq.id,
                        paymentRequest = payReq,
                        isUnlockedByViewer = true,
                        createdAt = createdStamp
                    )
                } catch (inner: Throwable) {
                    try {
                        client.simpleQuery("ROLLBACK")
                    } catch (_: Throwable) {
                    }
                    throw inner
                }
            }
            Result.success(savedMsg)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось отправить чек оплаты: $err", t))
        }
    }

    // --- Group Profile, Settings, Pin, Reactions, Mutes, Bans, Moderator Roles, Stealth Join & Geo ---

    suspend fun updateGroupProfile(
        actor: User,
        roomId: Int,
        newTitle: String,
        newDescription: String,
        newAvatarBase64: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanTitle = newTitle.trim()
        if (cleanTitle.length < 2) {
            return@withContext Result.failure(IllegalStateException("Название должно содержать минимум 2 символа"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val priv = getMemberPriv(client, roomId, actor.id)
                val canEdit = priv.hasAdminAuthority ||
                    (priv.groupRole == GroupRole.MODERATOR && priv.permissions.changeGroupInfo) ||
                    priv.settings.allowMembersChangeInfo
                if (!canEdit) {
                    throw IllegalStateException("Недостаточно прав для изменения профиля группы")
                }
                if (newAvatarBase64 != null) {
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS}
                        SET title_txt = $1, description_txt = $2, avatar_b64 = $3, updated_stamp = CURRENT_TIMESTAMP
                        WHERE room_uid = $4;
                        """.trimIndent(),
                        listOf(cleanTitle.take(150), newDescription.trim().take(1000), newAvatarBase64.trim(), roomId)
                    )
                } else {
                    client.execute(
                        """
                        UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS}
                        SET title_txt = $1, description_txt = $2, updated_stamp = CURRENT_TIMESTAMP
                        WHERE room_uid = $3;
                        """.trimIndent(),
                        listOf(cleanTitle.take(150), newDescription.trim().take(1000), roomId)
                    )
                }
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось обновить группу: $err", t))
        }
    }

    suspend fun updateGroupSettings(
        actor: User,
        roomId: Int,
        settings: GroupSettings
    ): Result<GroupSettings> = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                if (!hasRoomAdminRight(client, roomId, actor)) {
                    throw IllegalStateException("Настройки группы могут менять только создатель и администраторы группы")
                }
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS}
                    SET settings_json = $1, updated_stamp = CURRENT_TIMESTAMP
                    WHERE room_uid = $2;
                    """.trimIndent(),
                    listOf(settings.toJson(), roomId)
                )
            }
            Result.success(settings)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось сохранить настройки группы: $err", t))
        }
    }

    suspend fun pinMessage(actor: User, roomId: Int, msgId: Int): Result<Int> = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                val priv = getMemberPriv(client, roomId, actor.id)
                val canPin = !priv.roomKind.isGroupKind && priv.isMember ||
                    priv.hasAdminAuthority ||
                    (priv.groupRole == GroupRole.MODERATOR && priv.permissions.pinMessages) ||
                    priv.settings.allowMembersPinMessages
                if (!canPin) {
                    throw IllegalStateException("Недостаточно прав для закрепления сообщений")
                }
                val safeMsgId = msgId.coerceAtLeast(0)
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_ROOMS}
                    SET pinned_msg_uid = $1, updated_stamp = CURRENT_TIMESTAMP
                    WHERE room_uid = $2;
                    """.trimIndent(),
                    listOf(safeMsgId, roomId)
                )
            }
            Result.success(msgId.coerceAtLeast(0))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось закрепить сообщение: $err", t))
        }
    }

    suspend fun toggleMessageReaction(
        actor: User,
        roomId: Int,
        msgId: Int,
        emoji: String
    ): Result<List<ChatMessageReactionSummary>> = withContext(Dispatchers.IO) {
        val cleanEmoji = emoji.trim().take(20)
        if (cleanEmoji.isEmpty() || msgId <= 0 || roomId <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Некорректная реакция"))
        }
        try {
            val updatedList = PostgresDbManager.withDbConnection { client ->
                val priv = getMemberPriv(client, roomId, actor.id)
                if (priv.roomKind.isGroupKind && priv.isCurrentlyBanned()) {
                    throw IllegalStateException("Заблокированный участник не может ставить реакции")
                }
                val exists = client.execute(
                    """
                    SELECT 1 FROM ${PostgresDbManager.TBL_CHAT_MSG_REACTIONS}
                    WHERE msg_uid = $1 AND reactor_uid = $2 AND emoji_txt = $3;
                    """.trimIndent(),
                    listOf(msgId, actor.id, cleanEmoji)
                ).rows.isNotEmpty()
                if (exists) {
                    client.execute(
                        """
                        DELETE FROM ${PostgresDbManager.TBL_CHAT_MSG_REACTIONS}
                        WHERE msg_uid = $1 AND reactor_uid = $2 AND emoji_txt = $3;
                        """.trimIndent(),
                        listOf(msgId, actor.id, cleanEmoji)
                    )
                } else {
                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_CHAT_MSG_REACTIONS} (msg_uid, reactor_uid, emoji_txt)
                        VALUES ($1, $2, $3)
                        ON CONFLICT (msg_uid, reactor_uid, emoji_txt) DO NOTHING;
                        """.trimIndent(),
                        listOf(msgId, actor.id, cleanEmoji)
                    )
                }
                client.execute(
                    """
                    SELECT emoji_txt, COUNT(*) AS cnt, BOOL_OR(reactor_uid = $2) AS by_me
                    FROM ${PostgresDbManager.TBL_CHAT_MSG_REACTIONS}
                    WHERE msg_uid = $1
                    GROUP BY emoji_txt
                    ORDER BY MIN(created_stamp) ASC;
                    """.trimIndent(),
                    listOf(msgId, actor.id)
                ).rows.map { row ->
                    ChatMessageReactionSummary(
                        emoji = row.getString("emoji_txt") ?: "",
                        count = row.getInt("cnt", 1),
                        reactedByMe = row.getBoolean("by_me", false)
                    )
                }
            }
            Result.success(updatedList)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось обновить реакцию: $err", t))
        }
    }

    suspend fun muteGroupMember(
        actor: User,
        roomId: Int,
        targetUserId: Int,
        untilEpochMs: Long?
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (targetUserId == actor.id) {
            return@withContext Result.failure(IllegalStateException("Нельзя замутить самого себя"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val targetPriv = getMemberPriv(client, roomId, targetUserId)
                val isSuperActor = actor.isAdmin || actorPriv.isStealthAdmin
                val canMod = isSuperActor ||
                    actorPriv.hasAdminAuthority ||
                    (actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.banUsers && !targetPriv.hasAdminAuthority)
                if (!canMod) {
                    throw IllegalStateException("Недостаточно прав для выдачи мута")
                }
                if (targetPriv.groupRole == GroupRole.CREATOR && !isSuperActor) {
                    throw IllegalStateException("Нельзя замутить создателя группы")
                }
                val dbVal: Long? = when {
                    untilEpochMs == 0L -> null
                    untilEpochMs == null -> -1L
                    else -> untilEpochMs
                }
                client.execute(
                    "UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS} SET muted_until_ms = $1 WHERE room_uid = $2 AND member_uid = $3;",
                    listOf(dbVal, roomId, targetUserId)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось изменить мут: $err", t))
        }
    }

    suspend fun banGroupMember(
        actor: User,
        roomId: Int,
        targetUserId: Int,
        untilEpochMs: Long?,
        reason: String
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (targetUserId == actor.id) {
            return@withContext Result.failure(IllegalStateException("Нельзя заблокировать самого себя"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val targetPriv = getMemberPriv(client, roomId, targetUserId)
                val isSuperActor = actor.isAdmin || actorPriv.isStealthAdmin
                val canBan = isSuperActor ||
                    actorPriv.hasAdminAuthority ||
                    (actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.banUsers && !targetPriv.hasAdminAuthority)
                if (!canBan) {
                    throw IllegalStateException("Недостаточно прав для блокировки участника")
                }
                if (targetPriv.groupRole == GroupRole.CREATOR && !isSuperActor) {
                    throw IllegalStateException("Нельзя заблокировать создателя группы")
                }
                val cleanReason = reason.trim().take(300)
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET is_banned_in_group = TRUE, banned_until_ms = $1, ban_reason = $2
                    WHERE room_uid = $3 AND member_uid = $4;
                    """.trimIndent(),
                    listOf(untilEpochMs, cleanReason, roomId, targetUserId)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось заблокировать участника: $err", t))
        }
    }

    suspend fun unbanGroupMember(
        actor: User,
        roomId: Int,
        targetUserId: Int
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val isSuperActor = actor.isAdmin || actorPriv.isStealthAdmin
                val canUnban = isSuperActor ||
                    actorPriv.hasAdminAuthority ||
                    (actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.banUsers)
                if (!canUnban) {
                    throw IllegalStateException("Недостаточно прав для разблокировки")
                }
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET is_banned_in_group = FALSE, banned_until_ms = NULL, ban_reason = ''
                    WHERE room_uid = $1 AND member_uid = $2;
                    """.trimIndent(),
                    listOf(roomId, targetUserId)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось разблокировать участника: $err", t))
        }
    }

    suspend fun setGroupMemberRoleAndPerms(
        actor: User,
        roomId: Int,
        targetUserId: Int,
        newRole: GroupRole,
        permissions: GroupModeratorPermissions
    ): Result<List<ChatMember>> = withContext(Dispatchers.IO) {
        if (newRole == GroupRole.CREATOR) {
            return@withContext Result.failure(IllegalStateException("Роль создателя нельзя переназначить"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val actorPriv = getMemberPriv(client, roomId, actor.id)
                val targetPriv = getMemberPriv(client, roomId, targetUserId)
                val isSuperActor = actor.isAdmin || actorPriv.isStealthAdmin
                if (targetPriv.groupRole == GroupRole.CREATOR && !isSuperActor) {
                    throw IllegalStateException("Нельзя изменить роль создателя группы")
                }
                val isActorFullAdmin = isSuperActor || actorPriv.hasAdminAuthority
                val isActorModWithAppoint = actorPriv.groupRole == GroupRole.MODERATOR && actorPriv.permissions.appointModerators
                if (!isActorFullAdmin && !isActorModWithAppoint) {
                    throw IllegalStateException("У вас нет прав на назначение ролей в группе")
                }
                if (newRole == GroupRole.ADMIN && !isActorFullAdmin) {
                    throw IllegalStateException("Модератор не может назначать администраторов группы")
                }
                if (!isActorFullAdmin && targetPriv.hasAdminAuthority) {
                    throw IllegalStateException("Модератор не может менять права администратора группы")
                }
                val effectivePerms = when (newRole) {
                    GroupRole.ADMIN -> GroupModeratorPermissions.ALL
                    GroupRole.MODERATOR -> if (isActorFullAdmin) permissions else permissions.capTo(actorPriv.permissions)
                    else -> GroupModeratorPermissions()
                }
                val nextIsGroupAdmin = (newRole == GroupRole.ADMIN)
                val permsJson = if (newRole == GroupRole.MODERATOR) effectivePerms.toJson() else ""
                client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    SET is_group_admin = $1,
                        group_role = $2,
                        group_perms_json = $3
                    WHERE room_uid = $4 AND member_uid = $5;
                    """.trimIndent(),
                    listOf(nextIsGroupAdmin, newRole.dbValue, permsJson, roomId, targetUserId)
                )
            }
            Result.success(getRoomMembers(roomId, includeGhostMembers = actor.isAdmin))
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось изменить роль участника: $err", t))
        }
    }

    suspend fun stealthJoinGroup(actor: User, roomId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                val maxId = client.execute(
                    "SELECT COALESCE(MAX(msg_uid), 0) AS max_id FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} WHERE room_uid = $1;",
                    listOf(roomId)
                ).rows.firstOrNull()?.getInt("max_id", 0) ?: 0
                client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_CHAT_MEMBERS} (
                        room_uid, member_uid, is_group_admin, is_stealth_admin, is_ghost_member, group_role, last_read_msg_uid
                    )
                    VALUES ($1, $2, FALSE, TRUE, TRUE, 'MEMBER', $3)
                    ON CONFLICT (room_uid, member_uid) DO UPDATE
                    SET is_group_admin = FALSE,
                        is_stealth_admin = TRUE,
                        is_ghost_member = TRUE,
                        group_role = 'MEMBER';
                    """.trimIndent(),
                    listOf(roomId, actor.id, maxId)
                )
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось скрытно присоединиться: $err", t))
        }
    }

    suspend fun stealthLeaveGroup(actor: User, roomId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (!actor.isAdmin) {
            return@withContext Result.failure(IllegalStateException("Доступно только главному администратору"))
        }
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    """
                    DELETE FROM ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    WHERE room_uid = $1 AND member_uid = $2 AND COALESCE(is_ghost_member, FALSE) = TRUE;
                    """.trimIndent(),
                    listOf(roomId, actor.id)
                )
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось скрытно выйти: $err", t))
        }
    }

    suspend fun getGhostRoomIdsForAdmin(actorId: Int): Set<Int> = withContext(Dispatchers.IO) {
        if (actorId <= 0) return@withContext emptySet()
        try {
            PostgresDbManager.withDbConnection { client ->
                client.execute(
                    """
                    SELECT room_uid FROM ${PostgresDbManager.TBL_CHAT_MEMBERS}
                    WHERE member_uid = $1 AND COALESCE(is_ghost_member, FALSE) = TRUE;
                    """.trimIndent(),
                    listOf(actorId)
                ).rows.map { it.getInt("room_uid", 0) }.filter { it > 0 }.toSet()
            }
        } catch (_: Throwable) {
            emptySet()
        }
    }

    data class IncomingChatNotice(
        val maxMsgId: Int,
        val roomId: Int,
        val chatTitle: String
    )

    suspend fun getMaxChatMessageId(): Int? = withContext(Dispatchers.IO) {
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    "SELECT COALESCE(MAX(msg_uid), 0) AS max_id FROM ${PostgresDbManager.TBL_CHAT_MESSAGES};"
                )
                res.rows.firstOrNull()?.getInt("max_id", 0) ?: 0
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun fetchIncomingChatNotifications(
        userId: Int,
        sinceMsgId: Int
    ): List<IncomingChatNotice> = withContext(Dispatchers.IO) {
        if (userId <= 0 || sinceMsgId <= 0) return@withContext emptyList()
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT
                        m.room_uid,
                        MAX(m.msg_uid) AS max_msg_uid,
                        MAX(
                            CASE
                                WHEN r.kind_tag = 'DIRECT' THEN COALESCE(NULLIF(TRIM(su.title_first || ' ' || su.title_last), ''), su.entry_tag, 'Личный чат')
                                ELSE COALESCE(NULLIF(r.title_txt, ''), 'Групповой чат')
                            END
                        ) AS chat_title
                    FROM ${PostgresDbManager.TBL_CHAT_MESSAGES} m
                    INNER JOIN ${PostgresDbManager.TBL_CHAT_ROOMS} r ON r.room_uid = m.room_uid
                    INNER JOIN ${PostgresDbManager.TBL_CHAT_MEMBERS} cm
                        ON cm.room_uid = m.room_uid
                       AND cm.member_uid = $1
                       AND COALESCE(cm.is_ghost_member, FALSE) = FALSE
                       AND COALESCE(cm.is_banned_in_group, FALSE) = FALSE
                    LEFT JOIN ${PostgresDbManager.TBL_USERS} su ON su.rec_uid = m.sender_uid
                    WHERE m.msg_uid > $2
                      AND COALESCE(m.is_deleted, FALSE) = FALSE
                      AND m.sender_uid <> $1
                      AND NOT EXISTS (
                          SELECT 1 FROM ${PostgresDbManager.TBL_USER_BLOCKS} b
                          WHERE b.blocker_uid = $1 AND b.blocked_uid = m.sender_uid
                      )
                    GROUP BY m.room_uid
                    ORDER BY max_msg_uid ASC;
                    """.trimIndent(),
                    listOf(userId, sinceMsgId)
                )
                res.rows.map { row ->
                    IncomingChatNotice(
                        maxMsgId = row.getInt("max_msg_uid", 0),
                        roomId = row.getInt("room_uid", 0),
                        chatTitle = (row.getString("chat_title") ?: "Чат").ifBlank { "Чат" }
                    )
                }.filter { it.roomId > 0 && it.maxMsgId > sinceMsgId }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
