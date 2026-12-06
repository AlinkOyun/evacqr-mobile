package com.evacqr.core.serialization

import com.evacqr.domain.model.EvacqrPackage
import com.evacqr.domain.model.Polyline

/** Язык-независимый дамп из spec/docs/TEST_VECTORS.md; нужен для сверки с эталоном. */
object CanonicalDump {
    private fun hex(s: String) = s.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    private fun pts(l: Polyline) = l.points.joinToString(";") { "${it.x},${it.y}" }

    fun of(p: EvacqrPackage): String = buildString {
        append("EVACQR-CANON 1\n")
        append("floor_id=${p.floorId}\n")
        val q = p.qr
        append("qr=${if (q != null) 1 else 0} id=${q?.id ?: 0} pos=${q?.pos?.x ?: 0},${q?.pos?.y ?: 0} orientation=${q?.orientation ?: 0}\n")
        append("grid_log2=${p.gridLog2} orientation=${p.planOrientation} scale_cm=${p.scaleCm} label_hex=${hex(p.floorLabel)}\n")
        append("walls=${p.walls.size}\n")
        for (w in p.walls) append("wall kind=${w.kind.code} width=${w.width} closed=${if (w.line.closed) 1 else 0} pts=${pts(w.line)}\n")
        append("openings=${p.openings.size}\n")
        for (o in p.openings) append("opening type=${o.type.code} swing=${o.swing.code} a=${o.a.x},${o.a.y} b=${o.b.x},${o.b.y}\n")
        append("exits=${p.exits.size}\n")
        for (e in p.exits) append("exit id=${e.id} pos=${e.pos.x},${e.pos.y} type=${e.type.code} accessible=${e.accessible.code}\n")
        append("routes=${p.routes.size}\n")
        for (r in p.routes) append("route id=${r.id} to=${r.toExit} kind=${r.kind.code} priority=${r.priority} pts=${pts(r.line)}\n")
    }
}
