# AdMob Release Readiness Checklist
**App:** Vayu Weather (com.vayu.weather)  
**Publisher ID:** pub-4212146603115396  
**Document version:** 1.0 — 2026-11-05  

---

> [!CAUTION]
> **DO NOT publish a release with production ads enabled until ALL items in Section 1 (Account Verification) are confirmed.** The AdMob account is currently suspended. Enabling production ads before restoration will serve no impressions and may further complicate the account status.

---

## Section 0 — Current Status (Suspension Mode)

| Item | Status |
|---|---|
| AdMob account status | 🔴 SUSPENDED (pub-4212146603115396) |
| `AdManager.productionAdsEnabled` | 🔴 FALSE (required during suspension) |
| Firebase RC `admob_ads_enabled` | 🔴 false (required during suspension) |
| Production ad requests | 🔴 BLOCKED (all three layers enforce this) |
| App functional without ads | ✅ CONFIRMED |
| All 432 unit tests passing | ✅ CONFIRMED |
| Debug build (demo ads) working | ✅ CONFIRMED |
| QA build (demo ads) working | ✅ CONFIRMED |

---

## Section 1 — Account Verification (Must complete BEFORE enabling ads)

> [!IMPORTANT]
> These steps require manual verification in the AdMob Console. No code change can automate this. The owner must complete all items personally.

- [ ] **1.1** Log in to AdMob Console at https://admob.google.com with the account for publisher ID `pub-4212146603115396`
- [ ] **1.2** Confirm the account status banner shows **"Active"** (not "Suspended", "Under review", or any warning state)
- [ ] **1.3** Confirm the suspension period of 29 days has fully elapsed
- [ ] **1.4** Confirm no additional warnings, strikes, or enforcement actions are shown
- [ ] **1.5** Check all ad units under the account — confirm none are individually paused or flagged
- [ ] **1.6** Review the AdMob Policy Center for any outstanding violations: https://admob.google.com/policyCenter
- [ ] **1.7** Confirm the app(s) listed under the account are all in good standing
- [ ] **1.8** Confirm payment information is up to date (past-due accounts may also affect delivery)

---

## Section 2 — Code Changes Required to Enable Ads

> [!WARNING]
> Complete Section 1 entirely before making any code changes.

### 2.1 Enable the compile-time flag

**File:** `app/src/main/java/com/vayu/weather/presentation/ads/AdManager.kt`

Change line:
```kotlin
var productionAdsEnabled: Boolean = false   // ← CHANGE TO true ONLY AFTER ACCOUNT IS RESTORED
```
To:
```kotlin
var productionAdsEnabled: Boolean = true    // ← Enabled after account restoration confirmed
```

Add a code comment with the date and confirmation reference:
```kotlin
// Production ads re-enabled on [DATE] after AdMob account restoration confirmed.
// AdMob Console status verified as "Active" by [OWNER NAME] on [DATE].
```

### 2.2 Enable the Firebase Remote Config kill-switch

1. Open the Firebase Console: https://console.firebase.google.com
2. Navigate to your project → **Remote Config**
3. Find the key `admob_ads_enabled`
4. Set the value to `true`
5. Click **Publish changes**
6. The app will pick up the new value within 1 hour (or immediately on next cold start)

> [!NOTE]
> The app can serve ads only after BOTH the code flag (`productionAdsEnabled = true`) AND the Remote Config flag (`admob_ads_enabled = true`) are active. This two-layer gate prevents accidental re-enabling from either side alone.

---

## Section 3 — Build Verification Checklist

- [ ] **3.1** Run all unit tests: `gradlew.bat :app:testDebugUnitTest` — all 432 must pass
- [ ] **3.2** Verify `AdManagerTest.productionAdsEnabled defaults to false` FAILS after enabling (expected — it proves the flag is now `true`)
  - Update the test to `assertTrue(...)` for the new enabled state
- [ ] **3.3** Run lint: `gradlew.bat :app:lintRelease` — no new errors
- [ ] **3.4** Build debug APK: `gradlew.bat :app:assembleDebug` — SUCCESS
- [ ] **3.5** Build QA APK: `gradlew.bat :app:assembleQa` — SUCCESS
- [ ] **3.6** Build release APK with production IDs: `gradlew.bat :app:assembleRelease` — SUCCESS (without `-PallowTestAdmobIds=true`)
- [ ] **3.7** Inspect merged manifest: `app/build/intermediates/merged_manifests/release/AndroidManifest.xml` — `com.google.android.gms.ads.APPLICATION_ID` must show production app ID, NOT `ca-app-pub-3940256099942544~3347511713`

---

## Section 4 — Device Testing Checklist (Release Build)

- [ ] **4.1** Install release APK on a physical device
- [ ] **4.2** Confirm banner appears on Weather dashboard (after UMP consent if EEA)
- [ ] **4.3** Banner shows real (non-demo) content — no "Test Ad" label
- [ ] **4.4** Banner is NOT positioned over navigation buttons or interactive elements
- [ ] **4.5** Interstitial does NOT appear on app launch
- [ ] **4.6** Interstitial does NOT appear on simple navigation (tab switching)
- [ ] **4.7** Rewarded ad is available on the "Watch Ad for Details" button
- [ ] **4.8** Rewarded ad shows real content (no "Test Ad" label)
- [ ] **4.9** Watching rewarded ad fully unlocks 10-day forecast
- [ ] **4.10** Closing rewarded ad early does NOT grant the reward
- [ ] **4.11** Premium users see NO ads anywhere
- [ ] **4.12** App works fully offline (no ad crashes)
- [ ] **4.13** Check logcat — interstitial should load but NOT show on launch:
  ```bash
  adb logcat -s "AdManager" | grep "load\|show"
  ```
  Expected: `Loading interstitial ad` then `Interstitial ad loaded successfully` — NO `Showing interstitial ad` at launch
- [ ] **4.14** Rotate device — banner does NOT reload (stays at 1 request per session)

---

## Section 5 — AdMob Policy Compliance Checklist

- [ ] **5.1** Banner ads are positioned at the bottom of content — not overlapping interactive elements
- [ ] **5.2** No ads appear within content that is primarily composed of ads (no ad walls)
- [ ] **5.3** Rewarded ads are clearly optional (button label is "Watch Ad for Details", not forced)
- [ ] **5.4** Privacy policy is linked from the app settings
- [ ] **5.5** UMP consent form appears for EEA/UK users (test via debug geography in `ConsentManager`)
- [ ] **5.6** Privacy options (GDPR opt-out) are accessible via Settings
- [ ] **5.7** No ads shown before UMP consent is obtained for EEA users
- [ ] **5.8** `AD_ID` permission is handled correctly (auto-included by GMA SDK)
- [ ] **5.9** App targets API 37 (current) — ✅ confirmed in `build.gradle.kts`

### Policy References
- Ad placement policies: https://support.google.com/admob/answer/3342054
- Invalid traffic: https://support.google.com/admob/answer/3342099
- Test ads: https://developers.google.com/admob/android/test-ads
- EU user consent: https://support.google.com/admob/answer/6223431

---

## Section 6 — Google Play Store Checklist

- [ ] **6.1** Data Safety form updated to reflect ad SDK data collection (Advertising ID)
- [ ] **6.2** App content rating is appropriate for ad categories shown
- [ ] **6.3** Version code incremented from 5 to 6 (or higher)
- [ ] **6.4** Version name updated to reflect the release
- [ ] **6.5** Release notes mention no ad-related changes (do not advertise compliance changes)
- [ ] **6.6** App signing key is the same as previous release (do not change)

---

## Section 7 — Post-Release Monitoring

After the first production release with ads re-enabled:

- [ ] **7.1** Monitor AdMob Console for 48 hours — check for any new policy warnings
- [ ] **7.2** Monitor impression counts — confirm requests are flowing normally
- [ ] **7.3** Monitor eCPM — confirm no fill rate anomalies
- [ ] **7.4** Monitor Firebase Crashlytics — confirm no new crashes related to ad SDK
- [ ] **7.5** If ANY new warning appears in AdMob Console, immediately set Firebase RC `admob_ads_enabled = false` and release a hotfix with `productionAdsEnabled = false`

---

*Checklist version 1.0 — 2026-11-05*
