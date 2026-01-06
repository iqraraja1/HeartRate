package com.truthdare.spinthebottle.ui.fragments

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewAnimationUtils
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.adapters.CategoryNewAdapter
import com.truthdare.spinthebottle.ui.helper.CategoriesConstants
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.viewModel.CategoryViewModel
import com.truthdare.spinthebottle.databinding.FragmentCategoryBinding
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import kotlin.math.hypot

class CategoryFragment : Fragment() {

    private var _binding: FragmentCategoryBinding? = null
    private val binding get() = _binding!!
    private lateinit var categoryViewModel: CategoryViewModel

    private var selectedCategory = 1
    private var isAnimating = false
    private var currentAnim: Animator? = null
    private var pendingPosition: Int? = null

    private val PREFS_NAME = "AppPrefs"
    private val KEY_FIRST_TIME = "isFirstTime"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCategoryBinding.inflate(inflater, container, false)
        categoryViewModel = ViewModelProvider(requireActivity())[CategoryViewModel::class.java]
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_category")
        }
        if (requireContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_FIRST_TIME, true)
        ) {
            showFirstTimeOverlay()
            requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_FIRST_TIME, false).apply()
        }

        val categories = listOf(
            CategoriesConstants.HARD, CategoriesConstants.FAMILY, CategoriesConstants.KIDS,
            CategoriesConstants.TEEN, CategoriesConstants.ADULT, CategoriesConstants.BOYS,
            CategoriesConstants.GIRLS, CategoriesConstants.COUPLE, CategoriesConstants.CUSTOM
        )

        val adapter = CategoryNewAdapter(categories) { categoryKey ->
            selectedCategory = categoryKey
        }

        binding.categoryLayoutViewPager.apply {
            this.adapter = adapter
            offscreenPageLimit = 5
            registerOnPageChangeCallback(categoryPagerCallback)
        }

        categoryViewModel.selectedCategory.observe(viewLifecycleOwner) { index ->
            if (binding.categoryLayoutViewPager.currentItem != index)
                binding.categoryLayoutViewPager.setCurrentItem(index, false)
        }

        autoScrollCategoryPagerOnce()
        setupPauseButtonEffects()
        setupClickListeners()
    }

    private val categoryPagerCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageScrolled(pos: Int, offset: Float, offsetPx: Int) {
            handleCircularRevealDuringScroll(pos, offset)
        }

        override fun onPageSelected(position: Int) {
            updatePauseButton(position)
            selectedCategory = position
            pendingPosition = position
        }

        override fun onPageScrollStateChanged(state: Int) {
            if (state == ViewPager2.SCROLL_STATE_IDLE) {
                pendingPosition?.let {
                    performFinalRevealAnimation(it)
                    pendingPosition = null
                }
            }
        }
    }

    private fun setupClickListeners() {
        binding.ivpause.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            animatePauseButtonClick {
                val navController = findNavController()
                if (navController.currentDestination?.id == R.id.categoryFragment) {
                    navController.navigate(
                        R.id.action_categoryFragment_to_spinWheelFragment,
                        Bundle().apply {
                            putInt("selected_category", selectedCategory)
                            putBoolean("from_selection", false)
                        }
                    )
                }
            }
        }

        binding.ivcubic.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            it.isEnabled = false
            val navController = findNavController()
            if (navController.currentDestination?.id == R.id.categoryFragment) {
                navController.navigate(
                    R.id.action_categoryFragment_to_spinWheelFragment,
                    Bundle().apply { putInt("selected_category", selectedCategory)
                        putBoolean("from_selection", false)
                    }
                )
            }
            it.isEnabled = true
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_categoryFragment_to_addPlayersFragment2)
        }
    }

    private fun autoScrollCategoryPagerOnce() {
        val viewPager = binding.categoryLayoutViewPager
        if (viewPager.adapter?.itemCount.orZero() <= 1) return
        viewPager.post {
            val next = (viewPager.currentItem + 1) % viewPager.adapter!!.itemCount
            viewPager.setCurrentItem(next, true)
        }
    }

    private fun handleCircularRevealDuringScroll(position: Int, offset: Float) {
        if (offset == 0f) pendingPosition = position
    }

    private fun performFinalRevealAnimation(position: Int) {
        if (!isAdded || _binding == null) return
        if (binding.gradientOverlay.width == 0 || binding.gradientOverlay.height == 0) return

        currentAnim?.cancel()
        isAnimating = true
        val gradient = getGradientResource(position)

        binding.gradientOverlay.apply {
            setBackgroundResource(gradient)
            alpha = 1f
            visibility = View.VISIBLE
        }

        val centerX = 0
        val centerY = binding.gradientOverlay.height
        val finalRadius = hypot(
            binding.gradientOverlay.width.toDouble(),
            binding.gradientOverlay.height.toDouble()
        ).toFloat()

        currentAnim = ViewAnimationUtils.createCircularReveal(
            binding.gradientOverlay, centerX, centerY, 0f, finalRadius
        ).apply {
            duration = 600
            interpolator = AccelerateDecelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(anim: Animator) = finalizeAnimation(gradient)
                override fun onAnimationCancel(anim: Animator) = finalizeAnimation(gradient)
            })
            start()
        }
    }

    private fun finalizeAnimation(gradient: Int) {
        if (!isAdded || _binding == null) return
        binding.rootCategoryLayout.setBackgroundResource(gradient)
        binding.gradientOverlay.visibility = View.INVISIBLE
        isAnimating = false
        currentAnim = null
    }

    private fun setupPauseButtonEffects() {
        binding.ivpause.setOnHoverListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_HOVER_ENTER -> {
                    animatePauseButtonScale(1.1f); true
                }

                MotionEvent.ACTION_HOVER_EXIT -> {
                    animatePauseButtonScale(1.0f); true
                }

                else -> false
            }
        }
        startPulseAnimation()
    }

    private fun startPulseAnimation() {
        ObjectAnimator.ofPropertyValuesHolder(
            binding.ivpause,
            PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.05f),
            PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.05f)
        ).apply {
            duration = 1000
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            interpolator = OvershootInterpolator()
            start()
        }
    }

    private fun animatePauseButtonScale(scale: Float) {
        listOf("scaleX", "scaleY").forEach {
            ObjectAnimator.ofFloat(binding.ivpause, it, scale).apply {
                duration = 200
                interpolator = DecelerateInterpolator()
                start()
            }
        }
    }

    private fun animatePauseButtonClick(onComplete: () -> Unit) {
        val scaleDown = arrayOf("scaleX", "scaleY").map {
            ObjectAnimator.ofFloat(binding.ivpause, it, 0.8f).apply {
                duration = 100
                interpolator = DecelerateInterpolator()
            }
        }
        val scaleUp = arrayOf("scaleX", "scaleY").map {
            ObjectAnimator.ofFloat(binding.ivpause, it, 1.0f).apply {
                duration = 100
                interpolator = OvershootInterpolator()
            }
        }

        scaleDown.first().addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                scaleUp.forEach { it.start() }
            }
        })
        scaleUp.first().addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                onComplete()
            }
        })
        scaleDown.forEach { it.start() }
    }

    private fun updatePauseButton(position: Int) {
        val res = when (position) {
            0 -> R.drawable.pause_button
            1 -> R.drawable.family_pause
            2 -> R.drawable.kids_pause
            3 -> R.drawable.pause_button
            4 -> R.drawable.adult_pause
            5 -> R.drawable.boys_pause
            6 -> R.drawable.girls_pause
            7 -> R.drawable.couple_pause
            8 -> R.drawable.pause_two
            else -> R.drawable.pause_button
        }
        binding.ivpause.setImageResource(res)
        animatePauseButtonChange()
    }

    private fun animatePauseButtonChange() {
        ObjectAnimator.ofFloat(binding.ivpause, "rotation", 0f, 360f).apply {
            duration = 500
            interpolator = OvershootInterpolator()
            start()
        }
    }

    private fun getGradientResource(pos: Int): Int = when (pos) {
        0 -> R.drawable.hard_category
        1 -> R.drawable.family_category
        2 -> R.drawable.kids_category
        3 -> R.drawable.teen_category
        4 -> R.drawable.adult_category
        5 -> R.drawable.boys_category
        6 -> R.drawable.girls_category
        7 -> R.drawable.couple_category
        else -> R.drawable.custom_category
    }

    override fun onDestroyView() {
        super.onDestroyView()
        currentAnim?.cancel()
        _binding = null
    }

    private fun showFirstTimeOverlay() {
        val overlay = binding.firstTimeOverlay
        overlay.visibility = View.VISIBLE
        overlay.setAnimation(R.raw.swipe_anim)
        overlay.repeatCount = ValueAnimator.INFINITE
        overlay.playAnimation()
        overlay.isClickable = true
        overlay.isFocusable = true
        overlay.setOnClickListener {
            overlay.animate().alpha(0f).setDuration(400).withEndAction {
                overlay.cancelAnimation()
                overlay.visibility = View.GONE
                overlay.alpha = 1f
            }.start()
        }
    }

    private fun Int?.orZero() = this ?: 0
}
