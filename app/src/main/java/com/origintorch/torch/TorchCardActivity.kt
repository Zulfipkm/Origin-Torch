package com.origintorch.torch

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat

class TorchCardActivity : AppCompatActivity() {

    private lateinit var cardView: IosTorchCardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setBackgroundBlurRadius(0)
        }

        setFinishOnTouchOutside(false)

        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#55000000"))
            setOnClickListener { finish() }
        }

        val cardSizePx = (240 * resources.displayMetrics.density).toInt()
        cardView = IosTorchCardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(cardSizePx, cardSizePx).apply {
                gravity = Gravity.CENTER
            }
            isTorchOn = TorchController.isOn
            brightnessFraction = TorchController.brightness
            spreadFraction = TorchController.spread

            onTogglePower = {
                val next = !isTorchOn
                isTorchOn = next
                TorchController.setTorch(this@TorchCardActivity, next, brightnessFraction)
            }
            onBrightnessChanged = { value ->
                TorchController.setBrightness(this@TorchCardActivity, value)
            }
            onSpreadChanged = { value ->
                TorchController.setSpread(this@TorchCardActivity, value)
            }
        }

        root.addView(cardView)
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finish()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        cardView.isTorchOn = TorchController.isOn
        cardView.brightnessFraction = TorchController.brightness
        cardView.spreadFraction = TorchController.spread
    }
}
