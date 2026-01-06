package com.example.heartratemeasure

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.util.Log

class HeartRateProcessor {

    companion object {
        private const val TAG = "HeartRateProcessor"

        private const val MIN_HR = 45
        private const val MAX_HR = 180

        private const val MAX_FACE_MOVEMENT = 0.10f
        private const val LARGE_MOVEMENT_THRESHOLD = 0.12f
        private const val MOVEMENT_HISTORY_SIZE = 15
        private const val STABILITY_REQUIRED_FOR_CALC = 8
        private const val MOTION_REJECTION_THRESHOLD = 6

        private const val WINDOW_SIZE = 128
        private const val BUFFER_SIZE = 512

        private const val MIN_RGB_VALUE = 20f
        private const val MIN_PIXELS_REQUIRED = 100
        private const val CALCULATION_INTERVAL = 1300L

        private const val MIN_PEAK_RATIO = 1.15f

        private const val MIN_DYNAMIC_SR = 20.0f
        private const val MAX_DYNAMIC_SR = 35.0f


        private const val MIN_WINDOW_SECONDS = 6.0  // ✅ Was 4.0, now 6.0

        private const val SKIN_MIN_V = 0.25f
        private const val SKIN_MIN_S = 0.12f
        private const val SKIN_MAX_S = 0.80f
        private const val SKIN_MAX_H = 50f

        private const val MIN_SAMPLES_FOR_FFT = 30  //  CRITICAL: Was 40, now 30
    }

    private enum class HRState { INIT, CALIBRATING, STABLE, TRANSITIONING, UNRELIABLE, MOTION_DETECTED }
    private enum class MotionStatus { STABLE, SMALL_MOVEMENT, LARGE_MOVEMENT }

    private var hrState = HRState.INIT
    private var lastStableHR = 70f

    private var largeMovementCount = 0
    private var stableFrameCount = 0
    private val movementHistory = ArrayDeque<Float>(MOVEMENT_HISTORY_SIZE)
    private val facePositionHistory = ArrayDeque<Pair<Float, Float>>(MOVEMENT_HISTORY_SIZE)

    // ✅ ROI buffers + ONE timestamp buffer per ROI (PROFESSIONAL/CORRECT)
    private val foreheadR = ArrayDeque<Float>(BUFFER_SIZE)
    private val foreheadG = ArrayDeque<Float>(BUFFER_SIZE)
    private val foreheadB = ArrayDeque<Float>(BUFFER_SIZE)
    private val foreheadTs = ArrayDeque<Long>(BUFFER_SIZE)

    private val leftCheekR = ArrayDeque<Float>(BUFFER_SIZE)
    private val leftCheekG = ArrayDeque<Float>(BUFFER_SIZE)
    private val leftCheekB = ArrayDeque<Float>(BUFFER_SIZE)
    private val leftCheekTs = ArrayDeque<Long>(BUFFER_SIZE)

    private val rightCheekR = ArrayDeque<Float>(BUFFER_SIZE)
    private val rightCheekG = ArrayDeque<Float>(BUFFER_SIZE)
    private val rightCheekB = ArrayDeque<Float>(BUFFER_SIZE)
    private val rightCheekTs = ArrayDeque<Long>(BUFFER_SIZE)

    private var currentPI = 0f
    private var lastCalculationTime = 0L
    private var lastSanityCheckTime = 0L

    private var totalFrames = 0
    private var rejectedFrames = 0

    private val bpmHistory = ArrayDeque<Float>(15)
    private var signalCorruptedFlag = false

    private var measurementStartTimeMs = 0L
    private var isMeasurementStarted = false

    private val candHistory = ArrayDeque<Float>(8)
    private val confHistory = ArrayDeque<Float>(8)
    private var lastFinalHR = 70f

    data class RGBSignal(val red: Float, val green: Float, val blue: Float, val count: Int)

    data class HeartRateResult(
        val heartRate: Float,
        val confidence: Float,
        val status: String,
        val perfusionIndex: Float
    )

    data class FftPick(
        val bpm: Float,
        val peakRatio: Float,
        val peakBin: Int,
        val secondBin: Int
    )

    // =========================
    // ✅ UPDATED processFrame()
    // =========================
    fun processFrame(
        bitmap: Bitmap,
        timestampMs: Long,
        foreheadPolygon: List<PointF>,
        leftCheekPolygon: List<PointF>?,
        rightCheekPolygon: List<PointF>?,
        imageWidth: Int,
        imageHeight: Int
    ): HeartRateResult? {

        if (foreheadPolygon.size < 3) return null
        if (bitmap.isRecycled || bitmap.width < 2 || bitmap.height < 2) return null

        totalFrames++

        val now = System.currentTimeMillis()
        if (!isMeasurementStarted) {
            measurementStartTimeMs = now
            isMeasurementStarted = true
        }

        // ✅ FIXED: Reduced warmup from 4500ms to 2000ms
        val elapsed = now - measurementStartTimeMs
        if (elapsed < 2000L) return null

        // Motion gate
        val (cx, cy) = polygonCentroidNormalized(foreheadPolygon, imageWidth, imageHeight)
        val motionStatus = detectMotion(cx, cy)

        when (motionStatus) {
            MotionStatus.LARGE_MOVEMENT -> {
                largeMovementCount++
                rejectedFrames++
                stableFrameCount = 0
                if (largeMovementCount >= MOTION_REJECTION_THRESHOLD) {
                    triggerMotionReset()
                }
                return null
            }

            MotionStatus.SMALL_MOVEMENT -> {
                stableFrameCount = 0
                rejectedFrames++
                return null
            }

            MotionStatus.STABLE -> {
                stableFrameCount++
                largeMovementCount = 0
            }
        }

        // ✅ FIXED: Allow samples to accumulate faster (was 3, now 1)
        if (stableFrameCount < 1) return null

        // Extract forehead RGB
        val foreheadRGB = extractRegionRGB(bitmap, foreheadPolygon) ?: run {
            rejectedFrames++
            return null  // ✅ DON'T reset stableFrameCount here
        }

        addRoiSample(
            rBuf = foreheadR, gBuf = foreheadG, bBuf = foreheadB, tBuf = foreheadTs,
            rgb = foreheadRGB, timestampMs = timestampMs
        )

        // ✅ Cheeks (always try to add)
        leftCheekPolygon?.takeIf { it.size >= 3 }?.let { poly ->
            extractRegionRGB(bitmap, poly)?.let { rgb ->
                addRoiSample(leftCheekR, leftCheekG, leftCheekB, leftCheekTs, rgb, timestampMs)
            }
        }
        rightCheekPolygon?.takeIf { it.size >= 3 }?.let { poly ->
            extractRegionRGB(bitmap, poly)?.let { rgb ->
                addRoiSample(rightCheekR, rightCheekG, rightCheekB, rightCheekTs, rgb, timestampMs)
            }
        }

        // ✅ CRITICAL FIX: Check actual buffer size, NOT just time
        val enoughTimePassed = (now - lastCalculationTime) >= CALCULATION_INTERVAL
        val isStable = stableFrameCount >= STABILITY_REQUIRED_FOR_CALC

        val hasEnoughData = if (foreheadTs.size >= 2) {
            val spanMs = foreheadTs.last() - foreheadTs.first()
            spanMs >= 6500L   // ~6.5 seconds data
        } else false

        if (hasEnoughData && enoughTimePassed && isStable) {
            lastCalculationTime = now
            signalCorruptedFlag = false
            Log.d(
                TAG,
                "CALC_TRIGGER: span=${foreheadTs.last() - foreheadTs.first()}ms stable=$stableFrameCount"
            )
            return calculateHeartRateDynamic()
        }


        return null
    }


    private fun addRoiSample(
        rBuf: ArrayDeque<Float>,
        gBuf: ArrayDeque<Float>,
        bBuf: ArrayDeque<Float>,
        tBuf: ArrayDeque<Long>,
        rgb: RGBSignal,
        timestampMs: Long
    ) {
        rBuf.addLast(rgb.red)
        gBuf.addLast(rgb.green)
        bBuf.addLast(rgb.blue)
        tBuf.addLast(timestampMs)

        while (rBuf.size > BUFFER_SIZE) rBuf.removeFirst()
        while (gBuf.size > BUFFER_SIZE) gBuf.removeFirst()
        while (bBuf.size > BUFFER_SIZE) bBuf.removeFirst()
        while (tBuf.size > BUFFER_SIZE) tBuf.removeFirst()
    }

    // =======================================
    // ✅ Dynamic sample-rate estimation (PRO)
    // =======================================
    private fun estimateSampleRateHz(timestampsMs: List<Long>): Float {
        if (timestampsMs.size < 12) return 0f

        val dts = ArrayList<Long>(timestampsMs.size - 1)
        for (i in 1 until timestampsMs.size) {
            val dt = (timestampsMs[i] - timestampsMs[i - 1]).coerceAtLeast(1L)
            dts.add(dt)
        }
        dts.sort()

        // median dt (robust against jitter)
        val medianDtMs = dts[dts.size / 2].toFloat().coerceAtLeast(1f)
        val sr = (1000f / medianDtMs).coerceIn(MIN_DYNAMIC_SR, MAX_DYNAMIC_SR)

        return sr
    }

    // ✅ MODIFIED: Use resampling, NO sampleRate parameter
    // ==========================================

    // ✅ FIXED: Lower minimum, realistic window
    private fun resampleUniform(
        values: List<Float>,
        timestamps: List<Long>,
        targetSr: Float
    ): FloatArray {
        if (values.size < 15) {  // ✅ Was 20, now 15
            Log.w(TAG, "RESAMPLE_SKIP: too few samples (${values.size})")
            return FloatArray(0)
        }
        if (timestamps.size != values.size) {
            Log.e(TAG, "RESAMPLE_FAIL: size mismatch values=${values.size} ts=${timestamps.size}")
            return FloatArray(0)
        }

        val startMs = timestamps.first().toDouble()
        val endMs = timestamps.last().toDouble()
        val durationMs = endMs - startMs

        // ✅ CRITICAL: More realistic minimum window
        if (durationMs < MIN_WINDOW_SECONDS * 1000.0) {
            Log.w(TAG, "RESAMPLE_SKIP: duration too short (${"%.2f".format(durationMs / 1000.0)}s)")
            return FloatArray(0)
        }

        val intervalMs = (1000.0 / targetSr.toDouble()).coerceAtLeast(1.0)
        val numSamples = kotlin.math.floor(durationMs / intervalMs).toInt() + 1

        // ✅ CRITICAL FIX: Lower threshold from 40 to 30
        if (numSamples < MIN_SAMPLES_FOR_FFT) {
            Log.w(
                TAG,
                "RESAMPLE_SKIP: too few output samples ($numSamples) need=$MIN_SAMPLES_FOR_FFT"
            )
            return FloatArray(0)
        }

        val out = FloatArray(numSamples)
        var srcIdx = 0

        for (i in 0 until numSamples) {
            val t = startMs + i * intervalMs

            while (srcIdx < timestamps.size - 2 && timestamps[srcIdx + 1].toDouble() < t) {
                srcIdx++
            }

            val t0 = timestamps[srcIdx].toDouble()
            val v0 = values[srcIdx]
            val t1 = timestamps[srcIdx + 1].toDouble()
            val v1 = values[srcIdx + 1]

            val alpha = if (t1 > t0) ((t - t0) / (t1 - t0)).coerceIn(0.0, 1.0) else 0.0
            out[i] = (v0 + (v1 - v0) * alpha.toFloat())
        }

        return out
    }


    // ==========================================
    // ✅ UPDATED calculateHeartRateDynamic()
    // ==========================================

    // ✅ FIXED: Complete calculateHeartRateDynamic()
    private fun calculateHeartRateDynamic(): HeartRateResult {

        // ✅ Take 7 seconds window with 35 minimum samples
        val (fR, tsWin) = takeLastSeconds(
            foreheadR, foreheadTs,
            seconds = 7.0,  // ✅ Was 6.0, now 7.0
            minSamples = 35
        )
        val fG = takeLastSeconds(foreheadG, foreheadTs, seconds = 7.0, minSamples = 35).first
        val fB = takeLastSeconds(foreheadB, foreheadTs, seconds = 7.0, minSamples = 35).first

        Log.d(TAG, "CALC_START: forehead samples=${tsWin.size} total_buf=${foreheadTs.size}")

        if (tsWin.size < 35) {  // ✅ Was 40, now 35
            Log.d(TAG, "CALC_SKIP: insufficient samples (${tsWin.size})")
            return HeartRateResult(-1f, 0.20f, "Buffering...", 0f)
        }

        val sr = estimateSampleRateHz(tsWin)
        if (sr < MIN_DYNAMIC_SR) {
            Log.w(TAG, "CALC_SKIP: SR too low (${"%.2f".format(sr)} Hz)")
            return HeartRateResult(-1f, 0.25f, "Low frame rate", 0f)
        }

        Log.d(TAG, "CALC_SR: ${"%.2f".format(sr)} Hz from ${tsWin.size} samples")

        val rF = resampleUniform(fR, tsWin, sr)
        val gF = resampleUniform(fG, tsWin, sr)
        val bF = resampleUniform(fB, tsWin, sr)

        if (rF.size < MIN_SAMPLES_FOR_FFT || gF.size < MIN_SAMPLES_FOR_FFT || bF.size < MIN_SAMPLES_FOR_FFT) {
            Log.w(TAG, "RESAMPLE_FAIL forehead size=${rF.size} sr=${"%.2f".format(sr)}")
            return HeartRateResult(-1f, 0.25f, "Buffering...", 0f)
        }

        Log.d(TAG, "RESAMPLE_OK: forehead ${rF.size} samples @ ${"%.2f".format(sr)} Hz")

        val signals = mutableListOf<FloatArray>()
        computeCHROM(rF, gF, bF)?.let {
            signals.add(it)
            Log.d(TAG, "CHROM_OK: forehead signal length=${it.size}")
        }

        // ✅ Cheeks (SAME 7 seconds, 35 minimum)
        val (lR, tsL) = takeLastSeconds(leftCheekR, leftCheekTs, seconds = 7.0, minSamples = 35)
        val lG = takeLastSeconds(leftCheekG, leftCheekTs, seconds = 7.0, minSamples = 35).first
        val lB = takeLastSeconds(leftCheekB, leftCheekTs, seconds = 7.0, minSamples = 35).first

        if (tsL.size >= 35) {
            val srL = estimateSampleRateHz(tsL).takeIf { it >= MIN_DYNAMIC_SR } ?: sr
            val rL = resampleUniform(lR, tsL, srL)
            val gL = resampleUniform(lG, tsL, srL)
            val bL = resampleUniform(lB, tsL, srL)

            if (rL.size >= MIN_SAMPLES_FOR_FFT && gL.size >= MIN_SAMPLES_FOR_FFT && bL.size >= MIN_SAMPLES_FOR_FFT) {
                computeCHROM(rL, gL, bL)?.let {
                    signals.add(it)
                    Log.d(TAG, "CHROM_OK: left cheek signal length=${it.size}")
                }
            } else {
                Log.d(TAG, "LEFT_RESAMPLE_FAIL: n=${rL.size} srL=${"%.2f".format(srL)}")
            }
        }

        val (rRraw, tsR) = takeLastSeconds(
            rightCheekR,
            rightCheekTs,
            seconds = 7.0,
            minSamples = 35
        )
        val rGraw = takeLastSeconds(rightCheekG, rightCheekTs, seconds = 7.0, minSamples = 35).first
        val rBraw = takeLastSeconds(rightCheekB, rightCheekTs, seconds = 7.0, minSamples = 35).first

        if (tsR.size >= 35) {
            val srR = estimateSampleRateHz(tsR).takeIf { it >= MIN_DYNAMIC_SR } ?: sr
            val rR = resampleUniform(rRraw, tsR, srR)
            val gR = resampleUniform(rGraw, tsR, srR)
            val bR = resampleUniform(rBraw, tsR, srR)

            if (rR.size >= MIN_SAMPLES_FOR_FFT && gR.size >= MIN_SAMPLES_FOR_FFT && bR.size >= MIN_SAMPLES_FOR_FFT) {
                computeCHROM(rR, gR, bR)?.let {
                    signals.add(it)
                    Log.d(TAG, "CHROM_OK: right cheek signal length=${it.size}")
                }
            } else {
                Log.d(TAG, "RIGHT_RESAMPLE_FAIL: n=${rR.size} srR=${"%.2f".format(srR)}")
            }
        }

        if (signals.isEmpty()) {
            Log.w(TAG, "NO_SIGNALS: all CHROM failed")
            return HeartRateResult(lastStableHR, 0.25f, "Weak signal", 0f)
        }

        Log.d(TAG, "FUSE: combining ${signals.size} signals")
        val fusedSignal = fuseSignals(signals)
        currentPI = calculatePI(gF)

        val detrended = detrendLinear(fusedSignal)
        val filtered = bandpassFilter(detrended, sr, 0.7f, 4.0f)

        val pick = findHeartRateFFT(filtered, sr)
        var candidate = pick.bpm.coerceIn(MIN_HR.toFloat(), MAX_HR.toFloat())
        candidate = applyHarmonicCorrection(filtered, sr, candidate)

        val snr = calculateSNR(filtered)
        val purity = calculateSpectralPurity(filtered, sr, candidate)
        val motionQuality = 1f - (rejectedFrames.toFloat() / kotlin.math.max(totalFrames, 1))

        val sizeL = tsL.size.takeIf { it > 0 } ?: tsWin.size
        val sizeR = tsR.size.takeIf { it > 0 } ?: tsWin.size
        val effectiveSize = minOf(tsWin.size, sizeL, sizeR)

        var confidence = calculateConfidence(snr, purity, effectiveSize, motionQuality, currentPI)

        val ratioBonus = ((pick.peakRatio - MIN_PEAK_RATIO) / 1.0f).coerceIn(0f, 0.15f)
        confidence = (confidence + ratioBonus).coerceIn(0f, 1f)

        Log.d(
            TAG,
            "HR_RESULT: bpm=${"%.1f".format(candidate)} sr=${"%.2f".format(sr)} " +
                    "n=${filtered.size} snr=${"%.2f".format(snr)} purity=${"%.2f".format(purity)} " +
                    "pi=${"%.2f".format(currentPI)} ratio=${"%.2f".format(pick.peakRatio)} " +
                    "conf=${"%.2f".format(confidence)}"
        )

        // ✅ Quality gates
        if (pick.peakRatio < 1.15f) {
            return HeartRateResult(candidate, confidence * 0.90f, "Weak peak", currentPI)
        }
        if (snr < 5.0f) {
            return HeartRateResult(candidate, confidence * 0.85f, "Noisy signal", currentPI)
        }
        if (currentPI < 0.6f) {
            return HeartRateResult(candidate, confidence * 0.90f, "Weak pulse", currentPI)
        }
        if (purity < 0.45f) {
            return HeartRateResult(candidate, confidence * 0.92f, "Noisy spectrum", currentPI)
        }

        val stable = finalizeHR(candidate, confidence)
        val finalHR = stable ?: candidate
        val status = if (stable != null) "✅ Stable" else "Measuring..."

        Log.i(
            TAG,
            "✅ FINAL: ${finalHR.toInt()} BPM conf=${"%.2f".format(confidence)} status=$status"
        )

        return HeartRateResult(finalHR, confidence, status, currentPI)
    }

    private fun finalizeHR(candidate: Float, confidence: Float): Float? {
        // ✅ FIXED: Lower confidence threshold (was 0.35, now 0.30)
        if (confidence < 0.25f) {
            Log.d(TAG, "FINALIZE_SKIP: conf too low (${"%.2f".format(confidence)})")
            return null
        }

        pushHistory(candHistory, candidate, 8)
        pushHistory(confHistory, confidence, 8)

        // ✅ FIXED: Allow finalization sooner (was 5, now 3)
        if (candHistory.size < 3) {
            Log.d(TAG, "FINALIZE_SKIP: need more history (${candHistory.size}/3)")
            return null
        }

        val last5 = candHistory.takeLast(kotlin.math.min(5, candHistory.size))
        val med = median(last5)
        val maxDev = last5.maxOf { kotlin.math.abs(it - med) }

        // ✅ FIXED: More lenient deviation (was 8f, now 10f)
        if (maxDev > 10f) {
            Log.d(TAG, "FINALIZE_SKIP: high deviation (${"%.1f".format(maxDev)} BPM)")
            return null
        }

        // ✅ Smooth update with slower convergence
        lastFinalHR = lastFinalHR * 0.70f + med * 0.30f  // ✅ Was 0.75/0.25, now 0.70/0.30
        Log.i(
            TAG,
            "✅ FINALIZED: ${lastFinalHR.toInt()} BPM (median=${"%.1f".format(med)} dev=${
                "%.1f".format(maxDev)
            })"
        )
        return lastFinalHR
    }


    private fun pushHistory(q: ArrayDeque<Float>, v: Float, max: Int) {
        q.addLast(v)
        while (q.size > max) q.removeFirst()
    }

    private fun median(list: List<Float>): Float {
        val s = list.sorted()
        return s[s.size / 2]
    }

    private fun detectMotion(x: Float, y: Float): MotionStatus {
        facePositionHistory.add(Pair(x, y))
        if (facePositionHistory.size > MOVEMENT_HISTORY_SIZE) facePositionHistory.removeFirst()
        if (facePositionHistory.size < 5) return MotionStatus.STABLE

        val recent = facePositionHistory.takeLast(5)
        val avgX = recent.sumOf { it.first.toDouble() }.toFloat() / recent.size
        val avgY = recent.sumOf { it.second.toDouble() }.toFloat() / recent.size

        val dx = kotlin.math.abs(x - avgX)
        val dy = kotlin.math.abs(y - avgY)
        val movement = kotlin.math.sqrt(dx * dx + dy * dy)

        movementHistory.add(movement)
        if (movementHistory.size > 10) movementHistory.removeFirst()

        return when {
            movement > LARGE_MOVEMENT_THRESHOLD -> MotionStatus.LARGE_MOVEMENT
            movement > MAX_FACE_MOVEMENT -> MotionStatus.SMALL_MOVEMENT
            else -> MotionStatus.STABLE
        }
    }

    // ✅ FIXED FFT: uses Nyquist-only bins + correct freqRes
    private fun findHeartRateFFT(signal: FloatArray, sampleRate: Float): FftPick {
        if (signal.size < 64) {
            val est = getBestEstimate()
            return FftPick(est, 1f, -1, -1)
        }

        val windowed = applyHanningWindow(signal)

        val n = windowed.size
        val fftSize = nextPowerOfTwo(n)
        val fft = computeFFT(windowed, fftSize)

        // ✅ ONLY use [0 .. fftSize/2] bins
        val half = fftSize / 2
        val power = FloatArray(half + 1) { k ->
            val re = fft[k * 2]
            val im = fft[k * 2 + 1]
            re * re + im * im
        }

        val smoothed = smoothSpectrum(power, 3)

        val freqRes = sampleRate / fftSize.toFloat()
        val minBin = kotlin.math.max(1, ((MIN_HR / 60f) / freqRes).toInt())
        val maxBin = kotlin.math.min(smoothed.size - 1, ((MAX_HR / 60f) / freqRes).toInt())
        if (minBin >= maxBin) {
            val est = getBestEstimate()
            return FftPick(est, 1f, -1, -1)
        }

        var peakBin = minBin
        var peakPower = 0f
        for (k in minBin..maxBin) {
            val p = smoothed[k]
            if (p > peakPower) {
                peakPower = p
                peakBin = k
            }
        }

        var secondBin = -1
        var secondPower = 0f
        for (k in minBin..maxBin) {
            if (k == peakBin) continue
            val p = smoothed[k]
            if (p > secondPower) {
                secondPower = p
                secondBin = k
            }
        }

        val ratio = if (secondPower > 1e-9f) peakPower / secondPower else 999f
        val bpm = (peakBin * freqRes * 60f).coerceIn(MIN_HR.toFloat(), MAX_HR.toFloat())

        return FftPick(bpm, ratio, peakBin, secondBin)
    }

    // ✅ FIX spectral purity uses fftSize too
    private fun calculateSpectralPurity(signal: FloatArray, sampleRate: Float, bpm: Float): Float {
        if (signal.size < 64) return 0f
        val windowed = applyHanningWindow(signal)

        val n = windowed.size
        val fftSize = nextPowerOfTwo(n)
        val fft = computeFFT(windowed, fftSize)
        val half = fftSize / 2

        val power = FloatArray(half + 1) { k ->
            val re = fft[k * 2]
            val im = fft[k * 2 + 1]
            re * re + im * im
        }

        val freqRes = sampleRate / fftSize.toFloat()
        val targetBin = ((bpm / 60f) / freqRes).toInt().coerceIn(1, half - 1)

        val targetPower = power[targetBin - 1] + power[targetBin] + power[targetBin + 1]
        val total = power.sum().coerceAtLeast(1e-6f)

        return ((targetPower / total) * 3f).coerceIn(0f, 1f)
    }

    private fun computeFFT(signal: FloatArray, fftSize: Int): FloatArray {
        val data = FloatArray(fftSize * 2)
        for (i in signal.indices) {
            data[i * 2] = signal[i]
            data[i * 2 + 1] = 0f
        }
        fftInPlace(data, fftSize)
        return data
    }

    // ---------- rest of your helpers (unchanged) ----------
    private fun calculatePI(signal: FloatArray): Float {
        if (signal.isEmpty()) return 0f
        val dc = signal.average().toFloat()
        if (dc == 0f) return 0f
        val maxV = signal.maxOrNull() ?: 0f
        val minV = signal.minOrNull() ?: 0f
        val ac = maxV - minV
        return ((ac / kotlin.math.abs(dc)) * 100f).coerceIn(0f, 20f)
    }

    private fun fuseSignals(signals: List<FloatArray>): FloatArray {
        if (signals.isEmpty()) return FloatArray(0)
        if (signals.size == 1) return signals[0]
        val n = signals[0].size
        val out = FloatArray(n)
        val weights = when (signals.size) {
            2 -> floatArrayOf(0.65f, 0.35f)
            else -> floatArrayOf(0.55f, 0.25f, 0.20f)
        }
        for (i in 0 until n) {
            var sum = 0f
            for (j in signals.indices) sum += signals[j][i] * weights.getOrElse(j) { 0.15f }
            out[i] = sum
        }
        return out
    }

    private fun calculateSNR(signal: FloatArray): Float {
        if (signal.isEmpty()) return 0f
        val signalPower = signal.map { it * it }.average().toFloat()
        val diffs = FloatArray(signal.size - 1) { i -> signal[i + 1] - signal[i] }
        val noisePower = diffs.map { it * it }.average().toFloat()
        return if (noisePower > 0f) (10f * kotlin.math.log10(signalPower / noisePower)) else 20f
    }

    private fun calculateConfidence(
        snr: Float,
        spectralPurity: Float,
        bufferSize: Int,
        motionQuality: Float,
        pi: Float
    ): Float {
        // ✅ FIXED: Use weighted average, NOT multiplication
        val snrScore = ((snr - 3f) / 12f).coerceIn(0f, 1f)      // 3-15 dB range
        val purityScore = spectralPurity.coerceIn(0f, 1f)
        val piScore = ((pi - 0.5f) / 2.0f).coerceIn(0f, 1f)     // 0.5-2.5 range
        val motionScore = motionQuality.coerceIn(0f, 1f)
        val bufferScore = (bufferSize.toFloat() / 200f).coerceIn(0f, 1f)

        // Weighted average (not multiplication!)
        val baseConf = (snrScore * 0.30f) + (purityScore * 0.25f) + (piScore * 0.20f) +
                (motionScore * 0.15f) + (bufferScore * 0.10f)

        return baseConf.coerceIn(0f, 1f)
    }


    private fun computeCHROM(r: FloatArray, g: FloatArray, b: FloatArray): FloatArray? {
        val n = r.size
        if (n < 32) return null
        val rMean = r.average().toFloat()
        val gMean = g.average().toFloat()
        val bMean = b.average().toFloat()
        if (rMean < MIN_RGB_VALUE || gMean < MIN_RGB_VALUE || bMean < MIN_RGB_VALUE) return null

        val rN = FloatArray(n) { r[it] / rMean }
        val gN = FloatArray(n) { g[it] / gMean }
        val bN = FloatArray(n) { b[it] / bMean }

        val x = FloatArray(n) { i -> 1.5f * gN[i] - 1.0f * rN[i] - 0.5f * bN[i] }
        val y = FloatArray(n) { i -> 0.8f * rN[i] - 0.8f * bN[i] }

        val stdX = calculateStdDev(x)
        val stdY = calculateStdDev(y)
        val alpha = if (stdY > 1e-6f) stdX / stdY else 1f

        return FloatArray(n) { i -> x[i] - alpha * y[i] }
    }

    private fun detrendLinear(signal: FloatArray): FloatArray {
        val n = signal.size
        if (n < 2) return signal
        val xMean = (n - 1) / 2f
        val yMean = signal.average().toFloat()
        var num = 0f
        var den = 0f
        for (i in signal.indices) {
            val x = i.toFloat()
            num += (x - xMean) * (signal[i] - yMean)
            den += (x - xMean) * (x - xMean)
        }
        val slope = if (den != 0f) num / den else 0f
        val intercept = yMean - slope * xMean
        return FloatArray(n) { i -> signal[i] - (slope * i + intercept) }
    }

    private fun bandpassFilter(
        signal: FloatArray,
        sampleRate: Float,
        lowCutoff: Float,
        highCutoff: Float
    ): FloatArray {
        val lowWindow = (sampleRate / highCutoff * 2).toInt().coerceAtLeast(1)
        val highWindow = (sampleRate / lowCutoff * 2).toInt().coerceAtLeast(1)
        val highPass = movingAverage(signal, lowWindow)
        val lowFreq = movingAverage(highPass, highWindow)
        return FloatArray(signal.size) { i -> highPass[i] - lowFreq[i] }
    }

    private fun movingAverage(signal: FloatArray, windowSize: Int): FloatArray {
        if (windowSize <= 1) return signal.copyOf()
        val out = FloatArray(signal.size)
        val half = windowSize / 2
        for (i in signal.indices) {
            var sum = 0f
            var weightSum = 0f
            val sigma = (half / 3f).coerceAtLeast(1f)
            for (j in kotlin.math.max(0, i - half)..kotlin.math.min(signal.size - 1, i + half)) {
                val distance = kotlin.math.abs(i - j).toFloat()
                val weight = kotlin.math.exp(-distance * distance / (2f * sigma * sigma))
                sum += signal[j] * weight
                weightSum += weight
            }
            out[i] = sum / weightSum
        }
        return out
    }

    private fun applyHanningWindow(signal: FloatArray): FloatArray {
        val n = signal.size
        return FloatArray(n) { i ->
            val w = 0.5f * (1f - kotlin.math.cos(2 * Math.PI.toFloat() * i / (n - 1)))
            signal[i] * w
        }
    }

    private fun smoothSpectrum(spectrum: FloatArray, windowSize: Int): FloatArray {
        val out = FloatArray(spectrum.size)
        val half = windowSize / 2
        for (i in spectrum.indices) {
            var sum = 0f
            var count = 0
            for (j in kotlin.math.max(0, i - half)..kotlin.math.min(spectrum.size - 1, i + half)) {
                sum += spectrum[j]
                count++
            }
            out[i] = sum / count
        }
        return out
    }

    private fun fftInPlace(data: FloatArray, n: Int) {
        var j = 0
        for (i in 0 until n) {
            if (i < j) {
                var tmp = data[i * 2]
                data[i * 2] = data[j * 2]
                data[j * 2] = tmp
                tmp = data[i * 2 + 1]
                data[i * 2 + 1] = data[j * 2 + 1]
                data[j * 2 + 1] = tmp
            }
            var m = n / 2
            while (m >= 1 && j >= m) {
                j -= m; m /= 2
            }
            j += m
        }

        var mmax = 1
        while (mmax < n) {
            val step = mmax * 2
            val theta = (-Math.PI / mmax).toFloat()
            for (m in 0 until mmax) {
                val wr = kotlin.math.cos(theta * m)
                val wi = kotlin.math.sin(theta * m)
                var i = m
                while (i < n) {
                    val jj = i + mmax
                    val re = data[jj * 2]
                    val im = data[jj * 2 + 1]
                    val tre = (wr * re - wi * im).toFloat()
                    val tim = (wr * im + wi * re).toFloat()
                    data[jj * 2] = data[i * 2] - tre
                    data[jj * 2 + 1] = data[i * 2 + 1] - tim
                    data[i * 2] += tre
                    data[i * 2 + 1] += tim
                    i += step
                }
            }
            mmax = step
        }
    }

    // ✅ FIXED: This function was returning wrong indices!
// ✅ FIXED: Take last N seconds OR minimum count (whichever is MORE)
// ✅ FIXED: Better takeLastSeconds with realistic window
    private fun <T> takeLastSeconds(
        values: ArrayDeque<T>,
        times: ArrayDeque<Long>,
        seconds: Double,
        minSamples: Int = 35  // ✅ Was 40, now 35
    ): Pair<List<T>, List<Long>> {
        if (values.isEmpty() || times.isEmpty()) return Pair(emptyList(), emptyList())
        if (values.size != times.size) {
            Log.e(TAG, "SIZE_MISMATCH: values=${values.size} times=${times.size}")
            return Pair(emptyList(), emptyList())
        }

        val tList = times.toList()
        val vList = values.toList()

        val end = tList.last()
        val start = (end - (seconds * 1000.0)).toLong()

        var idx = 0
        while (idx < tList.size && tList[idx] < start) idx++

        val timeWindowSize = tList.size - idx

        // ✅ Use whichever gives MORE samples
        val finalIdx = if (timeWindowSize >= minSamples) {
            idx
        } else {
            (tList.size - minSamples).coerceAtLeast(0)
        }

        val resultTimes = tList.subList(finalIdx, tList.size)
        val resultValues = vList.subList(finalIdx, vList.size)

        val actualSpan = if (resultTimes.size > 1) {
            (resultTimes.last() - resultTimes.first()) / 1000.0
        } else 0.0

        Log.d(
            TAG, "TAKE_LAST: requested=${seconds}s min=$minSamples total=${tList.size} " +
                    "selected=${resultTimes.size} span=${"%.2f".format(actualSpan)}s"
        )

        return Pair(resultValues, resultTimes)
    }

    private fun nextPowerOfTwo(n: Int): Int {
        var p = 1
        while (p < n) p *= 2
        return p
    }

    private fun calculateStdDev(values: FloatArray): Float {
        if (values.isEmpty()) return 0f
        val mean = values.average().toFloat()
        val variance = values.map { (it - mean) * (it - mean) }.average().toFloat()
        return kotlin.math.sqrt(variance)
    }

    private fun addToBuffer(buffer: ArrayDeque<Float>, value: Float) {
        buffer.add(value)
        if (buffer.size > BUFFER_SIZE) buffer.removeFirst()
    }

    private fun polygonCentroidNormalized(poly: List<PointF>, w: Int, h: Int): Pair<Float, Float> {
        val cx = poly.map { it.x }.average().toFloat() / kotlin.math.max(w, 1)
        val cy = poly.map { it.y }.average().toFloat() / kotlin.math.max(h, 1)
        return Pair(cx.coerceIn(0f, 1f), cy.coerceIn(0f, 1f))
    }

    private fun getBestEstimate(): Float = bpmHistory.lastOrNull() ?: lastFinalHR

    private fun applyHarmonicCorrection(signal: FloatArray, sr: Float, bpm: Float): Float {
        // Try 2x or 0.5x if within HR range
        val half = (bpm / 2f)
        val dbl = (bpm * 2f)

        val baseScore = powerAtBpm(signal, sr, bpm)
        val halfScore = if (half >= MIN_HR) powerAtBpm(signal, sr, half) else -1f
        val dblScore = if (dbl <= MAX_HR) powerAtBpm(signal, sr, dbl) else -1f

        // Switch only if clearly better (avoid jitter)
        return when {
            dblScore > baseScore * 1.15f -> dbl
            halfScore > baseScore * 1.15f -> half
            else -> bpm
        }
    }

    // Rough "power around bpm" using FFT spectrum (re-using your FFT infra)
    private fun powerAtBpm(signal: FloatArray, sampleRate: Float, bpm: Float): Float {
        if (signal.size < 64) return 0f
        val windowed = applyHanningWindow(signal)
        val fftSize = nextPowerOfTwo(windowed.size)
        val fft = computeFFT(windowed, fftSize)
        val half = fftSize / 2

        val power = FloatArray(half + 1) { k ->
            val re = fft[k * 2]
            val im = fft[k * 2 + 1]
            re * re + im * im
        }

        val freqRes = sampleRate / fftSize.toFloat()
        val bin = ((bpm / 60f) / freqRes).toInt().coerceIn(1, half - 1)

        // sum small neighborhood
        return (power[bin - 1] + power[bin] + power[bin + 1])
    }

    // =========================
    // ✅ FIX reset() and buffers
    // =========================
    private fun clearAllBuffers() {
        foreheadR.clear(); foreheadG.clear(); foreheadB.clear(); foreheadTs.clear()
        leftCheekR.clear(); leftCheekG.clear(); leftCheekB.clear(); leftCheekTs.clear()
        rightCheekR.clear(); rightCheekG.clear(); rightCheekB.clear(); rightCheekTs.clear()
    }

    fun reset() {
        clearAllBuffers()
        facePositionHistory.clear()
        movementHistory.clear()
        bpmHistory.clear()

        lastCalculationTime = 0L
        lastSanityCheckTime = 0L
        totalFrames = 0
        rejectedFrames = 0
        currentPI = 0f

        hrState = HRState.INIT
        lastStableHR = 70f

        largeMovementCount = 0
        stableFrameCount = 0
        signalCorruptedFlag = false

        measurementStartTimeMs = 0L
        isMeasurementStarted = false

        candHistory.clear()
        confHistory.clear()
        lastFinalHR = 70f
    }

    private fun triggerMotionReset() {
        Log.i(TAG, "Motion reset - clearing buffers")
        clearAllBuffers()
        facePositionHistory.clear()
        movementHistory.clear()

        largeMovementCount = 0
        stableFrameCount = 0
        totalFrames = 0
        rejectedFrames = 0
        currentPI = 0f
        bpmHistory.clear()
        lastCalculationTime = 0L
        signalCorruptedFlag = true
        hrState = HRState.MOTION_DETECTED
        lastFinalHR = lastStableHR
        candHistory.clear()
        confHistory.clear()
    }


    private fun extractRegionRGB(bitmap: Bitmap, polygon: List<PointF>): RGBSignal? {
        if (polygon.size < 3) return null
        if (bitmap.isRecycled || bitmap.width <= 1 || bitmap.height <= 1) return null

        val bw = bitmap.width
        val bh = bitmap.height

        // Bounding box (float)
        val minXf = polygon.minOf { it.x }
        val maxXf = polygon.maxOf { it.x }
        val minYf = polygon.minOf { it.y }
        val maxYf = polygon.maxOf { it.y }

        // Completely outside
        if (maxXf < 0f || maxYf < 0f || minXf >= bw.toFloat() || minYf >= bh.toFloat()) {
            if (totalFrames % 20 == 0) {
                Log.d(
                    TAG,
                    "ROI_SKIP(outside): min=($minXf,$minYf) max=($maxXf,$maxYf) bmp=${bw}x${bh}"
                )
            }
            return null
        }

        // Clamp to bitmap bounds
        val minX = minXf.toInt().coerceIn(0, bw - 1)
        val maxX = maxXf.toInt().coerceIn(0, bw - 1)
        val minY = minYf.toInt().coerceIn(0, bh - 1)
        val maxY = maxYf.toInt().coerceIn(0, bh - 1)

        val w = (maxX - minX + 1)
        val h = (maxY - minY + 1)

        // Minimum ROI size
        if (w < 12 || h < 12) {
            if (totalFrames % 20 == 0) Log.d(TAG, "ROI_SKIP(small): box=${w}x${h}")
            return null
        }

        // Extra safety (should be OK after coerceIn, but keep it)
        if (minX + w > bw || minY + h > bh) {
            if (totalFrames % 20 == 0) {
                Log.d(TAG, "ROI_SKIP(bounds): min=($minX,$minY) box=${w}x${h} bmp=${bw}x${bh}")
            }
            return null
        }

        // Get pixels
        val pixels = IntArray(w * h)
        try {
            bitmap.getPixels(pixels, 0, w, minX, minY, w, h)
        } catch (t: Throwable) {
            Log.e(TAG, "getPixels failed: ${t.message}")
            return null
        }

        // Polygon shifted into local crop coordinates
        val localPoly = polygon.map { p -> PointF(p.x - minX, p.y - minY) }

        fun isInside(x: Float, y: Float): Boolean {
            var inside = false
            var j = localPoly.size - 1
            for (i in localPoly.indices) {
                val xi = localPoly[i].x
                val yi = localPoly[i].y
                val xj = localPoly[j].x
                val yj = localPoly[j].y

                val denom = (yj - yi).coerceAtLeast(1e-6f)
                val intersect =
                    ((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / denom + xi)

                if (intersect) inside = !inside
                j = i
            }
            return inside
        }

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0

        val step = 3 //2
        val hsv = FloatArray(3)

        var yy = 0
        while (yy < h) {
            var xx = 0
            while (xx < w) {
                if (isInside(xx.toFloat(), yy.toFloat())) {
                    val px = pixels[yy * w + xx]
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = (px) and 0xFF

                    Color.RGBToHSV(r, g, b, hsv)
                    val H = hsv[0]
                    val S = hsv[1]
                    val V = hsv[2]

                    val isSkinLike =
                        V >= SKIN_MIN_V &&
                                S >= SKIN_MIN_S && S <= SKIN_MAX_S &&
                                (H <= SKIN_MAX_H || H >= 300f)

                    if (isSkinLike) {
                        sumR += r
                        sumG += g
                        sumB += b
                        count++
                    }
                }
                xx += step
            }
            yy += step
        }

        // Logs
        if (totalFrames % 10 == 0) {
            Log.d(
                TAG,
                "STEP3 ROI: skinCount=$count (min=$MIN_PIXELS_REQUIRED) box=${w}x${h} step=$step"
            )
        }

        if (count < MIN_PIXELS_REQUIRED) return null

        val avgR = (sumR / count).toFloat()
        val avgG = (sumG / count).toFloat()
        val avgB = (sumB / count).toFloat()

        if (avgR < MIN_RGB_VALUE || avgG < MIN_RGB_VALUE || avgB < MIN_RGB_VALUE) {
            if (totalFrames % 10 == 0) {
                Log.d(TAG, "ROI_REJECT(lowRGB): R=$avgR G=$avgG B=$avgB thr=$MIN_RGB_VALUE")
            }
            return null
        }

        // ✅ NOTE: make sure your RGBSignal class includes count:
        // data class RGBSignal(val red: Float, val green: Float, val blue: Float, val count: Int)

        return RGBSignal(avgR, avgG, avgB, count)
    }
}

