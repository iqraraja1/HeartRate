package com.truthdare.spinthebottle.data.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.VictimPlayer

@Dao
interface VictimPlayerDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(victimPlayer: VictimPlayer)

    @Delete
    suspend fun delete(victimPlayer: VictimPlayer)

    @Query("SELECT * FROM victimPlayer")
    fun getAllVictimPlayers(): LiveData<List<VictimPlayer>>

    @Update
    fun update(player: VictimPlayer)
}