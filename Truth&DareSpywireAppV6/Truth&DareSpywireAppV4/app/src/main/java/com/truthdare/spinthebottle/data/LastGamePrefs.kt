package com.truthdare.spinthebottle.data

import android.content.Context
class LastGamePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("last_game_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LAST_PLAYER_TRUTH = "last_player_truth"
        private const val KEY_LAST_TRUTH = "last_truth"
        private const val KEY_LAST_PLAYER_DARE = "last_player_dare"
        private const val KEY_LAST_DARE = "last_dare"


        private const val KEY_LAST_NOTIFICATION_ID = "last_notification_id"
        private const val KEY_FIRST_NOTIFICATION_SCHEDULED = "first_notification_scheduled"
        private const val KEY_LAST_APP_OPEN_TIME = "last_app_open_time" // new

    }


    fun saveLastGame(playerName: String, type: String, text: String) {
        prefs.edit().apply {
            when (type.lowercase()) {
                "truth" -> {
                    putString(KEY_LAST_PLAYER_TRUTH, playerName)
                    putString(KEY_LAST_TRUTH, text)
                }


                "dare" -> {
                    putString(KEY_LAST_PLAYER_DARE, playerName)
                    putString(KEY_LAST_DARE, text)
                }
            }
        }.apply()
    }


    fun getLastTruth(): Pair<String, String> {
        val player = prefs.getString(KEY_LAST_PLAYER_TRUTH, "Someone") ?: "Someone"
        val text = prefs.getString(KEY_LAST_TRUTH, "something") ?: "something"
        return Pair(player, text)
    }


    fun getLastDare(): Pair<String, String> {
        val player = prefs.getString(KEY_LAST_PLAYER_DARE, "Someone") ?: "Someone"
        val text = prefs.getString(KEY_LAST_DARE, "something") ?: "something"
        return Pair(player, text)
    }


    fun saveLastNotificationId(id: Int) {
        prefs.edit().putInt(KEY_LAST_NOTIFICATION_ID, id).apply()
    }


    fun getLastNotificationId(): Int {
        return prefs.getInt(KEY_LAST_NOTIFICATION_ID, 0)
    }


    // NEW: mark that first notification (24h) was scheduled at least once
    fun setFirstNotificationScheduled(value: Boolean) {
        prefs.edit().putBoolean(KEY_FIRST_NOTIFICATION_SCHEDULED, value).apply()
    }


    fun isFirstNotificationScheduled(): Boolean {
        return prefs.getBoolean(KEY_FIRST_NOTIFICATION_SCHEDULED, false)
    }


    fun setLastAppOpenTime(timeMillis: Long) {
        prefs.edit().putLong(KEY_LAST_APP_OPEN_TIME, timeMillis).apply()
    }

    fun getLastAppOpenTime(): Long {
        return prefs.getLong(KEY_LAST_APP_OPEN_TIME, System.currentTimeMillis())
    }
}
