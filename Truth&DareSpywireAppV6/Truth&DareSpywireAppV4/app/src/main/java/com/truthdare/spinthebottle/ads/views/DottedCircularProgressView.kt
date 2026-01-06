package com.truthdare.spinthebottle.ads.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import androidx.core.graphics.toColorInt

class DottedCircularProgressView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#000000".toColorInt()
        style = Paint.Style.FILL
    }

    private val dotCount = 12
    private val dotRadius = 8f
    private val circleRadius = 60f
    private var angle = 0f

    private val handler = Handler(Looper.getMainLooper())
    private val animator = object : Runnable {
        override fun run() {
            angle += 30f
            invalidate()
            handler.postDelayed(this, 100)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(animator)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(animator)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = height / 2f

        for (i in 0 until dotCount) {
            val rad = Math.toRadians(((360f / dotCount) * i + angle).toDouble())
            val x = (centerX + circleRadius * cos(rad)).toFloat()
            val y = (centerY + circleRadius * sin(rad)).toFloat()
            canvas.drawCircle(x, y, dotRadius, paint)
        }
    }
}
