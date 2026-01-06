package com.truthdare.spinthebottle.ui.viewModel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.repository.PlayerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PlayerRepository
    val allPlayers: LiveData<List<Player>>
    public var recyclerViewStateSave:Int = 1

    init {
        val playerDao = AppDatabase.getDatabase(application).playerDao()
        repository = PlayerRepository(playerDao)
        allPlayers = repository.allPlayers
    }

    fun insert(player: Player) = viewModelScope.launch(Dispatchers.IO) {
        repository.insert(player)
    }

    fun delete(player: Player) = viewModelScope.launch(Dispatchers.IO) {
        repository.delete(player)
    }

    fun delete1(player: Player) = viewModelScope.launch(Dispatchers.IO) {
        repository.delete(player)
    }

    suspend fun getPlayerCount(): Int = repository.getPlayerCount()

}
