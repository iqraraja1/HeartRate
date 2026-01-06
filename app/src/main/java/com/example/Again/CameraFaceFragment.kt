package com.example.Again

import android.graphics.*
import android.media.Image
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.heartratemeasure.databinding.FragmentCameraFaceBinding
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class CameraFaceFragment : Fragment() {

    private var _binding: FragmentCameraFaceBinding? = null
    private val binding get() = _binding!!  // OK to keep, but NEVER use in onDestroyView / async after destroy


    private var previewView: PreviewView? = null
    private var overlay: FaceMaskOverlay? = null

    private var landmarker: FaceLandmarker? = null
    private var cameraProvider: ProcessCameraProvider? = null

    private val cameraExecutor = Executors.newSingleThreadExecutor()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCameraFaceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        previewView = binding.previewView
        overlay = binding.overlay

        landmarker = createFaceLandmarker()

        startCamera()
    }

    private fun createFaceLandmarker(): FaceLandmarker {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath("face_landmarker.task")
            .build()

        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE) // simplest correct baseline
            .setNumFaces(1)
            .build()

        return FaceLandmarker.createFromOptions(requireContext(), options)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(requireContext())

        providerFuture.addListener({
            cameraProvider = providerFuture.get()

            val preview = Preview.Builder().build().also { p ->
                p.setSurfaceProvider(previewView!!.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    val bitmap = imageProxyToBitmap(imageProxy)
                    val mpImage: MPImage = BitmapImageBuilder(bitmap).build()

                    val res: FaceLandmarkerResult? = landmarker?.detect(mpImage)

                    // Update overlay on UI thread
                    activity?.runOnUiThread {
                        overlay?.setResult(res, bitmap.width, bitmap.height)
                    }
                } catch (e: Exception) {
                    Log.e("CameraFaceFragment", "Analyzer error: ${e.message}")
                } finally {
                    imageProxy.close()
                }
            }

            val selector = CameraSelector.DEFAULT_FRONT_CAMERA

            cameraProvider?.unbindAll()
            cameraProvider?.bindToLifecycle(viewLifecycleOwner, selector, preview, analysis)

        }, ContextCompat.getMainExecutor(requireContext()))
    }

    // Baseline conversion: fine for correctness testing (optimize later)
    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        val yBuffer = imageProxy.planes[0].buffer
        val uBuffer = imageProxy.planes[1].buffer
        val vBuffer = imageProxy.planes[2].buffer

        val ySize = yBuffer.remaining()
        val uSize = uBuffer.remaining()
        val vSize = vBuffer.remaining()

        val nv21 = ByteArray(ySize + uSize + vSize)
        yBuffer.get(nv21, 0, ySize)
        vBuffer.get(nv21, ySize, vSize)
        uBuffer.get(nv21, ySize + vSize, uSize)

        val yuvImage = YuvImage(
            nv21,
            ImageFormat.NV21,
            imageProxy.width,
            imageProxy.height,
            null
        )

        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 90, out)
        val bytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    override fun onDestroyView() {
        super.onDestroyView()

        // Stop camera + cleanup
        cameraProvider?.unbindAll()
        landmarker?.close()
        landmarker = null

        previewView = null
        overlay = null
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
