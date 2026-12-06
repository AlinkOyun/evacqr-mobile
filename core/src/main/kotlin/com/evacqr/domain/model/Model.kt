package com.evacqr.domain.model

import kotlin.math.hypot

/** Точка в координатах сетки: центр ячейки (x, y). X вправо, Y вниз. */
data class Pt(val x: Int, val y: Int)

data class Polyline(val points: List<Pt>, val closed: Boolean)

enum class WallKind(val code: Int) {
    SOLID(0), OUTER(1), PARTITION(2);
    companion object { fun fromCode(c: Int): WallKind? = entries.firstOrNull { it.code == c } }
}

enum class OpeningType(val code: Int) {
    GAP(0), DOOR(1), DOUBLE(2), SLIDING(3), FIRE(4);
    companion object { fun fromCode(c: Int): OpeningType? = entries.firstOrNull { it.code == c } }
}

enum class Swing(val code: Int) {
    NONE(0), LEFT(1), RIGHT(2);
    companion object { fun fromCode(c: Int): Swing? = entries.firstOrNull { it.code == c } }
}

enum class ExitType(val code: Int) {
    OUTSIDE(0), EMERGENCY(1), STAIRS(2), REFUGE(3);
    companion object { fun fromCode(c: Int): ExitType? = entries.firstOrNull { it.code == c } }
}

enum class Accessibility(val code: Int) {
    UNKNOWN(0), YES(1), NO(2);
    companion object { fun fromCode(c: Int): Accessibility? = entries.firstOrNull { it.code == c } }
}

enum class RouteKind(val code: Int) {
    MAIN(0), ALTERNATE(1), ACCESSIBLE(2);
    companion object { fun fromCode(c: Int): RouteKind? = entries.firstOrNull { it.code == c } }
}

/** [width] в единицах 1/4 ячейки; 0 = толщина по умолчанию на стороне приложения. */
data class Wall(val line: Polyline, val width: Int, val kind: WallKind)

data class Opening(val type: OpeningType, val swing: Swing, val a: Pt, val b: Pt)

data class Exit(val id: Int, val pos: Pt, val type: ExitType, val accessible: Accessibility)

/** Готовая полилиния от QR-точки до выхода. Приложение маршруты не вычисляет. */
data class Route(
    val id: Int,
    val toExit: Int,
    val kind: RouteKind,
    /** 0 = высший приоритет */
    val priority: Int,
    val line: Polyline,
) {
    /** Длина в ячейках. */
    fun lengthCells(): Double =
        line.points.zipWithNext { p, q -> hypot((q.x - p.x).toDouble(), (q.y - p.y).toDouble()) }.sum()
}

/** [orientation]: направление взгляда сканирующего, шаги по 45° по часовой от «вверх по плану». */
data class QrPoint(val id: Int, val pos: Pt, val orientation: Int)

/** Один этаж и одна QR-точка. Создаётся только после успешной проверки. */
data class EvacqrPackage(
    val floorId: Int,
    val qr: QrPoint?,
    val gridLog2: Int,
    /** Азимут «верха плана» в шагах по 45° по часовой от севера. */
    val planOrientation: Int,
    /** Сантиметров в ячейке; 0 = неизвестно. */
    val scaleCm: Int,
    val floorLabel: String,
    val walls: List<Wall>,
    val openings: List<Opening>,
    val exits: List<Exit>,
    val routes: List<Route>,
) {
    val gridSize: Int get() = 1 shl gridLog2

    /** Приблизительная длина маршрута в метрах или null, если масштаб неизвестен. */
    fun routeLengthMeters(r: Route): Double? =
        if (scaleCm > 0) r.lengthCells() * scaleCm / 100.0 else null
}
