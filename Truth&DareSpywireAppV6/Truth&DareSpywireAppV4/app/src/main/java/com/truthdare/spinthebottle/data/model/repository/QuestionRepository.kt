package com.truthdare.spinthebottle.data.model.repository

import com.truthdare.spinthebottle.data.model.dao.QuestionDao
import com.truthdare.spinthebottle.data.model.Question
import kotlinx.coroutines.flow.Flow

class QuestionRepository(private val dao: QuestionDao) {
    suspend fun insertAll(questions: List<Question>) = dao.insertAll(questions)
    suspend fun getRandomQuestion(type: String): Question? = dao.getRandomQuestion(type)


    suspend fun insert(question: Question) {
        dao.insert(question)
    }

    fun getUserQuestionsByType(type: String): Flow<List<Question>> {
        return dao.getUserAddedQuestions(type)
    }
    fun getUserQuestionsByTypeNew(): Flow<List<Question>> {
        return dao.getUserAddedQuestionsNew()
    }

    suspend fun addQuestion(type: String, text: String, category: Int) {
        val question = Question(
            type = type,
            text = text,
            category = category,
            isUserAdded = true
        )
        dao.insert(question)
    }

    suspend fun deleteQuestion(question: Question) {
        dao.delete(question)
    }

    suspend fun getQuestionsByTypeAndCategory(type: String, category: Int): List<Question> {
         return  dao.getQuestionsByTypeAndCategory(type,category)
    }
}