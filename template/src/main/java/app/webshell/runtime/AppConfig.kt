package app.webshell.runtime

import android.content.Context
import org.json.JSONObject

/** Reads assets/webapp_config.json, which the builder rewrites for every generated app. */
class AppConfig(j: JSONObject) {
    val mode: String = j.optString("mode", "remote")
    val url: String = j.optString("url", "")
    val name: String = j.optString("name", "")
    val javascript = j.optBoolean("javascript", true)
    val pullToRefresh = j.optBoolean("pullToRefresh", true)
    val fullscreen = j.optBoolean("fullscreen", false)
    val keepScreenOn = j.optBoolean("keepScreenOn", false)
    val zoom = j.optBoolean("zoom", false)
    val desktopMode = j.optBoolean("desktopMode", false)
    val openExternalInBrowser = j.optBoolean("openExternalInBrowser", true)
    val extraHosts: List<String> = j.optJSONArray("extraHosts")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
    val orientation: String = j.optString("orientation", "auto")
    val statusBarColor: String = j.optString("statusBarColor", "")
    val navigationBarColor: String = j.optString("navigationBarColor", "")
    val splash = j.optBoolean("splash", true)
    val splashColor: String = j.optString("splashColor", "")
    val secure = j.optBoolean("secure", false)
    val askDownloadLocation = j.optBoolean("askDownloadLocation", true)
    val userAgent: String = j.optString("userAgent", "")
    val injectCss: String = j.optString("injectCss", "")
    val injectJs: String = j.optString("injectJs", "")
    val notifications = j.optBoolean("notifications", true)
    val downloads = j.optBoolean("downloads", true)
    val camera = j.optBoolean("camera", true)
    val microphone = j.optBoolean("microphone", true)
    val location = j.optBoolean("location", true)
    val vibrate = j.optBoolean("vibrate", true)

    // ads
    val bannerAdId: String = j.optString("bannerAdId", "")
    val interstitialAdId: String = j.optString("interstitialAdId", "")
    val bannerTop = j.optBoolean("bannerTop", false)
    val interstitialEvery = j.optInt("interstitialEvery", 4)
    val interstitialGapSeconds = j.optInt("interstitialGapSeconds", 60)
    val adsenseWebView = j.optBoolean("adsenseWebView", false)
    val adConsent = j.optBoolean("adConsent", true)

    // navigation
    val toolbar = j.optBoolean("toolbar", false)
    val tabs: List<Tab> = j.optJSONArray("tabs")?.let { a ->
        List(a.length()) { i -> a.getJSONObject(i).let { Tab(it.optString("title"), it.optString("url"), it.optString("icon")) } }
    } ?: emptyList()
    val fabType: String = j.optString("fabType", "none")
    val fabValue: String = j.optString("fabValue", "")
    val confirmExit = j.optBoolean("confirmExit", false)

    // engagement, security, content
    val ratePrompt = j.optBoolean("ratePrompt", false)
    val updateUrl: String = j.optString("updateUrl", "")
    val appLock = j.optBoolean("appLock", false)
    val hideSelectors: String = j.optString("hideSelectors", "")
    val textZoom = j.optInt("textZoom", 100)
    val offlineMessage: String = j.optString("offlineMessage", "")

    class Tab(val title: String, val url: String, val icon: String)

    val startUrl: String get() = if (mode == "local" || mode == "server") LOCAL_START else url

    val sqlite = j.optBoolean("sqlite", false)

    // backend apps
    val port = j.optInt("port", 0)
    val lan = j.optBoolean("lan", false)
    val adminHash: String = j.optString("adminHash", "")
    val adminConsole = j.optBoolean("adminConsole", true)
    val serverButton = j.optBoolean("serverButton", true)
    val envVars: String = j.optString("envVars", "")
    val startPath: String = j.optString("startPath", "/")

    companion object {
        const val ASSET_HOST = "appassets.androidplatform.net"
        const val LOCAL_START = "https://$ASSET_HOST/index.html"

        fun load(ctx: Context): AppConfig = try {
            AppConfig(JSONObject(ctx.assets.open("webapp_config.json").bufferedReader().use { it.readText() }))
        } catch (e: Exception) {
            AppConfig(JSONObject())
        }
    }
}
