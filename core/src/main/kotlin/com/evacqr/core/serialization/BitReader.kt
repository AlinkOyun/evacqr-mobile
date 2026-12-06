package com.evacqr.core.serialization

/** Побитовое чтение MSB-first: первый бит это бит 7 байта. */
internal class BitReader(private val d: ByteArray) {
    private var pos = 0

    fun read(n: Int): Int {
        require(n in 0..24)
        if (pos + n > d.size * 8) fail(ErrorCategory.FORMAT, "unexpected end of section")
        var v = 0
        repeat(n) {
            val bit = ((d[pos ushr 3].toInt() and 0xFF) shr (7 - (pos and 7))) and 1
            v = (v shl 1) or bit
            pos++
        }
        return v
    }

    /** После последнего объекта допустим только нулевой padding короче байта. */
    fun finish() {
        val rem = d.size * 8 - pos
        if (rem >= 8) fail(ErrorCategory.FORMAT, "extra bytes after last object")
        repeat(rem) { if (read(1) != 0) fail(ErrorCategory.FORMAT, "non-zero padding") }
    }
}
