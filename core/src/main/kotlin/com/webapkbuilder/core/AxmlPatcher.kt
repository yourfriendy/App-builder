package com.webapkbuilder.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AxmlException(message: String) : RuntimeException(message)

/**
 * Minimal editor for a compiled (binary) AndroidManifest.xml.
 *
 * It can (1) replace text inside the string pool, (2) delete <uses-permission> elements and
 * (3) change manifest@versionCode. Strings are only edited in place, so every index stored in the
 * rest of the file stays valid.
 */
object AxmlPatcher {
    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_START_ELEMENT = 0x0102
    private const val RES_XML_END_ELEMENT = 0x0103
    private const val UTF8_FLAG = 1 shl 8
    private const val SORTED_FLAG = 1
    private const val TYPE_STRING = 0x03
    private const val TYPE_INT_DEC = 0x10

    class Spec(
        /** substring -> replacement, applied to every string of the pool */
        val replacements: List<Pair<String, String>> = emptyList(),
        /** <uses-permission> elements with these names are removed */
        val removePermissions: Set<String> = emptySet(),
        /** <meta-data> elements with these names are removed */
        val removeMetaData: Set<String> = emptySet(),
        val versionCode: Int? = null,
        /** test hook: force the string pool encoding (true = UTF-8, false = UTF-16) */
        val forceUtf8: Boolean? = null,
    )

    private class Pool(
        val flags: Int,
        val strings: MutableList<String>,
        val styleOffsets: IntArray,
        val styleData: ByteArray,
    )

    fun patch(manifest: ByteArray, spec: Spec): ByteArray {
        val buf = ByteBuffer.wrap(manifest).order(ByteOrder.LITTLE_ENDIAN)
        if (manifest.size < 8 || u16(buf, 0) != RES_XML_TYPE) throw AxmlException("not a binary XML file")
        val fileHeaderSize = u16(buf, 2)
        val total = minOf(buf.getInt(4), manifest.size)
        val out = ByteArrayOutputStream(manifest.size + 256)
        out.write(manifest, 0, fileHeaderSize)

        var strings: List<String> = emptyList()
        var skipNextEnd = false
        var pos = fileHeaderSize
        while (pos + 8 <= total) {
            val type = u16(buf, pos)
            val size = buf.getInt(pos + 4)
            if (size < 8 || pos + size > manifest.size) throw AxmlException("corrupt chunk at $pos")
            when (type) {
                RES_STRING_POOL_TYPE -> {
                    val pool = parsePool(buf, pos)
                    strings = pool.strings.toList()
                    for (i in pool.strings.indices) {
                        var s = pool.strings[i]
                        for ((from, to) in spec.replacements) if (from.isNotEmpty() && s.contains(from)) s = s.replace(from, to)
                        pool.strings[i] = s
                    }
                    out.write(buildPool(pool, spec.forceUtf8))
                }
                RES_XML_START_ELEMENT -> {
                    val chunk = manifest.copyOfRange(pos, pos + size)
                    val cb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN)
                    val elementName = strings.getOrNull(cb.getInt(20)) ?: ""
                    when {
                        elementName == "uses-permission" && androidName(cb, strings) in spec.removePermissions ||
                            elementName == "meta-data" && androidName(cb, strings) in spec.removeMetaData ->
                            skipNextEnd = true // drop this chunk and its END_ELEMENT
                        elementName == "manifest" && spec.versionCode != null -> {
                            setIntAttribute(cb, strings, "versionCode", spec.versionCode)
                            out.write(chunk)
                        }
                        else -> out.write(chunk)
                    }
                }
                RES_XML_END_ELEMENT -> if (skipNextEnd) skipNextEnd = false else out.write(manifest, pos, size)
                else -> out.write(manifest, pos, size)
            }
            pos += size
        }
        val result = out.toByteArray()
        ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN).putInt(4, result.size)
        return result
    }

    /** Reads the string pool of a binary XML file (used by tests and diagnostics). */
    fun readStrings(manifest: ByteArray): List<String> {
        val buf = ByteBuffer.wrap(manifest).order(ByteOrder.LITTLE_ENDIAN)
        var pos = u16(buf, 2)
        while (pos + 8 <= manifest.size) {
            val size = buf.getInt(pos + 4)
            if (u16(buf, pos) == RES_STRING_POOL_TYPE) return parsePool(buf, pos).strings
            if (size < 8) break
            pos += size
        }
        throw AxmlException("no string pool")
    }

    private fun androidName(cb: ByteBuffer, strings: List<String>): String? {
        val attrStart = 16 + u16(cb, 24)
        val attrSize = u16(cb, 26)
        val attrCount = u16(cb, 28)
        for (i in 0 until attrCount) {
            val a = attrStart + i * attrSize
            if (strings.getOrNull(cb.getInt(a + 4)) != "name") continue
            val raw = cb.getInt(a + 8)
            if (raw >= 0) return strings.getOrNull(raw)
            if ((cb.get(a + 15).toInt() and 0xFF) == TYPE_STRING) return strings.getOrNull(cb.getInt(a + 16))
        }
        return null
    }

    private fun setIntAttribute(cb: ByteBuffer, strings: List<String>, attr: String, value: Int) {
        val attrStart = 16 + u16(cb, 24)
        val attrSize = u16(cb, 26)
        val attrCount = u16(cb, 28)
        for (i in 0 until attrCount) {
            val a = attrStart + i * attrSize
            if (strings.getOrNull(cb.getInt(a + 4)) != attr) continue
            cb.put(a + 15, TYPE_INT_DEC.toByte())
            cb.putInt(a + 16, value)
            return
        }
    }

    // ---- string pool ------------------------------------------------------------------------

    private fun parsePool(buf: ByteBuffer, start: Int): Pool {
        val headerSize = u16(buf, start + 2)
        val chunkSize = buf.getInt(start + 4)
        val stringCount = buf.getInt(start + 8)
        val styleCount = buf.getInt(start + 12)
        val flags = buf.getInt(start + 16)
        val stringsStart = buf.getInt(start + 20)
        val stylesStart = buf.getInt(start + 24)
        val utf8 = flags and UTF8_FLAG != 0
        val offsets = start + headerSize
        val strings = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            strings.add(readString(buf, start + stringsStart + buf.getInt(offsets + 4 * i), utf8))
        }
        var styleOffsets = IntArray(0)
        var styleData = ByteArray(0)
        if (styleCount > 0) {
            styleOffsets = IntArray(styleCount) { buf.getInt(offsets + 4 * stringCount + 4 * it) }
            val from = start + stylesStart
            styleData = ByteArray(start + chunkSize - from)
            for (i in styleData.indices) styleData[i] = buf.get(from + i)
        }
        return Pool(flags, strings, styleOffsets, styleData)
    }

    private fun readString(buf: ByteBuffer, pos: Int, utf8: Boolean): String {
        var p = pos
        if (utf8) {
            var chars = buf.get(p++).toInt() and 0xFF
            if (chars and 0x80 != 0) { chars = ((chars and 0x7F) shl 8) or (buf.get(p++).toInt() and 0xFF) }
            var bytes = buf.get(p++).toInt() and 0xFF
            if (bytes and 0x80 != 0) { bytes = ((bytes and 0x7F) shl 8) or (buf.get(p++).toInt() and 0xFF) }
            val raw = ByteArray(bytes) { buf.get(p + it) }
            return String(raw, Charsets.UTF_8)
        }
        var len = u16(buf, p); p += 2
        if (len and 0x8000 != 0) { len = ((len and 0x7FFF) shl 16) or u16(buf, p); p += 2 }
        val chars = CharArray(len) { (buf.getShort(p + 2 * it).toInt() and 0xFFFF).toChar() }
        return String(chars)
    }

    private fun writeString(out: ByteArrayOutputStream, s: String, utf8: Boolean) {
        if (utf8) {
            val bytes = s.toByteArray(Charsets.UTF_8)
            writeLen8(out, s.length)
            writeLen8(out, bytes.size)
            out.write(bytes)
            out.write(0)
        } else {
            if (s.length > 0x7FFF) {
                val hi = (s.length ushr 16) or 0x8000
                out.write(hi and 0xFF); out.write(hi ushr 8)
                out.write(s.length and 0xFF); out.write((s.length ushr 8) and 0xFF)
            } else {
                out.write(s.length and 0xFF); out.write(s.length ushr 8)
            }
            for (c in s) { out.write(c.code and 0xFF); out.write(c.code ushr 8) }
            out.write(0); out.write(0)
        }
    }

    private fun writeLen8(out: ByteArrayOutputStream, n: Int) {
        if (n > 0x7F) { out.write((n ushr 8) or 0x80); out.write(n and 0xFF) } else out.write(n)
    }

    private fun buildPool(pool: Pool, forceUtf8: Boolean?): ByteArray {
        var flags = pool.flags and SORTED_FLAG.inv() // order may change meaning once strings are edited
        if (forceUtf8 == true) flags = flags or UTF8_FLAG
        if (forceUtf8 == false) flags = flags and UTF8_FLAG.inv()
        val utf8 = flags and UTF8_FLAG != 0
        val body = ByteArrayOutputStream()
        val offsets = IntArray(pool.strings.size)
        pool.strings.forEachIndexed { i, s -> offsets[i] = body.size(); writeString(body, s, utf8) }
        while (body.size() % 4 != 0) body.write(0)
        val styleCount = pool.styleOffsets.size
        val stringsStart = 28 + 4 * pool.strings.size + 4 * styleCount
        val stylesStart = if (styleCount > 0) stringsStart + body.size() else 0
        val total = stringsStart + body.size() + pool.styleData.size
        val bb = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(RES_STRING_POOL_TYPE.toShort()).putShort(28).putInt(total)
        bb.putInt(pool.strings.size).putInt(styleCount).putInt(flags).putInt(stringsStart).putInt(stylesStart)
        offsets.forEach { bb.putInt(it) }
        pool.styleOffsets.forEach { bb.putInt(it) }
        bb.put(body.toByteArray())
        bb.put(pool.styleData)
        return bb.array()
    }

    private fun u16(b: ByteBuffer, pos: Int) = b.getShort(pos).toInt() and 0xFFFF
}
