package com.origintorch.torch

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt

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

    var brightnessFraction: Float = 0.5f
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

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#141418")
        style = Paint.Style.FILL
    }

    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#28FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val torchBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val sliderTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24262E")
        style = Paint.Style.FILL
    }

    private val sliderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF9F0A")
        style = Paint.Style.FILL
    }

    private val rect = RectF()
    private val trackRect = RectF()
    private val fillRect = RectF()
    private val beamPath = Path()

    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = 56f

        rect.set(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        canvas.drawRoundRect(rect, radius, radius, rimPaint)

        // Glowing beam cone when torch is ON
        if (isTorchOn && brightnessFraction > 0.01f) {
            val topY = h * 0.14f
            val baseY = h * 0.44f
            val spreadHalfW = w * (0.14f + 0.28f * spreadFraction)
            val topHalfW = w * 0.09f

            beamPath.reset()
            beamPath.moveTo(w / 2f - topHalfW, baseY)
            beamPath.lineTo(w / 2f - spreadHalfW, topY)
            beamPath.lineTo(w / 2f + spreadHalfW, topY)
            beamPath.lineTo(w / 2f + topHalfW, baseY)
            beamPath.close()

            val alpha = (60 + (170 * brightnessFraction)).roundToInt().coerceIn(0, 255)
            beamPaint.shader = LinearGradient(
                w / 2f, baseY, w / 2f, topY,
                Color.argb(alpha, 255, 220, 140),
                Color.argb(0, 255, 220, 140),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)
        }

        // Torch icon body
        val cx = w / 2f
        val headTop = h * 0.44f
        val headBottom = h * 0.51f
        val bodyBottom = h * 0.68f
        torchBodyPaint.color = if (isTorchOn) Color.WHITE else Color.parseColor("#9A9EA8")

        // Head
        rect.set(cx - w * 0.11f, headTop, cx + w * 0.11f, headBottom)
        canvas.drawRoundRect(rect, 12f, 12f, torchBodyPaint)

        // Handle
        rect.set(cx - w * 0.065f, headBottom + 6f, cx + w * 0.065f, bodyBottom)
        canvas.drawRoundRect(rect, 14f, 14f, torchBodyPaint)

        // Brightness slider bar at bottom
        val padH = w * 0.14f
        val trackHeight = 28f
        val trackTop = h * 0.78f
        trackRect.set(padH, trackTop, w - padH, trackTop + trackHeight)
        canvas.drawRoundRect(trackRect, trackHeight / 2f, trackHeight / 2f, sliderTrackPaint)

        val activeFraction = if (isTorchOn) brightnessFraction else 0f
        if (activeFraction > 0f) {
            fillRect.set(
                padH,
                trackTop,
                padH + (w - padH * 2f) * activeFraction,
                trackTop + trackHeight
            )
            canvas.drawRoundRect(fillRect, trackHeight / 2f, trackHeight / 2f, sliderFillPaint)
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
                if (abs(dx) > 12f || abs(dy) > 12f) {
                    isDragging = true
                }
                if (isDragging) {
                    if (abs(dy) >= abs(dx)) {
                        val delta = dy / (height * 0.65f)
                        brightnessFraction = (brightnessFraction + delta).coerceIn(0f, 1f)
                        isTorchOn = brightnessFraction > 0.02f
                        onBrightnessChanged?.invoke(brightnessFraction)
                    } else {
                        val delta = dx / (width * 0.8f)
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
