package com.webapkbuilder.core

import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import java.io.File

object ApkSigning {
    /** Fingerprint of the certificate that signed [apk], or null if it is not validly signed. */
    fun signerFingerprint(apk: File): String? {
        val result = ApkVerifier.Builder(apk).setMinCheckedPlatformVersion(24).build().verify()
        return if (result.isVerified) result.signerCertificates.firstOrNull()?.let { sha256Hex(it.encoded) } else null
    }

    /** Signs with APK Signature Scheme v2+v3 (minSdk 24, so no v1 JAR signature, which keeps alignment intact). */
    fun sign(unsigned: File, output: File, key: KeyMaterial) {
        val signer = ApkSigner.SignerConfig.Builder("webapk", key.privateKey, listOf(key.certificate)).build()
        ApkSigner.Builder(listOf(signer))
            .setInputApk(unsigned)
            .setOutputApk(output)
            .setMinSdkVersion(24)
            .setV1SigningEnabled(false)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
