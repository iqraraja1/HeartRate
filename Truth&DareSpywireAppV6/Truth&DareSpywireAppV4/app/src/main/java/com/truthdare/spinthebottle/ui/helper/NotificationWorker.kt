package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.truthdare.spinthebottle.data.LastGamePrefs
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import java.util.concurrent.TimeUnit

class NotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {

        try {
            val prefs = LastGamePrefs(context)
            val db = AppDatabase.getDatabase(context)
            val messageDao = db.notificationDao()

            val lastId = prefs.getLastNotificationId()

            var nextId = lastId + 1

            if (nextId > 14) nextId = 1

            val (lastTruthPlayer, lastTruthText) = prefs.getLastTruth()
            val (lastDarePlayer, lastDareText) = prefs.getLastDare()

            if (lastTruthPlayer == "Someone" && lastTruthText == "something" ||
                lastDarePlayer == "Someone" && lastDareText == "something"
            ) {

                if (nextId > 7) nextId = 1

            }
            Log.d("NotificationWorker", "Showing message ID = $nextId")

            // STEP 4: Fetch message from DB
            val notifMessage = messageDao.getMessageById(nextId)
            var messageText = notifMessage?.message ?: return Result.success()

            if (messageText.contains("{player_name}") || messageText.contains("{dare_text}")) {
                messageText = messageText
                    .replace("{player_name}", lastDarePlayer)
                    .replace("{dare_text}", lastDareText)

            } else if (messageText.contains("{truth_text}")) {
                messageText = messageText
                    .replace("{player_name}", lastTruthPlayer)
                    .replace("{truth_text}", lastTruthText)
            }

            NotificationHelper.showNotification(
                context = context,
                title = "Truth & Dare",
                message = messageText
            )

            prefs.saveLastNotificationId(nextId)

            scheduleNextWorker()

            return Result.success()

        } catch (e: Exception) {
            Log.e("NotificationWorker", "Error: ${e.message}")
            return Result.failure()
        }
    }

    private fun scheduleNextWorker() {
        val nextWork = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(72, TimeUnit.HOURS) // 72 hours
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "REPEATING_72H_NOTIFICATION",
            ExistingWorkPolicy.REPLACE, // ensures no duplicates
            nextWork
        )
    }

}


