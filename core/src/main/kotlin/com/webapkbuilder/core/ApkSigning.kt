package com.webapkbuilder.core

import com.android.apksig.ApkSigner
import java.io.File

object ApkSigning {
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
