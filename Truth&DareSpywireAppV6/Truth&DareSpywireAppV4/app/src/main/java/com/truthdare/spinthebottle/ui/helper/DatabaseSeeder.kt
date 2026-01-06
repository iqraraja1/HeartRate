package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import android.util.Log
import com.truthdare.spinthebottle.data.model.repository.QuestionRepository
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import com.truthdare.spinthebottle.data.model.Question
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.truthdare.spinthebottle.data.model.Notification
import com.truthdare.spinthebottle.data.model.dao.NotificationDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.io.InputStreamReader

//val (lastDarePlayer, lastDareText) = lastGamePrefs.getLastDare()


class DatabaseSeeder(
    private val context: Context,
    private val db: AppDatabase,
    private val repo : QuestionRepository
) {
    private val pref = SharedPrefHelper(context)
     fun seed() {
         Log.d("in seed","")
        if (pref.isFirstLaunch()) {
            Log.d("isfirstlaunch ","${pref.isFirstLaunch()}")
            val truths = loadQuestionsFromFile("truths.json","truth")
            val dares = loadQuestionsFromFile("dares.json", "dare")
            val notifications = loadNotificationsFromFile()

            GlobalScope.launch(Dispatchers.IO) {
                try {
                    repo.insertAll(truths + dares)
                    Log.d("Seeder", "Inserted: ${truths.size + dares.size} questions")

                    db.notificationDao().insertAll(notifications)
                    Log.d("Seeder", "Notifiction Inserted: ${notifications.size} notifications")

                    pref.setFirstLaunchDone()
                } catch (e: Exception) {
                    Log.e("Seeder", "Insert failed", e)
                }
            }

        }
    }


    data class JsonQuestion(val category: String, val question: String)
    private fun loadQuestionsFromFile(fileName: String, type: String): List<Question> {
        val list = mutableListOf<Question>()
        val inputStream = context.assets.open(fileName)
        val reader = InputStreamReader(inputStream)
        val typeToken = object : TypeToken<List<JsonQuestion>>() {}.type
        val jsonList: List<JsonQuestion> = Gson().fromJson(reader, typeToken)
        reader.close()

        for (item in jsonList) {
            val categoryInt = when (item.category) {
                "Hard" -> CategoriesConstants.HARD
                "Family" -> CategoriesConstants.FAMILY
                "Kids" -> CategoriesConstants.KIDS
                "Teen" -> CategoriesConstants.TEEN
                "Adult" -> CategoriesConstants.ADULT
                "Boys" -> CategoriesConstants.BOYS
                "Girls" -> CategoriesConstants.GIRLS
                "Couple" -> CategoriesConstants.COUPLE
                "Custom" ->CategoriesConstants.CUSTOM
                else -> -1
            }
            list.add(Question(type = type, category = categoryInt, text = item.question))
        }
        return list
    }

    private fun loadNotificationsFromFile(): List<Notification> {
        val inputStream = context.assets.open("notifications.json")
        val reader = InputStreamReader(inputStream)
        val typeToken = object : TypeToken<List<NotificationJson>>() {}.type
        val jsonList: List<NotificationJson> = Gson().fromJson(reader, typeToken)
        reader.close()

        return jsonList.map { json ->
            Notification(
                messageId = json.id,
                message = json.message
            )
        }
    }

    data class NotificationJson(
        val id: Int,
        val message: String
    )
}
