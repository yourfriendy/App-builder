package com.webapkbuilder.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

class Addon(val id: String, val name: String, val file: String, val size: Long, val sha256: String)

/** Backend runtimes downloaded on demand from the repository's "addons" release. */
class AddonStore(private val ctx: Context) {
    private val dir get() = File(ctx.filesDir, "addons").apply { mkdirs() }

    fun file(id: String) = File(dir, "addon-$id.apk")
    fun installed(): Set<String> = IDS.filter { file(it).isFile }.toSet()
    fun delete(id: String) { file(id).delete() }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 60000
    }

    /** What is published. Blocking. */
    fun available(): List<Addon> {
        val c = open("$BASE/addons.json")
        check(c.responseCode == 200) { "Add-ons are not published yet (${c.responseCode})" }
        val a = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getJSONArray("addons")
        return List(a.length()) { a.getJSONObject(it) }.map { Addon(it.getString("id"), it.getString("name"), it.getString("file"), it.getLong("size"), it.getString("sha256")) }
    }

    /** Downloads and verifies one add-on. Blocking. */
    fun download(id: String, progress: (Float) -> Unit) {
        val addon = available().firstOrNull { it.id == id } ?: error("No $id add-on is published")
        val part = File(dir, "$id.part")
        val digest = MessageDigest.getInstance("SHA-256")
        val c = open("$BASE/${addon.file}")
        check(c.responseCode == 200) { "Download failed (${c.responseCode})" }
        var done = 0L
        c.inputStream.use { input ->
            part.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    digest.update(buf, 0, n)
                    done += n
                    progress((done.toFloat() / addon.size).coerceIn(0f, 1f))
                }
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        if (hex != addon.sha256) {
            part.delete()
            error("The download was damaged, try again")
        }
        check(part.renameTo(file(id))) { "Could not save the add-on" }
    }

    companion object {
        private const val BASE = "https://github.com/yourfriendy/App-builder/releases/download/addons"
        val IDS = listOf("python", "php")
        val TITLES = mapOf("python" to "Python (Flask)", "php" to "PHP")

        /** The backend a project needs, or null for a plain website. */
        fun runtimeFor(files: Collection<String>): String? = when {
            listOf("server/app.py", "app.py", "server/main.py", "main.py").any { it in files } -> "python"
            "server/index.php" in files || "index.php" in files -> "php"
            else -> null
        }
    }
}
