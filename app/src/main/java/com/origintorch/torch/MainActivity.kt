package com.origintorch.torch

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var overlayButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dp = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * dp).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#111318"))
            setPadding(dp(24), dp(48), dp(24), dp(24))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val titleText = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(Color.WHITE)
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#B8C0CC"))
            setPadding(0, dp(12), 0, dp(20))
        }

        overlayButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            )
            setOnClickListener {
                OverlayPermissionHelper.openOverlaySettings(this@MainActivity)
            }
        }

        val openCardButton = Button(this).apply {
            text = "Open Torch Card"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                startActivity(Intent(this@MainActivity, TorchCardActivity::class.java))
            }
        }

        val toggleTorchButton = Button(this).apply {
            text = "Toggle Flashlight"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                val next = !TorchController.isOn
                TorchController.setTorch(this@MainActivity, next, TorchController.brightness)
                refreshOverlayUi()
            }
        }

        val addTileButton = Button(this).apply {
            text = "Add Quick Settings Tile"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val statusBarManager = getSystemService(android.app.StatusBarManager::class.java)
                    statusBarManager?.requestAddTileService(
                        ComponentName(this@MainActivity, TorchTileService::class.java),
                        getString(R.string.app_name),
                        android.graphics.drawable.Icon.createWithResource(this@MainActivity, R.drawable.ic_flashlight),
                        mainExecutor
                    ) { result ->
                        Toast.makeText(
                            this@MainActivity,
                            "Tile prompt result: $result",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    TileService.requestListeningState(
                        this@MainActivity,
                        ComponentName(this@MainActivity, TorchTileService::class.java)
                    )
                }
            }
        }

        root.addView(titleText)
        root.addView(statusText)
        root.addView(overlayButton)
        root.addView(openCardButton)
        root.addView(toggleTorchButton)
        root.addView(addTileButton)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refreshOverlayUi()
    }

    private fun refreshOverlayUi() {
        val allowed = OverlayPermissionHelper.canDrawOverlays(this)
        statusText.text = if (allowed) {
            "Display over other apps: Enabled"
        } else {
            "Display over other apps: Disabled (required for reliable tile popups)"
        }
        overlayButton.text = if (allowed) {
            "Manage Overlay Permission"
        } else {
            "Enable Display over other apps"
        }
    }
}
