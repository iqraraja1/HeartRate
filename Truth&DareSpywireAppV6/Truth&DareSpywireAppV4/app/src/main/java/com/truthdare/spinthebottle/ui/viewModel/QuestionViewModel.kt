package com.truthdare.spinthebottle.ui.viewModel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.truthdare.spinthebottle.data.model.repository.QuestionRepository
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import com.truthdare.spinthebottle.data.model.Question
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class QuestionViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: QuestionRepository
    private val _questions = MutableStateFlow<List<Question>>(emptyList())
    val questions: StateFlow<List<Question>> = _questions
    private val _questionsCount = MutableLiveData<Int>()
    val questionsCount: LiveData<Int> = _questionsCount


    private var currentType: String = ""

    init {
        val dao = AppDatabase.getDatabase(application).questionDao()
        repo = QuestionRepository(dao)
    }

    fun insertQuestions(list: List<Question>) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.insertAll(list)
        }
    }

    suspend fun getRandomQuestion(type: String, category: Int): Question? {
        val list = repo.getQuestionsByTypeAndCategory(type, category)
        return if (list.isNotEmpty()) list.random() else null
    }


    fun loadUserQuestions(type: String) {
        viewModelScope.launch {
            repo.getUserQuestionsByType(type).collect { list ->
                _questions.value = list
            }
        }
    }
//new
    fun loadUserQuestionsNew() {
        viewModelScope.launch {
            repo.getUserQuestionsByTypeNew().collect { list ->
                _questions.value = list
                _questionsCount.value = list.size
            }
        }
    }

    fun addQuestion(type: String, text: String, category: Int) {
        viewModelScope.launch {
            repo.addQuestion(type, text, category)
        }
    }

    fun deleteQuestion(question: Question) {
        viewModelScope.launch {
            repo.deleteQuestion(question)
        }
    }
}
