package com.origintorch.torch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator

class LiquidGlassBackdropView(context: Context) : View(context) {

    private val topGlossPaint = Paint(Paint.ANTI_ALIAS_FLAG)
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
            duration = 520L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                val t = it.animatedValue as Float
                val maxR = (width.coerceAtLeast(height) * 0.38f).coerceAtLeast(160f)
                rippleRadius = 20f + maxR * t
                rippleAlpha = ((1f - t) * 110f).coerceIn(0f, 255f)
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        topGlossPaint.shader = LinearGradient(
            0f, 0f, w * 0.8f, h * 0.35f,
            intArrayOf(
                Color.parseColor("#2EFFFFFF"),
                Color.parseColor("#0DFFFFFF"),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )

        reflectionPath.reset()
        reflectionPath.moveTo(0f, 0f)
        reflectionPath.lineTo(w.toFloat(), 0f)
        reflectionPath.lineTo(w.toFloat(), h * 0.14f)
        reflectionPath.quadTo(w * 0.55f, h * 0.22f, 0f, h * 0.10f)
        reflectionPath.close()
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

        canvas.drawPath(reflectionPath, topGlossPaint)

        if (rippleAlpha > 1f && touchX >= 0f) {
            ripplePaint.shader = RadialGradient(
                touchX, touchY, rippleRadius.coerceAtLeast(16f),
                intArrayOf(
                    Color.argb(rippleAlpha.toInt(), 255, 255, 255),
                    Color.argb((rippleAlpha * 0.3f).toInt(), 220, 235, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(touchX, touchY, rippleRadius, ripplePaint)
        }

        if (activeBoost) {
            canvas.drawColor(Color.argb(14, 255, 255, 255))
        }
    }

    override fun onDetachedFromWindow() {
        rippleAnim?.cancel()
        super.onDetachedFromWindow()
    }
}
