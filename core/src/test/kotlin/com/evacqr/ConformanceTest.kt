package com.evacqr

import com.evacqr.core.serialization.CanonicalDump
import com.evacqr.core.serialization.EvacqrDecoder
import com.evacqr.core.serialization.EvacqrException
import com.evacqr.core.transport.DeepLink
import com.evacqr.core.transport.LinkPolicy
import com.evacqr.core.validation.Crc16
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConformanceTest {
    private val dir = File(System.getProperty("evacqr.examples") ?: "spec/examples")
    private val policy = LinkPolicy("evac.example.com")

    private fun err(bytes: ByteArray) = try { EvacqrDecoder.decode(bytes); "OK" } catch (e: EvacqrException) { e.category.name }

    @Test fun crcCheckValue() = assertEquals(0x29B1, Crc16.compute("123456789".toByteArray()))

    @Test fun positiveVectorsMatchCanonicalDump() {
        val files = dir.listFiles { f -> f.name.matches(Regex("V0[1-8]-.*\\.bin")) }!!.sortedBy { it.name }
        assertEquals(8, files.size)
        for (f in files) {
            val want = File(dir, f.name.removeSuffix(".bin") + ".canon.txt").readText()
            assertEquals(want, CanonicalDump.of(EvacqrDecoder.decode(f.readBytes())), f.name)
            val link = DeepLink.build(f.readBytes(), policy)
            assertContentEquals(f.readBytes(), DeepLink.extractPackageBytes(link, policy), f.name)
        }
    }

    @Test fun signedAndCorruptedAreRejected() {
        assertEquals("UNSUPPORTED", err(File(dir, "V09-signed-flag.bin").readBytes()))
        assertEquals("CRC", err(File(dir, "V10-corrupted.bin").readBytes()))
    }

    @Test fun negativeVectorsGiveExpectedCategory() {
        val tv = File(dir.parentFile, "docs/TEST_VECTORS.md").readText()
        val want = Regex("## (N\\d+-[\\w-]+)\\n(?:.*\\n)*?- expected: `ERR:(\\w+)`").findAll(tv).associate { it.groupValues[1] to it.groupValues[2] }
        assertEquals(23, want.size)
        for ((name, cat) in want) assertEquals(cat, err(File(dir, "$name.bin").readBytes()), name)
    }

    @Test fun bitFlipsNeverCrashDecoder() {
        val src = File(dir, "V06-all.bin").readBytes()
        for (i in src.indices) for (b in 0..7) {
            val m = src.copyOf(); m[i] = (m[i].toInt() xor (1 shl b)).toByte()
            val c = Crc16.compute(m, m.size - 2); m[m.size - 2] = (c shr 8).toByte(); m[m.size - 1] = c.toByte()
            try { EvacqrDecoder.decode(m) } catch (e: EvacqrException) { assertTrue(true) }
        }
    }
}
