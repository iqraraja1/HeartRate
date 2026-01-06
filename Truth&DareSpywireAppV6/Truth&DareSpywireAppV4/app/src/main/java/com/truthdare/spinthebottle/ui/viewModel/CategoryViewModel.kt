package com.truthdare.spinthebottle.ui.viewModel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class CategoryViewModel : ViewModel() {
    private val _selectedCategory = MutableLiveData<Int>(0) // default = 0 (first page)
    val selectedCategory: LiveData<Int> get() = _selectedCategory

    fun setCategory(category: Int) {
        _selectedCategory.value = category
    }
}
