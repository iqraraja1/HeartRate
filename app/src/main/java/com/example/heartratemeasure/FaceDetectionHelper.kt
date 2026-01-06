package com.example.heartratemeasure

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

class FaceDetectionHelper(
    private val context: Context,
    private val listener: FaceLandmarkerListener
) {
    private var faceLandmarker: FaceLandmarker? = null

    companion object {
        private const val TAG = "FaceDetection"
    }

    init {
        setupFaceLandmarker()
    }

    private fun setupFaceLandmarker() {
        try {
            val baseOptions = BaseOptions.builder()
                .setDelegate(Delegate.GPU)
                .setModelAssetPath("face_landmarker.task")
                .build()

            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setNumFaces(1)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener { result, input ->
                    val inferenceTime = SystemClock.uptimeMillis() - result.timestampMs()
                    listener.onResults(
                        ResultBundle(
                            listOf(result),
                            inferenceTime,
                            input.height,
                            input.width
                        )
                    )
                }
                .setErrorListener { error ->
                    listener.onError(error.message ?: "Unknown error", 0)
                }
                .build()

            faceLandmarker = FaceLandmarker.createFromOptions(context, options)
            Log.d(TAG, "Face Landmarker initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Face Landmarker: ${e.message}")
            listener.onError("Failed to initialize: ${e.message}", -1)
        }
    }

    fun detectLiveStream(
        imageProxy: ImageProxy,
        isFrontCamera: Boolean,
        onBitmapReady: ((Bitmap) -> Unit)? = null
    ) {
        try {
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            Log.d(
                TAG,
                "ImageProxy: ${imageProxy.width}x${imageProxy.height}, rot=$rotationDegrees, front=$isFrontCamera"
            )

            // 1) Convert ImageProxy RGBA -> Bitmap safely
            val rgbaBitmap = imageProxyToRgbaBitmap(imageProxy)

            // 2) Rotate bitmap (portrait correct)
            val rotatedBitmap = rotateBitmap(rgbaBitmap, rotationDegrees)

            // 3) Mirror ONLY after rotation (front camera)
            val finalBitmap = if (isFrontCamera) mirrorBitmap(rotatedBitmap) else rotatedBitmap

            // Send correct bitmap for ROI + rPPG
            onBitmapReady?.invoke(finalBitmap)

            // Run MediaPipe on SAME finalBitmap => landmarks match ROI perfectly
            val mpImage = BitmapImageBuilder(finalBitmap).build()
            if (faceLandmarker == null) {
                throw IllegalStateException("FaceLandmarker not initialized")
            }
            faceLandmarker?.detectAsync(mpImage, SystemClock.uptimeMillis())


            // cleanup
            rgbaBitmap.recycle()
            if (rotatedBitmap != finalBitmap) rotatedBitmap.recycle()

        } catch (e: Exception) {
            Log.e(TAG, "Error during detection: ${e.message}")
            listener.onError("Detection error: ${e.message}", -1)


        } finally {
            imageProxy.close()
        }
    }

    private fun imageProxyToRgbaBitmap(imageProxy: ImageProxy): Bitmap {
        val plane = imageProxy.planes[0]
        val buffer = plane.buffer
        buffer.rewind()

        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride // should be 4 for RGBA_8888

        val data = ByteArray(buffer.remaining())
        buffer.get(data)

        val pixels = IntArray(width * height)
        var outIndex = 0

        for (y in 0 until height) {
            val rowStart = y * rowStride
            for (x in 0 until width) {
                val i = rowStart + x * pixelStride
                val r = data[i].toInt() and 0xFF
                val g = data[i + 1].toInt() and 0xFF
                val b = data[i + 2].toInt() and 0xFF
                val a = data[i + 3].toInt() and 0xFF
                pixels[outIndex++] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun rotateBitmap(src: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return src.copy(src.config, false)
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun mirrorBitmap(src: Bitmap): Bitmap {
        val matrix = Matrix().apply {
            postScale(-1f, 1f, src.width / 2f, src.height / 2f)
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    fun clearFaceLandmarker() {
        faceLandmarker?.close()
        faceLandmarker = null
    }

    interface FaceLandmarkerListener {
        fun onError(error: String, errorCode: Int = 0)
        fun onResults(resultBundle: ResultBundle)
    }

    data class ResultBundle(
        val results: List<FaceLandmarkerResult>,
        val inferenceTime: Long,
        val inputImageHeight: Int,
        val inputImageWidth: Int
    )
}

