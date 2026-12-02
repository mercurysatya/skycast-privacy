package com.vayu.weather.presentation.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.vayu.weather.BuildConfig
import com.vayu.weather.presentation.ConsentManager

/**
 * Central ad manager for Vaayu/SkyCast Weather.
 *
 * MIGRATED to Google Mobile Ads (GMA) Next-Gen SDK 1.7.0
 * (com.google.android.libraries.ads.mobile.sdk). Ad request, callback, and
 * consent behaviour is unchanged; only the SDK binding layer changed.
 *
 * --------------------------------------------------------------------------
 * SUSPENSION MASTER SWITCH
 * --------------------------------------------------------------------------
 * [productionAdsEnabled] MUST remain FALSE while the AdMob publisher account
 * is under suspension / not confirmed active & eligible. We cannot verify
 * AdMob account status from inside the app, so production ad requests stay
 * disabled. No invalid traffic, no artificial impressions, no automated
 * clicks, no incentivized ad interactions, no traffic manipulation.
 *
 * HOW TO RE-ENABLE AFTER ACCOUNT RESTORATION (manual, owner-only):
 * 1. Confirm in the AdMob Console that the account status is "Active" and
 *    the account is eligible.
 * 2. Set [productionAdsEnabled] = true in this file.
 * 3. Set the Firebase Remote Config key "admob_ads_enabled" = true.
 * 4. Submit a release build through Google Play.
 * The Remote Config value is the runtime kill-switch; the code flag is the
 * compile-time guard. NEVER set true based on a timer or assumed end date.
 *
 * PRIVACY:
 * GMA Next-Gen collects coarse location for advertising BY DEFAULT when
 * ACCESS_COARSE_LOCATION is granted. We explicitly disable that with
 * RequestConfiguration.Builder.setCoarseLocationCollectionEnabled(false).
 * Advertising location collection is not required; weather uses location
 * separately and never shares it with the ad SDK. See ConsentManager / UMP.
 * --------------------------------------------------------------------------
 *
 * Strategy when ads are enabled:
 * - Banner ads: adaptive, on consented screens; failures never block weather.
 * - Interstitial ads: natural transitions, capped at 1 per 3 min, max/session.
 * - Rewarded ads: optional, unlocks detail, user-initiated, reward only via
 *   the onUserEarnedReward callback - never on click.
 */
object AdManager {

    // ----------------------------------------------------------------------
    // MASTER PRODUCTION AD SWITCH - DEFAULT FALSE (SUSPENSION MODE)
    // ----------------------------------------------------------------------
    @Volatile
    var productionAdsEnabled: Boolean = false   // CHANGE ONLY AFTER ACCOUNT RESTORED
        private set

    /** Runtime remote kill-switch (Firebase Remote Config). Defaults FALSE. */
    @Volatile
    var remoteConfigAdsEnabled: Boolean = false
        private set

    fun updateRemoteConfigFlag(enabled: Boolean) {
        remoteConfigAdsEnabled = enabled
        Log.d(TAG, "Remote Config ads_enabled = $enabled")
    }

    /** Re-enable production ads after the account has been officially restored. */
    fun enableProductionAds() {
        productionAdsEnabled = true
        Log.i(TAG, "Production ads manually enabled by owner")
    }

    // ----------------------------------------------------------------------
    // INTERNAL STATE
    // ----------------------------------------------------------------------

    @Volatile private var interstitialAd: InterstitialAd? = null
    @Volatile private var rewardedAd: RewardedAd? = null

    private val interstitialLoadGate = AdLoadGate()
    private val rewardedLoadGate = AdLoadGate()

    @Volatile private var mobileAdsInitialized = false

    /** Bumped on consent changes so banner composables re-evaluate. */
    var consentVersion = androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun onConsentChanged() { consentVersion.value++ }

    @Volatile private var bannerAdView: AdView? = null

    @Volatile private var lastInterstitialTime = 0L
    private const val INTERSTITIAL_MIN_INTERVAL_MS = 180_000L // 3 minutes

    @Volatile private var interstitialShowCount = 0
    private const val MAX_INTERSTITIALS_PER_SESSION = 10

    private const val TAG = "AdManager"

    // ----------------------------------------------------------------------
    // ELIGIBILITY GATE
    // ----------------------------------------------------------------------

    private fun isPremiumUser(): Boolean =
        com.vayu.weather.presentation.premium.PremiumManager.isPremium

    /**
     * Single gate checked before every ad operation:
     * 1. User is not premium.
     * 2. DEBUG build (demo ads) OR (productionAdsEnabled AND remoteConfigAdsEnabled).
     */
    fun canServeAds(): Boolean {
        if (isPremiumUser()) return false
        return if (BuildConfig.DEBUG) {
            true // Debug builds use demo IDs - allowed for testing
        } else {
            productionAdsEnabled && remoteConfigAdsEnabled
        }
    }

    // ----------------------------------------------------------------------
    // SDK INITIALIZATION
    // ----------------------------------------------------------------------

    /**
     * Disable advertising coarse-location collection. Required by GMA
     * Next-Gen privacy policy; called whenever the SDK is configured.
     */
    private fun applyPrivacyRequestConfiguration(testDeviceIds: List<String>) {
        try {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder()
                    .setCoarseLocationCollectionEnabled(false) // <== required
                    .setTestDeviceIds(testDeviceIds)
                    .build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply ads request configuration", e)
        }
    }

    /** Exposed so VayuApplication can disable coarse location at startup. */
    fun disableCoarseLocationCollection(testDeviceIds: List<String> = emptyList()) {
        applyPrivacyRequestConfiguration(testDeviceIds)
    }

    /**
     * Idempotent Mobile Ads initialization. Must only run after UMP consent
     * allows ads AND [canServeAds] returns true. Failures never block weather.
     */
    fun initializeMobileAds(context: Context) {
        if (!canServeAds()) {
            Log.d(TAG, "Skipping MobileAds init - ads not eligible (suspension or premium)")
            return
        }
        // Apply privacy config BEFORE initializing the SDK / any ad request.
        applyPrivacyRequestConfiguration(if (BuildConfig.DEBUG) listOf("EMULATOR") else emptyList())
        if (mobileAdsInitialized) return
        synchronized(this) {
            if (mobileAdsInitialized) return
            try {
                MobileAds.initialize(
                    context.applicationContext,
                    InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID)
                        .setRequestConfiguration(
                            RequestConfiguration.Builder()
                                .setCoarseLocationCollectionEnabled(false)
                                .build()
                        )
                        .build()
                )
                mobileAdsInitialized = true
            } catch (e: Exception) {
                Log.w(TAG, "MobileAds initialization failed", e)
            }
        }
    }

    // ----------------------------------------------------------------------
    // BANNER
    // ----------------------------------------------------------------------

    /** Returns shared banner AdView, or null if ads not eligible / no consent. */
    fun getOrCreateBannerView(context: Context): AdView? {
        if (!canServeAds()) {
            Log.d(TAG, "getOrCreateBannerView skipped - ads not eligible")
            return null
        }
        if (!ConsentManager.canRequestAds(context)) {
            Log.d(TAG, "getOrCreateBannerView skipped - no consent")
            return null
        }
        bannerAdView?.let { return it }
        synchronized(this) {
            bannerAdView?.let { return it }
            val view = AdView(context.applicationContext)
            val widthPx = context.resources.displayMetrics.widthPixels
            val density = context.resources.displayMetrics.density
            val widthDp = (widthPx / density).toInt().coerceAtLeast(AdSize.BANNER_WIDTH)
            val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
            val request = BannerAdRequest.Builder(BuildConfig.ADMOB_BANNER_ID, adSize).build()
            view.loadAd(request, object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) { Log.d(TAG, "Banner loaded") }
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.w(TAG, "Banner failed to load: ${adError.message}") // never block weather
                }
            })
            bannerAdView = view
            return view
        }
    }

    // ----------------------------------------------------------------------
    // INTERSTITIAL
    // ----------------------------------------------------------------------

    fun loadInterstitial(context: Context) {
        if (!canServeAds()) return
        if (!ConsentManager.canRequestAds(context)) return
        if (interstitialAd != null) return
        if (!interstitialLoadGate.acquire()) return
        val request = AdRequest.Builder(BuildConfig.ADMOB_INTERSTITIAL_ID).build()
        InterstitialAd.load(request, object : AdLoadCallback<InterstitialAd> {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitialAd = ad
                interstitialLoadGate.release()
            }
            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.w(TAG, "Interstitial failed to load: ${adError.message}")
                interstitialAd = null
                interstitialLoadGate.release()
            }
        })
    }

    fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        if (!canServeAds()) { onAdDismissed(); return }
        if (!ConsentManager.canRequestAds(activity)) { onAdDismissed(); return }

        val now = System.currentTimeMillis()
        if (now - lastInterstitialTime < INTERSTITIAL_MIN_INTERVAL_MS) { onAdDismissed(); return }
        if (interstitialShowCount >= MAX_INTERSTITIALS_PER_SESSION) { onAdDismissed(); return }

        val ad = interstitialAd
        if (ad != null) {
            interstitialAd = null
            lastInterstitialTime = now
            interstitialShowCount++
            ad.adEventCallback = object : InterstitialAdEventCallback {
                override fun onAdDismissedFullScreenContent() {
                    onAdDismissed(); preloadNext(activity)
                }
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                    onAdDismissed(); preloadNext(activity)
                }
            }
            ad.show(activity)
        } else {
            onAdDismissed()
        }
    }

    // ----------------------------------------------------------------------
    // REWARDED
    // ----------------------------------------------------------------------

    fun loadRewardedAd(context: Context) {
        if (!canServeAds()) return
        if (!ConsentManager.canRequestAds(context)) return
        if (rewardedAd != null) return
        if (!rewardedLoadGate.acquire()) return
        val request = AdRequest.Builder(BuildConfig.ADMOB_REWARDED_ID).build()
        RewardedAd.load(request, object : AdLoadCallback<RewardedAd> {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
                rewardedLoadGate.release()
            }
            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.w(TAG, "Rewarded failed: ${adError.message}")
                rewardedAd = null
                rewardedLoadGate.release()
            }
        })
    }

    /** User must opt-in. Reward granted only via onUserEarnedReward. */
    fun showRewardedAd(activity: Activity, onRewardGranted: () -> Unit, onAdDismissed: () -> Unit) {
        if (!canServeAds()) { onAdDismissed(); return }
        if (!ConsentManager.canRequestAds(activity)) { onAdDismissed(); return }

        val ad = rewardedAd
        if (ad != null) {
            rewardedAd = null
            ad.adEventCallback = object : RewardedAdEventCallback {
                override fun onAdDismissedFullScreenContent() { onAdDismissed(); preloadNext(activity) }
                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) { onAdDismissed(); preloadNext(activity) }
            }
            ad.show(activity, OnUserEarnedRewardListener { _: RewardItem -> onRewardGranted() })
        } else {
            onAdDismissed()
        }
    }

    fun isRewardedAdReady(): Boolean = rewardedAd != null && canServeAds()

    // ----------------------------------------------------------------------
    // LIFECYCLE / CLEANUP
    // ----------------------------------------------------------------------

    fun preloadNext(context: Context) {
        if (!canServeAds()) return
        if (interstitialAd == null) loadInterstitial(context)
        if (rewardedAd == null) loadRewardedAd(context)
    }

    fun destroyBanner() {
        synchronized(this) {
            bannerAdView?.destroy()
            bannerAdView = null
        }
    }

    @Suppress("unused")
    internal fun resetForTesting() {
        interstitialAd = null
        rewardedAd = null
        mobileAdsInitialized = false
        lastInterstitialTime = 0L
        interstitialShowCount = 0
        productionAdsEnabled = false
        remoteConfigAdsEnabled = false
        destroyBanner()
    }
}
