package com.vayu.weather

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.vayu.weather.presentation.ads.AdManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class VayuApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    private lateinit var firebaseAnalytics: FirebaseAnalytics
    private lateinit var firebaseRemoteConfig: FirebaseRemoteConfig

    override fun onCreate() {
        super.onCreate()

        // Configure the GMA SDK request config (test device list, etc.).
        // NOTE: MobileAds.initialize() is NOT called here — it is deferred
        // until UMP consent is obtained AND the production master switch is on.
        // See AdManager.initializeMobileAds() / VayuApp.kt LaunchedEffect.
        configureAdsRequestConfig()

        // Initialize Firebase (non-blocking, graceful failure)
        initializeFirebase()

        setupWeatherAlerts()
        setupWidgetUpdate()
        setupWeatherNotifications()
    }

    /**
     * Sets the GMA SDK request configuration (test device IDs, etc.).
     * This is safe to call unconditionally — it does NOT load or display ads,
     * it only configures which device hashes are treated as test devices so
     * test ads are shown instead of live ads during development.
     */
    private fun configureAdsRequestConfig() {
        // GMA Next-Gen collects coarse location for advertising BY DEFAULT
        // when ACCESS_COARSE_LOCATION is granted. We explicitly disable it.
        // Weather location is used only for weather; never shared with ads.
        try {
            AdManager.disableCoarseLocationCollection(
                testDeviceIds = if (BuildConfig.DEBUG) listOf("EMULATOR") else emptyList()
            )
        } catch (e: Exception) {
            Log.w("VayuApplication", "Failed to set ads request config", e)
        }
    }

    private fun initializeFirebase() {
        try {
            // Initialize Firebase App (must be first)
            FirebaseApp.initializeApp(this)
            Log.d("VayuApplication", "Firebase App initialized")

            // Initialize Firebase Analytics
            firebaseAnalytics = FirebaseAnalytics.getInstance(this)
            Log.d("VayuApplication", "Firebase Analytics initialized")

            // Initialize Firebase Remote Config and fetch the ad kill-switch
            firebaseRemoteConfig = FirebaseRemoteConfig.getInstance()
            setupRemoteConfig()

            Log.d("VayuApplication", "Firebase services initialized successfully")
        } catch (e: Exception) {
            Log.e("VayuApplication", "Firebase initialization failed, continuing without Firebase", e)
            // Firebase failure does not block app startup.
            // AdManager.remoteConfigAdsEnabled remains false (safe default).
        }
    }

    /**
     * Configures Firebase Remote Config with safe defaults and fetches the
     * latest values. The key "admob_ads_enabled" acts as a remotely controlled
     * emergency kill-switch for production advertising.
     *
     * Default value is false (safe). Both this flag AND
     * [AdManager.productionAdsEnabled] must be true before any production ad
     * request is issued.
     *
     * To enable production ads remotely after account restoration:
     *   1. Set "admob_ads_enabled" = true in the Firebase Console.
     *   2. Set [AdManager.productionAdsEnabled] = true in AdManager.kt.
     *   3. Publish a new release build.
     */
    private fun setupRemoteConfig() {
        val remoteConfig = firebaseRemoteConfig

        // In-app defaults: safe values from XML that apply before any fetch succeeds.
        // admob_ads_enabled defaults to false in remote_config_defaults.xml.
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)

        // Minimum fetch interval:
        // - Debug: 0 seconds (immediate) for rapid testing
        // - Release: 3600 seconds (1 hour) — standard production interval
        val fetchIntervalSeconds = if (BuildConfig.DEBUG) 0L else 3600L
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(fetchIntervalSeconds)
            .build()
        remoteConfig.setConfigSettingsAsync(configSettings)

        // Fetch and activate in the background — does not block startup
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val adsEnabled = remoteConfig.getBoolean(RC_KEY_ADS_ENABLED)
                Log.d("VayuApplication", "Remote Config fetched: $RC_KEY_ADS_ENABLED = $adsEnabled")
                AdManager.updateRemoteConfigFlag(adsEnabled)
            } else {
                Log.w("VayuApplication",
                    "Remote Config fetch failed — keeping safe default (ads disabled)",
                    task.exception)
                // Keep AdManager.remoteConfigAdsEnabled = false (safe default)
                AdManager.updateRemoteConfigFlag(false)
            }
        }
    }

    private fun setupWeatherAlerts() {
        val workRequest = PeriodicWorkRequestBuilder<com.vayu.weather.data.worker.WeatherAlertWorker>(
            3, TimeUnit.HOURS
        ).setConstraints(
            // The worker fetches weather over the network; without this
            // constraint every offline run scheduled a pointless retry chain.
            androidx.work.Constraints.Builder()
                .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                .build()
        ).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            com.vayu.weather.data.worker.WeatherAlertWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun setupWidgetUpdate() {
        val workRequest = PeriodicWorkRequestBuilder<com.vayu.weather.data.worker.WeatherWidgetWorker>(
            1, TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            com.vayu.weather.data.worker.WeatherWidgetWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun setupWeatherNotifications() {
        com.vayu.weather.data.worker.WeatherNotificationWorker.scheduleCurrentWeather(this)
        com.vayu.weather.data.worker.WeatherNotificationWorker.scheduleMorningForecast(this)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    companion object {
        /** Firebase Remote Config key — runtime ad enable/disable switch. */
        const val RC_KEY_ADS_ENABLED = "admob_ads_enabled"
        const val RC_KEY_INTERSTITIAL_INTERVAL_MS = "admob_interstitial_interval_ms"
        const val RC_KEY_MAX_INTERSTITIALS_SESSION = "admob_max_interstitials_per_session"
    }
}
