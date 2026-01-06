package com.truthdare.spinthebottle.ui.helper

import android.util.Log
import com.truthdare.spinthebottle.data.model.Player

object GameSession {

    val playerScores = mutableMapOf<String, Int>()


    fun initializePlayers(players: List<Player>) {
        val currentNames = playerScores.keys.toMutableSet()
        val newNames = players.map { it.name }.toSet()

        newNames.forEach { name ->
            if (name !in playerScores) {
                playerScores[name] = 0
            }
        }

        val removedPlayers = currentNames - newNames
        removedPlayers.forEach { name ->
            playerScores.remove(name)
        }

        Log.d("GameSession", "Updated player scores: $playerScores")
    }



    fun addScore(playerName: String) {
        val current = playerScores[playerName] ?: 0
        playerScores[playerName] = current + 1
    }

    fun getScore(playerName: String): Int {
        return playerScores[playerName] ?: 0
    }

    fun getAllScores(): Map<String, Int> = playerScores

    fun resetSession() {
        playerScores.clear()
    }
}
