package com.truthdare.spinthebottle.ui.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController

import androidx.recyclerview.widget.LinearLayoutManager
import com.truthdare.spinthebottle.ui.adapters.AddCustomQuestionAdapter
import com.truthdare.spinthebottle.ui.adapters.DropdownAdapter
import com.truthdare.spinthebottle.ui.helper.VibrationHelper
import com.truthdare.spinthebottle.ui.viewModel.QuestionViewModel
import com.truthdare.spinthebottle.databinding.FragmentAddCustomQuestionsBinding
import kotlinx.coroutines.launch
import androidx.core.view.isVisible
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper

class AddCustomQuestionsFragment : Fragment() {

    private var _binding: FragmentAddCustomQuestionsBinding? = null
    private val binding get() = _binding!!


    private lateinit var viewModel: QuestionViewModel
    private lateinit var adapter: AddCustomQuestionAdapter
    private var questionType: String? = null
    private var selectedCategory: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        _binding = FragmentAddCustomQuestionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.addQuestionLayout.setOnTouchListener { v, _ ->
            val imm =
                requireActivity().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
            v.clearFocus()
            false
        }

        questionType = "truth"
        binding.tvdare.backgroundTintList = null
        binding.tvdare.setBackgroundResource(R.drawable.bg_unselected)
        binding.tvtruth.setTextColor(Color.WHITE)

        binding.tvdare.setTextColor(Color.BLACK)
        binding.tvtruth.backgroundTintList = null
        binding.tvtruth.setBackgroundResource(R.drawable.truth_dare_gradient)


//        binding.btnAdd.isEnabled= false
//        binding.btnAdd.alpha= 0.5F


        binding.tvtruth.setOnClickListener {
            questionType = "truth"

            binding.tvdare.backgroundTintList = null
            binding.tvdare.setBackgroundResource(R.drawable.bg_unselected)
            binding.tvtruth.setTextColor(Color.WHITE)

            binding.tvdare.setTextColor(Color.BLACK)
            binding.tvtruth.backgroundTintList = null
            binding.tvtruth.setBackgroundResource(R.drawable.truth_dare_gradient)

//            checkValidation()
        }
        binding.tvdare.setOnClickListener {
            questionType = "dare"

            binding.tvtruth.backgroundTintList = null
            binding.tvtruth.setBackgroundResource(R.drawable.bg_unselected)
            binding.tvtruth.setTextColor(Color.BLACK)

            binding.tvdare.setTextColor(Color.WHITE)
            binding.tvdare.backgroundTintList = null
            binding.tvdare.setBackgroundResource(R.drawable.truth_dare_gradient)
        }

        val items =
            listOf("Hard", "Family", "Kids", "Teen", "Adult", "Boys", "Girls", "Couple", "Other")
        val adapter1 = DropdownAdapter(items) { selected ->
            binding.tvSelected.text = selected
            selectedCategory = if (selected == "Other") "Custom" else selected
            binding.rvDropdown.visibility = View.GONE
        }

        binding.rvDropdown.adapter = adapter1
        binding.rvDropdown.layoutManager = LinearLayoutManager(requireContext())

        // Toggle dropdown
        binding.spinnerHeader.setOnClickListener {
            binding.rvDropdown.visibility =
                if (binding.rvDropdown.isVisible) View.GONE else View.VISIBLE
        }


        viewModel = ViewModelProvider(this)[QuestionViewModel::class.java]

        adapter = AddCustomQuestionAdapter { question ->
            AlertDialog.Builder(requireContext())
                .setTitle("Delete Question")
                .setMessage("Are you sure you want to delete this question?")
                .setPositiveButton("Yes") { dialog, _ ->
                    viewModel.deleteQuestion(question)
                    Toast.makeText(
                        requireContext(),
                        "Question deleted successfully!",
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                }
                .setNegativeButton("No") { dialog, _ ->
                    dialog.dismiss()
                }
                .create()
                .show()
        }


        binding.rvcustomQuestions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvcustomQuestions.adapter = adapter

        lifecycleScope.launch {
            viewModel.questions.collect { list ->
                adapter.submitList(list.reversed())
            }
        }
        viewModel.loadUserQuestionsNew()

        viewModel.questionsCount.observe(viewLifecycleOwner) { count ->
            binding.tvCount.text = count.toString()
        }


        binding.editQuestion.setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard(v)
                binding.editQuestion.clearFocus()
                true
            } else {
                false
            }

        }

        binding.editQuestion.setOnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) {
                hideKeyboard(v)
            }
        }

        binding.btnAdd.setOnClickListener {
            hideKeyboard(binding.editQuestion)
            val text = binding.editQuestion.text.toString().trim()

            VibrationHelper.vibrate(requireContext())

            when {
                text.isEmpty() -> {
                    Toast.makeText(requireContext(), "Please enter a question!", Toast.LENGTH_SHORT)
                        .show()
                }

                questionType.isNullOrEmpty() -> {
                    Toast.makeText(
                        requireContext(),
                        "Please select a type (Truth or Dare)!",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                selectedCategory.isNullOrEmpty() -> {
                    Toast.makeText(
                        requireContext(),
                        "Please select a category!",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                else -> {
                    val intCategory = selectedCategory?.let { getCategoryNumber(it) }
                    if (intCategory != null) {
                        viewModel.addQuestion(questionType!!, text, intCategory)
                        Toast.makeText(requireContext(), "Successfully Added!", Toast.LENGTH_SHORT)
                            .show()
                    }
                    binding.editQuestion.text?.clear()
                }
            }
        }

        binding.btnBack.setOnClickListener {
            VibrationHelper.vibrate(requireContext())
            findNavController().navigate(R.id.action_addCustomQuestionsFragment_to_homeFragment)

        }

        activity?.let {
            AnalyticsHelper.getAnalyticsHelper(it)
                .logTapEvent("frg_add_question")
        }

    }

    private fun checkValidation() {
        val text = binding.editQuestion.text.toString().trim()

        val isValid =
            text.isNotEmpty() && questionType?.isNotEmpty() == true && selectedCategory?.isNotEmpty() == true

        binding.btnAdd.isEnabled = isValid
        binding.btnAdd.alpha = if (isValid) 1f else 0.5f
    }


    fun getCategoryNumber(selectedCategory: String): Int {
        return when (selectedCategory) {
            "Hard" -> 1
            "Family" -> 2
            "Kids" -> 3
            "Teen" -> 4
            "Adult" -> 5
            "Boys" -> 6
            "Girls" -> 7
            "Couple" -> 8
            "Custom" -> 9
            else -> 0
        }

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

