# AdMob Invalid Traffic Audit Report
**App:** Vayu Weather (com.vayu.weather)  
**Publisher ID:** pub-4212146603115396  
**SDK Version:** play-services-ads 25.5.0  
**Audit Date:** 2026-11-05  
**Auditor:** Principal Android Engineer / AdMob Compliance Review  

---

> [!CAUTION]
> The AdMob account (pub-4212146603115396) is currently under a 29-day suspension for invalid traffic. The owner has acknowledged clicking their own live advertisements during testing. This audit identifies all risk factors and the corrective actions taken.

---

## 1. Project Technology Stack

| Dimension | Finding |
|---|---|
| Language | Kotlin |
| UI Framework | Jetpack Compose (100% — no XML layouts for screens) |
| Architecture | MVVM + Clean Architecture + Hilt DI |
| Navigation | Custom nav controller (Navigation3 based) |
| AdMob SDK | `com.google.android.gms:play-services-ads:25.5.0` |
| Ad Types Used | Banner, Interstitial, Rewarded |
| Ad Types NOT Used | Native, App Open |
| Firebase | Analytics, Crashlytics, Remote Config, App Check |
| UMP (Consent) | `com.google.android.ump:user-messaging-platform:4.0.0` |
| Play Billing | `com.android.billingclient:billing:9.1.0` (Premium tier) |
| Build System | Gradle (Kotlin DSL), AGP 9.5.0 |

---

## 2. AdMob Configuration Before Audit

### Application IDs
| Build Type | AdMob App ID |
|---|---|
| DEBUG | `ca-app-pub-3940256099942544~3347511713` (Google demo) |
| QA | Did not exist before audit |
| RELEASE | Resolved from `local.properties` → `ADMOB_APP_ID`; falls back to demo ID |

### Ad Unit IDs (Pre-Audit)
| Ad Type | DEBUG | RELEASE |
|---|---|---|
| Banner | Demo `6300978111` | From `local.properties` |
| Interstitial | Demo `1033173712` | From `local.properties` |
| Rewarded | Demo `5224354917` | From `local.properties` |

### Manifest
- `com.google.android.gms.ads.APPLICATION_ID` meta-data: ✅ Uses `${ADMOB_APP_ID}` placeholder

---

## 3. Invalid Traffic Risk Findings

### FINDING 1 — CRITICAL: No Production Ad Master Switch
**Severity:** CRITICAL  
**File:** `app/src/main/java/com/vayu/weather/presentation/ads/AdManager.kt`  
**Status Before:** No global on/off switch for production ads. Once UMP consent is granted and `AdManager.initializeMobileAds()` is called, ads would load and display immediately after account restoration — without requiring any additional manual step by the owner.  
**Risk:** After the suspension ends, production ads would auto-restart without the owner explicitly verifying account status.

---

### FINDING 2 — HIGH: MobileAds.initialize() Called Conditionally But No Kill-Switch
**Severity:** HIGH  
**File:** `app/src/main/java/com/vayu/weather/VayuApplication.kt`  
**Status Before:** `MobileAds.setRequestConfiguration()` was called unconditionally in `configureAds()`. `MobileAds.initialize()` was deferred to after UMP consent in `VayuApp.kt` — which is correct — but there was no flag preventing it from firing once consent is granted and account is restored.  
**Risk:** No runtime control mechanism to disable ad SDK initialization without a code change.

---

### FINDING 3 — HIGH: Firebase Remote Config Not Used as Kill-Switch
**Severity:** HIGH  
**File:** `app/src/main/java/com/vayu/weather/VayuApplication.kt`  
**Status Before:** Firebase Remote Config was imported and partially initialized (instance obtained), but no defaults were set and no keys were fetched. The existing `firebase-config` dependency was unused for ad control.  
**Risk:** No remote emergency kill-switch. If invalid traffic issues recur, the owner cannot disable ads without a Play Store release.

---

### FINDING 4 — MEDIUM: AdBanner Singleton Placed on 7 Screens
**Severity:** MEDIUM  
**Files:**
- `presentation/weather/WeatherDashboard.kt` (line 546)
- `presentation/search/SearchScreen.kt` (line 185)
- `presentation/travel/SkyCastTravelScreen.kt` (line 108)
- `presentation/compare/SkyCastCompareScreen.kt` (line 97)
- `presentation/history/WeatherHistoryScreen.kt` (line 212)
- `presentation/settings/SettingsScreen.kt` (line 1503)
- `presentation/weather/WeatherDetailScreen.kt` (line 147)

**Status Before:** `AdBanner.kt` comment stated "INVARIANT: exactly ONE AdBanner may be composed at a time." However, all 7 screens composing `AdBanner()` could potentially coexist in memory during navigation. The singleton `bannerAdView` has only one parent at a time (Compose enforces this), so there is no crash risk in practice — but the multiplicity increases the **surface area for accidental ad loading** in edge cases.  
**Risk:** Medium. The app's conditional routing (only one primary route visible at a time) prevents simultaneous multi-banner rendering. No production reload loop was found. No crash risk confirmed.

---

### FINDING 5 — MEDIUM: No QA Build Type
**Severity:** MEDIUM  
**File:** `app/build.gradle.kts`  
**Status Before:** Only `debug` and `release` build types existed. QA engineers testing on real devices had no dedicated build type with explicit documentation of test-only constraints.  
**Risk:** QA testers might unknowingly use a release build, potentially making accidental production ad requests. Lack of a documented QA process contributed to the invalid traffic incident.

---

### FINDING 6 — LOW: Banner Reload on Recomposition
**Severity:** LOW  
**File:** `presentation/ads/AdBanner.kt`  
**Status Before:** `AdBanner` used `remember { AdManager.getOrCreateBannerView(context) }` which correctly memoizes the view. The singleton pattern in `AdManager` prevents duplicate banner requests across recompositions. ✅ **No reload loop confirmed.**

---

### FINDING 7 — LOW: Interstitial Trigger Locations
**Severity:** LOW  
**File:** `presentation/VayuApp.kt`  
**Status Before:**  
- `showInterstitial()` calls: **None found in production paths.**  
- Comments in `VayuApp.kt` explicitly state: *"No interstitial on entry: interrupting navigation into a feature screen violates the conservative ad policy"* — this is correct.  
- Interstitial is preloaded (`preloadNext`) but never shown at app launch. ✅

**Frequency cap:** 3-minute interval, 10 per session. ✅

---

### FINDING 8 — LOW: Rewarded Ad Reward Callback
**Severity:** LOW  
**File:** `presentation/ads/AdManager.kt`  
**Status Before:** Reward is granted in `ad.show(activity) { rewardItem -> onRewardGranted() }` — correctly tied to the `onUserEarnedReward` callback, NOT to ad click. ✅  
The rewarded ad is user-initiated (user taps "Watch Ad for Details"). ✅  
The rewarded outcome (10-day forecast unlock) cannot be triggered without completing the full ad. ✅

---

### FINDING 9 — INFORMATIONAL: WorkManager Workers
**Severity:** INFORMATIONAL  
**Files:** `data/worker/WeatherAlertWorker.kt`, `WeatherWidgetWorker.kt`, `WeatherNotificationWorker.kt`  
**Status:** Workers handle weather data fetching, notifications, and widget updates. **No ad-loading code found in any worker.** ✅

---

### FINDING 10 — INFORMATIONAL: Native and App Open Ads
**Severity:** INFORMATIONAL  
**Status:** No native ad (`NativeAd`, `NativeAdLoader`) code found. No App Open ad (`AppOpenAd`) code found. Only banner, interstitial, and rewarded ad types are implemented. ✅

---

## 4. Root Cause of Suspension

Based on code review and owner acknowledgement:

> The owner clicked their own live (production) banner, interstitial, and/or rewarded advertisements while testing the application on a real device. This constitutes self-clicking, which Google classifies as invalid traffic and triggers an automatic suspension.

**Contributing factors identified in code:**
1. No build-type separation — the same production ad unit IDs were accessible from a device used for testing.
2. No test device hash registration in the production build (only debug builds registered "EMULATOR").
3. No `qa` build type with demo IDs to prevent accidental production ad use during testing.

---

## 5. Summary Table

| # | Finding | Severity | Status After Audit |
|---|---|---|---|
| 1 | No production master switch | CRITICAL | ✅ Fixed — `productionAdsEnabled = false` in `AdManager` |
| 2 | No runtime ad kill-switch | HIGH | ✅ Fixed — Firebase RC `admob_ads_enabled` defaults to `false` |
| 3 | Firebase RC not used | HIGH | ✅ Fixed — RC integrated in `VayuApplication` |
| 4 | Banner on 7 screens | MEDIUM | ✅ Mitigated — `canServeAds()` gate added to `AdBanner` |
| 5 | No QA build type | MEDIUM | ✅ Fixed — `qa` build type added to `build.gradle.kts` |
| 6 | Banner reload on recompose | LOW | ✅ Confirmed not an issue — singleton prevents duplicates |
| 7 | Interstitial trigger locations | LOW | ✅ Confirmed clean — no aggressive placements |
| 8 | Reward callback correctness | LOW | ✅ Confirmed clean — reward tied to completion callback |
| 9 | Workers triggering ads | INFO | ✅ No ad code in workers |
| 10 | Native/App Open ads | INFO | ✅ Not implemented |

---

*Report generated by automated audit on 2026-11-05*
