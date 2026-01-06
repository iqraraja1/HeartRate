package com.truthdare.spinthebottle.ui.fragments

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.findNavController
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ads.interstitial.AdmobInterstitial
import com.truthdare.spinthebottle.ui.adapters.ScoreAdapter
import com.truthdare.spinthebottle.ui.adapters.SpinWheelCategoriesAdapter
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.*
import com.truthdare.spinthebottle.databinding.FragmentSpinWheelBinding
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import com.truthdare.spinthebottle.ui.viewModel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.getValue
import kotlin.math.*
import kotlin.random.Random

class SpinWheelFragment : Fragment() {

    private var _binding: FragmentSpinWheelBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: SpinWheelCategoriesAdapter
    private lateinit var playerViewModel: PlayerViewModel
    private var blinkAnimator: ValueAnimator? = null
    private var selectedCategory: Int = CategoriesConstants.HARD
    private var hasPlayers = false
    private val viewModel: PlayerViewModel by viewModels()
    private var startAngle = 0f
    private var currentAngle = 0f
    private var isDragging = false
    private lateinit var gestureDetector: GestureDetector

    private var playerList: List<Player> = emptyList()
    private var addPlayerDialog: AlertDialog? = null
    private var selectedGender = "Male"

    private lateinit var snapHelper: LinearSnapHelper
    private  var isFromSelection : Boolean = false

    private val admobInterstitial by lazy { AdmobInterstitial() }


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSpinWheelBinding.inflate(inflater, container, false)
        playerViewModel = ViewModelProvider(this)[PlayerViewModel::class.java]
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        selectedCategory = arguments?.getInt("selected_category") ?: CategoriesConstants.FAMILY
        Log.d("selectedCategory","$selectedCategory")
        isFromSelection = arguments?.getBoolean("from_selection", false) ?: false

        setupWindowInsets(view)
        observePlayers()
        setupRecyclerView()
        setupGestureDetection()
        setupButtons()
        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_spin_wheel")
        }

        HomeFragment.Companion.mHomeScreenCount = 3
    }

    private fun observePlayers() {
        playerViewModel.allPlayers.observe(viewLifecycleOwner) { players ->
            playerList = players
            hasPlayers = players.isNotEmpty()
            GameSession.initializePlayers(players)
            binding.wheelView.updateItems(players)
            binding.wheelView.startRevealAnimation(durationMs = 1500L, oneShot = true)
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

    private fun setupRecyclerView() {
        val categories = listOf(
            CategoriesConstants.COUPLE,
            CategoriesConstants.HARD,
            CategoriesConstants.FAMILY,
            CategoriesConstants.KIDS,
            CategoriesConstants.TEEN,
            CategoriesConstants.ADULT,
            CategoriesConstants.BOYS,
            CategoriesConstants.GIRLS,
            CategoriesConstants.COUPLE,
            CategoriesConstants.CUSTOM,
            CategoriesConstants.HARD
        )

        adapter = SpinWheelCategoriesAdapter(categories)
        binding.recyclerviewCategories.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerviewCategories.adapter = adapter

        val snapHelper = LinearSnapHelper().apply {
            attachToRecyclerView(binding.recyclerviewCategories)
        }

        Log.d("SelectedCategoryTop","$selectedCategory")
        binding.recyclerviewCategories.scrollToPosition(selectedCategory)
        Log.d("SelectedCategoryBottom","$selectedCategory")


        binding.recyclerviewCategories.post {
            val layoutManager = binding.recyclerviewCategories.layoutManager as LinearLayoutManager
            val view = layoutManager.findViewByPosition(selectedCategory)
            if (view != null) {
                val distance = snapHelper.calculateDistanceToFinalSnap(layoutManager, view)
                if (distance != null) {
                    binding.recyclerviewCategories.smoothScrollBy(distance[0], distance[1])
                }
            }
        }

        binding.recyclerviewCategories.addOnScrollListener(object :
            RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                updateCategoryScaling(recyclerView)
            }
        })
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
            //            findNavController().navigate(R.id.action_spinWheelFragment_to_categoryFragment)

        }


        binding.btnScore.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            showScoreboardDialog()
        }
        binding.txtScore.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            showScoreboardDialog()
        }
        binding.txtAddPlayers.setOnClickListener {
            AnimUtils.fadeClick(binding.txtAddPlayers)
            showAddPlayerDialog()
        }
    }

    private fun showAddPlayerDialog() {
        if (addPlayerDialog == null) {
            val dialogView = layoutInflater.inflate(R.layout.add_every_player_design, null)
            val maleLayout = dialogView.findViewById<MaterialCardView>(R.id.male_layout1)
            val femaleLayout = dialogView.findViewById<MaterialCardView>(R.id.female_layout1)
            val playerName = dialogView.findViewById<EditText>(R.id.editPlayerName)
            val button = dialogView.findViewById<Button>(R.id.btnDone)

            addPlayerDialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .create().apply {
                    window?.setBackgroundDrawableResource(android.R.color.transparent)
                }

            fun selectGender(isMale: Boolean) {
                selectedGender = if (isMale) "Male" else "Female"
                maleLayout.alpha = if (isMale) 1f else 0.2f
                femaleLayout.alpha = if (isMale) 0.2f else 1f
            }

            // Default selection
            selectGender(true)

            maleLayout.setOnClickListener { selectGender(true) }
            femaleLayout.setOnClickListener { selectGender(false) }

            button.setOnClickListener {
                hideKeyboard(playerName)
                VibrationHelper.vibrate(requireContext())
                AnimUtils.bounceView(it)

                val name = playerName.text.toString().trim()
                val existingPlayers = viewModel.allPlayers.value ?: emptyList()

                when {
                    name.isEmpty() -> showToast("Enter name and select gender")
                    existingPlayers.any { it.name.equals(name, true) } ->
                        showToast("Player name already exists. Please enter a unique name.")

                    existingPlayers.size >= 10 ->
                        showToast("You can only add up to 10 players!")

                    else -> {
                        lifecycleScope.launch(Dispatchers.IO) {
                            viewModel.insert(
                                Player(
                                    name = name,
                                    gender = selectedGender,
                                    score = 0
                                )
                            )
                        }
                        playerName.text?.clear()
                        addPlayerDialog?.dismiss()
                        hideKeyboard(playerName)
                    }
                }
            }
        }

        addPlayerDialog?.show()
    }

    private fun correctedDelta(e1: MotionEvent?, e2: MotionEvent): Float {
        val angle1 = getAngleFromCenter(e1?.rawX ?: 0f, e1?.rawY ?: 0f)
        val angle2 = getAngleFromCenter(e2.rawX, e2.rawY)
        var delta = angle2 - angle1
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    private fun performFlingRotation(flingStrength: Float, isClockwise: Boolean) {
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

                    val winner = binding.wheelView.getWinnerFromBottleRotation(
                        normalizeAngle(binding.imgBottle.rotation)
                    )
                    if (winner != null) {
                        binding.wheelView.setWinnerIndex(winner)
//                        binding.wheelView.startWinnerOverlayReveal()
                    }

                    Toast.makeText(
                        requireContext(),
                        "Winner: ${winner?.displayName ?: "-"}",
                        Toast.LENGTH_SHORT
                    ).show()

                    winner?.let {
                        binding.wheelView.animateWinner(it) {
                            if (!isAdded) return@animateWinner Unit
                            val bundle = Bundle().apply {
                                putString("winner_name", it.displayName)
                                putInt("selected_category", selectedCategory-1)
                            }

                            Handler(Looper.getMainLooper()).postDelayed({
                                if (!isAdded) return@postDelayed
                                SoundHelper.stopSpinSound()
                                navigateToSelection(
                                    bundle
                                )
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
            .setInterpolator(DecelerateInterpolator(1.2f))
            .withEndAction {
                SoundHelper.stopSpinSound()

                if (!isAdded || _binding == null) return@withEndAction
                try {

                    val winner =
                        binding.wheelView.getWinnerFromBottleRotation(normalizeAngle(binding.imgBottle.rotation))
                    if (winner != null) {
                        binding.wheelView.setWinnerIndex(winner)
//                        binding.wheelView.startWinnerOverlayReveal()

                    }
                    winner?.let {
                        binding.wheelView.animateWinner(it) {
                            if (!isAdded) return@animateWinner Unit
                            val bundle = Bundle().apply {
                                putString("winner_name", it.displayName)
                                putInt("selected_category", selectedCategory-1)
                            }

                            Handler(Looper.getMainLooper()).postDelayed({
                                SoundHelper.stopSpinSound()

                                navigateToSelection(
                                    bundle
                                )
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

    private fun handleSpinEnd() {
        if (!isAdded || _binding == null) return
        SoundHelper.stopSpinSound()
        try {
            val winner =
                binding.wheelView.getWinnerFromBottleRotation(normalizeAngle(binding.imgBottle.rotation))
            winner?.let {
                binding.wheelView.setWinnerIndex(it)
//                binding.wheelView.startWinnerOverlayReveal()
                binding.wheelView.animateWinner(it) {
                    if (isAdded) {
                        val bundle = Bundle().apply {
                            putString("winner_name", it.displayName)
                            putInt("selected_category", selectedCategory-1)
                        }
                        viewLifecycleOwner.lifecycleScope.launch {
                            delay(100)
                            if (isAdded) navigateToSelection(bundle)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SpinWheel", "Error in spin handling", e)
        }
    }

    override fun onResume() {
        super.onResume()
        hasNavigated = false
    }

    private var hasNavigated = false
    private var isMusicPlaying = false

//    private fun navigateToSelection(bundle: Bundle) {
//        try {
//            if (hasNavigated) return
//
//            if (!isAdded || view == null || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
//                Log.w(
//                    "SpinWheelFragment",
//                    "Navigation skipped — fragment not attached or not resumed."
//                )
//                return
//            }
//            activity?.let {
//                admobInterstitial.showInterstitialAd(it) {
//                    try {
//                        val navController = findNavController()
//                        val currentDest = navController.currentDestination?.id
//                        Log.d("currentDestination ", "${currentDest}")
//                        if (currentDest == R.id.spinWheelFragment) {
//                            Log.d("InsidecurrentDestination ", "${currentDest}")
//                            hasNavigated = true
//                            navController.navigate(
//                                R.id.action_spinWheelFragment_to_selectionFragment,
//                                bundle
//                            )
//                        } else {
//                            Log.w(
//                                "SpinWheelFragment",
//                                "Navigation blocked: invalid state ($currentDest)"
//                            )
//                        }
//                    } catch (_: Exception) {
//                    }
//                }
//            }
//
//        } catch (e: Exception) {
//            Log.e("SpinWheelFragment", "Safe navigation failed", e)
//        }
//    }

    private fun navigateToSelection(bundle: Bundle) {
        if (hasNavigated) return

        // Check fragment is still attached before doing anything
        if (!isAdded || view == null) {
            Log.w("SpinWheelFragment", "Navigation aborted — Fragment not attached.")
            return
        }

        hasNavigated = true

        val safeNavigate = {
            try {
                if (!isAdded || activity == null) {
                    Log.w("SpinWheelFragment", "Cannot navigate — Fragment detached.")

                }

                findNavController().navigate(
                    R.id.action_spinWheelFragment_to_selectionFragment,
                    bundle
                )

            } catch (e: Exception) {
                hasNavigated = false
                Log.e("SpinWheelFragment", "Navigation error", e)
            }
        }

        // Show ad safely
        activity?.let { act ->
            admobInterstitial.showInterstitialAd(act) {
                // Run navigation only if fragment still exists
                if (isAdded && activity != null) {
                    safeNavigate()
                } else {
                    Log.w("SpinWheelFragment", "Fragment destroyed during ad — navigation skipped.")
                }
            }
        }
    }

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

    private fun showScoreboardDialog() {
        val players = GameSession.playerScores.entries.map { it.key to it.value }
            .sortedByDescending { it.second }
        val dialogView = layoutInflater.inflate(R.layout.score_board_layout, null)
        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.rvScores)

        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

        val spanCount = if (isLandscape) 2 else 1
        recyclerView.layoutManager  = GridLayoutManager(requireContext(), spanCount)

//        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = ScoreAdapter(players)
        val btnDone = dialogView.findViewById<MaterialButton>(R.id.btnDone)

        val dialog = Dialog(requireContext(), android.R.style.Theme_Translucent_NoTitleBar).apply {
            setContentView(dialogView)
            setCancelable(false)
            window?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            window?.setBackgroundDrawableResource(android.R.color.transparent)
        }

        btnDone.setOnClickListener { VibrationHelper.vibrate(requireContext()); dialog.dismiss() }
        dialog.show()
    }


    private fun updateCategoryScaling(recyclerView: RecyclerView) {

        val center = recyclerView.width / 2
        var minDistance = Int.MAX_VALUE
        var centerView: View? = null

        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i)
            val distanceFromCenter = abs(center - (child.left + child.right) / 2)
            val maxDistance = recyclerView.width / 2f
            val distanceRatio = min(distanceFromCenter / maxDistance, 1f)
            val scale = 1f - distanceRatio * 0.3f
            child.scaleX = scale
            child.scaleY = scale
            child.alpha = 1f - distanceRatio * 0.5f

            val title = child.findViewById<TextView>(R.id.tvCategoryTitle)
            if (distanceFromCenter < minDistance) {
                minDistance = distanceFromCenter
                centerView = child
            }
            title.textSize = if (distanceFromCenter < 50) 19f else 15f
        }

        centerView?.let {
            var pos = recyclerView.getChildAdapterPosition(it)
            Log.d("pos","$pos")
            if (pos != RecyclerView.NO_POSITION) selectedCategory = pos
        }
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

    private fun showToast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }

    private fun hideKeyboard(view: View) {
        runCatching {
            val imm =
                requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }
}
