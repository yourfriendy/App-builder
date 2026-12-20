package com.webapkbuilder.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater

class ApkEntry(val name: String, var data: ByteArray, var stored: Boolean)

/**
 * Tiny ZIP reader/writer for APKs. The writer 4-byte-aligns every STORED entry (what zipalign does),
 * which Android 11+ requires for resources.arsc, and never uses data descriptors.
 */
object ApkZip {
    fun read(zip: ByteArray): MutableList<ApkEntry> {
        val b = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN)
        var eocd = -1
        var i = zip.size - 22
        while (i >= maxOf(0, zip.size - 22 - 65535)) {
            if (b.getInt(i) == 0x06054b50) { eocd = i; break }
            i--
        }
        if (eocd < 0) throw IllegalArgumentException("not a zip file")
        val count = b.getShort(eocd + 10).toInt() and 0xFFFF
        var p = b.getInt(eocd + 16)
        val entries = ArrayList<ApkEntry>(count)
        repeat(count) {
            if (b.getInt(p) != 0x02014b50) throw IllegalArgumentException("bad central directory")
            val method = b.getShort(p + 10).toInt() and 0xFFFF
            val csize = b.getInt(p + 20)
            val size = b.getInt(p + 24)
            val nameLen = b.getShort(p + 28).toInt() and 0xFFFF
            val extraLen = b.getShort(p + 30).toInt() and 0xFFFF
            val commentLen = b.getShort(p + 32).toInt() and 0xFFFF
            val lho = b.getInt(p + 42)
            val name = String(zip, p + 46, nameLen, Charsets.UTF_8)
            val dataStart = lho + 30 + (b.getShort(lho + 26).toInt() and 0xFFFF) + (b.getShort(lho + 28).toInt() and 0xFFFF)
            if (!name.endsWith("/")) {
                val data = when (method) {
                    0 -> zip.copyOfRange(dataStart, dataStart + size)
                    8 -> inflate(zip, dataStart, csize, size)
                    else -> throw IllegalArgumentException("unsupported zip method $method for $name")
                }
                entries.add(ApkEntry(name, data, method == 0))
            }
            p += 46 + nameLen + extraLen + commentLen
        }
        return entries
    }

    private fun inflate(zip: ByteArray, off: Int, csize: Int, size: Int): ByteArray {
        val inf = Inflater(true)
        inf.setInput(zip, off, csize)
        val out = ByteArray(size)
        var n = 0
        while (n < size) {
            val r = inf.inflate(out, n, size - n)
            if (r == 0 && (inf.finished() || inf.needsInput())) break
            n += r
        }
        inf.end()
        if (n != size) throw IllegalArgumentException("truncated zip entry")
        return out
    }

    fun write(entries: List<ApkEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        class Rec(val name: ByteArray, val method: Int, val crc: Int, val csize: Int, val size: Int, val offset: Int)
        val recs = ArrayList<Rec>()
        for (e in entries) {
            val name = e.name.toByteArray(Charsets.UTF_8)
            val crc = CRC32().also { it.update(e.data) }.value.toInt()
            var method = if (e.stored) 0 else 8
            var payload = e.data
            if (method == 8) {
                val d = deflate(e.data)
                if (d.size < e.data.size) payload = d else { method = 0 }
            }
            var extra = ByteArray(0)
            val offset = out.size()
            if (method == 0) {
                val mis = (offset + 30 + name.size) % 4
                if (mis != 0) {
                    val need = 4 - mis
                    extra = ByteArray(need + 4)
                    extra[0] = 0x35; extra[1] = 0xD9.toByte(); extra[2] = need.toByte() // zipalign padding record
                }
            }
            val h = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
            h.putInt(0x04034b50).putShort(20).putShort(0).putShort(method.toShort())
            h.putShort(0).putShort(0x21).putInt(crc).putInt(payload.size).putInt(e.data.size)
            h.putShort(name.size.toShort()).putShort(extra.size.toShort())
            out.write(h.array()); out.write(name); out.write(extra); out.write(payload)
            recs.add(Rec(name, method, crc, payload.size, e.data.size, offset))
        }
        val cdStart = out.size()
        for (r in recs) {
            val c = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN)
            c.putInt(0x02014b50).putShort(20).putShort(20).putShort(0).putShort(r.method.toShort())
            c.putShort(0).putShort(0x21).putInt(r.crc).putInt(r.csize).putInt(r.size)
            c.putShort(r.name.size.toShort()).putShort(0).putShort(0).putShort(0).putShort(0)
            c.putInt(0).putInt(r.offset)
            out.write(c.array()); out.write(r.name)
        }
        val cdSize = out.size() - cdStart
        val e = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
        e.putInt(0x06054b50).putShort(0).putShort(0).putShort(recs.size.toShort()).putShort(recs.size.toShort())
        e.putInt(cdSize).putInt(cdStart).putShort(0)
        out.write(e.array())
        return out.toByteArray()
    }

    private fun deflate(data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        val def = Deflater(Deflater.BEST_COMPRESSION, true)
        DeflaterOutputStream(bos, def).use { it.write(data) }
        def.end()
        return bos.toByteArray()
    }
}
