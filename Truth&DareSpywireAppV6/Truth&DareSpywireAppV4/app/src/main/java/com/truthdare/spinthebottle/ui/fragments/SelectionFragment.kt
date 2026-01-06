package com.truthdare.spinthebottle.ui.fragments

import android.os.Bundle
import android.util.Log
import android.view.*
import android.view.animation.*
import android.widget.*
import androidx.core.view.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.LastGamePrefs
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.*
import com.truthdare.spinthebottle.ui.viewModel.QuestionViewModel
import com.truthdare.spinthebottle.databinding.FragmentSelectionBinding
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import com.truthdare.spinthebottle.ui.viewModel.PlayerViewModel
import kotlinx.coroutines.launch

class SelectionFragment : Fragment() {

    private var _binding: FragmentSelectionBinding? = null
    private val binding get() = _binding!!

    private lateinit var playerViewModel: PlayerViewModel
    private lateinit var questionViewModel: QuestionViewModel
    private var selectedCategory = CategoriesConstants.FAMILY
    private var winnerName: String = ""
    private lateinit var gamePrefs: LastGamePrefs


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSelectionBinding.inflate(inflater, container, false)
        playerViewModel = ViewModelProvider(this)[PlayerViewModel::class.java]
        questionViewModel = ViewModelProvider(this)[QuestionViewModel::class.java]
        gamePrefs = LastGamePrefs(requireContext())

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupFullscreenUI()

        winnerName = arguments?.getString("winner_name").orEmpty()
        Log.d("WinnerName", "${winnerName}")
        selectedCategory = arguments?.getInt("selected_category", CategoriesConstants.FAMILY)
            ?: CategoriesConstants.FAMILY

        binding.tvPlayerName.text = winnerName

        setupTruthAndDareListeners()
        setupBackButton()

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_truth_dare_selection")
        }
    }

    private fun setupFullscreenUI() {
        val window = requireActivity().window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ViewCompat.setOnApplyWindowInsetsListener(requireView()) { v, _ ->
            v.setPadding(0, 0, 0, 0)
            WindowInsetsCompat.CONSUMED
        }
    }

//    private fun setupTruthAndDareListeners() {
//        binding.truthClickableArea.apply {
//            setBackgroundResource(R.drawable.truth_background)
//            onShapeClick = {
//                VibrationHelper.vibrate(requireContext())
//                showCard("truth")
//            }
//        }
//
//        binding.dareClickableArea.apply {
//            setBackgroundResource(R.drawable.dare_background)
//            onShapeClick = {
//                VibrationHelper.vibrate(requireContext())
//                showCard("dare")
//            }
//        }
//    }


    private fun setupTruthAndDareListeners() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

        if (isLandscape) {
            // Landscape - ShapeClickOverlayLandscape
            binding.truthClickableArea.apply {
                setBackgroundResource(R.drawable.blue_landscape)
                onShapeClick = {
                    VibrationHelper.vibrate(requireContext())
                    showCard("truth")
                    OrientationHelper.lock(requireActivity())
                }
            }

            binding.dareClickableArea.apply {
                setBackgroundResource(R.drawable.pink_landscape)
                onShapeClick = {
                    VibrationHelper.vibrate(requireContext())
                    showCard("dare")
                    OrientationHelper.lock(requireActivity())
                }
            }
        } else {
            binding.truthClickableArea.apply {
                setBackgroundResource(R.drawable.truth_background)
                onShapeClick = {
                    VibrationHelper.vibrate(requireContext())
                    showCard("truth")
                    OrientationHelper.lock(requireActivity())

                }
            }

            binding.dareClickableArea.apply {
                setBackgroundResource(R.drawable.dare_background)
                onShapeClick = {
                    VibrationHelper.vibrate(requireContext())
                    showCard("dare")
                    OrientationHelper.lock(requireActivity())

                }
            }
        }
    }
    private fun setupBackButton() {
        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            val bundle = Bundle().apply {
                putInt("selected_category", selectedCategory)
                putBoolean("from_selection", true)  //

            }
            findNavController().navigate(R.id.action_selectionFragment_to_spinWheelFragment, bundle)
        }
    }


    private fun showCard(type: String) {

        viewLifecycleOwner.lifecycleScope.launch {
            val question = questionViewModel.getRandomQuestion(type, selectedCategory + 1)

            Log.d("LogSelection", "category$selectedCategory")
            if (type == "truth") {
                AnimUtils.fadeClick(binding.ivtruthBackground)
                AnimUtils.fadeClick(binding.tvtruth)
                AnimUtils.fadeClick(binding.ivTruthEmoji)
                if (question != null) {
                    gamePrefs.saveLastGame(winnerName, type, question.text)
                }
                Log.d("data", "${winnerName} and ${type} and  ${question?.text} ")

            } else {
                AnimUtils.fadeClick(binding.ivdareBackground)
                AnimUtils.fadeClick(binding.tvdare)
                AnimUtils.fadeClick(binding.ivDareEmoji)
                if (question != null) {
                    gamePrefs.saveLastGame(winnerName, type, question.text)
                }
                Log.d("data1", "${winnerName} and ${type} and  ${question?.text} ")
            }

            Log.d("Outside the life cycle scope", "")
            Log.d("After the questions get ", "")

            if (!isAdded || _binding == null) return@launch
            binding.ivPlayer.visibility = View.GONE
            binding.tvPlayerName.visibility = View.GONE
            showOverlay(
                if (type == "truth") R.drawable.blue_card else R.drawable.pink_card,
                type.replaceFirstChar { it.uppercase() },
                question?.text ?: "No question found",
                if (type == "truth") R.drawable.truth_emoji else R.drawable.dare_complete_image,
                fromBottom = type != "truth"
            )
        }

    }

    private fun showOverlay(
        backgroundRes: Int,
        title: String,
        question: String,
        emojiImg: Int,
        fromBottom: Boolean
    ) {
        binding.ivtruthBackground.visibility = View.GONE
        binding.ivdareBackground.visibility = View.GONE
        binding.overlayContainer.visibility = View.VISIBLE

        binding.questionCard.setBackgroundResource(backgroundRes)
        binding.tvCardTitle.text = title
        binding.tvCardQuestion.text = question
        binding.emojiImage.setImageResource(emojiImg)

        binding.overlayCard.scaleY = 0f
        binding.overlayCard.post {
            binding.overlayCard.pivotY =
                if (fromBottom) binding.overlayCard.height.toFloat() else 0f
            binding.overlayCard.animate()
                .scaleY(1f)
                .setDuration(600)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
        animateCardViews(binding.overlayCard)

        if (question.equals("No question found", ignoreCase = true)) {
            handleNoQuestionCase()
        } else {
            handleValidQuestionCase()
        }
    }

    private fun handleNoQuestionCase() {
        binding.btnDone.text = getString(R.string.change_category)
        binding.btnForfeit.text = getString(R.string.add_question)

        binding.btnDone.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            navigateTo(R.id.action_selectionFragment_to_spinWheelFragment)
            OrientationHelper.unlock(requireActivity())

        }

        binding.btnForfeit.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            OrientationHelper.unlock(requireActivity())
            findNavController().navigate(R.id.action_selectionFragment_to_addCustomQuestionsFragment)
        }
    }

    private fun handleValidQuestionCase() {
        binding.btnDone.text = getString(R.string.done)
        binding.btnForfeit.text = getString(R.string.forfeit)

        binding.btnDone.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            GameSession.addScore(winnerName)
            val score = GameSession.getScore(winnerName)
            Toast.makeText(requireContext(), "$winnerName score: $score", Toast.LENGTH_SHORT).show()
            closeOverlayAndReturn()
            OrientationHelper.unlock(requireActivity())

        }

        binding.btnForfeit.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            closeOverlayAndReturn()
            OrientationHelper.unlock(requireActivity())

        }
    }

    private fun closeOverlayAndReturn() {
        binding.overlayCard.animate()
            .scaleY(0f)
            .setDuration(400)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                if (!isAdded || _binding == null) return@withEndAction

                binding.overlayContainer.visibility = View.GONE
                binding.ivtruthBackground.visibility = View.VISIBLE
                binding.ivdareBackground.visibility = View.VISIBLE
                binding.ivPlayer.visibility = View.VISIBLE
                binding.tvPlayerName.visibility = View.VISIBLE
                navigateTo(R.id.action_selectionFragment_to_spinWheelFragment)
            }
            .start()
    }

    private fun navigateTo(destination: Int) {
        try {
            if (!isAdded || view == null || _binding == null) return
            val navController = findNavController()
            if (navController.currentDestination?.id == R.id.selectionFragment) {
                val bundle = Bundle().apply { putInt("selected_category", selectedCategory) }
                navController.navigate(destination, bundle)
            }
        } catch (_: Exception) {
        }
    }

    private fun animateCardViews(cardView: View) {
        val title = cardView.findViewById<TextView>(R.id.tvCardTitle)
        val question = cardView.findViewById<TextView>(R.id.tvCardQuestion)
        val emoji = cardView.findViewById<ImageView>(R.id.emojiImage)
        val forfeit = cardView.findViewById<Button>(R.id.btnForfeit)
        val done = cardView.findViewById<Button>(R.id.btnDone)

        val views = listOf(title, emoji, question, forfeit, done)
        var delay = 190L
        for (child in views) {
            child.scaleX = 0.5f
            child.scaleY = 0.5f
            child.alpha = 0f
            child.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setStartDelay(delay)
                .setDuration(400)
                .setInterpolator(OvershootInterpolator())
                .start()
            delay += 150
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
