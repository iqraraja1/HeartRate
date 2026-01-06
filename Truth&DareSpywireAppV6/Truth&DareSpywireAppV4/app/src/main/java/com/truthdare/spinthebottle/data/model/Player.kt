package com.truthdare.spinthebottle.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.truthdare.spinthebottle.data.model.interfaces.WheelItem

@Entity(tableName = "players")
data class Player(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val gender:String,
    var score:Int
): WheelItem {
    override val displayName: String
        get() = name
}
