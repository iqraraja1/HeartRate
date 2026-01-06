package com.truthdare.spinthebottle.ui.fragments

import android.animation.ObjectAnimator
import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.button.MaterialButton
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.data.model.VictimPlayer
import com.truthdare.spinthebottle.databinding.FragmentAddVictimPlayersBinding
import com.truthdare.spinthebottle.ui.adapters.PlayerVictimAdapter
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.viewModel.VictimPlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


class AddVictimPlayersFragment : Fragment() {
    private var _binding: FragmentAddVictimPlayersBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: PlayerVictimAdapter
    private lateinit var viewModel: VictimPlayerViewModel

    private val PREF_NAME = "victim_prefs"
    private val KEY_DONT_SHOW = "dont_show_dialog"

    val baseName = "Player"
    var nextNumber = 1


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAddVictimPlayersBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(this).get(VictimPlayerViewModel::class.java)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        val prefs = requireContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val dontShowAgain = prefs.getBoolean(KEY_DONT_SHOW, false)

        if (!dontShowAgain) {
            showFirstTimeDialog()
        }

        setupRecyclerView()
        observePlayers()
        firstAddPlayers()
        insertPlayer()
        setupButtons()
    }

//    private fun showFirstTimeDialog() {
//        val dialogView = layoutInflater.inflate(R.layout.today_victim_dialog, null)
//        val dialog = Dialog(requireContext())
//        dialog.setContentView(dialogView)
//        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
//        dialog.setCancelable(false)
//
//        dialog.window?.setLayout(
//            ViewGroup.LayoutParams.MATCH_PARENT,
//            ViewGroup.LayoutParams.MATCH_PARENT
//        )
//
//        val checkBox = dialog.findViewById<CheckBox>(R.id.cbDontShow)
//        val btnSeeMore = dialog.findViewById<MaterialButton>(R.id.btnSeeMore)
//
//        btnSeeMore.isEnabled = false
//        btnSeeMore.alpha = 0.5f
//
//        Handler(Looper.getMainLooper()).postDelayed({
//            btnSeeMore.isEnabled = true
//
//            ObjectAnimator.ofFloat(btnSeeMore, "alpha", 0.5f, 1f).apply {
//                duration = 2000
//                start()
//            }
//        }, 4000)
//
//        btnSeeMore.setOnClickListener {
//            if (checkBox.isChecked) {
//                saveDontShowAgain()   // save preference
//            }
//            dialog.dismiss()
//        }
//
//        dialog.show()
//    }


    private fun showFirstTimeDialog() {
        val dialogView = layoutInflater.inflate(R.layout.today_victim_dialog, null)
        val dialog = Dialog(requireContext())
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(false)

        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        val checkBox = dialog.findViewById<CheckBox>(R.id.cbDontShow)
        val btnSeeMore = dialog.findViewById<MaterialButton>(R.id.btnSeeMore)

        btnSeeMore.isEnabled = false
        btnSeeMore.alpha = 0.5f

        // --- Countdown timer (3,2,1) ---
        val totalTime = 3 // seconds
        var timeLeft = totalTime

        val countdownHandler = Handler(Looper.getMainLooper())

        val countdownRunnable = object : Runnable {
            override fun run() {
                if (timeLeft > 0) {
                    btnSeeMore.text = timeLeft.toString()
                    timeLeft--
                    countdownHandler.postDelayed(this, 1000)
                } else {
                    // After countdown ends → start fade animation
                    btnSeeMore.text = "Done"   // set original text here
                    btnSeeMore.isEnabled = true

                    ObjectAnimator.ofFloat(btnSeeMore, "alpha", 0.5f, 1f).apply {
                        duration = 2000 // 2 sec fade-in
                        start()
                    }
                }
            }
        }

        countdownHandler.post(countdownRunnable)

        // Button click
        btnSeeMore.setOnClickListener {
            if (checkBox.isChecked) {
                saveDontShowAgain()
            }
            dialog.dismiss()
        }

        dialog.show()
    }


    private fun saveDontShowAgain() {
        val prefs = requireContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DONT_SHOW, true).apply()
    }


    private fun setupRecyclerView() {
        adapter = PlayerVictimAdapter(
            mutableListOf(),
            onDeleteClick = { player ->
                val currentCount = adapter.itemCount
                if (currentCount <= 2) {
                    Toast.makeText(
                        requireContext(),
                        "Atleast 2 players required",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    viewModel.delete(player)
                }
            },
            onEditDone = { updatedPlayer ->
                lifecycleScope.launch(Dispatchers.IO) {
                    viewModel.update(updatedPlayer)
                }
            },
            onScrollRequest = { position ->
                scrollToItem(position)
            }
        )

        binding.recyclerPlayers.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerPlayers.adapter = adapter
    }

    // SIMPLE SCROLL
    private fun scrollToItem(position: Int) {
        binding.recyclerPlayers.postDelayed({
            val layoutManager = binding.recyclerPlayers.layoutManager as LinearLayoutManager
            layoutManager.scrollToPositionWithOffset(position, 200)
        }, 250)
    }


    private fun firstAddPlayers() {
        val prefs = requireContext().getSharedPreferences("app_prefs_flag", Context.MODE_PRIVATE)
        val isInitialPlayersAdded = prefs.getBoolean("initial_players_added", false)

        if (!isInitialPlayersAdded) {
            lifecycleScope.launch(Dispatchers.IO) {
                viewModel.insert(VictimPlayer(victimName = "${baseName}1", victimGender = "Male"))
                viewModel.insert(VictimPlayer(victimName = "${baseName}2", victimGender = "Male"))
            }
            prefs.edit().putBoolean("initial_players_added", true).apply()
        }
    }

    private fun insertPlayer() {
        binding.AddPlayerLayout.setOnClickListener {
            val existingPlayers = viewModel.allVictimPlayer.value ?: emptyList()

            if (existingPlayers.size >= 10) {
                Toast.makeText(
                    requireContext(),
                    "You can add a maximum of 10 players",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val existingNames = existingPlayers.map { it.victimName }
                while ("${baseName}$nextNumber" in existingNames) {
                    nextNumber++
                }
                val newName = "${baseName}$nextNumber"
                lifecycleScope.launch(Dispatchers.IO) {
                    viewModel.insert(VictimPlayer(victimName = newName, victimGender = "Male"))
                }
            }
        }
    }

    private fun observePlayers() {
        viewModel.allVictimPlayer.observe(viewLifecycleOwner) { players ->

            adapter.setPlayers(players)

            binding.recyclerPlayers.post {
                if (players.isNotEmpty()) {
                    binding.recyclerPlayers.smoothScrollToPosition(players.size - 1)
                }
            }
        }
    }


    private fun setupButtons() {
        binding.btnDoneMain.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            AnimUtils.pulseView(binding.btnDoneMain)
            binding.btnDoneMain.isEnabled = false

            binding.btnDoneMain.postDelayed({
                val navController = findNavController()
                if (navController.currentDestination?.id == R.id.addVictimPlayersFragment) {
                    navController.navigate(R.id.action_addVictimPlayersFragment_to_spinVictimFragment)
                }
                binding.btnDoneMain.isEnabled = true
            }, 500)
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_addVictimPlayersFragment_to_homeFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
    }

}