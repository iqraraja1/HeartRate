package com.truthdare.spinthebottle.ui

import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.addListener
import com.truthdare.spinthebottle.data.model.interfaces.WheelItem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class WheelView<T : WheelItem> @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    // List of items to display on the wheel (players, tasks, etc.)
    var items: List<T> = emptyList()

    // Paint for drawing white borders between slices
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    // Paint for dark overlay on non-winner slices during animation
    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    // Paint for filling slices with colors
    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Paint for drawing text labels on slices
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        textAlign = Paint.Align.CENTER
    }

    // Pre-created gradient paint for 3D effect (OPTIMIZATION: Created once, not in onDraw)
    private val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Color palette for slices (repeats if more than 10 items)
    private val sliceColors = listOf(
        Color.parseColor("#FFA726"), // Orange
        Color.parseColor("#66BB6A"), // Green
        Color.parseColor("#42A5F5"), // Blue
        Color.parseColor("#AB47BC"), // Purple
        Color.parseColor("#EF5350"), // Red
        Color.parseColor("#26A69A"), // Teal
        Color.parseColor("#4ba71f"), // Dark Green
        Color.parseColor("#ddc80a"), // Yellow
        Color.parseColor("#f98623"), // Dark Orange
        Color.parseColor("#d96d83"), // Pink
    )

    // Animation and state variables
    private var highlightAngle = 0f        // Current angle of highlight effect
    private var highlightWidth = 60f       // Width of highlight area in degrees
    private var baseDimAlpha = 0.5f        // Base transparency for non-highlighted slices
    private var revealAnimator: ValueAnimator? = null  // Animation for revealing slices

    // Tracks which slices have been revealed during animation
    private val revealedSlices = mutableSetOf<Int>()

    // Winner animation variables
    private var winnerIndex: Int = -1              // Index of winning item
    private var winnerBounceOffset = 0f            // Bounce effect distance
    private var winnerScaleMultiplier = 1.1f       // Zoom effect scale
    private var winnerAnimator: AnimatorSet? = null // Winner animation controller
    private var isWinnerAnimating = false          // Flag for winner animation state

    // Performance optimization variables
    private var lastInvalidateTime = 0L    // Throttle invalidate calls
    private val preCalculatedCenters = mutableListOf<PointF>() // Pre-calculated slice centers

    /**
     * Updates the items displayed on the wheel and resets the state
     */
    fun updateItems(list: List<T>) {
        items = list
        revealedSlices.clear()  // Reset revealed slices
        preCalculatedCenters.clear() // Clear pre-calculated centers for recalculation
        invalidate()  // Trigger redraw
    }

    /**
     * Calculates appropriate text size based on number of items
     * More items = smaller text to fit properly
     */
    private fun getTextSizeForCount(): Float {
        return when (items.size) {
            1, 2 -> 48f    // Large text for few items
            3, 4 -> 42f
            5, 6 -> 38f
            7, 8 -> 34f
            9, 10 -> 32f
            else -> 28f     // Small text for many items
        }
    }

    /**
     * Ensures wheel is always drawn as a perfect square
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val size = min(w, h)  // Use smaller dimension for square
        setMeasuredDimension(size, size)
    }

    /**
     * Called when view size changes - setup gradients and pre-calculations here
     */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        // OPTIMIZATION: Create gradient once here instead of in onDraw
        gradientPaint.shader = RadialGradient(
            w / 2f, h / 2f, w / 2f,  // Center X, Center Y, Radius
            intArrayOf(
                Color.TRANSPARENT,           // Transparent at center
                Color.parseColor("#44000000"), // Semi-dark at middle
                Color.parseColor("#99000000")  // Dark at edges
            ),
            floatArrayOf(0.6f, 0.85f, 1f),   // Gradient stops
            Shader.TileMode.CLAMP
        )

        preCalculateSliceCenters() // Pre-calculate slice centers for performance
    }

    /**
     * Pre-calculates center points of all slices for performance
     * OPTIMIZATION: Avoids trigonometric calculations in onDraw
     */
    private fun preCalculateSliceCenters() {
        preCalculatedCenters.clear()
        if (items.isEmpty()) return

        val padding = width * 0.04f
        val rect = RectF(padding, padding, width - padding, height - padding)
        val sliceAngle = 360f / items.size
        val centerRadius = rect.width() * 0.25f  // Radius for label positions

        items.forEachIndexed { index, _ ->
            val startAngle = index * sliceAngle
            val centerAngle = startAngle + sliceAngle / 2f
            val angleRad = Math.toRadians(centerAngle.toDouble())

            val x = (rect.centerX() + centerRadius * cos(angleRad)).toFloat()
            val y = (rect.centerY() + centerRadius * sin(angleRad)).toFloat()
            preCalculatedCenters.add(PointF(x, y))
        }
    }

    /**
     * Clean up animations when view is detached to prevent memory leaks
     */
    override fun onDetachedFromWindow() {
        stopRevealAnimation()
        stopWinnerAnimation()
        super.onDetachedFromWindow()
    }

    /**
     * Performance optimization: Throttle invalidate calls to ~60fps
     */
    private fun smartInvalidate() {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastInvalidateTime > 16) { // ~60 frames per second
            invalidate()
            lastInvalidateTime = currentTime
        }
    }

    /**
     * MAIN DRAWING METHOD - Draws the entire wheel with slices, labels, and effects
     */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (items.isEmpty()) return

        // Calculate wheel dimensions (square with padding)
        val padding = width * 0.04f
        val rect = RectF(padding, padding, width - padding, height - padding)
        val sliceAngle = 360f / items.size  // Angle for each slice
        var startAngle = 0f  // Starting angle for current slice
        val cx = rect.centerX()  // Center X of wheel
        val cy = rect.centerY()  // Center Y of wheel
        val radius = rect.width() / 2f  // Wheel radius
        val baseTextSize = getTextSizeForCount()  // Dynamic text size

        // Recalculate centers if needed (when items change)
        if (preCalculatedCenters.size != items.size) {
            preCalculateSliceCenters()
        }

        // Draw each slice one by one
        items.forEachIndexed { index, item ->
            // Calculate if this slice is currently highlighted
            val centerAngle = startAngle + sliceAngle / 2f
            val diff = angularDistance(centerAngle, highlightAngle)
            val factor = ((highlightWidth - diff) / highlightWidth).coerceIn(0f, 1f)

            // Smooth factor for gradual highlight effect (0 to 1)
            val smoothFactor = if (factor > 0f)
                ((Math.cos((1 - factor) * Math.PI).toFloat() + 1f) / 2f)
            else 0f

            // Mark slice as revealed if significantly highlighted
            if (smoothFactor > 0.3f) revealedSlices.add(index)

            val isWinner = index == winnerIndex  // Check if this is the winning slice

            // Calculate slice transparency based on state
            val sliceAlpha = when {
                isWinnerAnimating && isWinner -> 255  // Winner: fully opaque
                isWinnerAnimating && !isWinner -> (baseDimAlpha * 200).toInt() // Others: dimmed
                revealedSlices.contains(index) -> 255  // Revealed: fully opaque
                else -> {  // Normal state: base transparency + highlight effect
                    val baseAlpha = (baseDimAlpha * 255).toInt()
                    (baseAlpha + smoothFactor * (255 - baseAlpha)).toInt()
                }
            }

            slicePaint.alpha = sliceAlpha
            canvas.save()  // Save canvas state for transformations

            // APPLY WINNER ANIMATION EFFECTS if this is the winning slice
            if (isWinner && isWinnerAnimating) {
                val center = preCalculatedCenters[index]  // OPTIMIZATION: Use pre-calculated center
                val limitedBounce = winnerBounceOffset.coerceIn(-5f, 10f)  // Limit bounce range
                val sliceCenterAngle = Math.toRadians(centerAngle.toDouble())

                // Calculate bounce direction (towards/away from center)
                val bounceX = (limitedBounce * cos(sliceCenterAngle)).toFloat()
                val bounceY = (limitedBounce * sin(sliceCenterAngle)).toFloat()

                // Apply transformations: translate (bounce) + scale (zoom)
                canvas.translate(center.x + bounceX, center.y + bounceY)
                canvas.scale(winnerScaleMultiplier, winnerScaleMultiplier)
                canvas.translate(-(center.x + bounceX), -(center.y + bounceY))
            }

            // DRAW THE SLICE with assigned color
            slicePaint.color = sliceColors[index % sliceColors.size]
            canvas.drawArc(rect, startAngle, sliceAngle, true, slicePaint)

            // APPLY 3D GRADIENT OVERLAY for curved effect
            // OPTIMIZATION: gradientPaint is pre-created in onSizeChanged
            canvas.drawArc(rect, startAngle, sliceAngle, true, gradientPaint)

            // DARKEN NON-WINNER SLICES during winner animation
            if (isWinnerAnimating && !isWinner) {
                darkOverlayPaint.alpha = 160
                canvas.drawArc(rect, startAngle, sliceAngle, true, darkOverlayPaint)
            }

            // CALCULATE TEXT APPEARANCE based on slice state
            val labelAlpha = when {
                isWinnerAnimating && isWinner -> 255      // Winner text: fully visible
                isWinnerAnimating && !isWinner -> 100     // Others: dimmed
                revealedSlices.contains(index) -> 255     // Revealed: fully visible
                else -> (128 + smoothFactor * 127).toInt() // Normal: base + highlight
            }

            textPaint.alpha = labelAlpha.coerceIn(0, 255)

            // Enhance winner text: larger and bold
            textPaint.textSize = if (isWinner && isWinnerAnimating)
                baseTextSize * 1.3f else baseTextSize
            textPaint.typeface = if (isWinner && isWinnerAnimating)
                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            else Typeface.DEFAULT

            // Prepare and draw label text (truncate if too long)
            val label = if (item.displayName.length > 14)
                item.displayName.substring(0, 14) + "…" else item.displayName
            drawLabelOnSlice(canvas, rect, startAngle, sliceAngle, label)

            canvas.restore()  // Restore canvas state

            // DRAW BORDER LINE between slices
            val angleRad = Math.toRadians(startAngle.toDouble())
            val shortenedRadius = radius * 0.97f  // Slightly inside edge
            val xEnd = (cx + shortenedRadius * cos(angleRad)).toFloat()
            val yEnd = (cy + shortenedRadius * sin(angleRad)).toFloat()
            canvas.drawLine(cx, cy, xEnd, yEnd, borderPaint)

            startAngle += sliceAngle  // Move to next slice
        }
    }

    /**
     * Calculates shortest angular distance between two angles (0-180 degrees)
     */
    private fun angularDistance(a: Float, b: Float): Float {
        var diff = (a - b) % 360f
        if (diff < -180f) diff += 360f
        if (diff > 180f) diff -= 360f
        return abs(diff)
    }

    /**
     * Starts reveal animation - highlight moves around wheel revealing slices
     */
    fun startRevealAnimation(durationMs: Long = 3000L, oneShot: Boolean = true) {
        revealAnimator?.cancel()  // Stop any existing animation
        revealedSlices.clear()    // Reset revealed slices
        isWinnerAnimating = false // Ensure winner animation is off

        revealAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()  // Constant speed
            repeatCount = if (oneShot) 0 else ValueAnimator.INFINITE

            addUpdateListener {
                highlightAngle = it.animatedValue as Float
                smartInvalidate()  // OPTIMIZATION: Throttled redraw
            }
            start()
        }
    }

    /**
     * Stops the reveal animation
     */
    fun stopRevealAnimation() {
        revealAnimator?.cancel()
        revealAnimator = null
    }

    /**
     * Animates the winning slice with bounce and zoom effects
     */
    fun animateWinner(winner: T, onAnimationEnd: (() -> Unit)? = null) {
        val index = items.indexOf(winner)
        if (index == -1) return

        winnerIndex = index
        isWinnerAnimating = true
        winnerAnimator?.cancel()  // Stop any existing winner animation

        // STAGE 1: Bounce up and zoom in (exciting)
        val lift = ValueAnimator.ofFloat(0f, 8f).apply {
            duration = 700L
            interpolator = OvershootInterpolator(2.5f)  // Bounce effect
            addUpdateListener {
                winnerBounceOffset = it.animatedValue as Float
                smartInvalidate()
            }
        }

        val zoom = ValueAnimator.ofFloat(1f, 1.08f).apply {
            duration = 700L
            interpolator = OvershootInterpolator(2.5f)
            addUpdateListener {
                winnerScaleMultiplier = it.animatedValue as Float
                smartInvalidate()
            }
        }

        // STAGE 2: Settle down (calm)
        val settle = ValueAnimator.ofFloat(8f, 0f).apply {
            duration = 600L
            interpolator = DecelerateInterpolator(1.5f)  // Smooth slowdown
            addUpdateListener {
                winnerBounceOffset = it.animatedValue as Float
                smartInvalidate()
            }
        }

        val zoomBack = ValueAnimator.ofFloat(1.08f, 1.03f).apply {
            duration = 600L
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener {
                winnerScaleMultiplier = it.animatedValue as Float
                smartInvalidate()
            }
        }

        baseDimAlpha = 0.7f  // Dim non-winner slices during animation

        // Play animations in sequence: first bounce/zoom, then settle
        winnerAnimator = AnimatorSet().apply {
            playSequentially(
                AnimatorSet().apply { playTogether(lift, zoom) },    // Stage 1
                AnimatorSet().apply { playTogether(settle, zoomBack) } // Stage 2
            )

            addListener(onEnd = {
                // Reset animation values
                winnerBounceOffset = 0f
                winnerScaleMultiplier = 1f
                isWinnerAnimating = false
                smartInvalidate()
                onAnimationEnd?.invoke()  // Call completion callback
            })
            start()
        }
    }

    /**
     * Stops winner animation and resets state
     */
    fun stopWinnerAnimation() {
        winnerAnimator?.cancel()
        winnerAnimator = null
        winnerIndex = -1
        winnerBounceOffset = 0f
        winnerScaleMultiplier = 1f
        isWinnerAnimating = false
        smartInvalidate()
    }

    /**
     * Sets the winner index without animation
     */
    fun setWinnerIndex(item: T) {
        winnerIndex = items.indexOf(item)
    }

    /**
     * Draws text label on a slice at the correct position and angle
     */
    private fun drawLabelOnSlice(canvas: Canvas, rect: RectF, start: Float, sweep: Float, label: String) {
        val angle = Math.toRadians((start + sweep / 2).toDouble())  // Center of slice
        val cx = rect.centerX()
        val cy = rect.centerY()
        val r = rect.width() * 0.32f  // Distance from center for labels

        // Calculate text position
        val x = (cx + r * cos(angle)).toFloat()
        val y = (cy + r * sin(angle)).toFloat() + (textPaint.textSize / 3)  // Vertical offset

        canvas.drawText(label, x, y, textPaint)
    }

    /**
     * Calculates winner based on bottle rotation angle
     * Uses pointer at 270° position (top) + initial offset + rotation
     */
    fun getWinnerFromBottleRotation(bottleRotationDeg: Float, bottleInitialOffsetDeg: Float = 0f): T? {
        if (items.isEmpty()) return null

        val n = items.size
        val sliceAngle = 360f / n

        // Normalize rotation to 0-360 degrees
        val R = ((bottleRotationDeg % 360f) + 360f) % 360f

        // Calculate final pointer angle (starting at top + offset + rotation)
        val initialPointerAngle = 270f + bottleInitialOffsetDeg
        val pointerAngle = ((initialPointerAngle + R) % 360f + 360f) % 360f

        // Determine which slice the pointer is pointing to
        val index = kotlin.math.floor(pointerAngle / sliceAngle).toInt() % n

        Log.d("WheelDebug", "Rotation=$R PointerAngle=$pointerAngle SliceAngle=$sliceAngle WinnerIndex=$index")

        return items[index]
    }
}














//class WheelView<T : WheelItem> @JvmOverloads constructor(
//    context: Context, attrs: AttributeSet? = null
//) : View(context, attrs) {
//
//    var items: List<T> = emptyList()
//
//    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.WHITE
//        style = Paint.Style.STROKE
//        strokeWidth = 4f
//    }
//
//    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.BLACK
//        style = Paint.Style.FILL
//    }
//
////    private val burstParticles = mutableListOf<Particle>()
////    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
////        style = Paint.Style.FILL
////        color = Color.WHITE
////    }
////    private var particleProgress = 0f
////
////    private data class Particle(
////        val startX: Float, val startY: Float,
////        val endX: Float, val endY: Float,
////        val size: Float, val alpha: Int,
////        val progress: Float = 0f
////    )
//
//    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
//    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.WHITE
//        textSize = 36f
//        textAlign = Paint.Align.CENTER
//    }
////
////    private val highlightOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
////        color = Color.WHITE
////        style = Paint.Style.FILL
////    }
//
//    private val sliceColors = listOf(
//        Color.parseColor("#FFA726"),
//        Color.parseColor("#66BB6A"),
//        Color.parseColor("#42A5F5"),
//        Color.parseColor("#AB47BC"),
//        Color.parseColor("#EF5350"),
//        Color.parseColor("#26A69A"),
//        Color.parseColor("#4ba71f"),
//        Color.parseColor("#ddc80a"),
//        Color.parseColor("#f98623"),
//        Color.parseColor("#d96d83"),
//    )
//
//    private var highlightAngle = 0f
//    private var highlightWidth = 60f
//    private var baseDimAlpha = 0.5f
//    private var revealAnimator: ValueAnimator? = null
//
//    private val revealedSlices = mutableSetOf<Int>()
//
//    private var winnerIndex: Int = -1
//    private var winnerBounceOffset = 0f
//    private var winnerScaleMultiplier = 1.1f
//    private var winnerAnimator: AnimatorSet? = null
//    private var isWinnerAnimating = false
//
//    private var winnerRevealAnimator: ValueAnimator? = null
//
//    // ---------- GENERIC UPDATE ----------
//    fun updateItems(list: List<T>) {
//        items = list
//        revealedSlices.clear()
//        invalidate()
//    }
//
//    private fun getTextSizeForCount(): Float {
//        return when (items.size) {
//            1, 2 -> 48f
//            3, 4 -> 42f
//            5, 6 -> 38f
//            7, 8 -> 34f
//            9, 10 -> 32f
//            else -> 28f
//        }
//    }
//
//    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
//        val w = MeasureSpec.getSize(widthMeasureSpec)
//        val h = MeasureSpec.getSize(heightMeasureSpec)
//        val size = min(w, h)
//        setMeasuredDimension(size, size)
//    }
//
//    override fun onDetachedFromWindow() {
//        stopRevealAnimation()
//        stopWinnerAnimation()
//        winnerRevealAnimator?.cancel()
//        super.onDetachedFromWindow()
//    }
//
////    private fun createMinimalParticles(cx: Float, cy: Float) {
////        burstParticles.clear()
////        val particleCount = 20
////
////        repeat(particleCount) {
////            val angle = Random.nextFloat() * 360f
////            val distance = width * 0.35f
////            val rad = Math.toRadians(angle.toDouble())
////            val endX = (cx + distance * cos(rad)).toFloat()
////            val endY = (cy + distance * sin(rad)).toFloat()
////
////            burstParticles.add(
////                Particle(cx, cy, endX, endY,
////                    size = 3f + Random.nextFloat() * 6f,
////                    alpha = (100 + Random.nextInt(155)).toInt()
////                )
////            )
////        }
////    }
//
////    private fun drawParticleBurst(canvas: Canvas, progress: Float) {
////        particleProgress = progress
////        burstParticles.forEach { particle ->
////            val p = progress.coerceIn(0f, 1f)
////            val x = particle.startX + (particle.endX - particle.startX) * p
////            val y = particle.startY + (particle.endY - particle.startY) * p
////            particlePaint.alpha = (particle.alpha * (1f - p)).toInt()
////            canvas.drawCircle(x, y, particle.size * (1f + p * 0.5f), particlePaint)
////        }
////    }
//
//    override fun onDraw(canvas: Canvas) {
//        super.onDraw(canvas)
//        if (items.isEmpty()) return
//
//        val padding = width * 0.04f
//        val rect = RectF(padding, padding, width - padding, height - padding)
//        val sliceAngle = 360f / items.size
//        var startAngle = 0f
//        val cx = rect.centerX()
//        val cy = rect.centerY()
//        val radius = rect.width() / 2f
//        val baseTextSize = getTextSizeForCount()
//
//        items.forEachIndexed { index, item ->
//            val centerAngle = startAngle + sliceAngle / 2f
//            val diff = angularDistance(centerAngle, highlightAngle)
//            val factor = ((highlightWidth - diff) / highlightWidth).coerceIn(0f, 1f)
//            val smoothFactor = if (factor > 0f)
//                ((Math.cos((1 - factor) * Math.PI).toFloat() + 1f) / 2f)
//            else 0f
//
//            if (smoothFactor > 0.3f) revealedSlices.add(index)
//            val isWinner = index == winnerIndex
//
//            val sliceAlpha = when {
//                isWinnerAnimating && isWinner -> 255
//                isWinnerAnimating && !isWinner -> (baseDimAlpha * 200).toInt()
//                revealedSlices.contains(index) -> 255
//                else -> {
//                    val baseAlpha = (baseDimAlpha * 255).toInt()
//                    (baseAlpha + smoothFactor * (255 - baseAlpha)).toInt()
//                }
//            }
//
//            slicePaint.alpha = sliceAlpha
//            canvas.save()
//
//            if (isWinner && isWinnerAnimating) {
//                val sliceCenterAngle = Math.toRadians((startAngle + sliceAngle / 2f).toDouble())
//                val sliceRadius = rect.width() * 0.25f
//                val sliceCenterX = (cx + sliceRadius * cos(sliceCenterAngle)).toFloat()
//                val sliceCenterY = (cy + sliceRadius * sin(sliceCenterAngle)).toFloat()
//                val limitedBounce = winnerBounceOffset.coerceIn(-5f, 10f)
//                val bounceX = (limitedBounce * cos(sliceCenterAngle)).toFloat()
//                val bounceY = (limitedBounce * sin(sliceCenterAngle)).toFloat()
//                canvas.translate(sliceCenterX + bounceX, sliceCenterY + bounceY)
//                canvas.scale(winnerScaleMultiplier, winnerScaleMultiplier)
//                canvas.translate(-(sliceCenterX + bounceX), -(sliceCenterY + bounceY))
//            }
//
//            slicePaint.color = sliceColors[index % sliceColors.size]
//            canvas.drawArc(rect, startAngle, sliceAngle, true, slicePaint)
//
//            val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//                style = Paint.Style.FILL
//                shader = RadialGradient(
//                    rect.centerX(), rect.centerY(), rect.width() / 2f,
//                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#22000000"), Color.parseColor("#66000000")),
//                    floatArrayOf(0.6f, 0.85f, 1f), Shader.TileMode.CLAMP
//                )
//            }
//            canvas.drawArc(rect, startAngle, sliceAngle, true, gradientPaint)
//
//            if (isWinnerAnimating && !isWinner) {
//                darkOverlayPaint.alpha = 160
//                canvas.drawArc(rect, startAngle, sliceAngle, true, darkOverlayPaint)
//            }
//
//            val labelAlpha = when {
//                isWinnerAnimating && isWinner -> 255
//                isWinnerAnimating && !isWinner -> 100
//                revealedSlices.contains(index) -> 255
//                else -> (128 + smoothFactor * 127).toInt()
//            }
//            textPaint.alpha = labelAlpha.coerceIn(0, 255)
//            textPaint.textSize = if (isWinner && isWinnerAnimating) baseTextSize * 1.3f else baseTextSize
//            textPaint.typeface = if (isWinner && isWinnerAnimating)
//                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
//            else Typeface.DEFAULT
//
//            val label = if (item.displayName.length > 14) item.displayName.substring(0, 14) + "…" else item.displayName
//            drawLabelOnSlice(canvas, rect, startAngle, sliceAngle, label)
//            canvas.restore()
//
//            val angleRad = Math.toRadians(startAngle.toDouble())
//            val shortenedRadius = radius * 0.97f
//            val xEnd = (cx + shortenedRadius * cos(angleRad)).toFloat()
//            val yEnd = (cy + shortenedRadius * sin(angleRad)).toFloat()
//            canvas.drawLine(cx, cy, xEnd, yEnd, borderPaint)
//
//            startAngle += sliceAngle
//        }
//
////        if (burstParticles.isNotEmpty()) drawParticleBurst(canvas, particleProgress)
//    }
//
//    private fun angularDistance(a: Float, b: Float): Float {
//        val diff = ((a - b + 540) % 360) - 180
//        return abs(diff)
//    }
//
//    // --- Animations (unchanged logic, just replaced Player with T) ---
//    fun startRevealAnimation(durationMs: Long = 3000L, oneShot: Boolean = true) {
//        revealAnimator?.cancel()
//        revealedSlices.clear()
//        isWinnerAnimating = false
//
//        revealAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
//            duration = durationMs
//            interpolator = LinearInterpolator()
//            repeatCount = if (oneShot) 0 else ValueAnimator.INFINITE
//            addUpdateListener {
//                highlightAngle = it.animatedValue as Float
//                invalidate()
//            }
//            start()
//        }
//    }
//
//    fun stopRevealAnimation() {
//        revealAnimator?.cancel()
//        revealAnimator = null
//    }
//
//    fun animateWinner(winner: T, onAnimationEnd: (() -> Unit)? = null) {
//        val index = items.indexOf(winner)
//        if (index == -1) return
//        winnerIndex = index
//        isWinnerAnimating = true
//        winnerAnimator?.cancel()
//
//        val lift = ValueAnimator.ofFloat(0f, 8f).apply {
//            duration = 700L
//            interpolator = OvershootInterpolator(2.5f)
//            addUpdateListener {
//                winnerBounceOffset = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        val zoom = ValueAnimator.ofFloat(1f, 1.08f).apply {
//            duration = 700L
//            interpolator = OvershootInterpolator(2.5f)
//            addUpdateListener {
//                winnerScaleMultiplier = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        val settle = ValueAnimator.ofFloat(8f, 0f).apply {
//            duration = 600L
//            interpolator = DecelerateInterpolator(1.5f)
//            addUpdateListener {
//                winnerBounceOffset = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        val zoomBack = ValueAnimator.ofFloat(1.08f, 1.03f).apply {
//            duration = 600L
//            interpolator = DecelerateInterpolator(1.5f)
//            addUpdateListener {
//                winnerScaleMultiplier = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
////        val glow = ValueAnimator.ofInt(0, 220, 0).apply {
////            duration = 1500L
////            repeatCount = 2
////            interpolator = LinearInterpolator()
////            addUpdateListener {
////                val alpha = it.animatedValue as Int
////                highlightOverlayPaint.color = Color.argb(alpha, 255, 255, 255)
////                invalidate()
////            }
////        }
//
//        baseDimAlpha = 0.7f
//        winnerAnimator = AnimatorSet().apply {
//            playSequentially(
////                AnimatorSet().apply { playTogether(lift, zoom, glow) },
//                AnimatorSet().apply { playTogether(lift, zoom) },
//                AnimatorSet().apply { playTogether(settle, zoomBack) }
//            )
//            addListener(onEnd = {
//                winnerBounceOffset = 0f
//                winnerScaleMultiplier = 1f
//                isWinnerAnimating = false
////                highlightOverlayPaint.color = Color.WHITE
//                invalidate()
//                onAnimationEnd?.invoke() // here add the invoke
//            })
//            start()
//        }
//    }
//
//    fun stopWinnerAnimation() {
//        winnerAnimator?.cancel()
//        winnerAnimator = null
//        winnerIndex = -1
//        winnerBounceOffset = 0f
//        winnerScaleMultiplier = 1f
//        isWinnerAnimating = false
////        burstParticles.clear()
////        particleProgress = 0f
////        highlightOverlayPaint.color = Color.WHITE
//        invalidate()
//    }
//
//    fun setWinnerIndex(item: T) {
//        winnerIndex = items.indexOf(item)
//    }
//
//
//    private fun drawLabelOnSlice(canvas: Canvas, rect: RectF, start: Float, sweep: Float, label: String) {
//        val angle = Math.toRadians((start + sweep / 2).toDouble())
//        val cx = rect.centerX()
//        val cy = rect.centerY()
//        val r = rect.width() * 0.32f
//        val x = (cx + r * cos(angle)).toFloat()
//        val y = (cy + r * sin(angle)).toFloat() + (textPaint.textSize / 3)
//        canvas.drawText(label, x, y, textPaint)
//    }
//
//    fun getWinnerFromBottleRotation(bottleRotationDeg: Float, bottleInitialOffsetDeg: Float = 0f): T? {
//        if (items.isEmpty()) return null
//        val n = items.size
//        val sliceAngle = 360f / n
//        val R = ((bottleRotationDeg % 360f) + 360f) % 360f
//        val initialPointerAngle = 270f + bottleInitialOffsetDeg
//        val pointerAngle = ((initialPointerAngle + R) % 360f + 360f) % 360f
//        val index = kotlin.math.floor(pointerAngle / sliceAngle).toInt() % n
//        Log.d("WheelDebug", "R=$R pointerAngle=$pointerAngle sliceAngle=$sliceAngle index=$index")
//        return items[index]
//    }
//}
//






////package com.truthdare.spinthebottle.ui
//
//import android.animation.AnimatorSet
//import android.animation.ValueAnimator
//import android.content.Context
//import android.graphics.*
//import android.util.AttributeSet
//import android.util.Log
//import android.view.View
//import android.view.animation.DecelerateInterpolator
//import android.view.animation.LinearInterpolator
//import android.view.animation.OvershootInterpolator
//import androidx.core.animation.addListener
//import com.truthdare.spinthebottle.data.model.Player
//import com.truthdare.spinthebottle.data.model.VictimPlayer
//import kotlin.math.abs
//import kotlin.math.cos




//import kotlin.math.min
//import kotlin.math.sin
//import kotlin.random.Random
//
//class WheelView @JvmOverloads constructor(
//    context: Context, attrs: AttributeSet? = null
//) : View(context, attrs) {
//
//    var players: List<Player> = emptyList()
//    var victims : List<VictimPlayer> = emptyList()
//
//    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.WHITE
//        style = Paint.Style.STROKE
//        strokeWidth = 4f
//    }
//
//    // Dark overlay for non-winner slices
//    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.BLACK
//        style = Paint.Style.FILL
//    }
//
//    // Particle effects
//    private val burstParticles = mutableListOf<Particle>()
//    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        style = Paint.Style.FILL
//        color = Color.WHITE
//    }
//    private var particleProgress = 0f
//
//    private data class Particle(
//        val startX: Float, val startY: Float,
//        val endX: Float, val endY: Float,
//        val size: Float, val alpha: Int,
//        val progress: Float = 0f
//    )
//
//    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
//    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.WHITE
//        textSize = 36f
//        textAlign = Paint.Align.CENTER
//    }
//
//    private val highlightOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//        color = Color.WHITE
//        style = Paint.Style.FILL
//    }
//
//    private val sliceColors = listOf(
//        Color.parseColor("#FFA726"),
//        Color.parseColor("#66BB6A"),
//        Color.parseColor("#42A5F5"),
//        Color.parseColor("#AB47BC"),
//        Color.parseColor("#EF5350"),
//        Color.parseColor("#26A69A"),
//        Color.parseColor("#4ba71f"),
//        Color.parseColor("#ddc80a"),
//        Color.parseColor("#f98623"),
//        Color.parseColor("#d96d83"),
//    )
//
//    private var highlightAngle = 0f
//    private var highlightWidth = 60f
//    private var baseDimAlpha = 0.5f
//    private var revealAnimator: ValueAnimator? = null
//
//    private val revealedSlices = mutableSetOf<Int>()
//
//    private var winnerIndex: Int = -1
//    private var winnerBounceOffset = 0f
//    private var winnerScaleMultiplier = 1.1f
//    private var winnerAnimator: AnimatorSet? = null
//    private var isWinnerAnimating = false
//
//    private var winnerRevealAnimator: ValueAnimator? = null
//
//    fun updatePlayers(list: List<Player>) {
//        players = list
//        revealedSlices.clear()
//        invalidate()
//    }
//    private fun getTextSizeForPlayerCount(): Float {
//        return when (players.size) {
//            1, 2 -> 48f
//            3, 4 -> 42f
//            5, 6 -> 38f
//            7, 8 -> 34f
//            9, 10 -> 32f
//            else -> 28f
//        }
//    }
//
//    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
//        val w = MeasureSpec.getSize(widthMeasureSpec)
//        val h = MeasureSpec.getSize(heightMeasureSpec)
//        val size = min(w, h)
//        setMeasuredDimension(size, size)
//    }
//
//    override fun onDetachedFromWindow() {
//        stopRevealAnimation()
//        stopWinnerAnimation()
//        winnerRevealAnimator?.cancel()
//        super.onDetachedFromWindow()
//    }
//
//    private fun createMinimalParticles(cx: Float, cy: Float) {
//        burstParticles.clear()
//        val particleCount = 20
//
//        repeat(particleCount) {
//            val angle = Random.nextFloat() * 360f
//            val distance = width * 0.35f
//
//            val rad = Math.toRadians(angle.toDouble())
//            val startX = cx
//            val startY = cy
//            val endX = (cx + distance * cos(rad)).toFloat()
//            val endY = (cy + distance * sin(rad)).toFloat()
//
//            burstParticles.add(Particle(
//                startX, startY, endX, endY,
//                size = 3f + Random.nextFloat() * 6f,
//                alpha = (100 + Random.nextInt(155)).toInt(),
//                progress = 0f
//            ))
//        }
//    }
//
//    private fun drawParticleBurst(canvas: Canvas, progress: Float) {
//        particleProgress = progress
//
//        burstParticles.forEach { particle ->
//            val currentProgress = progress.coerceIn(0f, 1f)
//            val x = particle.startX + (particle.endX - particle.startX) * currentProgress
//            val y = particle.startY + (particle.endY - particle.startY) * currentProgress
//            val currentAlpha = (particle.alpha * (1f - currentProgress)).toInt()
//
//            particlePaint.alpha = currentAlpha
//            canvas.drawCircle(x, y, particle.size * (1f + currentProgress * 0.5f), particlePaint)
//        }
//    }
//
//    override fun onDraw(canvas: Canvas) {
//        super.onDraw(canvas)
//        if (players.isEmpty()) return
//
//        val padding = width * 0.04f
//        val rect = RectF(padding, padding, width - padding, height - padding)
//
//        val sliceAngle = 360f / players.size
//        var startAngle = 0f
//        val cx = rect.centerX()
//        val cy = rect.centerY()
//        val radius = rect.width() / 2f
//
//        // Base text size based on player count
//        val baseTextSize = getTextSizeForPlayerCount()
//
//        players.forEachIndexed { index, player ->
//            val centerAngle = startAngle + sliceAngle / 2f
//            val diff = angularDistance(centerAngle, highlightAngle)
//
//            val factor = ((highlightWidth - diff) / highlightWidth).coerceIn(0f, 1f)
//            val smoothFactor = if (factor > 0f) {
//                (Math.cos((1 - factor) * Math.PI).toFloat() + 1f) / 2f
//            } else 0f
//
//            if (smoothFactor > 0.3f) {
//                revealedSlices.add(index)
//            }
//
//            val isWinner = index == winnerIndex
//
//            // Slice alpha logic
//            val sliceAlpha = when {
//                isWinnerAnimating && isWinner -> 255
//                isWinnerAnimating && !isWinner -> (baseDimAlpha * 200).toInt()
//                revealedSlices.contains(index) -> 255
//                else -> {
//                    val baseAlpha = (baseDimAlpha * 255).toInt()
//                    (baseAlpha + smoothFactor * (255 - baseAlpha)).toInt()
//                }
//            }
//
//            slicePaint.alpha = sliceAlpha
//            canvas.save()
//
//            // Winner zoom and bounce effect - FIXED to stay inside circle
//            if (isWinner && isWinnerAnimating) {
//                val sliceCenterAngle = Math.toRadians((startAngle + sliceAngle / 2f).toDouble())
//
//                // Calculate the center point of THIS slice
//                val sliceRadius = rect.width() * 0.25f  // Point inside the slice
//                val sliceCenterX = (cx + sliceRadius * cos(sliceCenterAngle)).toFloat()
//                val sliceCenterY = (cy + sliceRadius * sin(sliceCenterAngle)).toFloat()
//
//                // Bounce offset (minimal, inward direction)
//                val limitedBounce = winnerBounceOffset.coerceIn(-5f, 10f)
//                val bounceX = (limitedBounce * cos(sliceCenterAngle)).toFloat()
//                val bounceY = (limitedBounce * sin(sliceCenterAngle)).toFloat()
//
//                // Scale/Zoom effect - pivot at slice center, not wheel center
//                canvas.translate(sliceCenterX + bounceX, sliceCenterY + bounceY)
//                canvas.scale(winnerScaleMultiplier, winnerScaleMultiplier)
//                canvas.translate(-(sliceCenterX + bounceX), -(sliceCenterY + bounceY))
//            }
//
//            // Draw slice
//            slicePaint.color = sliceColors[index % sliceColors.size]
//            canvas.drawArc(rect, startAngle, sliceAngle, true, slicePaint)
//
//            // ===== CURVED EDGE GRADIENT OVERLAY (bent slice illusion) =====
//            val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//                style = Paint.Style.FILL
//                shader = RadialGradient(
//                    rect.centerX(),  // center of the wheel
//                    rect.centerY(),
//                    rect.width() / 2f,
//                    intArrayOf(
//                        Color.TRANSPARENT,           // inner area (no effect)
//                        Color.parseColor("#22000000"), // soft dark ring
//                        Color.parseColor("#66000000")  // darkest edge (outer bend)
//                    ),
//                    floatArrayOf(0.6f, 0.85f, 1f),    // where gradient starts & ends
//                    Shader.TileMode.CLAMP
//                )
//            }
//
//             // Draw the gradient overlay — makes edges look "bent"
//            canvas.drawArc(rect, startAngle, sliceAngle, true, gradientPaint)
//
//            // ===== DARK SHADOW OVERLAY ON NON-WINNER SLICES =====
//            if (isWinnerAnimating && !isWinner) {
//                darkOverlayPaint.alpha = 160  // Adjust darkness (0-255)
//                canvas.drawArc(rect, startAngle, sliceAngle, true, darkOverlayPaint)
//            }
//
//            // Reveal highlight effect
//            if (smoothFactor > 0f && !revealedSlices.contains(index)) {
//                val centerAlpha = (smoothFactor * 220).toInt()
//                highlightOverlayPaint.alpha = centerAlpha
//                canvas.drawArc(rect, startAngle, sliceAngle, true, highlightOverlayPaint)
//
//                if (smoothFactor < 0.5f) {
//                    val edgeDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//                        color = Color.BLACK
//                        alpha = ((0.5f - smoothFactor) * 100).toInt()
//                        style = Paint.Style.FILL
//                    }
//                    canvas.drawArc(rect, startAngle, sliceAngle, true, edgeDarkPaint)
//                }
//            }
//
//            // ===== TEXT STYLING =====
//            val labelAlpha = when {
//                isWinnerAnimating && isWinner -> 255
//                isWinnerAnimating && !isWinner -> 100  // Dimmer text for non-winners
//                revealedSlices.contains(index) -> 255
//                else -> (128 + smoothFactor * 127).toInt()
//            }
//            textPaint.alpha = labelAlpha.coerceIn(0, 255)
//
//            // Winner text: BOLD + LARGER
//            if (isWinner && isWinnerAnimating) {
//                textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
//                textPaint.textSize = baseTextSize * 1.3f  // 30% larger
//            } else {
//                textPaint.typeface = Typeface.DEFAULT
//                textPaint.textSize = baseTextSize
//            }
//
//            val label = if (player.name.length > 14) player.name.substring(0, 14) + "…" else player.name
//            drawLabelOnSlice(canvas, rect, startAngle, sliceAngle, label)
//
//            canvas.restore()
//
//            // Draw borders
//            // ===== Draw borders between slices =====
//            val angleRad = Math.toRadians(startAngle.toDouble())
//            val shortenedRadius = radius * 0.97f
//            val xEnd = (cx + shortenedRadius * cos(angleRad)).toFloat()
//            val yEnd = (cy + shortenedRadius * sin(angleRad)).toFloat()
//
//            if (isWinnerAnimating && !isWinner) {
//                // 1️⃣ Draw white border (original)
//                canvas.drawLine(cx, cy, xEnd, yEnd, borderPaint)
//
//                // 2️⃣ Add black shadow exactly on top of it (soft dark glow)
//                val borderShadowPaint = Paint(borderPaint).apply {
//                    color = Color.BLACK
//                    alpha = 180   // shadow opacity (0–255)
//                    strokeWidth = borderPaint.strokeWidth * 1.5f
//                    maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
//                }
//                canvas.drawLine(cx, cy, xEnd, yEnd, borderShadowPaint)
//            } else {
//                // Normal clean border
//                canvas.drawLine(cx, cy, xEnd, yEnd, borderPaint)
//            }
//
//            startAngle += sliceAngle
//        }
//
//        // Last border line
//        val lastAngleRad = Math.toRadians(360.0)
//        val shortenedRadius = radius * 0.97f
//        val xE = (cx + shortenedRadius * cos(lastAngleRad)).toFloat()
//        val yE = (cy + shortenedRadius * sin(lastAngleRad)).toFloat()
//        canvas.drawLine(cx, cy, xE, yE, borderPaint)
//
//        // Draw particles on top
//        if (burstParticles.isNotEmpty()) {
//            drawParticleBurst(canvas, particleProgress)
//        }
//    }
//
//    private fun angularDistance(a: Float, b: Float): Float {
//        val diff = ((a - b + 540) % 360) - 180
//        return abs(diff)
//    }
//
//    fun startRevealAnimation(durationMs: Long = 3000L, oneShot: Boolean = true) {
//        revealAnimator?.cancel()
//        revealedSlices.clear()
//        isWinnerAnimating = false
//
//        revealAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
//            setDuration(durationMs)
//            interpolator = LinearInterpolator()
//            repeatCount = if (oneShot) 0 else ValueAnimator.INFINITE
//            addUpdateListener { animation ->
//                highlightAngle = (animation.animatedValue as Float)
//                invalidate()
//            }
//            start()
//        }
//    }
//
//    fun stopRevealAnimation() {
//        revealAnimator?.cancel()
//        revealAnimator = null
//    }
//
//    fun startWinnerOverlayReveal() {
//        if (players.isEmpty() || winnerIndex == -1) return
//
//        val n = players.size
//        val sliceAngle = 360f / n
//        val stopAngle = ((winnerIndex * sliceAngle + sliceAngle / 2f) + 270f) % 360f
//
//        winnerRevealAnimator?.cancel()
//        revealedSlices.clear()
//        isWinnerAnimating = false
//        burstParticles.clear()
//
//        // Stage 1: Fast reveal
//        val stage1 = ValueAnimator.ofFloat(0f, stopAngle - 45f).apply {
//            setDuration(800L)
//            interpolator = LinearInterpolator()
//            addUpdateListener { anim ->
//                highlightAngle = anim.animatedValue as Float
//                val pulse = (sin(anim.animatedFraction * Math.PI * 8) * 80 + 100).toFloat()
//                highlightOverlayPaint.alpha = pulse.toInt()
//                invalidate()
//            }
//        }
//
//        // Stage 2: Slow approach
//        val stage2 = ValueAnimator.ofFloat(stopAngle - 45f, stopAngle).apply {
//            setDuration(1000L)
//            interpolator = DecelerateInterpolator(2f)
//            addUpdateListener { anim ->
//                highlightAngle = anim.animatedValue as Float
//                val intensity = (anim.animatedFraction * 200).toInt()
//                highlightOverlayPaint.alpha = 100 + intensity
//                invalidate()
//            }
//        }
//
//        // Stage 3: Final flash and particles
//        stage2.addListener(onEnd = {
//            val flash = ValueAnimator.ofInt(255, 0).apply {
//                setDuration(400L)
//                addUpdateListener { flashAnim ->
//                    val alpha = flashAnim.animatedValue as Int
//                    highlightOverlayPaint.alpha = alpha
//                    invalidate()
//                }
//            }
//
//            createMinimalParticles(width / 2f, height / 2f)
//            val particleAnim = ValueAnimator.ofFloat(0f, 1f).apply {
//                setDuration(800L)
//                addUpdateListener { anim ->
//                    particleProgress = anim.animatedValue as Float
//                    invalidate()
//                }
//            }
//
//            AnimatorSet().apply {
//                playTogether(flash, particleAnim)
//                start()
//            }
//
//            postDelayed({
//                val winner = players.getOrNull(winnerIndex)
//                if (winner != null) {
//                    animateWinner(winner)
//                }
//            }, 10)
//        })
//
//        AnimatorSet().apply {
//            playSequentially(stage1, stage2)
//            start()
//        }
//    }
//
//    fun animateWinner(winnerPlayer: Player, onAnimationEnd: (() -> Unit)? = null) {
//        val index = players.indexOf(winnerPlayer)
//        if (index == -1) return
//
//        winnerIndex = index
//        isWinnerAnimating = true
//        winnerAnimator?.cancel()
//
//        // Lift + Zoom animation - REDUCED values to stay inside
//        val liftAnimator = ValueAnimator.ofFloat(0f, 8f).apply {
//            setDuration(700L)
//            interpolator = OvershootInterpolator(2.5f)
//            addUpdateListener {
//                winnerBounceOffset = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        val zoomAnimator = ValueAnimator.ofFloat(1f, 1.08f).apply {
//            setDuration(700L)
//            interpolator = OvershootInterpolator(2.5f)
//            addUpdateListener {
//                winnerScaleMultiplier = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        // Settle back
//        val settleAnimator = ValueAnimator.ofFloat(8f, 0f).apply {
//            setDuration(600L)
//            interpolator = DecelerateInterpolator(1.5f)
//            addUpdateListener {
//                winnerBounceOffset = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        val zoomBackAnimator = ValueAnimator.ofFloat(1.08f, 1.03f).apply {
//            setDuration(600L)
//            interpolator = DecelerateInterpolator(1.5f)
//            addUpdateListener {
//                winnerScaleMultiplier = it.animatedValue as Float
//                invalidate()
//            }
//        }
//
//        // Glow pulse
//        val glowAnimator = ValueAnimator.ofInt(0, 220, 0).apply {
//            setDuration(1500L)
//            repeatCount = 2
//            interpolator = LinearInterpolator()
//            addUpdateListener {
//                val alpha = it.animatedValue as Int
//                highlightOverlayPaint.color = Color.argb(alpha, 255, 255, 255)
//                invalidate()
//            }
//        }
//
//        baseDimAlpha = 0.7f
//
//        winnerAnimator = AnimatorSet().apply {
//            playSequentially(
//                AnimatorSet().apply {
//                    playTogether(liftAnimator, zoomAnimator, glowAnimator)
//                },
//                AnimatorSet().apply {
//                    playTogether(settleAnimator, zoomBackAnimator)
//                }
//            )
//
//            addListener(onEnd = {
//                winnerBounceOffset = 0f
//                winnerScaleMultiplier = 1f
//                isWinnerAnimating = false
//                highlightOverlayPaint.color = Color.WHITE
//                invalidate()
//                onAnimationEnd?.invoke()
//            })
//            start()
//        }
//    }
//
//    fun setWinnerIndex(player: Player) {
//        winnerIndex = players.indexOf(player)
//    }
//
//    fun stopWinnerAnimation() {
//        winnerAnimator?.cancel()
//        winnerAnimator = null
//        winnerIndex = -1
//        winnerBounceOffset = 0f
//        winnerScaleMultiplier = 1f
//        isWinnerAnimating = false
//        burstParticles.clear()
//        particleProgress = 0f
//        highlightOverlayPaint.color = Color.WHITE
//        invalidate()
//    }
//
//    private fun drawLabelOnSlice(canvas: Canvas, rect: RectF, start: Float, sweep: Float, label: String) {
//        val angle = Math.toRadians((start + sweep / 2).toDouble())
//        val cx = rect.centerX()
//        val cy = rect.centerY()
//        val r = rect.width() * 0.32f
//        val x = (cx + r * cos(angle)).toFloat()
//        val y = (cy + r * sin(angle)).toFloat() + (textPaint.textSize / 3)
//        canvas.drawText(label, x, y, textPaint)
//    }
//
//
//    fun getWinnerFromBottleRotation(bottleRotationDeg: Float, bottleInitialOffsetDeg: Float = 0f): Player? {
//        if (players.isEmpty()) return null
//        val n = players.size
//        val sliceAngle = 360f / n
//
//        val R = ((bottleRotationDeg % 360f) + 360f) % 360f
//        val initialPointerAngle = 270f + bottleInitialOffsetDeg
//        val pointerAngle = ((initialPointerAngle + R) % 360f + 360f) % 360f
//        val index = kotlin.math.floor(pointerAngle / sliceAngle).toInt() % n
//
//        Log.d("WheelDebug", "R=$R pointerAngle=$pointerAngle sliceAngle=$sliceAngle index=$index")
//
//        return players[index]
//    }
//}
//
//
//
//
//
//
//
//
