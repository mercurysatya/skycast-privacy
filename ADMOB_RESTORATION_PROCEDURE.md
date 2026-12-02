# AdMob Account Restoration Procedure
**App:** Vayu Weather (com.vayu.weather)  
**Publisher ID:** pub-4212146603115396  
**Document version:** 1.0 — 2026-11-05  

---

> [!IMPORTANT]
> **This document contains the exact manual steps to follow AFTER Google restores your AdMob account.** Do not perform any step in Phase 2 or Phase 3 until Phase 1 is fully complete.

> [!CAUTION]
> Changing any code will NOT restore your account. Only Google can restore a suspended account. These steps enable production ads in the application AFTER restoration — not before.

---

## Overview

The restoration process has three phases:

```
Phase 1: Verify Google has restored the account (AdMob Console, no code)
Phase 2: Enable ads in code (two-layer gate)
Phase 3: Release, monitor, and confirm
```

---

## Phase 1 — Account Verification (No Code Changes)

### Step 1.1 — Wait for Suspension End

The suspension is for 29 days from the date Google applied it. Google may automatically restore the account after this period, subject to their compliance review. Do not attempt to contact Google about the suspension — it was stated as non-appealable.

**Expected restoration timeframe:** ~29 days from suspension date.

### Step 1.2 — Log In to AdMob Console

1. Open a browser and navigate to: **https://admob.google.com**
2. Sign in with the Google account associated with publisher ID `pub-4212146603115396`
3. Look at the top of the dashboard

### Step 1.3 — Confirm Account Status is "Active"

**What to look for:**
- ✅ **"Active"** — account is restored, proceed to Phase 2
- 🔴 **"Suspended"** — still suspended, do NOT enable ads
- 🟡 **"Under review"** — wait for review to complete, do NOT enable ads
- 🟡 Any warning banner — investigate before enabling ads

### Step 1.4 — Check the Policy Center

1. In the AdMob Console sidebar, click **Policy Center** or navigate to: **https://admob.google.com/policyCenter**
2. Confirm: **"No violations found"** or all previous violations are marked as resolved
3. If any new violations appear, address them before enabling ads

### Step 1.5 — Verify Ad Unit Status

1. In the AdMob Console, navigate to **Apps** → **Vayu Weather**
2. Click **Ad units**
3. For each ad unit (Banner, Interstitial, Rewarded), confirm status is **Active**
4. If any are paused or flagged, investigate before enabling ads

### Step 1.6 — Screenshot Confirmation

Take a screenshot of:
- The AdMob dashboard showing "Active" account status
- The Policy Center showing no violations
- All ad units showing "Active"

Keep these screenshots as your compliance record.

---

## Phase 2 — Enable Ads in Code (Two-Layer Gate)

Both layers must be enabled independently. This prevents accidental ad re-enabling from either side alone.

### Step 2.1 — Enable the Firebase Remote Config Kill-Switch (Do This First)

> [!TIP]
> Do this BEFORE the code change. The Remote Config value takes effect immediately without a release, giving you a runtime kill-switch you can use if anything goes wrong.

1. Open **Firebase Console**: https://console.firebase.google.com
2. Select your project (the one connected to com.vayu.weather)
3. In the left sidebar, click **Remote Config** (under Engage)
4. Find the key: **`admob_ads_enabled`**
   - If it doesn't exist, click **Add parameter**, enter key `admob_ads_enabled`, default value `false`
5. Set the value to **`true`**
6. Click **Save**
7. Click **Publish changes**
8. Confirm the publish dialog

The app will pick up this value within 1 hour on existing installs, or immediately on the next cold start after the new release is installed.

### Step 2.2 — Enable the Compile-Time Flag

Open the file:
**`app/src/main/java/com/vayu/weather/presentation/ads/AdManager.kt`**

Find this line (approximately line 56):
```kotlin
var productionAdsEnabled: Boolean = false   // ← CHANGE TO true ONLY AFTER ACCOUNT IS RESTORED
```

Change it to:
```kotlin
var productionAdsEnabled: Boolean = true    // Production ads enabled — account restored [DATE]
```

Add a comment above documenting the change:
```kotlin
// RESTORATION NOTE: Production ads re-enabled on [DATE].
// AdMob Console confirmed "Active" status for pub-4212146603115396.
// Firebase RC admob_ads_enabled set to true in Firebase Console.
// See ADMOB_RESTORATION_PROCEDURE.md Phase 1 for verification record.
```

### Step 2.3 — Run Tests

```bash
cd C:\Weather_App
gradlew.bat :app:testDebugUnitTest
```

> [!NOTE]
> The test `productionAdsEnabled defaults to false` will now fail because the value is `true`. Update that test assertion to `assertTrue(...)` to reflect the new enabled state. All other 431 tests must still pass.

### Step 2.4 — Update the Test

In file `app/src/test/java/com/vayu/weather/AdManagerTest.kt`, find:
```kotlin
@Test
fun `productionAdsEnabled defaults to false`() {
    assertFalse(
        "CRITICAL: productionAdsEnabled must default to false during suspension",
        AdManager.productionAdsEnabled
    )
}
```

Update to:
```kotlin
@Test
fun `productionAdsEnabled is true after account restoration`() {
    // Account restored on [DATE]. Production ads re-enabled.
    // See ADMOB_RESTORATION_PROCEDURE.md for verification record.
    assertTrue(
        "productionAdsEnabled is true after account restoration",
        AdManager.productionAdsEnabled
    )
}
```

### Step 2.5 — Full Test Suite

```bash
gradlew.bat :app:testDebugUnitTest
```

All tests must pass (now 432 again after the update).

---

## Phase 3 — Release and Monitor

### Step 3.1 — Increment Version

In `app/build.gradle.kts`, update:
```kotlin
versionCode = 6       // Was 5
versionName = "1.6"   // Was 1.5 — or appropriate semantic version
```

### Step 3.2 — Build the Release APK/AAB

```bash
# Ensure production IDs are in local.properties or gradle.properties
# ADMOB_APP_ID=ca-app-pub-4212146603115396~XXXXXXXXXX
# ADMOB_BANNER_ID=ca-app-pub-4212146603115396/XXXXXXXXXX
# ADMOB_INTERSTITIAL_ID=ca-app-pub-4212146603115396/XXXXXXXXXX
# ADMOB_REWARDED_ID=ca-app-pub-4212146603115396/XXXXXXXXXX

gradlew.bat :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab
```

### Step 3.3 — Device Test (Release Build)

Before publishing, install the release APK and verify:

```bash
gradlew.bat :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Confirm:
- [ ] Banner ad appears on Weather dashboard
- [ ] Banner shows real ad content (NOT "Test Ad" label)
- [ ] No interstitial on launch
- [ ] Rewarded ad available via "Watch Ad for Details"
- [ ] Check logcat confirms `AdMob initialized` fires

```bash
adb logcat -s "AdManager" | grep "init\|load\|show"
```

Expected:
```
D AdManager: AdMob initialized: {...}
D AdManager: Loading interstitial ad
D AdManager: Interstitial ad loaded successfully
D AdManager: Loading rewarded ad
D AdManager: Rewarded ad loaded
```

### Step 3.4 — Upload to Google Play

1. Open Google Play Console: https://play.google.com/console
2. Navigate to Vayu Weather → **Release** → **Production**
3. Upload the new AAB
4. Complete release notes
5. Submit for review

### Step 3.5 — Post-Release Monitoring (First 48 Hours)

| When | What to Check | Action if Problem |
|---|---|---|
| Immediately | AdMob Console — any new warnings? | Set RC `admob_ads_enabled = false` |
| 1 hour | Impression count > 0? | If still 0, verify RC fetch and both flags |
| 6 hours | eCPM within normal range? | If anomalous, investigate |
| 24 hours | Crashlytics — any new ad crashes? | Hotfix if needed |
| 48 hours | No new AdMob policy warnings? | ✅ Restoration complete |

---

## Emergency Procedures

### Emergency Ad Kill (Without a Release)

If you notice any invalid traffic pattern or receive a new AdMob warning AFTER restoration:

1. **Immediately** open Firebase Console → Remote Config
2. Set `admob_ads_enabled = false`
3. Click **Save** then **Publish changes**
4. The app will disable all ad requests within 1 hour on all existing installs
5. Investigate the issue before re-enabling

### Emergency Ad Kill (Code Hotfix)

If the Remote Config kill-switch is not working:

1. Set `AdManager.productionAdsEnabled = false` in `AdManager.kt`
2. Build and release a hotfix: `gradlew.bat :app:bundleRelease`
3. Upload to Google Play as an urgent update

---

## Summary: The Two-Layer Safety Gate

Production ads in Vayu Weather require BOTH gates to be open:

```
Gate 1 (compile-time): AdManager.productionAdsEnabled = true
Gate 2 (runtime):      Firebase RC admob_ads_enabled = true

Both must be TRUE for production ads to serve.
Either can be set to FALSE to immediately stop all ads.
```

This design means:
- **Account owner** controls Gate 1 (requires a release)
- **Firebase Console** controls Gate 2 (instant, no release needed)
- **Default state of both** = `false` (safe — suspension mode)

---

*Restoration procedure document version 1.0 — 2026-11-05*
