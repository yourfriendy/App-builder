package app.webshell.runtime

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.SystemClock
import android.print.PrintAttributes
import android.print.PrintManager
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
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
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
    private var treeCallback: ((Uri?) -> Unit)? = null
    @Volatile private var pendingBlob: Pair<String, DownloadTarget>? = null
    private val dlPrefs by lazy { DlPrefs(this) }
    private var nextDownloadId = 100
    private lateinit var splash: View
    private var splashHidden = false
    private lateinit var shell: Shell
    private lateinit var backend: Backend
    /** where the pages come from; a local server replaces it when the app has a backend */
    private var home = ""
    private val database by lazy { Database(this) }
    private lateinit var ads: Ads
    private lateinit var column: LinearLayout
    private lateinit var bannerBox: FrameLayout
    private var lockView: View? = null
    private var backgroundAt = 0L
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val assetLoader by lazy {
        WebViewAssetLoader.Builder().addPathHandler("/", SitePathHandler(this)).build()
    }

    // ---- lifecycle ------------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = AppConfig.load(this)
        home = cfg.startUrl
        baseHost = Uri.parse(home).host
        backend = Backend(this, cfg)
        applyWindowOptions()
        shell = Shell(this, cfg)
        buildUi()
        setupWebView()
        ads = Ads(this, cfg)
        ads.start(bannerBox, webView)
        if (savedInstanceState != null) webView.restoreState(savedInstanceState)
        val link = deepLink(intent)
        if (cfg.mode == "server") startBackend()
        else if (link != null) webView.loadUrl(link) else if (webView.url == null) webView.loadUrl(home)
        if (cfg.appLock) lock()
        if (savedInstanceState == null) {
            if (cfg.ratePrompt) Engage.maybeAskForRating(this)
            if (cfg.updateUrl.startsWith("https://")) Engage.check(this, cfg.updateUrl)
        }
    }

    private fun startBackend() {
        backend.start({ url, token ->
            home = url
            baseHost = "127.0.0.1"
            currentHost = "127.0.0.1"
            CookieManager.getInstance().setCookie(url, "${ServerCookie.NAME}=$token; Path=/")
            webView.loadUrl(url + cfg.startPath.trimStart('/'))
            if (cfg.serverButton) addServerButton(url)
        }, { message ->
            hideSplash()
            loadFailed = true
            (offline as LinearLayout).let { (it.getChildAt(0) as TextView).text = message }
            offline.visibility = View.VISIBLE
        })
    }

    /** Small button that shows the server's addresses and opens the admin console. */
    private fun addServerButton(url: String) {
        val button = TextView(this).apply {
            text = "\u2630"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x88000000.toInt()) }
            contentDescription = "Server"
            setOnClickListener { showServer(url) }
        }
        root.addView(button, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(8), dp(8), 0) })
    }

    private fun wifiAddress(): String? = try {
        java.net.NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }.firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }?.hostAddress
    } catch (_: Exception) {
        null
    }

    private fun showServer(url: String) {
        val port = Uri.parse(url).port
        val lan = if (cfg.lan) wifiAddress()?.let { "http://$it:$port/" } else null
        val actions = ArrayList<Pair<String, () -> Unit>>()
        actions.add("Home" to { webView.loadUrl(url) })
        if (cfg.adminConsole) actions.add("Admin console (status, SQL, tests, logs)" to { webView.loadUrl(url + "__admin") })
        actions.add("Copy local address  $url" to { copy(url) })
        if (lan != null) actions.add("Copy Wi-Fi address  $lan" to { copy(lan) })
        AlertDialog.Builder(this)
            .setTitle("Server on port $port")
            .setItems(actions.map { it.first }.toTypedArray()) { _, i -> actions[i].second() }
            .show()
    }

    private fun copy(text: String) {
        getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("address", text))
        toast("Copied")
    }

    private fun deepLink(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        val web = uri.scheme == "http" || uri.scheme == "https"
        return if (web && isInternal(uri.host)) uri.toString() else null
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        deepLink(intent)?.let { webView.loadUrl(it) }
    }

    // ---- app lock (phone screen lock / fingerprint) ----------------------------------------------

    private fun lock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isDeviceSecure || lockView != null) return
        val cover = View(this).apply { setBackgroundColor(0xFF101217.toInt()); isClickable = true }
        lockView = cover
        root.addView(cover, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val ask = keyguard.createConfirmDeviceCredentialIntent(applicationInfo.loadLabel(packageManager), "Unlock to continue")
        if (ask != null) startActivityForResult(ask, REQ_LOCK)
    }

    override fun onStart() {
        super.onStart()
        if (cfg.appLock && backgroundAt > 0 && SystemClock.elapsedRealtime() - backgroundAt > 30_000) lock()
        // reload by itself when the connection comes back
        val cm = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread { if (loadFailed) retry() }
            }
        }
        try {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (_: Exception) {
        }
    }

    override fun onStop() {
        backgroundAt = SystemClock.elapsedRealtime()
        networkCallback?.let { try { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) } catch (_: Exception) { } }
        networkCallback = null
        super.onStop()
    }

    private fun retry() {
        loadFailed = false
        offline.visibility = View.GONE
        if (webView.url != null) webView.reload() else webView.loadUrl(home)
    }

    private fun sharePage(title: String?, text: String?, url: String?) {
        val body = listOfNotNull(text?.takeIf { it.isNotBlank() }, url?.takeIf { it.startsWith("http") && !it.contains(AppConfig.ASSET_HOST) }).joinToString("\n")
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body.ifEmpty { title ?: cfg.name }).putExtra(Intent.EXTRA_SUBJECT, title)
        openExternally(Intent.createChooser(send, "Share"))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
        ads.resume()
    }

    override fun onPause() {
        ads.pause()
        webView.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        ads.destroy()
        backend.stop()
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
            cfg.confirmExit -> AlertDialog.Builder(this).setMessage("Close the app?")
                .setPositiveButton("Close") { _, _ -> finish() }.setNegativeButton("Stay", null).show().let { }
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
        if (cfg.secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        parseColor(cfg.navigationBarColor)?.let { c ->
            window.navigationBarColor = c
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = Color.luminance(c) > 0.5f
        }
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
        val page = FrameLayout(this)
        page.addView(refresh, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        page.addView(progress, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        offline = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            visibility = View.GONE
            isClickable = true
            addView(TextView(context).apply {
                text = cfg.offlineMessage.ifBlank { "Can't load this page.\nCheck your connection and try again." }
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
                setPadding(dp(24), dp(8), dp(24), dp(16))
            })
            addView(Button(context).apply {
                text = "Retry"
                setOnClickListener { retry() }
            })
        }
        page.addView(offline, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        shell.fab { url -> if (cfg.fabType == "link") { if (!handleUrl(Uri.parse(url))) webView.loadUrl(url) } else openExternally(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            ?.let { page.addView(it) }

        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val full = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        bannerBox = FrameLayout(this)
        if (cfg.toolbar) {
            column.addView(shell.toolbar(
                { if (webView.canGoBack()) webView.goBack() },
                { retry() },
                { sharePage(webView.title, null, webView.url) },
            ), LinearLayout.LayoutParams(full, wrap))
        }
        if (cfg.bannerTop) column.addView(bannerBox, LinearLayout.LayoutParams(full, wrap))
        column.addView(page, LinearLayout.LayoutParams(full, 0, 1f))
        if (cfg.tabs.isNotEmpty()) column.addView(shell.tabBar { webView.loadUrl(it) }, LinearLayout.LayoutParams(full, wrap))
        if (!cfg.bannerTop) column.addView(bannerBox, LinearLayout.LayoutParams(full, wrap))
        root.addView(column, FrameLayout.LayoutParams(full, full))
        splash = buildSplash()
        if (cfg.splash) {
            root.addView(splash, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            root.postDelayed({ hideSplash() }, 10000)
        } else splashHidden = true
        setContentView(root)
    }

    private fun buildSplash(): View {
        val bg = parseColor(cfg.splashColor) ?: Color.WHITE
        val fg = if (Color.luminance(bg) > 0.5f) 0xFF222222.toInt() else Color.WHITE
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            isClickable = true
            addView(ImageView(context).apply {
                setImageDrawable(packageManager.getApplicationIcon(applicationInfo))
                layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
            })
            addView(TextView(context).apply {
                text = applicationInfo.loadLabel(packageManager)
                textSize = 20f
                gravity = Gravity.CENTER
                setTextColor(fg)
                setPadding(dp(24), dp(16), dp(24), 0)
            })
        }
    }

    private fun hideSplash() {
        if (splashHidden) return
        splashHidden = true
        splash.animate().alpha(0f).setDuration(250).withEndAction { root.removeView(splash) }.start()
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
        s.textZoom = cfg.textZoom.coerceIn(50, 200)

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
            if (cfg.javascript) {
                view?.evaluateJavascript(Scripts.polyfill(cfg.notifications), null)
                if (cfg.sqlite) view?.evaluateJavascript(Scripts.DATABASE, null)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            refresh.isRefreshing = false
            progress.visibility = View.GONE
            hideSplash()
            offline.visibility = if (loadFailed) View.VISIBLE else View.GONE
            if (loadFailed || view == null || !cfg.javascript) return
            view.evaluateJavascript(Scripts.polyfill(cfg.notifications), null)
            val css = listOf(Scripts.hide(cfg.hideSelectors), cfg.injectCss).filter { it.isNotBlank() }.joinToString("\n")
            if (css.isNotBlank()) view.evaluateJavascript(Scripts.injectCss(css), null)
            shell.onPage(view.title, view.canGoBack())
            if (cfg.injectJs.isNotBlank()) view.evaluateJavascript(Scripts.injectJs(cfg.injectJs), null)
            CookieManager.getInstance().flush()
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            shell.onUrl(url)
            shell.onPage(view?.title, view?.canGoBack() == true)
            if (!isReload) ads.onNavigation()
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
            if (request?.isForMainFrame == true) {
                loadFailed = true
                offline.visibility = View.VISIBLE
                hideSplash()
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
            if (newProgress >= 90) hideSplash()
            progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            shell.onPage(title, view?.canGoBack() == true)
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
            column.visibility = View.GONE
            enterImmersive()
        }

        override fun onHideCustomView() {
            val v = customView ?: return
            root.removeView(v)
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            column.visibility = View.VISIBLE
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
        if (requestCode == REQ_LOCK) {
            if (resultCode == RESULT_OK) {
                lockView?.let { root.removeView(it) }
                lockView = null
                backgroundAt = 0
            } else finish()
            return
        }
        if (requestCode == REQ_TREE) {
            val cb = treeCallback
            treeCallback = null
            val uri = if (resultCode == RESULT_OK) data?.data else null
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                } catch (_: Exception) {
                }
            }
            cb?.invoke(uri)
            return
        }
        if (requestCode == REQ_FILE) {
            fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCallback = null
        }
    }

    // ---- downloads ------------------------------------------------------------------------------

    private fun handleDownload(url: String, userAgent: String?, contentDisposition: String?, mime: String?) {
        val suggested = URLUtil.guessFileName(url, contentDisposition, mime)
        chooseTarget(suggested) { name, target -> performDownload(url, userAgent, mime, name, target) }
    }

    /** Shows the "Save file" popup (name + folder) or reuses the remembered choice. */
    private fun chooseTarget(suggested: String, go: (String, DownloadTarget) -> Unit) {
        if (cfg.askDownloadLocation && dlPrefs.ask) {
            DownloadDialog.show(this, suggested, dlPrefs, { cb ->
                treeCallback = cb
                startActivityForResult(
                    Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                    ),
                    REQ_TREE,
                )
            }, go)
        } else {
            go(suggested, dlPrefs.target())
        }
    }

    private fun performDownload(url: String, userAgent: String?, mime: String?, name: String, target: DownloadTarget) {
        if (Build.VERSION.SDK_INT <= 28 && target.dest != Dest.TREE && !legacyStorageAsked && !granted(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            pendingDownload = { performDownload(url, userAgent, mime, name, target) }
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        when {
            url.startsWith("blob:") -> {
                pendingBlob = name to target
                webView.evaluateJavascript(Scripts.blobDownload(url, name, mime ?: "application/octet-stream"), null)
            }
            url.startsWith("data:") -> {
                val decoded = Downloads.decodeDataUrl(url)
                if (decoded == null) toast("Download failed") else saveBytes(decoded.first, decoded.second, name, target)
            }
            else -> fetch(url, userAgent, mime, name, target)
        }
    }

    private fun fetch(url: String, userAgent: String?, mime: String?, name: String, target: DownloadTarget) {
        val cookies = CookieManager.getInstance().getCookie(url)
        val referer = webView.url
        val id = nextDownloadId++
        toast("Downloading $name")
        Thread {
            var last = 0L
            try {
                val saved = Downloads.fetch(this, url, userAgent, cookies, referer, name, mime, target) { done, total ->
                    val now = System.currentTimeMillis()
                    if (now - last > 400) { last = now; Notifier.progress(this, id, name, done, total) }
                }
                Notifier.done(this, id, saved.displayName, saved.uri, saved.mime)
                runOnUiThread { toast("Saved: ${saved.displayName}") }
            } catch (e: Exception) {
                Notifier.cancel(this, id)
                runOnUiThread { toast("Download failed: ${e.message}") }
            }
        }.start()
    }

    private fun saveBytes(bytes: ByteArray, mime: String, name: String, target: DownloadTarget) {
        val id = nextDownloadId++
        Thread {
            try {
                val saved = Downloads.saveBytes(this, bytes, mime, name, target)
                Notifier.done(this, id, saved.displayName, saved.uri, saved.mime)
                runOnUiThread { toast("Saved: ${saved.displayName}") }
            } catch (e: Exception) {
                runOnUiThread { toast("Download failed: ${e.message}") }
            }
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
            val pending = pendingBlob
            pendingBlob = null
            saveBytes(bytes, mime ?: "application/octet-stream", pending?.first ?: name ?: "download", pending?.second ?: dlPrefs.target())
        }

        @JavascriptInterface
        fun vibrate(ms: Long) {
            if (!cfg.vibrate || !trusted()) return
            val v = getSystemService(Vibrator::class.java) ?: return
            val d = ms.coerceIn(1, 2000)
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(d, VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(d)
        }

        @JavascriptInterface
        fun sql(statement: String?, params: String?): String =
            if (cfg.sqlite && trusted() && statement != null) database.run(statement, params ?: "[]") else Database.error("The database is not enabled for this page")

        @JavascriptInterface
        fun share(title: String?, text: String?, url: String?) {
            if (trusted()) runOnUiThread { sharePage(title, text, url) }
        }

        @JavascriptInterface
        fun print() {
            if (!trusted()) return
            runOnUiThread {
                val job = cfg.name.ifBlank { "Page" }
                getSystemService(PrintManager::class.java).print(job, webView.createPrintDocumentAdapter(job), PrintAttributes.Builder().build())
            }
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
        const val REQ_TREE = 1006
        const val REQ_LOCK = 1007
    }
}
