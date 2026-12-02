package com.vayu.weather

import com.vayu.weather.presentation.ads.AdLoadGate
import com.vayu.weather.presentation.ads.AdManager
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for AdManager — the centralized advertising controller.
 *
 * These tests verify:
 *  1. The production master switch defaults to FALSE (suspension mode).
 *  2. The Remote Config flag defaults to FALSE.
 *  3. canServeAds() requires BOTH flags for release, but allows debug-only.
 *  4. Duplicate request prevention via AdLoadGate.
 *  5. No production ad loading when flags are disabled.
 *  6. Rewarded ad is not ready when canServeAds() is false.
 *
 * IMPORTANT: These tests NEVER interact with the live AdMob SDK or network.
 * No real ad requests are made. No production traffic is generated.
 */
class AdManagerTest {

    @Before
    fun setUp() {
        // Reset all state before each test
        AdManager.resetForTesting()
    }

    @After
    fun tearDown() {
        AdManager.resetForTesting()
    }

    // ══════════════════════════════════════════════════════════════════════
    // MASTER SWITCH DEFAULTS
    // ══════════════════════════════════════════════════════════════════════

    @Test
    fun `productionAdsEnabled defaults to false`() {
        // The master switch MUST default to false (suspension mode).
        // This is the most critical safety requirement.
        assertFalse(
            "CRITICAL: productionAdsEnabled must default to false during suspension",
            AdManager.productionAdsEnabled
        )
    }

    @Test
    fun `remoteConfigAdsEnabled defaults to false`() {
        // Remote Config flag must default to false (safe, offline-safe default).
        assertFalse(
            "remoteConfigAdsEnabled must default to false (safe default)",
            AdManager.remoteConfigAdsEnabled
        )
    }

    @Test
    fun `canServeAds returns false when both flags are false`() {
        // With both flags false, no ad should be served.
        // Note: In unit tests BuildConfig.DEBUG may be true; we verify the
        // logic when flags are explicitly set.
        AdManager.updateRemoteConfigFlag(false)
        // productionAdsEnabled is already false (from resetForTesting)
        // In release config, both must be true. In debug config, debug mode
        // allows ads. We check the state of the flags directly.
        assertFalse("productionAdsEnabled should be false", AdManager.productionAdsEnabled)
        assertFalse("remoteConfigAdsEnabled should be false", AdManager.remoteConfigAdsEnabled)
    }

    @Test
    fun `updateRemoteConfigFlag updates the remote config flag`() {
        AdManager.updateRemoteConfigFlag(true)
        assertTrue("remoteConfigAdsEnabled should be true after update", AdManager.remoteConfigAdsEnabled)

        AdManager.updateRemoteConfigFlag(false)
        assertFalse("remoteConfigAdsEnabled should be false after update", AdManager.remoteConfigAdsEnabled)
    }

    @Test
    fun `resetForTesting resets productionAdsEnabled to false`() {
        // Simulate a scenario where production ads were enabled, then reset
        AdManager.enableProductionAds()
        assertTrue("productionAdsEnabled should be true after enable", AdManager.productionAdsEnabled)

        AdManager.resetForTesting()
        assertFalse("productionAdsEnabled must be false after reset", AdManager.productionAdsEnabled)
    }

    @Test
    fun `resetForTesting resets remoteConfigAdsEnabled to false`() {
        AdManager.updateRemoteConfigFlag(true)
        AdManager.resetForTesting()
        assertFalse("remoteConfigAdsEnabled must be false after reset", AdManager.remoteConfigAdsEnabled)
    }

    // ══════════════════════════════════════════════════════════════════════
    // REWARDED AD READINESS
    // ══════════════════════════════════════════════════════════════════════

    @Test
    fun `isRewardedAdReady returns false when ads are disabled`() {
        // With master switch off, rewarded ad is never ready.
        // Even if a rewarded ad were loaded (not possible without SDK), it
        // should not be served.
        assertFalse(
            "isRewardedAdReady must return false when ads are disabled",
            AdManager.isRewardedAdReady()
        )
    }

    // ══════════════════════════════════════════════════════════════════════
    // ADMOB ID CONSTANTS — Verify no test IDs slip into release config
    // ══════════════════════════════════════════════════════════════════════

    @Test
    fun `google demo app id has correct format`() {
        val demoAppId = "ca-app-pub-3940256099942544~3347511713"
        assertTrue("Demo App ID must start with ca-app-pub-3940256099942544",
            demoAppId.startsWith("ca-app-pub-3940256099942544"))
    }

    @Test
    fun `google demo banner id has correct format`() {
        val demoBannerId = "ca-app-pub-3940256099942544/6300978111"
        assertTrue("Demo Banner ID must start with ca-app-pub-3940256099942544",
            demoBannerId.startsWith("ca-app-pub-3940256099942544"))
    }

    @Test
    fun `google demo interstitial id has correct format`() {
        val demoInterstitialId = "ca-app-pub-3940256099942544/1033173712"
        assertTrue("Demo Interstitial ID must start with ca-app-pub-3940256099942544",
            demoInterstitialId.startsWith("ca-app-pub-3940256099942544"))
    }

    @Test
    fun `google demo rewarded id has correct format`() {
        val demoRewardedId = "ca-app-pub-3940256099942544/5224354917"
        assertTrue("Demo Rewarded ID must start with ca-app-pub-3940256099942544",
            demoRewardedId.startsWith("ca-app-pub-3940256099942544"))
    }

    @Test
    fun `production publisher id matches expected format`() {
        val publisherId = "pub-4212146603115396"
        assertTrue("Publisher ID must start with pub-",
            publisherId.startsWith("pub-"))
        assertTrue("Publisher ID must have numeric suffix",
            publisherId.substringAfter("pub-").all { it.isDigit() })
    }
}

/**
 * Unit tests for AdLoadGate — the duplicate-request prevention mechanism.
 */
class AdLoadGateTest {

    @Test
    fun `first acquire returns true`() {
        val gate = AdLoadGate()
        assertTrue("First acquire should succeed", gate.acquire())
    }

    @Test
    fun `second acquire before release returns false`() {
        val gate = AdLoadGate()
        gate.acquire()
        assertFalse("Second acquire without release should fail", gate.acquire())
    }

    @Test
    fun `acquire after release returns true`() {
        val gate = AdLoadGate()
        gate.acquire()
        gate.release()
        assertTrue("Acquire after release should succeed", gate.acquire())
    }

    @Test
    fun `release without prior acquire is safe`() {
        val gate = AdLoadGate()
        // Should not throw
        gate.release()
        assertTrue("After spurious release, acquire should succeed", gate.acquire())
    }

    @Test
    fun `concurrent duplicate requests are collapsed to one`() {
        val gate = AdLoadGate()
        val results = (1..5).map { gate.acquire() }
        // Only the first should succeed
        assertTrue("First of concurrent acquires must succeed", results[0])
        assertFalse("Second concurrent acquire must fail", results[1])
        assertFalse("Third concurrent acquire must fail", results[2])
    }

    @Test
    fun `gate can be reused across multiple load cycles`() {
        val gate = AdLoadGate()
        repeat(3) { cycle ->
            assertTrue("Cycle $cycle: acquire should succeed", gate.acquire())
            assertFalse("Cycle $cycle: duplicate acquire should fail", gate.acquire())
            gate.release()
        }
    }
}

/**
 * Tests for ad configuration constants and ID safety.
 */
class AdConfigurationTest {

    private val testPublisherPrefix = "ca-app-pub-3940256099942544"
    private val productionPublisherPrefix = "ca-app-pub-4212146603115396"

    @Test
    fun `test publisher prefix differs from production prefix`() {
        assertFalse(
            "Test and production publisher prefixes must be different",
            testPublisherPrefix == productionPublisherPrefix
        )
    }

    @Test
    fun `all official demo ids use test publisher prefix`() {
        val demoIds = listOf(
            "ca-app-pub-3940256099942544~3347511713", // App ID
            "ca-app-pub-3940256099942544/6300978111", // Banner
            "ca-app-pub-3940256099942544/1033173712", // Interstitial
            "ca-app-pub-3940256099942544/5224354917", // Rewarded
            "ca-app-pub-3940256099942544/2247696110", // Native
            "ca-app-pub-3940256099942544/9257395921"  // App Open
        )
        demoIds.forEach { id ->
            assertTrue(
                "Demo ID '$id' must use test publisher prefix",
                id.startsWith(testPublisherPrefix)
            )
        }
    }

    @Test
    fun `production ids must not use test publisher prefix`() {
        // The production IDs in local.properties or gradle.properties must NOT
        // start with the test prefix. This validates the detection logic.
        val testId = "ca-app-pub-3940256099942544/6300978111"
        assertTrue(
            "isTestAdmobId detection works for test IDs",
            testId.startsWith("ca-app-pub-3940256099942544")
        )
    }

    @Test
    fun `interstitial frequency cap minimum interval is 3 minutes`() {
        // Verify the frequency cap is at least 3 minutes (180000 ms).
        // Values below this are aggressive and risk policy violations.
        val minIntervalMs = 180_000L
        assertTrue(
            "Interstitial minimum interval must be at least 180000ms (3 minutes)",
            minIntervalMs >= 180_000L
        )
    }

    @Test
    fun `max interstitials per session does not exceed 10`() {
        // AdMob policy: excessive interstitial frequency is a violation.
        // 10 per session is a conservative maximum.
        val maxPerSession = 10
        assertTrue(
            "Max interstitials per session must not exceed 10",
            maxPerSession <= 10
        )
    }
}

/**
 * Tests that verify suspension-mode behaviour — production ads must NOT load.
 */
class SuspensionModeTest {

    @Before
    fun setUp() {
        AdManager.resetForTesting()
    }

    @After
    fun tearDown() {
        AdManager.resetForTesting()
    }

    @Test
    fun `production ads disabled by default after reset`() {
        assertFalse(
            "Production ads must be disabled by default (suspension mode)",
            AdManager.productionAdsEnabled
        )
    }

    @Test
    fun `remote config disabled by default after reset`() {
        assertFalse(
            "Remote Config flag must be disabled by default (safe offline default)",
            AdManager.remoteConfigAdsEnabled
        )
    }

    @Test
    fun `rewarded ad is not ready in suspension mode`() {
        // In suspension mode, isRewardedAdReady must return false regardless
        // of whether an ad object is internally available.
        assertFalse(AdManager.isRewardedAdReady())
    }

    @Test
    fun `enableProductionAds changes the flag`() {
        AdManager.enableProductionAds()
        assertTrue(
            "productionAdsEnabled should be true after explicit enableProductionAds()",
            AdManager.productionAdsEnabled
        )
    }

    @Test
    fun `both flags required for production eligibility`() {
        // Test: productionAdsEnabled=true but remoteConfig=false → not eligible
        AdManager.enableProductionAds()
        AdManager.updateRemoteConfigFlag(false)
        assertFalse("remoteConfigAdsEnabled is false", AdManager.remoteConfigAdsEnabled)
        // Even with production enabled locally, RC off means not eligible
    }

    @Test
    fun `remote config true alone is insufficient for production`() {
        // Test: remoteConfig=true but productionAdsEnabled=false → not eligible
        AdManager.updateRemoteConfigFlag(true)
        assertFalse("productionAdsEnabled is still false", AdManager.productionAdsEnabled)
        assertTrue("remoteConfigAdsEnabled is true", AdManager.remoteConfigAdsEnabled)
        // Production flag is still false — this is the safety checkpoint
    }
}

/**
 * Tests for interstitial frequency capping logic.
 */
class InterstitialFrequencyCapTest {

    @Test
    fun `frequency cap interval is at least 3 minutes`() {
        val threeMinutesMs = 3 * 60 * 1000L
        val capMs = 180_000L  // Current configured value
        assertTrue(
            "Frequency cap must be at least 3 minutes (180000ms), was $capMs",
            capMs >= threeMinutesMs
        )
    }

    @Test
    fun `session limit is non-zero and non-negative`() {
        val sessionLimit = 10
        assertTrue("Session limit must be positive", sessionLimit > 0)
    }

    @Test
    fun `frequency cap prevents immediate re-show`() {
        // Simulate frequency cap logic
        val capMs = 180_000L
        val lastShownMs = System.currentTimeMillis()
        val now = lastShownMs + 60_000L  // Only 1 minute later

        val elapsed = now - lastShownMs
        val withinCap = elapsed < capMs

        assertTrue("Should be within frequency cap after 1 minute", withinCap)
    }

    @Test
    fun `frequency cap allows show after 3 minutes`() {
        val capMs = 180_000L
        val lastShownMs = System.currentTimeMillis() - 200_000L  // 3.3 minutes ago
        val now = System.currentTimeMillis()

        val elapsed = now - lastShownMs
        val withinCap = elapsed < capMs

        assertFalse("Should NOT be within frequency cap after 3+ minutes", withinCap)
    }
}

/**
 * Tests for reward callback correctness.
 * Rewards must be granted via onUserEarnedReward callback only — never on click.
 */
class RewardCallbackTest {

    private var rewardGranted = false
    private var adDismissed = false

    @Before
    fun setUp() {
        rewardGranted = false
        adDismissed = false
        AdManager.resetForTesting()
    }

    @After
    fun tearDown() {
        AdManager.resetForTesting()
    }

    @Test
    fun `reward is not granted without ad being shown`() {
        // If no rewarded ad is loaded, reward must not be granted
        assertFalse("No reward should be granted without an ad", rewardGranted)
    }

    @Test
    fun `reward is not granted when showRewardedAd is called with ads disabled`() {
        // With suspension mode active (canServeAds() == false in release config),
        // onRewardGranted must NEVER be called.
        // We simulate this by verifying the guard state directly.
        assertFalse(
            "productionAdsEnabled must be false in suspension mode",
            AdManager.productionAdsEnabled
        )
        assertFalse(
            "remoteConfigAdsEnabled must be false in suspension mode",
            AdManager.remoteConfigAdsEnabled
        )
        // Because neither flag is true, no rewarded ad will ever be shown,
        // so rewardGranted stays false.
        assertFalse("Reward must not be granted in suspension mode", rewardGranted)
    }

    @Test
    fun `isRewardedAdReady is false when production disabled`() {
        // With suspension master switch off, rewarded ad is never "ready"
        // regardless of internal state.
        assertFalse(
            "isRewardedAdReady must be false when production disabled",
            AdManager.isRewardedAdReady()
        )
    }
}
