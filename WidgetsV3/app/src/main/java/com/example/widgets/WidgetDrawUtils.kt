package com.example.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

object WidgetDrawUtils {
    fun dpToPx(context: Context, dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()

//     fun createProgressCircle(context: Context, percent: Int, color: Int, sizeDp: Int = 70, strokeDp: Float = 4f): Bitmap {
//        val sizePx = dpToPx(context, sizeDp)
//        val strokePx = strokeDp * context.resources.displayMetrics.density
//        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
//        val canvas = Canvas(bitmap)
//
//        val paintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//            style = Paint.Style.STROKE
//            strokeWidth = strokePx
//            this.color = Color.parseColor("#E5E5E5")
//            strokeCap = Paint.Cap.ROUND
//        }
//
//        val paintProg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//            style = Paint.Style.STROKE
//            strokeWidth = strokePx
//            this.color = color
//            strokeCap = Paint.Cap.ROUND
//        }
//
//        val padding = strokePx / 2f
//        val rect = RectF(padding, padding, sizePx - padding, sizePx - padding)
//
//        canvas.drawArc(rect, 0f, 360f, false, paintBg)
//        val sweep = (percent.coerceIn(0, 100) / 100f) * 360f
//        canvas.drawArc(rect, -90f, -sweep, false, paintProg)
//
//         // Draw colorful end dot
//         val endAngle = -90f + -sweep
//         val angleRad = Math.toRadians(endAngle.toDouble())
//         val cx = sizePx / 2f
//         val cy = sizePx / 2f
//         val radius = (sizePx / 2f) - padding
//         val endX = (cx + radius * Math.cos(angleRad)).toFloat()
//         val endY = (cy + radius * Math.sin(angleRad)).toFloat()
//
//         val paintDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//             style = Paint.Style.FILL
//             this.color = color
//         }
//
//         canvas.drawCircle(endX, endY, strokePx * 1.1f, paintDot)
//         return bitmap
//
//     }


    fun createProgressCircle(
        context: Context,
        percent: Int,
        color: Int,
        sizeDp: Int = 70,
        strokeDp: Float = 4f
    ): Bitmap {

        val sizePx = dpToPx(context, sizeDp)
        val strokePx = strokeDp * context.resources.displayMetrics.density
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val padding = strokePx + 1f
        val rect = RectF(padding, padding, sizePx - padding, sizePx - padding)

        val paintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            this.color = Color.parseColor("#E5E5E5")
            strokeCap = Paint.Cap.ROUND
        }

        val paintProg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            this.color = color
            strokeCap = Paint.Cap.ROUND
        }

        canvas.drawArc(rect, 0f, 360f, false, paintBg)

        val sweep = (percent.coerceIn(0, 100) / 100f) * 360f
        canvas.drawArc(rect, -90f, -sweep, false, paintProg)

        if (percent > 0) {
            val center = sizePx / 2f
            val radius = (sizePx / 2f) - padding

            val endAngle = -90f - sweep
            val angleRad = Math.toRadians(endAngle.toDouble())

            val endX = (center + radius * Math.cos(angleRad)).toFloat()
            val endY = (center + radius * Math.sin(angleRad)).toFloat()

            val paintDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                this.color = color
            }

            canvas.drawCircle(endX, endY, strokePx * 1.2f, paintDot)
        }

        return bitmap
    }


}