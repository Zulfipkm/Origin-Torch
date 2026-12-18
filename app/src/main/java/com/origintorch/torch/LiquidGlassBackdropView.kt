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
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.cos
import kotlin.math.sin

class LiquidGlassBackdropView(context: Context) : View(context) {

    private data class GlassOrb(
        val baseX: Float,
        val baseY: Float,
        val radiusFactor: Float,
        val ampX: Float,
        val ampY: Float,
        val speed: Float,
        val phase: Float,
        val color: Int
    )

    private val orbs = listOf(
        GlassOrb(0.18f, 0.20f, 0.62f, 0.10f, 0.08f, 0.45f, 0.0f, Color.parseColor("#6677C5FF")),
        GlassOrb(0.84f, 0.34f, 0.56f, 0.09f, 0.11f, 0.38f, 1.7f, Color.parseColor("#5599F0FF")),
        GlassOrb(0.32f, 0.78f, 0.68f, 0.12f, 0.07f, 0.33f, 3.2f, Color.parseColor("#4DFFFFFF")),
        GlassOrb(0.78f, 0.86f, 0.58f, 0.08f, 0.09f, 0.51f, 4.8f, Color.parseColor("#447A8CFF"))
    )

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val reflectionPath = Path()

    private var elapsedSec = 0f
    private var lastFrameNanos = 0L
    private var isLoopRunning = false

    private var touchX = -1f
    private var touchY = -1f
    private var rippleRadius = 0f
    private var rippleAlpha = 0f
    private var activeBoost = false
    private var rippleAnim: ValueAnimator? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAttachedToWindow || !isLoopRunning) return
            if (lastFrameNanos == 0L) lastFrameNanos = frameTimeNanos
            val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameTimeNanos
            elapsedSec += dt
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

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
                rippleAlpha = ((1f - t) * 125f).coerceIn(0f, 255f)
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isLoopRunning) {
            isLoopRunning = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return

        basePaint.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(
                Color.parseColor("#0A101A"),
                Color.parseColor("#132236"),
                Color.parseColor("#080C14")
            ),
            null,
            Shader.TileMode.CLAMP
        )

        reflectionPath.reset()
        reflectionPath.moveTo(0f, 0f)
        reflectionPath.lineTo(w.toFloat(), 0f)
        reflectionPath.lineTo(w.toFloat(), h * 0.18f)
        reflectionPath.quadTo(w * 0.52f, h * 0.28f, 0f, h * 0.13f)
        reflectionPath.close()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRenderEffect(RenderEffect.createBlurEffect(46f, 46f, Shader.TileMode.CLAMP))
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
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, basePaint)

        for (orb in orbs) {
            val ox = (orb.baseX + sin((elapsedSec * orb.speed + orb.phase).toDouble()).toFloat() * orb.ampX) * w
            val oy = (orb.baseY + cos((elapsedSec * orb.speed * 0.85f + orb.phase).toDouble()).toFloat() * orb.ampY) * h
            val r = (w.coerceAtLeast(h) * orb.radiusFactor).coerceAtLeast(120f)
            orbPaint.shader = RadialGradient(
                ox, oy, r,
                orb.color,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, orbPaint)
        }

        val sweepX = ((sin((elapsedSec * 0.55f).toDouble()) + 1.0) * 0.5).toFloat() * w
        sweepPaint.shader = LinearGradient(
            sweepX - w * 0.35f, 0f, sweepX + w * 0.35f, h,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#24FFFFFF"),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, sweepPaint)

        canvas.drawPath(reflectionPath, sweepPaint)

        if (rippleAlpha > 1f && touchX >= 0f) {
            ripplePaint.shader = RadialGradient(
                touchX, touchY, rippleRadius.coerceAtLeast(16f),
                intArrayOf(
                    Color.argb(rippleAlpha.toInt(), 255, 255, 255),
                    Color.argb((rippleAlpha * 0.35f).toInt(), 210, 238, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(touchX, touchY, rippleRadius, ripplePaint)
        }

        if (activeBoost) {
            canvas.drawColor(Color.argb(22, 230, 245, 255))
        }
    }

    override fun onDetachedFromWindow() {
        isLoopRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        rippleAnim?.cancel()
        super.onDetachedFromWindow()
    }
}
