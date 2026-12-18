package com.origintorch.torch

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlin.math.roundToInt

class TorchIslandService : Service() {

    companion object {
        const val CHANNEL_ID = "origin_torch_island_v1"
        const val NOTIFY_ID = 1001

        const val ACTION_ISLAND_OFF = "com.origintorch.torch.ACTION_ISLAND_OFF"
        const val ACTION_ISLAND_CYCLE_LEVEL = "com.origintorch.torch.ACTION_ISLAND_CYCLE_LEVEL"
        const val ACTION_ISLAND_SOS = "com.origintorch.torch.ACTION_ISLAND_SOS"

        fun startOrSync(context: Context, level: Int, maxLevel: Int) {
            val intent = Intent(context, TorchIslandService::class.java).apply {
                putExtra("level", level)
                putExtra("max_level", maxLevel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopIfRunning(context: Context) {
            context.stopService(Intent(context, TorchIslandService::class.java))
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var cameraManager: CameraManager
    private var backCameraId: String? = null
    private var maxStrengthLevel = 1
    private var currentLevel = 1
    private var isSosRunning = false
    private var sosStepIndex = 0
    private var isReceiverRegistered = false

    private val sosPattern = longArrayOf(200, 200, 200, 200, 200, 500, 600, 200, 600, 200, 600, 500)

    private val sosRunnable = object : Runnable {
        override fun run() {
            if (!isSosRunning) return
            val camId = backCameraId ?: return
            val turnOn = sosStepIndex % 2 == 0
            runCatching {
                if (turnOn && maxStrengthLevel > 1) {
                    cameraManager.turnOnTorchWithStrengthLevel(camId, maxStrengthLevel)
                } else {
                    cameraManager.setTorchMode(camId, turnOn)
                }
            }
            val delayMs = sosPattern[sosStepIndex % sosPattern.size]
            sosStepIndex = (sosStepIndex + 1) % sosPattern.size
            mainHandler.postDelayed(this, delayMs)
        }
    }

    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_ISLAND_OFF -> {
                    stopSos()
                    applyTorchLevel(0)
                    dismissIslandAndStopSelf()
                }
                ACTION_ISLAND_CYCLE_LEVEL -> {
                    stopSos()
                    val next = if (maxStrengthLevel > 1) {
                        val step = (maxStrengthLevel / 3f).roundToInt().coerceAtLeast(1)
                        val candidate = currentLevel + step
                        if (candidate > maxStrengthLevel) 1 else candidate
                    } else {
                        1
                    }
                    applyTorchLevel(next)
                    postOrUpdateOriginIsland()
                }
                ACTION_ISLAND_SOS -> {
                    if (isSosRunning) {
                        stopSos()
                        applyTorchLevel(currentLevel.coerceAtLeast(1))
                    } else {
                        startSos()
                    }
                    postOrUpdateOriginIsland()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        findBackTorchCamera()
        ensureChannel()
        registerActionReceiver()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        maxStrengthLevel = intent?.getIntExtra("max_level", maxStrengthLevel) ?: maxStrengthLevel
        currentLevel = (intent?.getIntExtra("level", currentLevel) ?: currentLevel).coerceIn(1, maxStrengthLevel)
        startForeground(NOTIFY_ID, buildOriginIslandNotification(currentLevel, maxStrengthLevel))
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopSos()
        unregisterActionReceiver()
        super.onDestroy()
    }

    private fun findBackTorchCamera() {
        runCatching {
            backCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                if (hasFlash && isBack) {
                    maxStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun applyTorchLevel(level: Int) {
        val camId = backCameraId ?: return
        runCatching {
            if (level <= 0) {
                cameraManager.setTorchMode(camId, false)
            } else {
                currentLevel = level.coerceIn(1, maxStrengthLevel)
                if (maxStrengthLevel > 1) {
                    cameraManager.turnOnTorchWithStrengthLevel(camId, currentLevel)
                } else {
                    cameraManager.setTorchMode(camId, true)
                }
            }
        }
    }

    private fun startSos() {
        isSosRunning = true
        sosStepIndex = 0
        mainHandler.removeCallbacks(sosRunnable)
        mainHandler.post(sosRunnable)
    }

    private fun stopSos() {
        isSosRunning = false
        mainHandler.removeCallbacks(sosRunnable)
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Origin Torch Live Island", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun postOrUpdateOriginIsland() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFY_ID, buildOriginIslandNotification(currentLevel, maxStrengthLevel))
    }

    private fun dismissIslandAndStopSelf() {
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java).cancel(NOTIFY_ID)
        }
        stopSelf()
    }

    private fun buildOriginIslandNotification(level: Int, maxLevel: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val offIntent = PendingIntent.getBroadcast(
            this, 1, Intent(ACTION_ISLAND_OFF).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val cycleIntent = PendingIntent.getBroadcast(
            this, 2, Intent(ACTION_ISLAND_CYCLE_LEVEL).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val sosIntent = PendingIntent.getBroadcast(
            this, 3, Intent(ACTION_ISLAND_SOS).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val rightText = if (isSosRunning) "SOS" else "Lv $level/$maxLevel"

        val islandBundle = Bundle().apply {
            putBoolean("island.superx.forceShow", true)
            putInt("island.superx.template", 1)
            putBundle("island.superx.leftInfo", Bundle().apply {
                putString("island.superx.leftInfo.content", "Torch")
            })
            putBundle("island.superx.rightInfo", Bundle().apply {
                putString("island.superx.rightInfo.content", rightText)
            })
        }

        val superXExtras = Bundle().apply {
            putBoolean("notification.superx.showNotify", true)
            putBundle("notification.superx.island", islandBundle)
        }

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_origin_torch)
            .setContentTitle(if (isSosRunning) "SOS Strobe Active" else "Flashlight Active")
            .setContentText(if (isSosRunning) "Tap Stop SOS or Turn Off" else "Level $level of $maxLevel")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "Level", cycleIntent).build())
            .addAction(Notification.Action.Builder(null, if (isSosRunning) "Stop SOS" else "SOS", sosIntent).build())
            .addAction(Notification.Action.Builder(null, "Turn Off", offIntent).build())
            .setExtras(superXExtras)
            .build()
    }

    private fun registerActionReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_ISLAND_OFF)
            addAction(ACTION_ISLAND_CYCLE_LEVEL)
            addAction(ACTION_ISLAND_SOS)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(actionReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(actionReceiver, filter)
            }
            isReceiverRegistered = true
        }
    }

    private fun unregisterActionReceiver() {
        if (!isReceiverRegistered) return
        runCatching { unregisterReceiver(actionReceiver) }
        isReceiverRegistered = false
    }
}
