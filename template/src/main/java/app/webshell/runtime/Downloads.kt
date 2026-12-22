package app.webshell.runtime

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.webkit.MimeTypeMap
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class Saved(val displayName: String, val uri: Uri?, val mime: String)

object Downloads {
    fun decodeDataUrl(url: String): Pair<ByteArray, String>? {
        val comma = url.indexOf(',')
        if (!url.startsWith("data:") || comma < 0) return null
        val meta = url.substring(5, comma)
        val payload = url.substring(comma + 1)
        val mime = meta.substringBefore(';').ifEmpty { "application/octet-stream" }
        val bytes = if (meta.endsWith(";base64")) Base64.decode(payload, Base64.DEFAULT) else Uri.decode(payload).toByteArray()
        return bytes to mime
    }

    fun mimeFor(name: String, hint: String?): String {
        if (!hint.isNullOrEmpty() && hint != "application/octet-stream") return hint
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: hint ?: "application/octet-stream"
    }

    fun saveBytes(ctx: Context, bytes: ByteArray, mime: String, name: String, target: DownloadTarget): Saved {
        val m = mimeFor(name, mime)
        val sink = FileSaver.open(ctx, name, m, target)
        try {
            sink.out.write(bytes)
            sink.finish()
        } catch (e: Exception) {
            sink.abort()
            throw e
        }
        return Saved(sink.displayName, sink.uri, m)
    }

    /** Streams an http(s) URL into the chosen location. Blocking: call from a background thread. */
    fun fetch(
        ctx: Context, url: String, userAgent: String?, cookies: String?, referer: String?, name: String, mimeHint: String?,
        target: DownloadTarget, progress: (done: Long, total: Long) -> Unit,
    ): Saved {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val c = current.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 20000
            c.readTimeout = 30000
            if (!userAgent.isNullOrEmpty()) c.setRequestProperty("User-Agent", userAgent)
            if (!cookies.isNullOrEmpty()) c.setRequestProperty("Cookie", cookies)
            if (!referer.isNullOrEmpty()) c.setRequestProperty("Referer", referer)
            val code = c.responseCode
            if (code in 300..399 && redirects < 8) {
                val loc = c.getHeaderField("Location") ?: throw IOException("Bad redirect")
                current = URL(current, loc)
                redirects++
                c.disconnect()
                continue
            }
            if (code !in 200..299) throw IOException("Server answered $code")
            val mime = mimeFor(name, c.contentType?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() } ?: mimeHint)
            val total = c.contentLengthLong
            val sink = FileSaver.open(ctx, name, mime, target)
            try {
                c.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        sink.out.write(buf, 0, n)
                        done += n
                        progress(done, total)
                    }
                }
                sink.finish()
            } catch (e: Exception) {
                sink.abort()
                throw e
            } finally {
                c.disconnect()
            }
            return Saved(sink.displayName, sink.uri, mime)
        }
    }
}
