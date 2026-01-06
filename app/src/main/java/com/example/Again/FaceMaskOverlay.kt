package com.example.Again

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.max

class FaceMaskOverlay(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var result: FaceLandmarkerResult? = null
    private var imgW = 1
    private var imgH = 1

    // PreviewView is fillCenter; we mimic mapping for overlay
    private var scale = 1f
    private var dx = 0f
    private var dy = 0f

    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    // Clears the face area (so the camera preview below shows through)
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val faceOvalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 0, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }

    private val foreheadPointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.RED
        style = Paint.Style.FILL
        strokeWidth = 10f
    }

    private val cheekPointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.YELLOW
        style = Paint.Style.FILL
        strokeWidth = 10f
    }

    // Use a SMALL stable set of points (enough for ROI validation)
    // Forehead: top (10) + upper brow region points
    private val FOREHEAD_PTS = listOf(10, 67, 103, 109, 338, 297, 332)

    // Cheeks: stable cheek skin points (avoid eyes/lips)
    private val LEFT_CHEEK_PTS = listOf(50, 101, 205, 206, 207)
    private val RIGHT_CHEEK_PTS = listOf(280, 330, 425, 426, 427)

    // Face oval indices (for mask cutout)
    private val FACE_OVAL = listOf(
        10, 338, 297, 332, 284, 251, 389, 356, 454, 323, 361, 288, 397, 365,
        379, 378, 400, 377, 152, 148, 176, 149, 150, 136, 172, 58, 132, 93,
        234, 127, 162, 21, 54, 103, 67, 109, 10
    )

    fun setResult(faceResult: FaceLandmarkerResult?, imageWidth: Int, imageHeight: Int) {
        result = faceResult
        imgW = imageWidth
        imgH = imageHeight
        computeTransform()
        invalidate()
    }

    private fun computeTransform() {
        val vw = width.toFloat().coerceAtLeast(1f)
        val vh = height.toFloat().coerceAtLeast(1f)

        val sx = vw / imgW.toFloat()
        val sy = vh / imgH.toFloat()
        scale = max(sx, sy) // fillCenter behavior

        val scaledW = imgW * scale
        val scaledH = imgH * scale
        dx = (vw - scaledW) / 2f
        dy = (vh - scaledH) / 2f
    }

    private fun toView(lm: NormalizedLandmark): PointF {
        val x = (lm.x() * imgW) * scale + dx
        val y = (lm.y() * imgH) * scale + dy
        return PointF(x, y)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeTransform()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Needed for CLEAR mode
        val saveLayer = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)

        // 1) White mask over everything
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), whitePaint)

        val faceLandmarks = result?.faceLandmarks()?.firstOrNull()
        if (faceLandmarks != null) {

            // 2) Build face oval path
            val ovalPath = Path()
            var first = true
            for (idx in FACE_OVAL) {
                if (idx >= faceLandmarks.size) continue
                val p = toView(faceLandmarks[idx])
                if (first) {
                    ovalPath.moveTo(p.x, p.y)
                    first = false
                } else {
                    ovalPath.lineTo(p.x, p.y)
                }
            }
            ovalPath.close()

            // 3) Clear face oval area (camera preview shows only here)
            canvas.drawPath(ovalPath, clearPaint)

            // Optional: draw border so you can see the face mask
            canvas.drawPath(ovalPath, faceOvalPaint)

            // 4) Draw ROI points (no polygons yet, just points)
            drawPoints(canvas, faceLandmarks, FOREHEAD_PTS, foreheadPointPaint)
            drawPoints(canvas, faceLandmarks, LEFT_CHEEK_PTS, cheekPointPaint)
            drawPoints(canvas, faceLandmarks, RIGHT_CHEEK_PTS, cheekPointPaint)
        }

        canvas.restoreToCount(saveLayer)
    }

    private fun drawPoints(
        canvas: Canvas,
        landmarks: List<NormalizedLandmark>,
        indices: List<Int>,
        paint: Paint
    ) {
        for (idx in indices) {
            if (idx >= landmarks.size) continue
            val p = toView(landmarks[idx])
            if (p.x in 0f..width.toFloat() && p.y in 0f..height.toFloat()) {
                canvas.drawCircle(p.x, p.y, 6f, paint)
            }
        }
    }
}
