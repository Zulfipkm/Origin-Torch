package com.origintorch.torch

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import kotlin.math.hypot

class TorchCardActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var dropOverlay: WaterDropOverlayView
    private lateinit var cardView: IosTorchCardView

    private var cutoutCenterX: Float? = null
    private var cutoutCenterY: Float? = null
    private var isClosing = false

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

        val density = resources.displayMetrics.density
        fun dp(v: Float): Float = v * density

        rootLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.argb(0, 12, 18, 30))
            setOnClickListener { closeWithDropAnimation() }
        }

        dropOverlay = WaterDropOverlayView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val cardSizePx = dp(240f).toInt()
        cardView = IosTorchCardView(this).apply {
            layoutParams = FrameLayout.LayoutParams(cardSizePx, cardSizePx).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = dp(88f).toInt()
            }
            alpha = 0f
            scaleX = 0.25f
            scaleY = 0.25f
            isTorchOn = TorchController.isOn
            brightnessFraction = TorchController.brightness
            spreadFraction = TorchController.spread

            onTogglePower = {
                val next = !isTorchOn
                isTorchOn = next
                TorchController.setTorch(this@TorchCardActivity, next, brightnessFraction)
            }
            onBrightnessChanged = { value ->
                isTorchOn = value > 0.02f
                TorchController.setBrightness(this@TorchCardActivity, value)
            }
            onSpreadChanged = { value ->
                TorchController.setSpread(this@TorchCardActivity, value)
            }
        }

        rootLayout.addView(dropOverlay)
        rootLayout.addView(cardView)
        setContentView(rootLayout)

        rootLayout.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val rects = insets.displayCutout?.boundingRects
                if (!rects.isNullOrEmpty()) {
                    val firstRect = rects.first()
                    cutoutCenterX = firstRect.exactCenterX()
                    cutoutCenterY = firstRect.exactCenterY()
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                v.onApplyWindowInsets(insets)
            } else {
                @Suppress("DEPRECATION")
                insets
            }
        }

        rootLayout.post { playWaterDropOpenAnimation() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                closeWithDropAnimation()
            }
        })
    }

    private fun resolveOriginPoint(): Pair<Float, Float> {
        val density = resources.displayMetrics.density
        val width = rootLayout.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val x = cutoutCenterX ?: (width / 2f)
        val y = cutoutCenterY ?: (28f * density)
        return x to y
    }

    private fun playWaterDropOpenAnimation() {
        val (startX, startY) = resolveOriginPoint()
        val density = resources.displayMetrics.density
        val cardSize = cardView.width.toFloat().takeIf { it > 0f } ?: (240f * density)
        val targetX = rootLayout.width / 2f
        val targetY = 88f * density + cardSize * 0.5f

        val backdropAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            addUpdateListener {
                val alpha = ((it.animatedValue as Float) * 0x48).toInt().coerceIn(0, 0x48)
                rootLayout.setBackgroundColor(Color.argb(alpha, 12, 18, 30))
            }
        }

        val fallAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190L
            interpolator = AccelerateInterpolator(1.65f)
            addUpdateListener {
                val t = it.animatedValue as Float
                val dropX = startX + (targetX - startX) * t
                val dropY = startY + (targetY - startY - cardSize * 0.32f) * t
                dropOverlay.setDropState(
                    x = dropX,
                    y = dropY,
                    radius = (9f + 12f * t) * density / 2.6f,
                    stretch = 1f + 0.55f * t,
                    alpha = 1f
                )
            }
        }

        val expandAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 360L
            interpolator = OvershootInterpolator(1.15f)
            addUpdateListener {
                val t = it.animatedValue as Float
                val scale = 0.28f + 0.72f * t
                cardView.pivotX = cardView.width / 2f
                cardView.pivotY = 0f
                cardView.scaleX = scale
                cardView.scaleY = scale
                cardView.alpha = (t * 1.4f).coerceIn(0f, 1f)
                cardView.translationY = (1f - t) * (-26f * density)

                val dropAlpha = (1f - t * 1.9f).coerceIn(0f, 1f)
                dropOverlay.setDropState(
                    x = targetX,
                    y = targetY - cardSize * 0.35f,
                    radius = (20f + 44f * t) * density / 2.6f,
                    stretch = 1f,
                    alpha = dropAlpha
                )
            }
        }

        AnimatorSet().apply {
            playTogether(backdropAnim, fallAnim)
            playSequentially(fallAnim, expandAnim)
            start()
        }
    }

    private fun closeWithDropAnimation() {
        if (isClosing) return
        isClosing = true

        val (endX, endY) = resolveOriginPoint()
        val density = resources.displayMetrics.density
        val cardSize = cardView.width.toFloat().takeIf { it > 0f } ?: (240f * density)
        val startX = rootLayout.width / 2f
        val startY = 88f * density + cardSize * 0.5f

        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190L
            interpolator = AccelerateInterpolator(1.4f)
            addUpdateListener {
                val t = it.animatedValue as Float
                cardView.alpha = (1f - t).coerceIn(0f, 1f)
                cardView.scaleX = 1f - 0.65f * t
                cardView.scaleY = 1f - 0.65f * t
                cardView.translationX = (endX - startX) * t * 0.3f
                cardView.translationY = (endY - startY) * (-0.35f) * t

                val alpha = ((1f - t) * 0x48).toInt().coerceIn(0, 0x48)
                rootLayout.setBackgroundColor(Color.argb(alpha, 12, 18, 30))
            }
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        })
        anim.start()
    }

    override fun onResume() {
        super.onResume()
        cardView.isTorchOn = TorchController.isOn
        cardView.brightnessFraction = TorchController.brightness
        cardView.spreadFraction = TorchController.spread
    }

    private class WaterDropOverlayView(context: Context) : View(context) {
        private var dropX = -100f
        private var dropY = -100f
        private var dropRadius = 0f
        private var dropStretch = 1f
        private var dropAlpha = 0f

        private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8FFFFFF")
        }
        private val dropPath = Path()
        private val oval = RectF()

        fun setDropState(x: Float, y: Float, radius: Float, stretch: Float, alpha: Float) {
            dropX = x
            dropY = y
            dropRadius = radius
            dropStretch = stretch
            dropAlpha = alpha
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (dropAlpha <= 0.01f || dropRadius <= 0.5f) return

            val rx = dropRadius * 0.85f
            val ry = dropRadius * dropStretch
            val top = dropY - ry
            val bottom = dropY + ry

            dropPath.reset()
            oval.set(dropX - rx, bottom - rx * 2f, dropX + rx, bottom)
            dropPath.moveTo(dropX, top)
            dropPath.cubicTo(
                dropX - rx * 1.15f, dropY,
                dropX - rx, bottom,
                dropX, bottom
            )
            dropPath.cubicTo(
                dropX + rx, bottom,
                dropX + rx * 1.15f, dropY,
                dropX, top
            )
            dropPath.close()

            val alphaInt = (dropAlpha * 235f).toInt().coerceIn(0, 255)
            val gradRadius = hypot(rx, ry).coerceAtLeast(12f)
            dropPaint.shader = RadialGradient(
                dropX - rx * 0.25f,
                dropY - ry * 0.15f,
                gradRadius,
                intArrayOf(
                    Color.argb(alphaInt, 255, 255, 255),
                    Color.argb((alphaInt * 0.55f).toInt(), 210, 225, 255),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(dropPath, dropPaint)

            highlightPaint.alpha = (dropAlpha * 180f).toInt().coerceIn(0, 255)
            canvas.drawCircle(dropX - rx * 0.28f, dropY + ry * 0.12f, rx * 0.22f, highlightPaint)
        }
    }
}
