package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.Log
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class NewAppWidget4 : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        super.onReceive(context, intent)

        if (intent?.action == "com.example.widgets.UPDATE_WIDGET") {
            Log.d("Widget", " Broadcast received!")

            if (context != null) {
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val componentName = ComponentName(context, NewAppWidget4::class.java)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)

                Log.d("Widget", "${appWidgetIds}")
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

                val prefs = context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)

                val stress = prefs.getInt("stress",0)
                val tension = prefs.getInt("tension", 96)
                val energy = prefs.getInt("energy", 96)

                val stressBmp = WidgetDrawUtils.createProgressCircle(context, stress, Color.parseColor("#44C6C9"))
                val tensionBmp = WidgetDrawUtils.createProgressCircle(context, tension, Color.parseColor("#719536"))
                val energyBmp = WidgetDrawUtils.createProgressCircle(context, energy, Color.parseColor("#E91010"))

                Log.d("Widget", " Latest: ${latestBP?.pulseRate}")

                withContext(Dispatchers.Main) {
                    val views = RemoteViews(context.packageName, R.layout.new_app_widget4)


                    val intent = Intent(context, MainActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP

                    val pendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    views.setOnClickPendingIntent(R.id.btnAddRecord, pendingIntent)

                    if (latestBP != null) {
                        val text = "Last Record: ${latestBP.pulseRate} BPM"
                        views.setTextViewText(R.id.tvLastRecord, text)
                        views.setImageViewBitmap(R.id.ivStressRing, stressBmp)
                        views.setImageViewBitmap(R.id.ivTensionRing, tensionBmp)
                        views.setImageViewBitmap(R.id.ivEnergyRing, energyBmp)

                        views.setTextViewText(R.id.tvStressValue, "$stress%")
                        views.setTextViewText(R.id.tvTensionValue, "$tension%")
                        views.setTextViewText(R.id.tvEnergyValue, "$energy%")

                        Log.d("Widget", " Updated: $text")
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