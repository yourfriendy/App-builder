package com.webapkbuilder.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Calendar
import java.util.TimeZone

/** A signing identity: RSA private key + self-signed certificate. Pure JDK, works on Android too. */
class KeyMaterial(val privateKey: PrivateKey, val certificate: X509Certificate) {
    /** SHA-256 of the certificate, the identity Android compares when an app is updated. */
    fun fingerprint(): String = sha256Hex(certificate.encoded)

    /** Portable single-file format used for on-disk storage and export/import. */
    fun encode(): ByteArray {
        val bos = ByteArrayOutputStream()
        DataOutputStream(bos).use {
            it.writeUTF("WEBAPKKEY1")
            val k = privateKey.encoded; it.writeInt(k.size); it.write(k)
            val c = certificate.encoded; it.writeInt(c.size); it.write(c)
        }
        return bos.toByteArray()
    }

    companion object {
        fun decode(bytes: ByteArray): KeyMaterial {
            DataInputStream(ByteArrayInputStream(bytes)).use {
                require(it.readUTF() == "WEBAPKKEY1") { "not a WebApk Builder key file" }
                val k = ByteArray(it.readInt()).also { a -> it.readFully(a) }
                val c = ByteArray(it.readInt()).also { a -> it.readFully(a) }
                val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(k))
                val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(c)) as X509Certificate
                return KeyMaterial(key, cert)
            }
        }
    }
}

object CertGen {
    private val SHA256_RSA = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)
    private val OID_CN = byteArrayOf(0x55, 0x04, 0x03)

    fun generate(commonName: String = "WebApk Builder", validYears: Int = 30): KeyMaterial {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val sigAlg = seq(tlv(0x06, SHA256_RSA), byteArrayOf(0x05, 0x00))
        val name = seq(tlv(0x31, seq(tlv(0x06, OID_CN), tlv(0x0C, commonName.toByteArray(Charsets.UTF_8)))))
        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val end = (now.clone() as Calendar).apply { add(Calendar.YEAR, validYears) }
        val serial = BigInteger(63, SecureRandom()).add(BigInteger.ONE)
        val tbs = seq(
            tlv(0x02, serial.toByteArray()), sigAlg, name,
            seq(time(now), time(end)), name, kp.public.encoded,
        )
        val sig = Signature.getInstance("SHA256withRSA").run {
            initSign(kp.private); update(tbs); sign()
        }
        val certDer = seq(tbs, sigAlg, tlv(0x03, byteArrayOf(0) + sig))
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
        return KeyMaterial(kp.private, cert)
    }

    private fun time(c: Calendar): ByteArray {
        val y = c.get(Calendar.YEAR)
        val rest = "%02d%02d%02d%02d%02dZ".format(c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
        return if (y < 2050) tlv(0x17, ("%02d".format(y % 100) + rest).toByteArray()) else tlv(0x18, ("%04d".format(y) + rest).toByteArray())
    }

    private fun len(n: Int): ByteArray = when {
        n < 0x80 -> byteArrayOf(n.toByte())
        n < 0x100 -> byteArrayOf(0x81.toByte(), n.toByte())
        else -> byteArrayOf(0x82.toByte(), (n shr 8).toByte(), n.toByte())
    }
    private fun tlv(tag: Int, content: ByteArray) = byteArrayOf(tag.toByte()) + len(content.size) + content
    private fun seq(vararg parts: ByteArray) = tlv(0x30, parts.fold(ByteArray(0)) { a, b -> a + b })
}

internal fun sha256Hex(bytes: ByteArray): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
