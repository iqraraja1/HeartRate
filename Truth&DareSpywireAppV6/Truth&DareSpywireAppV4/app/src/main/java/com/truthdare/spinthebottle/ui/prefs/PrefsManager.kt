package com.truthdare.spinthebottle.ui.prefs

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import androidx.core.content.edit

class PrefsManager(context: Context) {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("UserPreferences", Context.MODE_PRIVATE)
    private val editor: SharedPreferences.Editor = sharedPreferences.edit()


    fun setIsRatingDialogShown(value: Boolean) {
        editor.putBoolean("is_rating_dialog_shown", value).apply()
    }

    fun getIsRatingDialogShown(): Boolean {
        return sharedPreferences.getBoolean("is_rating_dialog_shown", false)
    }

}


