package com.bablo.app

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BabloApplication : Application() {
    val game by lazy { BabloGame(this) }
}

class MiningService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val game get() = (application as BabloApplication).game
    private val notifications get() = requireNotNull(getSystemService(NotificationManager::class.java))
    private var miningJob: Job? = null
    private var didWork = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            game.configureBackgroundMining(false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (miningJob?.isActive == true) return START_NOT_STICKY
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Фоновый майнинг БАБЛО", NotificationManager.IMPORTANCE_LOW),
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(0, 0.0), serviceType)
        miningJob = scope.launch { mineAndNotify() }
        return START_NOT_STICKY
    }

    private suspend fun mineAndNotify() {
        var previous = SystemClock.elapsedRealtime()
        var lastUpdate = previous
        var lastSave = previous
        var blocks = 0L
        var earned = 0.0
        while (scope.isActive && game.mineInBackground && game.minerRunning) {
            if (!game.activityVisible) {
                if (game.cpu == null) {
                    game.prepareMiner()
                    previous = SystemClock.elapsedRealtime()
                }
                if (!game.activityVisible && game.mineInBackground) {
                    val now = SystemClock.elapsedRealtime()
                    val result = game.tickMining(((now - previous) / 1000.0).coerceIn(0.0, 0.1))
                    previous = now
                    didWork = true
                    blocks += result.blocks
                    earned += result.earned
                }
            } else {
                previous = SystemClock.elapsedRealtime()
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastUpdate >= 2_000) {
                if (!canShowNotification(this)) {
                    game.configureBackgroundMining(false)
                    break
                }
                notifications.notify(NOTIFICATION_ID, notification(blocks, earned))
                lastUpdate = now
            }
            if (!game.activityVisible && now - lastSave >= 5_000) {
                game.save()
                lastSave = now
            }
            delay(if (game.activityVisible) 250 else 40)
        }
        stopSelf()
    }

    private fun notification(blocks: Long, earned: Double): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, MiningService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mining_notification)
            .setContentTitle("БУРМАЛДА‑67 · майнеров ${game.minerCount}")
            .setContentText("В фоне: $blocks блоков · +${formatBablo(earned)} БАБЛО")
            .setSubText("Мощность ${game.minerPower}%")
            .setContentIntent(open)
            .addAction(0, "Остановить фон", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        if (didWork) game.save()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "bablo_mining"
        private const val NOTIFICATION_ID = 67
        private const val ACTION_STOP = "com.bablo.app.STOP_BACKGROUND_MINING"

        fun canShowNotification(context: Context): Boolean {
            val channel = context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(CHANNEL_ID)
            return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                channel?.importance != NotificationManager.IMPORTANCE_NONE
        }
    }
}
