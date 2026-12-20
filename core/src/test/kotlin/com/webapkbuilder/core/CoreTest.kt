package com.webapkbuilder.core

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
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
