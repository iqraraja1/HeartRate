package com.example.widgets.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.example.widgets.helpers.DateConverter
import com.example.widgets.helpers.MoodType
import java.util.Date

@Entity(tableName = "moodTracker")
data class MoodTracker(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val moodType: Int,
    @TypeConverters(DateConverter::class)
    val moodDate: Date,
    @TypeConverters(DateConverter::class)
    val moodTime: Date,

    val note: String? = null, // Optional user note
)
