package com.truthdare.spinthebottle.ui.fragments

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.GestureDetector
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.model.VictimPlayer
import com.truthdare.spinthebottle.databinding.FragmentSpinVictimBinding
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.OrientationHelper
import com.truthdare.spinthebottle.ui.helper.SoundHelper
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.viewModel.VictimPlayerViewModel
import kotlin.math.atan2
import kotlin.math.min
import kotlin.random.Random

class SpinVictimFragment : Fragment() {

    private var _binding: FragmentSpinVictimBinding? = null
    private val binding get() = _binding!!
    private lateinit var playerViewModel: VictimPlayerViewModel
    private var blinkAnimator: ValueAnimator? = null
    private var hasPlayers = false
    private var startAngle = 0f
    private var currentAngle = 0f
    private var isDragging = false
    private lateinit var gestureDetector: GestureDetector
    private var playerList: List<VictimPlayer> = emptyList()



    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSpinVictimBinding.inflate(inflater, container, false)
        playerViewModel = ViewModelProvider(this)[VictimPlayerViewModel::class.java]
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        OrientationHelper.unlock(requireActivity())
        setupWindowInsets(view)
        observePlayers()
        setupGestureDetection()
        setupButtons()

    }

    private fun observePlayers() {
        playerViewModel.allVictimPlayer.observe(viewLifecycleOwner) { players ->
            playerList = players
            hasPlayers = players.isNotEmpty()
            binding.wheelViewVictim.updateItems(players)
            binding.wheelViewVictim.startRevealAnimation(durationMs = 1500L, oneShot = true)
        }
    }

    private fun setupWindowInsets(view: View) {
        val window = requireActivity().window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            v.setPadding(0, 0, 0, 0)
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGestureDetection() {
        gestureDetector =
            GestureDetector(requireContext(), object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean {
                    isDragging = true
                    startAngle = getAngleFromCenter(e.rawX, e.rawY)
                    currentAngle = binding.imgBottle.rotation
                    return true
                }

                override fun onScroll(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    distanceX: Float,
                    distanceY: Float
                ): Boolean {
                    if (!isDragging) return false

                    val newAngle = getAngleFromCenter(e2.rawX, e2.rawY)
                    var delta = newAngle - startAngle

                    if (delta > 180f) delta -= 360f
                    else if (delta < -180f) delta += 360f

                    binding.imgBottle.rotation = currentAngle + delta
                    return true
                }

                override fun onSingleTapUp(e: MotionEvent): Boolean {
                    isDragging = false
                    currentAngle = binding.imgBottle.rotation
                    return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {
                    if (!hasPlayers) {
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.add_som_player_first),
                            Toast.LENGTH_SHORT
                        ).show()
                        return false
                    }
                    // Disable button & bottle immediately
                    binding.btnspinWheel.isEnabled = false
                    binding.imgBottle.isEnabled = false

                    val angle1 = getAngleFromCenter(e1?.rawX ?: 0f, e1?.rawY ?: 0f)
                    val angle2 = getAngleFromCenter(e2.rawX, e2.rawY)
                    val deltaAngle = angle2 - angle1

                    val correctedDelta = when {
                        deltaAngle > 180 -> deltaAngle - 360
                        deltaAngle < -180 -> deltaAngle + 360
                        else -> deltaAngle
                    }

                    val isClockwise = correctedDelta > 0
                    val velocity = Math.hypot(velocityX.toDouble(), velocityY.toDouble()).toFloat()
                    val flingStrength = min(velocity / 5000f, 0.3f)

//                    SoundHelper.playClickSound()

                    performFlingRotation(flingStrength, isClockwise)
                    return true
                }
            })


        binding.wheelContainer.setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isDragging = true
                    startAngle = getAngleFromCenter(event.rawX, event.rawY)
                    currentAngle = binding.imgBottle.rotation
                }

                MotionEvent.ACTION_MOVE -> {
                    if (isDragging) {
                        val newAngle = getAngleFromCenter(event.rawX, event.rawY)
                        var delta = newAngle - startAngle
                        if (delta > 180f) delta -= 360f
                        else if (delta < -180f) delta += 360f
                        binding.imgBottle.rotation = currentAngle + delta
                    }
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        isDragging = false
                        currentAngle = binding.imgBottle.rotation
                        addSmoothMomentum(currentAngle)
                    }
                }
            }
            true
        }

        binding.btnspinWheel.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            AnimUtils.bounceView(binding.btnspinWheel)
            if (!hasPlayers) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.add_som_player_first),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            binding.btnspinWheel.isEnabled = false
            binding.btnspinWheel.alpha = 0.5F
            binding.imgBottle.isEnabled = false
            OrientationHelper.lock(requireActivity())
            spinBottle()
        }

    }

    private fun setupButtons() {
        binding.btnspinWheel.setOnClickListener {
            if (!hasPlayers) {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.add_som_player_first),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            VibrationHelper.vibrate(requireContext())
            AnimUtils.bounceView(binding.btnspinWheel)
            binding.btnspinWheel.isEnabled = false
            binding.btnspinWheel.alpha = 0.5F
            binding.imgBottle.isEnabled = false
            spinBottle()
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())

            val navController = findNavController()
            if (navController.currentDestination?.id != R.id.homeFragment) {
                navController.navigate(
                    R.id.homeFragment,
                    null,
                    NavOptions.Builder()
                        .setPopUpTo(R.id.homeFragment, true)
                        .build()
                )
            }
//            findNavController().navigate(R.id.action_spinVictimFragment_to_addVictimPlayersFragment)
        }


    }

    private fun performFlingRotation(flingStrength: Float, isClockwise: Boolean) {
        OrientationHelper.lock(requireActivity())
        if (!isAdded || _binding == null || !hasPlayers) return

        binding.imgBottle.animate().cancel()
        isDragging = false

        val baseRotations = 3
        val extraRotations = (flingStrength * 5).toInt()
        val totalRotations = baseRotations + extraRotations
        val randomDegrees = Random.nextInt(360)

        val spinBy = if (isClockwise) {
            (totalRotations * 360 + randomDegrees).toFloat()
        } else {
            (-totalRotations * 360 - randomDegrees).toFloat()
        }

        val duration = (2000 + flingStrength * 1500).toLong()

        binding.imgBottle.animate()
            .rotationBy(spinBy)
            .setDuration(duration)
            .setInterpolator(DecelerateInterpolator(1.5f))
            .withStartAction {
                if (SoundHelper.isMusicEnabled()) {
                    SoundHelper.playSpinSound()
                }
            }
            .withEndAction {
                if (!isAdded || _binding == null) return@withEndAction
                try {
                    SoundHelper.stopSpinSound()

                    val winner = binding.wheelViewVictim.getWinnerFromBottleRotation(
                        normalizeAngle(binding.imgBottle.rotation)
                    )
                    if (winner != null) {
                        binding.wheelViewVictim.setWinnerIndex(winner)
//                        binding.wheelView.startWinnerOverlayReveal()
                    }

                    Toast.makeText(
                        requireContext(),
                        "Winner: ${winner?.displayName ?: "-"}",
                        Toast.LENGTH_SHORT
                    ).show()

                    winner?.let {
                        binding.wheelViewVictim.animateWinner(it) {
                            if (!isAdded) return@animateWinner Unit
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (!isAdded) return@postDelayed
                                SoundHelper.stopSpinSound()
                                showDialog(it.displayName)
                            }, 100)
                        }
                    }

                } catch (e: Exception) {
                    Log.e("SpinWheel", "Error in fling rotation", e)
                }
            }
            .start()
    }


    private fun spinBottle() {
        OrientationHelper.lock(requireActivity())
        if (!isAdded || _binding == null || !hasPlayers) return

        if (SoundHelper.isMusicEnabled()) {
            SoundHelper.playSpinSound()
        }

        val extraRotations = 2 + Random.nextInt(3)
        val randomDegrees = Random.nextInt(360)
        val spinBy = (extraRotations * 360 + randomDegrees).toFloat()

        binding.imgBottle.animate()
            .rotationBy(spinBy)
            .setDuration(4000)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                SoundHelper.stopSpinSound()

                if (!isAdded || _binding == null) return@withEndAction
                try {

                    val winner =
                        binding.wheelViewVictim.getWinnerFromBottleRotation(normalizeAngle(binding.imgBottle.rotation))
                    if (winner != null) {
                        binding.wheelViewVictim.setWinnerIndex(winner)
//                        binding.wheelView.startWinnerOverlayReveal()

                    }
                    winner?.let {
                        binding.wheelViewVictim.animateWinner(it) {
                            if (!isAdded) return@animateWinner Unit
                            Handler(Looper.getMainLooper()).postDelayed({
                                SoundHelper.stopSpinSound()
                                showDialog(it.displayName)
                            }, 100)

                        }
                    }
                } catch (e: Exception) {
                    Log.e("SpinWheel", "Error in spin bottle", e)
                    binding.imgBottle.isEnabled = true
                }
            }
            .start()
    }


    private fun showDialog(displayName: String) {
        binding.btnspinWheel.visibility = View.GONE
        binding.tvSpinWheelDescription?.visibility = View.GONE
        val dialog = Dialog(requireContext())
        val dialogView = LayoutInflater.from(requireContext()).inflate(
            R.layout.victim_winner_dialog,
            null,
            false
        )

        val tvWinner = dialogView.findViewById<TextView>(R.id.tvWinner)
        val btnDone = dialogView.findViewById<MaterialButton>(R.id.btnDone)

        tvWinner.text = displayName
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
//        dialog.window?.let { window ->
//            val metrics = resources.displayMetrics
//
//            val width = (metrics.widthPixels * 0.9).toInt()
//            val height = (metrics.heightPixels * 0.65).toInt()
//
//            window.setLayout(width, height)
//            window.setGravity(android.view.Gravity.CENTER)
//
//        }

        dialog.window?.let { window ->
            val metrics = resources.displayMetrics
            val isLandscape = metrics.widthPixels > metrics.heightPixels

            if (isLandscape) {
                // Landscape: smaller width, wrap height
                val width = (metrics.widthPixels * 0.7).toInt()
                window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
            } else {
                // Portrait: normal width, wrap height (better than fixed height)
                val width = (metrics.widthPixels * 0.95).toInt()
                window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
            }

            window.setGravity(Gravity.CENTER)
        }


        // Button click
        btnDone.setOnClickListener {
            dialog.dismiss()
            OrientationHelper.unlock(requireActivity())
        }

        // Configure dialog
        dialog.setCancelable(false)
        dialog.setOnDismissListener {
            OrientationHelper.unlock(requireActivity())
            binding.imgBottle.isEnabled = true
            binding.btnspinWheel.visibility = View.VISIBLE
            binding.tvSpinWheelDescription?.visibility = View.VISIBLE

            binding.btnspinWheel.alpha = 1f
            binding.btnspinWheel.isEnabled = true
        }
        // Show dialog
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        hasNavigated = false
    }

    private var hasNavigated = false

    private fun getAngleFromCenter(rawX: Float, rawY: Float): Float {
        val location = IntArray(2)
        binding.wheelContainer.getLocationOnScreen(location) // use wheelContainer instead of imgBottle
        val centerX = location[0] + binding.wheelContainer.width / 2f
        val centerY = location[1] + binding.wheelContainer.height / 2f

        val dx = rawX - centerX
        val dy = rawY - centerY
        return Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    }


    private fun normalizeAngle(angle: Float): Float {
        var normalized = angle % 360f
        if (normalized < 0) normalized += 360f
        return normalized
    }

    private fun addSmoothMomentum(currentRotation: Float) {
        val endRotation = currentRotation + if (Random.nextBoolean()) 25f else -25f
        val animator =
            ObjectAnimator.ofFloat(binding.imgBottle, "rotation", currentRotation, endRotation)
                .apply {
                    duration = 700
                    interpolator = DecelerateInterpolator(2f)
                }
        animator.start()
    }


    override fun onStop() {
        super.onStop()
        blinkAnimator?.cancel()
        SoundHelper.stopSpinSound()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        blinkAnimator?.cancel()
        SoundHelper.stopSpinSound()
        _binding = null
    }

}
