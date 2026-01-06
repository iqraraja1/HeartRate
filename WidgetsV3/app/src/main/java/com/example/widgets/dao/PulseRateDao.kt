package com.example.widgets.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.widgets.data.PulseRate

@Dao
interface PulseRateDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend  fun insertPulseRate(pulseRate: PulseRate)

    @Query("SELECT * FROM PulseRate ORDER BY dateTime DESC LIMIT 1")
    suspend fun getLatestPulseRate(): PulseRate?

    @Query("SELECT * FROM PulseRate ORDER BY dateTime DESC LIMIT 1")
    fun getLatestPulseRateLiveData(): LiveData<PulseRate?>

}