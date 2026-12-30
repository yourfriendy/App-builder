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
            "\"sqlite\":$sqlite,\"hideSelectors\":${q(hideSelectors)},\"textZoom\":$textZoom,\"offlineMessage\":${q(offlineMessage)}"
    }

    companion object {
        val TAB_ICONS = listOf("home", "search", "cart", "user", "heart", "info", "bell", "chat", "grid", "settings", "globe", "star")
        const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
        const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
        private val APP_ID = Regex("ca-app-pub-\\d{10,20}~\\d{6,14}")
        private val UNIT_ID = Regex("ca-app-pub-\\d{10,20}/\\d{6,14}")
    }
}
