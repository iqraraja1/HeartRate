package com.truthdare.spinthebottle.ui.animations

import android.view.View
import android.view.animation.OvershootInterpolator

object AnimUtils {


    fun bounceView(targetView: View?) {
        targetView?.animate()?.apply {
            scaleX(0.8f)
            scaleY(0.8f)
            duration = 100
            withEndAction {
                targetView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setInterpolator(OvershootInterpolator(2f))
                    .setDuration(300)
                    .start()
            }
            start()
        }
    }

    fun pulseView(targetView: View?) {
        targetView?.animate()?.apply {
            scaleX(1.1f)
            scaleY(1.1f)
            duration = 150
            withEndAction {
                targetView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(150)
                    .start()
            }
            start()
        }
    }

    fun fadeClick(targetView: View?) {
        targetView?.animate()?.apply {
            alpha(0.6f) // halka transparent
            duration = 100
            withEndAction {
                targetView.animate()
                    .alpha(1f) // wapis normal
                    .setDuration(200)
                    .start()
            }
            start()
        }
    }

    fun rotatePop(targetView: View?) {
        targetView?.animate()?.apply {
            rotation(10f)
            scaleX(0.9f)
            scaleY(0.9f)
            duration = 150
            withEndAction {
                targetView.animate()
                    .rotation(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setInterpolator(OvershootInterpolator())
                    .setDuration(300)
                    .start()
            }
            start()
        }
    }






}
