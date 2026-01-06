package com.truthdare.spinthebottle.data.model.repository

import androidx.lifecycle.LiveData
import com.truthdare.spinthebottle.data.model.dao.PlayerDao
import com.truthdare.spinthebottle.data.model.Player

class PlayerRepository(private val playerDao: PlayerDao) {

    val allPlayers: LiveData<List<Player>> = playerDao.getAllPlayers()

    suspend fun insert(player: Player) {
        playerDao.insert(player)
    }

    suspend fun delete(player: Player) {
        playerDao.delete(player)
    }

    suspend fun getPlayerCount(): Int {
        return playerDao.getCount()
    }
}
