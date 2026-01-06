package com.example.widgets.viewModel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.widgets.AppDatabase
import com.example.widgets.dao.MoodTrackerDao
import com.example.widgets.data.MoodTracker
import com.example.widgets.repository.MoodTrackerRepository
import com.example.widgets.repository.PulseRateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ModeTrackerViewModel (application: Application) : AndroidViewModel(application) {

    private val repository: MoodTrackerRepository
    val moodDao :MoodTrackerDao


    init {
         moodDao = AppDatabase.getDatabase(application).moodTrackerDao()
        repository = MoodTrackerRepository(moodDao, application)
    }

    fun insert(mood: MoodTracker) = viewModelScope.launch(Dispatchers.IO) {
        Log.d("VM", " Insert: $mood")
        repository.insertPulseRate(mood)
    }

    fun getAllMoods() = moodDao.getAllMoods()

    fun deleteMood(mood: MoodTracker) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteMood(mood)
        }
    }



}