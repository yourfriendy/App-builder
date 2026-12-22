package app.webshell.runtime

import android.content.Context
import android.webkit.MimeTypeMap
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Serves the bundled web project (assets/www) at the ROOT of https://appassets.androidplatform.net/, so
 * root-absolute URLs such as /assets/app.js from Vite, React, Vue or Angular builds just work.
 * Unknown paths without a file extension fall back to index.html (single-page app routing).
 */
class SitePathHandler(private val ctx: Context) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        var p = path.trimStart('/').substringBefore('?').substringBefore('#')
        if (p.split('/').any { it == ".." }) return notFound()
        if (p.isEmpty() || p.endsWith("/")) p += "index.html"

        var stream = open(p)
        if (stream == null) stream = open("$p/index.html")?.also { p = "$p/index.html" }
        if (stream == null && !p.substringAfterLast('/').contains('.')) stream = open("index.html")?.also { p = "index.html" }
        if (stream == null) return notFound()

        val mime = mimeOf(p)
        val text = mime.startsWith("text/") || mime == "application/javascript" || mime == "application/json" || mime.endsWith("+xml")
        return WebResourceResponse(mime, if (text) "utf-8" else null, 200, "OK", mapOf("Cache-Control" to "no-cache"), stream)
    }

    private fun open(p: String): InputStream? = try {
        ctx.assets.open("www/$p")
    } catch (_: IOException) {
        null
    }

    private fun notFound() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream("Not found".toByteArray()))

    companion object {
        private val OVERRIDES = mapOf(
            "html" to "text/html", "htm" to "text/html", "js" to "application/javascript", "mjs" to "application/javascript",
            "css" to "text/css", "json" to "application/json", "map" to "application/json", "wasm" to "application/wasm",
            "svg" to "image/svg+xml", "webmanifest" to "application/manifest+json", "woff" to "font/woff", "woff2" to "font/woff2",
            "ttf" to "font/ttf", "otf" to "font/otf", "ico" to "image/x-icon", "txt" to "text/plain", "xml" to "application/xml",
            "webp" to "image/webp", "avif" to "image/avif", "mp4" to "video/mp4", "webm" to "video/webm", "mp3" to "audio/mpeg",
        )

        fun mimeOf(path: String): String {
            val ext = path.substringAfterLast('.', "").lowercase()
            return OVERRIDES[ext] ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }
}
