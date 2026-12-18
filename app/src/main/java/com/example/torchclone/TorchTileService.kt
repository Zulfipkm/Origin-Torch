package com.origintorch.torch

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.roundToInt

class TorchTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var backCameraId: String? = null
    private var maxStrengthLevel = 1
    private var currentLevel = 1
    private var isTorchOn = false
    private var activeDialog: Dialog? = null

    private val prefs by lazy {
        getSharedPreferences("origin_torch_prefs", Context.MODE_PRIVATE)
    }

    override fun onStartListening() {
        super.onStartListening()
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        backCameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            ) {
                maxStrengthLevel = chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                true
            } else {
                false
            }
        }
        currentLevel = prefs.getInt("saved_level", maxStrengthLevel).coerceIn(1, maxStrengthLevel)
        updateTileUi()
    }

    override fun onClick() {
        super.onClick()
        showSystemUiTorchDialog()
    }

    private fun showSystemUiTorchDialog() {
        activeDialog?.dismiss()

        val density = resources.displayMetrics.density
        val cardWidthPx = (250 * density).roundToInt()
        val cardHeightPx = (300 * density).roundToInt()
        val topMarginPx = (28 * density).roundToInt()

        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(true)
            setCanceledOnTouchOutside(true)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setDimAmount(0.50f)
                setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
                attributes = attributes.apply {
                    y = topMarginPx
                }
            }
        }

        val root = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = 32f * density
            }
        }

        val card = IosTorchCardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(cardWidthPx, cardHeightPx, Gravity.CENTER)
            isTorchOn = this@TorchTileService.isTorchOn
            brightnessFraction = if (maxStrengthLevel > 1) {
                currentLevel.toFloat() / maxStrengthLevel
            } else {
                if (isTorchOn) 1f else 0f
            }
            spreadFraction = prefs.getFloat("saved_beam_spread", 0.5f)

            onTogglePower = {
                if (isTorchOn) {
                    applyTorchLevel(0)
                } else {
                    applyTorchLevel(currentLevel.coerceAtLeast(1))
                }
                this.isTorchOn = this@TorchTileService.isTorchOn
            }

            onBrightnessChanged = { fraction ->
                val target = (fraction * maxStrengthLevel).roundToInt().coerceIn(0, maxStrengthLevel)
                applyTorchLevel(target)
                this.isTorchOn = this@TorchTileService.isTorchOn
            }

            onSpreadChanged = { spread ->
                prefs.edit().putFloat("saved_beam_spread", spread).apply()
            }
        }

        root.addView(card)
        dialog.setContentView(root)
        dialog.setOnDismissListener { activeDialog = null }
        activeDialog = dialog

        runCatching {
            showDialog(dialog)
        }.onFailure {
            val intent = Intent(this, TorchCardActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivityAndCollapse(intent)
        }
    }

    private fun applyTorchLevel(level: Int) {
        val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = backCameraId ?: return
        runCatching {
            if (level <= 0) {
                cm.setTorchMode(camId, false)
                isTorchOn = false
                TorchIslandService.stopIfRunning(this)
            } else {
                currentLevel = level
                prefs.edit().putInt("saved_level", level).apply()
                if (maxStrengthLevel > 1) {
                    cm.turnOnTorchWithStrengthLevel(camId, level)
                } else {
                    cm.setTorchMode(camId, true)
                }
                isTorchOn = true
                TorchIslandService.startOrSync(this, currentLevel, maxStrengthLevel)
            }
        }
        updateTileUi()
    }

    private fun updateTileUi() {
        mainHandler.post {
            qsTile?.apply {
                state = if (isTorchOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = "Torch"
                subtitle = if (isTorchOn) "Level $currentLevel/$maxStrengthLevel" else "Off"
                updateTile()
            }
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        activeDialog?.dismiss()
        activeDialog = null
    }
}
