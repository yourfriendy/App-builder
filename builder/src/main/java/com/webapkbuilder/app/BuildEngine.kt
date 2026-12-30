package com.webapkbuilder.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.webapkbuilder.core.ApkPatcher
import com.webapkbuilder.core.ApkSigning
import com.webapkbuilder.core.BuildRequest
import com.webapkbuilder.core.CertGen
import com.webapkbuilder.core.KeyMaterial
import com.webapkbuilder.core.WebAppConfig
import java.io.ByteArrayOutputStream
import java.io.File

/** Everything needed for one build (a snapshot of the form, safe to use on a background thread). */
class BuildInput(
    val packageName: String,
    val label: String,
    val versionName: String,
    val config: WebAppConfig,
    val localFiles: Map<String, ByteArray>,
    val iconUri: Uri?,
    /** when rebuilding an app: the fingerprint of the key it was signed with */
    val signer: String? = null,
    /** a downloaded backend add-on to use as the template */
    val template: File? = null,
)

/** Android side of the build: signing key storage, icon rendering and the patch + sign pipeline from :core. */
class BuildEngine(private val ctx: Context) {
    private val keyFile get() = File(ctx.filesDir, "signing/key.bin")
    val apkDir: File get() = File(ctx.filesDir, "apks").also { it.mkdirs() }

    fun loadKey(): KeyMaterial {
        if (keyFile.exists()) {
            try { return KeyMaterial.decode(keyFile.readBytes()) } catch (_: Exception) { /* regenerate below */ }
        }
        val k = CertGen.generate()
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(k.encode())
        return k
    }

    /** Every key that ever signed an app here is kept, so a rebuild can always use the original one. */
    private fun archive(k: KeyMaterial) {
        val f = File(ctx.filesDir, "signing/history/${k.fingerprint()}.bin")
        if (!f.exists()) { f.parentFile?.mkdirs(); f.writeBytes(k.encode()) }
    }

    fun keyFor(fingerprint: String): KeyMaterial? {
        val current = loadKey()
        if (current.fingerprint() == fingerprint) return current
        val f = File(ctx.filesDir, "signing/history/$fingerprint.bin")
        return if (f.exists()) try { KeyMaterial.decode(f.readBytes()) } catch (_: Exception) { null } else null
    }

    fun exportKey(): ByteArray = loadKey().encode()

    fun importKey(bytes: ByteArray) {
        KeyMaterial.decode(bytes) // throws if it is not a valid key file
        if (keyFile.exists()) archive(loadKey())
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(bytes)
    }

    fun build(input: BuildInput, log: (String) -> Unit): File {
        log("Reading template…")
        val template = try {
            (input.template?.inputStream() ?: ctx.assets.open(if (input.config.extras.effective().usesAds) "template-ads.apk" else "template.apk")).usesAds) "template-ads.apk" else "template.apk").use { it.readBytes() }
        } catch (e: Exception) {
            throw IllegalStateException("template.apk is missing from this build of the app. Build with Gradle (:builder:assembleDebug) so the template module is embedded.")
        }

        log("Loading signing key…")
        val signer = input.signer
        val key = if (signer == null) loadKey()
        else keyFor(signer) ?: error("This app was signed with a different key. Import that key in My APKs, then rebuild.")
        archive(key)

        log("Rendering icon…")
        val source = input.iconUri?.let { IconRenderer.decode(ctx, it, 1024) }
        val request = BuildRequest(
            packageName = input.packageName,
            label = input.label,
            versionName = input.versionName,
            versionCode = (System.currentTimeMillis() / 60000L).toInt(),
            config = input.config,
            localFiles = input.localFiles,
            icon = { size -> IconRenderer.png(IconRenderer.render(size, input.label, source)) },
        )

        log("Patching manifest, permissions, config and icons…")
        val unsigned = ApkPatcher.patch(template, request)
        val unsignedFile = File(ctx.cacheDir, "unsigned.apk").apply { writeBytes(unsigned) }

        log("Signing (APK Signature Scheme v2/v3)…")
        val out = File(apkDir, "${input.packageName}-${input.versionName}.apk")
        val signed = File(ctx.cacheDir, "signed.apk")
        signed.delete()
        try {
            ApkSigning.sign(unsignedFile, signed, key)
            signed.copyTo(out, overwrite = true)
        } finally {
            unsignedFile.delete()
            signed.delete()
        }

        log("Verifying that Android can read the APK…")
        val info = ctx.packageManager.getPackageArchiveInfo(out.path, 0)
            ?: throw IllegalStateException("Android could not parse the generated APK")
        log("Done: ${info.packageName} ${info.versionName} (${out.length() / 1024} KB)")
        return out
    }
}

object IconRenderer {
    /** Decodes an image Uri, down-sampled so that its longest side is about [maxSide] pixels. */
    fun decode(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (e: Exception) {
        null
    }

    /** A square icon: the picked image (center-cropped) or a colored tile with the first letter of the name. */
    fun render(size: Int, label: String, source: Bitmap?): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (source != null) {
            val side = minOf(source.width, source.height)
            val src = Rect((source.width - side) / 2, (source.height - side) / 2, (source.width + side) / 2, (source.height + side) / 2)
            c.drawBitmap(source, src, Rect(0, 0, size, size), paint)
        } else {
            val hue = ((label.hashCode() and 0x7FFFFFFF) % 360).toFloat()
            paint.color = Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.85f))
            c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), size / 4f, size / 4f, paint)
            paint.color = Color.WHITE
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = size / 2f
            paint.textAlign = Paint.Align.CENTER
            val letter = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
            c.drawText(letter, size / 2f, size / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
        }
        return bmp
    }

    /** Most prominent saturated color of an image (used for "pick from icon"). */
    fun dominant(src: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(src, 32, 32, true)
        val counts = HashMap<Int, Int>()
        for (y in 0 until 32) for (x in 0 until 32) {
            val px = small.getPixel(x, y)
            if (Color.alpha(px) < 128) continue
            val hsv = FloatArray(3)
            Color.colorToHSV(px, hsv)
            val weight = if (hsv[1] > 0.25f && hsv[2] > 0.2f) 3 else 1
            val key = ((Color.red(px) shr 4) shl 8) or ((Color.green(px) shr 4) shl 4) or (Color.blue(px) shr 4)
            counts[key] = (counts[key] ?: 0) + weight
        }
        val best = counts.maxByOrNull { it.value }?.key ?: return Color.parseColor("#4F46E5")
        return Color.rgb(((best shr 8) and 15) * 17, ((best shr 4) and 15) * 17, (best and 15) * 17)
    }

    fun png(bmp: Bitmap): ByteArray = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
