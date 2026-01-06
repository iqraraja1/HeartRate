package com.truthdare.spinthebottle.ads.interstitial

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.graphics.drawable.toDrawable
import com.bptrackingapp.bptraking.adsConfig.interstitial.callbacks.InterstitialOnLoadCallBack

import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ads.utils.AdsConstants.fullScreenLoader
import com.truthdare.spinthebottle.ads.utils.AdsConstants.isInterLoading
import com.truthdare.spinthebottle.ads.utils.AdsConstants.mInterstitialAd
import com.truthdare.spinthebottle.ads.utils.isInternetAvailable
import com.truthdare.spinthebottle.ui.helper.SoundHelper


class AdmobInterstitial {

    fun loadInterstitialAd(
        activity: Activity?, listener: InterstitialOnLoadCallBack? = null
    ) {

        if (activity == null) {
            Log.e("AdsInformation", "onAdFailedToLoad -> Context is null")
            listener?.onAdFailedToLoad("onAdFailedToLoad -> Context is null")
            return
        }

        if (activity.isFinishing || activity.isDestroyed) {
            Log.e("AdsInformation", "onAdFailedToLoad -> activity is finishing or destroyed")
            listener?.onAdFailedToLoad("onAdFailedToLoad -> activity is finishing or destroyed")
            return
        }
        if (isInternetAvailable(activity).not()) {
            Log.e("AdsInformation", "onAdFailedToLoad -> Internet is not connected")
            listener?.onAdFailedToLoad("onAdFailedToLoad -> Internet is not connected")
            return
        }
//        val sharedPrefs = SharedPrefs(activity)
//        if (sharedPrefs.premium!!) return
        if (isInterLoading) {
            Log.e("AdsInformation", "onAdFailedToLoad -> interstitial is loading...")
            listener?.onAdFailedToLoad("onAdFailedToLoad -> interstitial is loading...")
            return
        }

        val splashId: String = activity.getString(R.string.admob_inter_ids)
        try {
            if (mInterstitialAd == null) {
                isInterLoading = true
                InterstitialAd.load(
                    activity,
                    splashId,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdFailedToLoad(adError: LoadAdError) {
                            Log.e(
                                "AdsInformation",
                                "admob Interstitial onAdFailedToLoad: ${adError.message}"
                            )

                            mInterstitialAd = null
                            isInterLoading = false
                            listener?.onAdFailedToLoad(adError.toString())
                        }

                        override fun onAdLoaded(interstitialAd: InterstitialAd) {
                            Log.i("AdsInformation", "admob Interstitial onAdLoaded")
                            isInterLoading = false
                            mInterstitialAd = interstitialAd
                            listener?.onAdLoaded()
                        }
                    })
            } else {
                Log.i("AdsInformation", "admob Interstitial onPreloaded")
                listener?.onPreloaded()
            }
        } catch (ex: Exception) {
            Log.e("AdsInformation", "${ex.message}")
        }
    }

    private var isMusicPlaying = false

    fun showInterstitialAd(
        activity: Activity?,
        onAdClosed: ((b: Boolean) -> Unit)? = null
    ) {
        activity?.let { mActivity ->

            if (mInterstitialAd != null) {

                mInterstitialAd?.fullScreenContentCallback =
                    object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            Log.d(
                                "AdsInformation",
                                "admob Interstitial onAdDismissedFullScreenContent"
                            )

                            dismissFullScreenLoader()
                            if (isMusicPlaying)
                                SoundHelper.toggleBackgroundMusic()
                            mInterstitialAd = null

                        }

                        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                            Log.e(
                                "AdsInformation",
                                "admob Interstitial onAdFailedToShowFullScreenContent: ${adError.message}"
                            )

                            mInterstitialAd = null
                        }

                        override fun onAdShowedFullScreenContent() {
                            Log.d(
                                "AdsInformation",
                                "admob Interstitial onAdShowedFullScreenContent"
                            )
                            mInterstitialAd = null
                            dismissFullScreenLoader()
                        }

                        override fun onAdImpression() {
                            Log.d("AdsInformation", "admob Interstitial onAdImpression")
                            Handler(Looper.getMainLooper()).postDelayed(
                                { onAdClosed?.invoke(true) },
                                300
                            )
                        }

                        override fun onAdClicked() {
                            super.onAdClicked()
                        }
                    }

                if (SoundHelper.isMusicPlaying()) {
                    isMusicPlaying = true
                    SoundHelper.toggleBackgroundMusic()
                } else isMusicPlaying = false

                showFullScreenLoader(activity)

                Handler(Looper.getMainLooper()).postDelayed({
                    mInterstitialAd?.show(activity)
                }, 1000)
            } else onAdClosed?.invoke(false)
        }

    }

    fun isInterstitialLoaded(): Boolean {
        val isAdMobLoaded = mInterstitialAd != null
        return isAdMobLoaded
    }

    fun dismissInterstitial() {
        mInterstitialAd = null
    }

    private fun showFullScreenLoader(activity: Activity) {
        if (fullScreenLoader == null) {
            val dialog = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
            dialog.setContentView(R.layout.dialog_fullscreen_loader) // your custom layout
            dialog.setCancelable(false)
            dialog.window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            dialog.show()
            fullScreenLoader = dialog
        }
    }

    private fun dismissFullScreenLoader() {
        try {
            Log.e("AdsInformation", "dismissFullScreenLoader")
            fullScreenLoader?.dismiss()
            fullScreenLoader = null
        } catch (e: Exception) {
            Log.e("AdsInformation", "Error dismissing loader: ${e.message}")
        }
    }

}