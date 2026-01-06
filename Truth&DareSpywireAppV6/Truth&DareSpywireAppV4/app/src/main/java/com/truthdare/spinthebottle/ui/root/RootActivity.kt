package com.truthdare.spinthebottle.ui.root

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.findNavController
import com.google.android.gms.ads.MobileAds
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ads.cmp.ConsentController
import com.truthdare.spinthebottle.ads.cmp.callbacks.ConsentCallback
import com.truthdare.spinthebottle.ads.interstitial.AdmobInterstitial
import com.truthdare.spinthebottle.ui.helper.SoundHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class RootActivity : AppCompatActivity() {
    private val admobInterstitial by lazy { AdmobInterstitial() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_root)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        onBackPressedDispatcher.addCallback(this) {
            val navController = findNavController(R.id.nav_host_fragment_container)
            if (navController.currentDestination?.id != R.id.homeFragment) {
                navController.navigate(
                    R.id.homeFragment,
                    null,
                    NavOptions.Builder()
                        .setPopUpTo(R.id.homeFragment, true)
                        .build()
                )
            } else {
                showExitDialog()
            }
        }
        window.decorView.post {
            // Initialize sound system
            lifecycleScope.launch(Dispatchers.Default) {
                runCatching { SoundHelper.init(applicationContext) }
            }

            lifecycleScope.launch {
                delay(200)
                initConsentForm()
            }
            // Initialize and load AdMob
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    runCatching { MobileAds.initialize(applicationContext) {} }
                }
                admobInterstitial.loadInterstitialAd(this@RootActivity)
            }


        }
    }

    private fun initConsentForm() {
        ConsentController(this).apply {
            initConsent("2A973F32C49D83463D2368CD3EF1424F", object : ConsentCallback {
                override fun onAdsLoad(canRequestAd: Boolean) {
                    super.onAdsLoad(canRequestAd)
                    Log.d("consentFormTAG", "onAdsLoad")

                }

                override fun onConsentFormShow() {
                    super.onConsentFormShow()
                    Log.d("consentFormTAG", "onConsentFormShow")

                }

                override fun onConsentFormDismissed() {
                    super.onConsentFormDismissed()
                    Log.d("consentFormTAG", "onConsentFormDismissed")

                }

                override fun onPolicyStatus(required: Boolean) {
                    super.onPolicyStatus(required)
                    Log.d("consentFormTAG", "onPolicyStatus")

                }
            })
        }
    }


    private fun showExitDialog() {

        val dialogView =
            LayoutInflater.from(this).inflate(R.layout.dialog_exit_app, null)

        val dialog = AlertDialog.Builder(this).setView(dialogView).create()

        dialogView.findViewById<TextView>(R.id.ExitDataTxt).setOnClickListener {
            dialog.dismiss()
            finishAffinity()
        }

        dialogView.findViewById<TextView>(R.id.cancleTxt).setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())


        dialog.show()

    }

    override fun onResume() {
        super.onResume()
        SoundHelper.resumeBackgroundMusic()
    }

    override fun onPause() {
        super.onPause()
        if (!isChangingConfigurations) {
            SoundHelper.pauseBackgroundMusic()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            SoundHelper.release()
        }
    }
}

