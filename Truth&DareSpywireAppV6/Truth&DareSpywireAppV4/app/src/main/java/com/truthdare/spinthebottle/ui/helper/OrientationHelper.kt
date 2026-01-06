package com.truthdare.spinthebottle.ui.helper

import android.app.Activity
import android.content.pm.ActivityInfo

object OrientationHelper {

    fun lock(activity: Activity?) {
        activity?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
    }

    fun unlock(activity: Activity?) {
        activity?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    fun lockToCurrent(activity: Activity?) {
        activity?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_NOSENSOR
    }
}
