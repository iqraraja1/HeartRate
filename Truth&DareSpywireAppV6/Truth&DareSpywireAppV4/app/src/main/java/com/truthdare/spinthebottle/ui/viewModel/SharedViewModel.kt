package com.truthdare.spinthebottle.ui.viewModel

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class SharedViewModel : ViewModel() {
    val shareAppEvent = MutableLiveData<Unit>()

    fun triggerShare() {
        shareAppEvent.value = Unit
    }
}
