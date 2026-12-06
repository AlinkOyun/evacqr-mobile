package com.evacqr.core.serialization

import com.evacqr.core.validation.Crc16
import com.evacqr.core.validation.PackageValidator
import com.evacqr.domain.model.EvacqrPackage
import com.evacqr.domain.model.Polyline
import com.evacqr.domain.model.Pt
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Декодер пакета EVACQR v1.0 (spec/docs/BINARY_FORMAT.md). Чистая JVM, без зависимостей от Android.
 * Любая ошибка = [EvacqrException]; частично разобранный план не возвращается никогда.
 */
object EvacqrDecoder {
    const val HEADER_SIZE = 11
    const val CRC_SIZE = 2
    const val MAX_BODY = 16384
    const val MAX_OBJECTS = 1000
    /** 11 + 65535 + 2 */
    const val MAX_PACKAGE = HEADER_SIZE + 65535 + CRC_SIZE

    private const val SEC_META = 0x81
    private const val SEC_WALLS = 0x82
    private const val SEC_OPENINGS = 0x83
    private const val SEC_EXITS = 0x84
    private const val SEC_ROUTES = 0x85

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF

    fun decode(data: ByteArray): EvacqrPackage {
        if (data.size < HEADER_SIZE + CRC_SIZE) fail(ErrorCategory.FORMAT, "too short")
        if (u8(data, 0) != 0x45 || u8(data, 1) != 0x51) fail(ErrorCategory.MAGIC, "bad magic")
        if ((u8(data, 2) shr 4) != 1) fail(ErrorCategory.VERSION, "unsupported major version")
        val flags = u8(data, 3)
        if (flags and 0xF8 != 0) fail(ErrorCategory.FORMAT, "reserved flag bits set")
        if (flags and 0x01 != 0) fail(ErrorCategory.UNSUPPORTED, "signed packages are not supported in v1.0")
        if (u8(data, 5) != 0) fail(ErrorCategory.FORMAT, "key_id must be 0")
        val bodyLen = (u8(data, 8) shl 8) or u8(data, 9)
        if (data.size != HEADER_SIZE + bodyLen + CRC_SIZE) fail(ErrorCategory.FORMAT, "length mismatch")
        val crcPos = data.size - CRC_SIZE
        val stored = (u8(data, crcPos) shl 8) or u8(data, crcPos + 1)
        if (Crc16.compute(data, crcPos) != stored) fail(ErrorCategory.CRC, "CRC mismatch")

        val hasQr = flags and 0x04 != 0
        var body = data.copyOfRange(HEADER_SIZE, crcPos)
        body = if (flags and 0x02 != 0) inflate(body) else {
            if (body.size > MAX_BODY) fail(ErrorCategory.FORMAT, "body too large")
            body
        }

        val secs = splitSections(body)
        val meta = secs[SEC_META] ?: fail(ErrorCategory.FORMAT, "METADATA missing")
        if (meta.size < 4) fail(ErrorCategory.FORMAT, "METADATA too short")
        val g = u8(meta, 0)
        val orientation = u8(meta, 1)
        val qrOrientation = u8(meta, 2)
        if (g !in 6..8) fail(ErrorCategory.INVALID, "grid_log2 not in 6..8")
        val sc = varint(meta, 3)
        val rest = meta.copyOfRange(3 + sc.second, meta.size)
        if (rest.isEmpty() || rest.size != 1 + u8(rest, 0)) fail(ErrorCategory.FORMAT, "METADATA label length")
        val label = strictUtf8(rest.copyOfRange(1, rest.size))

        val walls = secs[SEC_WALLS]?.let { s ->
            items(s) { r -> val w = r.read(4); val k = r.read(2); WireWall(readPolyline(r, g), w, k) }
        } ?: emptyList()
        val openings = secs[SEC_OPENINGS]?.let { s ->
            items(s) { r ->
                val t = r.read(3); val sw = r.read(2)
                val ax = r.read(g); val ay = r.read(g); val bx = r.read(g); val by = r.read(g)
                WireOpening(t, sw, Pt(ax, ay), Pt(bx, by))
            }
        } ?: emptyList()
        val exits = secs[SEC_EXITS]?.let { s ->
            items(s) { r ->
                val id = r.read(8); val x = r.read(g); val y = r.read(g)
                val t = r.read(3); val a = r.read(2)
                WireExit(id, Pt(x, y), t, a)
            }
        } ?: emptyList()
        val routes = secs[SEC_ROUTES]?.let { s ->
            items(s) { r ->
                val id = r.read(8); val to = r.read(8); val k = r.read(2); val p = r.read(4)
                WireRoute(id, to, k, p, readPolyline(r, g))
            }
        } ?: emptyList()

        val wire = WirePackage(
            floorId = u8(data, 4), hasQr = hasQr, qrId = u8(data, 10), qr = Pt(u8(data, 6), u8(data, 7)),
            qrOrientation = qrOrientation, gridLog2 = g, orientation = orientation, scaleCm = sc.first,
            label = label, walls = walls, openings = openings, exits = exits, routes = routes,
        )
        return PackageValidator.validate(wire)
    }

    private fun splitSections(body: ByteArray): Map<Int, ByteArray> {
        val secs = HashMap<Int, ByteArray>()
        var pos = 0
        while (pos < body.size) {
            val type = u8(body, pos++)
            val (len, n) = varint(body, pos)
            pos += n
            if (len > body.size - pos) fail(ErrorCategory.FORMAT, "section overruns body")
            val payload = body.copyOfRange(pos, pos + len)
            pos += len
            when (type) {
                SEC_META, SEC_WALLS, SEC_OPENINGS, SEC_EXITS, SEC_ROUTES -> {
                    if (secs.containsKey(type)) fail(ErrorCategory.FORMAT, "duplicate section")
                    secs[type] = payload
                }
                else -> if (type and 0x80 != 0) fail(ErrorCategory.UNKNOWN_SECTION, "unknown critical section 0x%02x".format(type))
                // неизвестная некритическая секция пропускается
            }
        }
        return secs
    }

    /** Канонический unsigned LEB128, не более 3 байт. Возвращает (значение, число байт). */
    private fun varint(b: ByteArray, off: Int): Pair<Int, Int> {
        var v = 0
        for (i in 0 until 3) {
            if (off + i >= b.size) fail(ErrorCategory.FORMAT, "truncated varint")
            val c = u8(b, off + i)
            v = v or ((c and 0x7F) shl (7 * i))
            if (c and 0x80 == 0) {
                if (i > 0 && c == 0) fail(ErrorCategory.FORMAT, "non-canonical varint")
                return v to (i + 1)
            }
        }
        fail(ErrorCategory.FORMAT, "varint too long")
    }

    private fun inflate(src: ByteArray): ByteArray {
        val inf = Inflater(true) // raw DEFLATE
        try {
            inf.setInput(src)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inf.finished()) {
                val n = try {
                    inf.inflate(buf)
                } catch (e: DataFormatException) {
                    fail(ErrorCategory.DECOMPRESS, "bad DEFLATE data")
                }
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) fail(ErrorCategory.DECOMPRESS, "truncated DEFLATE data")
                out.write(buf, 0, n)
                if (out.size() > MAX_BODY) fail(ErrorCategory.DECOMPRESS, "output exceeds $MAX_BODY bytes")
            }
            if (inf.remaining != 0) fail(ErrorCategory.DECOMPRESS, "trailing bytes after DEFLATE stream")
            return out.toByteArray()
        } finally {
            inf.end()
        }
    }

    private fun zigzag(z: Int) = (z ushr 1) xor -(z and 1)

    private fun readPolyline(r: BitReader, g: Int): Polyline {
        val closed = r.read(1) == 1
        val delta = r.read(1) == 1
        val n = r.read(8) + 2
        if (closed && n < 3) fail(ErrorCategory.FORMAT, "closed polyline with $n points")
        val pts = ArrayList<Pt>(n)
        if (!delta) {
            repeat(n) { val x = r.read(g); val y = r.read(g); pts.add(Pt(x, y)) }
        } else {
            val b = r.read(3) + 2
            var x = r.read(g)
            var y = r.read(g)
            pts.add(Pt(x, y))
            val limit = 1 shl g
            for (i in 1 until n) {
                x += zigzag(r.read(b))
                y += zigzag(r.read(b))
                if (x < 0 || y < 0 || x >= limit || y >= limit) fail(ErrorCategory.FORMAT, "delta leaves grid")
                pts.add(Pt(x, y))
            }
        }
        return Polyline(pts, closed)
    }

    private fun <T> items(sec: ByteArray, item: (BitReader) -> T): List<T> {
        val (count, used) = varint(sec, 0)
        if (count > MAX_OBJECTS) fail(ErrorCategory.FORMAT, "object count $count > $MAX_OBJECTS")
        val r = BitReader(sec.copyOfRange(used, sec.size))
        val out = ArrayList<T>(count)
        repeat(count) { out.add(item(r)) }
        r.finish()
        return out
    }

    private fun strictUtf8(b: ByteArray): String {
        val dec = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            dec.decode(ByteBuffer.wrap(b)).toString()
        } catch (e: CharacterCodingException) {
            fail(ErrorCategory.FORMAT, "label is not valid UTF-8")
        }
    }
}
