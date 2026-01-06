package com.example.widgets.fragments

import android.graphics.Typeface
import android.graphics.drawable.Animatable
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.GestureDetectorCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.widgets.R
import com.example.widgets.data.MoodTracker
import com.example.widgets.databinding.FragmentMoodTracker1Binding
import com.example.widgets.helpers.MoodType
import androidx.annotation.DrawableRes
import com.example.widgets.viewModel.ModeTrackerViewModel
import java.util.Date
import kotlin.math.abs

class MoodTrackerFragment1 : Fragment() {

    private var _binding: FragmentMoodTracker1Binding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: ModeTrackerViewModel
    private var currentMoodIndex = 0
    private var animationInProgress = false

    private lateinit var gestureDetector: GestureDetectorCompat

    // ADDED: store Runnable references so we can cancel them in onDestroyView.
    private var pendingDemoRunnable1: Runnable? = null
    private var pendingDemoRunnable2: Runnable? = null
    private var pendingSelectMoodRunnable: Runnable? = null
    private var pendingSafeNavigateRunnable: Runnable? = null

    private val moodGradients = listOf(
        R.drawable.sad_gradient,
        R.drawable.calm_gradient,
        R.drawable.happy_gradient,
        R.drawable.angry_gradient,
        R.drawable.anxious_gradient
    )

    private val moodColors = listOf(
        R.color.sad_active,
        R.color.calm_active,
        R.color.happy_active,
        R.color.angry_active,
        R.color.anxious_active
    )

    private val moodNames = listOf(
        R.string.sad,
        R.string.calm,
        R.string.happy,
        R.string.angry,
        R.string.anxious
    )

    private val staticFaces = listOf(
        R.drawable.sad_face,
        R.drawable.calm_face,
        R.drawable.happy_face,
        R.drawable.angry_face,
        R.drawable.anxious_face
    )

    private val morphingAnimations = mapOf(
        0 to 1 to R.drawable.avd_sad_to_calm,
        0 to 2 to R.drawable.avd_sad_to_happy,
        0 to 3 to R.drawable.avd_sad_to_angry,
        0 to 4 to R.drawable.avd_sad_to_anxious,

        1 to 0 to R.drawable.avd_calm_to_sad,
        1 to 2 to R.drawable.avd_calm_to_happy,
        1 to 3 to R.drawable.avd_calm_to_angry,
        1 to 4 to R.drawable.avd_calm_to_anxious,

        2 to 0 to R.drawable.avd_happy_to_sad,
        2 to 1 to R.drawable.avd_happy_to_calm,
        2 to 3 to R.drawable.avd_happy_to_angry,
        2 to 4 to R.drawable.avd_happy_to_anxious,

        3 to 0 to R.drawable.avd_angry_to_sad,
        3 to 1 to R.drawable.avd_angry_to_calm,
        3 to 2 to R.drawable.avd_angry_to_happy,
        3 to 4 to R.drawable.avd_angry_to_anxious,

        4 to 0 to R.drawable.avd_anxious_to_sad,
        4 to 1 to R.drawable.avd_anxious_to_calm,
        4 to 2 to R.drawable.avd_anxious_to_happy,
        4 to 3 to R.drawable.avd_anxious_to_angry
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMoodTracker1Binding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[ModeTrackerViewModel::class.java]

        setupWindowInsets(view)
        updateMoodUI(0)

        binding.tvSad.setOnClickListener { selectMood(0) }
        binding.tvCalm.setOnClickListener { selectMood(1) }
        binding.tvHappy.setOnClickListener { selectMood(2) }
        binding.tvAngry.setOnClickListener { selectMood(3) }
        binding.tvAnxious.setOnClickListener { selectMood(4) }

        binding.btnSaveMood.setOnClickListener {
            safeNavigate {
                saveCurrentMood()
                parentFragmentManager.beginTransaction()
                    .replace(R.id.mainFragment, ListOfMoodFragment())
                    .addToBackStack(null)
                    .commit()
            }
        }
        binding.ivMood.setOnClickListener {
            safeNavigate {
                viewModel.getAllMoods().observe(viewLifecycleOwner) { allMoods ->
                    if (!allMoods.isNullOrEmpty()) {
                        parentFragmentManager.beginTransaction()
                            .replace(R.id.mainFragment, ListOfMoodFragment())
                            .addToBackStack(null)
                            .commit()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "Add your mood item to see the list.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        binding.btnBack.setOnClickListener { parentFragmentManager.popBackStack() }

        // swipe gesture setup
        gestureDetector = GestureDetectorCompat(requireContext(), MoodSwipeListener())

        // detect swipe on root layout
        binding.root.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        val rootView = _binding?.root
        pendingDemoRunnable1 = Runnable {
            if (!isAdded || _binding == null) return@Runnable
            selectMood(2)
        }
        pendingDemoRunnable2 = Runnable {
            if (!isAdded || _binding == null) return@Runnable
            rootView?.postDelayed(pendingDemoRunnable1, 400)
        }

        rootView?.postDelayed(pendingDemoRunnable2, 200)
    }

    // SWIPE DETECTOR CLASS
    inner class MoodSwipeListener : GestureDetector.SimpleOnGestureListener() {
        private val SWIPE_THRESHOLD = 120
        private val SWIPE_VELOCITY_THRESHOLD = 100

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            if (animationInProgress) return false

            val diffX = e2.x - (e1?.x ?: 0f)

            if (abs(diffX) > SWIPE_THRESHOLD && abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                if (diffX > 0) {
//                   right swipe
                    val previous = currentMoodIndex - 1
                    if (previous >= 0) {
                        selectMood(previous)
                    } else {
                        vibrateFeedback()
                    }
                } else {
//                    left swipe
                    val next = currentMoodIndex + 1
                    if (next <= 4) {
                        selectMood(next)
                    } else {
                        vibrateFeedback()
                    }
                }
                return true
            }
            return false
        }
    }

    private fun selectMood(targetMoodIndex: Int) {
        if (animationInProgress || currentMoodIndex == targetMoodIndex) return

        // BLOCK INVALID SWIPES
        if (targetMoodIndex < 0 || targetMoodIndex > 4) {
            vibrateFeedback()
            return
        }

        animationInProgress = true

        val isNext = when {
            currentMoodIndex == 4 && targetMoodIndex == 0 -> false  // anxious → sad
            currentMoodIndex == 0 && targetMoodIndex == 4 -> true   // sad → anxious
            else -> targetMoodIndex > currentMoodIndex
        }

        triggerDirectAnimation(currentMoodIndex, targetMoodIndex)

        val textView = _binding?.tvTitleMood
        if (textView != null) {
            animateTextChangeLocal(textView, getString(moodNames[targetMoodIndex]), isNext)
        } else {
            if (isAdded && _binding != null) {
                binding.tvTitleMood.text = getString(moodNames[targetMoodIndex]).uppercase()
            }
        }

        currentMoodIndex = targetMoodIndex

        val root = _binding?.root
        pendingSelectMoodRunnable = Runnable {
            if (!isAdded || _binding == null) return@Runnable
            updateMoodUI(targetMoodIndex)
            animationInProgress = false
        }
        root?.postDelayed(pendingSelectMoodRunnable, 600)
    }

    private fun animateTextChangeLocal(currentTextView: View, newText: String, isNext: Boolean) {
        val tv = currentTextView as? android.widget.TextView ?: return

        tv.animate()
            .translationX(if (isNext) -400f else 400f)
            .alpha(0f)
            .setDuration(160)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                if (!isAdded || _binding == null) return@withEndAction

                tv.text = newText.uppercase()
                tv.translationX = if (isNext) 400f else -400f
                tv.alpha = 0f

                tv.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(400)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun triggerDirectAnimation(fromMood: Int, toMood: Int) {
        val key = fromMood to toMood
        val animRes = morphingAnimations[key]

        if (animRes != null) {
            val drawable = ContextCompat.getDrawable(requireContext(), animRes)
            val faceView = _binding?.customFaceView
            if (faceView != null) {
                faceView.setImageDrawable(drawable)
                (drawable as? Animatable)?.start()
            }
        } else {
            val faceView = _binding?.customFaceView
            faceView?.setImageResource(staticFaces[toMood])
        }
    }

    private fun vibrateFeedback() {
        val vibrator = ContextCompat.getSystemService(requireContext(), Vibrator::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(50)
        }
    }

    private fun updateMoodUI(moodIndex: Int) {
        val rootRef = _binding?.root ?: return
        val tvSadRef = _binding?.tvSad
        val tvCalmRef = _binding?.tvCalm
        val tvHappyRef = _binding?.tvHappy
        val tvAngryRef = _binding?.tvAngry
        val tvAnxiousRef = _binding?.tvAnxious
        val tvTitleRef = _binding?.tvTitleMood
        val btnSaveMoodRef = _binding?.btnSaveMood

        animateBackgroundChange(moodGradients[moodIndex])

        val buttons = listOf(tvSadRef, tvCalmRef, tvHappyRef, tvAngryRef, tvAnxiousRef)

        buttons.forEachIndexed { index, btn ->
            btn ?: return@forEachIndexed
            if (index == moodIndex) {
                btn.setTextColor(ContextCompat.getColor(requireContext(), moodColors[index]))
                btn.setBackgroundResource(R.drawable.button_block)
                btn.setTypeface(null, Typeface.BOLD)
            } else {
                btn.setTextColor(ContextCompat.getColor(requireContext(), R.color.inactive_text))
                btn.background = null
                btn.setTypeface(null, Typeface.NORMAL)
            }
        }
        tvTitleRef?.text = getString(moodNames[moodIndex]).uppercase()
        tvTitleRef?.setTextColor(ContextCompat.getColor(requireContext(), moodColors[moodIndex]))

        tvTitleRef?.animate()?.scaleX(1.05f)?.scaleY(1.05f)?.setDuration(150)
            ?.withEndAction {
                if (!isAdded || _binding == null) return@withEndAction
                tvTitleRef.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
            }?.start()

        btnSaveMoodRef?.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                moodColors[moodIndex]
            )
        )
    }

    private fun animateBackgroundChange(@DrawableRes newBg: Int) {
        val rootView = _binding?.root ?: return

        val currentBg = rootView.background
        val nextBg = ContextCompat.getDrawable(requireContext(), newBg)

        if (currentBg == null || nextBg == null) {
            rootView.background = nextBg
            return
        }
        val transition = android.graphics.drawable.TransitionDrawable(arrayOf(currentBg, nextBg))
        rootView.background = transition
        transition.startTransition(580)
    }

    private fun saveCurrentMood() {
        val moodType = when (currentMoodIndex) {
            0 -> MoodType.SAD
            1 -> MoodType.CALM
            2 -> MoodType.HAPPY
            3 -> MoodType.ANGRY
            4 -> MoodType.ANXIOUS
            else -> MoodType.CALM
        }

        val mood = MoodTracker(
            moodType = moodType,
            moodDate = Date(),
            moodTime = Date(),
            note = null
        )

        viewModel.insert(mood)
        Toast.makeText(requireContext(), "Mood Saved Successfully!", Toast.LENGTH_SHORT).show()
    }


    private fun animateTextChange(newText: String, isNext: Boolean = true) {
        val currentTextView = _binding?.tvTitleMood ?: return
        // This function is kept but will not be used to avoid binding inside callbacks.
        currentTextView.animate()
            .translationX(if (isNext) -400f else 400f)
            .alpha(0f)
            .setDuration(160)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                if (!isAdded || _binding == null) return@withEndAction
                currentTextView.text = newText.uppercase()
                currentTextView.translationX = if (isNext) 400f else -400f
                currentTextView.alpha = 0f

                currentTextView.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(400)
                    .setInterpolator(android.view.animation.DecelerateInterpolator())
                    .start()
            }
            .start()
    }

    private fun safeNavigate(action: () -> Unit) {
        val rootRef = _binding?.root

        if (animationInProgress) {
            pendingSafeNavigateRunnable = Runnable {
                if (!animationInProgress && isAdded) action()
            }
            rootRef?.postDelayed(pendingSafeNavigateRunnable, 650)
        } else {
            if (isAdded) action()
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

    override fun onDestroyView() {
        super.onDestroyView()

        val root = _binding?.root
        pendingDemoRunnable1?.let { root?.removeCallbacks(it) }
        pendingDemoRunnable2?.let { root?.removeCallbacks(it) }
        pendingSelectMoodRunnable?.let { root?.removeCallbacks(it) }
        pendingSafeNavigateRunnable?.let { root?.removeCallbacks(it) }

        _binding?.customFaceView?.animate()?.cancel()
        _binding?.tvTitleMood?.animate()?.cancel()
        _binding?.root?.animate()?.cancel()

        // Mark animation as finished (safety)
        animationInProgress = false

        // Clear binding last
        _binding = null
    }
}
