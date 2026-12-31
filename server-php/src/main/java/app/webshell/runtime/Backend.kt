package app.webshell.runtime

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File

/** Runs PHP's built-in web server on 127.0.0.1 from the binary shipped as a native library. */
class Backend(private val ctx: Context, private val cfg: AppConfig) {
    val available = true
    private var process: Process? = null

    fun start(ready: (url: String, cookie: String) -> Unit, failed: (String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            try {
                val site = ServerSupport.unpackSite(ctx)
                val data = ServerSupport.dataDir(ctx)
                val tmp = File(data, "tmp").apply { mkdirs() }
                val router = File(ctx.filesDir, "router.php")
                ctx.assets.open("router.php").use { input -> router.outputStream().use { input.copyTo(it) } }
                val docroot = if (File(site, "server/index.php").exists()) File(site, "server") else site
                if (!File(docroot, "index.php").exists()) error("No index.php found in the project")
                val php = File(ctx.applicationInfo.nativeLibraryDir, "libphp.so")
                val token = ServerSupport.token()
                val port = ServerSupport.port(ctx, cfg.port)
                val pb = ProcessBuilder(
                    php.absolutePath,
                    "-d", "session.save_path=${tmp.absolutePath}", "-d", "upload_tmp_dir=${tmp.absolutePath}",
                    "-d", "sys_temp_dir=${tmp.absolutePath}", "-d", "display_errors=1",
                    "-S", "${if (cfg.lan) "0.0.0.0" else "127.0.0.1"}:$port", "-t", docroot.absolutePath, router.absolutePath,
                )
                pb.directory(docroot)
                pb.redirectErrorStream(true)
                pb.environment()["APP_DATA_DIR"] = data.absolutePath
                pb.environment()["APP_TOKEN"] = token
                pb.environment()["APP_SETTINGS"] = ServerSupport.settings(ctx, cfg, port)
                pb.environment()["HOME"] = data.absolutePath
                pb.environment()["TMPDIR"] = tmp.absolutePath
                val p = pb.start()
                process = p
                Thread { p.inputStream.bufferedReader().forEachLine { Log.i(ServerSupport.TAG, "php: $it") } }.start()
                if (!ServerSupport.waitForPort(port, 20000)) {
                    val exit = try { p.exitValue().toString() } catch (_: IllegalThreadStateException) { "still running" }
                    Log.e(ServerSupport.TAG, "php exit=$exit binary=${php.length()} canExecute=${php.canExecute()}")
                    error("The PHP server did not start (exit $exit)")
                }
                val url = "http://127.0.0.1:$port/"
                Log.i(ServerSupport.TAG, "SERVER_READY $url")
                ServerSupport.selfTest(url, token)
                ServerSupport.runTests(cfg, site, url, token)
                main.post { ready(url, token) }
            } catch (e: Throwable) {
                Log.e(ServerSupport.TAG, "PHP backend failed", e)
                main.post { failed("Backend error: ${e.message}") }
            }
        }.start()
    }

    fun stop() {
        process?.destroy()
        process = null
    }
}
