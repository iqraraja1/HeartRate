package com.truthdare.spinthebottle.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.card.MaterialCardView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.adapters.PlayersAdapter
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.ui.viewModel.PlayerViewModel
import com.truthdare.spinthebottle.databinding.FragmentAddPlayers2Binding
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AddPlayersFragment : Fragment() {

    private var _binding: FragmentAddPlayers2Binding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: PlayersAdapter
    private val viewModel: PlayerViewModel by viewModels()

    private var addPlayerDialog: AlertDialog? = null
    private var selectedGender = "Male"

    val baseName = "Player"
    var nextNumber = 2

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddPlayers2Binding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observePlayers()
        setupAddPlayerDialog()
        setupButtons()

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_multiple_players")
        }
    }


    /** --- Setup RecyclerView --- */
    private fun setupRecyclerView() {
        adapter = PlayersAdapter(mutableListOf()) { player ->
            viewModel.delete(player)
        }
        binding.recyclerPlayers.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerPlayers.adapter = adapter
    }

    /** --- Observe Player LiveData --- */
    private fun observePlayers() {
        viewModel.allPlayers.observe(viewLifecycleOwner) { players ->
            adapter.setPlayers(players)
        }
    }

    /** --- Setup Add Player Dialog (reused instance) --- */
    private fun setupAddPlayerDialog() {
        binding.AddPlayerLayout.setOnClickListener {
            AnimUtils.fadeClick(binding.AddPlayerLayout)
            showAddPlayerDialog()
        }
    }

    private fun showAddPlayerDialog() {
            val dialogView = layoutInflater.inflate(R.layout.add_every_player_design, null)
            val maleLayout = dialogView.findViewById<MaterialCardView>(R.id.male_layout1)
            val femaleLayout = dialogView.findViewById<MaterialCardView>(R.id.female_layout1)
            val playerName = dialogView.findViewById<EditText>(R.id.editPlayerName)
            val button = dialogView.findViewById<Button>(R.id.btnDone)

            val existingPlayers = viewModel.allPlayers.value ?: emptyList()

            val existingNames = existingPlayers.map { it.name }
            while ("${baseName}$nextNumber" in existingNames) {
                nextNumber++
            }
            val newName = "${baseName}$nextNumber"
            playerName.setText(newName)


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

                        nextNumber++

                        playerName.text?.clear()
                        addPlayerDialog?.dismiss()
                        hideKeyboard(playerName)
                    }
                }
            }
        addPlayerDialog?.show()
    }

    /** --- Setup Done / Back Buttons --- */
    private fun setupButtons() {
        binding.btnDoneMain.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            val players = viewModel.allPlayers.value ?: emptyList()

            if (players.size < 2) {
                showToast("Add at least 2 players!")
                return@setOnClickListener
            }

            AnimUtils.pulseView(binding.btnDoneMain)
            binding.btnDoneMain.isEnabled = false

            binding.btnDoneMain.postDelayed({
                val navController = findNavController()
                if (navController.currentDestination?.id == R.id.addPlayersFragment2) {
                    navController.navigate(R.id.action_addPlayersFragment2_to_categoryFragment)
                }
                binding.btnDoneMain.isEnabled = true
            }, 500)
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_addPlayersFragment2_to_homeFragment)
        }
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        addPlayerDialog = null
    }
}
