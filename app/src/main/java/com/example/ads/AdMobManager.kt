package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdMobManager {
    private const val TAG = "AdMobManager"
    private const val MIN_INTERSTITIAL_INTERVAL_MS = 90_000L

    private val isInitializing = AtomicBoolean(false)
    private val isInitialized = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var lastShownAtMs: Long = 0L

    fun initialize(context: Context) {
        if (isInitialized.get() || !isInitializing.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        scope.launch {
            try {
                MobileAds.initialize(appContext) {
                    isInitialized.set(true)
                    isInitializing.set(false)
                    preloadInterstitial(appContext)
                }
            } catch (t: Throwable) {
                isInitializing.set(false)
                Log.w(TAG, "MobileAds initialization failed: ${t.message}")
            }
        }
    }

    fun preloadInterstitial(context: Context) {
        if (!isInitialized.get()) return
        if (interstitialAd != null || !isLoadingInterstitial.compareAndSet(false, true)) return

        val appContext = context.applicationContext
        val unitId = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID
        if (unitId.isBlank()) {
            isLoadingInterstitial.set(false)
            return
        }

        scope.launch(Dispatchers.Main) {
            try {
                InterstitialAd.load(
                    appContext,
                    unitId,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            interstitialAd = ad
                            isLoadingInterstitial.set(false)
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            interstitialAd = null
                            isLoadingInterstitial.set(false)
                            Log.d(TAG, "Interstitial failed to load: ${error.message}")
                        }
                    }
                )
            } catch (t: Throwable) {
                interstitialAd = null
                isLoadingInterstitial.set(false)
                Log.w(TAG, "Interstitial load error: ${t.message}")
            }
        }
    }

    fun showInterstitialIfReady(activity: Activity, onDone: () -> Unit = {}) {
        val now = System.currentTimeMillis()
        if (now - lastShownAtMs < MIN_INTERSTITIAL_INTERVAL_MS) {
            onDone()
            return
        }

        val ad = interstitialAd
        if (ad == null || activity.isFinishing || activity.isDestroyed) {
            preloadInterstitial(activity)
            onDone()
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                lastShownAtMs = System.currentTimeMillis()
            }

            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial(activity)
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.d(TAG, "Interstitial failed to show: ${error.message}")
                preloadInterstitial(activity)
                onDone()
            }
        }
        try {
            ad.show(activity)
        } catch (t: Throwable) {
            Log.w(TAG, "Interstitial show error: ${t.message}")
            preloadInterstitial(activity)
            onDone()
        }
    }
}
