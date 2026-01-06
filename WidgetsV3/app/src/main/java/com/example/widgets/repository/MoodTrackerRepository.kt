package com.example.widgets.repository

import android.content.Context
import com.example.widgets.dao.MoodTrackerDao
import com.example.widgets.dao.PulseRateDao
import com.example.widgets.data.MoodTracker
import com.example.widgets.data.PulseRate
import kotlinx.coroutines.delay


 class MoodTrackerRepository(
    private val moodDao: MoodTrackerDao,
    private val context: Context? = null
) {


    suspend fun insertPulseRate(mood: MoodTracker) {
        try {
            moodDao.insert(mood)
            delay(100)


        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

     fun deleteMood(mood: MoodTracker) {
           moodDao.delete(mood)
     }
 }