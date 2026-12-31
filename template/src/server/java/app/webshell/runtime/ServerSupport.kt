package app.webshell.runtime

import android.content.Context
import android.util.Log
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.security.SecureRandom

/** Shared by the backend add-ons: unpacks the project, picks a port and checks that the server answers. */
object ServerSupport {
    const val TAG = "WebAppServer"
    const val COOKIE = "__app"

    /** Copies assets/www to private storage, again after every app update. User data lives elsewhere and is kept. */
    fun unpackSite(ctx: Context): File {
        val site = File(ctx.filesDir, "site")
        val stamp = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        val marker = File(ctx.filesDir, "site.stamp")
        if (site.isDirectory && marker.exists() && marker.readText() == stamp) return site
        site.deleteRecursively()
        copy(ctx, "www", site)
        marker.writeText(stamp)
        return site
    }

    private fun copy(ctx: Context, path: String, target: File) {
        val children = ctx.assets.list(path) ?: emptyArray()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            try {
                ctx.assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
            } catch (_: java.io.FileNotFoundException) {
                target.mkdirs()
            }
        } else {
            target.mkdirs()
            for (c in children) copy(ctx, "$path/$c", File(target, c))
        }
    }

    fun dataDir(ctx: Context): File = File(ctx.filesDir, "appdata").apply { mkdirs() }

    /**
     * The chosen port if it is free. In automatic mode the first pick is remembered, so the address (and with it
     * the page's localStorage and cookies) stays the same between launches.
     */
    fun port(ctx: Context, wanted: Int): Int {
        val prefs = ctx.getSharedPreferences("server", Context.MODE_PRIVATE)
        for (candidate in listOf(wanted, prefs.getInt("port", 0))) {
            if (candidate > 0 && isFree(candidate)) return candidate
        }
        val picked = ServerSocket(0).use { it.localPort }
        prefs.edit().putInt("port", picked).apply()
        return picked
    }

    private fun isFree(port: Int) = try { ServerSocket(port).use { true } } catch (_: Exception) { false }

    /** Settings handed to the Python / PHP side. */
    fun settings(ctx: Context, cfg: AppConfig, port: Int): String {
        val admin = File(ctx.filesDir, "admin.html")
        ctx.assets.open("admin.html").use { input -> admin.outputStream().use { input.copyTo(it) } }
        return org.json.JSONObject()
            .put("port", port).put("lan", cfg.lan).put("adminHash", cfg.adminHash)
            .put("adminConsole", cfg.adminConsole).put("envVars", cfg.envVars).put("adminPage", admin.absolutePath)
            .toString()
    }

    /** Runs server/tests.json and logs "TESTS passed/total". Only for builds with RUN_TESTS_ON_START=1 (tests change data). */
    fun runTests(cfg: AppConfig, site: File, base: String, token: String) {
        if (cfg.envVars.lines().none { it.trim() == "RUN_TESTS_ON_START=1" }) return
        val file = listOf("server/tests.json", "tests.json").map { File(site, it) }.firstOrNull { it.isFile } ?: return
        try {
            val tests = org.json.JSONArray(file.readText())
            var passed = 0
            for (i in 0 until tests.length()) {
                val t = tests.getJSONObject(i)
                val c = URL(base + t.optString("path", "/").trimStart('/')).openConnection() as HttpURLConnection
                c.setRequestProperty("Cookie", "$COOKIE=$token")
                c.requestMethod = t.optString("method", "GET")
                if (t.has("body")) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    c.outputStream.use { it.write(t.getString("body").toByteArray()) }
                }
                val code = c.responseCode
                val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                val ok = code == t.optInt("status", 200) && body.contains(t.optString("contains", ""))
                if (ok) passed++
                Log.i(TAG, "TEST ${if (ok) "PASS" else "FAIL"} ${t.optString("name")} ($code)")
            }
            Log.i(TAG, "TESTS $passed/${tests.length()}")
        } catch (e: Exception) {
            Log.e(TAG, "TESTS crashed: $e")
        }
    }

    /** Random secret sent as a cookie by the WebView, so other apps on the phone cannot call the server. */
    fun token(): String = ByteArray(24).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    fun waitForPort(port: Int, millis: Long): Boolean {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            try {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 300) }
                return true
            } catch (_: Exception) {
                Thread.sleep(150)
            }
        }
        return false
    }

    /** One request to the start page; the result goes to logcat (also used by the automated test). */
    fun selfTest(url: String, token: String) {
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.setRequestProperty("Cookie", "$COOKIE=$token")
            c.connectTimeout = 5000
            c.readTimeout = 15000
            val code = c.responseCode
            val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            Log.i(TAG, "SELFTEST $code ${body.replace('\n', ' ').take(160)}")
        } catch (e: Exception) {
            Log.e(TAG, "SELFTEST failed: $e")
        }
    }
}
