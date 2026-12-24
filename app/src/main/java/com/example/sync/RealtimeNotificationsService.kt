package com.example.sync

import android.app.NotificationManager
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.example.data.repository.GdzRepository
import com.example.util.AppNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Legacy service entry kept purely to cancel any lingering foreground notification on upgrades.
 * Notifications are polled cleanly via BackgroundSyncJobService and in-app active polling,
 * without displaying any persistent background status bar notification.
 */
class RealtimeNotificationsService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        AppNotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AppNotificationHelper.ensureChannels(this)
        stopSelf()
        return START_NOT_STICKY
    }
}

/**
 * Периодический планировщик Android JobScheduler: проверяет новые ответы на жалобы,
 * входящие жалобы (для админов/модераторов) и личные сообщения от администрации
 * без показа фонового баннера.
 */
class BackgroundSyncJobService : JobService() {
    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!BackgroundSyncController.shouldRunBackgroundSync(applicationContext)) {
            jobFinished(params, false)
            return false
        }
        jobScope.launch {
            try {
                AppNotificationHelper.ensureChannels(applicationContext)
                GdzRepository(applicationContext).pollNotificationsOnlyBackground()
            } catch (_: Throwable) {
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        jobScope.cancel()
        return true
    }
}

/**
 * Восстановление расписания уведомлений после перезагрузки устройства или обновления APK.
 */
class BackgroundSyncBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_RESTART_SYNC
        ) {
            BackgroundSyncController.syncWithState(context.applicationContext)
        }
    }

    companion object {
        const val ACTION_RESTART_SYNC = "com.example.sync.ACTION_RESTART_SYNC"
    }
}

object BackgroundSyncController {
    private const val JOB_ID_PERIODIC_SYNC = 42091

    fun shouldRunBackgroundSync(context: Context): Boolean {
        val prefs = context.getSharedPreferences("gdz_app_prefs", Context.MODE_PRIVATE)
        val userId = prefs.getInt("user_id", -1)
        val login = prefs.getString("user_login", "").orEmpty()
        if (userId <= 0 || login.isBlank()) return false
        if (prefs.getBoolean("user_is_banned", false)) return false
        if (!prefs.getBoolean("user_notify_support_app", true)) return false
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (mgr != null && !mgr.areNotificationsEnabled()) return false
        return true
    }

    fun syncWithState(context: Context) {
        val appCtx = context.applicationContext
        AppNotificationHelper.ensureChannels(appCtx)
        try {
            appCtx.stopService(Intent(appCtx, RealtimeNotificationsService::class.java))
        } catch (_: Throwable) {
        }
        if (shouldRunBackgroundSync(appCtx)) {
            schedulePeriodicFallbackJob(appCtx)
        } else {
            stopAll(appCtx)
        }
    }

    fun ensureStarted(context: Context) {
        syncWithState(context)
    }

    fun stopAll(context: Context) {
        val appCtx = context.applicationContext
        try {
            appCtx.stopService(Intent(appCtx, RealtimeNotificationsService::class.java))
        } catch (_: Throwable) {
        }
        try {
            val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
            js?.cancel(JOB_ID_PERIODIC_SYNC)
        } catch (_: Throwable) {
        }
    }

    fun schedulePeriodicFallbackJob(context: Context) {
        val appCtx = context.applicationContext
        val js = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (js.allPendingJobs.any { it.id == JOB_ID_PERIODIC_SYNC }) return
        val info = JobInfo.Builder(
            JOB_ID_PERIODIC_SYNC,
            ComponentName(appCtx, BackgroundSyncJobService::class.java)
        )
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(15 * 60_000L)
            .setPersisted(true)
            .build()
        try {
            js.schedule(info)
        } catch (_: Throwable) {
        }
    }
}
