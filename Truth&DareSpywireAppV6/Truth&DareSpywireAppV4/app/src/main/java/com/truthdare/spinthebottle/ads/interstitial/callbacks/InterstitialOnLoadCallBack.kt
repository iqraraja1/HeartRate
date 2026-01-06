package com.bptrackingapp.bptraking.adsConfig.interstitial.callbacks


interface InterstitialOnLoadCallBack {
    fun onAdFailedToLoad(adError: String) {}
    fun onAdLoaded() {}
    fun onPreloaded() {}
}