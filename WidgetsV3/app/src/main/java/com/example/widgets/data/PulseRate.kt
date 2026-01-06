package com.example.widgets.data

import android.health.connect.datatypes.units.Percentage
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date
@Entity(tableName = "PulseRate")
data class PulseRate(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val pulseRate : Int,
    val dateTime: Date = Date()
//    val stressPercentage:Int,
//    val tensionPercentage: Int,
//    val energyPercentage: Int
)