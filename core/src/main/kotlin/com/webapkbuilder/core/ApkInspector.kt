package com.webapkbuilder.core

/** What a previously built app contains; enough to edit it and build it again. */
class ApkContents(
    /** assets/webapp_config.json, or null if the APK was not made by this builder */
    val configJson: String?,
    /** bundled web project (paths relative to assets/www) */
    val www: Map<String, ByteArray>,
    /** the largest launcher icon */
    val icon: ByteArray?,
)

object ApkInspector {
    fun read(apk: ByteArray): ApkContents {
        val entries = ApkZip.read(apk)
        val config = entries.firstOrNull { it.name == "assets/webapp_config.json" }?.data?.toString(Charsets.UTF_8)
        val www = entries.filter { it.name.startsWith("assets/www/") }.associate { it.name.removePrefix("assets/www/") to it.data }
        val icon = entries.filter { it.name.startsWith("res/") && it.name.endsWith("ic_launcher.png") }
            .maxByOrNull { ApkPatcher.pngSize(it.data) ?: 0 }?.data
        return ApkContents(config, www, icon)
    }
}
