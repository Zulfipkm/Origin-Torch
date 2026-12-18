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
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var overlayButton: Button
    private lateinit var toggleTorchButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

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

        toggleTorchButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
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

        val openCardButton = Button(this).apply {
            text = "Open Torch Card (Long-press Toggle)"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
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

        val addTileButton = Button(this).apply {
            text = "Add Quick Settings Tile"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(12)
            }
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

        root.addView(titleText)
        root.addView(statusText)
        root.addView(overlayButton)
        root.addView(toggleTorchButton)
        root.addView(openCardButton)
        root.addView(addTileButton)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun openTopTorchCard() {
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
        statusText.text = if (allowed) {
            "Torch: $torchState • Overlay: Enabled"
        } else {
            "Torch: $torchState • Overlay: Disabled"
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
