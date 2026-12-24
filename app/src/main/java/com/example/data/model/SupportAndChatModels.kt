package com.example.data.model

import java.util.Locale

enum class SupportTicketStatus(val displayLabel: String) {
    PENDING("Ожидает"),
    IN_REVIEW("На рассмотрении"),
    APPROVED("Одобрено"),
    REJECTED("Отказано"),
    TECH_SECTION("Передано в тех. раздел");

    companion object {
        fun fromString(raw: String?): SupportTicketStatus {
            return entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

data class SupportTicket(
    val id: Int = 0,
    val authorId: Int = 0,
    val authorName: String = "",
    val authorLogin: String = "",
    val authorClass: String = "",
    val reasonCategory: String = "",
    val userMessage: String = "",
    val attachedWarningId: Int? = null,
    val attachedWarningSummary: String = "",
    val attachedAiChatId: String? = null,
    val attachedAiChatTitle: String = "",
    val attachedAiChatJson: String = "",
    val status: SupportTicketStatus = SupportTicketStatus.PENDING,
    val reviewerId: Int = 0,
    val reviewerName: String = "",
    val adminReply: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val authorIsPremium: Boolean = false
)

object SupportReplyUtils {
    const val SIGNATURE = "| с уважением администрация GDZai"

    fun appendSignature(reply: String): String {
        val clean = reply.trim()
        if (clean.isBlank()) return SIGNATURE
        return if (clean.endsWith(SIGNATURE, ignoreCase = true)) {
            clean
        } else {
            "$clean $SIGNATURE"
        }
    }

    val quickTemplates = listOf(
        "Рассмотрели вашу жалобу — предупреждение будет пересмотрено",
        "Жалоба отклонена: нарушений не обнаружено",
        "Спасибо за обращение, передали информацию в технический отдел",
        "Проблема исправлена, проверьте пожалуйста повторно"
    )

    val standardReasons = listOf(
        "Ошибка в работе нейросети",
        "Ошибка в работе приложения",
        "Предложение по улучшению",
        "Жалоба на пользователя или модератора",
        "Вопрос по подписке или монетам",
        "Другое"
    )
}

data class AppUpdateInfo(
    val id: Int = 0,
    val versionCode: Int = 1,
    val versionName: String = "1.0",
    val releaseNotes: String = "",
    val allowLater: Boolean = true,
    val apkFileName: String = "gdzai-update.apk",
    val apkSizeBytes: Long = 0L,
    val uploadedBy: String = "",
    val createdAt: String = ""
)

object AppVersionUtils {
    fun formatNextVersionName(currentVersionName: String): String {
        val cleaned = currentVersionName.trim().replace(',', '.')
        val num = cleaned.toDoubleOrNull()
        if (num != null) {
            return String.format(Locale.US, "%.2f", num + 0.01)
        }
        val parts = parseVersionTuple(cleaned)
        return if (parts.size >= 2) {
            val minor = parts[1] + 1
            "${parts[0]}.${minor.toString().padStart(2, '0')}"
        } else {
            "1.01"
        }
    }

    fun parseVersionTuple(versionName: String): List<Int> {
        val cleaned = versionName.trim().replace(',', '.')
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { seg ->
            seg.filter { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun compareVersionNames(a: String, b: String): Int {
        val pa = parseVersionTuple(a)
        val pb = parseVersionTuple(b)
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isRemoteUpdateNewer(
        remoteVersionCode: Int,
        remoteVersionName: String,
        localVersionCode: Int,
        localVersionName: String
    ): Boolean {
        val cmp = compareVersionNames(remoteVersionName, localVersionName)
        if (cmp > 0) return true
        if (cmp == 0 && remoteVersionCode > localVersionCode) return true
        return false
    }
}

enum class ChatRoomKind {
    DIRECT,
    GROUP,
    GEO_GROUP;

    val isGroupKind: Boolean
        get() = this == GROUP || this == GEO_GROUP

    companion object {
        fun fromString(raw: String?): ChatRoomKind {
            return when (raw?.trim()?.uppercase()) {
                "GEO_GROUP" -> GEO_GROUP
                "GROUP" -> GROUP
                else -> DIRECT
            }
        }
    }
}

enum class GroupRole(val dbValue: String, val displayLabel: String) {
    CREATOR("CREATOR", "Создатель"),
    ADMIN("ADMIN", "Админ группы"),
    MODERATOR("MODERATOR", "Модератор группы"),
    MEMBER("MEMBER", "Участник");

    companion object {
        fun fromString(raw: String?, fallbackIsAdmin: Boolean = false): GroupRole {
            return entries.firstOrNull { it.dbValue.equals(raw?.trim(), ignoreCase = true) }
                ?: if (fallbackIsAdmin) ADMIN else MEMBER
        }
    }
}

data class GroupModeratorPermissions(
    val changeGroupInfo: Boolean = false,
    val deleteMessages: Boolean = true,
    val banUsers: Boolean = true,
    val pinMessages: Boolean = true,
    val appointModerators: Boolean = false
) {
    fun hasAny(): Boolean =
        changeGroupInfo || deleteMessages || banUsers || pinMessages || appointModerators

    fun capTo(actorPerms: GroupModeratorPermissions): GroupModeratorPermissions =
        GroupModeratorPermissions(
            changeGroupInfo = changeGroupInfo && actorPerms.changeGroupInfo,
            deleteMessages = deleteMessages && actorPerms.deleteMessages,
            banUsers = banUsers && actorPerms.banUsers,
            pinMessages = pinMessages && actorPerms.pinMessages,
            appointModerators = appointModerators && actorPerms.appointModerators
        )

    fun toJson(): String {
        val obj = org.json.JSONObject()
        obj.put("changeGroupInfo", changeGroupInfo)
        obj.put("deleteMessages", deleteMessages)
        obj.put("banUsers", banUsers)
        obj.put("pinMessages", pinMessages)
        obj.put("appointModerators", appointModerators)
        return obj.toString()
    }

    companion object {
        val ALL = GroupModeratorPermissions(
            changeGroupInfo = true,
            deleteMessages = true,
            banUsers = true,
            pinMessages = true,
            appointModerators = true
        )

        val DEFAULT_MOD = GroupModeratorPermissions(
            changeGroupInfo = false,
            deleteMessages = true,
            banUsers = true,
            pinMessages = true,
            appointModerators = false
        )

        fun fromJson(raw: String?): GroupModeratorPermissions {
            if (raw.isNullOrBlank()) return GroupModeratorPermissions()
            return try {
                val obj = org.json.JSONObject(raw)
                GroupModeratorPermissions(
                    changeGroupInfo = obj.optBoolean("changeGroupInfo", false),
                    deleteMessages = obj.optBoolean("deleteMessages", false),
                    banUsers = obj.optBoolean("banUsers", false),
                    pinMessages = obj.optBoolean("pinMessages", false),
                    appointModerators = obj.optBoolean("appointModerators", false)
                )
            } catch (_: Throwable) {
                GroupModeratorPermissions()
            }
        }
    }
}

data class GroupSettings(
    val allowMembersSendMessages: Boolean = true,
    val allowMembersSendMedia: Boolean = true,
    val allowMembersPinMessages: Boolean = false,
    val allowMembersChangeInfo: Boolean = false,
    val allowMembersInviteUsers: Boolean = true,
    val slowModeSeconds: Int = 0
) {
    fun toJson(): String {
        val obj = org.json.JSONObject()
        obj.put("allowMembersSendMessages", allowMembersSendMessages)
        obj.put("allowMembersSendMedia", allowMembersSendMedia)
        obj.put("allowMembersPinMessages", allowMembersPinMessages)
        obj.put("allowMembersChangeInfo", allowMembersChangeInfo)
        obj.put("allowMembersInviteUsers", allowMembersInviteUsers)
        obj.put("slowModeSeconds", slowModeSeconds.coerceAtLeast(0))
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): GroupSettings {
            if (raw.isNullOrBlank()) return GroupSettings()
            return try {
                val obj = org.json.JSONObject(raw)
                GroupSettings(
                    allowMembersSendMessages = obj.optBoolean("allowMembersSendMessages", true),
                    allowMembersSendMedia = obj.optBoolean("allowMembersSendMedia", true),
                    allowMembersPinMessages = obj.optBoolean("allowMembersPinMessages", false),
                    allowMembersChangeInfo = obj.optBoolean("allowMembersChangeInfo", false),
                    allowMembersInviteUsers = obj.optBoolean("allowMembersInviteUsers", true),
                    slowModeSeconds = obj.optInt("slowModeSeconds", 0).coerceAtLeast(0)
                )
            } catch (_: Throwable) {
                GroupSettings()
            }
        }
    }
}

data class ChatMessageReactionSummary(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean
)

object ChatReactionsCatalog {
    val emojis: List<String> = listOf(
        "👍", "❤️", "🔥", "😂", "😍", "👏",
        "🎉", "🤝", "😎", "🤔", "🤯", "😢",
        "😡", "🙏", "👀", "💯", "⚡", "⭐",
        "🚀", "💡", "✅", "❌", "🎯", "💎"
    )
}

data class ChatRoom(
    val id: Int = 0,
    val kind: ChatRoomKind = ChatRoomKind.DIRECT,
    val title: String = "",
    val description: String = "",
    val avatarBase64: String = "",
    val creatorId: Int = 0,
    val avatarAccent: String = "cyan",
    val settingsJson: String = "",
    val pinnedMessageId: Int = 0,
    val pinnedMessagePreview: String = "",
    val pinnedMessageSenderName: String = "",
    val lastMessagePreview: String = "",
    val lastMessageAt: String = "",
    val peerUserId: Int = 0,
    val peerFullName: String = "",
    val peerLogin: String = "",
    val peerChatUsername: String = "",
    val peerClass: String = "",
    val peerRole: UserRole = UserRole.STUDENT,
    val peerIsPremium: Boolean = false,
    val peerNickColor1: String = "",
    val peerNickColor2: String = "",
    val peerBio: String = "",
    val peerAvatarAccent: String = "cyan",
    val peerAvatarBase64: String = "",
    val peerHideRolePrefix: Boolean = false,
    val peerIsOnline: Boolean = false,
    val peerLastSeenAt: String = "",
    val peerActiveBackgroundId: Int = 0,
    val peerBgCropsJson: String = "",
    val membersCount: Int = 2,
    val unreadCount: Int = 0,
    val myLastReadMsgId: Int = 0
) {
    fun isAnyGroup(): Boolean = kind.isGroupKind

    fun parsedSettings(): GroupSettings = GroupSettings.fromJson(settingsJson)

    fun displayTitle(): String {
        return when (kind) {
            ChatRoomKind.GEO_GROUP, ChatRoomKind.GROUP -> title.ifBlank { "Группа #$id" }
            ChatRoomKind.DIRECT -> peerFullName.ifBlank { peerLogin.ifBlank { peerChatUsername.ifBlank { title } } }
        }
    }

    fun displayHandle(): String {
        return when (kind) {
            ChatRoomKind.GEO_GROUP, ChatRoomKind.GROUP -> "Участников: $membersCount"
            ChatRoomKind.DIRECT -> {
                val handle = peerLogin.trim().ifBlank { peerChatUsername.trim() }
                if (handle.isNotBlank()) "@$handle" else ""
            }
        }
    }
}

data class ChatMember(
    val userId: Int = 0,
    val login: String = "",
    val chatUsername: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val schoolClass: String = "",
    val role: UserRole = UserRole.STUDENT,
    val isPremium: Boolean = false,
    val nickColor1: String = "",
    val nickColor2: String = "",
    val bio: String = "",
    val avatarAccent: String = "cyan",
    val avatarBase64: String = "",
    val hideRolePrefix: Boolean = false,
    val isOnlineNow: Boolean = false,
    val lastSeenAt: String = "",
    val activeBackgroundId: Int = 0,
    val bgCropsJson: String = "",
    val isGroupAdmin: Boolean = false,
    val isStealthAdmin: Boolean = false,
    val isGhostMember: Boolean = false,
    val groupRole: GroupRole = GroupRole.MEMBER,
    val groupPermsJson: String = "",
    val mutedUntilEpochMs: Long? = null,
    val isBannedInGroup: Boolean = false,
    val bannedUntilEpochMs: Long? = null,
    val banReason: String = "",
    val lastReadMsgId: Int = 0,
    val lastReadAt: String = ""
) {
    val fullName: String
        get() = "$firstName $lastName".trim().ifBlank { login.ifBlank { chatUsername } }

    val effectiveUsername: String
        get() = login.trim().ifBlank { chatUsername.trim() }

    /** Functional group management authority (includes stealth admins). Never shown as visible badge if only isStealthAdmin! */
    val hasGroupAdminAuthority: Boolean
        get() = isGroupAdmin || isStealthAdmin || groupRole == GroupRole.CREATOR || groupRole == GroupRole.ADMIN

    fun isCurrentlyMuted(nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = mutedUntilEpochMs ?: return false
        return until < 0L || nowMs < until
    }

    fun isCurrentlyBanned(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isBannedInGroup) return false
        val until = bannedUntilEpochMs ?: return true
        return until < 0L || nowMs < until
    }

    fun effectiveGroupPermissions(): GroupModeratorPermissions {
        if (hasGroupAdminAuthority) return GroupModeratorPermissions.ALL
        if (groupRole == GroupRole.MODERATOR) return GroupModeratorPermissions.fromJson(groupPermsJson)
        return GroupModeratorPermissions()
    }

    fun canDeleteMessages(settings: GroupSettings = GroupSettings()): Boolean =
        hasGroupAdminAuthority || (groupRole == GroupRole.MODERATOR && effectiveGroupPermissions().deleteMessages)

    fun canBanOrMute(): Boolean =
        hasGroupAdminAuthority || (groupRole == GroupRole.MODERATOR && effectiveGroupPermissions().banUsers)

    fun canPinMessages(settings: GroupSettings = GroupSettings()): Boolean =
        hasGroupAdminAuthority ||
            (groupRole == GroupRole.MODERATOR && effectiveGroupPermissions().pinMessages) ||
            settings.allowMembersPinMessages

    fun canChangeInfo(settings: GroupSettings = GroupSettings()): Boolean =
        hasGroupAdminAuthority ||
            (groupRole == GroupRole.MODERATOR && effectiveGroupPermissions().changeGroupInfo) ||
            settings.allowMembersChangeInfo

    fun canAppointModerators(): Boolean =
        hasGroupAdminAuthority || (groupRole == GroupRole.MODERATOR && effectiveGroupPermissions().appointModerators)

    fun canAppointAdmins(): Boolean =
        groupRole == GroupRole.CREATOR || isStealthAdmin || groupRole == GroupRole.ADMIN

    fun canInviteUsers(settings: GroupSettings = GroupSettings()): Boolean =
        hasGroupAdminAuthority || settings.allowMembersInviteUsers

    fun toUser(): User = User(
        id = userId,
        login = login,
        firstName = firstName,
        lastName = lastName,
        schoolClass = schoolClass,
        role = role,
        isPremium = isPremium,
        nickColor1 = nickColor1,
        nickColor2 = nickColor2,
        bio = bio,
        avatarAccent = avatarAccent,
        avatarBase64 = avatarBase64,
        hideRolePrefix = hideRolePrefix,
        isOnlineNow = isOnlineNow,
        lastSeenAt = lastSeenAt,
        chatUsername = chatUsername,
        activeBackgroundId = activeBackgroundId,
        bgCropsJson = bgCropsJson
    )
}

enum class ChatMessageKind {
    TEXT,
    IMAGE,
    VOICE,
    SHARED_MATERIAL,
    SHARED_AI_CHAT,
    PAYMENT_REQUEST;

    companion object {
        fun fromString(raw: String?): ChatMessageKind {
            val clean = raw?.trim().orEmpty().uppercase()
            return when (clean) {
                "AI_CHAT" -> SHARED_AI_CHAT
                "MATERIAL" -> SHARED_MATERIAL
                else -> entries.firstOrNull { it.name == clean } ?: TEXT
            }
        }
    }
}

data class ChatMessage(
    val id: Int = 0,
    val roomId: Int = 0,
    val senderId: Int = 0,
    val senderName: String = "",
    val senderLogin: String = "",
    val senderChatUsername: String = "",
    val senderSecurityCode: String = "",
    val senderAvatarAccent: String = "cyan",
    val senderAvatarBase64: String = "",
    val senderRole: UserRole = UserRole.STUDENT,
    val senderGroupRole: GroupRole = GroupRole.MEMBER,
    val senderHideRolePrefix: Boolean = false,
    val senderIsPremium: Boolean = false,
    val senderNickColor1: String = "",
    val senderNickColor2: String = "",
    val kind: ChatMessageKind = ChatMessageKind.TEXT,
    val textContent: String = "",
    val replyToMsgId: Int? = null,
    val replySenderName: String = "",
    val replyPreview: String = "",
    val forwardedFromName: String = "",
    val mediaName: String = "",
    val mediaBase64: String? = null,
    val voiceDurationSec: Int = 0,
    val sharedMaterialId: Int? = null,
    val sharedMaterialTitle: String = "",
    val sharedMaterialSubject: String = "",
    val sharedMaterialClass: String = "",
    val sharedMaterialIsPremium: Boolean = false,
    val sharedAiChatId: String = "",
    val sharedAiChatTitle: String = "",
    val sharedAiChatJson: String = "",
    val coinPrice: Int = 0,
    val paymentRequestId: Int = 0,
    val paymentRequest: ChatPaymentRequest? = null,
    val reactions: List<ChatMessageReactionSummary> = emptyList(),
    val isUnlockedByViewer: Boolean = true,
    val isEdited: Boolean = false,
    val editedAt: String = "",
    val isDeleted: Boolean = false,
    val deletedAt: String = "",
    val deletedByName: String = "",
    val isReadByPeer: Boolean = false,
    val createdAt: String = ""
)

data class ChatMessageEditRecord(
    val id: Int = 0,
    val msgId: Int = 0,
    val roomId: Int = 0,
    val editorUserId: Int = 0,
    val editorName: String = "",
    val oldText: String = "",
    val newText: String = "",
    val editedAt: String = ""
)

object ChatCoinEconomics {
    /**
     * 50% commission rounded IN FAVOR of the seller (e.g. price 5 -> seller gets 3, platform fee 2; price 1 -> seller 1).
     */
    fun computeSellerShare(price: Int): Int {
        if (price <= 0) return 0
        return (price + 1) / 2
    }

    fun computeCommission(price: Int): Int {
        if (price <= 0) return 0
        return (price - computeSellerShare(price)).coerceAtLeast(0)
    }
}
