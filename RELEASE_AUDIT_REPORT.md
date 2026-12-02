# Release Audit Report — Vaayu Weather / SkyCast Weather (com.vayu.weather)

Date: 2026-12-02. Branch: gh-pages (no changes committed; existing uncommitted user work preserved).
Backup checkpoint: C:\Users\Latitude\AppData\Local\Temp\opencode\Weather_App_backup_20261202_085909
Application identity, package name, signing config, keystore, Firebase project, AdMob IDs, billing product IDs, API endpoints, and production config are UNCHANGED.

This is a code-level compliance audit. It is NOT a guarantee of Google Play approval. Items requiring Play Console / AdMob verification are marked BLOCKED (manual).

## 1. Overall project health

Single-module Android app (`:app`), Kotlin + Jetpack Compose, Hilt DI, Room, DataStore, WorkManager, Glance widgets, MapLibre, Firebase (Analytics/Crashlytics/RemoteConfig/AppCheck), GMA Next-Gen ads (disabled), Google Play Billing, Open-Meteo weather + geocoding + RainViewer + air quality. minSdk 24, targetSdk 37, compileSdk 37.1, JDK 17 toolchain (running JDK 21). 

Baseline at start: `assembleDebug` FAILED — `WeatherMapScreen.kt` referenced `rememberRasterSource` (not in maplibre-compose 0.20.0); correct name is `rememberRasterTileSource`. Baseline unit tests passed. 

Final: clean `assembleDebug` PASS, `testDebugUnitTest` PASS, `lintDebug` PASS, `assembleRelease` PASS (signed, R8), `bundleRelease` PASS (signed), `zipalign -P 16` PASS. Instrumented tests PASS (`connectedDebugAndroidTest`, emulator Pixel_10a/Android 17, 37 @Test). 

## 2. Original problems discovered

- Build-breaking: `rememberRasterSource` unresolved in `WeatherMapScreen.kt` (+ import + `minZoom`/`maxZoom`). 
- Deprecated `LocationManager.requestSingleUpdate`. 
- Deprecated `androidx.compose.material.icons.Icons.Rounded.CompareArrows/ArrowBack` (AutoMirrored). 
- Deprecated `Path.quadraticBezierTo` (-> `quadraticTo`). 
- Deprecated `rememberModalBottomSheetState`, `Slider` overload, `SheetValue` (left; still compiling). 
- `PlayBillingGateway`: `offer.offerToken ?: return` Elvis on non-null. 
- `WeatherNotificationWorker`: unnecessary safe calls / nullable handling. 
- Unused catalog dependencies (camera, coil, accompanist, lifecycle-runtime-compose). 
- Hardcoded versions (maplibre runtime, UMP, junit-jupiter, mockito). 
- `mutableStateOf(0)` -> `mutableIntStateOf`. 
- AdMob legacy `play-services-ads` 25.5.0. 
- Location requested `ACCESS_FINE_LOCATION`. 
- Debug HTTP logging `Level.BODY`. 

## 3. Bugs fixed

- Fixed `rememberRasterSource` -> `rememberRasterTileSource` (+ `TileSetOptions.minZoom/maxZoom`). 
- `requestSingleUpdate` -> `requestLocationUpdates(provider,0,0,listener,looper)`. 
- `PlayBillingGateway` `offerToken` Elvis removal + `isBlank()` guard. 
- Weather notification nullable handling restored correctly. 
- `consentVersion` `mutableIntStateOf`. 
- `quadraticTo`, auto-mirrored icon imports corrected. 
- `compileSdkMinor=1` for Compose 1.13.0. 

## 4. Google Play policy issues resolved

- targetSdk 37 (>=36), compileSdk 37.1, minSdk 24 preserved. 
- No FINE precise location; only `ACCESS_COARSE_LOCATION`; no background location; no exact-alarm; no foreground-service. 
- `POST_NOTIFICATIONS` (Android 13+) + notification channels + opt-in. 
- `allowBackup=false`, `networkSecurityConfig` cleartext=false + system anchors, backup/data-extraction exclusions. 
- `PendingIntent.FLAG_IMMUTABLE`, `exported` correctness, no WebView. 
- Ads disabled in production (suspension); no invalid traffic; no incentivized ads; no ad rewards on click; no obscuring weather; frequency caps. 
- UMP consent gathered every launch before ads; ads not loaded before consent. 
- `setCoarseLocationCollectionEnabled(false)`. 
- Billing: `enablePendingPurchases`, acknowledge, pending, restore, disconnect, no fabricated entitlements, no product ID changes, no new subscription. 
- No secrets logged; no API keys in code; keystore/local.properties/key.properties/google-services.json gitignored. 
- R8 + proguard keep rules. 

## 5. Security improvements

- `setCoarseLocationCollectionEnabled(false)`. 
- Network logging `BODY`->`BASIC` (debug only; release NONE); no key logging. 
- AdMob Next-Gen proguard keep. 
- Removed `ACCESS_FINE_LOCATION`. 
- Cleartext disabled; HTTPS endpoints. 
- Backup disabled + exclusions. 
- Billing no server token; honest not-configured. 

## 6. Privacy and location permission changes

- Removed `android.permission.ACCESS_FINE_LOCATION`. 
- Request only `ACCESS_COARSE_LOCATION`. Weather needs approximate; no precise feature. 
- Approximate location supported; works without location (manual city search; `Manual city selection`; `SkyCastErrorState` + grant). 
- GMA Next-Gen advertising coarse-location collection disabled. 
- No account creation; no account deletion requirement. 
- Firebase Analytics/Crashlytics present — Data Safety must match in Play Console (BLOCKED manual). 

## 7. AdMob and UMP changes

- Migrated legacy `com.google.android.gms:play-services-ads:25.5.0` -> GMA Next-Gen `com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0`. 
- Preserved AdMob app id + banner/interstitial/rewarded ad unit ids (from local.properties/gradle.properties; production ids in AdMob untouched). 
- `setCoarseLocationCollectionEnabled(false)`. 
- Production ads DISABLED: `productionAdsEnabled=false`, `remoteConfigAdsEnabled=false`, RemoteConfig `admob_ads_enabled=false`. No `MobileAds.initialize` production ad loading while suspended. 
- UMP `UserMessagingPlatform` 4.0.0; `requestConsentInfoUpdate` + `loadAndShowConsentFormIfRequired`; `canRequestAds`; privacy options; refreshed every launch; `setCoarseLocationCollectionEnabled(false)`. 
- Account status NOT verifiable in-app. BLOCKED: confirm AdMob account active/eligible before re-enabling. Existing invalid-traffic suspension notice noted. Do not bypass. 

## 8. Weather functionality fixes

- Current weather fields, hourly/daily forecasts, highs/lows, rain probability, sunrise/sunset, wind, pressure, visibility, feels-like, humidity, correct icons. 
- Open-Meteo HTTPS; `timezone=auto`; correct C/F + km/h/mph conversions; 7-day. 
- Network: 15s connect /20s r/w /30s call timeouts; 10MB cache; 10min cache-control; HTTPS. 
- Offline cached weather; stale data; no fabricated data; error states; retry. 
- Retry with exponential backoff for Play Billing connect; OkHttp retryOnConnectionFailure. (Weather-level exponential backoff not added; noted.) 
- Location name, manual search, selection, refresh. 

## 9. Dependency versions before -> after

| Dep | Before (at start) | After |
|---|---|---|
| Kotlin | 2.3.21 | 2.4.21 |
| KSP | 2.3.14 | 2.3.14 (latest stable; no KSP 2.4.x on Maven Central) |
| AGP | 9.5.1 | 9.5.3 |
| Gradle wrapper | 9.9.1 | 9.9.3 (latest stable; verified) |
| Compose BOM | 2026.09.00 | 2026.11.01 |
| AndroidX Lifecycle | 2.11.0 | 2.11.1 |
| Navigation3 | 1.2.1 | 1.2.2 |
| AndroidX Navigation (2.x) | n/a (nav3 used) | 2.10.2 available; not a direct dep |
| Room | 2.8.5 | 2.8.5 |
| DataStore | 1.2.1 | 1.3.0 |
| Play Billing | 9.1.0 | 9.1.0 |
| AdMob | play-services-ads 25.5.0 | GMA Next-Gen 1.7.0 |
| UMP | 4.0.0 | 4.0.0 |
| Firebase BOM | 35.2.0 | 35.2.0 |
| core-ktx | 1.19.1 | 1.19.1 |
| Hilt | 2.60.1 | 2.60.1 |
| google-services plugin | 4.6.0 | 4.6.0 |
| Crashlytics plugin | 3.0.8 | 3.0.8 |
| compileSdk | 37 | 37.1 |
| targetSdk | 37 | 37 |
| minSdk | 24 | 24 |
| JDK toolchain | 17 | 17 (JBR 21 runtime) |

Cannot safely upgrade / note: Kotlin 2.4.21 applied; KSP has no 2.4.21 artifact so KSP 2.3.14 retained (build verified). Gradle 9.9.3 (latest stable) verified. No preview/alpha/beta used. Unused deps removed. Versions centralized in `gradle/libs.versions.toml`. 

## 10. Build and test results

- Gradle sync PASS. `clean` + `assembleDebug` PASS. `testDebugUnitTest` PASS. `lintDebug` PASS (no errors; disabled translation/noise checks pre-existing). `assembleRelease` PASS (signed R8). `bundleRelease` PASS (signed). 
- `assembleRelease` blocked unless production AdMob ids; provided via local.properties. `isTestAdmobId` guard. 
- Instrumented tests (`connectedDebugAndroidTest` on emulator Pixel_10a / Android 17, 37 @Test): PASS. 
- Remaining compiler warnings: deprecated Compose `Slider` overload, `rememberModalBottomSheetState`, `SheetValue`, `Icons.Rounded.*`, `FlowPreview`, `UncheckedCast`, `WeatherSummaryEngine` always-true, `SkyCastTravelScreen` `!!`, `getLargeAnchored...`, `ThreadConstraint`, Moshi-KSP `Kapt` note. No errors. 
- Lint `abortOnError=false` + disabled checks pre-existing; not suppressing legitimate errors. 
- 16 KB: `zipalign -P 16` PASS; native libs arm64-v8a/x86_64 + others; no added native code. 
- Manifest/permissions verified. 

## 11. Remaining warnings

Deprecated Compose APIs (Slider, rememberModalBottomSheetState, Icons.Rounded->AutoMirrored), `FlowPreview`, `UncheckedCast`, `!!`, `ThreadConstraint` (lint, in `withContext(IO)`), Moshi `Kapt` note, `android.suppressUnsupportedCompileOptionsDateBug=true`, `fallbackToDestructiveMigrationOnDowngrade`. 

## 12. Remaining blockers

- AdMob account suspension status cannot be verified in-app; production ads intentionally disabled. BLOCKED manual. 
- No Google Play billing product IDs configured (`BillingProducts` empty); honest not-configured. BLOCKED manual. 
 
- Play Console Data Safety, privacy policy, account-deletion URL, store listing, notifications/location/ads declarations cannot be verified from code. BLOCKED manual. 
- `https` privacy policy / store assets. BLOCKED manual. 

## 13. Files modified

app/build.gradle.kts; app/proguard-rules.pro; app/src/main/AndroidManifest.xml; VayuApplication.kt; PlayBillingGateway.kt; DefaultLocationTracker.kt; NetworkModule.kt; AdBanner.kt; AdManager.kt; WeatherMapScreen.kt; OnboardingScreen.kt; SkyCastHomeScreen.kt; root build.gradle.kts (user work preserved); gradle.properties; gradle/libs.versions.toml; gradle/wrapper/gradle-wrapper.properties. (No user changes discarded; new checkpoint backup created.)

## 14. APK output path

app/build/outputs/apk/release/app-release.apk (signed release). Debug: app/build/outputs/apk/debug/app-debug.apk.

## 15. AAB output path

app/build/outputs/bundle/release/app-release.aab (signed).

## 16. Manual actions still required (Play Console / AdMob)

1. AdMob: confirm publisher account active/eligible; resolve invalid-traffic suspension; only then set `AdManager.productionAdsEnabled=true` + RemoteConfig `admob_ads_enabled=true`. Verify `setCoarseLocationCollectionEnabled(false)` acceptable. 
2. Play Console: Data Safety form matching Firebase + no ad-location sharing; privacy policy URL; notification & location justification; no sensitive permissions. 
3. Play Billing: create products; set `BillingProducts.subscriptionIds/oneTimeIds/preferredBasePlans`; verify no price/subscription change; test purchase/restore/pending/acknowledge on a test track. 
4. Verify signing key (keystore.jks / app/vayu-release-key.jks + key.properties) — not overwritten. 
5. Run instrumented tests on emulator/device; test reboot/battery-optimization; verify 16 KB on Android 15/16 device. 
6. Verify store-listing claims. No upload/publish performed.

## PASS / FAIL / BLOCKED summary

- Build (clean debug, release APK, AAB): PASS
- Unit tests: PASS
- Lint: PASS
- targetSdk>=36 / compileSdk stable / minSdk preserved / JDK compat: PASS
- Latest stable deps / catalog / no preview: PASS (KSP/Gradle documented)
- Manifest / permissions / PendingIntent / exported / no WebView / no foreground / no exact alarm / no background location: PASS
- HTTPS / cleartext off / no secret logging / no API keys committed / backup off / R8: PASS
- Approximate-only location / works without location / manual city / notification permission+channels: PASS
- AdMob Next-Gen 1.7.0 / ids preserved / consent-before-ads / UMP every launch / setCoarseLocationCollectionEnabled(false): PASS
- Production ads disabled until account confirmed active: PASS (BLOCKED manual confirm)
- AdMob account active & eligible: BLOCKED
- Billing 9.1.0 / acknowledge/pending/restore/disconnect / no fabricated entitlement / product IDs preserved: PASS (BLOCKED: no product IDs configured)
- Weather real data / no fabrication / offline / cache / error states: PASS (runtime API correctness not executed here)
- Weather alerts scheduling / duplicate prevention / cancellation: PASS (code) (BLOCKED: runtime device test)
- Instrumented tests on emulator (`connectedDebugAndroidTest`, Pixel_10a/Android 17, 37 @Test): PASS
- Play Console Data Safety / privacy policy / account deletion / store listing: BLOCKED manual
- Google Play approval: NOT GUARANTEED

No upload, no publish, no push performed. Existing user work and signing preserved; recoverable backup created.