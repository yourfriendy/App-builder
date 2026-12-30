package com.webapkbuilder.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Reads and writes web project ZIP files (static sites, Vite/React/Vue `dist` builds, plain HTML folders). */
object ProjectZip {
    const val MAX_TOTAL_BYTES = 80L * 1024 * 1024
    const val MAX_FILES = 8000

    class Result(
        val files: Map<String, ByteArray>,
        /** folder inside the ZIP that became the site root ("" = the ZIP root) */
        val root: String,
        /** files that were left out (junk, outside the site root, unsafe paths) */
        val skipped: Int,
        val warnings: List<String>,
    )

    private val JUNK_SEGMENTS = setOf("__MACOSX", ".git", "node_modules", ".idea", ".vscode", ".DS_Store", "Thumbs.db")

    fun read(input: InputStream): Result {
        val files = LinkedHashMap<String, ByteArray>()
        var skipped = 0
        var total = 0L
        val warnings = ArrayList<String>()
        ZipInputStream(input).use { zin ->
            while (true) {
                val e: ZipEntry = zin.nextEntry ?: break
                if (e.isDirectory) continue
                val path = e.name.replace('\\', '/').trimStart('/')
                val segs = path.split('/')
                if (segs.any { it == ".." || it == "." } || path.isEmpty()) { skipped++; continue }
                if (segs.any { it in JUNK_SEGMENTS } || segs.last().startsWith("._")) { skipped++; continue }
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(32 * 1024)
                while (true) {
                    val n = zin.read(chunk)
                    if (n < 0) break
                    total += n
                    require(total <= MAX_TOTAL_BYTES) { "The ZIP is larger than ${MAX_TOTAL_BYTES / 1024 / 1024} MB when unpacked" }
                    buf.write(chunk, 0, n)
                }
                require(files.size < MAX_FILES) { "The ZIP has more than $MAX_FILES files" }
                files[path] = buf.toByteArray()
            }
        }
        require(files.isNotEmpty()) { "The ZIP contains no files" }

        // find the site root: the folder holding the shallowest index.html
        val indexes = files.keys.filter { it.substringAfterLast('/') == "index.html" }
        var root = ""
        // a backend project: the site root is the folder that holds server/
        val server = files.keys.filter { Regex("(^|.*/)server/(app\\.py|main\\.py|index\\.php)$").matches(it) }.minByOrNull { it.length }
        if (server != null) {
            root = server.substringBeforeLast("server/").trimEnd('/')
        } else if (indexes.isNotEmpty()) {
            val best = indexes.minWith(compareBy<String>({ it.count { c -> c == '/' } }, { it }))
            root = best.substringBeforeLast('/', "")
        } else {
            warnings.add("No index.html found in the ZIP. Add one in the IDE, it is the page the app opens.")
            val tops = files.keys.map { it.substringBefore('/', "") }.toSet()
            if (tops.size == 1 && tops.first().isNotEmpty() && files.keys.all { it.contains('/') }) root = tops.first()
        }
        if (root.isEmpty()) return Result(files, "", skipped, warnings)

        val prefix = "$root/"
        val kept = LinkedHashMap<String, ByteArray>()
        for ((k, v) in files) if (k.startsWith(prefix)) kept[k.removePrefix(prefix)] = v else skipped++
        if (kept.size < files.size) warnings.add("Using \"$root/\" as the site root; ${files.size - kept.size} other file(s) were ignored.")
        return Result(kept, root, skipped, warnings)
    }

    fun write(files: Map<String, ByteArray>, out: OutputStream) {
        ZipOutputStream(out).use { z ->
            for ((path, bytes) in files.toSortedMap()) {
                z.putNextEntry(ZipEntry(path))
                z.write(bytes)
                z.closeEntry()
            }
        }
    }
}
