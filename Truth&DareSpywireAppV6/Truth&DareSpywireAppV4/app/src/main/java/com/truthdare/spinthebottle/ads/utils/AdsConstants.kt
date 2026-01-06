package com.truthdare.spinthebottle.ads.utils

import android.app.Dialog
import com.google.android.gms.ads.interstitial.InterstitialAd

//import com.applovin.mediation.ads.MaxInterstitialAd
//import com.google.android.gms.ads.appopen.AppOpenAd
//import com.google.android.gms.ads.interstitial.InterstitialAd
//import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.rewarded.RewardedAd


object AdsConstants {

    var mInterstitialAd: InterstitialAd? = null

    var lastInterShownTime = 0L

    var isInterLoading = false
    var fullScreenLoader: Dialog? = null


    const val TAG_ADS: String = "AdsInformation"
    fun reset() {
        isInterLoading = false
    }
}