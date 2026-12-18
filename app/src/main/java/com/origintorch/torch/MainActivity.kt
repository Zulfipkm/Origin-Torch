package com.origintorch.torch

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.WindowCompat

class MainActivity : AppCompatActivity() {

    private lateinit var backdropView: LiquidGlassBackdropView
    private lateinit var previewCard: IosTorchCardView
    private lateinit var statusText: TextView
    private lateinit var overlayButton: AppCompatButton
    private lateinit var toggleTorchButton: AppCompatButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val container = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        backdropView = LiquidGlassBackdropView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(64), dp(20), dp(28))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val glassPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_liquid_glass_panel)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val titleText = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(Color.parseColor("#FFFFFF"))
        }

        statusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E6F2FF"))
            setPadding(0, dp(6), 0, dp(4))
        }

        val developerText = TextView(this).apply {
            text = "app developed by Sulfi Panamkavil"
            textSize = 12f
            setTextColor(Color.parseColor("#B8FFFFFF"))
            setPadding(0, 0, 0, dp(14))
        }

        val cardSize = dp(204)
        previewCard = IosTorchCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(cardSize, cardSize)
            isTorchOn = TorchController.isOn
            brightnessFraction = TorchController.brightness
            spreadFraction = TorchController.spread

            onTogglePower = {
                val next = !isTorchOn
                isTorchOn = next
                TorchController.setTorch(this@MainActivity, next, brightnessFraction)
                refreshUi()
            }
            onBrightnessChanged = { value ->
                isTorchOn = value > 0.02f
                TorchController.setBrightness(this@MainActivity, value)
                refreshUi()
            }
            onSpreadChanged = { value ->
                TorchController.setSpread(this@MainActivity, value)
            }
        }

        glassPanel.addView(titleText)
        glassPanel.addView(statusText)
        glassPanel.addView(developerText)
        glassPanel.addView(previewCard)

        fun makeGlassButton(label: String): AppCompatButton = AppCompatButton(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.parseColor("#FFFFFF"))
            setBackgroundResource(R.drawable.bg_liquid_glass_button)
            backgroundTintList = null
            stateListAnimator = null
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(54)
            ).apply {
                topMargin = dp(12)
            }
            setOnTouchListener { v, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    val loc = IntArray(2)
                    v.getLocationOnScreen(loc)
                    backdropView.triggerGlossRipple(loc[0] + event.x, loc[1] + event.y)
                }
                false
            }
        }

        overlayButton = makeGlassButton("Enable Display over other apps").apply {
            setOnClickListener {
                OverlayPermissionHelper.openOverlaySettings(this@MainActivity)
            }
        }

        toggleTorchButton = makeGlassButton("Toggle Flashlight").apply {
            setOnClickListener {
                val nextState = !TorchController.isOn
                TorchController.setTorch(this@MainActivity, nextState, TorchController.brightness)
                refreshUi()
            }
            setOnLongClickListener {
                openTopTorchCard()
                true
            }
        }

        val openCardButton = makeGlassButton("Open Torch Card").apply {
            setOnClickListener {
                openTopTorchCard()
            }
            setOnLongClickListener {
                val nextState = !TorchController.isOn
                TorchController.setTorch(this@MainActivity, nextState, TorchController.brightness)
                refreshUi()
                true
            }
        }

        val addTileButton = makeGlassButton("Add Quick Settings Tile").apply {
            setOnClickListener {
                val component = ComponentName(this@MainActivity, TorchTileService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val statusBarManager = getSystemService(StatusBarManager::class.java)
                    statusBarManager?.requestAddTileService(
                        component,
                        getString(R.string.app_name),
                        Icon.createWithResource(this@MainActivity, R.drawable.ic_flashlight),
                        mainExecutor
                    ) { result ->
                        Toast.makeText(
                            this@MainActivity,
                            "Tile prompt result: $result",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    TileService.requestListeningState(this@MainActivity, component)
                }
            }
        }

        content.addView(glassPanel)
        content.addView(overlayButton)
        content.addView(toggleTorchButton)
        content.addView(openCardButton)
        content.addView(addTileButton)

        container.addView(backdropView)
        container.addView(content)
        setContentView(container)
    }

    override fun onResume() {
        super.onResume()
        previewCard.isTorchOn = TorchController.isOn
        previewCard.brightnessFraction = TorchController.brightness
        previewCard.spreadFraction = TorchController.spread
        refreshUi()
    }

    private fun openTopTorchCard() {
        if (OverlayPermissionHelper.canDrawOverlays(this)) {
            FloatingTorchOverlay.show(this)
            return
        }
        val intent = Intent(this, TorchCardActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        startActivity(intent)
    }

    private fun refreshUi() {
        val allowed = OverlayPermissionHelper.canDrawOverlays(this)
        val torchState = if (TorchController.isOn) "ON" else "OFF"
        backdropView.setTorchActiveBoost(TorchController.isOn)
        statusText.text = if (allowed) {
            "Torch: $torchState • Liquid Glass • Overlay Ready"
        } else {
            "Torch: $torchState • Liquid Glass • Overlay Off"
        }
        overlayButton.text = if (allowed) {
            "Manage Overlay Permission"
        } else {
            "Enable Display over other apps"
        }
        toggleTorchButton.text = if (TorchController.isOn) {
            "Turn Flashlight OFF (Hold for Card)"
        } else {
            "Turn Flashlight ON (Hold for Card)"
        }
    }
}
