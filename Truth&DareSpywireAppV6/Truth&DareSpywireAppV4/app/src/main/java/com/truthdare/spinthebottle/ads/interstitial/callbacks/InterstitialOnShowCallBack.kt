package com.bptrackingapp.bptraking.adsConfig.interstitial.callbacks


interface InterstitialOnShowCallBack {
    fun onAdDismissedFullScreenContent() {}
    fun onAdFailedToShowFullScreenContent() {}
    fun onAdShowedFullScreenContent() {}
    fun onAdImpression() {}
}