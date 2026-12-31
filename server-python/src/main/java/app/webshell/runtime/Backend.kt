package app.webshell.runtime

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform

/** Runs the project's Python web app (Flask or any WSGI app) on 127.0.0.1. */
class Backend(private val ctx: Context, private val cfg: AppConfig) {
    val available = true

    fun start(ready: (url: String, cookie: String) -> Unit, failed: (String) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            try {
                val site = ServerSupport.unpackSite(ctx)
                if (!Python.isStarted()) Python.start(AndroidPlatform(ctx.applicationContext))
                val token = ServerSupport.token()
                val port = ServerSupport.port(ctx, cfg.port)
                Python.getInstance().getModule("bootstrap")
                    .callAttr("start", site.absolutePath, ServerSupport.dataDir(ctx).absolutePath, port, token, ServerSupport.settings(ctx, cfg, port))
                if (!ServerSupport.waitForPort(port, 20000)) error("The Python server did not start")
                val url = "http://127.0.0.1:$port/"
                Log.i(ServerSupport.TAG, "SERVER_READY $url")
                ServerSupport.selfTest(url, token)
                ServerSupport.runTests(cfg, site, url, token)
                main.post { ready(url, token) }
            } catch (e: Throwable) {
                Log.e(ServerSupport.TAG, "Python backend failed", e)
                main.post { failed("Backend error: ${e.message}") }
            }
        }.start()
    }

    fun stop() {}
}
