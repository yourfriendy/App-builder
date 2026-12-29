package app.webshell.runtime

import android.app.Activity
import android.webkit.WebView
import android.widget.FrameLayout

/** Build without ads: nothing to do. */
@Suppress("UNUSED_PARAMETER")
class Ads(activity: Activity, cfg: AppConfig) {
    fun start(bannerBox: FrameLayout, webView: WebView) {}
    fun onNavigation() {}
    fun pause() {}
    fun resume() {}
    fun destroy() {}
}
