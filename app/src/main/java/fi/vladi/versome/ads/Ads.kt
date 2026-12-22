package fi.vladi.versome.ads

import android.app.Activity
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.*
import fi.vladi.versome.BuildConfig

class Ads(private val activity: Activity) {
    var ready by mutableStateOf(false)
        private set
    var privacyRequired by mutableStateOf(false)
        private set
    private var consentInFlight = false
    private var initialized = false
    private var initializing = false
    private var destroyed = false
    private var loading = false
    private var interstitial: InterstitialAd? = null
    private var completions = 0
    private var lastShown: Long? = null
    private val seenResults = mutableSetOf<String>()
    private val consent = UserMessagingPlatform.getConsentInformation(activity)

    fun refreshConsent() {
        if (destroyed || consentInFlight || activity.isFinishing) return
        consentInFlight = true
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(activity, params, {
            if (destroyed) return@requestConsentInfoUpdate
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                consentInFlight = false
                update()
            }
        }, {
            consentInFlight = false
            update()
        })
    }

    private fun update() {
        if (destroyed) return
        privacyRequired = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consent.canRequestAds()) { ready = false; interstitial = null; return }
        if (!initialized && !initializing) {
            initializing = true
            MobileAds.initialize(activity) {
                activity.runOnUiThread { initializing = false; initialized = true; if (!destroyed && consent.canRequestAds()) { ready = true; preload() } }
            }
        } else if (initialized) { ready = true; preload() }
    }

    fun privacy() {
        if (privacyRequired && !destroyed) UserMessagingPlatform.showPrivacyOptionsForm(activity) { update() }
    }

    private fun preload() {
        if (!ready || destroyed || interstitial != null || loading) return
        loading = true
        InterstitialAd.load(activity, BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    loading = false
                    if (!destroyed && ready) interstitial = ad
                }
                override fun onAdFailedToLoad(error: LoadAdError) { loading = false }
            })
    }

    fun completed(id: String) {
        if (seenResults.add(id)) completions++
        preload()
    }

    // Only called after a newly completed result screen has been seen and dismissed.
    fun afterResult(online: Boolean) {
        if (!online || !ready || destroyed || completions < 2) return
        val now = SystemClock.elapsedRealtime()
        if (lastShown?.let { now - it < 120_000L } == true) return
        val ad = interstitial ?: run { preload(); return }
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() { lastShown = SystemClock.elapsedRealtime(); completions = 0 }
            override fun onAdDismissedFullScreenContent() { preload() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { preload() }
        }
        ad.show(activity)
    }

    fun destroy() { destroyed = true; ready = false; interstitial = null }
}

@Composable
fun Banner(widthDp: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember(context, widthDp) {
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp.coerceAtLeast(1)))
        }
    }
    DisposableEffect(view) {
        view.loadAd(AdRequest.Builder().build())
        onDispose { view.destroy() }
    }
    AndroidView(factory = { view }, modifier = modifier)
}
