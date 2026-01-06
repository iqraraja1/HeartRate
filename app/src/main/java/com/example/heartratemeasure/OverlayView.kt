package com.example.heartratemeasure

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.util.AttributeSet
import android.util.Log
import android.view.View
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.max
import kotlin.math.min

class OverlayView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var results: FaceLandmarkerResult? = null
    private var imageWidth = 1
    private var imageHeight = 1

    private var scaleFactor = 1f
    private var postScaleWidthOffset = 0f
    private var postScaleHeightOffset = 0f

    /**
     * Keep this only for future use / debugging.
     * IMPORTANT: We do NOT mirror in OverlayView because FaceDetectionHelper already mirrors finalBitmap for front camera.
     */
    var isFrontCamera: Boolean = false

    private val pointPaint = Paint().apply {
        color = Color.GREEN
        strokeWidth = 8f
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val linePaint = Paint().apply {
        color = Color.CYAN
        strokeWidth = 4f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val foreheadPaint = Paint().apply {
        color = Color.RED
        strokeWidth = 3f
        isAntiAlias = true
    }

    private val cheekPaint = Paint().apply {
        color = Color.YELLOW
        strokeWidth = 3f
        isAntiAlias = true
    }

    private val FACE_OVAL = listOf(
        10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365, 379, 378, 400,
        377, 152, 148, 176, 149, 150, 136, 172, 58, 132, 93, 234, 127, 162, 21, 54, 103, 67,
        109, 10
    )
    private val LEFT_EYE = listOf(33, 7, 163, 144, 145, 153, 154, 155, 133, 173, 157, 158, 159, 160, 161, 246, 33)
    private val RIGHT_EYE = listOf(362, 382, 381, 380, 374, 373, 390, 249, 263, 466, 388, 387, 386, 385, 384, 398, 362)
    private val LIPS_OUTER = listOf(61, 146, 91, 181, 84, 17, 314, 405, 321, 375, 291, 308, 324, 318, 402, 317, 14, 87, 178, 88, 95, 61)
    private val LIPS_INNER = listOf(78, 95, 88, 178, 87, 14, 317, 402, 318, 324, 308, 415, 310, 311, 312, 13, 82, 81, 80, 191, 78)
    private val LEFT_EYEBROW = listOf(46, 53, 52, 65, 55, 70, 63, 105, 66, 107)
    private val RIGHT_EYEBROW = listOf(276, 283, 282, 295, 285, 300, 293, 334, 296, 336)

//    // beard-safe cheek contours (upper/mid cheek, away from jawline)
//    private val LEFT_CHEEK_SAFE = listOf(116, 123, 147, 187, 207, 206, 205, 50, 101, 100, 47, 114, 116)
//    private val RIGHT_CHEEK_SAFE = listOf(345, 352, 376, 411, 427, 426, 425, 280, 330, 329, 277, 343, 345)
//
//    // Tunable parameters (forehead)
//    private val FOREHEAD_UP_FACTOR = 0.65f   // 0.55..0.75
//    private val FOREHEAD_PAD_X = 0.10f       // shrink sides to avoid hair/temples


//    ====


    // --- Tunables (adjust in runtime if needed) ---
    private val FOREHEAD_UP_FACTOR = 0.45f      // forehead height (0.60..0.85)
    private val FOREHEAD_PAD_X = 0.12f          // shrink sides (0.08..0.18)

    // NEW: remove eyebrow area from forehead bottom
    private val FOREHEAD_BROW_CROP = 0.16f       //0.22 (0.15..0.35) => higher = more eyebrow excluded

    // NEW: cheek filters (avoid nose + lips)
    private val CHEEK_NOSE_MARGIN_X = 0.07f     // normalized face width-ish margin
    private val CHEEK_TOP_EYE_PAD = 0.02f
    private val CHEEK_BOTTOM_MOUTH_PAD = 0.03f

    // Your cheek indices can stay (these are fine as "seed points")
    private val LEFT_CHEEK_SAFE = listOf(116, 123, 147, 187, 207, 206, 205, 50, 101, 100, 47, 114)
    private val RIGHT_CHEEK_SAFE = listOf(345, 352, 376, 411, 427, 426, 425, 280, 330, 329, 277, 343)


// ---------------- ROI: Public API ----------------

    // Forehead polygon points in IMAGE pixel coords (for HeartRateProcessor)
    fun getForeheadRoiPointsInImage(): List<PointF> {
        val lms = results?.faceLandmarks()?.firstOrNull() ?: return emptyList()
        if (lms.isEmpty()) return emptyList()
        return buildForeheadPolygonInImage(lms)
    }

    // Cheek polygon points in IMAGE pixel coords (for HeartRateProcessor)
    fun getCheekRoiPointsInImage(region: CheekRegion): List<PointF> {
        val lms = results?.faceLandmarks()?.firstOrNull() ?: return emptyList()
        if (lms.isEmpty()) return emptyList()

        val idx = when (region) {
            CheekRegion.LEFT -> LEFT_CHEEK_SAFE
            CheekRegion.RIGHT -> RIGHT_CHEEK_SAFE
        }
        return buildCheekPolygonInImage(lms, idx, region)
    }


// ---------------- Internals ----------------

    private fun lmPx(lms: List<NormalizedLandmark>, i: Int): PointF? {
        val lm = lms.getOrNull(i) ?: return null
        val x = (lm.x() * imageWidth).coerceIn(0f, imageWidth - 1f)
        val y = (lm.y() * imageHeight).coerceIn(0f, imageHeight - 1f)
        return PointF(x, y)
    }

    private fun sortPolygon(points: List<PointF>): List<PointF> {
        if (points.size < 3) return emptyList()
        val cx = points.map { it.x }.average().toFloat()
        val cy = points.map { it.y }.average().toFloat()
        return points.distinctBy { "${it.x.toInt()}_${it.y.toInt()}" }
            .sortedBy { kotlin.math.atan2((it.y - cy), (it.x - cx)).toDouble() }
    }

    private fun buildForeheadPolygonInImage(lms: List<NormalizedLandmark>): List<PointF> {
        // Brow line indices (stable reference)
        val browIdx = listOf(
            // left brow
            70, 63, 105, 66, 107,
            // right brow
            336, 296, 334, 293, 300
        )
        val brow = browIdx.mapNotNull { lmPx(lms, it) }
        if (brow.size < 6) return emptyList()

        val nose = lmPx(lms, 1) ?: return emptyList()

        val browY = brow.map { it.y }.average().toFloat()
        val browToNose = (nose.y - browY).coerceAtLeast(1f)

        // 1) move forehead UP
        val up = FOREHEAD_UP_FACTOR * browToNose

        // 2) ALSO lift the BOTTOM a bit to EXCLUDE eyebrows
        val bottomLift = FOREHEAD_BROW_CROP * browToNose

        // left/right clamp to avoid temples/hair edges
        val minX = brow.minOf { it.x }
        val maxX = brow.maxOf { it.x }
        val padX = FOREHEAD_PAD_X * (maxX - minX)

        fun clampX(x: Float) = x.coerceIn(minX + padX, maxX - padX)
        fun clampY(y: Float) = y.coerceIn(0f, imageHeight - 1f)

        // Build a “band”:
        // bottom = brow points shifted UP (so eyebrows excluded)
        val bottom = brow.map { p ->
            PointF(clampX(p.x), clampY(p.y - bottomLift))
        }

        // top = bottom shifted further UP by `up`
        val top = bottom.map { p ->
            PointF(p.x, clampY(p.y - up))
        }.reversed()

        // ensure proper polygon order
        return bottom + top
    }

    private fun buildCheekPolygonInImage(
        lms: List<NormalizedLandmark>,
        idx: List<Int>,
        region: CheekRegion
    ): List<PointF> {

        val nose = lmPx(lms, 1) ?: return emptyList()
        val leftEye = lmPx(lms, 33)
        val rightEye = lmPx(lms, 263)
        val mouthLeft = lmPx(lms, 61)
        val mouthRight = lmPx(lms, 291)

        val eyeY = listOfNotNull(leftEye?.y, rightEye?.y).takeIf { it.isNotEmpty() }?.average()?.toFloat()
            ?: return emptyList()
        val mouthY = listOfNotNull(mouthLeft?.y, mouthRight?.y).takeIf { it.isNotEmpty() }?.average()?.toFloat()
            ?: return emptyList()

        val topY = (eyeY + (CHEEK_TOP_EYE_PAD * imageHeight)).coerceIn(0f, imageHeight - 1f)
        val bottomY = (mouthY - (CHEEK_BOTTOM_MOUTH_PAD * imageHeight)).coerceIn(0f, imageHeight - 1f)

        // convert indices -> points
        var pts = idx.mapNotNull { lmPx(lms, it) }

        // 1) Keep only the cheek band between eye and mouth (avoid eye/nostril/lips)
        pts = pts.filter { it.y in topY..bottomY }

        // 2) Remove nose-side points
        val marginPx = CHEEK_NOSE_MARGIN_X * imageWidth
        pts = when (region) {
            CheekRegion.LEFT -> pts.filter { it.x < (nose.x - marginPx) }
            CheekRegion.RIGHT -> pts.filter { it.x > (nose.x + marginPx) }
        }

        // 3) Sort points around centroid => no self-intersection / “ulta”
        val ordered = sortPolygon(pts)
        if (ordered.size < 3) return emptyList()

        return ordered
    }


// ---------------- Drawing: use VIEW coords of these polygons ----------------

    private fun toView(p: PointF): PointF {
        val vx = (p.x * scaleFactor) + postScaleWidthOffset
        val vy = (p.y * scaleFactor) + postScaleHeightOffset
        return PointF(vx, vy)
    }

    private fun getForeheadRoiPointsInView(): List<PointF> =
        getForeheadRoiPointsInImage().map { toView(it) }

    private fun getCheekRoiPointsInView(region: CheekRegion): List<PointF> =
        getCheekRoiPointsInImage(region).map { toView(it) }

//    ===

    fun setResults(result: FaceLandmarkerResult, height: Int, width: Int) {
        results = result
        imageHeight = height
        imageWidth = width

        val viewWidth = this.width.toFloat().takeIf { it > 0f } ?: 1f
        val viewHeight = this.height.toFloat().takeIf { it > 0f } ?: 1f

        // fillCenter behaviour => use max scale
        val scaleX = viewWidth / width.toFloat()
        val scaleY = viewHeight / height.toFloat()
        scaleFactor = max(scaleX, scaleY)

        val scaledWidth = width * scaleFactor
        val scaledHeight = height * scaleFactor

        postScaleWidthOffset = (viewWidth - scaledWidth) / 2f
        postScaleHeightOffset = (viewHeight - scaledHeight) / 2f

        Log.d("OverlayView", "ScaleFactor=$scaleFactor offX=$postScaleWidthOffset offY=$postScaleHeightOffset")
        invalidate()
    }

    fun clear() {
        results = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val face = results?.faceLandmarks()?.firstOrNull() ?: return
        if (face.isEmpty()) return

        val faceBounds = calculateFaceBounds(face)

        // contours
        drawContour(canvas, face, FACE_OVAL)
        drawContour(canvas, face, LEFT_EYE)
        drawContour(canvas, face, RIGHT_EYE)
        drawContour(canvas, face, LIPS_OUTER)
        drawContour(canvas, face, LIPS_INNER)
        drawContour(canvas, face, LEFT_EYEBROW)
        drawContour(canvas, face, RIGHT_EYEBROW)

        // Forehead polygon (draw in view coords)
        val fhViewPts = getForeheadRoiPointsInView()

//        drawRegionFromPoints(canvas, fhViewPts, foreheadPaint, "Forehead")
//
//        // cheeks (draw using landmark indices)
//        drawRegion(canvas, face, LEFT_CHEEK_SAFE, cheekPaint, faceBounds, "L-Cheek")
//        drawRegion(canvas, face, RIGHT_CHEEK_SAFE, cheekPaint, faceBounds, "R-Cheek")

        // Forehead
        drawRegionFromPoints(canvas, getForeheadRoiPointsInView(), foreheadPaint, "Forehead")

        // Cheeks (now ordered + nose filtered)
        drawRegionFromPoints(canvas, getCheekRoiPointsInView(CheekRegion.LEFT), cheekPaint, "L-Cheek")
        drawRegionFromPoints(canvas, getCheekRoiPointsInView(CheekRegion.RIGHT), cheekPaint, "R-Cheek")

        // points (optional)
        face.forEach { lm ->
            val p = convertToViewCoordinates(lm)
            if (p.first in 0f..width.toFloat() && p.second in 0f..height.toFloat()) {
                canvas.drawCircle(p.first, p.second, 2.5f, pointPaint)
            }
        }
    }

    enum class CheekRegion { LEFT, RIGHT }

    private fun drawRegionFromPoints(canvas: Canvas, points: List<PointF>, paint: Paint, label: String) {
        if (points.size < 3) return
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            close()
        }

        val fill = Paint(paint).apply { style = Paint.Style.FILL; alpha = 50 }
        val stroke = Paint(paint).apply { style = Paint.Style.STROKE; alpha = 200; strokeWidth = 4f }

        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)

        val textPaint = Paint().apply {
            color = paint.color
            textSize = 40f
            isAntiAlias = true
            isFakeBoldText = true
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        canvas.drawText(label, points[0].x + 10f, points[0].y - 15f, textPaint)
    }

    private fun calculateFaceBounds(landmarks: List<NormalizedLandmark>): RectF {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        landmarks.forEach { lm ->
            val p = convertToViewCoordinates(lm)
            minX = min(minX, p.first)
            minY = min(minY, p.second)
            maxX = max(maxX, p.first)
            maxY = max(maxY, p.second)
        }

        val padding = 20f
        return RectF(
            max(0f, minX - padding),
            max(0f, minY - padding),
            min(width.toFloat(), maxX + padding),
            min(height.toFloat(), maxY + padding)
        )
    }

    private fun isPointInBounds(point: Pair<Float, Float>, bounds: RectF): Boolean {
        return bounds.contains(point.first, point.second)
    }

    private fun drawRegion(
        canvas: Canvas,
        landmarks: List<NormalizedLandmark>,
        indices: List<Int>,
        paint: Paint,
        faceBounds: RectF,
        label: String
    ) {
        val pts = indices.mapNotNull { i ->
            landmarks.getOrNull(i)?.let { convertToViewCoordinates(it) }
        }.filter { p ->
            p.first in 0f..width.toFloat() &&
                    p.second in 0f..height.toFloat() &&
                    isPointInBounds(p, faceBounds)
        }

        if (pts.size < 3) return

        val path = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) lineTo(pts[i].first, pts[i].second)
            close()
        }

        val fill = Paint(paint).apply { style = Paint.Style.FILL; alpha = 40 }
        val stroke = Paint(paint).apply { style = Paint.Style.STROKE; alpha = 200; strokeWidth = 4f }

        canvas.drawPath(path, fill)
        canvas.drawPath(path, stroke)

        val textPaint = Paint().apply {
            color = paint.color
            textSize = 38f
            isAntiAlias = true
            isFakeBoldText = true
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        canvas.drawText(label, pts[0].first + 10f, pts[0].second - 15f, textPaint)
    }

    private fun drawContour(canvas: Canvas, landmarks: List<NormalizedLandmark>, indices: List<Int>) {
        for (i in 0 until indices.size - 1) {
            val a = indices[i]
            val b = indices[i + 1]
            val la = landmarks.getOrNull(a) ?: continue
            val lb = landmarks.getOrNull(b) ?: continue
            val p1 = convertToViewCoordinates(la)
            val p2 = convertToViewCoordinates(lb)

            if (p1.first in 0f..width.toFloat() && p1.second in 0f..height.toFloat() &&
                p2.first in 0f..width.toFloat() && p2.second in 0f..height.toFloat()
            ) {
                canvas.drawLine(p1.first, p1.second, p2.first, p2.second, linePaint)
            }
        }
    }

    private fun convertToViewCoordinates(lm: NormalizedLandmark): Pair<Float, Float> {
        // IMPORTANT: no mirroring here (helper already mirrored bitmap if front camera)
        val x = lm.x() * imageWidth
        val y = lm.y() * imageHeight
        val vx = (x * scaleFactor) + postScaleWidthOffset
        val vy = (y * scaleFactor) + postScaleHeightOffset
        return Pair(vx, vy)
    }
}




