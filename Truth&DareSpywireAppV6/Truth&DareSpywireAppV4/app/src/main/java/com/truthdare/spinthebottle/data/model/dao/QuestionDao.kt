package com.truthdare.spinthebottle.data.model.dao


import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.truthdare.spinthebottle.data.model.Question
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(questions: List<Question>)

    @Query("SELECT * FROM questions WHERE type = :type ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomQuestion(type: String): Question?

    @Query("SELECT * FROM questions WHERE type = :type AND isUserAdded = 1")
    fun getUserAddedQuestions(type: String): Flow<List<Question>>

    @Query("SELECT * FROM questions WHERE  isUserAdded = 1")
    fun getUserAddedQuestionsNew(): Flow<List<Question>>

    @Insert
    suspend fun insert(question: Question)

    @Delete
    suspend fun delete(question: Question)

    @Query("SELECT * FROM questions WHERE type = :type AND category = :category ")
    suspend fun getQuestionsByTypeAndCategory(type: String, category: Int): List<Question>


}
