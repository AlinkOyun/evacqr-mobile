import com.evacqr.core.serialization.CanonicalDump
import com.evacqr.core.serialization.ErrorCategory
import com.evacqr.core.serialization.EvacqrDecoder
import com.evacqr.core.serialization.EvacqrException
import com.evacqr.core.transport.Base64Url
import com.evacqr.core.transport.DeepLink
import com.evacqr.core.transport.DeepLinkException
import com.evacqr.core.transport.LinkPolicy
import com.evacqr.core.validation.Crc16
import com.evacqr.domain.geometry.DoorGeometry
import com.evacqr.domain.model.*
import com.evacqr.domain.usecase.Advice
import com.evacqr.domain.usecase.OpenEvacqrLink
import com.evacqr.domain.usecase.OpenResult
import java.io.File

/** Автономный прогон (без JUnit), пока в среде нет доступа к Maven. Те же проверки повторены в core/src/test. */
var pass = 0
var failed = 0
fun check(name: String, ok: Boolean, extra: String = "") {
    if (ok) pass++ else { failed++; println("FAIL  $name $extra") }
}

fun main(args: Array<String>) {
    val dir = File(args[0])
    val tv = File(dir.parentFile, "docs/TEST_VECTORS.md").readText()
    val expectedErr = Regex("## (N\\d+-[\\w-]+)\\n(?:.*\\n)*?- expected: `ERR:(\\w+)`").findAll(tv).associate { it.groupValues[1] to it.groupValues[2] }
    check("parsed 23 N expectations", expectedErr.size == 23, "got ${expectedErr.size}")

    // CRC
    check("crc16 check value", Crc16.compute("123456789".toByteArray()) == 0x29B1)

    // Положительные
    val policy = LinkPolicy("evac.example.com")
    val useCase = OpenEvacqrLink(policy)
    for (f in dir.listFiles()!!.filter { it.name.startsWith("V") && it.name.endsWith(".bin") }.sortedBy { it.name }) {
        val name = f.name.removeSuffix(".bin")
        val bytes = f.readBytes()
        when (name) {
            "V09-signed-flag" -> expectErr(name, bytes, "UNSUPPORTED")
            "V10-corrupted" -> expectErr(name, bytes, "CRC")
            else -> {
                val want = File(dir, "$name.canon.txt").readText()
                try {
                    val pkg = EvacqrDecoder.decode(bytes)
                    check("$name canonical", CanonicalDump.of(pkg) == want)
                } catch (e: EvacqrException) { check("$name decodes", false, "${e.category}: ${e.message}") }
                // сквозной путь: ссылка -> байты -> пакет
                val link = DeepLink.build(bytes, policy)
                check("$name link round trip", DeepLink.extractPackageBytes(link, policy).contentEquals(bytes))
                check("$name use case", useCase(link) is OpenResult.Success)
            }
        }
    }
    // Отрицательные
    for (f in dir.listFiles()!!.filter { it.name.startsWith("N") && it.name.endsWith(".bin") }.sortedBy { it.name }) {
        val name = f.name.removeSuffix(".bin")
        expectErr(name, f.readBytes(), expectedErr[name] ?: "?MISSING")
    }

    // Base64URL
    val rnd = java.util.Random(1)
    for (n in 0..200) {
        val b = ByteArray(n).also { rnd.nextBytes(it) }
        val s = Base64Url.encode(b)
        check("b64 rt $n", Base64Url.decode(s).contentEquals(b))
        check("b64 matches JDK $n", s == java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b))
    }
    for (bad in listOf("AA==", "A", "AAAAA", "AB", "AAA+", "AAA/", "AA A", "ААAA", "QQ.") ) {
        check("b64 rejects '$bad'", runCatching { Base64Url.decode(bad) }.isFailure)
    }
    check("b64 'QQ' ok", Base64Url.decode("QQ").contentEquals(byteArrayOf(0x41)))
    check("b64 'QR' non-canonical", runCatching { Base64Url.decode("QR") }.isFailure)

    // Ссылки
    val v02 = File(dir, "V02-one-qr.bin").readBytes()
    val d = Base64Url.encode(v02)
    val base = "https://evac.example.com/q?d=$d"
    fun linkBad(name: String, url: String) =
        check("link rejects $name", runCatching { DeepLink.extractPackageBytes(url, policy) }.exceptionOrNull() is DeepLinkException)
    check("link ok", DeepLink.extractPackageBytes(base, policy).contentEquals(v02))
    linkBad("http", base.replaceFirst("https", "http"))
    linkBad("host", base.replace("evac.example.com", "evil.example.com"))
    linkBad("host suffix", base.replace("evac.example.com", "evac.example.com.evil.io"))
    linkBad("userinfo", base.replace("//", "//evac.example.com@"))
    linkBad("port", base.replace("evac.example.com", "evac.example.com:8443"))
    linkBad("path", base.replace("/q?", "/x?"))
    linkBad("path prefix", base.replace("/q?", "/q/x?"))
    linkBad("extra param", "$base&x=1")
    linkBad("dup d", "$base&d=$d")
    linkBad("param first other", "https://evac.example.com/q?x=1&d=$d")
    linkBad("fragment", "$base#f")
    linkBad("padding", "$base=")
    linkBad("percent", base.replaceFirst(d.take(2), "%41" + d[1]))
    linkBad("empty", "https://evac.example.com/q?d=")
    linkBad("no query", "https://evac.example.com/q")
    linkBad("huge", "https://evac.example.com/q?d=" + "A".repeat(200_000))
    check("usecase null", (useCase(null) as OpenResult.Failure).advice == Advice.RESCAN)
    check("usecase garbage", useCase("not a url") is OpenResult.Failure)
    check("usecase CRC→RESCAN", (useCase(DeepLink.build(File(dir, "V10-corrupted.bin").readBytes(), policy)) as OpenResult.Failure).advice == Advice.RESCAN)
    check("usecase signed→UPDATE", (useCase(DeepLink.build(File(dir, "V09-signed-flag.bin").readBytes(), policy)) as OpenResult.Failure).advice == Advice.UPDATE_APP)
    check("usecase INVALID→ADMIN", (useCase(DeepLink.build(File(dir, "N19-duplicate-exit-id.bin").readBytes(), policy)) as OpenResult.Failure).advice == Advice.CONTACT_ADMIN)

    // Мутационный прогон: ни одно искажение не должно давать исключения, кроме EvacqrException (никаких падений)
    var mutations = 0
    for (f in dir.listFiles()!!.filter { it.name.startsWith("V") && it.name.endsWith(".bin") }) {
        val src = f.readBytes()
        for (i in src.indices) for (bit in 0..7) {
            val m = src.copyOf(); m[i] = (m[i].toInt() xor (1 shl bit)).toByte()
            mutations++
            try { EvacqrDecoder.decode(m) } catch (e: EvacqrException) { } catch (e: Throwable) { check("mutation ${f.name}[$i]^$bit", false, e.toString()) }
        }
        for (cut in 0 until src.size) {
            mutations++
            try { EvacqrDecoder.decode(src.copyOf(cut)) } catch (e: EvacqrException) { } catch (e: Throwable) { check("truncate ${f.name}@$cut", false, e.toString()) }
        }
    }
    // Мутации, которые обходят CRC (пересчитываем CRC): ищем краши в разборе секций
    for (f in dir.listFiles()!!.filter { it.name.startsWith("V") && it.name.endsWith(".bin") }) {
        val src = f.readBytes()
        for (i in 11 until src.size - 2) for (bit in 0..7) {
            val m = src.copyOf(); m[i] = (m[i].toInt() xor (1 shl bit)).toByte()
            val c = Crc16.compute(m, m.size - 2); m[m.size - 2] = (c shr 8).toByte(); m[m.size - 1] = c.toByte()
            mutations++
            try { EvacqrDecoder.decode(m) } catch (e: EvacqrException) { } catch (e: Throwable) { check("crc-fixed mutation ${f.name}[$i]^$bit", false, e.toString()) }
        }
    }
    println("mutations run: $mutations")

    // Геометрия дверей
    fun open(t: OpeningType, s: Swing, ax: Int, ay: Int, bx: Int, by: Int) = Opening(t, s, Pt(ax, ay), Pt(bx, by))
    run {
        val l = DoorGeometry.leaves(open(OpeningType.DOOR, Swing.LEFT, 0, 0, 10, 0)).single()   // A→B вправо, влево = вверх
        check("door left open end", l.openEndX == 0.0 && l.openEndY == -10.0, "$l")
        check("door left sweep", l.arcSweepDeg == -90.0 && l.arcStartDeg == 0.0, "$l")
        val r = DoorGeometry.leaves(open(OpeningType.DOOR, Swing.RIGHT, 0, 0, 10, 0)).single()
        check("door right open end", r.openEndX == 0.0 && r.openEndY == 10.0 && r.arcSweepDeg == 90.0, "$r")
        val dd = DoorGeometry.leaves(open(OpeningType.DOUBLE, Swing.LEFT, 0, 0, 10, 0))
        check("double has 2 leaves", dd.size == 2)
        check("double both open up", dd.all { it.openEndY < 0.0 } && dd[0].openEndX == 0.0 && dd[1].openEndX == 10.0, "$dd")
        check("double B-leaf sweep", ((dd[1].arcStartDeg % 360.0) + 360.0) % 360.0 == 180.0 && dd[1].arcSweepDeg == 90.0, "${dd[1]}")
        // дуга должна заканчиваться в открытой позиции: start+sweep == угол нормали
        for (leaf in listOf(l, r) + dd) {
            val end = Math.toRadians(leaf.arcStartDeg + leaf.arcSweepDeg)
            val ex = leaf.hingeX + leaf.radius * Math.cos(end); val ey = leaf.hingeY + leaf.radius * Math.sin(end)
            check("arc end == open end", Math.abs(ex - leaf.openEndX) < 1e-9 && Math.abs(ey - leaf.openEndY) < 1e-9, "$leaf")
        }
        check("gap no leaves", DoorGeometry.leaves(open(OpeningType.GAP, Swing.NONE, 0, 0, 10, 0)).isEmpty())
        check("sliding no leaves", DoorGeometry.leaves(open(OpeningType.SLIDING, Swing.LEFT, 0, 0, 10, 0)).isEmpty())
    }

    // Выбор маршрутов
    run {
        val v = EvacqrDecoder.decode(File(dir, "V06-all.bin").readBytes())
        val normal = com.evacqr.domain.usecase.RoutePresentation.visible(v, false)
        check("normal mode hides accessible", normal.none { it.kind == RouteKind.ACCESSIBLE })
        check("main first", normal.isEmpty() || normal.first().kind == RouteKind.MAIN || normal.none { it.kind == RouteKind.MAIN })
        val acc = com.evacqr.domain.usecase.RoutePresentation.visible(v, true)
        val exits = v.exits.associateBy { it.id }
        check("accessible mode only YES exits", acc.all { it.kind == RouteKind.ACCESSIBLE && exits[it.toExit]!!.accessible == Accessibility.YES })
        println("V06: routes=${v.routes.size} normal=${normal.size} accessible=${acc.size}")
    }
    println("passed=$pass failed=$failed")
    if (failed > 0) kotlin.system.exitProcess(1)
}

fun expectErr(name: String, bytes: ByteArray, want: String) {
    val got = try { EvacqrDecoder.decode(bytes); "OK" } catch (e: EvacqrException) { e.category.name }
    check("$name -> ERR:$want", got == want, "got $got")
}
