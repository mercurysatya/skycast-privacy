# AdMob Testing Procedure
**App:** Vayu Weather (com.vayu.weather)  
**Publisher ID:** pub-4212146603115396  
**Document version:** 1.0 — 2026-11-05  

---

> [!CAUTION]
> **NEVER click live production advertisements for testing. Ever.**  
> Clicking your own production ads constitutes invalid traffic and can result in permanent account termination. This procedure uses Google demo ad unit IDs for all interaction testing.

---

## Prerequisites

- Android device running Android 7.0 (API 24) or higher
- ADB installed and device connected / USB debugging enabled
- Android Studio installed with the Vayu project open
- **Physical device preferred** — emulators have limitations with ad rendering

---

## Part A — Suspension-Mode Testing (Current State)
### Verifying ads are completely disabled in release builds

This is the most important test during the suspension period.

### A1 — Build and Install Release APK

```bash
# From the project root (Windows):
gradlew.bat :app:assembleRelease -PallowTestAdmobIds=true

# Install on connected device:
adb install -r app/build/outputs/apk/release/app-release.apk
```

### A2 — Launch and Navigate All Screens

| Step | Action | Expected Result |
|---|---|---|
| 1 | Launch the app | Splash screen shows, app opens to Weather dashboard |
| 2 | Observe dashboard | **NO banner ad visible.** No blank white space where ad would be. |
| 3 | Navigate to Search tab | **NO banner ad visible** at the bottom of the search screen |
| 4 | Navigate to Favorites tab | Favorites screen loads normally, no ad |
| 5 | Navigate to Map tab | Map renders normally, no ad |
| 6 | Navigate back to Weather tab | Dashboard renders normally |
| 7 | Tap Travel (from Search) | Travel screen opens, **no ad** |
| 8 | Tap Compare (from Favorites) | Compare screen opens, **no ad** |
| 9 | Open Settings | Settings screen loads, **no ad** |
| 10 | Open Weather History | History screen loads, **no ad** |
| 11 | Open Weather Detail | Detail screen loads, **no ad** |

### A3 — Verify No Ad Requests in Logcat

```bash
adb logcat -s "AdManager" "Ads" "MobileAds" | grep -i "load\|request\|show\|init"
```

**Expected output during suspension mode (release build):**
```
D AdManager: getOrCreateBannerView skipped — ads not eligible
D AdManager: Skipping interstitial load — ads not eligible (suspension or premium)
D AdManager: Skipping rewarded ad load — ads not eligible (suspension or premium)
D AdManager: Skipping MobileAds init — ads not eligible (suspension or premium)
```

**If you see any of the following, there is a problem:**
```
D AdManager: Loading interstitial ad          ← PROBLEM
D AdManager: Loading rewarded ad              ← PROBLEM
D AdManager: AdMob initialized                ← PROBLEM in release build
```

### A4 — Offline Functionality

| Step | Action | Expected Result |
|---|---|---|
| 1 | Enable airplane mode | — |
| 2 | Launch the app | App launches normally |
| 3 | Navigate all screens | All screens load; no crash due to missing ads |
| 4 | Disable airplane mode | — |

---

## Part B — Debug Build Testing (Demo Ads)
### Verifying demo ads work correctly without touching production

### B1 — Build and Install Debug APK

```bash
gradlew.bat :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### B2 — Verify Demo Ad Unit IDs

```bash
adb logcat -s "AdManager" | grep "ADMOB_BANNER_ID\|ADMOB_INTERSTITIAL_ID"
```

Confirm the IDs shown are `ca-app-pub-3940256099942544/...` (Google demo), NOT `ca-app-pub-4212146603115396/...` (production).

### B3 — Banner Ad Testing

| Step | Action | Expected Result |
|---|---|---|
| 1 | Open Settings | Scroll to bottom |
| 2 | Observe | **"Test Ad" label must be visible** on the banner |
| 3 | ✅ Confirm label | Label says "Test Ad" or "Ad" with Google branding |
| 4 | ❌ STOP if no label | Do not interact; re-verify demo IDs in logcat |

> [!WARNING]
> If you do NOT see a "Test Ad" label, STOP IMMEDIATELY. Do not tap the advertisement. Verify the debug build is installed (not release) and that demo ad unit IDs are configured.

### B4 — Interstitial Ad Testing (Debug Only)

The interstitial is currently not triggered from any navigation path (by design). To test it programmatically:

1. Open logcat: `adb logcat -s "AdManager"`
2. Navigate through the app — the interstitial is preloaded but NOT shown
3. Confirm logcat shows: `D AdManager: Loading interstitial ad` then `D AdManager: Interstitial ad loaded successfully`
4. Confirm no interstitial appears on any navigation action

### B5 — Rewarded Ad Testing (Debug Only)

| Step | Action | Expected Result |
|---|---|---|
| 1 | On Weather dashboard, find the "Watch Ad for Details" button | Should appear for free users |
| 2 | Tap the button | A demo rewarded ad should appear |
| 3 | Confirm "Test Ad" label | Visible in the ad |
| 4 | Watch the ad completely | Do NOT close early |
| 5 | Reward granted | "10-day forecast" unlocked |
| 6 | Confirm reward = completion | Reward is NOT granted if you close early |

> [!NOTE]
> The reward callback (`onRewardGranted`) fires only when the `onUserEarnedReward` SDK callback fires — when the user completes the rewarded video. It does NOT fire on ad click.

### B6 — Recomposition Safety

1. Rotate the device while a banner is visible
2. Navigate away and back to the screen showing the banner
3. Check logcat — confirm banner load fires only ONCE per session:
   ```
   D AdManager: Loading banner...
   ```
   NOT multiple times.

---

## Part C — QA Build Testing

### C1 — Build and Install QA APK

```bash
gradlew.bat :app:assembleQa
adb install -r app/build/outputs/apk/qa/app-qa.apk
```

### C2 — Verify QA Uses Demo IDs

The QA build type uses identical demo IDs to debug (`ca-app-pub-3940256099942544/...`).

```bash
adb logcat -s "AdManager" | grep "banner_id\|interstitial_id\|rewarded_id"
```

Confirm demo IDs appear, never production IDs.

### C3 — Full Navigation Checklist (QA)

Repeat all steps from Part B with the QA APK. Every ad must show "Test Ad" label.

---

## Part D — Automated Test Execution

### D1 — Unit Tests

```bash
gradlew.bat :app:testDebugUnitTest
```

**Required minimum:** All 432 tests pass.

**Specific ad tests to verify:**
```bash
gradlew.bat :app:testDebugUnitTest --tests "com.vayu.weather.AdManagerTest"
gradlew.bat :app:testDebugUnitTest --tests "com.vayu.weather.SuspensionModeTest"
gradlew.bat :app:testDebugUnitTest --tests "com.vayu.weather.AdLoadGateTest"
```

### D2 — Key Test Cases

| Test | What It Verifies |
|---|---|
| `productionAdsEnabled defaults to false` | Master switch defaults to OFF |
| `remoteConfigAdsEnabled defaults to false` | RC flag defaults to OFF |
| `isRewardedAdReady returns false when ads are disabled` | No rewarded ad while suspended |
| `first acquire returns true` | AdLoadGate prevents duplicate requests |
| `second acquire before release returns false` | AdLoadGate collapses concurrent loads |
| `frequency cap prevents immediate re-show` | 3-minute cap enforced |

---

## Part E — Things to NEVER Do

| ❌ Prohibited Action | Why |
|---|---|
| Click banner ads in a release build | Invalid traffic — publisher account violation |
| Click interstitial ads in a release build | Invalid traffic |
| Click rewarded ads in a release build | Invalid traffic |
| Use production APK for ad interaction testing | Always use debug or QA builds with demo IDs |
| Set `productionAdsEnabled = true` before account restoration | Would resume live ad traffic prematurely |
| Share the production APK with QA engineers for ad testing | Use QA build with demo IDs |
| Test interstitial frequency by rapidly navigating | Could generate test traffic on demo IDs (harmless but bad practice) |

---

## Part F — Logcat Reference

### Useful logcat filters

```bash
# All ad-related messages
adb logcat -s "AdManager" "ConsentManager" "MobileAds" "Ads"

# Confirm suspension mode active
adb logcat -s "AdManager" | grep "not eligible"

# Firebase RC fetch result
adb logcat -s "VayuApplication" | grep "Remote Config"

# UMP consent status
adb logcat -s "ConsentManager" | grep "consent\|can_request"
```

### Expected logcat (release, suspension mode)

```
D VayuApplication: Firebase App initialized
D VayuApplication: Firebase Analytics initialized  
D VayuApplication: Firebase Remote Config initialized
D VayuApplication: Remote Config fetched: admob_ads_enabled = false
D AdManager: Remote Config ads_enabled = false
D AdManager: Skipping MobileAds init — ads not eligible (suspension or premium)
D AdManager: getOrCreateBannerView skipped — ads not eligible
D AdManager: Skipping interstitial load — ads not eligible (suspension or premium)
D AdManager: Skipping rewarded ad load — ads not eligible (suspension or premium)
```

### Expected logcat (debug build, demo ads active)

```
D VayuApplication: Firebase Remote Config initialized
D AdManager: Remote Config ads_enabled = false
  [Note: RC flag is false, but DEBUG build allows demo ads regardless via canServeAds()]
D AdManager: Loading interstitial ad
D AdManager: Interstitial ad loaded successfully
D AdManager: Loading rewarded ad
D AdManager: Rewarded ad loaded
```

---

*Testing procedure document version 1.0 — 2026-11-05*
