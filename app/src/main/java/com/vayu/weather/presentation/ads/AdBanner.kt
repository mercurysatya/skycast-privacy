package com.vayu.weather.presentation.ads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.vayu.weather.presentation.ConsentManager

/**
 * Adaptive banner ad (GMA Next-Gen) that fills the screen width.
 *
 * SUSPENSION SAFETY: no-op (zero height) when:
 *   - [AdManager.canServeAds] returns false (suspension kill-switch or premium)
 *   - UMP consent has not been granted
 *
 * Ad loading failures never affect weather functionality. The AdView is a
 * process-wide singleton owned by [AdManager].
 *
 * INVARIANT: exactly ONE AdBanner may be composed at a time.
 */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // Subscribe to consent changes so this re-evaluates after UMP completes.
    @Suppress("UNUSED_EXPRESSION") AdManager.consentVersion.value

    if (!AdManager.canServeAds()) return
    if (!ConsentManager.canRequestAds(context)) return

    val adView = remember { AdManager.getOrCreateBannerView(context) } ?: return

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { adView },
        onRelease = { /* cached view outlives individual screens; do not destroy */ }
    )
}
