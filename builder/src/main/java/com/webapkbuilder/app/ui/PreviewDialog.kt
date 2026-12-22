package com.webapkbuilder.app.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.WebViewAssetLoader
import java.io.File

/** Same behaviour as the generated app: the project is served at the site root, unknown routes fall back to index.html. */
private class ProjectPathHandler(private val dir: File) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        var p = path.trimStart('/').substringBefore('?').substringBefore('#')
        if (p.split('/').any { it == ".." }) return null
        if (p.isEmpty() || p.endsWith("/")) p += "index.html"
        var f = File(dir, p)
        if (f.isDirectory) f = File(f, "index.html")
        if (!f.isFile && !p.substringAfterLast('/').contains('.')) f = File(dir, "index.html")
        if (!f.isFile) return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), "Not found".byteInputStream())
        val mime = when (val ext = f.extension.lowercase()) {
            "html", "htm" -> "text/html"
            "js", "mjs" -> "application/javascript"
            "css" -> "text/css"
            "json" -> "application/json"
            "svg" -> "image/svg+xml"
            "wasm" -> "application/wasm"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
        return WebResourceResponse(mime, "utf-8", f.inputStream())
    }
}

private class LogLine(val text: String, val error: Boolean)

/** Full-screen live preview with screen-size switch, reload and a JavaScript console. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewDialog(dir: File, start: String, onClose: () -> Unit, onFixWithAi: (String) -> Unit) {
    var width by remember { mutableIntStateOf(0) } // 0 = phone, otherwise the viewport width to emulate
    var reload by remember { mutableIntStateOf(0) }
    var console by remember { mutableStateOf(false) }
    val logs = remember { mutableStateListOf<LogLine>() }
    val errors = logs.count { it.error }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Ico.Close, "Close preview") }
                    Text("Preview", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { logs.clear(); reload++ }) { Icon(Ico.Reload, "Reload") }
                }
                PillChoice(listOf(0 to "Phone", 820 to "Tablet", 1280 to "Desktop"), width, { logs.clear(); width = it }, Modifier.padding(horizontal = 12.dp))
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                    key(width, reload) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val loader = WebViewAssetLoader.Builder().addPathHandler("/", ProjectPathHandler(dir)).build()
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                                            request?.let { loader.shouldInterceptRequest(it.url) }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            if (width > 0) view?.evaluateJavascript(
                                                "(function(){var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';document.head.appendChild(m);}m.setAttribute('content','width=$width');})();",
                                                null,
                                            )
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                                            if (message != null) {
                                                val file = message.sourceId().substringAfterLast('/')
                                                if (logs.size > 200) logs.removeAt(0)
                                                logs.add(LogLine("${message.message()}  ($file:${message.lineNumber()})", message.messageLevel() == ConsoleMessage.MessageLevel.ERROR))
                                            }
                                            return true
                                        }
                                    }
                                    loadUrl("https://appassets.androidplatform.net/$start")
                                }
                            },
                            onRelease = { it.destroy() },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).clickable { console = !console }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Console (${logs.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (errors > 0) Text("$errors error(s)  ", color = Brand.Coral, style = MaterialTheme.typography.labelLarge)
                    Icon(if (console) Ico.ChevronDown else Ico.ChevronUp, null, Modifier.size(20.dp))
                }
                if (console) {
                    Column(Modifier.fillMaxWidth().background(Brand.Code)) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (logs.isEmpty()) items(listOf("Nothing logged yet.")) { Text(it, color = Brand.Mint, fontSize = 12.sp) }
                            items(logs.toList()) { Text(it.text, color = if (it.error) Brand.Coral else Brand.Mint, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
                        }
                        if (errors > 0) TextButton(onClick = { onFixWithAi(logs.filter { it.error }.takeLast(8).joinToString("\n") { it.text }) }) { Text("Fix with AI", color = Brand.Teal) }
                    }
                }
            }
        }
    }
}
