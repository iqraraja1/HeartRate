package com.example.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.work.WorkManager
import com.example.widgets.data.PulseRate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class NewAppWidget2 : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    // when user receve broadcast
    override fun onReceive(context: Context?, intent: Intent?) {
        super.onReceive(context, intent)

        if (intent?.action == "com.example.widgets.UPDATE_WIDGET") {
            Log.d("Widget", " Broadcast received!")

            if (context != null) {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val componentName = ComponentName(context, NewAppWidget2::class.java)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)

                Log.d("Widget","${appWidgetIds}")
                for (id in appWidgetIds) {
                    updateWidget(context, appWidgetManager, id)

                }

            }
        }
    }

     fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val database = AppDatabase.getDatabase(context)
                val latestBP = database.pulseRateDao().getLatestPulseRate()

                Log.d("Widget", " Latest: ${latestBP?.pulseRate}")


                withContext(Dispatchers.Main) {
                    val views = RemoteViews(context.packageName, R.layout.new_app_widget2)

                    val intent = Intent(context, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    views.setOnClickPendingIntent(R.id.addRecordLayout, pendingIntent)

                    if (latestBP != null) {
                        val text = "Last Record: ${latestBP.pulseRate} BPM"
                        views.setTextViewText(R.id.tvLastRecord, text)

                        Log.d("Widget", " Updated: $text")

//                       // Color
//                        val color = when {
//                            latestBP.pulseRate < 60 -> android.R.color.holo_blue_light
//                            latestBP.pulseRate > 100 -> android.R.color.holo_red_light
//                            else -> android.R.color.holo_green_light
//                        }
//                        views.setTextColor(R.id.tvLastRecord, context.getColor(color))
                    } else {
                        views.setTextViewText(R.id.tvLastRecord, "No Record")
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }


}


















