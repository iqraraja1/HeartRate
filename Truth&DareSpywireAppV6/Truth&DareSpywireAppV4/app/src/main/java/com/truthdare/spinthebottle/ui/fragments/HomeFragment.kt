package com.truthdare.spinthebottle.ui.fragments


import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ads.interstitial.AdmobInterstitial
import com.truthdare.spinthebottle.databinding.FragmentHomeBinding
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.SoundHelper
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import com.truthdare.spinthebottle.ui.prefs.PrefsManager
import com.truthdare.spinthebottle.ui.viewModel.PlayerViewModel
import com.truthdare.spinthebottle.ui.viewModel.SharedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeFragment : Fragment() {
    private lateinit var prefsManager: PrefsManager

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlayerViewModel by viewModels()
    private val sharedViewModel: SharedViewModel by viewModels({ requireActivity() })

    private val admobInterstitial by lazy { AdmobInterstitial() }


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it).logTapEvent("frg_home")
        }
        prefsManager = PrefsManager(requireContext())
        scrollToPosition()

        setupMusicState()
        setupSoundAsync()
        setupListeners()
        observeSharedEvents()



        // victim player layout
        binding.blueIcon.setOnClickListener {
            VibrationHelper.vibrate(requireContext())

            AnimUtils.bounceView(binding.victimLayout)
            AnimUtils.bounceView(binding.blueIcon)
            AnimUtils.bounceView(binding.ivVictimPlayer)
            view.isEnabled = false
            val navController = findNavController()

            binding.blueIcon.postDelayed({
                if (navController.currentDestination?.id == R.id.homeFragment) {
                    findNavController().navigate(R.id.action_homeFragment_to_addVictimPlayersFragment)
                }
                view.isEnabled = true

            }, 500)

        }

        binding.victimLayout.setOnClickListener {
            VibrationHelper.vibrate(requireContext())

            AnimUtils.bounceView(binding.victimLayout)
            AnimUtils.bounceView(binding.blueIcon)
            AnimUtils.bounceView(binding.ivVictimPlayer)
            view.isEnabled = false
            val navController = findNavController()
            binding.victimLayout.postDelayed({
                if (navController.currentDestination?.id == R.id.homeFragment) {
                    findNavController().navigate(R.id.action_homeFragment_to_addVictimPlayersFragment)
                }
                view.isEnabled = true

            }, 500)
        }

    }

    private fun scrollToPosition() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val orientation = resources.configuration.orientation
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            binding.main.post {
                binding.main.fullScroll(View.FOCUS_DOWN)
            }
        }
    }


    /** ✅ Initialize sound effects off main thread (prevents slow start) */
    private fun setupSoundAsync() {
        lifecycleScope.launch(Dispatchers.Default) {
            runCatching { SoundHelper.initSoundEffects(requireContext()) }
        }
    }


    private fun setupListeners() {
        binding.ivmusic.setOnClickListener {
            AnimUtils.pulseView(it)
            SoundHelper.toggleBackgroundMusic()
            updateMusicIcon()
        }

        // ⚙️ Settings
        binding.ivsetting.setOnClickListener {
            AnimUtils.pulseView(it)
            findNavController().navigate(R.id.action_homeFragment_to_settingFragment2)
        }

        // 📣 Share app
        binding.ivshare.setOnClickListener {
            AnimUtils.pulseView(it)
            shareAppLink()
        }

        // 📖 Instructions
        val howToPlayClick: (View) -> Unit = { v ->
            VibrationHelper.vibrate(requireContext())
            AnimUtils.pulseView(v)
            v.isEnabled = false
            v.postDelayed({
                try {
                    activity?.let {
                        admobInterstitial.showInterstitialAd(it) {
                            try {
                                val navController = findNavController()
                                if (navController.currentDestination?.id == R.id.homeFragment) {
                                    navController.navigate(R.id.action_homeFragment_to_howToPlayFragment)
                                }
                                v.isEnabled = true
                            } catch (_: Exception) {
                            }
                        }
                    }

                } catch (_: Exception) {
                }
            }, 500)
        }
        binding.instructionsLayout.setOnClickListener(howToPlayClick)
        binding.btnSeeMore.setOnClickListener(howToPlayClick)

        val classicClick: (View) -> Unit = { v ->
            VibrationHelper.vibrate(requireContext())
            AnimUtils.bounceView(binding.classicLayout)
            AnimUtils.bounceView(binding.pinkicon)
            AnimUtils.bounceView(binding.ivclassic)

            v.isEnabled = false
            v.postDelayed({
                lifecycleScope.launch(Dispatchers.IO) {
                    val count = viewModel.getPlayerCount() // safe, suspend function

                    withContext(Dispatchers.Main) {
                        activity?.let {

                            admobInterstitial.showInterstitialAd(it) {
                                try {
                                    val navController = findNavController()
                                    if (navController.currentDestination?.id == R.id.homeFragment) {
                                        val destination =
                                            if (count == 0) R.id.action_homeFragment_to_addFirstPlayer
                                            else R.id.action_homeFragment_to_addPlayersFragment2
                                        navController.navigate(destination)
                                    }
                                    v.isEnabled = true
                                } catch (_: Exception) {
                                }
                            }
                        }

                    }
                }
            }, 500)

            activity?.let {
                AnalyticsHelper.getAnalyticsHelper(it).logTapEvent("btn_home_classic")
            }
        }

        binding.classicLayout.setOnClickListener(classicClick)
        binding.pinkicon.setOnClickListener(classicClick)

        val customClick: (View) -> Unit = { v ->
            VibrationHelper.vibrate(requireContext())
            AnimUtils.bounceView(binding.questionLayout)
            AnimUtils.bounceView(binding.yellowIcon)
            AnimUtils.bounceView(binding.ivplayFriend)
            v.isEnabled = false
            v.postDelayed({
                activity?.let {
                    admobInterstitial.showInterstitialAd(it) {
                        try {

                            val navController = findNavController()
                            if (navController.currentDestination?.id == R.id.homeFragment) {
                                navController.navigate(R.id.action_homeFragment_to_addCustomQuestionsFragment)
                            }
                            v.isEnabled = true
                        } catch (_: Exception) {
                        }
                    }
                }

            }, 500)

            activity?.let {
                AnalyticsHelper.getAnalyticsHelper(it).logTapEvent("btn_home_questions")
            }
        }
        binding.questionLayout.setOnClickListener(customClick)
        binding.yellowIcon.setOnClickListener(customClick)


    }

    private fun observeSharedEvents() {
        sharedViewModel.shareAppEvent.observe(viewLifecycleOwner) { shareAppLink() }
    }

    private fun setupMusicState() {
        SoundHelper.init(requireContext())
        binding.ivmusic.post {
            updateMusicIcon()
        }
//        updateMusicIcon()
    }

    private fun updateMusicIcon() {
        binding.ivmusic.setImageResource(
            if (SoundHelper.isMusicPlaying()) R.drawable.musicicon else R.drawable.ivmusic_off
        )
    }

    private fun shareAppLink() {
        val appPackageName = requireContext().packageName
        val shareLink = "https://play.google.com/store/apps/details?id=$appPackageName"
        val message = """
            Let's play Truth & Dare together!
            Download now: $shareLink
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Truth & Dare Game")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(intent, "Share via"))
    }

    override fun onResume() {
        super.onResume()
        updateMusicIcon()

        checkRatingDialogShown()
    }

    private fun checkRatingDialogShown() {
        if (!prefsManager.getIsRatingDialogShown() && mHomeScreenCount >= 3 && !isRatingShown) {
            showRateUsDialog()
        } else {
            mHomeScreenCount++


        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        var mHomeScreenCount = 0;

        var isRatingShown: Boolean = false
    }

    private var selectedRating = 0
    private fun showRateUsDialog() {
        isRatingShown = true
        val dialog = Dialog(requireContext()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.rate_us_layout)
            setCancelable(false)
            window?.apply {
//                val metrics = resources.displayMetrics
//                val isLandscape = metrics.widthPixels > metrics.heightPixels
//                if (isLandscape) {
//                    // Landscape: smaller width, wrap height
//                    val width = (metrics.widthPixels * 0.66).toInt()
//                    window!!.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
//                }

                setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }

        val btnRate = dialog.findViewById<Button>(R.id.btnRate)
        val tvNotNow = dialog.findViewById<TextView>(R.id.tvNotNow)
        val starLayout = dialog.findViewById<LinearLayout>(R.id.llRatingStars)

        setupStarRating(starLayout, dialog)

        btnRate.setOnClickListener {
            if (selectedRating > 0) {
                dialog.dismiss()
                handleRatingSubmission(selectedRating)
            } else {
                Toast.makeText(requireContext(), "Please select a rating", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        tvNotNow.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun setupStarRating(starLayout: LinearLayout, dialog: Dialog) {
        selectedRating = 0
        val stars = listOf(
            starLayout.findViewById(R.id.star1),
            starLayout.findViewById(R.id.star2),
            starLayout.findViewById(R.id.star3),
            starLayout.findViewById(R.id.star4),
            starLayout.findViewById<ImageView>(R.id.star5)
        )
        stars.forEach { it.setImageResource(R.drawable.empty_star) }

        stars.forEachIndexed { index, star ->
            star.setOnClickListener {
                selectedRating = index + 1
                updateStarImages(stars)
                dialog.dismiss()
                handleRatingSubmission(selectedRating)
            }
        }
    }

    private fun updateStarImages(stars: List<ImageView>) {
        stars.forEachIndexed { index, star ->
            star.setImageResource(
                if (index < selectedRating) R.drawable.rate_us else R.drawable.empty_star
            )
        }
    }

    private fun handleRatingSubmission(rating: Int) {
        when {
            rating >= 5 -> {
                openPlayStore()
                prefsManager.setIsRatingDialogShown(true)
            }

            rating in 1..3 -> showFeedbackDialog()
            else -> Toast.makeText(requireContext(), "Please select a rating", Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun openPlayStore() {
        val appPackageName = context?.packageName
        try {
            // Try to open directly in Google Play app
            val intent = Intent(
                Intent.ACTION_VIEW, Uri.parse("market://details?id=$appPackageName")
            )
            intent.setPackage("com.android.vending") // Force Play Store
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            )
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Fallback to browser if Play Store not installed
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                "https://play.google.com/store/apps/details?id=$appPackageName".toUri()
            )
            startActivity(webIntent)
        }
    }

    private fun showFeedbackDialog() {
        val dialog = Dialog(requireContext()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.feedback_dialog_layout)
            setCancelable(true)
            window?.apply {
                setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
        }

        val etFeedback = dialog.findViewById<EditText>(R.id.etFeedback)
        val btnSubmit = dialog.findViewById<Button>(R.id.btnSubmitFeedback)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnCancelFeedback)

        btnSubmit.setOnClickListener {
            val feedback = etFeedback.text.toString().trim()
            if (feedback.isNotEmpty()) {
                sendFeedbackEmail(feedback, selectedRating)
                Toast.makeText(requireContext(), "Thank you for your feedback!", Toast.LENGTH_SHORT)
                    .show()
                dialog.dismiss()
            } else {
                Toast.makeText(requireContext(), "Please enter your feedback", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun sendFeedbackEmail(feedback: String, rating: Int) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf("spymarketing777@gmail.com"))
            putExtra(Intent.EXTRA_SUBJECT, "Truth or Dare App Feedback - $rating Stars")
            putExtra(Intent.EXTRA_TEXT, "Rating: $rating/5\n\nFeedback:\n$feedback")
        }
        try {
            startActivity(Intent.createChooser(intent, "Send Feedback"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), "No email app found", Toast.LENGTH_SHORT).show()
        }
    }

}
