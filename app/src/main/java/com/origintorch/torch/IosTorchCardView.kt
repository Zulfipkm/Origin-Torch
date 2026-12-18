package com.origintorch.torch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class IosTorchCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Firefly(
        var xFrac: Float,
        var yFrac: Float,
        var vx: Float,
        var vy: Float,
        val radius: Float,
        val phase: Float,
        val blinkSpeed: Float,
        val driftPhase: Float,
        val isBrightCore: Boolean
    )

    var isTorchOn: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                animateGlowTo(if (value) 1f else 0f)
            }
        }

    var brightnessFraction: Float = 0.7f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (abs(field - clamped) < 0.001f) return
            field = clamped
            if (isDragging) {
                renderedBrightness = clamped
                invalidate()
            } else {
                animateBrightnessTo(clamped)
            }
        }

    var spreadFraction: Float = 0.5f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (abs(field - clamped) < 0.001f) return
            field = clamped
            if (isDragging) {
                renderedSpread = clamped
                invalidate()
            } else {
                animateSpreadTo(clamped)
            }
        }

    var onTogglePower: (() -> Unit)? = null
    var onBrightnessChanged: ((Float) -> Unit)? = null
    var onSpreadChanged: ((Float) -> Unit)? = null

    private var glowProgress = 0f
    private var renderedBrightness = brightnessFraction
    private var renderedSpread = spreadFraction
    private var sheenShift = 0f
    private var elapsedSec = 0f
    private var lastFrameNanos = 0L
    private var isLoopRunning = false

    private var glowAnimator: ValueAnimator? = null
    private var brightnessAnimator: ValueAnimator? = null
    private var spreadAnimator: ValueAnimator? = null

    private val fireflies = List(34) { idx ->
        val rng = Random(idx * 131 + 19)
        Firefly(
            xFrac = rng.nextFloat(),
            yFrac = rng.nextFloat(),
            vx = (rng.nextFloat() - 0.5f) * 0.09f,
            vy = -0.05f - rng.nextFloat() * 0.11f,
            radius = 3.2f + rng.nextFloat() * 4.5f,
            phase = rng.nextFloat() * 6.283f,
            blinkSpeed = 2.2f + rng.nextFloat() * 3.8f,
            driftPhase = rng.nextFloat() * 6.283f,
            isBrightCore = idx % 3 != 0
        )
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAttachedToWindow || !isLoopRunning) return

            if (lastFrameNanos == 0L) {
                lastFrameNanos = frameTimeNanos
            }
            val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameTimeNanos
            elapsedSec += dt

            for (f in fireflies) {
                val sway = sin((elapsedSec * 1.6f + f.driftPhase).toDouble()).toFloat() * 0.04f
                f.xFrac += (f.vx + sway) * dt
                f.yFrac += f.vy * dt

                if (f.yFrac < -0.08f) {
                    f.yFrac = 1.08f
                    f.xFrac = ((f.xFrac + 0.29f) % 1f).coerceIn(0f, 1f)
                }
                if (f.xFrac < -0.08f) f.xFrac = 1.08f
                if (f.xFrac > 1.08f) f.xFrac = -0.08f
            }

            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val flarePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
    }
    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        color = Color.parseColor("#33FFFFFF")
    }
    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#45FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        strokeCap = Paint.Cap.ROUND
    }
    private val arcActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F5FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 4.2f
        strokeCap = Paint.Cap.ROUND
    }
    private val torchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2FFFFFF")
        style = Paint.Style.FILL
    }
    private val sunRayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }

    private val cardRect = RectF()
    private val innerRect = RectF()
    private val arcRect = RectF()
    private val partRect = RectF()
    private val beamPath = Path()
    private val clipPath = Path()

    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    private fun startFireflyLoop() {
        if (isLoopRunning) return
        isLoopRunning = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stopFireflyLoop() {
        isLoopRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private fun animateGlowTo(target: Float) {
        glowAnimator?.cancel()
        glowAnimator = ValueAnimator.ofFloat(glowProgress, target).apply {
            duration = 320L
            interpolator = OvershootInterpolator(0.75f)
            addUpdateListener {
                glowProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun animateBrightnessTo(target: Float) {
        brightnessAnimator?.cancel()
        brightnessAnimator = ValueAnimator.ofFloat(renderedBrightness, target).apply {
            duration = 160L
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener {
                renderedBrightness = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun animateSpreadTo(target: Float) {
        spreadAnimator?.cancel()
        spreadAnimator = ValueAnimator.ofFloat(renderedSpread, target).apply {
            duration = 180L
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener {
                renderedSpread = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startFireflyLoop()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cornerRadius = w * 0.22f

        cardRect.set(2f, 2f, w - 2f, h - 2f)
        innerRect.set(4.5f, 4.5f, w - 4.5f, h - 4.5f)

        clipPath.reset()
        clipPath.addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        glassFillPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.parseColor("#44FFFFFF"),
                Color.parseColor("#1D192230"),
                Color.parseColor("#2E0A0D14")
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cardRect, glassFillPaint)

        // Minnaminung / firefly particles with soft glow & twinkle flares
        for (f in fireflies) {
            val rawWave = sin((elapsedSec * f.blinkSpeed + f.phase).toDouble())
            val twinkle = ((rawWave + 1.0) * 0.5).toFloat()
            val pulse = twinkle * twinkle
            val px = f.xFrac * w
            val py = f.yFrac * h
            val haloR = f.radius * (1.8f + 1.8f * pulse)

            val haloAlpha = (24 + (135 * pulse)).roundToInt().coerceIn(0, 255)
            haloPaint.shader = RadialGradient(
                px, py, haloR.coerceAtLeast(4f),
                intArrayOf(
                    Color.argb(haloAlpha, 255, 255, 255),
                    Color.argb((haloAlpha * 0.35f).roundToInt(), 220, 240, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(px, py, haloR, haloPaint)

            val coreAlpha = (70 + (185 * twinkle)).roundToInt().coerceIn(0, 255)
            corePaint.color = if (f.isBrightCore) {
                Color.argb(coreAlpha, 255, 255, 255)
            } else {
                Color.argb((coreAlpha * 0.72f).roundToInt(), 215, 224, 236)
            }
            canvas.drawCircle(px, py, f.radius * (0.42f + 0.38f * pulse), corePaint)

            if (pulse > 0.62f) {
                val flareLen = f.radius * (1.4f + 1.7f * pulse)
                flarePaint.strokeWidth = 1.4f + 0.8f * pulse
                flarePaint.color = Color.argb((coreAlpha * 0.85f).roundToInt(), 255, 255, 255)
                canvas.drawLine(px - flareLen, py, px + flareLen, py, flarePaint)
                canvas.drawLine(px, py - flareLen, px, py + flareLen, flarePaint)
            }
        }

        val sheenOffsetX = w * 0.85f + sheenShift * w * 0.24f
        sheenPaint.shader = LinearGradient(
            0f, 0f, sheenOffsetX, h * 0.75f,
            intArrayOf(
                Color.parseColor("#30FFFFFF"),
                Color.parseColor("#0DFFFFFF"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 0.75f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cardRect, sheenPaint)

        val effectiveGlow = (glowProgress * renderedBrightness).coerceIn(0f, 1f)
        if (effectiveGlow > 0.01f) {
            val washAlpha = (28 + (74 * effectiveGlow)).roundToInt().coerceIn(0, 255)
            washPaint.shader = RadialGradient(
                cx, h * 0.42f, w * (0.64f + 0.16f * renderedSpread),
                Color.argb(washAlpha, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(cardRect, washPaint)
        }

        val headTopY = h * 0.62f
        val beamTopY = h * 0.22f
        val baseHalfW = w * 0.095f
        val topHalfW = w * (0.14f + 0.30f * renderedSpread)

        if (effectiveGlow > 0.01f) {
            beamPath.reset()
            beamPath.moveTo(cx - baseHalfW, headTopY)
            beamPath.lineTo(cx - topHalfW, beamTopY)
            beamPath.lineTo(cx + topHalfW, beamTopY)
            beamPath.lineTo(cx + baseHalfW, headTopY)
            beamPath.close()

            val coreAlpha = (55 + (175 * effectiveGlow)).roundToInt().coerceIn(0, 255)
            beamPaint.shader = LinearGradient(
                cx, headTopY, cx, beamTopY,
                Color.argb(coreAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)
        }

        val arcRadius = w * 0.58f
        val arcCenterY = h * 0.25f + arcRadius
        arcRect.set(cx - arcRadius, arcCenterY - arcRadius, cx + arcRadius, arcCenterY + arcRadius)
        val startAngle = 228f
        val sweepAngle = 84f
        canvas.drawArc(arcRect, startAngle, sweepAngle, false, arcTrackPaint)

        val activeSweep = sweepAngle * effectiveGlow
        if (activeSweep > 1f) {
            val activeStart = startAngle + (sweepAngle - activeSweep) / 2f
            canvas.drawArc(arcRect, activeStart, activeSweep, false, arcActivePaint)
        }

        drawSunIcon(canvas, w * 0.86f, h * 0.35f, w * 0.022f, effectiveGlow)

        torchPaint.color = if (isTorchOn) Color.parseColor("#FAFFFFFF") else Color.parseColor("#B8FFFFFF")
        val headHalfW = w * 0.095f
        val headH = h * 0.055f
        partRect.set(cx - headHalfW, headTopY, cx + headHalfW, headTopY + headH)
        canvas.drawRoundRect(partRect, 8f, 8f, torchPaint)

        val handleHalfW = w * 0.052f
        val handleTop = headTopY + headH + h * 0.015f
        val handleBottom = h * 0.83f
        partRect.set(cx - handleHalfW, handleTop, cx + handleHalfW, handleBottom)
        canvas.drawRoundRect(partRect, 14f, 14f, torchPaint)

        canvas.restore()

        rimPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.parseColor("#D8FFFFFF"),
                Color.parseColor("#38FFFFFF"),
                Color.parseColor("#1CFFFFFF"),
                Color.parseColor("#99FFFFFF")
            ),
            floatArrayOf(0f, 0.30f, 0.70f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, rimPaint)
        canvas.drawRoundRect(innerRect, cornerRadius - 2.5f, cornerRadius - 2.5f, innerRimPaint)
    }

    private fun drawSunIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, glow: Float) {
        val alpha = (140 + (115 * glow)).roundToInt().coerceIn(0, 255)
        sunPaint.alpha = alpha
        sunRayPaint.alpha = alpha
        canvas.drawCircle(cx, cy, r, sunPaint)
        val innerR = r * 1.55f
        val outerR = r * 2.3f
        for (i in 0 until 8) {
            val rad = Math.toRadians((i * 45).toDouble())
            val x1 = cx + (innerR * cos(rad)).toFloat()
            val y1 = cy + (innerR * sin(rad)).toFloat()
            val x2 = cx + (outerR * cos(rad)).toFloat()
            val y2 = cy + (outerR * sin(rad)).toFloat()
            canvas.drawLine(x1, y1, x2, y2, sunRayPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = downY - event.y
                if (abs(dx) > 10f || abs(dy) > 10f) {
                    isDragging = true
                }
                if (isDragging) {
                    if (abs(dy) >= abs(dx)) {
                        val delta = dy / (height * 0.55f)
                        brightnessFraction = (brightnessFraction + delta).coerceIn(0f, 1f)
                        isTorchOn = brightnessFraction > 0.02f
                        onBrightnessChanged?.invoke(brightnessFraction)
                    } else {
                        val delta = dx / (width * 0.7f)
                        spreadFraction = (spreadFraction + delta).coerceIn(0f, 1f)
                        sheenShift = (spreadFraction - 0.5f) * 2f
                        onSpreadChanged?.invoke(spreadFraction)
                    }
                    downX = event.x
                    downY = event.y
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) {
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onTogglePower?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        stopFireflyLoop()
        glowAnimator?.cancel()
        brightnessAnimator?.cancel()
        spreadAnimator?.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }
}
