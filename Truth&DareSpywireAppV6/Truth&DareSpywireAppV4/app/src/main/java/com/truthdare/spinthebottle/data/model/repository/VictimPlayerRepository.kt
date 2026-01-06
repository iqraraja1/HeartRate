package com.truthdare.spinthebottle.data.model.repository

import androidx.lifecycle.LiveData
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.VictimPlayer
import com.truthdare.spinthebottle.data.model.dao.VictimPlayerDao

class VictimPlayerRepository(private val victimPlayerDao: VictimPlayerDao) {

    val allVictimPlayers: LiveData<List<VictimPlayer>> = victimPlayerDao.getAllVictimPlayers()

    suspend fun insert(victim: VictimPlayer) {
        victimPlayerDao.insert(victim)
    }

    suspend fun delete(victim: VictimPlayer) {
        victimPlayerDao.delete(victim)
    }

    fun update(player: VictimPlayer) {
        victimPlayerDao.update(player)
    }
}