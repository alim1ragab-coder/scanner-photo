package com.ragab.scannerphoto

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentForm
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * AdMob, deliberately small: one banner on the home screen and nothing else.
 *
 * The IDs below are Google's official test IDs. Before publishing, replace
 * TEST_BANNER_UNIT with the real banner unit, and the APPLICATION_ID meta-data in
 * AndroidManifest.xml with the real AdMob app id.
 */
object Ads {

    const val TEST_BANNER_UNIT = "ca-app-pub-3940256099942544/9214589741"

    /** Set this to the production banner unit when the app is published. */
    val bannerUnitId: String = TEST_BANNER_UNIT

    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        runCatching {
            MobileAds.initialize(context) { }
            requestConsent(context)
        }
    }

    /** UMP: ask for consent once, and reload ads when the user changes it. */
    private fun requestConsent(context: Context) {
        val activity = context.findActivity() ?: return
        val information: ConsentInformation = UserMessagingPlatform.getConsentInformation(context)
        val params = ConsentRequestParameters.Builder().build()
        information.requestConsentInfoUpdate(
            activity,
            params,
            {
                ConsentForm.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error == null && information.canRequestAds()) {
                        MobileAds.initialize(activity) { }
                    }
                }
            },
            { }
        )
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

/**
 * The banner itself. If ads cannot load (no network, consent refused, no fill),
 * this draws nothing and the reserved slot keeps its height, so the list never jumps.
 */
@Composable
fun AdsBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = Ads.bannerUnitId
                    runCatching { loadAd(AdRequest.Builder().build()) }
                }
            }
        )
    }
}
