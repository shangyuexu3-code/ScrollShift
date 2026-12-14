package com.weiqi.start.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.weiqi.start.MainActivity
import com.weiqi.start.R
import com.weiqi.start.core.AppLauncherHelper
import com.weiqi.start.core.FocusStateManager
import com.weiqi.start.core.GuardMode
import com.weiqi.start.data.WeiQiPrefs
import com.weiqi.start.ui.GuardOverlayController

class GuardForegroundService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: WeiQiPrefs

    private val tickRunnable = object : Runnable {
        override fun run() {
            handleTick()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = WeiQiPrefs(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val snapshot = FocusStateManager.engine.current()
        if (!prefs.guardEnabled && snapshot.mode == GuardMode.IDLE) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleTick() {
        val now = System.currentTimeMillis()
        val snapshot = FocusStateManager.engine.current()

        when (snapshot.mode) {
            GuardMode.PLAYING_BUFFER -> {
                if (snapshot.isExpired(now)) {
                    val targetPkg = snapshot.activePackage
                    FocusStateManager.engine.resetToIdle()
                    val lastFg = snapshot.lastForegroundPackage
                    if (lastFg == null || lastFg in prefs.blockedPackages || lastFg == targetPkg) {
                        GuardOverlayController.showBufferExpired(this, targetPkg ?: lastFg)
                    } else {
                        AppLauncherHelper.vibrateGentle(this, strong = false)
                    }
                }
            }

            GuardMode.MICRO_STUDYING -> {
                if (snapshot.isExpired(now)) {
                    FocusStateManager.engine.resetToIdle()
                    prefs.recordStudyStartSuccess()
                    GuardOverlayController.showStudyCompleted(this)
                }
            }

            GuardMode.IDLE -> {
                if (!prefs.guardEnabled) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return
                }
            }
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val now = System.currentTimeMillis()
        val snapshot = FocusStateManager.engine.current()
        val stats = prefs.getTodayStats()

        val (title, text) = when (snapshot.mode) {
            GuardMode.PLAYING_BUFFER -> {
                val rem = FocusStateManager.formatMillis(snapshot.remainingMillis(now))
                val label = snapshot.activePackage?.let { AppLauncherHelper.getAppLabel(this, it) }
                    ?: getString(R.string.fallback_distracting_app)
                getString(R.string.notif_buffer_title, label, rem) to
                    getString(R.string.notif_buffer_text)
            }

            GuardMode.MICRO_STUDYING -> {
                val rem = FocusStateManager.formatMillis(snapshot.remainingMillis(now))
                getString(R.string.notif_studying_title, rem) to
                    getString(R.string.notif_studying_text)
            }

            GuardMode.IDLE -> {
                getString(R.string.notif_idle_title, stats.startsCount) to
                    getString(R.string.notif_idle_text, prefs.pauseSeconds)
            }
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_weiqi)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "weiqi_guard_channel"
        private const val NOTIFICATION_ID = 1001

        fun sync(context: Context) {
            val prefs = WeiQiPrefs(context)
            val snapshot = FocusStateManager.engine.current()
            val intent = Intent(context, GuardForegroundService::class.java)
            if (prefs.guardEnabled || snapshot.mode != GuardMode.IDLE) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }
    }
}
