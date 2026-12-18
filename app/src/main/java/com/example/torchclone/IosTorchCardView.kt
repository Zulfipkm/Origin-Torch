package com.origintorch.torch

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class IosTorchCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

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
                animateProperty(
                    start = renderedBrightness,
                    end = clamped,
                    duration = 160L
                ) { renderedBrightness = it }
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
                animateProperty(
                    start = renderedSpread,
                    end = clamped,
                    duration = 180L
                ) { renderedSpread = it }
            }
        }

    var onTogglePower: (() -> Unit)? = null
    var onBrightnessChanged: ((Float) -> Unit)? = null
    var onSpreadChanged: ((Float) -> Unit)? = null

    private var glowProgress = 0f
    private var renderedBrightness = brightnessFraction
    private var renderedSpread = spreadFraction
    private var sheenShift = 0f

    private var glowAnimator: ValueAnimator? = null
    private var brightnessAnimator: ValueAnimator? = null
    private var spreadAnimator: ValueAnimator? = null

    private val scaleSpringX by lazy {
        SpringAnimation(this, DynamicAnimation.SCALE_X).apply {
            spring = SpringForce(1f).apply {
                stiffness = SpringForce.STIFFNESS_MEDIUM_LOW
                dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
            }
        }
    }

    private val scaleSpringY by lazy {
        SpringAnimation(this, DynamicAnimation.SCALE_Y).apply {
            spring = SpringForce(1f).apply {
                stiffness = SpringForce.STIFFNESS_MEDIUM_LOW
                dampingRatio = SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY
            }
        }
    }

    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
    }

    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
        color = Color.parseColor("#26FFFFFF")
    }

    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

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

    private val torchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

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

    private fun animateProperty(
        start: Float,
        end: Float,
        duration: Long,
        onUpdate: (Float) -> Unit
    ) {
        val animator = if (onUpdate === ::setBrightnessAnim) brightnessAnimator else spreadAnimator
        animator?.cancel()
        val next = ValueAnimator.ofFloat(start, end).apply {
            this.duration = duration
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener {
                onUpdate(it.animatedValue as Float)
                invalidate()
            }
            start()
        }
        if (onUpdate === ::setBrightnessAnim) brightnessAnimator = next else spreadAnimator = next
    }

    private fun setBrightnessAnim(v: Float) { renderedBrightness = v }
    private fun setSpreadAnim(v: Float) { renderedSpread = v }

    private fun springScaleTo(target: Float) {
        scaleSpringX.animateToFinalPosition(target)
        scaleSpringY.animateToFinalPosition(target)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cornerRadius = w * 0.22f

        cardRect.set(2f, 2f, w - 2f, h - 2f)
        innerRect.set(4.5f, 4.5f, w - 4.5f, h - 4.5f)

        clipPath.reset()
        clipPath.addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Translucent liquid glass base gradient
        glassFillPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.parseColor("#52FFFFFF"),
                Color.parseColor("#2E181A22"),
                Color.parseColor("#420C0D12")
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cardRect, glassFillPaint)

        // 2. Specular glass sheen that shifts subtly with beam spread
        val sheenOffsetX = w * 0.85f + sheenShift * w * 0.22f
        sheenPaint.shader = LinearGradient(
            0f, 0f, sheenOffsetX, h * 0.75f,
            intArrayOf(
                Color.parseColor("#3CFFFFFF"),
                Color.parseColor("#10FFFFFF"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.35f, 0.75f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cardRect, sheenPaint)

        // 3. Soft internal glow wash when torch is ON
        val effectiveGlow = (glowProgress * renderedBrightness).coerceIn(0f, 1f)
        if (effectiveGlow > 0.01f) {
            val washAlpha = (24 + (66 * effectiveGlow)).roundToInt().coerceIn(0, 255)
            washPaint.shader = RadialGradient(
                cx, h * 0.44f, w * (0.62f + 0.14f * renderedSpread),
                Color.argb(washAlpha, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(cardRect, washPaint)
        }

        // 4. Conical white light beam shooting upward
        val headTopY = h * 0.64f
        val beamTopY = h * 0.24f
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

        // 5. Curved arc track at the top
        val arcRadius = w * 0.58f
        val arcCenterY = h * 0.26f + arcRadius
        arcRect.set(
            cx - arcRadius,
            arcCenterY - arcRadius,
            cx + arcRadius,
            arcCenterY + arcRadius
        )
        val startAngle = 228f
        val sweepAngle = 84f
        canvas.drawArc(arcRect, startAngle, sweepAngle, false, arcTrackPaint)

        val activeSweep = sweepAngle * effectiveGlow
        if (activeSweep > 1f) {
            val activeStart = startAngle + (sweepAngle - activeSweep) / 2f
            canvas.drawArc(arcRect, activeStart, activeSweep, false, arcActivePaint)
        }

        // 6. Sun icon at right edge of arc
        drawSunIcon(canvas, w * 0.86f, h * 0.36f, w * 0.022f, effectiveGlow)

        // 7. Flashlight icon centered at the bottom
        torchPaint.color = if (isTorchOn) {
            Color.parseColor("#FAFFFFFF")
        } else {
            Color.parseColor("#B0FFFFFF")
        }

        val headHalfW = w * 0.095f
        val headH = h * 0.055f
        partRect.set(cx - headHalfW, headTopY, cx + headHalfW, headTopY + headH)
        canvas.drawRoundRect(partRect, 8f, 8f, torchPaint)

        val handleHalfW = w * 0.052f
        val handleTop = headTopY + headH + h * 0.015f
        val handleBottom = h * 0.86f
        partRect.set(cx - handleHalfW, handleTop, cx + handleHalfW, handleBottom)
        canvas.drawRoundRect(partRect, 14f, 14f, torchPaint)

        canvas.restore()

        // 8. Refractive outer glass rim
        rimPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.parseColor("#CCFFFFFF"),
                Color.parseColor("#2EFFFFFF"),
                Color.parseColor("#18FFFFFF"),
                Color.parseColor("#88FFFFFF")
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
                springScaleTo(0.95f)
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
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                springScaleTo(1f)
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
        glowAnimator?.cancel()
        brightnessAnimator?.cancel()
        spreadAnimator?.cancel()
        scaleSpringX.cancel()
        scaleSpringY.cancel()
        super.onDetachedFromWindow()
    }
}
