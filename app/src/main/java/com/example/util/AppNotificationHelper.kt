package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.SupportTicketStatus

object AppNotificationHelper {
    private const val CHANNEL_SUPPORT = "gdz_support_alerts"
    private const val CHANNEL_ADMIN_MESSAGES = "gdzai_admin_messages"
    private const val LEGACY_CHANNEL_CHATS = "gdz_chat_alerts"
    private const val LEGACY_CHANNEL_BG_SYNC = "gdz_bg_sync"

    const val LEGACY_NOTIFY_ID_BG_SYNC = 41001
    private const val NOTIFY_ID_SUPPORT = 42001
    private const val NOTIFY_ID_MY_TICKET_BASE = 42500
    private const val NOTIFY_ID_ADMIN_MSG_BASE = 44000

    fun ensureChannels(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(LEGACY_NOTIFY_ID_BG_SYNC)
        } catch (_: Throwable) {
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            manager.deleteNotificationChannel(LEGACY_CHANNEL_BG_SYNC)
        } catch (_: Throwable) {
        }
        try {
            manager.deleteNotificationChannel(LEGACY_CHANNEL_CHATS)
        } catch (_: Throwable) {
        }
        val supportCh = NotificationChannel(
            CHANNEL_SUPPORT,
            "Жалобы и поддержка GDZai",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Уведомления о новых жалобах и ответах по вашим обращениям"
        }
        val adminCh = NotificationChannel(
            CHANNEL_ADMIN_MESSAGES,
            "Сообщения администрации GDZai",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Личные сообщения от администрации GDZai"
        }
        manager.createNotificationChannel(supportCh)
        manager.createNotificationChannel(adminCh)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun mainPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    fun showSupportComplaintNotification(context: Context, unreviewedCount: Int) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val count = unreviewedCount.coerceAtLeast(1)
        val body = "новая жалоба | $count"
        val notification = NotificationCompat.Builder(context, CHANNEL_SUPPORT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GDZai • Поддержка")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, NOTIFY_ID_SUPPORT))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFY_ID_SUPPORT, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showMyComplaintStatusNotification(
        context: Context,
        ticketId: Int,
        status: SupportTicketStatus
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val body = when (status) {
            SupportTicketStatus.IN_REVIEW -> "Вашу жалобу #$ticketId взяли на рассмотрение"
            SupportTicketStatus.APPROVED,
            SupportTicketStatus.REJECTED,
            SupportTicketStatus.TECH_SECTION -> "По вашей жалобе #$ticketId вынесен вердикт: ${status.displayLabel}"
            SupportTicketStatus.PENDING -> return
        }
        val notifyId = NOTIFY_ID_MY_TICKET_BASE + (ticketId.coerceAtLeast(1) % 400)
        val notification = NotificationCompat.Builder(context, CHANNEL_SUPPORT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GDZai • Ваша жалоба")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, notifyId))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notifyId, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showAdminDirectNoticeNotification(
        context: Context,
        noticeId: Int,
        title: String,
        issuerName: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val cleanTitle = title.trim().ifBlank { "Новое сообщение от администрации" }
        val cleanIssuer = issuerName.trim().ifBlank { "Администрация GDZai" }
        val body = "$cleanTitle • от $cleanIssuer"
        val notifyId = NOTIFY_ID_ADMIN_MSG_BASE + (noticeId.coerceAtLeast(1) % 4000)
        val notification = NotificationCompat.Builder(context, CHANNEL_ADMIN_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GDZai • Сообщение")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, notifyId))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notifyId, notification)
        } catch (_: SecurityException) {
        }
    }
}
