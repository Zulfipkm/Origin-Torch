package com.origintorch.torch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator

class LiquidGlassBackdropView(context: Context) : View(context) {

    private val topGlossPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val causticPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val reflectionPath = Path()

    private var touchX = -1f
    private var touchY = -1f
    private var rippleRadius = 0f
    private var rippleAlpha = 0f
    private var activeBoost = false
    private var rippleAnim: ValueAnimator? = null

    fun setTorchActiveBoost(enabled: Boolean) {
        activeBoost = enabled
        invalidate()
    }

    fun triggerGlossRipple(x: Float, y: Float) {
        touchX = x
        touchY = y
        rippleAnim?.cancel()
        rippleAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 560L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                val t = it.animatedValue as Float
                val maxR = (width.coerceAtLeast(height) * 0.42f).coerceAtLeast(180f)
                rippleRadius = 24f + maxR * t
                rippleAlpha = ((1f - t) * 120f).toInt().coerceIn(0, 255).toFloat()
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        topGlossPaint.shader = LinearGradient(
            0f, 0f, w * 0.75f, h * 0.42f,
            intArrayOf(
                Color.parseColor("#38FFFFFF"),
                Color.parseColor("#12E6F4FF"),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )

        causticPaint.shader = RadialGradient(
            w * 0.5f, h * 0.14f, w * 0.75f,
            Color.parseColor("#24FFFFFF"),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )

        reflectionPath.reset()
        reflectionPath.moveTo(0f, 0f)
        reflectionPath.lineTo(w.toFloat(), 0f)
        reflectionPath.lineTo(w.toFloat(), h * 0.16f)
        reflectionPath.quadTo(w * 0.55f, h * 0.25f, 0f, h * 0.11f)
        reflectionPath.close()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            triggerGlossRipple(event.x, event.y)
        }
        return false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        // Pure transparent base so wallpaper/screen stays visible
        canvas.drawRect(0f, 0f, w, h, topGlossPaint)
        canvas.drawRect(0f, 0f, w, h, causticPaint)
        canvas.drawPath(reflectionPath, topGlossPaint)

        if (rippleAlpha > 1f && touchX >= 0f) {
            ripplePaint.shader = RadialGradient(
                touchX, touchY, rippleRadius.coerceAtLeast(16f),
                intArrayOf(
                    Color.argb(rippleAlpha.toInt(), 255, 255, 255),
                    Color.argb((rippleAlpha * 0.35f).toInt(), 200, 232, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(touchX, touchY, rippleRadius, ripplePaint)
        }

        if (activeBoost) {
            canvas.drawColor(Color.argb(20, 255, 255, 255))
        }
    }

    override fun onDetachedFromWindow() {
        rippleAnim?.cancel()
        super.onDetachedFromWindow()
    }
}
