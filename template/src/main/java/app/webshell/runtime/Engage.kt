package app.webshell.runtime

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** "Rate this app" prompt plus update and announcement popups from a JSON file the owner hosts. */
object Engage {
    private fun prefs(a: Activity) = a.getSharedPreferences("engage", Context.MODE_PRIVATE)

    private fun open(a: Activity, url: String) {
        try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { }
    }

    /** Asks on every 6th start until the user rates or says never. */
    fun maybeAskForRating(a: Activity) {
        val p = prefs(a)
        if (p.getBoolean("rate_done", false)) return
        val n = p.getInt("launches", 0) + 1
        p.edit().putInt("launches", n).apply()
        if (n % 6 != 0) return
        AlertDialog.Builder(a)
            .setTitle("Enjoying ${a.applicationInfo.loadLabel(a.packageManager)}?")
            .setMessage("A quick rating helps a lot.")
            .setPositiveButton("Rate") { _, _ -> p.edit().putBoolean("rate_done", true).apply(); open(a, "market://details?id=${a.packageName}") }
            .setNeutralButton("Never") { _, _ -> p.edit().putBoolean("rate_done", true).apply() }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun parts(v: String) = v.split('.').map { s -> s.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    private fun isNewer(remote: String, installed: String): Boolean {
        val a = parts(remote)
        val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /**
     * File format: {"version":"1.2","url":"https://…/app.apk","message":"What changed",
     *               "announcement":{"id":"1","title":"Hello","text":"…","link":"https://…"}}
     */
    fun check(a: Activity, address: String) {
        Thread {
            try {
                val c = URL(address).openConnection() as HttpURLConnection
                c.connectTimeout = 10000
                c.readTimeout = 10000
                if (c.responseCode != 200) return@Thread
                val json = JSONObject(c.inputStream.bufferedReader().use { it.readText().take(20000) })
                a.runOnUiThread { if (!a.isFinishing && !a.isDestroyed) show(a, json) }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun show(a: Activity, json: JSONObject) {
        val installed = a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: ""
        val version = json.optString("version")
        val url = json.optString("url")
        if (version.isNotEmpty() && url.startsWith("https://") && isNewer(version, installed)) {
            AlertDialog.Builder(a)
                .setTitle("Update available ($version)")
                .setMessage(json.optString("message", "A new version of this app is ready."))
                .setPositiveButton("Update") { _, _ -> open(a, url) }
                .setNegativeButton("Later", null)
                .show()
            return
        }
        val note = json.optJSONObject("announcement") ?: return
        val id = note.optString("id")
        if (id.isEmpty() || prefs(a).getString("seen", "") == id) return
        val link = note.optString("link")
        val dialog = AlertDialog.Builder(a)
            .setTitle(note.optString("title"))
            .setMessage(note.optString("text"))
            .setNegativeButton("Close", null)
        if (link.startsWith("https://")) dialog.setPositiveButton("Open") { _, _ -> open(a, link) }
        dialog.show()
        prefs(a).edit().putString("seen", id).apply()
    }
}
