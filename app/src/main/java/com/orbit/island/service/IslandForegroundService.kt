package com.orbit.island.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.orbit.island.R
import com.orbit.island.ui.settings.MainActivity

/**
 * Optional low-priority foreground keep-alive service to prevent Samsung One UI
 * Device Care / Freecess from suspending Orbit Island in the background.
 */
class IslandForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val restoreIntent = PendingIntent.getBroadcast(
            this, 1,
            Intent(this, EmergencyRestoreReceiver::class.java).apply {
                action = EmergencyRestoreReceiver.ACTION_EMERGENCY_RESTORE
            },
            PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_island)
            .setContentTitle("Orbit Island نشطة")
            .setContentText("تعمل محلياً بالكامل بدون اتصال إنترنت")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openIntent)
            .addAction(0, "استعادة Now Bar", restoreIntent)
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        androidx.core.app.ServiceCompat.startForeground(this, NOTIF_ID, notif, fgsType)
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "خدمة الجزيرة التفاعلية",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                setShowBadge(false)
                description = "إبقاء الجزيرة التفاعلية تعمل بثبات على One UI"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    companion object {
        private const val CHANNEL_ID = "orbit_island_keepalive"
        private const val NOTIF_ID = 9021
    }
}
