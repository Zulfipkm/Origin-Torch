package com.example.torchclone

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var cameraManager: CameraManager
    private var backCameraId: String? = null
    private var maxStrengthLevel = 1
    private var currentLevel = 1
    private var isTorchOn = false

    private lateinit var torchCard: IosTorchCardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        findBackTorchCamera()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(android.graphics.Color.parseColor("#0B0B0E"))
            setPadding(48, 48, 48, 48)
        }

        torchCard = IosTorchCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(620, 820).apply {
                bottomMargin = 64
            }
            brightnessFraction = if (maxStrengthLevel > 1) currentLevel.toFloat() / maxStrengthLevel else 1f
            onTogglePower = { toggleTorch() }
            onBrightnessChanged = { fraction ->
                val targetLevel = (fraction * maxStrengthLevel).roundToInt().coerceIn(0, maxStrengthLevel)
                setTorchLevel(targetLevel)
            }
        }

        val addTileBtn = Button(this).apply {
            text = "Add Torch Quick Settings Tile"
            setOnClickListener { promptAddQsTile() }
        }

        root.addView(torchCard)
        root.addView(addTileBtn)
        setContentView(root)
    }

    private fun findBackTorchCamera() {
        for (id in cameraManager.cameraIdList) {
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                backCameraId = id
                maxStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                currentLevel = maxStrengthLevel
                break
            }
        }
    }

    private fun toggleTorch() {
        if (isTorchOn) setTorchLevel(0) else setTorchLevel(currentLevel.coerceAtLeast(1))
    }

    private fun setTorchLevel(level: Int) {
        val camId = backCameraId ?: return
        runCatching {
            if (level <= 0) {
                cameraManager.setTorchMode(camId, false)
                isTorchOn = false
            } else {
                currentLevel = level
                if (maxStrengthLevel > 1) {
                    cameraManager.turnOnTorchWithStrengthLevel(camId, level)
                } else {
                    cameraManager.setTorchMode(camId, true)
                }
                isTorchOn = true
            }
            torchCard.isTorchOn = isTorchOn
        }
    }

    private fun promptAddQsTile() {
        val sbm = getSystemService(StatusBarManager::class.java) ?: return
        val component = ComponentName(this, TorchTileService::class.java)
        val icon = Icon.createWithResource(this, android.R.drawable.ic_menu_view)
        sbm.requestAddTileService(component, "Torch", icon, mainExecutor) { result ->
            val msg = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Torch tile added!"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Already in Quick Settings"
                else -> "Tile not added"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }
}
