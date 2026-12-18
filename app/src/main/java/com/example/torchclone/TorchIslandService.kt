package com.example.torchclone

import android.app.*
import android.content.Intent
import android.os.Bundle
import android.os.IBinder

class TorchIslandService : Service() {

    companion object {
        const val CHANNEL_ID = "torch_island_channel"
        const val NOTIFY_ID = 1001
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val level = intent?.getIntExtra("level", 1) ?: 1
        val maxLevel = intent?.getIntExtra("max_level", 1) ?: 1
        startForeground(NOTIFY_ID, buildIslandNotification(level, maxLevel))
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Torch Live Island", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildIslandNotification(level: Int, maxLevel: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val islandBundle = Bundle().apply {
            putBoolean("island.superx.forceShow", true)
            putInt("island.superx.template", 1)
            putBundle("island.superx.leftInfo", Bundle().apply {
                putString("island.superx.leftInfo.content", "Torch")
            })
            putBundle("island.superx.rightInfo", Bundle().apply {
                putString("island.superx.rightInfo.content", "Lv $level/$maxLevel")
            })
        }

        val superXExtras = Bundle().apply {
            putBoolean("notification.superx.showNotify", true)
            putBundle("notification.superx.island", islandBundle)
        }

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Flashlight Active")
            .setContentText("Level $level of $maxLevel")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .setExtras(superXExtras)
            .build()
    }
}
