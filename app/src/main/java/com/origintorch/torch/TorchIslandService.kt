package com.origintorch.torch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat

class TorchIslandService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val enabled = intent?.getBooleanExtra(EXTRA_ENABLED, TorchController.isOn) ?: TorchController.isOn
                val level = intent?.getFloatExtra(EXTRA_LEVEL, TorchController.brightness) ?: TorchController.brightness
                if (!enabled) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(ISLAND_NOTIFY_ID, buildNotification(this, level))
                return START_STICKY
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "origin_torch_island_v1"
        const val ISLAND_NOTIFY_ID = 4091
        const val ACTION_SYNC = "com.origintorch.torch.ACTION_SYNC_ISLAND"
        const val ACTION_STOP = "com.origintorch.torch.ACTION_STOP_ISLAND"
        const val EXTRA_ENABLED = "extra_enabled"
        const val EXTRA_LEVEL = "extra_level"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Origin Torch Live Island",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Displays live flashlight brightness controls"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun syncState(context: Context, enabled: Boolean, level: Float) {
            ensureChannel(context)
            val intent = Intent(context, TorchIslandService::class.java).apply {
                action = if (enabled) ACTION_SYNC else ACTION_STOP
                putExtra(EXTRA_ENABLED, enabled)
                putExtra(EXTRA_LEVEL, level)
            }
            try {
                if (enabled) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        private fun buildNotification(context: Context, level: Float): Notification {
            val pct = (level * 100).toInt().coerceIn(0, 100)
            val openIntent = Intent(context, TorchCardActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            val openPi = PendingIntent.getActivity(
                context,
                10,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val extras = Bundle().apply {
                putBoolean("notification.superx.island", true)
                putString("notification.superx.capsule.content", "$pct%")
            }

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_flashlight)
                .setContentTitle("Flashlight Active")
                .setContentText("Brightness: $pct%")
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .addExtras(extras)
                .build()
        }
    }
}
