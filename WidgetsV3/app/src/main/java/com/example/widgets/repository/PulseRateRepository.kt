package com.example.widgets.repository


import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.LiveData
import com.example.widgets.dao.PulseRateDao
import com.example.widgets.data.PulseRate
import kotlinx.coroutines.delay

class PulseRateRepository(
    private val pulseDao: PulseRateDao,
    private val context: Context? = null
) {


    suspend fun insertPulseRate(pulseRate: Int) {
        try {

            val newRecord = PulseRate(pulseRate = pulseRate)
            pulseDao.insertPulseRate(newRecord)
            delay(100)

            notifyWidget()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getLatestPulseRate(): LiveData<PulseRate?> {
        return pulseDao.getLatestPulseRateLiveData()
    }

    private fun notifyWidget() {
        if (context != null) {
            try {

                val intent = Intent().apply {
                    action = "com.example.widgets.UPDATE_WIDGET"
                }

                context.sendBroadcast(intent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
