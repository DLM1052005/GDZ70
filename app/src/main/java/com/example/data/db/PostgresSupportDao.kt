package com.example.data.db

import com.example.data.model.SupportReplyUtils
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.model.User
import com.example.data.model.UserNoticeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PostgresSupportDao {

    private fun mapTicketRow(row: PgRow): SupportTicket {
        return SupportTicket(
            id = row.getInt("ticket_uid", 0),
            authorId = row.getInt("author_uid", 0),
            authorName = row.getString("author_name") ?: "",
            authorLogin = row.getString("author_login") ?: "",
            authorClass = row.getString("author_class") ?: "",
            reasonCategory = row.getString("reason_category") ?: "",
            userMessage = row.getString("user_message") ?: "",
            attachedWarningId = row.getIntOrNull("attached_warn_id"),
            attachedWarningSummary = row.getString("attached_warn_summary") ?: "",
            attachedAiChatId = row.getString("attached_chat_id"),
            attachedAiChatTitle = row.getString("attached_chat_title") ?: "",
            attachedAiChatJson = row.getString("attached_chat_json") ?: "",
            status = SupportTicketStatus.fromString(row.getString("status_tag")),
            reviewerId = row.getInt("reviewer_uid", 0),
            reviewerName = row.getString("reviewer_name") ?: "",
            adminReply = row.getString("admin_reply") ?: "",
            createdAt = row.getString("created_stamp") ?: "",
            updatedAt = row.getString("updated_stamp") ?: "",
            authorIsPremium = row.getBoolean("author_is_premium", false)
        )
    }

    suspend fun createTicket(
        author: User,
        reasonCategory: String,
        userMessage: String,
        attachedWarningId: Int?,
        attachedWarningSummary: String,
        attachedAiChatId: String?,
        attachedAiChatTitle: String,
        attachedAiChatJson: String
    ): Result<SupportTicket> = withContext(Dispatchers.IO) {
        val cleanReason = reasonCategory.trim()
        val cleanMsg = userMessage.trim()
        if (cleanReason.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Выберите причину обращения"))
        }
        if (cleanMsg.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Опишите суть обращения или жалобы"))
        }
        try {
            val created = PostgresDbManager.withDbConnection { client ->
                val sql = """
                    INSERT INTO ${PostgresDbManager.TBL_SUPPORT_TICKETS} (
                        author_uid, author_name, author_login, author_class,
                        reason_category, user_message,
                        attached_warn_id, attached_warn_summary,
                        attached_chat_id, attached_chat_title, attached_chat_json,
                        status_tag, created_stamp, updated_stamp
                    )
                    VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, 'PENDING', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    RETURNING *;
                """.trimIndent()
                val res = client.execute(
                    sql,
                    listOf(
                        author.id,
                        author.fullName.ifBlank { author.login },
                        author.login,
                        author.schoolClass,
                        cleanReason.take(195),
                        cleanMsg,
                        attachedWarningId,
                        attachedWarningSummary,
                        attachedAiChatId,
                        attachedAiChatTitle.take(245),
                        attachedAiChatJson
                    )
                )
                val row = res.rows.firstOrNull()
                    ?: throw IllegalStateException("Сервер не сохранил обращение")
                mapTicketRow(row)
            }
            Result.success(created)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось отправить обращение: $err", t))
        }
    }

    suspend fun getMyTickets(authorId: Int): List<SupportTicket> = withContext(Dispatchers.IO) {
        if (authorId <= 0) return@withContext emptyList()
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT * FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS}
                    WHERE author_uid = $1
                    ORDER BY ticket_uid DESC
                    LIMIT 100;
                    """.trimIndent(),
                    listOf(authorId)
                )
                res.rows.map(::mapTicketRow)
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun getTicketsForStaff(
        techSectionOnly: Boolean,
        statusFilter: SupportTicketStatus?
    ): List<SupportTicket> = withContext(Dispatchers.IO) {
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val params = mutableListOf<Any?>()
                val where = StringBuilder(" WHERE 1=1")
                if (techSectionOnly) {
                    where.append(" AND t.status_tag = 'TECH_SECTION'")
                } else {
                    where.append(" AND t.status_tag <> 'TECH_SECTION'")
                    if (statusFilter != null && statusFilter != SupportTicketStatus.TECH_SECTION) {
                        params.add(statusFilter.name)
                        where.append(" AND t.status_tag = $${params.size}")
                    }
                }
                val orderClause = if (statusFilter == null && !techSectionOnly) {
                    "ORDER BY author_is_premium DESC, CASE WHEN t.status_tag = 'PENDING' THEN 0 WHEN t.status_tag = 'IN_REVIEW' THEN 1 ELSE 2 END ASC, t.ticket_uid DESC"
                } else {
                    "ORDER BY author_is_premium DESC, t.ticket_uid DESC"
                }
                val res = client.execute(
                    """
                    SELECT t.*,
                           (COALESCE(u.vip_flag, FALSE) AND (u.premium_until_ms IS NULL OR u.premium_until_ms <= 0 OR u.premium_until_ms > (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT)) AS author_is_premium
                    FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS} t
                    LEFT JOIN ${PostgresDbManager.TBL_USERS} u ON u.rec_uid = t.author_uid
                    $where
                    $orderClause
                    LIMIT 200;
                    """.trimIndent(),
                    params
                )
                res.rows.map(::mapTicketRow)
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            emptyList()
        }
    }

    suspend fun claimTicketForReview(ticketId: Int, reviewer: User): Result<SupportTicket> = withContext(Dispatchers.IO) {
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val reviewerLabel = reviewer.fullName.ifBlank { reviewer.login }
                val claimRes = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_SUPPORT_TICKETS}
                    SET status_tag = 'IN_REVIEW',
                        reviewer_uid = $1,
                        reviewer_name = $2,
                        updated_stamp = CURRENT_TIMESTAMP
                    WHERE ticket_uid = $3
                      AND status_tag = 'PENDING'
                      AND ($4 OR author_uid <> $1)
                    RETURNING *;
                    """.trimIndent(),
                    listOf(reviewer.id, reviewerLabel, ticketId, reviewer.isAdmin)
                )
                val row = claimRes.rows.firstOrNull() ?: run {
                    val existing = client.execute(
                        "SELECT * FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS} WHERE ticket_uid = $1;",
                        listOf(ticketId)
                    ).rows.firstOrNull()
                        ?: throw IllegalStateException("Обращение не найдено")
                    if (!reviewer.isAdmin && existing.getInt("author_uid", 0) == reviewer.id) {
                        throw IllegalStateException("Модератор не может рассматривать собственную жалобу")
                    }
                    existing
                }
                mapTicketRow(row)
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось открыть обращение: $err", t))
        }
    }

    suspend fun resolveTicket(
        ticketId: Int,
        reviewer: User,
        newStatus: SupportTicketStatus,
        rawReply: String,
        hideNickname: Boolean = false
    ): Result<SupportTicket> = withContext(Dispatchers.IO) {
        val reviewerLabel = if (hideNickname) {
            "Поддержка GDZai"
        } else {
            reviewer.fullName.ifBlank { reviewer.login }
        }
        val baseReply = rawReply.trim().ifBlank {
            when (newStatus) {
                SupportTicketStatus.APPROVED -> "Ваше обращение одобрено"
                SupportTicketStatus.REJECTED -> "Обращение отклонено"
                SupportTicketStatus.TECH_SECTION -> "Ваше обращение передано в технический раздел"
                SupportTicketStatus.IN_REVIEW -> "Обращение взято на рассмотрение"
                SupportTicketStatus.PENDING -> "Обращение ожидает ответа"
            }
        }
        val finalReply = SupportReplyUtils.appendSignature(baseReply)
        try {
            val updated = PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    UPDATE ${PostgresDbManager.TBL_SUPPORT_TICKETS}
                    SET status_tag = $1,
                        reviewer_uid = $2,
                        reviewer_name = $3,
                        admin_reply = $4,
                        updated_stamp = CURRENT_TIMESTAMP
                    WHERE ticket_uid = $5
                      AND ($6 OR author_uid <> $2)
                    RETURNING *;
                    """.trimIndent(),
                    listOf(newStatus.name, reviewer.id, reviewerLabel, finalReply, ticketId, reviewer.isAdmin)
                )
                val row = res.rows.firstOrNull() ?: run {
                    val existing = client.execute(
                        "SELECT author_uid FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS} WHERE ticket_uid = $1;",
                        listOf(ticketId)
                    ).rows.firstOrNull()
                    if (existing != null && !reviewer.isAdmin && existing.getInt("author_uid", 0) == reviewer.id) {
                        throw IllegalStateException("Модератор не может рассматривать собственную жалобу")
                    }
                    throw IllegalStateException("Обращение не найдено")
                }
                val ticket = mapTicketRow(row)
                val noticeTitle = "Поддержка #$ticketId: ${newStatus.displayLabel}"
                PostgresDbManager.insertUserNotice(
                    client = client,
                    targetUserId = ticket.authorId,
                    type = UserNoticeType.SUPPORT_REPLY,
                    title = noticeTitle,
                    message = finalReply,
                    reason = ticket.reasonCategory,
                    issuerName = reviewerLabel
                )
                ticket
            }
            Result.success(updated)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось обновить статус жалобы: $err", t))
        }
    }

    data class SupportNotifySnapshot(
        val maxTicketId: Int,
        val unreviewedCount: Int,
        val hasNewVisibleTicket: Boolean
    )

    suspend fun fetchSupportNotifySnapshot(
        actorId: Int,
        isAdmin: Boolean,
        sinceTicketId: Int
    ): SupportNotifySnapshot? = withContext(Dispatchers.IO) {
        if (actorId <= 0) return@withContext null
        try {
            PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT
                        COALESCE(MAX(ticket_uid), 0) AS max_id,
                        COUNT(*) FILTER (WHERE status_tag IN ('PENDING', 'IN_REVIEW')) AS unrev_cnt,
                        COUNT(*) FILTER (
                            WHERE ticket_uid > $1
                              AND ($2 OR author_uid <> $3)
                        ) AS new_vis_cnt
                    FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS};
                    """.trimIndent(),
                    listOf(sinceTicketId.coerceAtLeast(0), isAdmin, actorId)
                )
                val row = res.rows.firstOrNull() ?: return@withDbConnection null
                SupportNotifySnapshot(
                    maxTicketId = row.getInt("max_id", 0),
                    unreviewedCount = row.getInt("unrev_cnt", 0),
                    hasNewVisibleTicket = row.getInt("new_vis_cnt", 0) > 0
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    data class MyTicketStatusSnapshot(
        val ticketId: Int,
        val status: SupportTicketStatus
    )

    suspend fun fetchMyTicketStatusesForNotify(authorId: Int): List<MyTicketStatusSnapshot>? =
        withContext(Dispatchers.IO) {
            if (authorId <= 0) return@withContext null
            try {
                PostgresDbManager.withDbConnection { client ->
                    val res = client.execute(
                        """
                        SELECT ticket_uid, status_tag
                        FROM ${PostgresDbManager.TBL_SUPPORT_TICKETS}
                        WHERE author_uid = $1
                        ORDER BY ticket_uid DESC
                        LIMIT 60;
                        """.trimIndent(),
                        listOf(authorId)
                    )
                    res.rows.map { row ->
                        MyTicketStatusSnapshot(
                            ticketId = row.getInt("ticket_uid", 0),
                            status = SupportTicketStatus.fromString(row.getString("status_tag"))
                        )
                    }.filter { it.ticketId > 0 }
                }
            } catch (_: Throwable) {
                null
            }
        }
}
