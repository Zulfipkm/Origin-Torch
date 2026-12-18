package com.example.torchclone

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot
import kotlin.math.min

class IosTorchCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var isTorchOn = false
        set(value) {
            field = value
            invalidate()
        }

    var brightnessFraction = 0.5f // 0f..1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var spreadFraction = 0.5f // 0f..1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var onTogglePower: (() -> Unit)? = null
    var onBrightnessChanged: ((Float) -> Unit)? = null
    var onSpreadChanged: ((Float) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var startBrightness = 0f
    private var startSpread = 0f
    private var movedPastSlop = false

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#141418")
        style = Paint.Style.FILL
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24262E")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val arcTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#28FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    private val arcActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    private val torchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val cardRect = RectF()
    private val arcRect = RectF()
    private val beamPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cornerRadius = min(w, h) * 0.16f

        cardRect.set(4f, 4f, w - 4f, h - 4f)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)

        val save = canvas.save()
        val clipPath = Path().apply { addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        if (isTorchOn && brightnessFraction > 0.01f) {
            val centerX = w / 2f
            val neckY = h * 0.56f
            val topY = h * (0.42f - 0.38f * brightnessFraction)
            val halfSpread = w * (0.14f + 0.34f * spreadFraction)

            beamPath.reset()
            beamPath.moveTo(centerX - w * 0.06f, neckY)
            beamPath.lineTo(centerX - halfSpread, topY)
            beamPath.lineTo(centerX + halfSpread, topY)
            beamPath.lineTo(centerX + w * 0.06f, neckY)
            beamPath.close()

            beamPaint.shader = LinearGradient(
                centerX, neckY, centerX, topY,
                Color.argb((180 * brightnessFraction).toInt(), 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(beamPath, beamPaint)

            val arcRadius = w * 0.38f
            arcRect.set(centerX - arcRadius, neckY - arcRadius * 1.15f, centerX + arcRadius, neckY + arcRadius * 0.85f)
            canvas.drawArc(arcRect, 225f, 90f, false, arcTrackPaint)
            canvas.drawArc(arcRect, 225f, 90f * brightnessFraction, false, arcActivePaint)
        }

        val cx = w / 2f
        val bodyW = w * 0.09f
        val bodyTop = h * 0.58f
        val bodyBot = h * 0.86f
        torchPaint.color = if (isTorchOn) Color.WHITE else Color.parseColor("#9A9EA8")
        canvas.drawRoundRect(cx - bodyW / 2f, bodyTop, cx + bodyW / 2f, bodyBot, 14f, 14f, torchPaint)
        canvas.drawRoundRect(cx - bodyW * 0.85f, bodyTop - h * 0.06f, cx + bodyW * 0.85f, bodyTop, 10f, 10f, torchPaint)

        canvas.restoreToCount(save)
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, rimPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = event.x
                downY = event.y
                startBrightness = brightnessFraction
                startSpread = spreadFraction
                movedPastSlop = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = downY - event.y
                if (!movedPastSlop && hypot(dx, dy) > touchSlop) {
                    movedPastSlop = true
                }
                if (movedPastSlop) {
                    val newBrightness = (startBrightness + dy / (height * 0.65f)).coerceIn(0f, 1f)
                    val newSpread = (startSpread + dx / (width * 0.8f)).coerceIn(0f, 1f)
                    brightnessFraction = newBrightness
                    spreadFraction = newSpread
                    onBrightnessChanged?.invoke(newBrightness)
                    onSpreadChanged?.invoke(newSpread)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!movedPastSlop) {
                    onTogglePower?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
