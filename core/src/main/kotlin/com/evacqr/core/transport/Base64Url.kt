package com.evacqr.core.transport

/**
 * Строгий Base64URL (RFC 4648 §5) без паддинга. Свой код, а не java.util.Base64/android.util.Base64,
 * потому что спецификация требует отклонять '=', символы вне алфавита и ненулевые лишние биты.
 */
object Base64Url {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val REV = IntArray(128) { -1 }.also { t -> ALPHABET.forEachIndexed { i, c -> t[c.code] = i } }

    fun isAlphabetChar(c: Char) = c.code < 128 && REV[c.code] >= 0

    fun encode(data: ByteArray): String {
        val sb = StringBuilder((data.size * 4 + 2) / 3)
        var i = 0
        while (i + 2 < data.size) {
            val v = ((data[i].toInt() and 0xFF) shl 16) or ((data[i + 1].toInt() and 0xFF) shl 8) or (data[i + 2].toInt() and 0xFF)
            sb.append(ALPHABET[v shr 18]).append(ALPHABET[(v shr 12) and 63]).append(ALPHABET[(v shr 6) and 63]).append(ALPHABET[v and 63])
            i += 3
        }
        when (data.size - i) {
            1 -> {
                val v = (data[i].toInt() and 0xFF) shl 16
                sb.append(ALPHABET[v shr 18]).append(ALPHABET[(v shr 12) and 63])
            }
            2 -> {
                val v = ((data[i].toInt() and 0xFF) shl 16) or ((data[i + 1].toInt() and 0xFF) shl 8)
                sb.append(ALPHABET[v shr 18]).append(ALPHABET[(v shr 12) and 63]).append(ALPHABET[(v shr 6) and 63])
            }
        }
        return sb.toString()
    }

    /** @throws IllegalArgumentException при любом нарушении канонической формы */
    fun decode(s: String): ByteArray {
        require(s.length % 4 != 1) { "invalid length" }
        val out = ByteArray(s.length * 3 / 4)
        var o = 0
        var acc = 0
        var bits = 0
        for (ch in s) {
            val v = if (ch.code < 128) REV[ch.code] else -1
            require(v >= 0) { "character outside Base64URL alphabet" }
            acc = (acc shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out[o++] = ((acc shr bits) and 0xFF).toByte()
                acc = acc and ((1 shl bits) - 1)
            }
        }
        require(acc == 0) { "non-zero trailing bits" }
        check(o == out.size)
        return out
    }
}
