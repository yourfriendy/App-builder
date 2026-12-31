package com.webapkbuilder.core

/** A tab of the generated app's bottom bar. [icon] is one of [Extras.TAB_ICONS]. */
data class NavTab(val title: String, val url: String, val icon: String)

/** Optional features of the generated app. Serialized into the same JSON object as [WebAppConfig]. */
data class Extras(
    // ads
    val admobAppId: String = "",
    val bannerAdId: String = "",
    val interstitialAdId: String = "",
    val bannerTop: Boolean = false,
    val interstitialEvery: Int = 4,
    val interstitialGapSeconds: Int = 60,
    val adsenseWebView: Boolean = false,
    val adConsent: Boolean = true,
    val testAds: Boolean = false,
    // navigation
    val toolbar: Boolean = false,
    val tabs: List<NavTab> = emptyList(),
    val fabType: String = "none", // none | whatsapp | phone | email | link
    val fabValue: String = "",
    val confirmExit: Boolean = false,
    // engagement
    val ratePrompt: Boolean = false,
    val updateUrl: String = "",
    // security and links
    val appLock: Boolean = false,
    val deepLinks: Boolean = false,
    // content
    val hideSelectors: String = "",
    val textZoom: Int = 100,
    val offlineMessage: String = "",
    /** give pages window.AppDB, a SQLite database on the phone */
    val sqlite: Boolean = false,
    // backend apps
    val port: Int = 0, // 0 = pick a free port
    val lan: Boolean = false, // also reachable from the Wi-Fi network (password required)
    val adminHash: String = "", // PasswordHash.create(...), never the password itself
    val adminConsole: Boolean = true,
    val serverButton: Boolean = true,
    val envVars: String = "", // KEY=value lines handed to the server
    val startPath: String = "/",
) {
    val nativeAds get() = testAds || bannerAdId.isNotBlank() || interstitialAdId.isNotBlank()

    /** True when the app must be built from the template that contains the Google Mobile Ads SDK. */
    val usesAds get() = nativeAds || adsenseWebView || admobAppId.isNotBlank()

    /** Replaces the ad ids with Google's public test ids when test mode is on. */
    fun effective(): Extras = if (!testAds) this else copy(admobAppId = TEST_APP_ID, bannerAdId = TEST_BANNER_ID, interstitialAdId = TEST_INTERSTITIAL_ID)

    /** A problem the user has to fix before building, or null. */
    fun problem(): String? {
        if (!testAds) {
            if (admobAppId.isNotBlank() && !APP_ID.matches(admobAppId)) return "AdMob app ID looks like ca-app-pub-1234567890123456~1234567890"
            for (id in listOf(bannerAdId, interstitialAdId)) if (id.isNotBlank() && !UNIT_ID.matches(id)) return "Ad unit IDs look like ca-app-pub-1234567890123456/1234567890"
            if (nativeAds && admobAppId.isBlank()) return "Banner and full-screen ads need your AdMob app ID"
        }
        if (port != 0 && port !in 1024..65535) return "The port must be between 1024 and 65535 (or 0 for automatic)"
        if (lan && adminHash.isBlank()) return "Wi-Fi access needs an admin password"
        if (!startPath.startsWith("/")) return "The start page must begin with /"
        for (line in envVars.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }) {
            if (!ENV_LINE.matches(line)) return "Environment variables must look like NAME=value"
            if (line.startsWith("APP_")) return "Names starting with APP_ are reserved"
        }
        if (tabs.size > 5) return "At most 5 bottom tabs"
        if (tabs.any { it.title.isBlank() || it.url.isBlank() }) return "Every tab needs a title and a link"
        if (fabType != "none" && fabValue.isBlank()) return "Enter a number, address or link for the floating button"
        if (updateUrl.isNotBlank() && !updateUrl.startsWith("https://")) return "The update file link must start with https://"
        return null
    }

    fun jsonFields(): String {
        fun q(s: String) = Json.quote(s)
        val tabsJson = tabs.joinToString(",") { "{\"title\":${q(it.title)},\"url\":${q(it.url)},\"icon\":${q(it.icon)}}" }
        return "\"admobAppId\":${q(admobAppId)},\"bannerAdId\":${q(bannerAdId)},\"interstitialAdId\":${q(interstitialAdId)}," +
            "\"bannerTop\":$bannerTop,\"interstitialEvery\":$interstitialEvery,\"interstitialGapSeconds\":$interstitialGapSeconds," +
            "\"adsenseWebView\":$adsenseWebView,\"adConsent\":$adConsent,\"testAds\":$testAds," +
            "\"toolbar\":$toolbar,\"tabs\":[$tabsJson],\"fabType\":${q(fabType)},\"fabValue\":${q(fabValue)},\"confirmExit\":$confirmExit," +
            "\"ratePrompt\":$ratePrompt,\"updateUrl\":${q(updateUrl)},\"appLock\":$appLock,\"deepLinks\":$deepLinks," +
            "\"port\":$port,\"lan\":$lan,\"adminHash\":${q(adminHash)},\"adminConsole\":$adminConsole,\"serverButton\":$serverButton,\"envVars\":${q(envVars)},\"startPath\":${q(startPath)}," +
            "\"sqlite\":$sqlite,\"hideSelectors\":${q(hideSelectors)},\"textZoom\":$textZoom,\"offlineMessage\":${q(offlineMessage)}"
    }

    companion object {
        val TAB_ICONS = listOf("home", "search", "cart", "user", "heart", "info", "bell", "chat", "grid", "settings", "globe", "star")
        const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
        const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
        private val ENV_LINE = Regex("[A-Za-z_][A-Za-z0-9_]*=.*")
        private val APP_ID = Regex("ca-app-pub-\\d{10,20}~\\d{6,14}")
        private val UNIT_ID = Regex("ca-app-pub-\\d{10,20}/\\d{6,14}")
    }
}
