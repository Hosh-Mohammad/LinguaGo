package com.example.linguago.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.linguago.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles user consent (Google UMP), AdMob initialisation and interstitial frequency capping.
 * Ads are only requested after consent allows it.
 */
class AdManager(private val appContext: Context) {

    private val initStarted = AtomicBoolean(false)
    private val _adsReady = MutableStateFlow(false)

    /** True once the Mobile Ads SDK is initialised and consent allows requesting ads. */
    val adsReady: StateFlow<Boolean> = _adsReady.asStateFlow()

    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false
    private var lastInterstitialShown = 0L
    private var completions = 0

    private lateinit var consentInfo: ConsentInformation

    /** Call once from MainActivity.onCreate. */
    fun gatherConsentAndInit(activity: Activity) {
        consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) Log.w(TAG, "Consent form: ${formError.message}")
                    initIfAllowed()
                }
            },
            { error ->
                Log.w(TAG, "Consent info update failed: ${error.message}")
                initIfAllowed()
            }
        )
        // Consent may already be available from a previous session.
        initIfAllowed()
    }

    private fun initIfAllowed() {
        if (!::consentInfo.isInitialized || !consentInfo.canRequestAds()) return
        if (!initStarted.compareAndSet(false, true)) return
        MobileAds.initialize(appContext) {
            _adsReady.value = true
            loadInterstitial()
        }
    }

    /** True if the user must be offered a way to change their privacy choices (e.g. in Profile). */
    fun privacyOptionsRequired(): Boolean =
        ::consentInfo.isInitialized &&
            consentInfo.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
        }
    }

    // ------------------------------------------------------------ interstitial

    private fun loadInterstitial() {
        if (interstitial != null || interstitialLoading || !_adsReady.value) return
        interstitialLoading = true
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    // Not fatal: the app works without ads.
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                    interstitial = null
                    interstitialLoading = false
                }
            }
        )
    }

    /**
     * Call after a learning session is fully completed (never during translation or mid-quiz).
     * Shows an ad at most on every 2nd completion and never more than once every 3 minutes.
     */
    fun maybeShowInterstitialAfterSession(activity: Activity) {
        completions++
        val now = System.currentTimeMillis()
        val enoughTimePassed = now - lastInterstitialShown > MIN_INTERVAL_MS
        if (completions % 2 != 0 || !enoughTimePassed) return
        val ad = interstitial
        if (ad == null) {
            loadInterstitial()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${error.message}")
                interstitial = null
                loadInterstitial()
            }
        }
        lastInterstitialShown = now
        ad.show(activity)
    }

    private companion object {
        const val TAG = "AdManager"
        const val MIN_INTERVAL_MS = 3 * 60 * 1000L
    }
}
