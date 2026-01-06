package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class SharedPrefHelper(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun isFirstLaunch(): Boolean {
        return prefs.getBoolean("first_launch", true)
    }

    fun setFirstLaunchDone() {
        prefs.edit { putBoolean("first_launch", false) }
    }

}
