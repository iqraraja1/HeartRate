package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.Calendar
import java.util.concurrent.TimeUnit

class WeekendNotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        return try {
            // Send weekend notification
            val randomMessage = NotificationConstants.WEEKEND_MESSAGES.random()
            NotificationHelper.showNotification(
                context = context,
                title = "Truth & Dare",
                message = randomMessage
            )

            // Schedule next Friday or Saturday
            scheduleNextWeekendWorker(context)

            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    companion object {
        fun scheduleNextWeekendWorker(context: Context) {
            val calendar = Calendar.getInstance()
            val today = calendar.get(Calendar.DAY_OF_WEEK)

            // Determine next Friday or Saturday
            val daysUntilNextWeekend = when (today) {
                Calendar.FRIDAY -> 1    // Next Saturday
                Calendar.SATURDAY -> 6  // Next Friday
                Calendar.SUNDAY -> 5    // Next Friday
                Calendar.MONDAY -> 4    // Friday
                Calendar.TUESDAY -> 3
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 1
                else -> 1
            }

            // Convert to minutes
            val delayMinutes = daysUntilNextWeekend * 24 * 60L

            val nextWork = OneTimeWorkRequestBuilder<WeekendNotificationWorker>()
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .build()

            // Use unique work to prevent duplicates
            WorkManager.getInstance(context).enqueueUniqueWork(
                "WEEKEND_NOTIFICATION",
                ExistingWorkPolicy.REPLACE,
                nextWork
            )
        }

        // Recovery check: if app launches and no weekend worker scheduled, schedule it
        fun ensureScheduled(context: Context) {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkLiveData("WEEKEND_NOTIFICATION")
                .observeForever { workInfos ->
                    if (workInfos.isNullOrEmpty()) {
                        scheduleNextWeekendWorker(context)
                    }
                }
        }
    }
}
