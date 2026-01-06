package com.truthdare.spinthebottle.ui.helper


import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object VibrationHelper {
    private const val TAG = "VibrationHelper"
    private const val PREFS_NAME = "AppSettings"
    private const val KEY_VIBRATION = "vibration_enabled"

    private var isVibrationOn: Boolean? = null

    private fun ensureLoaded(context: Context) {
        if (isVibrationOn == null) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            isVibrationOn = prefs.getBoolean(KEY_VIBRATION, true) // default true
        }
    }

    fun setVibrationEnabled(context: Context, enabled: Boolean) {
        isVibrationOn = enabled
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    fun isVibrationEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return isVibrationOn ?: true
    }

    fun vibrate(context: Context, duration: Long = 50L) {
        ensureLoaded(context)
        if (isVibrationOn == false) {
            return
        }

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(duration)
        }

    }
}
