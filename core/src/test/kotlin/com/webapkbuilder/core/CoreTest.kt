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

    @Test fun backendProjectKeepsItsServerFolder() {
        val r = ProjectZip.read(ByteArrayInputStream(zipOf("shop/server/app.py" to "a", "shop/server/templates/index.html" to "b")))
        assertEquals(setOf("server/app.py", "server/templates/index.html"), r.files.keys)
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

    private fun extrasRequest(e: Extras) = BuildRequest(
        packageName = "com.webapp.x", label = "X", config = WebAppConfig(url = "https://www.shop.example/a", name = "X", extras = e),
    )

    @Test fun admobIdAndDeepLinkHostAreWrittenIntoTheManifest() {
        val e = Extras(admobAppId = "ca-app-pub-1234567890123456~1234567890", deepLinks = true)
        val s = manifestStrings(ApkPatcher.patch(template, extrasRequest(e)))
        assertTrue("ca-app-pub-1234567890123456~1234567890" in s)
        assertTrue("www.shop.example" in s)
        assertFalse(s.any { it.contains("__ADMOB") || it.contains("__DEEPLINK") })
    }

    @Test fun unusedAdMetaDataIsRemoved() {
        val withId = metaDataOf(ApkPatcher.patch(template, extrasRequest(Extras(testAds = true))))
        assertTrue("com.google.android.gms.ads.APPLICATION_ID" in withId)
        assertFalse("com.google.android.gms.ads.INTEGRATION_MANAGER" in withId)
        val adsense = metaDataOf(ApkPatcher.patch(template, extrasRequest(Extras(adsenseWebView = true))))
        assertFalse("com.google.android.gms.ads.APPLICATION_ID" in adsense)
        assertTrue("com.google.android.gms.ads.INTEGRATION_MANAGER" in adsense)
    }

    @Test fun badAdSettingsAreRejected() {
        assertTrue(Extras(bannerAdId = "ca-app-pub-1234567890123456/1234567890").problem() != null)
        assertTrue(Extras(admobAppId = "nope").problem() != null)
        assertTrue(Extras(tabs = listOf(NavTab("", "x", "home"))).problem() != null)
        assertTrue(Extras(testAds = true).problem() == null)
        assertEquals(Extras.TEST_APP_ID, Extras(testAds = true).effective().admobAppId)
    }

    @Test fun extrasAreSerialized() {
        val j = WebAppConfig(extras = Extras(tabs = listOf(NavTab("Home", "/", "home")), textZoom = 120)).toJson()
        assertTrue(j.contains("\"tabs\":[{\"title\":\"Home\",\"url\":\"/\",\"icon\":\"home\"}]") && j.contains("\"textZoom\":120"))
    }

    @Test fun siteInfoIsParsed() {
        val i = SiteInfo.parse(
            "<title>Shop &amp; Co | Home</title><meta name='theme-color' content='#f60'>" +
                "<link rel=\"icon\" sizes=\"32x32\" href=\"/i32.png\"><link rel=apple-touch-icon href=\"img/touch.png\">",
            "https://shop.example",
        )
        assertEquals("Shop & Co", i.title)
        assertEquals("#FF6600", i.themeColor)
        assertEquals("https://shop.example/img/touch.png", i.icons.first())
        assertEquals("https://shop.example/favicon.ico", i.icons.last())
    }

    private fun metaDataOf(apk: ByteArray) = namesOf(apk, "meta-data")

    private fun permissionsOf(apk: ByteArray): Set<String> = namesOf(apk, "uses-permission")

    private fun namesOf(apk: ByteArray, element: String): Set<String> {
        // use aapt-independent check: count uses-permission elements through the raw chunk walk
        val m = ApkZip.read(apk).first { it.name == "AndroidManifest.xml" }.data
        val strings = AxmlPatcher.readStrings(m)
        val b = ByteBuffer.wrap(m).order(ByteOrder.LITTLE_ENDIAN)
        val found = HashSet<String>()
        var pos = b.getShort(2).toInt()
        while (pos + 8 <= m.size) {
            val type = b.getShort(pos).toInt() and 0xFFFF
            val size = b.getInt(pos + 4)
            if (type == 0x0102 && strings[b.getInt(pos + 20)] == element) {
                val first = pos + 16 + (b.getShort(pos + 24).toInt() and 0xFFFF)
                for (n in 0 until b.getShort(pos + 28)) {
                    val attr = first + n * 20
                    if (strings[b.getInt(attr + 4)] == "name") found.add(strings[b.getInt(attr + 8)])
                }
            }
            pos += size
        }
        return found
    }
}
