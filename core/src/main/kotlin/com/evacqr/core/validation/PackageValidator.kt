package com.evacqr.core.validation

import com.evacqr.core.serialization.ErrorCategory
import com.evacqr.core.serialization.WirePackage
import com.evacqr.core.serialization.fail
import com.evacqr.domain.model.*

/**
 * Проверка модели (BINARY_FORMAT.md, п. 5, шаг 13): все нарушения это INVALID.
 * Возвращает доменную модель только если проверка полностью пройдена.
 */
internal object PackageValidator {
    fun validate(p: WirePackage): EvacqrPackage {
        fun bad(m: String): Nothing = fail(ErrorCategory.INVALID, m)
        val n = p.gridSize
        fun inGrid(pt: Pt) = pt.x < n && pt.y < n

        if (p.orientation > 7 || p.qrOrientation > 7) bad("orientation > 7")
        if (p.hasQr) {
            if (!inGrid(p.qr)) bad("QR point outside grid")
        } else if (p.qrId != 0 || p.qr.x != 0 || p.qr.y != 0 || p.qrOrientation != 0) {
            bad("QR fields must be zero when QR_PRESENT=0")
        }

        val walls = p.walls.map { w ->
            val min = if (w.line.closed) 3 else 2
            if (w.line.points.size < min || w.line.points.size > 257) bad("wall point count")
            if (w.line.points.any { !inGrid(it) }) bad("wall point outside grid")
            Wall(w.line, w.width, WallKind.fromCode(w.kind) ?: bad("wall kind"))
        }
        val openings = p.openings.map { o ->
            if (!inGrid(o.a) || !inGrid(o.b)) bad("opening outside grid")
            Opening(
                OpeningType.fromCode(o.type) ?: bad("opening type"),
                Swing.fromCode(o.swing) ?: bad("opening swing"),
                o.a, o.b,
            )
        }
        val exitIds = HashSet<Int>()
        val exits = p.exits.map { e ->
            if (!inGrid(e.pos)) bad("exit outside grid")
            val t = ExitType.fromCode(e.type)
            val a = Accessibility.fromCode(e.accessible)
            if (t == null || a == null) bad("exit type/accessible")
            if (!exitIds.add(e.id)) bad("duplicate exit id")
            Exit(e.id, e.pos, t, a)
        }
        val routeIds = HashSet<Int>()
        val routes = p.routes.map { r ->
            if (r.line.closed) bad("route is closed")
            if (r.line.points.size < 2 || r.line.points.size > 257) bad("route point count")
            if (r.line.points.any { !inGrid(it) }) bad("route point outside grid")
            val k = RouteKind.fromCode(r.kind) ?: bad("route kind")
            if (!routeIds.add(r.id)) bad("duplicate route id")
            if (r.toExit !in exitIds) bad("route references unknown exit")
            Route(r.id, r.toExit, k, r.priority, r.line)
        }

        return EvacqrPackage(
            floorId = p.floorId,
            qr = if (p.hasQr) QrPoint(p.qrId, p.qr, p.qrOrientation) else null,
            gridLog2 = p.gridLog2,
            planOrientation = p.orientation,
            scaleCm = p.scaleCm,
            floorLabel = p.label,
            walls = walls, openings = openings, exits = exits, routes = routes,
        )
    }
}
