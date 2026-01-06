package com.example.widgets.helpers

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.animation.doOnEnd
import kotlin.math.abs

class CustomMorphingFaceView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var currentMood = 1
    private var targetMood = 1
    private var morphProgress = 1f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var morphAnimator: ValueAnimator? = null

    init {
        currentMood = 1
        targetMood = 1
        morphProgress = 1f
    }

    fun setMood(moodIndex: Int, animate: Boolean = true) {
        if (moodIndex == currentMood && morphProgress == 1f) return

        targetMood = moodIndex
        morphAnimator?.cancel()

        if (animate) {
            morphProgress = 0f
            morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 800
                addUpdateListener { animator ->
                    morphProgress = animator.animatedValue as Float
                    invalidate()
                }
                doOnEnd {
                    currentMood = targetMood
                    morphProgress = 1f
                }
                start()
            }
        } else {
            currentMood = moodIndex
            morphProgress = 1f
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = height / 2f
        val scale = width / 320f

        val morphedShape = getMorphedShapeSmooth()

        // Draw left eye
        drawEye(canvas, centerX - (70 * scale), centerY - (40 * scale), morphedShape, true, scale)

        // Draw right eye
        drawEye(canvas, centerX + (70 * scale), centerY - (40 * scale), morphedShape, false, scale)

        // Draw mouth
        drawMouth(canvas, centerX, centerY + (70 * scale), morphedShape, scale)
    }

    private fun drawEye(canvas: Canvas, x: Float, y: Float, shape: MorphedShapeSmooth, isLeft: Boolean, scale: Float) {
        paint.color = Color.parseColor(shape.eyeColor)
        paint.style = Paint.Style.FILL

        val eyeType = shape.currentEyeType
        val radius = shape.eyeRadius * scale

        when (eyeType) {
            EyeType.FULL_CIRCLE -> {
                // Sad & Happy: Large full circles
                canvas.drawCircle(x, y, radius, paint)
            }
            EyeType.HALF_CIRCLE -> {
                // Calm: Half circles at bottom (happy eyes - upward arc)
                val path = Path()
                val rectF = RectF(x - radius, y - radius, x + radius, y + radius)
                path.moveTo(x - radius, y)
                path.arcTo(rectF, 0f, 180f, false)
                path.close()
                canvas.drawPath(path, paint)
            }
            EyeType.SMALL_CIRCLE -> {
                // Anxious: Smaller circles
                canvas.drawCircle(x, y, radius, paint)
            }
            EyeType.ANGLED -> {
                // Angry: Angled/rotated eyes (< and >)
                canvas.save()
                canvas.rotate(if (isLeft) -25f else 25f, x, y)
                canvas.drawCircle(x, y, radius, paint)
                canvas.restore()
            }
            EyeType.X_SHAPE -> {
                // X shaped eyes for extreme emotions
                val path = Path()
                val size = radius * 0.7f
                // First diagonal
                path.moveTo(x - size, y - size)
                path.lineTo(x + size, y + size)
                // Second diagonal
                path.moveTo(x + size, y - size)
                path.lineTo(x - size, y + size)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 8 * scale
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawPath(path, paint)
                paint.style = Paint.Style.FILL
            }
        }
    }

    private fun drawMouth(canvas: Canvas, centerX: Float, centerY: Float, shape: MorphedShapeSmooth, scale: Float) {
        paint.color = Color.parseColor(shape.mouthColor)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 14 * scale
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        val mouthWidth = shape.mouthWidth * scale
        val mouthHeight = shape.mouthHeight * scale
        val mouthType = shape.currentMouthType

        when (mouthType) {
            MouthType.CURVED_DOWN -> {
                // SAD: Strong frown - arc curving downward

                val rectF = RectF(
                    centerX - mouthWidth,
                    centerY - mouthHeight,
                    centerX + mouthWidth,
                    centerY + (mouthHeight * 0.5f)
                )

                canvas.drawArc(rectF, 180f, 180f, false, paint)
            }
            MouthType.CURVED_UP -> {
                // CALM & HAPPY: Smile - arc curving upward
                val rectF = RectF(
                    centerX - mouthWidth,
                    centerY - (mouthHeight * 0.5f),
                    centerX + mouthWidth,
                    centerY + mouthHeight
                )
                canvas.drawArc(rectF, 0f, 180f, false, paint)
            }
            MouthType.STRAIGHT -> {
                // ANXIOUS: Straight line - neutral mouth
                paint.style = Paint.Style.STROKE
                canvas.drawLine(
                    centerX - mouthWidth,
                    centerY,
                    centerX + mouthWidth,
                    centerY,
                    paint
                )
            }
            MouthType.ANGRY_V -> {
                // ANGRY: V shape - two angled lines forming inverted smile
                val path = Path()
                path.moveTo(centerX - mouthWidth, centerY - mouthHeight)
                path.lineTo(centerX, centerY + mouthHeight)
                path.lineTo(centerX + mouthWidth, centerY - mouthHeight)
                canvas.drawPath(path, paint)
            }
            MouthType.O_SHAPE -> {
                // Surprised: O shape circle
                canvas.drawCircle(centerX, centerY, mouthWidth * 0.4f, paint.apply {
                    style = Paint.Style.STROKE
                })
            }
        }
    }

    private fun getMorphedShapeSmooth(): MorphedShapeSmooth {
        val fromShape = getMoodShapeSmooth(currentMood)
        val toShape = getMoodShapeSmooth(targetMood)

        // Smooth interpolation of numeric properties
        val eyeRadius = interpolate(fromShape.eyeRadius, toShape.eyeRadius, morphProgress)
        val mouthWidth = interpolate(fromShape.mouthWidth, toShape.mouthWidth, morphProgress)
        val mouthHeight = interpolate(fromShape.mouthHeight, toShape.mouthHeight, morphProgress)

        // Color interpolation
        val eyeColor = interpolateColor(fromShape.eyeColor, toShape.eyeColor, morphProgress)
        val mouthColor = interpolateColor(fromShape.mouthColor, toShape.mouthColor, morphProgress)

        // Determine which type to show based on progress
        val eyeType = if (morphProgress < 0.5f) fromShape.currentEyeType else toShape.currentEyeType
        val mouthType = if (morphProgress < 0.5f) fromShape.currentMouthType else toShape.currentMouthType

        return MorphedShapeSmooth(
            eyeRadius = eyeRadius,
            mouthWidth = mouthWidth,
            mouthHeight = mouthHeight,
            eyeColor = eyeColor,
            mouthColor = mouthColor,
            currentEyeType = eyeType,
            currentMouthType = mouthType,
            eyeRotation = 0f
        )
    }

    private fun getMoodShapeSmooth(moodIndex: Int): MorphedShapeSmooth {
        return when (moodIndex) {
            0 -> MorphedShapeSmooth(  // SAD - Brown full circles, deep frown
                eyeRadius = 35f,
                mouthWidth = 60f,
                mouthHeight = 45f,
                eyeColor = "#9C531E",
                mouthColor = "#9C531E",
                currentEyeType = EyeType.FULL_CIRCLE,
                currentMouthType = MouthType.CURVED_DOWN
            )
            1 -> MorphedShapeSmooth(  // CALM - Green half circles (happy eyes), gentle smile
                eyeRadius = 32f,
                mouthWidth = 55f,
                mouthHeight = 35f,
                eyeColor = "#2E7D32",
                mouthColor = "#2E7D32",
                currentEyeType = EyeType.HALF_CIRCLE,
                currentMouthType = MouthType.CURVED_UP
            )
            2 -> MorphedShapeSmooth(  // HAPPY - Blue full circles, big smile
                eyeRadius = 36f,
                mouthWidth = 65f,
                mouthHeight = 50f,
                eyeColor = "#1565C0",
                mouthColor = "#1565C0",
                currentEyeType = EyeType.FULL_CIRCLE,
                currentMouthType = MouthType.CURVED_UP
            )
            3 -> MorphedShapeSmooth(  // ANGRY - Red angled eyes, V frown
                eyeRadius = 34f,
                mouthWidth = 60f,
                mouthHeight = 40f,
                eyeColor = "#C62828",
                mouthColor = "#C62828",
                currentEyeType = EyeType.ANGLED,
                currentMouthType = MouthType.ANGRY_V
            )
            4 -> MorphedShapeSmooth(  // ANXIOUS - Brown small circles, straight mouth
                eyeRadius = 28f,
                mouthWidth = 50f,
                mouthHeight = 25f,
                eyeColor = "#6D4C41",
                mouthColor = "#6D4C41",
                currentEyeType = EyeType.SMALL_CIRCLE,
                currentMouthType = MouthType.STRAIGHT
            )
            else -> MorphedShapeSmooth()
        }
    }

    private fun interpolate(from: Float, to: Float, progress: Float): Float {
        return from + (to - from) * progress
    }

    private fun interpolateColor(fromColor: String, toColor: String, progress: Float): String {
        val fromInt = Color.parseColor(fromColor)
        val toInt = Color.parseColor(toColor)

        val fromA = (fromInt shr 24) and 0xff
        val fromR = (fromInt shr 16) and 0xff
        val fromG = (fromInt shr 8) and 0xff
        val fromB = fromInt and 0xff

        val toA = (toInt shr 24) and 0xff
        val toR = (toInt shr 16) and 0xff
        val toG = (toInt shr 8) and 0xff
        val toB = toInt and 0xff

        val a = (fromA + (toA - fromA) * progress).toInt()
        val r = (fromR + (toR - fromR) * progress).toInt()
        val g = (fromG + (toG - fromG) * progress).toInt()
        val b = (fromB + (toB - fromB) * progress).toInt()

        return String.format("#%02X%02X%02X%02X", a, r, g, b)
    }

    data class MorphedShapeSmooth(
        val eyeRadius: Float = 32f,
        val mouthWidth: Float = 55f,
        val mouthHeight: Float = 35f,
        val eyeColor: String = "#2E7D32",
        val mouthColor: String = "#2E7D32",
        val currentEyeType: EyeType = EyeType.HALF_CIRCLE,
        val currentMouthType: MouthType = MouthType.CURVED_UP,
        val eyeRotation: Float = 0f
    )

    enum class EyeType {
        FULL_CIRCLE,      // Sad, Happy, Angry
        HALF_CIRCLE,      // Calm (happy eyes)
        SMALL_CIRCLE,     // Anxious
        ANGLED,           // Angry (< and >)
        X_SHAPE           // Extreme emotions
    }

    enum class MouthType {
        CURVED_DOWN,      // Sad frown
        CURVED_UP,        // Calm & Happy smile
        STRAIGHT,         // Anxious neutral
        ANGRY_V,          // Angry V shape
        O_SHAPE           // Surprised
    }
}