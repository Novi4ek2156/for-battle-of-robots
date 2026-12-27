package com.example.izbushka

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class JoystickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onMoveListener: ((x: Float, y: Float) -> Unit)? = null

    private var centerX = 0f
    private var centerY = 0f
    private var baseRadius = 0f
    private var hatRadius = 0f
    private var hatX = 0f
    private var hatY = 0f
    private var isTouching = false

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.surface)
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.button)
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x33FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val hatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.button)
        style = Paint.Style.FILL
    }

    private val hatActiveColor = ContextCompat.getColor(context, R.color.accent)
    private val hatIdleColor = ContextCompat.getColor(context, R.color.button)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        val minDim = minOf(w, h).toFloat()
        baseRadius = minDim * 0.42f
        hatRadius = minDim * 0.16f
        hatX = centerX
        hatY = centerY
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawCircle(centerX, centerY, baseRadius, basePaint)
        canvas.drawCircle(centerX, centerY, baseRadius, ringPaint)

        canvas.drawLine(centerX - baseRadius * 0.7f, centerY, centerX + baseRadius * 0.7f, centerY, crossPaint)
        canvas.drawLine(centerX, centerY - baseRadius * 0.7f, centerX, centerY + baseRadius * 0.7f, crossPaint)

        hatPaint.color = if (isTouching) hatActiveColor else hatIdleColor
        canvas.drawCircle(hatX, hatY, hatRadius, hatPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (baseRadius <= 0f) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                isTouching = true
                val dx = event.x - centerX
                val dy = event.y - centerY
                val dist = hypot(dx, dy)

                if (dist <= baseRadius) {
                    hatX = event.x
                    hatY = event.y
                } else {
                    val angle = atan2(dy, dx)
                    hatX = centerX + cos(angle) * baseRadius
                    hatY = centerY + sin(angle) * baseRadius
                }

                val normX = ((hatX - centerX) / baseRadius).coerceIn(-1f, 1f)
                val normY = (-((hatY - centerY) / baseRadius)).coerceIn(-1f, 1f)
                val filteredX = if (kotlin.math.abs(normX) < 0.08f) 0f else normX
                val filteredY = if (kotlin.math.abs(normY) < 0.08f) 0f else normY

                onMoveListener?.invoke(filteredX, filteredY)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isTouching = false
                hatX = centerX
                hatY = centerY
                onMoveListener?.invoke(0f, 0f)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
