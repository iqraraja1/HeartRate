package com.example.heartratemeasure

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.heartratemeasure.databinding.FragmentHeartRateBinding
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import android.util.Size


class HeartRateFragment : Fragment(), FaceDetectionHelper.FaceLandmarkerListener {

    private var _binding: FragmentHeartRateBinding? = null
    private val binding get() = _binding!!

    private var lastSkipLogMs = 0L


    private val TAG = "HeartRateProcessor"

    // Executors
    private var cameraExecutor: ExecutorService? = null
    private var processingExecutor: ExecutorService? = null

    // Core components
    private var faceDetectionHelper: FaceDetectionHelper? = null
    private var heartRateProcessor: HeartRateProcessor? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var isFrontCamera = true

    // Bitmap management
    private val bitmapLock = Any()

    @Volatile
    private var currentBitmap: Bitmap? = null

    @Volatile
    private var isProcessingFrame = false

    // State management
    private enum class MeasurementState { DETECTING_FACE, COUNTDOWN, MEASURING, RESULT }
    private enum class FaceState { NO_FACE, TOO_FAR, TOO_CLOSE, NOT_CENTERED, TILTED, VALID }

    @Volatile
    private var currentState = MeasurementState.DETECTING_FACE

    @Volatile
    private var currentFaceState = FaceState.NO_FACE

    // Timers
    private var countdownTimer: CountDownTimer? = null
    private var measurementTimer: CountDownTimer? = null

    // Face tracking
    private var consecutiveValidFrames = 0
    private var lastValidFaceTime = 0L
    private val FACE_STABILITY_MS = 1500L
    private val REQUIRED_STABLE_FRAMES = 10

    // Measurement tracking
    private var measurementInterrupted = false
    private var measurementInvalidFrames = 0
    private val MEASUREMENT_INVALID_THRESHOLD = 2   //5
    private var lastDisplayedHR = 0
    private val heartRateMeasurements = mutableListOf<Float>()

    // Handlers
    private val mainHandler = Handler(Looper.getMainLooper())
    private var restartRunnable: Runnable? = null
    private var finishRunnable: Runnable? = null

    // Realistic throttling (your device delivers ~4–8 FPS)
    private var lastProcessedFrameTsNs = 0L

    // FPS estimate (EMA)
    private var lastAcceptedFrameTsNs = 0L

    @Volatile
    private var fpsEstimate = 6f
    private val fpsAlpha = 0.25f

    // 1-second window stats
    private var winStartNs = 0L
    private var winFrames = 0
    private var sumDtNs = 0L
    private var minDtNs = Long.MAX_VALUE
    private var maxDtNs = 0L

    // ✅ FPS health tracking
    @Volatile
    private var isFpsHealthy = true
    private var consecutiveUnhealthyWindows = 0
    private var consecutiveHealthyWindows = 0
    private val UNHEALTHY_THRESHOLD = 2
    private val HEALTHY_THRESHOLD = 3

    // ✅ Adaptive FPS learning
    private var deviceCapableFps = 0f
    private val fpsReadings = mutableListOf<Double>()

    private val GRACE_PERIOD_MS = 5000L
    private var measurementStartMs = 0L

    // ✅ Face detection crash tracking
    private var consecutiveFaceDetectionErrors = 0
    private val MAX_FACE_DETECTION_ERRORS = 5

    private var lastCandidateHr = 0f
    private var lastCandidateConf = 0f

    private val MIN_OK_FPS = 5.0         // ✅ Raised from 4.0 (professional minimum)
    private val MAX_JITTER_MS = 100.0    // ✅ Reduced from 160.0 (tighter timing)
    private val MIN_INTERVAL_NS_MEASURE = 125_000_000L // ~8 FPS max (was 150ms)
    private val MIN_INTERVAL_NS_DETECT = 200_000_000L  // ~5 FPS (was 180ms)


    private var lastResyncMs = 0L
    private val resyncCooldownMs = 1500L  // ✅ Reduced from 2500ms (faster recovery)


    @Volatile
    private var currentBitmapTimestampMs = 0L
    private var measurementStartTsNs = 0L  // First frame timestamp (nanoseconds)

    private var originalScreenBrightness: Int = -1 // store previous brightness

    private val writeSettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.System.canWrite(requireContext())) {
                ensureOriginalBrightnessSaved()
                setMaxBrightnessIfAllowed()
            }
        }

    // Add these variables
    private var lastFaceCenter: Pair<Float, Float>? = null
    private var movementThreshold = 0.02f  // 2% movement allowed


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHeartRateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "CameraThread").apply { priority = Thread.MAX_PRIORITY }
        }
        processingExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "ProcessingThread").apply { priority = Thread.NORM_PRIORITY }
        }

        binding.root.keepScreenOn = true

        requestWriteSettingsPermission()


        faceDetectionHelper = FaceDetectionHelper(requireContext(), this)
        heartRateProcessor = HeartRateProcessor()

        setupUI()
        checkPermissionsAndStart()
    }


    // Read current system brightness (0..255)
    private fun getSystemBrightness(): Int {
        return try {
            Settings.System.getInt(
                requireContext().contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            )
        } catch (e: Settings.SettingNotFoundException) {
            127 // default
        }
    }


    // Set system brightness (0..255)
    private fun setSystemBrightness(value: Int) {
        if (Settings.System.canWrite(requireContext())) {
            Settings.System.putInt(
                requireContext().contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
        } else {
            Log.w(TAG, "Cannot write system settings: permission not granted")
        }
    }

    private fun ensureOriginalBrightnessSaved() {
        if (Settings.System.canWrite(requireContext()) && originalScreenBrightness == -1) {
            originalScreenBrightness = getSystemBrightness()
            Log.d(TAG, "Original brightness saved=$originalScreenBrightness")
        }
    }


    private fun restoreOriginalBrightness() {
        if (originalScreenBrightness >= 0) {
            setSystemBrightness(originalScreenBrightness)
            Log.d(TAG, "Brightness restored to original: $originalScreenBrightness")
        }
    }

    private fun setMaxBrightnessIfAllowed() {
        if (Settings.System.canWrite(requireContext())) {
            setSystemBrightness(255)
            Log.d(TAG, "Brightness set to maximum (255)")
        }
    }


    private fun requestWriteSettingsPermission() {
        if (!Settings.System.canWrite(requireContext())) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            intent.data = Uri.parse("package:" + requireContext().packageName)
            writeSettingsLauncher.launch(intent)
            Toast.makeText(
                requireContext(),
                "Please allow modify system settings",
                Toast.LENGTH_LONG
            ).show()
        } else {
            ensureOriginalBrightnessSaved()
            setMaxBrightnessIfAllowed()
        }
    }


    private fun setupUI() {
        binding.switchCameraButton.setOnClickListener {
            if (currentState == MeasurementState.DETECTING_FACE) {
                isFrontCamera = !isFrontCamera
                resetAll()
                startCamera()
            } else {
                showToast("Cannot switch during measurement")
            }
        }

        binding.switchCameraButton.setOnLongClickListener {
            showFpsDiagnostics()
            true
        }

        updateUIForState()
    }

    private fun showFpsDiagnostics() {
        val deviceFpsStr = if (deviceCapableFps > 0) deviceCapableFps.format(2)
        else "Learning (${fpsReadings.size}/15)"

        val threshold = if (deviceCapableFps > 0) {
            (deviceCapableFps * 0.80).coerceIn(4.0, 10.0)
        } else MIN_OK_FPS

        val msg = """
            📊 FPS Diagnostics
            
            Device Capability: $deviceFpsStr FPS
            Threshold: ${threshold.format(2)} FPS
            Current FPS: ${fpsEstimate.format(2)} FPS
            Status: ${if (isFpsHealthy) "✅ Healthy" else "❌ Unhealthy"}
            
            Good Windows: $consecutiveHealthyWindows
            Bad Windows: $consecutiveUnhealthyWindows
        """.trimIndent()

        Log.i(TAG, msg)

        android.app.AlertDialog.Builder(requireContext())
            .setTitle("FPS Diagnostics")
            .setMessage(msg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun checkPermissionsAndStart() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) startCamera()
        else {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) startCamera() else showToast("Camera permission required")
            }.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val ctx = context ?: return
        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()

                bindCamera()
            } catch (e: Exception) {
                Log.e(TAG, "Camera provider init failed: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun bindCamera() {
        val b = _binding ?: return
        val provider = cameraProvider ?: return
        val executor = cameraExecutor ?: return

        val cameraSelector = if (isFrontCamera)
            CameraSelector.DEFAULT_FRONT_CAMERA
        else
            CameraSelector.DEFAULT_BACK_CAMERA

        val preview = Preview.Builder()
            .build()
            .also { it.setSurfaceProvider(b.previewView.surfaceProvider) }


        val analysis = ImageAnalysis.Builder()
            .setTargetResolution(Size(640, 480))   // ✅ ADD (best)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { imgAnalysis ->
                imgAnalysis.setAnalyzer(executor) { imageProxy ->
                    processImageProxy(imageProxy)
                }
            }

        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                viewLifecycleOwner,
                cameraSelector,
                preview,
                analysis
            )

            setAutoExposure(camera!!)

        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed: ${e.message}")
        }
    }

    private fun setAutoExposure(camera: Camera) {
        val exposureState = camera.cameraInfo.exposureState
        val cameraControl = camera.cameraControl

        // ✅ Pick 50% of exposure compensation range (or max if needed)
        val range = exposureState.exposureCompensationRange
        val defaultIndex = (range.upper / 2).coerceIn(range.lower, range.upper)

        cameraControl.setExposureCompensationIndex(defaultIndex)
        Log.d(TAG, "Camera exposure adjusted: index=$defaultIndex")
    }


    private fun processImageProxy(imageProxy: ImageProxy) {
        val b = _binding ?: run { imageProxy.close(); return }

        val tsNs = imageProxy.imageInfo.timestamp // nanoseconds

        val minIntervalNs = if (currentState == MeasurementState.MEASURING)
            MIN_INTERVAL_NS_MEASURE else MIN_INTERVAL_NS_DETECT

        // ✅ Throttle
        if (lastProcessedFrameTsNs != 0L && (tsNs - lastProcessedFrameTsNs) < minIntervalNs) {
            logSkip("Throttle dtNs=${tsNs - lastProcessedFrameTsNs}")
            imageProxy.close()
            return
        }
        lastProcessedFrameTsNs = tsNs

        // ✅ Window init
        if (winStartNs == 0L) winStartNs = tsNs

        // ✅ EMA FPS (instant)
        if (lastAcceptedFrameTsNs != 0L) {
            val dtNs = (tsNs - lastAcceptedFrameTsNs).coerceAtLeast(1L)
            sumDtNs += dtNs
            minDtNs = minOf(minDtNs, dtNs)
            maxDtNs = maxOf(maxDtNs, dtNs)

            val instantFps = (1_000_000_000.0 / dtNs.toDouble()).toFloat().coerceIn(3f, 60f)
            fpsEstimate = fpsEstimate + fpsAlpha * (instantFps - fpsEstimate)
        }
        lastAcceptedFrameTsNs = tsNs
        winFrames++

        // ✅ 1s window check (timestamp based)
        val elapsedNs = tsNs - winStartNs
        if (elapsedNs >= 1_000_000_000L) {

            val windowSeconds = elapsedNs / 1_000_000_000.0
            val avgFps = if (windowSeconds > 0) (winFrames / windowSeconds) else 0.0

            val minDtMs = if (minDtNs == Long.MAX_VALUE) 0.0 else minDtNs / 1_000_000.0
            val maxDtMs = maxDtNs / 1_000_000.0
            val jitterMs = maxDtMs - minDtMs

            val effectiveMinFps = if (deviceCapableFps > 0) {
                (deviceCapableFps * 0.80).coerceIn(4.0, 10.0)
            } else MIN_OK_FPS

            val healthyNow = if (currentState == MeasurementState.MEASURING) {
                (avgFps >= effectiveMinFps) && (jitterMs <= MAX_JITTER_MS)
            } else true

            if (healthyNow) {
                consecutiveHealthyWindows++
                consecutiveUnhealthyWindows = 0
                if (!isFpsHealthy && consecutiveHealthyWindows >= HEALTHY_THRESHOLD) {
                    isFpsHealthy = true
                    Log.i(
                        TAG,
                        "✅ FPS recovered avg=${avgFps.format(2)} jitter=${jitterMs.format(2)}"
                    )
                }
            } else {
                consecutiveUnhealthyWindows++
                consecutiveHealthyWindows = 0
                if (isFpsHealthy && consecutiveUnhealthyWindows >= UNHEALTHY_THRESHOLD) {
                    isFpsHealthy = false
                    Log.w(
                        TAG,
                        "❌ FPS unhealthy avg=${avgFps.format(2)} jitter=${jitterMs.format(2)}"
                    )
                }
            }

            Log.d(
                TAG,
                "FPS_WINDOW avg=${avgFps.format(2)} sec=${"%.2f".format(windowSeconds)} " +
                        "jitter=${jitterMs.format(2)} est=${fpsEstimate.format(2)} " +
                        "healthy=$healthyNow frames=$winFrames"
            )

            // ✅ Reset window
            winStartNs = tsNs
            winFrames = 0
            sumDtNs = 0L
            minDtNs = Long.MAX_VALUE
            maxDtNs = 0L
        }

        // ✅ IMPORTANT: ensure imageProxy is closed exactly once
        try {
            faceDetectionHelper?.detectLiveStream(imageProxy, isFrontCamera) { bitmap ->
                if (_binding == null) {
                    bitmap.recycle(); return@detectLiveStream
                }

                // relative ms from measurement start (tsNs based)
                val relativeMs = if (measurementStartTsNs == 0L) {
                    measurementStartTsNs = tsNs
                    0L
                } else {
                    (tsNs - measurementStartTsNs) / 1_000_000L
                }

                synchronized(bitmapLock) {
                    currentBitmap?.recycle()
                    currentBitmap = bitmap
                    currentBitmapTimestampMs = relativeMs
                }
                consecutiveFaceDetectionErrors = 0
            } ?: run {
                imageProxy.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Face detect crash: ${e.message}")
            imageProxy.close()
            consecutiveFaceDetectionErrors++
            if (consecutiveFaceDetectionErrors >= MAX_FACE_DETECTION_ERRORS) {
                mainHandler.post { handleFaceDetectionFailure() }
            }
        }
    }


    private fun handleFaceDetectionFailure() {
        Log.e(TAG, "🚨 Face detection repeatedly failing -> reinit helper")
        consecutiveFaceDetectionErrors = 0

        try {
            faceDetectionHelper?.clearFaceLandmarker()
        } catch (_: Exception) {
        }

        faceDetectionHelper = FaceDetectionHelper(requireContext(), this)

        // If measuring, silently restart (no countdown)
        _binding?.let { b ->
            if (currentState == MeasurementState.MEASURING) {
                silentRestartMeasurement(b)
                showToast("Face detector restarted")
            }
        }
    }

    override fun onResults(resultBundle: FaceDetectionHelper.ResultBundle) {
        activity?.runOnUiThread {
            val b = _binding ?: return@runOnUiThread

            if (resultBundle.results.isEmpty()) {
                handleNoFaceDetected(b)
                return@runOnUiThread
            }

            val result = resultBundle.results.first()

            b.overlayView.apply {
                isFrontCamera = this@HeartRateFragment.isFrontCamera
                setResults(result, resultBundle.inputImageHeight, resultBundle.inputImageWidth)
            }

            val foreheadPoly = b.overlayView.getForeheadRoiPointsInImage()
            val leftPoly = b.overlayView.getCheekRoiPointsInImage(OverlayView.CheekRegion.LEFT)
            val rightPoly = b.overlayView.getCheekRoiPointsInImage(OverlayView.CheekRegion.RIGHT)

            when (currentState) {
                MeasurementState.DETECTING_FACE ->
                    handleFaceDetection(result, resultBundle, b)

                MeasurementState.MEASURING ->
                    handleMeasurementPhase(
                        result,
                        foreheadPoly,
                        leftPoly,
                        rightPoly,
                        resultBundle,
                        b
                    )

                else -> {}
            }
        }
    }

    private fun handleNoFaceDetected(b: FragmentHeartRateBinding) {
        b.overlayView.clear()

        when (currentState) {
            MeasurementState.DETECTING_FACE -> {
                currentFaceState = FaceState.NO_FACE
                showFaceFeedback(b, "❌ No face detected\nPosition face in camera", Color.RED)
                resetFaceProgress()
            }

            MeasurementState.MEASURING -> {
                measurementInvalidFrames++
                showFaceFeedback(b, "❌ Face lost\nReturn to position", Color.RED)
                if (measurementInvalidFrames >= MEASUREMENT_INVALID_THRESHOLD) {
                    interruptMeasurement("Face lost completely", b)
                }
            }

            else -> {}
        }
    }

    private fun handleFaceDetection(
        result: FaceLandmarkerResult,
        resultBundle: FaceDetectionHelper.ResultBundle,
        b: FragmentHeartRateBinding
    ) {
        val faceState = checkFacePosition(
            result,
            resultBundle.inputImageWidth,
            resultBundle.inputImageHeight
        )

        showFaceFeedback(
            b,
            getFaceStateMessage(faceState),
            if (faceState == FaceState.VALID) Color.GREEN else Color.RED
        )

        updateFaceTracking(faceState, b)
    }

    private fun handleMeasurementPhase(
        result: FaceLandmarkerResult,
        foreheadPoly: List<PointF>,
        leftPoly: List<PointF>?,
        rightPoly: List<PointF>?,
        resultBundle: FaceDetectionHelper.ResultBundle,
        b: FragmentHeartRateBinding
    ) {

        val isFaceValid = isFaceValidForMeasurement(
            result,
            foreheadPoly,
            resultBundle.inputImageWidth,
            resultBundle.inputImageHeight
        )

        // ✅ NEW: Face movement bhi check karein
        val hasMoved = detectFaceMovement(result)
       // ✅ Agar face valid nahi YA movement ho gaya ho
        if (!isFaceValid || hasMoved || measurementInterrupted) {
            measurementInvalidFrames++
            val warning = if (hasMoved) "Face moved slightly"
            else getMissingLandmarksWarning(foreheadPoly)

            showFaceFeedback(b, "⚠️ $warning\nHold still!", Color.YELLOW)

            if (measurementInvalidFrames >= 2 && !measurementInterrupted) {
                interruptMeasurement(warning, b)
            }
            return
        }

//
//
//        if (!isFaceValid || measurementInterrupted) {
//            measurementInvalidFrames++
//            val warning = getMissingLandmarksWarning(foreheadPoly)
//            showFaceFeedback(b, warning, Color.RED)
//
//            if (measurementInvalidFrames % 2 == 0) {
//                Log.w(TAG, "MEAS_INVALID frames=$measurementInvalidFrames reason=$warning")
//            }
//
//            if (measurementInvalidFrames >= MEASUREMENT_INVALID_THRESHOLD && !measurementInterrupted) {
//                interruptMeasurement(warning, b)
//            }
//            return
//        }

        measurementInvalidFrames = 0
        val elapsed = System.currentTimeMillis() - measurementStartMs

        // ✅ FIXED: FPS unhealthy handling with recovery trigger
        if (!isFpsHealthy) {
            showFaceFeedback(b, "⏸️ FPS unstable\nHold still, resyncing...", Color.YELLOW)
            logSkip("FPS unhealthy -> pause processing")

            // ✅ NEW: Check if FPS just recovered
            if (elapsed > GRACE_PERIOD_MS && consecutiveHealthyWindows >= HEALTHY_THRESHOLD) {
                silentRestartMeasurement(b)
            }
            return
        }

        // ✅ Grace period feedback
        if (elapsed < GRACE_PERIOD_MS) {
            val remaining = ((GRACE_PERIOD_MS - elapsed) / 1000).toInt()
            showFaceFeedback(
                b,
                "🔄 Initializing (${remaining}s)...",
                Color.parseColor("#FFA500")
            )
        } else {
            showFaceFeedback(b, "✓ Measuring... Stay still", Color.GREEN)
        }

        if (isProcessingFrame) {
            logSkip("Already processing frame")
            return
        }

        val safeBitmap = acquireSafeBitmapCopy() ?: run {
            logSkip("Bitmap copy null")
            showFaceFeedback(b, "⚠️ Frame not ready", Color.YELLOW)
            return
        }

        val frameTimestampMs = synchronized(bitmapLock) { currentBitmapTimestampMs }

        isProcessingFrame = true
        processingExecutor?.execute {
            try {
                Log.d(
                    TAG,
                    "PROC_START tsMs=$frameTimestampMs bufHint=(${heartRateMeasurements.size})"
                )
                processHeartRateAsync(
                    bitmap = safeBitmap,
                    timestampMs = frameTimestampMs,
                    foreheadPoly = foreheadPoly,
                    leftPoly = leftPoly,
                    rightPoly = rightPoly,
                    binding = b
                )
            } catch (e: Exception) {
                Log.e(TAG, "Processing error: ${e.message}")
            } finally {
                safeBitmap.recycle()
                isProcessingFrame = false
            }
        }
    }


    private fun processHeartRateAsync(
        bitmap: Bitmap,
        timestampMs: Long,
        foreheadPoly: List<PointF>,
        leftPoly: List<PointF>?,
        rightPoly: List<PointF>?,
        binding: FragmentHeartRateBinding
    ) {
        val hrResult = heartRateProcessor?.processFrame(
            bitmap = bitmap,
            timestampMs = timestampMs,
            foreheadPolygon = foreheadPoly,
            leftCheekPolygon = leftPoly,
            rightCheekPolygon = rightPoly,
            imageWidth = bitmap.width,
            imageHeight = bitmap.height
        )

        if (hrResult != null) {
            // ✅ Track best candidate (for fallback)
            if (hrResult.confidence >= lastCandidateConf) {
                lastCandidateHr = hrResult.heartRate
                lastCandidateConf = hrResult.confidence
            }

            Log.d(
                TAG, "PROC_OUT hr=${hrResult.heartRate.toInt()} " +
                        "conf=${"%.2f".format(hrResult.confidence)} " +
                        "pi=${"%.2f".format(hrResult.perfusionIndex)} " +
                        "status=${hrResult.status}"
            )
        } else {
            logSkip("Processor returned null (gating/warmup/motion)")
        }

        // ✅ FIXED: More lenient acceptance for UI updates (0.25 → 0.20)
        // But strict final validation happens in calculateHeartRateDynamic()
        if (hrResult != null &&
            hrResult.heartRate in 40f..180f &&
            hrResult.confidence >= 0.20f  // ✅ Lowered from 0.25f
        ) {
            mainHandler.post {
                if (_binding != null) {
                    heartRateMeasurements.add(hrResult.heartRate)
                    updateHeartRateUI(hrResult, binding)
                    Log.d(
                        TAG, "HR_ACCEPTED count=${heartRateMeasurements.size} " +
                                "hr=${hrResult.heartRate.toInt()} " +
                                "conf=${"%.2f".format(hrResult.confidence)}"
                    )
                }
            }
        } else if (hrResult != null) {
            Log.d(
                TAG, "HR_REJECTED hr=${hrResult.heartRate.toInt()} " +
                        "conf=${"%.2f".format(hrResult.confidence)}"
            )
        }
    }


    private fun silentRestartMeasurement(b: FragmentHeartRateBinding) {
        if (currentState != MeasurementState.MEASURING) return

        val now = System.currentTimeMillis()
        if (now - lastResyncMs < resyncCooldownMs) return
        lastResyncMs = now

        Log.w(TAG, "🔄 Silent resync - FPS recovered")

        // ✅ CRITICAL: Clear only UI state, NOT signal buffers
        heartRateMeasurements.clear()
        lastDisplayedHR = 0
        measurementInvalidFrames = 0
        measurementInterrupted = false

        resetFpsTracking()

        showFaceFeedback(b, "✓ Measurement resumed", Color.GREEN)

        // ✅ FIX: Show current progress, don't confuse user
        val p = b.progressBar.progress
        b.progressText.text = "${p}s | Resumed"
    }

    private fun interruptMeasurement(reason: String, b: FragmentHeartRateBinding) {
        measurementInterrupted = true
        measurementTimer?.cancel()

        showFaceFeedback(
            b,
            "$reason\n\n⏸️ MEASUREMENT PAUSED\nReturn to position",
            Color.YELLOW
        )
        showToast("Measurement interrupted!")

        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = Runnable {
            if (_binding != null && measurementInterrupted) {
                restartMeasurement()
            }
        }
//        mainHandler.postDelayed(restartRunnable!!, 4000)
        mainHandler.postDelayed(restartRunnable!!, 1000)

    }

    private fun restartMeasurement() {
        _binding?.let { b ->
            measurementTimer?.cancel()
            resetAll()
            currentState = MeasurementState.DETECTING_FACE
            updateUIForState(b)

            showFaceFeedback(b, "❌ RESTARTED\nFace moved too much", Color.RED)
            showToast("Measurement restarted!")
        }
    }

    private fun updateFaceTracking(faceState: FaceState, b: FragmentHeartRateBinding) {
        when (faceState) {
            FaceState.VALID -> {
                consecutiveValidFrames++
                if (currentFaceState != FaceState.VALID) {
                    lastValidFaceTime = System.currentTimeMillis()
                }

                val timeStable = System.currentTimeMillis() - lastValidFaceTime
                if (currentState == MeasurementState.DETECTING_FACE &&
                    timeStable >= FACE_STABILITY_MS &&
                    consecutiveValidFrames >= REQUIRED_STABLE_FRAMES
                ) {
                    startCountdown(b)
                }
            }

            else -> {
                consecutiveValidFrames = 0
                lastValidFaceTime = 0L
                if (currentState == MeasurementState.MEASURING && !measurementInterrupted) {
                    showFaceFeedback(
                        b,
                        "⚠️ Face position changed\nReturn to position",
                        Color.YELLOW
                    )
                }
            }
        }
        currentFaceState = faceState
    }

    private fun startCountdown(b: FragmentHeartRateBinding) {
        currentState = MeasurementState.COUNTDOWN
        updateUIForState(b)

        countdownTimer?.cancel()
        countdownTimer = object : CountDownTimer(5000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                _binding?.let {
                    val seconds = (millisUntilFinished / 1000).toInt() + 1
                    it.countdownText.text = seconds.toString()
                }
            }

            override fun onFinish() {
                _binding?.let { startMeasurement(it) }
            }
        }.start()
    }

    // ✅ MODIFIED: Reset reference timestamp
    private fun startMeasurement(b: FragmentHeartRateBinding) {
        measurementStartMs = System.currentTimeMillis()
        measurementStartTsNs = 0L

        currentState = MeasurementState.MEASURING
        updateUIForState(b)

        heartRateProcessor?.reset()
        heartRateMeasurements.clear()
        lastDisplayedHR = 0
        measurementInterrupted = false
        measurementInvalidFrames = 0

        resetFpsTracking()

        Log.i(TAG, "MEASUREMENT_START -> buffers reset, fps reset, ts reset")


        // ✅ Total time = 35 seconds (5s warmup + 30s measurement)
        b.progressBar.max = 35

        measurementTimer?.cancel()
        measurementTimer = object : CountDownTimer(35000, 1000) {  // ❌ 35 seconds
            override fun onTick(millisUntilFinished: Long) {
                _binding?.let {
                    val totalElapsed = 35 - (millisUntilFinished / 1000).toInt()

                    // ✅ FIRST 5 SECONDS: Warmup
                    if (totalElapsed <= 5) {
                        it.progressBar.progress = 0
                        it.progressText.text = "Initializing..."
                    }
                    // ✅ AFTER 5 SECONDS: Actual measurement
                    else {
                        it.progressBar.progress = totalElapsed
                        it.progressText.text = "Measuring... ($totalElapsed/30)"
                    }
                }
            }

            override fun onFinish() {
                _binding?.let {
                    it.progressBar.progress = 35
                    it.progressText.text = "35/35 - Complete!"
                    showResult(it)
                }
            }
        }.start()
    }
//
//        measurementTimer?.cancel()
//        measurementTimer = object : CountDownTimer(30000, 1000) {
//            override fun onTick(millisUntilFinished: Long) {
//                _binding?.let {
//                    val elapsed = 30 - (millisUntilFinished / 1000).toInt()
//
//                    // ✅ FIRST 5 SECONDS: Show initializing, progress bar at 0
//                    if (elapsed <= 5) {
//                        it.progressBar.progress = 0
//                        it.progressText.text = "Initializing... (${5 - elapsed}s)"
//                    }
//                    // ✅ AFTER 5 SECONDS: Start progress from 0 to 25
//                    else {
//                        val measurementElapsed = elapsed - 5 // Subtract warmup seconds
//                        it.progressBar.progress = measurementElapsed
//                        it.progressText.text = "$measurementElapsed / 30 seconds"
//                    }
//                }
//            }
//
//            override fun onFinish() {
//                _binding?.let { showResult(it) }
//            }
//        }.start()
//    }


//    private fun startMeasurement(b: FragmentHeartRateBinding) {
//        measurementStartMs = System.currentTimeMillis()
//        measurementStartTsNs = 0L  // ✅ Reset reference point
//
//        currentState = MeasurementState.MEASURING
//        updateUIForState(b)
//
//        heartRateProcessor?.reset()
//        heartRateMeasurements.clear()
//        lastDisplayedHR = 0
//        measurementInterrupted = false
//        measurementInvalidFrames = 0
//
//        resetFpsTracking()
//
//        Log.i(TAG, "MEASUREMENT_START -> buffers reset, fps reset, ts reset")
//
//        measurementTimer?.cancel()
//        measurementTimer = object : CountDownTimer(30000, 1000) {
//            override fun onTick(millisUntilFinished: Long) {
//                _binding?.let {
//                    val elapsed = 30 - (millisUntilFinished / 1000).toInt()
//                    it.progressBar.progress = elapsed
//                    it.progressText.text = "$elapsed / 30 seconds"
//                }
//            }
//
//            override fun onFinish() {
//                _binding?.let { showResult(it) }
//            }
//        }.start()
//    }

    private fun updateHeartRateUI(
        result: HeartRateProcessor.HeartRateResult,
        b: FragmentHeartRateBinding
    ) {
        val newHR = result.heartRate.toInt()
        b.currentHRText.text = newHR.toString()
        lastDisplayedHR = newHR

        // ✅ Better color coding for actual confidence levels
        val color = when {
            result.confidence > 0.6f -> Color.GREEN       // Good
            result.confidence > 0.45f -> Color.YELLOW     // Fair
            result.confidence > 0.30f -> Color.parseColor("#FFA500")  // Weak but showing
            else -> Color.RED                             // Very poor
        }
        b.currentHRText.setTextColor(color)

        if (currentState == MeasurementState.MEASURING) {
            val progress = b.progressBar.progress
            val piText =
                if (result.perfusionIndex > 0) " | PI: ${"%.2f".format(result.perfusionIndex)}" else ""
            val confPercent = "${"%.0f".format(result.confidence * 100)}%"

            // ✅ Show actual values being measured
            b.progressText.text = "${progress}s | HR:${newHR} | Conf:${confPercent}$piText"

            Log.d(
                TAG,
                "UI_DISPLAY: progress=${progress}s hr=${newHR} conf=${confPercent} pi=${
                    result.perfusionIndex.format(2)
                }"
            )
        }
    }


    private fun showResult(b: FragmentHeartRateBinding) {
        currentState = MeasurementState.RESULT
        updateUIForState(b)

        restoreOriginalBrightness()

        val recent = heartRateMeasurements.takeLast(20) // Take more samples

        val finalHR = when {
            recent.size >= 8 -> {
                // Remove outliers using IQR method
                val sorted = recent.sorted()
                val q1Idx = (sorted.size * 0.25).toInt()
                val q3Idx = (sorted.size * 0.75).toInt()
                val q1 = sorted[q1Idx]
                val q3 = sorted[q3Idx]
                val iqr = q3 - q1

                // Filter outliers
                val filtered = sorted.filter { it >= q1 - 1.5f * iqr && it <= q3 + 1.5f * iqr }

                // Return median of filtered
                if (filtered.isNotEmpty()) {
                    filtered[filtered.size / 2].toInt()
                } else {
                    sorted[sorted.size / 2].toInt() // Fallback to median
                }
            }

            recent.size >= 3 -> {
                // Few samples: just use median
                val sorted = recent.sorted()
                sorted[sorted.size / 2].toInt()
            }

            lastCandidateHr > 0 -> lastCandidateHr.toInt()
            else -> lastDisplayedHR
        }

        b.finalHRText.text = finalHR.toString()
        b.confidenceText.text = "Measurements: ${heartRateMeasurements.size}"

        finishRunnable?.let { mainHandler.removeCallbacks(it) }
        finishRunnable = Runnable { if (isAdded) activity?.finish() }
        mainHandler.postDelayed(finishRunnable!!, 3000)
    }


    private fun resetFaceProgress() {
        consecutiveValidFrames = 0
        lastValidFaceTime = 0L
    }

    private fun resetFpsTracking() {
        lastProcessedFrameTsNs = 0L
        lastAcceptedFrameTsNs = 0L
        fpsEstimate = 6f

        winStartNs = 0L
        winFrames = 0
        sumDtNs = 0L
        minDtNs = Long.MAX_VALUE
        maxDtNs = 0L

        isFpsHealthy = true
        consecutiveUnhealthyWindows = 0
        consecutiveHealthyWindows = 0

        Log.d(TAG, "🔄 FPS tracking reset")
    }

    private fun resetAll() {
        heartRateProcessor?.reset()
        heartRateMeasurements.clear()
        lastDisplayedHR = 0
        resetFaceProgress()
        measurementInterrupted = false
        measurementInvalidFrames = 0
        currentFaceState = FaceState.NO_FACE
        isProcessingFrame = false
        resetFpsTracking()
    }

    private fun updateUIForState(b: FragmentHeartRateBinding) {
        b.countdownLayout.visibility =
            if (currentState == MeasurementState.COUNTDOWN) View.VISIBLE else View.GONE
        b.measurementLayout.visibility =
            if (currentState == MeasurementState.MEASURING) View.VISIBLE else View.GONE
        b.resultLayout.visibility =
            if (currentState == MeasurementState.RESULT) View.VISIBLE else View.GONE
        b.switchCameraButton.visibility =
            if (currentState == MeasurementState.DETECTING_FACE) View.VISIBLE else View.GONE
        b.infoText.visibility =
            if (currentState != MeasurementState.COUNTDOWN && currentState != MeasurementState.RESULT)
                View.VISIBLE else View.GONE

        if (currentState == MeasurementState.MEASURING) {
            b.progressBar.progress = 0
            b.progressText.text = "0 / 30 seconds"
            b.currentHRText.text = "--"
        }
    }

    private fun updateUIForState() {
        _binding?.let { updateUIForState(it) }
    }

    override fun onError(error: String, errorCode: Int) {
        activity?.runOnUiThread { if (isAdded) showToast(error) }
    }

    private fun acquireSafeBitmapCopy(): Bitmap? {
        return synchronized(bitmapLock) {
            val src = currentBitmap
            if (src == null || src.isRecycled) return@synchronized null
            try {
                src.copy(Bitmap.Config.ARGB_8888, false)
            } catch (t: Throwable) {
                Log.e(TAG, "Bitmap copy failed: ${t.message}")
                null
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    // ---------- Face validation helpers (same as your previous code) ----------
    private fun isFaceValidForMeasurement(
        result: FaceLandmarkerResult,
        foreheadPoly: List<PointF>,
        width: Int,
        height: Int
    ): Boolean {
        if (checkFacePosition(result, width, height) != FaceState.VALID) return false
        if (foreheadPoly.size < 3) return false
        val area = polygonArea(foreheadPoly)
        if (area < 1000f) return false
        return foreheadPoly.all { it.x in 0f..width.toFloat() && it.y in 0f..height.toFloat() }
    }

    private fun polygonArea(poly: List<PointF>): Float {
        if (poly.size < 3) return 0f
        var sum = 0f
        for (i in poly.indices) {
            val j = (i + 1) % poly.size
            sum += (poly[i].x * poly[j].y) - (poly[j].x * poly[i].y)
        }
        return kotlin.math.abs(sum) * 0.5f
    }

    private fun checkFacePosition(
        result: FaceLandmarkerResult,
        width: Int,
        height: Int
    ): FaceState {
        val landmarks = result.faceLandmarks().firstOrNull() ?: return FaceState.NO_FACE
        if (landmarks.isEmpty()) return FaceState.NO_FACE

        val xCoords = landmarks.map { it.x() }
        val yCoords = landmarks.map { it.y() }

        val minX = xCoords.minOrNull() ?: return FaceState.NO_FACE
        val maxX = xCoords.maxOrNull() ?: return FaceState.NO_FACE
        val minY = yCoords.minOrNull() ?: return FaceState.NO_FACE
        val maxY = yCoords.maxOrNull() ?: return FaceState.NO_FACE

        val faceWidth = maxX - minX
        val faceHeight = maxY - minY

        // ✅ STRICTER: Face size range kam karein
        if (faceWidth < 0.40f || faceHeight < 0.40f) return FaceState.TOO_FAR      // 0.35 se 0.40
        if (faceWidth > 0.65f || faceHeight > 0.65f) return FaceState.TOO_CLOSE    // 0.70 se 0.65

        val margin = 0.03f  // 0.05 se 0.03
        if (minX < margin || maxX > 1f - margin || minY < margin || maxY > 1f - margin) {
            return FaceState.NOT_CENTERED
        }

        val centerX = (minX + maxX) / 2f
        val centerY = (minY + maxY) / 2f

        if (kotlin.math.abs(centerX - 0.5f) > 0.10f || kotlin.math.abs(centerY - 0.5f) > 0.10f) {
            return FaceState.NOT_CENTERED  // 0.15 se 0.10
        }
        val leftEye = landmarks.getOrNull(33)
        val rightEye = landmarks.getOrNull(263)
        if (leftEye != null && rightEye != null) {
            val eyeDistance = kotlin.math.abs(rightEye.x() - leftEye.x())
            if (eyeDistance > 0.01f) {
                val tiltRatio = kotlin.math.abs(leftEye.y() - rightEye.y()) / eyeDistance
                if (tiltRatio > 0.12f) return FaceState.TILTED  // 0.18 se 0.12
            }
        }

        return FaceState.VALID
    }


    private fun detectFaceMovement(currentResult: FaceLandmarkerResult): Boolean {
        val landmarks = currentResult.faceLandmarks().firstOrNull() ?: return true

        val xCoords = landmarks.map { it.x() }
        val yCoords = landmarks.map { it.y() }

        val centerX = (xCoords.minOrNull()!! + xCoords.maxOrNull()!!) / 2f
        val centerY = (yCoords.minOrNull()!! + yCoords.maxOrNull()!!) / 2f

        val currentCenter = Pair(centerX, centerY)

        if (lastFaceCenter == null) {
            lastFaceCenter = currentCenter
            return false
        }

        val (lastX, lastY) = lastFaceCenter!!
        val movement = kotlin.math.sqrt(
            (centerX - lastX) * (centerX - lastX) +
                    (centerY - lastY) * (centerY - lastY)
        )

        lastFaceCenter = currentCenter

        // ✅ Agar movement threshold se zyada ho
        return movement > movementThreshold
    }

    private fun getFaceStateMessage(faceState: FaceState): String {
        return when (faceState) {
            FaceState.NO_FACE -> "❌ No face detected\nPosition face in camera"
            FaceState.TOO_FAR -> "📏 Move closer\nFace is too far"
            FaceState.TOO_CLOSE -> "📏 Move back\nFace is too close"
            FaceState.NOT_CENTERED -> "🎯 Center your face"
            FaceState.TILTED -> "↔️ Straighten head\nLook straight ahead"
            FaceState.VALID -> when (currentState) {
                MeasurementState.DETECTING_FACE -> "✓ Face detected\nHold still..."
                MeasurementState.MEASURING -> "✓ Measuring... Stay very still"
                else -> "✓ Good position"
            }
        }
    }

    private fun getMissingLandmarksWarning(foreheadPoly: List<PointF>): String {
        val area = polygonArea(foreheadPoly)
        return when {
            foreheadPoly.size < 3 -> "❌ FOREHEAD NOT DETECTED\nShow your forehead clearly"
            area < 1000f -> "❌ FOREHEAD ROI TOO SMALL\nMove slightly closer"
            else -> "❌ FACE POSITION CHANGED\nReturn to original position"
        } + "\n⚠️ Resetting in ${MEASUREMENT_INVALID_THRESHOLD - measurementInvalidFrames}"
    }

    private fun showFaceFeedback(b: FragmentHeartRateBinding, message: String, color: Int) {
        b.infoText.text = message
        b.infoText.setTextColor(color)
        b.infoText.setBackgroundColor(if (color == Color.GREEN) 0x2000FF00 else 0x40FF0000.toInt())
    }

    private fun logSkip(reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastSkipLogMs > 1200L) {
            Log.w(
                TAG,
                "SKIP: $reason state=$currentState fps=${fpsEstimate.format(2)} healthy=$isFpsHealthy"
            )
            lastSkipLogMs = now
        }
    }


    // Formatting helpers
    private fun Double.format(decimals: Int) = "%.${decimals}f".format(this)
    private fun Float.format(decimals: Int) = "%.${decimals}f".format(this)

    override fun onDestroyView() {

        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null

        finishRunnable?.let { mainHandler.removeCallbacks(it) }
        finishRunnable = null

        countdownTimer?.cancel()
        countdownTimer = null

        measurementTimer?.cancel()
        measurementTimer = null

        processingExecutor?.shutdownNow()
        processingExecutor = null

        cameraExecutor?.shutdownNow()
        cameraExecutor = null

        _binding = null
        super.onDestroyView()
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        cameraProvider = null
        camera = null

        try {
            faceDetectionHelper?.clearFaceLandmarker()
        } catch (_: Exception) {
        }
        faceDetectionHelper = null

        heartRateProcessor?.reset()
        heartRateProcessor = null

        synchronized(bitmapLock) {
            currentBitmap?.recycle()
            currentBitmap = null
        }

        binding.root.keepScreenOn = false

        processingExecutor?.shutdownNow()
        processingExecutor = null

        cameraExecutor?.shutdownNow()
        cameraExecutor = null

        _binding = null
        super.onDestroyView()
    }

    override fun onPause() {
        super.onPause()
        isProcessingFrame = true

        restoreOriginalBrightness()

    }

    override fun onResume() {
        super.onResume()
        isProcessingFrame = false

        requestWriteSettingsPermission() // ensure permission
        setMaxBrightnessIfAllowed()
    }
}

