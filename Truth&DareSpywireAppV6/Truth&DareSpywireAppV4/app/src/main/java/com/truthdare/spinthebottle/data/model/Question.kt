package com.truthdare.spinthebottle.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "questions")
data class Question(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String,      // truth or dare
    val category: Int,  // friends,family,fun,crazy
    val text: String ,
    val isUserAdded: Boolean = false
)
