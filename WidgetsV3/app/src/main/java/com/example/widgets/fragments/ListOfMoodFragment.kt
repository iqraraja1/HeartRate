package com.example.widgets.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.widgets.R
import com.example.widgets.adapters.MoodListAdapter
import com.example.widgets.databinding.FragmentListOfMoodBinding
import com.example.widgets.viewModel.ModeTrackerViewModel

class ListOfMoodFragment : Fragment() {
    private lateinit var moodAdapter: MoodListAdapter
    private var _binding: FragmentListOfMoodBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: ModeTrackerViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentListOfMoodBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(requireActivity().application)
        )[ModeTrackerViewModel::class.java]

        setupWindowInsets(view)


        // RecyclerView setup
        moodAdapter = MoodListAdapter()
        binding.rvMoodList.adapter = moodAdapter
        binding.rvMoodList.layoutManager = LinearLayoutManager(requireContext())

        viewModel.getAllMoods().observe(viewLifecycleOwner) { list ->
            moodAdapter.setData(list)
        }

        // Delete
        moodAdapter.setOnDeleteListener { mood ->
            viewModel.deleteMood(mood)  // You should have delete function in ViewModel
            Toast.makeText(requireContext(), "Item Deleted Successfully", Toast.LENGTH_SHORT).show()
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


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}