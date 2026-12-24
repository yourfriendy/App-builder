package app.webshell.runtime

import android.app.Activity
import android.os.SystemClock
import android.webkit.WebView
import android.widget.FrameLayout
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * AdMob banner and interstitial, plus registration of the WebView so AdSense code on the site
 * itself is served through Google's WebView API for Ads.
 */
class Ads(private val activity: Activity, private val cfg: AppConfig) {
    private var banner: AdView? = null
    private var interstitial: InterstitialAd? = null
    private var navigations = 0
    private var lastShown = SystemClock.elapsedRealtime()
    private var started = false
    private var destroyed = false

    fun start(bannerBox: FrameLayout, webView: WebView) {
        // must happen on the main thread and before the first page is loaded
        if (cfg.adsenseWebView) MobileAds.registerWebView(webView)
        if (cfg.bannerAdId.isEmpty() && cfg.interstitialAdId.isEmpty()) return
        if (!cfg.adConsent) {
            initialize(bannerBox)
            return
        }
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    if (consent.canRequestAds()) initialize(bannerBox)
                }
            },
            { if (consent.canRequestAds()) initialize(bannerBox) },
        )
        if (consent.canRequestAds()) initialize(bannerBox) // consent from an earlier launch
    }

    private fun initialize(bannerBox: FrameLayout) {
        if (started || destroyed) return
        started = true
        MobileAds.initialize(activity) {
            activity.runOnUiThread {
                if (destroyed) return@runOnUiThread
                if (cfg.bannerAdId.isNotEmpty()) showBanner(bannerBox)
                if (cfg.interstitialAdId.isNotEmpty()) loadInterstitial()
            }
        }
    }

    private fun showBanner(box: FrameLayout) {
        val metrics = activity.resources.displayMetrics
        val view = AdView(activity)
        view.adUnitId = cfg.bannerAdId
        view.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, (metrics.widthPixels / metrics.density).toInt()))
        box.addView(view)
        view.loadAd(AdRequest.Builder().build())
        banner = view
    }

    private fun loadInterstitial() {
        InterstitialAd.load(activity, cfg.interstitialAdId, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
            override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
        })
    }

    /** Called for every in-app navigation; shows the interstitial at a natural break, never too often. */
    fun onNavigation() {
        if (cfg.interstitialAdId.isEmpty() || !started) return
        navigations++
        if (navigations < cfg.interstitialEvery) return
        if (SystemClock.elapsedRealtime() - lastShown < cfg.interstitialGapSeconds * 1000L) return
        val ad = interstitial
        if (ad == null) {
            loadInterstitial()
            return
        }
        navigations = 0
        interstitial = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastShown = SystemClock.elapsedRealtime()
                loadInterstitial()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { loadInterstitial() }
        }
        ad.show(activity)
    }

    fun pause() { banner?.pause() }
    fun resume() { banner?.resume() }
    fun destroy() {
        destroyed = true
        banner?.destroy()
    }
}
