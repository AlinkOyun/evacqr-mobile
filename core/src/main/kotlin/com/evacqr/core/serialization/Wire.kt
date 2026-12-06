package com.evacqr.core.serialization

import com.evacqr.domain.model.Polyline
import com.evacqr.domain.model.Pt

/**
 * Результат разбора до проверки модели: перечисления ещё сырые целые.
 * Разделение нужно, чтобы ошибки FORMAT в любой секции имели приоритет над INVALID (BINARY_FORMAT.md, п. 5).
 */
internal class WireWall(val line: Polyline, val width: Int, val kind: Int)
internal class WireOpening(val type: Int, val swing: Int, val a: Pt, val b: Pt)
internal class WireExit(val id: Int, val pos: Pt, val type: Int, val accessible: Int)
internal class WireRoute(val id: Int, val toExit: Int, val kind: Int, val priority: Int, val line: Polyline)

internal class WirePackage(
    val floorId: Int,
    val hasQr: Boolean,
    val qrId: Int,
    val qr: Pt,
    val qrOrientation: Int,
    val gridLog2: Int,
    val orientation: Int,
    val scaleCm: Int,
    val label: String,
    val walls: List<WireWall>,
    val openings: List<WireOpening>,
    val exits: List<WireExit>,
    val routes: List<WireRoute>,
) {
    val gridSize: Int get() = 1 shl gridLog2
}
