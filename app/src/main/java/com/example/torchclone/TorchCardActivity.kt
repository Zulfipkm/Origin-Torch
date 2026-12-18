package com.origintorch.torch

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import kotlin.math.roundToInt

class TorchCardActivity : Activity() {

    private var backCameraId: String? = null
    private var maxStrengthLevel = 1
    private var currentLevel = 1
    private var isTorchOn = false

    private val prefs by lazy {
        getSharedPreferences("origin_torch_prefs", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make window float transparently near the top with a dim backdrop
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#80000000")))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.45f)
            setShowWhenLocked(true)
        }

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

        val density = resources.displayMetrics.density
        val cardWidthPx = (250 * density).roundToInt()
        val cardHeightPx = (300 * density).roundToInt()
        val topMarginPx = (36 * density).roundToInt()

        val root = FrameLayout(this).apply {
            // Tapping outside the card closes the popup immediately
            setOnClickListener { finish() }
        }

        val card = IosTorchCardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(cardWidthPx, cardHeightPx).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = topMarginPx
            }
            isTorchOn = this@TorchCardActivity.isTorchOn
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
                this.isTorchOn = this@TorchCardActivity.isTorchOn
            }

            onBrightnessChanged = { fraction ->
                val target = (fraction * maxStrengthLevel).roundToInt().coerceIn(0, maxStrengthLevel)
                applyTorchLevel(target)
                this.isTorchOn = this@TorchCardActivity.isTorchOn
            }

            onSpreadChanged = { spread ->
                prefs.edit().putFloat("saved_beam_spread", spread).apply()
            }
        }

        root.addView(card)
        setContentView(root)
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
    }
}
