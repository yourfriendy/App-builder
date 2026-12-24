package com.webapkbuilder.core

/** Everything the generated app reads at runtime from assets/webapp_config.json. */
data class WebAppConfig(
    val mode: String = "remote",           // "remote" = load [url]; "local" = bundled files in assets/www
    val url: String = "",
    val name: String = "Web App",
    val javascript: Boolean = true,
    val pullToRefresh: Boolean = true,
    val fullscreen: Boolean = false,
    val keepScreenOn: Boolean = false,
    val zoom: Boolean = false,
    val desktopMode: Boolean = false,
    val openExternalInBrowser: Boolean = true,
    val extraHosts: List<String> = emptyList(),
    val orientation: String = "auto",      // auto | portrait | landscape
    val statusBarColor: String = "",       // "#RRGGBB" or empty
    val navigationBarColor: String = "",   // "#RRGGBB" or empty
    val splash: Boolean = true,            // show icon + name on splashColor until the first page is ready
    val splashColor: String = "",          // "#RRGGBB" or empty (white)
    val secure: Boolean = false,           // block screenshots / screen recording
    val askDownloadLocation: Boolean = true, // dialog with file name and folder before each download
    val userAgent: String = "",
    val injectCss: String = "",
    val injectJs: String = "",
    // permissions (these also decide which <uses-permission> stay in the manifest)
    val notifications: Boolean = true,
    val downloads: Boolean = true,
    val camera: Boolean = true,
    val microphone: Boolean = true,
    val location: Boolean = true,
    val vibrate: Boolean = true,
    val extras: Extras = Extras(),
) {
    fun enabledPermissionGroups(): Set<String> = buildSet {
        if (notifications) add("notifications")
        if (downloads) add("downloads")
        if (camera) add("camera")
        if (microphone) add("microphone")
        if (location) add("location")
        if (vibrate) add("vibrate")
    }

    fun toJson(): String {
        fun q(s: String) = Json.quote(s)
        return buildString {
            append("{")
            append("\"mode\":${q(mode)},\"url\":${q(url)},\"name\":${q(name)},")
            append("\"javascript\":$javascript,\"pullToRefresh\":$pullToRefresh,\"fullscreen\":$fullscreen,")
            append("\"keepScreenOn\":$keepScreenOn,\"zoom\":$zoom,\"desktopMode\":$desktopMode,")
            append("\"openExternalInBrowser\":$openExternalInBrowser,")
            append("\"extraHosts\":[${extraHosts.joinToString(",") { q(it) }}],")
            append("\"orientation\":${q(orientation)},\"statusBarColor\":${q(statusBarColor)},\"userAgent\":${q(userAgent)},")
            append("\"navigationBarColor\":${q(navigationBarColor)},\"splash\":$splash,\"splashColor\":${q(splashColor)},")
            append("\"secure\":$secure,\"askDownloadLocation\":$askDownloadLocation,")
            append("\"injectCss\":${q(injectCss)},\"injectJs\":${q(injectJs)},")
            append("\"notifications\":$notifications,\"downloads\":$downloads,\"camera\":$camera,")
            append("\"microphone\":$microphone,\"location\":$location,\"vibrate\":$vibrate,")
            append(extras.jsonFields())
            append("}")
        }
    }
}

object Json {
    fun quote(s: String): String = buildString {
        append('"')
        for (c in s) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c.code < 0x20 -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
        append('"')
    }
}

object Permissions {
    val ALWAYS = setOf("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE")

    val GROUPS: Map<String, List<String>> = linkedMapOf(
        "notifications" to listOf("android.permission.POST_NOTIFICATIONS"),
        "downloads" to listOf(
            "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO",
        ),
        "camera" to listOf("android.permission.CAMERA"),
        "microphone" to listOf("android.permission.RECORD_AUDIO", "android.permission.MODIFY_AUDIO_SETTINGS"),
        "location" to listOf("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_COARSE_LOCATION"),
        "vibrate" to listOf("android.permission.VIBRATE"),
    )

    fun toRemove(enabledGroups: Set<String>): Set<String> =
        GROUPS.filterKeys { it !in enabledGroups }.values.flatten().toSet()
}
