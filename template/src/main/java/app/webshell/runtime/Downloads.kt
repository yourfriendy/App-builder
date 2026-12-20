package app.webshell.runtime

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.URLUtil
import java.io.File

object Downloads {
    /** Regular http(s) download through the system DownloadManager (shows its own progress notification). */
    fun enqueue(
        ctx: Context, url: String, userAgent: String?, contentDisposition: String?, mime: String?,
        cookies: String?, referer: String?, publicDir: Boolean,
    ): String {
        val name = URLUtil.guessFileName(url, contentDisposition, mime)
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        if (!mime.isNullOrEmpty()) req.setMimeType(mime)
        if (!userAgent.isNullOrEmpty()) req.addRequestHeader("User-Agent", userAgent)
        if (!cookies.isNullOrEmpty()) req.addRequestHeader("Cookie", cookies)
        if (!referer.isNullOrEmpty()) req.addRequestHeader("Referer", referer)
        if (publicDir) req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        else req.setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, name)
        ctx.getSystemService(DownloadManager::class.java).enqueue(req)
        return name
    }

    fun decodeDataUrl(url: String): Pair<ByteArray, String>? {
        val comma = url.indexOf(',')
        if (!url.startsWith("data:") || comma < 0) return null
        val meta = url.substring(5, comma)
        val payload = url.substring(comma + 1)
        val mime = meta.substringBefore(';').ifEmpty { "application/octet-stream" }
        val bytes = if (meta.endsWith(";base64")) Base64.decode(payload, Base64.DEFAULT) else Uri.decode(payload).toByteArray()
        return bytes to mime
    }

    /** Saves bytes (from blob:/data: downloads) into the public Downloads folder. Returns the file name used. */
    fun saveBytes(ctx: Context, bytes: ByteArray, mime: String, name: String): String? {
        val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifEmpty { "download" }
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safe)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = ctx.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                safe
            } else {
                val dir = try {
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).also { it.mkdirs() }
                        .takeIf { it.canWrite() }
                } catch (_: Exception) { null } ?: ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
                var f = File(dir, safe)
                var n = 1
                while (f.exists()) f = File(dir, "${safe.substringBeforeLast('.', safe)}($n)${if (safe.contains('.')) "." + safe.substringAfterLast('.') else ""}".also { n++ })
                f.writeBytes(bytes)
                f.name
            }
        } catch (e: Exception) {
            null
        }
    }
}
