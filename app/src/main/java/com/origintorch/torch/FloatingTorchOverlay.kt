package com.origintorch.torch

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager

object FloatingTorchOverlay {

    private var appContext: Context? = null
    private var cardView: IosTorchCardView? = null
    private var isShowing = false

    fun show(context: Context) {
        if (!OverlayPermissionHelper.canDrawOverlays(context)) return
        val ctx = context.applicationContext
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return

        if (isShowing && cardView != null) {
            syncCardState()
            return
        }

        val density = ctx.resources.displayMetrics.density
        val sizePx = (220f * density).toInt()

        val view = IosTorchCardView(ctx).apply {
            isTorchOn = TorchController.isOn
            brightnessFraction = TorchController.brightness
            spreadFraction = TorchController.spread

            onTogglePower = {
                val next = !isTorchOn
                isTorchOn = next
                TorchController.setTorch(ctx, next, brightnessFraction)
            }
            onBrightnessChanged = { value ->
                isTorchOn = value > 0.02f
                TorchController.setBrightness(ctx, value)
            }
            onSpreadChanged = { value ->
                TorchController.setSpread(ctx, value)
            }
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (84f * density).toInt()
        }

        try {
            wm.addView(view, params)
            appContext = ctx
            cardView = view
            isShowing = true
        } catch (_: Exception) {
            isShowing = false
            cardView = null
        }
    }

    fun hide() {
        val ctx = appContext ?: return
        val view = cardView ?: return
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        try {
            wm?.removeView(view)
        } catch (_: Exception) {
        } finally {
            cardView = null
            isShowing = false
        }
    }

    fun syncCardState() {
        cardView?.apply {
            isTorchOn = TorchController.isOn
            brightnessFraction = TorchController.brightness
            spreadFraction = TorchController.spread
        }
    }
}
