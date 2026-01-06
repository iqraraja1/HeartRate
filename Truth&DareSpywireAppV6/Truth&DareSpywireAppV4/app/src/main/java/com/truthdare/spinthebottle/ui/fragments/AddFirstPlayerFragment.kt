package com.truthdare.spinthebottle.ui.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.databinding.FragmentAddFirstPlayerBinding
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import com.truthdare.spinthebottle.ui.viewModel.PlayerViewModel

class AddFirstPlayerFragment : Fragment() {

    private var _binding: FragmentAddFirstPlayerBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: PlayerViewModel

    private var selectedGender = "Male"
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddFirstPlayerBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(this).get(PlayerViewModel::class.java)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.playerCard.maleLayout1.alpha = 1f
        binding.playerCard.femaleLayout1.alpha = 0.3f

        binding.playerCard.editPlayerName.setText("Player 1")

        // Hide keyboard on touch outside
        binding.root.setOnTouchListener { v, _ ->
            hideKeyboard(v)
            v.clearFocus()
            false
        }


        binding.playerCard.maleLayout1.setOnClickListener {
            selectGender(true)
        }

        binding.playerCard.femaleLayout1.setOnClickListener {
            selectGender(false)
        }

        binding.playerCard.btnDone.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            AnimUtils.bounceView(it)

            val name = binding.playerCard.editPlayerName.text.toString().trim()
            if (name.isNotEmpty()) {
                viewModel.insert(Player(name = name, gender = selectedGender, score = 0))
                binding.playerCard.editPlayerName.text?.clear()
                Toast.makeText(requireContext(), "Player Added!", Toast.LENGTH_SHORT).show()
                findNavController().navigate(R.id.action_addFirstPlayer_to_addPlayersFragment2)
            } else {
                Toast.makeText(requireContext(), "Enter name and select gender", Toast.LENGTH_SHORT)
                    .show()
            }
            hideKeyboard(it)
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_addFirstPlayer_to_homeFragment)
        }

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_add_first_player")
        }
    }

    fun selectGender(isMale: Boolean) {
        selectedGender = if (isMale) "Male" else "Female"
        binding.playerCard.maleLayout1.alpha = if (isMale) 1f else 0.3f
        binding.playerCard.femaleLayout1.alpha = if (isMale) 0.3f else 1f
    }


    private fun hideKeyboard(view: View) {
        val imm =
            requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}
