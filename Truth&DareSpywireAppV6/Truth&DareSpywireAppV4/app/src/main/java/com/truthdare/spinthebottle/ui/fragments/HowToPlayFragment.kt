package com.truthdare.spinthebottle.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.databinding.FragmentHowToPlayBinding
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper

class HowToPlayFragment : Fragment() {

    private var _binding: FragmentHowToPlayBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHowToPlayBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_howToPlayFragment_to_homeFragment)
        }
        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_how_to_play")
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
