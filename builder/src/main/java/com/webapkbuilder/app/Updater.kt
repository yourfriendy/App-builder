package com.webapkbuilder.app

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

/**
 * In-app updates from GitHub Releases. CI publishes a release "v1.0.<build>" whose APK is signed with the
 * key stored in the repository secrets, so Android accepts it as an update of the installed app.
 */
object Updater {
    const val REPO = "yourfriendy/App-builder"

    class Release(val tag: String, val build: Long, val name: String, val notes: String, val apkUrl: String, val sizeBytes: Long)

    fun installedBuild(ctx: Context): Long = PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    fun installedName(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 30000
        setRequestProperty("User-Agent", "WebApkBuilder-Updater")
    }

    /** Latest published release, or null if there is none. Blocking: call from a background thread. */
    fun fetchLatest(): Release? {
        val c = open("https://api.github.com/repos/$REPO/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        if (c.responseCode == 404) return null
        if (c.responseCode != 200) error("GitHub answered ${c.responseCode}")
        val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val tag = json.getString("tag_name")
        val build = Regex("""(\d+)\.(\d+)\.(\d+)""").find(tag)?.groupValues?.get(3)?.toLongOrNull() ?: return null
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk")) {
                return Release(tag, build, json.optString("name", tag), json.optString("body", ""), a.getString("browser_download_url"), a.optLong("size"))
            }
        }
        return null
    }

    fun isNewer(ctx: Context, r: Release) = r.build > installedBuild(ctx)

    /** Downloads the release APK into the cache, reporting progress 0..1. */
    fun download(ctx: Context, r: Release, onProgress: (Float) -> Unit): File {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "WebApk-Builder.apk")
        val c = open(r.apkUrl)
        c.setRequestProperty("Accept", "application/octet-stream")
        if (c.responseCode != 200) error("Download failed (${c.responseCode})")
        val total = if (c.contentLengthLong > 0) c.contentLengthLong else r.sizeBytes
        var done = 0L
        c.inputStream.use { input ->
            out.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        return out
    }

    /** True when the downloaded APK is the same app, newer, and signed by the same key as the installed one. */
    fun check(ctx: Context, apk: File): String? {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(apk.path, 0) ?: return "The downloaded file is not a valid APK"
        if (info.packageName != ctx.packageName) return "The downloaded APK is a different app"
        if (PackageInfoCompat.getLongVersionCode(info) <= installedBuild(ctx)) return "Already up to date"
        val mine = signers(ctx, null, ctx.packageName)
        val theirs = signers(ctx, apk.path, null)
        if (mine.isEmpty() || theirs.isEmpty() || mine != theirs) {
            return "The update is signed with a different key than the installed app, so Android would refuse it. Uninstall this app once and install the release APK from GitHub."
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun signers(ctx: Context, archivePath: String?, pkg: String?): Set<String> {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val info: PackageInfo? = if (archivePath != null) pm.getPackageArchiveInfo(archivePath, flags) else pm.getPackageInfo(pkg!!, flags)
        val sigs = if (Build.VERSION.SDK_INT >= 28) info?.signingInfo?.apkContentsSigners else info?.signatures
        return sigs?.map { s -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }?.toSet() ?: emptySet()
    }
}
