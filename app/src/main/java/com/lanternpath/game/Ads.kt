package com.lanternpath.game

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Everything about ads: the consent form (required in the EU/UK), starting the SDK,
 * and keeping one interstitial and one rewarded ad ready.
 */
object Ads {
    private const val TAG = "LanternAds"
    private val main = Handler(Looper.getMainLooper())
    private val initStarted = AtomicBoolean(false)
    @Volatile private var ready = false

    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var loadingInterstitial = false
    private var loadingRewarded = false

    /** Interstitials start after this level and then show once every [INTERSTITIAL_EVERY] levels. */
    const val FIRST_INTERSTITIAL_LEVEL = 6
    const val INTERSTITIAL_EVERY = 3

    private lateinit var consent: ConsentInformation

    /** Call from the first activity's onCreate. Shows the consent form if the user needs one. */
    fun start(activity: Activity) {
        consent = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity, params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    if (consent.canRequestAds()) initSdk(activity)
                }
            },
            { error ->
                Log.w(TAG, "Consent info: ${error.message}")
                if (consent.canRequestAds()) initSdk(activity)
            },
        )
        // Consent from a previous session lets ads start right away.
        if (consent.canRequestAds()) initSdk(activity)
    }

    val privacyOptionsRequired: Boolean
        get() = ::consent.isInitialized &&
            consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
        }
    }

    private fun initSdk(activity: Activity) {
        if (initStarted.getAndSet(true)) return
        val appId = activity.packageManager
            .getApplicationInfo(activity.packageName, android.content.pm.PackageManager.GET_META_DATA)
            .metaData.getString("com.google.android.gms.ads.APPLICATION_ID")!!
        val appContext = activity.applicationContext
        Thread {
            // The SDK must be started off the main thread.
            MobileAds.initialize(appContext, InitializationConfig.Builder(appId).build()) {
                ready = true
                main.post { preload() }
            }
        }.start()
    }

    /** Loads whichever ads are missing. Safe to call often. */
    fun preload() {
        if (!ready) return
        if (rewarded == null && !loadingRewarded) {
            loadingRewarded = true
            RewardedAd.load(AdRequest.Builder(BuildConfig.REWARDED_ID).build(), object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) {
                    main.post { rewarded = ad; loadingRewarded = false }
                }
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.w(TAG, "Rewarded failed: $adError")
                    main.post { loadingRewarded = false }
                }
            })
        }
        if (interstitial == null && !loadingInterstitial) {
            loadingInterstitial = true
            InterstitialAd.load(AdRequest.Builder(BuildConfig.INTERSTITIAL_ID).build(), object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    main.post { interstitial = ad; loadingInterstitial = false }
                }
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.w(TAG, "Interstitial failed: $adError")
                    main.post { loadingInterstitial = false }
                }
            })
        }
    }

    val rewardedReady: Boolean get() = rewarded != null

    /**
     * Shows a rewarded video. [onReward] runs on the main thread only if the user
     * watched it; [onClosed] always runs when the ad is gone (or could not show).
     */
    fun showRewarded(activity: Activity, onReward: () -> Unit, onClosed: () -> Unit): Boolean {
        val ad = rewarded ?: run { preload(); return false }
        rewarded = null
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() { main.post { onClosed(); preload() } }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                Log.w(TAG, "Rewarded show failed: $fullScreenContentError")
                main.post { onClosed(); preload() }
            }
        }
        ad.show(activity, object : OnUserEarnedRewardListener {
            override fun onUserEarnedReward(reward: RewardItem) { main.post(onReward) }
        })
        return true
    }

    /**
     * Shows an interstitial if one is due and ready, then runs [then] (always exactly once).
     */
    fun maybeShowInterstitial(activity: Activity, prefs: Prefs, levelJustFinished: Int, then: () -> Unit) {
        val due = !prefs.adsRemoved &&
            levelJustFinished >= FIRST_INTERSTITIAL_LEVEL &&
            prefs.levelsSinceAd >= INTERSTITIAL_EVERY
        val ad = interstitial
        if (!due || ad == null) { preload(); then(); return }
        interstitial = null
        prefs.levelsSinceAd = 0
        var done = false
        val finish = { if (!done) { done = true; then(); preload() } }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdDismissedFullScreenContent() { main.post(finish) }
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                main.post(finish)
            }
        }
        ad.show(activity)
    }
}
