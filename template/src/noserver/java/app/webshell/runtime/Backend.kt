package app.webshell.runtime

import android.content.Context

/** Templates without a backend. The server add-ons replace this class. */
@Suppress("UNUSED_PARAMETER")
class Backend(ctx: Context, cfg: AppConfig) {
    val available = false
    fun start(ready: (url: String, cookie: String) -> Unit, failed: (String) -> Unit) = failed("This app was built without a backend add-on")
    fun stop() {}
}
