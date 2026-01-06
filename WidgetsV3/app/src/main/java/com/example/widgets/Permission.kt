package com.example.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.AlertDialog
import android.app.Dialog
import android.app.PendingIntent
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat.startActivity
import com.airbnb.lottie.LottieAnimationView
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.contracts.contract

object Permission {

    fun saveAndNotify(context: Context, stress: Int, tension: Int, energy: Int) {
        context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE).edit().apply {
            putInt("stress", stress)
            putInt("tension", tension)
            putInt("energy", energy)
            apply()
        }
        val intent = Intent(context, NewAppWidget4::class.java).apply {
            action = "com.example.widgets.UPDATE_WIDGET"
        }
        context.sendBroadcast(intent)
    }

    private var animationHandler: Handler? = null
    private var animationRunnable: Runnable? = null

    fun animateTextWithFadeAndSlide(textView: TextView, texts: List<String>) {
        if (texts.isEmpty()) return

        var currentIndex = 0
        animationHandler = Handler(Looper.getMainLooper())

        textView.text = texts[currentIndex]
        textView.alpha = 1f
        textView.translationX = 0f

        fun showNextText() {
            val fadeOut = ObjectAnimator.ofFloat(textView, "alpha", 1f, 0f).apply { duration = 400 }
            val slideOut =
                ObjectAnimator.ofFloat(textView, "translationX", 0f, 80f).apply { duration = 400 }

            val outSet = AnimatorSet().apply { playTogether(fadeOut, slideOut) }

            outSet.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    currentIndex = (currentIndex + 1) % texts.size
                    textView.text = texts[currentIndex]

                    textView.translationX = -80f
                    textView.alpha = 0f

                    val fadeIn =
                        ObjectAnimator.ofFloat(textView, "alpha", 0f, 1f).apply { duration = 400 }
                    val slideIn = ObjectAnimator.ofFloat(textView, "translationX", -80f, 0f)
                        .apply { duration = 400 }

                    val inSet = AnimatorSet().apply { playTogether(fadeIn, slideIn) }
                    inSet.start()

                    val delay = if (currentIndex == texts.size - 1) 600L else 1900L

                    animationRunnable = Runnable { showNextText() }
                    animationHandler?.postDelayed(animationRunnable!!, delay)
                }
            })

            outSet.start()
        }

        animationHandler?.postDelayed({ showNextText() }, 2000)
    }

    fun stopTextAnimation() {
        animationHandler?.let {
            animationRunnable?.let { runnable ->
                it.removeCallbacks(runnable)
            }
        }
    }

    fun resetTextAnimation(textView: TextView, texts: List<String>) {
        stopTextAnimation()
        animateTextWithFadeAndSlide(textView, texts)
    }

    private fun typeWriteText(
        textView: TextView,
        text: String,
        delayBetweenChars: Long,
        handler: Handler
    ) {
        textView.text = ""
        var index = 0

        fun typeNextChar() {
            if (index < text.length) {
                textView.text = text.substring(0, index + 1)
                index++
                handler.postDelayed({ typeNextChar() }, delayBetweenChars)
            }
        }

        typeNextChar()
    }

    fun addWidgetOnHomeScreen(
        context: Context,
        widgetClass: Class<out AppWidgetProvider>
    ): Boolean {

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, widgetClass)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            if (appWidgetManager.isRequestPinAppWidgetSupported) {

                val callback = PendingIntent.getBroadcast(
                    context,
                    0,
                    Intent(context, widgetClass),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )

                appWidgetManager.requestPinAppWidget(provider, null, callback)

            } else {
                Toast.makeText(
                    context,
                    "Device does not support widget pinning",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {

            val dialog = Dialog(context)
            val dialogView = dialog.layoutInflater.inflate(R.layout.how_to_play_dialog, null)
            val btnDone = dialogView.findViewById<Button>(R.id.btnDone)
            val tvDescription = dialogView.findViewById<TextView>(R.id.tvDescription)
            val tvTitle = dialogView.findViewById<TextView>(R.id.tvTitle)
            val tvTopTitle = dialogView.findViewById<TextView>(R.id.tvTitleTop)
            val lottieView = dialogView.findViewById<LottieAnimationView>(R.id.ivAnim)

            tvTopTitle.text = ""

            lottieView.pauseAnimation()
            lottieView.alpha= 0.1f

            dialog.setContentView(dialogView)
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.setCancelable(false)

            dialog.window?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            val instructionTexts = listOf(
                "Long-press Your Home Screen",
                "Select Widgets",
                "Choose Blood Pressure app from the list",
                "Drag it to your home screen"
            )

            val handler = Handler(Looper.getMainLooper())
            val typewriteText = context.getString(R.string.your_device_s_android_version_doesn_t_support_adding_widgets_directly_from_the_app)

            val typewriterDuration = (typewriteText.length * 10).toLong()

            val slideInTitle = ObjectAnimator.ofFloat(tvTitle, "translationX", -500f, 0f).apply {
                duration = 600
            }

            slideInTitle.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    typeWriteText(tvTopTitle, typewriteText, 30, handler)

                    val fadeInLottie = ObjectAnimator.ofFloat(lottieView, "alpha", 0.1f, 1f).apply {
                        duration = 2500
                        interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    }

                    fadeInLottie.addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            handler.postDelayed({
                                lottieView.playAnimation()
                                resetTextAnimation(tvDescription, instructionTexts)
                            }, typewriterDuration)
                        }
                    })

                    fadeInLottie.start()
                }
            })

            slideInTitle.start()

            btnDone.setOnClickListener {
                stopTextAnimation()
                lottieView.cancelAnimation()
                handler.removeCallbacksAndMessages(null)
                dialog.dismiss()
            }

            dialog.show()
            return false
        }
        return true
    }

}
//       fun addWidgetOnHomeScreen(
//            context: Context,
//            widgetClass: Class<out AppWidgetProvider>
//        ) {
//
//            val appWidgetManager = AppWidgetManager.getInstance(context)
//            val provider = ComponentName(context, widgetClass)
//
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
//
//                if (appWidgetManager.isRequestPinAppWidgetSupported) {
//
//                    val callback = PendingIntent.getBroadcast(
//                        context,
//                        0,
//                        Intent(context, widgetClass),
//                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
//                    )
//
//                    appWidgetManager.requestPinAppWidget(provider, null, callback)
//
//                } else {
//                    Toast.makeText(context, "Device does not support widget pinning", Toast.LENGTH_SHORT).show()
//                }
//
//            } else {
//
//                val pickWidgetIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
//                pickWidgetIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
//
//                try {
//                    context.startActivity(pickWidgetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
//                } catch (e: Exception) {
//                    Toast.makeText(context, "Unable to open widget list", Toast.LENGTH_SHORT).show()
//                }
//            }
//       }


 ///////////////////////  only your app widget//
    //            val manager = AppWidgetManager.getInstance(context)
//
//            val myWidgets = manager.installedProviders.filter { info ->
//                info.provider.packageName == context.packageName
//            }
//
//            val items = myWidgets.map { it.loadLabel(context.packageManager) }.toTypedArray()
//
//            AlertDialog.Builder(context)
//                .setTitle("Select Widget")
//                .setItems(items) { _, which ->
//                    val selectedProvider = myWidgets[which].provider
//
//                    val appWidgetHost = AppWidgetHost(context, 1024)
//                    val widgetId = appWidgetHost.allocateAppWidgetId()
//
//                    val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
//                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
//                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, selectedProvider)
//                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
//                    }
//
//                    context.startActivity(intent)
//                }
//                .show()




