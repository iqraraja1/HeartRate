package com.truthdare.spinthebottle.ui.fragments

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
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
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.SoundHelper
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.viewModel.SharedViewModel
import com.truthdare.spinthebottle.databinding.FragmentSetting2Binding
import androidx.core.net.toUri
import androidx.core.graphics.drawable.toDrawable
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import com.truthdare.spinthebottle.ui.prefs.PrefsManager

class SettingFragment : Fragment() {
    private lateinit var prefsManager: PrefsManager
    private var _binding: FragmentSetting2Binding? = null
    private val binding get() = _binding!!
    private var selectedRating = 0

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSetting2Binding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ViewModelProvider(requireActivity())[SharedViewModel::class.java] // lifecycle-safe
        prefsManager = PrefsManager(requireContext())
        setupControls()
    }


    /** ✅ All UI controls and click listeners */
    private fun setupControls() {
        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_settingFragment2_to_homeFragment)
        }

        // 🔊 Sound switch
        binding.switchSound.apply {
            isChecked = SoundHelper.isMusicEnabled()
            setOnCheckedChangeListener { _, checked ->
                VibrationHelper.vibrate(requireContext())
                SoundHelper.setMusicEnabled(checked, requireContext())
            }
        }

        // 💥 Vibration switch
        binding.switchVibration.apply {
            isChecked = VibrationHelper.isVibrationEnabled(requireContext())
            setOnCheckedChangeListener { _, checked ->
                VibrationHelper.vibrate(requireContext())
                VibrationHelper.setVibrationEnabled(requireContext(), checked)
            }
        }

        // 📣 Share app
        binding.shareLayout.setOnClickListener {
            AnimUtils.pulseView(it)
            shareAppLink()
        }

        // ⭐ Rate Us
        binding.rateUsLayout.setOnClickListener {
            AnimUtils.pulseView(it)
            it.postDelayed({
                if (!isAdded) return@postDelayed
                binding.constraintBg.visibility = View.GONE
                val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                if(isLandscape){
                    binding.tvSettingTitle.visibility = View.GONE
                }
                showRateUsDialog()
            }, 400)
        }

        // 🔐 Privacy Policy
        binding.privacyPolicyLayout.setOnClickListener {
            AnimUtils.pulseView(it)
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    "https://spywire-tech.blogspot.com/2025/10/truth-or-dare-spin-bottle-app.html".toUri()
                )
            )
        }

        // ℹ️ About Us (reserved for later)
        binding.aboutUsLayout.setOnClickListener { AnimUtils.pulseView(it) }

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_settings")
        }
    }

    /** ⭐ Rating dialog */
    private fun showRateUsDialog() {
        val dialog = Dialog(requireContext()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.rate_us_layout)
            setCancelable(false)
            window?.apply {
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
                resetDialogBackground()
            } else {
                Toast.makeText(requireContext(), "Please select a rating", Toast.LENGTH_SHORT)
                    .show()
            }
        }

        tvNotNow.setOnClickListener {
            dialog.dismiss()
            resetDialogBackground()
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
                resetDialogBackground()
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
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$appPackageName")
            )
            intent.setPackage("com.android.vending") // Force Play Store
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NO_HISTORY or
                        Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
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


    private fun resetDialogBackground() {
        binding.constraintBg.visibility = View.VISIBLE
        binding.tvSettingTitle.visibility = View.VISIBLE

    }

    private fun shareAppLink() {
        val appPackageName = requireContext().packageName
        val playStoreLink = "https://play.google.com/store/apps/details?id=$appPackageName"
        val message = """
            Let's play Truth & Dare together!
            Download the app now
            $playStoreLink
        """.trimIndent()

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Truth & Dare Game")
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(shareIntent, "Share via"))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
