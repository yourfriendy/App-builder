package app.webshell.runtime

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

enum class Dest { DOWNLOADS, DOCUMENTS, TREE }

/** Where a download goes: a public folder (+ optional sub-folder) or a folder the user picked with the system picker. */
class DownloadTarget(val dest: Dest, val subFolder: String = "", val tree: Uri? = null)

class Sink(val out: OutputStream, val uri: Uri?, val displayName: String, private val onClose: (Boolean) -> Unit) {
    fun finish() { out.close(); onClose(true) }
    fun abort() { try { out.close() } catch (_: Exception) { }; onClose(false) }
}

/** Opens an output stream for a new file in the chosen location (scoped-storage friendly, no storage permission on Android 10+). */
object FileSaver {
    fun cleanName(raw: String): String = clean(raw).take(120).ifEmpty { "download" }

    private fun clean(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.')

    fun cleanSub(raw: String): String =
        raw.split('/', '\\').map { clean(it) }.filter { it.isNotEmpty() }.joinToString("/") { it.take(60) }

    fun open(ctx: Context, rawName: String, mime: String, t: DownloadTarget): Sink {
        val name = cleanName(rawName)
        val sub = cleanSub(t.subFolder)
        if (t.dest == Dest.TREE && t.tree != null) return openTree(ctx, name, mime, sub, t.tree)
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return openMediaStore(ctx, name, mime, sub, t.dest)
            } catch (e: IllegalArgumentException) {
                if (t.dest != Dest.DOWNLOADS) return openMediaStore(ctx, name, mime, sub, Dest.DOWNLOADS) else throw e
            }
        }
        return openLegacy(ctx, name, sub, t.dest)
    }

    private fun openMediaStore(ctx: Context, name: String, mime: String, sub: String, dest: Dest): Sink {
        val resolver = ctx.contentResolver
        val base = if (dest == Dest.DOCUMENTS) Environment.DIRECTORY_DOCUMENTS else Environment.DIRECTORY_DOWNLOADS
        val collection = if (dest == Dest.DOCUMENTS) MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, if (sub.isEmpty()) base else "$base/$sub")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("Could not create the file")
        val out = resolver.openOutputStream(uri) ?: throw IOException("Could not open the file")
        return Sink(out, uri, displayName(resolver, uri) ?: name) { ok ->
            if (ok) resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            else resolver.delete(uri, null, null)
        }
    }

    private fun openTree(ctx: Context, name: String, mime: String, sub: String, tree: Uri): Sink {
        val resolver = ctx.contentResolver
        var parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        for (seg in sub.split('/').filter { it.isNotEmpty() }) parent = findOrCreateDir(resolver, tree, parent, seg)
        val doc = DocumentsContract.createDocument(resolver, parent, mime, name) ?: throw IOException("Could not create the file in that folder")
        val out = resolver.openOutputStream(doc) ?: throw IOException("Could not open the file")
        return Sink(out, doc, displayName(resolver, doc) ?: name) { ok ->
            if (!ok) try { DocumentsContract.deleteDocument(resolver, doc) } catch (_: Exception) { }
        }
    }

    private fun findOrCreateDir(resolver: ContentResolver, tree: Uri, parent: Uri, name: String): Uri {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(parent))
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        resolver.query(children, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == name && c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                    return DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                }
            }
        }
        return DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, name) ?: throw IOException("Could not create folder $name")
    }

    private fun openLegacy(ctx: Context, name: String, sub: String, dest: Dest): Sink {
        val type = if (dest == Dest.DOCUMENTS) Environment.DIRECTORY_DOCUMENTS else Environment.DIRECTORY_DOWNLOADS
        var dir = try {
            File(Environment.getExternalStoragePublicDirectory(type), sub).also { it.mkdirs() }.takeIf { it.canWrite() }
        } catch (_: Exception) { null }
        if (dir == null) dir = File(ctx.getExternalFilesDir(type) ?: ctx.filesDir, sub).also { it.mkdirs() }
        var f = File(dir, name)
        var n = 1
        val stem = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
        while (f.exists()) { f = File(dir, "$stem ($n)$ext"); n++ }
        return Sink(FileOutputStream(f), Uri.fromFile(f), f.name) { ok -> if (!ok) f.delete() }
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: Exception) { null }
}
