package com.truthdare.spinthebottle.ui.viewModel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.truthdare.spinthebottle.data.model.Player
import com.truthdare.spinthebottle.data.model.VictimPlayer
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import com.truthdare.spinthebottle.data.model.repository.VictimPlayerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VictimPlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: VictimPlayerRepository
    val allVictimPlayer: LiveData<List<VictimPlayer>>

    init {
        val victimPlayerDao = AppDatabase.getDatabase(application).victimPlayerDao()
        repository = VictimPlayerRepository(victimPlayerDao)
        allVictimPlayer = repository.allVictimPlayers
    }

    fun insert(player: VictimPlayer) = viewModelScope.launch(Dispatchers.IO) {
        repository.insert(player)
    }

    fun delete(player: VictimPlayer) = viewModelScope.launch(Dispatchers.IO) {
        repository.delete(player)
    }

    fun update(player : VictimPlayer) = viewModelScope.launch(Dispatchers.IO){
        repository.update(player)
    }



}