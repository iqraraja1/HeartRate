package com.truthdare.spinthebottle

import android.app.Application
import android.util.Log
import com.truthdare.spinthebottle.ui.helper.DatabaseSeeder
import com.truthdare.spinthebottle.ui.helper.NotificationHelper
import com.truthdare.spinthebottle.data.model.repository.QuestionRepository
import com.truthdare.spinthebottle.data.model.dao.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.workDataOf
import com.truthdare.spinthebottle.data.LastGamePrefs
import com.truthdare.spinthebottle.ui.helper.NotificationWorker
import com.truthdare.spinthebottle.ui.helper.WeekendNotificationWorker
import java.util.concurrent.TimeUnit

class MyApplication : Application() {

    companion object {
        private const val TAG = "MyApplication"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("MyApplication", "App Started ")
        // Database init
        val db = AppDatabase.getDatabase(this)
        val repo = QuestionRepository(db.questionDao())

        CoroutineScope(Dispatchers.IO).launch {
            DatabaseSeeder(this@MyApplication, db, repo).seed()
        }
        val prefs = LastGamePrefs(this)
        // Schedule first 24h notification if never scheduled
//        if (!prefs.isFirstNotificationScheduled()) {
//            val firstWork =
//                OneTimeWorkRequestBuilder<NotificationWorker>()
//                    .setInitialDelay(24, TimeUnit.HOURS)
//                    .setInputData(workDataOf("initial" to true))
//                    .build()
//            WorkManager.getInstance(this).enqueueUniqueWork(
//                "FIRST_24H_NOTIFICATION",
//                ExistingWorkPolicy.KEEP,
//                firstWork
//            )
//            prefs.setFirstNotificationScheduled(true)
//        }

        // --- Update last app open time ---
        val currentTime = System.currentTimeMillis()
        prefs.setLastAppOpenTime(currentTime)

        val testDelayMillis = 2 * 60 * 1000L // 2 minutes in milliseconds
        //        val delayMillis = testDelayMillis - (currentTime - prefs.getLastAppOpenTime()) //  for testing purpose 2 min delay

        val delayMillis = 24 * 60 * 60 * 1000L - (currentTime - prefs.getLastAppOpenTime())

        val firstWork = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("initial" to true))
            .build()

        WorkManager.getInstance(this).enqueueUniqueWork(
            "FIRST_24H_NOTIFICATION",
            ExistingWorkPolicy.REPLACE,
            firstWork
        )

        // Ensure 72h repeating notification is scheduled
        WorkManager.getInstance(this)
            .getWorkInfosForUniqueWorkLiveData("REPEATING_72H_NOTIFICATION")
            .observeForever { workInfos ->
                if (workInfos.isNullOrEmpty()) {
                    val nextWork = OneTimeWorkRequestBuilder<NotificationWorker>()
                        .setInitialDelay(72, TimeUnit.HOURS)
                        .build()
                    WorkManager.getInstance(this).enqueueUniqueWork(
                        "REPEATING_72H_NOTIFICATION",
                        ExistingWorkPolicy.REPLACE,
                        nextWork
                    )
                }
            }

        // Schedule weekend notifications if not already scheduled
        val workerPrefs = getSharedPreferences("worker_prefs", MODE_PRIVATE)
        if (!workerPrefs.getBoolean("weekend_scheduled", false)) {
            WeekendNotificationWorker.scheduleNextWeekendWorker(this)
            workerPrefs.edit().putBoolean("weekend_scheduled", true).apply()
        }
        // Ensure weekend worker is scheduled in case app was killed
        WeekendNotificationWorker.ensureScheduled(this)
    }
}
