package com.evacqr.core.validation

/** CRC-16/CCITT-FALSE: poly 0x1021, init 0xFFFF, без отражений, xorout 0. Контроль: "123456789" -> 0x29B1. */
object Crc16 {
    fun compute(data: ByteArray, len: Int = data.size): Int {
        require(len in 0..data.size)
        var crc = 0xFFFF
        for (i in 0 until len) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return crc
    }
}
