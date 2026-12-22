package com.webapkbuilder.core

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private val template: ByteArray = javaClass.getResourceAsStream("/template-fixture.apk")!!.readBytes()

    private fun request(groups: Set<String> = Permissions.GROUPS.keys, label: String = "My App") = BuildRequest(
        packageName = "com.webapp.myapp", label = label, versionName = "3.4", versionCode = 12,
        config = WebAppConfig(
            url = "https://example.com", name = label,
            notifications = "notifications" in groups, downloads = "downloads" in groups, camera = "camera" in groups,
            microphone = "microphone" in groups, location = "location" in groups, vibrate = "vibrate" in groups,
        ),
        icon = { size -> ByteArray(24).also { it[1] = 'P'.code.toByte(); it[19] = size.toByte() } },
    )

    private fun manifestStrings(apk: ByteArray) =
        AxmlPatcher.readStrings(ApkZip.read(apk).first { it.name == "AndroidManifest.xml" }.data)

    @Test fun replacesPackageLabelAndVersionName() {
        val s = manifestStrings(ApkPatcher.patch(template, request(label = "Café 🚀")))
        assertTrue("com.webapp.myapp" in s)
        assertTrue("Café 🚀" in s)
        assertTrue("3.4" in s)
        assertTrue("com.webapp.myapp.androidx-startup" in s) // provider authority follows the package
        assertFalse(s.any { it.contains("com.placeholder") || it.contains("__WEBAPP_LABEL__") })
    }

    @Test fun permissionGroupsAreRemoved() {
        // removed permissions stay in the string pool, so inspect the <uses-permission> elements themselves
        val uses = permissionsOf(ApkPatcher.patch(template, request(groups = setOf("camera"))))
        assertTrue("android.permission.CAMERA" in uses)
        assertTrue("android.permission.INTERNET" in uses)
        assertFalse("android.permission.RECORD_AUDIO" in uses)
        assertFalse("android.permission.POST_NOTIFICATIONS" in uses)
    }

    @Test fun storedEntriesAreFourByteAligned() {
        val apk = ApkPatcher.patch(template, request())
        val b = ByteBuffer.wrap(apk).order(ByteOrder.LITTLE_ENDIAN)
        val eocd = apk.size - 22
        var p = b.getInt(eocd + 16)
        var stored = 0
        repeat(b.getShort(eocd + 10).toInt()) {
            val method = b.getShort(p + 10).toInt()
            val lho = b.getInt(p + 42)
            val data = lho + 30 + b.getShort(lho + 26) + b.getShort(lho + 28)
            if (method == 0) { stored++; assertEquals(0, data % 4) }
            p += 46 + b.getShort(p + 28) + b.getShort(p + 30) + b.getShort(p + 32)
        }
        assertTrue(stored >= 1)
    }

    @Test fun iconsAreReplacedWithTheirOwnSize() {
        val entries = ApkZip.read(ApkPatcher.patch(template, request()))
        val icons = entries.filter { it.name.endsWith("ic_launcher.png") }
        assertTrue(icons.isNotEmpty())
        icons.forEach { assertEquals(24, it.data.size) }
    }

    @Test fun signedApkVerifies() {
        val key = CertGen.generate()
        val dir = File.createTempFile("apk", "").apply { delete(); mkdirs() }
        val unsigned = File(dir, "u.apk").apply { writeBytes(ApkPatcher.patch(template, request())) }
        val out = File(dir, "s.apk")
        ApkSigning.sign(unsigned, out, key)
        val result = ApkVerifier.Builder(out).build().verify()
        assertTrue(result.errors.toString(), result.isVerified)
        assertTrue(result.isVerifiedUsingV2Scheme)
    }

    @Test fun keyRoundTrip() {
        val k = CertGen.generate()
        val k2 = KeyMaterial.decode(k.encode())
        assertEquals(k.certificate, k2.certificate)
        k2.certificate.verify(k2.certificate.publicKey)
    }

    @Test fun suggestsPackageNames() {
        assertEquals("com.webapp.example", ApkPatcher.suggestPackage("https://www.example.com/path"))
        assertTrue(ApkPatcher.isValidPackage(ApkPatcher.suggestPackage("https://123.io")))
        assertFalse(ApkPatcher.isValidPackage("not a package"))
    }

    @Test fun configJsonEscapes() {
        val j = WebAppConfig(injectJs = "alert(\"hi\");\n// ünï\t\u0001").toJson()
        assertTrue(j.contains("alert(\\\"hi\\\");\\n// ünï\\t\\u0001"))
    }


    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bos).use { z -> for ((n, c) in entries) { z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return bos.toByteArray()
    }

    @Test fun zipWithIndexAtRootIsKeptAsIs() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("index.html" to "a", "css/a.css" to "b", "__MACOSX/x" to "j", "node_modules/y/z.js" to "n", ".DS_Store" to "d")))
        assertEquals(setOf("index.html", "css/a.css"), r.files.keys)
        assertEquals("", r.root)
        assertEquals(3, r.skipped)
    }

    @Test fun zipWithSingleTopFolderIsUnwrapped() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("mysite/index.html" to "a", "mysite/js/app.js" to "b")))
        assertEquals(setOf("index.html", "js/app.js"), r.files.keys)
        assertEquals("mysite", r.root)
    }

    @Test fun distFolderBecomesTheSiteRoot() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("package.json" to "{}", "src/main.js" to "x", "dist/index.html" to "a", "dist/assets/app.js" to "b")))
        assertEquals(setOf("index.html", "assets/app.js"), r.files.keys)
        assertEquals("dist", r.root)
        assertTrue(r.warnings.any { it.contains("dist/") })
    }

    @Test fun unsafePathsAreDropped() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("index.html" to "a", "../evil.sh" to "x", "a/../../b" to "y")))
        assertEquals(setOf("index.html"), r.files.keys)
        assertEquals(2, r.skipped)
    }

    @Test fun zipWithoutIndexWarns() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("a.txt" to "a")))
        assertTrue(r.warnings.isNotEmpty())
    }

    @Test fun zipRoundTrip() {
        val files = mapOf("index.html" to "<h1>hi</h1>".toByteArray(), "js/app.js" to "1".toByteArray())
        val bos = ByteArrayOutputStream(); ProjectZip.write(files, bos)
        val back = ProjectZip.read(ByteArrayInputStream(bos.toByteArray()))
        assertEquals(files.keys, back.files.keys)
        assertEquals("<h1>hi</h1>", String(back.files["index.html"]!!))
    }

    @Test fun newConfigFieldsAreSerialized() {
        val j = WebAppConfig(navigationBarColor = "#112233", splashColor = "#FFFFFF", secure = true, askDownloadLocation = false).toJson()
        assertTrue(j.contains("\"navigationBarColor\":\"#112233\"") && j.contains("\"secure\":true") && j.contains("\"askDownloadLocation\":false") && j.contains("\"splash\":true"))
    }

    @Test fun builtAppCanBeReadBackAndKeepsItsSigner() {
        val key = CertGen.generate()
        val req = BuildRequest(
            packageName = "com.webapp.edit", label = "Edit Me", config = WebAppConfig(mode = "local", name = "Edit Me"),
            localFiles = mapOf("index.html" to "<h1>v1</h1>".toByteArray(), "js/a.js" to "1".toByteArray()),
        )
        val dir = File.createTempFile("apk", "").apply { delete(); mkdirs() }
        val out = File(dir, "s.apk")
        ApkSigning.sign(File(dir, "u.apk").apply { writeBytes(ApkPatcher.patch(template, req)) }, out, key)
        val c = ApkInspector.read(out.readBytes())
        assertTrue(c.configJson!!.contains("\"mode\":\"local\""))
        assertEquals(setOf("index.html", "js/a.js"), c.www.keys)
        assertTrue(c.icon != null)
        assertEquals(key.fingerprint(), ApkSigning.signerFingerprint(out))
        assertFalse(key.fingerprint() == CertGen.generate().fingerprint())
    }

    private fun permissionsOf(apk: ByteArray): Set<String> {
        // use aapt-independent check: count uses-permission elements through the raw chunk walk
        val m = ApkZip.read(apk).first { it.name == "AndroidManifest.xml" }.data
        val strings = AxmlPatcher.readStrings(m)
        val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN)
        val found = HashSet<String>()
        var pos = b.getShort(2).toInt()
        while (pos + 8 <= m.size) {
            val type = b.getShort(pos).toInt() and 0xFFFF
            val size = b.getInt(pos + 4)
            if (type == 0x0102 && strings[b.getInt(pos + 20)] == "uses-permission") {
                val attr = pos + 16 + (b.getShort(pos + 24).toInt() and 0xFFFF)
                found.add(strings[b.getInt(attr + 8)])
            }
            pos += size
        }
        return found
    }
}
