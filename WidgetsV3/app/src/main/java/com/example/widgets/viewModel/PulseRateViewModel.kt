package com.example.widgets.viewModel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.example.widgets.AppDatabase
import com.example.widgets.data.PulseRate
import com.example.widgets.repository.PulseRateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PulseRateViewModel  (application: Application) : AndroidViewModel(application) {

    private val repository: PulseRateRepository

    init {
        val pulseDao = AppDatabase.getDatabase(application).pulseRateDao()
        repository = PulseRateRepository(pulseDao, application)  // add context
    }

    fun insertData(pulseRate: Int) = viewModelScope.launch(Dispatchers.IO) {
        Log.d("VM", " Insert: $pulseRate")
        repository.insertPulseRate(pulseRate)
    }
    fun getLatestPulseRate(): LiveData<PulseRate?> {
        return repository.getLatestPulseRate()
    }
}