package com.example.widgets.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.widgets.data.MoodTracker
import com.example.widgets.data.PulseRate

@Dao
interface MoodTrackerDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend  fun insert(mood: MoodTracker)

    @Query("SELECT * FROM moodTracker ORDER BY moodDate DESC")
    fun getAllMoods(): LiveData<List<MoodTracker>>

    @Delete
    fun delete(mood: MoodTracker)

}