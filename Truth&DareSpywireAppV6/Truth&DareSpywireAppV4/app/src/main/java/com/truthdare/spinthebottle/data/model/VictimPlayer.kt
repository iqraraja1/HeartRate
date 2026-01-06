package com.truthdare.spinthebottle.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.truthdare.spinthebottle.data.model.interfaces.WheelItem

@Entity(tableName = "victimPlayer")

data class VictimPlayer(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    var victimName: String,
    val victimGender: String
) : WheelItem {
    override val displayName: String
        get() = victimName
}
