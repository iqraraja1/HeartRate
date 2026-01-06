package com.example.widgets

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.widgets.dao.MoodTrackerDao
import com.example.widgets.dao.PulseRateDao
import com.example.widgets.data.MoodTracker
import com.example.widgets.data.PulseRate

@TypeConverters(Converters::class)
@Database(entities = [PulseRate::class,MoodTracker::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pulseRateDao(): PulseRateDao
    abstract fun moodTrackerDao(): MoodTrackerDao


    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                val tempInstance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "MeasurePulseRate"
                ).build()
                instance = tempInstance
                tempInstance
            }
        }
    }
}