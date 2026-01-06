package com.truthdare.spinthebottle.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification")
data class Notification(

    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val messageId: Int,
    val message: String
)