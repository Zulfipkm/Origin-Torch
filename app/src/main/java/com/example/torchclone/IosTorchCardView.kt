package com.origintorch.torch

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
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
            field = value
            invalidate()
        }

    var brightnessFraction: Float = 0.7f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var spreadFraction: Float = 0.5f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var onTogglePower: (() -> Unit)? = null
    var onBrightnessChanged: ((Float) -> Unit)? = null
    var onSpreadChanged: ((Float) -> Unit)? = null

    // Glassy translucent card fill (~40% dark tint)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#660B0B0E")
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#44FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#40FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        strokeCap = Paint.Cap.ROUND
    }

    private val arcActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
    }

    private val torchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6FFFFFF")
        style = Paint.Style.FILL
    }

    private val sunRayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }

    private val cardRect = RectF()
    private val arcRect = RectF()
    private val partRect = RectF()
    private val beamPath = Path()

    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cornerRadius = w * 0.18f

        cardRect.set(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)

        // Subtle atmospheric glow wash behind the beam when ON
        if (isTorchOn && brightnessFraction > 0.01f) {
            val washAlpha = (22 + (46 * brightnessFraction)).roundToInt().coerceIn(0, 255)
            washPaint.shader = RadialGradient(
                cx, h * 0.42f, w * 0.65f,
                Color.argb(washAlpha, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, washPaint)
        }

        // Glass border drawn after wash so the edge stays crisp
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, rimPaint)

        // Conical white light beam shooting upward
        val headTopY = h * 0.64f
        val beamTopY = h * 0.25f
        val baseHalfW = w * 0.095f
        val topHalfW = w * (0.14f + 0.28f * spreadFraction)

        if (isTorchOn && brightnessFraction > 0.01f) {
            beamPath.reset()
            beamPath.moveTo(cx - baseHalfW, headTopY)
            beamPath.lineTo(cx - topHalfW, beamTopY)
            beamPath.lineTo(cx + topHalfW, beamTopY)
            beamPath.lineTo(cx + baseHalfW, headTopY)
            beamPath.close()

            val coreAlpha = (65 + (155 * brightnessFraction)).roundToInt().coerceIn(0, 255)
            beamPaint.shader = LinearGradient(
                cx, headTopY, cx, beamTopY,
                Color.argb(coreAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)
        }

        // Curved arc track at the top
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

        // Active bright arc proportional to brightness
        val activeSweep = if (isTorchOn) sweepAngle * brightnessFraction else 0f
        if (activeSweep > 1f) {
            val activeStart = startAngle + (sweepAngle - activeSweep) / 2f
            canvas.drawArc(arcRect, activeStart, activeSweep, false, arcActivePaint)
        }

        // Small sun icon at the right end of the arc
        drawSunIcon(canvas, w * 0.87f, h * 0.36f, w * 0.022f)

        // Flashlight icon centered at the bottom
        torchPaint.color = if (isTorchOn) Color.parseColor("#F2FFFFFF") else Color.parseColor("#999EA8")

        // Torch head
        val headHalfW = w * 0.095f
        val headH = h * 0.055f
        partRect.set(cx - headHalfW, headTopY, cx + headHalfW, headTopY + headH)
        canvas.drawRoundRect(partRect, 8f, 8f, torchPaint)

        // Torch handle
        val handleHalfW = w * 0.052f
        val handleTop = headTopY + headH + h * 0.015f
        val handleBottom = h * 0.86f
        partRect.set(cx - handleHalfW, handleTop, cx + handleHalfW, handleBottom)
        canvas.drawRoundRect(partRect, 14f, 14f, torchPaint)
    }

    private fun drawSunIcon(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        sunPaint.alpha = if (isTorchOn) 240 else 140
        sunRayPaint.alpha = if (isTorchOn) 240 else 140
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
                        onSpreadChanged?.invoke(spreadFraction)
                    }
                    downX = event.x
                    downY = event.y
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isDragging) {
                    onTogglePower?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
