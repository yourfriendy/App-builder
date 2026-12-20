package app.webshell.runtime

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.webkit.WebViewAssetLoader

/**
 * The generated web app. All behaviour is driven by assets/webapp_config.json (see AppConfig).
 */
@Suppress("DEPRECATION")
class MainActivity : Activity() {
    private lateinit var cfg: AppConfig
    private lateinit var webView: WebView
    private lateinit var refresh: SwipeRefreshLayout
    private lateinit var progress: ProgressBar
    private lateinit var offline: View
    private lateinit var root: FrameLayout

    private var baseHost: String? = null
    @Volatile private var currentHost: String? = null
    private var loadFailed = false

    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var pendingWebRequest: PermissionRequest? = null
    private var pendingWebResources: List<Pair<String, String?>> = emptyList()
    private var pendingGeo: Pair<String, GeolocationPermissions.Callback>? = null
    private var pendingDownload: (() -> Unit)? = null
    private var legacyStorageAsked = false

    private val assetLoader by lazy {
        WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
    }

    // ---- lifecycle ------------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = AppConfig.load(this)
        baseHost = Uri.parse(cfg.startUrl).host
        applyWindowOptions()
        buildUi()
        setupWebView()
        if (savedInstanceState != null) webView.restoreState(savedInstanceState)
        if (webView.url == null) webView.loadUrl(cfg.startUrl)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        root.removeAllViews()
        webView.destroy()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && cfg.fullscreen) enterImmersive()
    }

    override fun onBackPressed() {
        when {
            customView != null -> chrome.onHideCustomView()
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    // ---- window / UI ----------------------------------------------------------------------------

    private fun applyWindowOptions() {
        when (cfg.orientation) {
            "portrait" -> requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            "landscape" -> requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        if (cfg.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        parseColor(cfg.statusBarColor)?.let { c ->
            window.statusBarColor = c
            val light = Color.luminance(c) > 0.5f
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = light
        }
        if (cfg.fullscreen) {
            if (Build.VERSION.SDK_INT >= 28) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            enterImmersive()
        }
    }

    private fun enterImmersive() {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun parseColor(s: String): Int? = try {
        if (s.isBlank()) null else Color.parseColor(s.trim())
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        root = FrameLayout(this)
        webView = WebView(this)
        refresh = SwipeRefreshLayout(this).apply {
            addView(webView, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            isEnabled = cfg.pullToRefresh
            setOnRefreshListener { webView.reload() }
            setOnChildScrollUpCallback { _, _ -> webView.scrollY > 0 }
        }
        root.addView(refresh, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        root.addView(progress, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        offline = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            visibility = View.GONE
            isClickable = true
            addView(TextView(context).apply {
                text = "Can't load this page.\nCheck your connection and try again."
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
                setPadding(dp(24), dp(8), dp(24), dp(16))
            })
            addView(Button(context).apply {
                text = "Retry"
                setOnClickListener {
                    loadFailed = false
                    offline.visibility = View.GONE
                    if (webView.url != null) webView.reload() else webView.loadUrl(cfg.startUrl)
                }
            })
        }
        root.addView(offline, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
    }

    // ---- WebView --------------------------------------------------------------------------------

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val s = webView.settings
        s.javaScriptEnabled = cfg.javascript
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.allowFileAccess = false
        s.allowContentAccess = true
        s.javaScriptCanOpenWindowsAutomatically = true
        s.setSupportMultipleWindows(false)
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        if (cfg.zoom || cfg.desktopMode) {
            s.setSupportZoom(true)
            s.builtInZoomControls = true
            s.displayZoomControls = false
        } else {
            s.setSupportZoom(false)
        }
        s.userAgentString = userAgent(s.userAgentString)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        if (cfg.javascript) webView.addJavascriptInterface(Bridge(), "AndroidApp")
        webView.setDownloadListener { url, ua, cd, mime, _ -> if (cfg.downloads) handleDownload(url, ua, cd, mime) }
        webView.webViewClient = client
        webView.webChromeClient = chrome
    }

    private fun userAgent(default: String): String {
        if (cfg.userAgent.isNotBlank()) return cfg.userAgent
        var ua = default.replace("; wv", "")
        if (cfg.desktopMode) {
            ua = ua.replace(Regex("\\(Linux; Android [^)]*\\)"), "(X11; Linux x86_64)").replace(" Mobile", "")
        }
        return ua
    }

    private fun isInternal(host: String?): Boolean {
        if (host == null) return true
        val h = host.lowercase()
        if (h == AppConfig.ASSET_HOST) return true
        val bases = listOfNotNull(baseHost) + cfg.extraHosts
        if (bases.isEmpty()) return true
        return bases.any { b ->
            val bb = b.trim().lowercase().removePrefix("*.").removePrefix("www.")
            bb.isNotEmpty() && (h == bb || h == "www.$bb" || h.endsWith(".$bb"))
        }
    }

    private val client = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
            request?.url?.let { handleUrl(it) } ?: false

        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
            if (cfg.mode == "local" && request != null) assetLoader.shouldInterceptRequest(request.url) else null

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            loadFailed = false
            currentHost = url?.let { Uri.parse(it).host }
            if (cfg.javascript) view?.evaluateJavascript(Scripts.polyfill(cfg.notifications), null)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            refresh.isRefreshing = false
            progress.visibility = View.GONE
            offline.visibility = if (loadFailed) View.VISIBLE else View.GONE
            if (loadFailed || view == null || !cfg.javascript) return
            view.evaluateJavascript(Scripts.polyfill(cfg.notifications), null)
            if (cfg.injectCss.isNotBlank()) view.evaluateJavascript(Scripts.injectCss(cfg.injectCss), null)
            if (cfg.injectJs.isNotBlank()) view.evaluateJavascript(Scripts.injectJs(cfg.injectJs), null)
            CookieManager.getInstance().flush()
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
            if (request?.isForMainFrame == true) {
                loadFailed = true
                offline.visibility = View.VISIBLE
            }
        }
    }

    private fun handleUrl(uri: Uri): Boolean {
        when (uri.scheme?.lowercase()) {
            null, "about", "data", "blob", "javascript", "file" -> return false
            "http", "https" -> {
                if (!cfg.openExternalInBrowser || isInternal(uri.host)) return false
                openExternally(Intent(Intent.ACTION_VIEW, uri))
                return true
            }
            "intent" -> {
                try {
                    val i = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                        addCategory(Intent.CATEGORY_BROWSABLE)
                        component = null
                        selector = null
                    }
                    startActivity(i)
                } catch (e: Exception) {
                    try {
                        Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
                            ?.let { webView.loadUrl(it) }
                    } catch (_: Exception) {
                    }
                }
                return true
            }
            else -> {
                openExternally(Intent(Intent.ACTION_VIEW, uri))
                return true
            }
        }
    }

    private fun openExternally(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app found to open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private val chrome = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progress.progress = newProgress
            progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
        }

        override fun onShowFileChooser(
            webView: WebView?, filePathCallback: ValueCallback<Array<Uri>>?, fileChooserParams: FileChooserParams?,
        ): Boolean {
            fileCallback?.onReceiveValue(null)
            fileCallback = filePathCallback
            return try {
                startActivityForResult(fileChooserParams!!.createIntent(), REQ_FILE)
                true
            } catch (e: Exception) {
                fileCallback = null
                filePathCallback?.onReceiveValue(null)
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            if (request == null) return
            runOnUiThread { handleWebPermission(request) }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            if (origin == null || callback == null) return
            if (!cfg.location) { callback.invoke(origin, false, false); return }
            if (granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                callback.invoke(origin, true, false)
            } else {
                pendingGeo = origin to callback
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_GEO)
            }
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null) return
            if (customView != null) { callback?.onCustomViewHidden(); return }
            customView = view
            customViewCallback = callback
            root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            refresh.visibility = View.GONE
            enterImmersive()
        }

        override fun onHideCustomView() {
            val v = customView ?: return
            root.removeView(v)
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            refresh.visibility = View.VISIBLE
            if (!cfg.fullscreen) WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ---- runtime permissions requested by web pages ----------------------------------------------

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun handleWebPermission(request: PermissionRequest) {
        val mapped = ArrayList<Pair<String, String?>>() // web resource -> android permission (null = no permission needed)
        for (r in request.resources) when (r) {
            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> if (cfg.camera) mapped.add(r to Manifest.permission.CAMERA)
            PermissionRequest.RESOURCE_AUDIO_CAPTURE -> if (cfg.microphone) mapped.add(r to Manifest.permission.RECORD_AUDIO)
            PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> mapped.add(r to null)
        }
        if (mapped.isEmpty() || !isInternal(request.origin?.host)) { request.deny(); return }
        val missing = mapped.mapNotNull { it.second }.filter { !granted(it) }.distinct()
        if (missing.isEmpty()) {
            request.grant(mapped.map { it.first }.toTypedArray())
        } else {
            pendingWebRequest?.deny()
            pendingWebRequest = request
            pendingWebResources = mapped
            requestPermissions(missing.toTypedArray(), REQ_WEB)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_WEB -> {
                val req = pendingWebRequest ?: return
                pendingWebRequest = null
                val ok = pendingWebResources.filter { it.second == null || granted(it.second!!) }.map { it.first }
                if (ok.isEmpty()) req.deny() else req.grant(ok.toTypedArray())
            }
            REQ_GEO -> {
                val (origin, cb) = pendingGeo ?: return
                pendingGeo = null
                cb.invoke(origin, grantResults.any { it == PackageManager.PERMISSION_GRANTED }, false)
            }
            REQ_NOTIF -> {
                val ok = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
                webView.evaluateJavascript("window.__webapkNotifResult && window.__webapkNotifResult('${if (ok) "granted" else "denied"}');", null)
            }
            REQ_STORAGE -> {
                legacyStorageAsked = true
                pendingDownload?.invoke()
                pendingDownload = null
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_FILE) {
            fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCallback = null
        }
    }

    // ---- downloads ------------------------------------------------------------------------------

    private fun handleDownload(url: String, userAgent: String?, contentDisposition: String?, mime: String?) {
        when {
            url.startsWith("blob:") -> {
                val name = android.webkit.URLUtil.guessFileName(url, contentDisposition, mime)
                webView.evaluateJavascript(Scripts.blobDownload(url, name, mime ?: "application/octet-stream"), null)
            }
            url.startsWith("data:") -> {
                val decoded = Downloads.decodeDataUrl(url)
                if (decoded == null) toast("Download failed") else saveBlob(decoded.first, decoded.second, android.webkit.URLUtil.guessFileName(url, contentDisposition, decoded.second))
            }
            else -> startDownload(url, userAgent, contentDisposition, mime)
        }
    }

    private fun startDownload(url: String, userAgent: String?, cd: String?, mime: String?) {
        if (Build.VERSION.SDK_INT <= 28 && !legacyStorageAsked && !granted(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            pendingDownload = { startDownload(url, userAgent, cd, mime) }
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        val publicDir = Build.VERSION.SDK_INT > 28 || granted(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        try {
            val name = Downloads.enqueue(this, url, userAgent, cd, mime, CookieManager.getInstance().getCookie(url), webView.url, publicDir)
            toast("Downloading $name")
        } catch (e: Exception) {
            toast("Download failed")
        }
    }

    private fun saveBlob(bytes: ByteArray, mime: String, name: String) {
        Thread {
            val saved = Downloads.saveBytes(this, bytes, mime, name)
            runOnUiThread { toast(if (saved != null) "Saved to Downloads: $saved" else "Download failed") }
        }.start()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ---- JavaScript bridge ----------------------------------------------------------------------

    /** Only pages of the app's own site may use the bridge (checked against the last top-level URL). */
    private fun trusted() = isInternal(currentHost)

    inner class Bridge {
        @JavascriptInterface
        fun notify(title: String?, body: String?, tag: String?) {
            if (!cfg.notifications || !trusted()) return
            Notifier.show(this@MainActivity, (title ?: "").take(200), (body ?: "").take(2000), (tag ?: "").take(100))
        }

        @JavascriptInterface
        fun hasNotificationPermission(): Boolean = Notifier.canPost(this@MainActivity)

        @JavascriptInterface
        fun requestNotificationPermission() {
            if (!cfg.notifications || !trusted()) return
            runOnUiThread {
                if (Notifier.canPost(this@MainActivity)) {
                    webView.evaluateJavascript("window.__webapkNotifResult && window.__webapkNotifResult('granted');", null)
                } else if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
                }
            }
        }

        @JavascriptInterface
        fun saveBase64(data: String?, mime: String?, name: String?) {
            if (!cfg.downloads || !trusted() || data == null) return
            val bytes = try { android.util.Base64.decode(data, android.util.Base64.DEFAULT) } catch (_: Exception) { return }
            saveBlob(bytes, mime ?: "application/octet-stream", name ?: "download")
        }

        @JavascriptInterface
        fun vibrate(ms: Long) {
            if (!cfg.vibrate || !trusted()) return
            val v = getSystemService(Vibrator::class.java) ?: return
            val d = ms.coerceIn(1, 2000)
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(d, VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(d)
        }

        @JavascriptInterface
        fun toast(msg: String?) {
            if (trusted() && msg != null) runOnUiThread { this@MainActivity.toast(msg.take(200)) }
        }
    }

    private companion object {
        const val REQ_FILE = 1001
        const val REQ_WEB = 1002
        const val REQ_GEO = 1003
        const val REQ_NOTIF = 1004
        const val REQ_STORAGE = 1005
    }
}
