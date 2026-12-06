package com.evacqr.domain.geometry

import com.evacqr.domain.model.Opening
import com.evacqr.domain.model.OpeningType
import com.evacqr.domain.model.Swing
import kotlin.math.atan2
import kotlin.math.hypot

/** Створка в координатах сетки. Углы в градусах в системе экрана (Y вниз, положительный угол по часовой). */
data class Leaf(
    val hingeX: Double, val hingeY: Double,
    val closedEndX: Double, val closedEndY: Double,
    val openEndX: Double, val openEndY: Double,
    val radius: Double,
    val arcStartDeg: Double,
    /** −90 или +90 */
    val arcSweepDeg: Double,
)

/**
 * Геометрия створок по spec/docs/GEOMETRY_MODEL.md.
 * Для d = (dx, dy): влево = (dy, −dx), вправо = (−dy, dx); шарнир одиночной двери в A,
 * у двойной шарниры в A и B, каждая створка доходит до середины отрезка.
 * Пункт «шарнир в A» в спецификации помечен как предложение, ожидающее подтверждения заказчика.
 */
object DoorGeometry {
    fun leaves(o: Opening): List<Leaf> {
        if (o.swing == Swing.NONE) return emptyList()
        return when (o.type) {
            OpeningType.DOOR, OpeningType.FIRE -> listOf(leaf(o, fromA = true, half = false))
            OpeningType.DOUBLE -> listOf(leaf(o, fromA = true, half = true), leaf(o, fromA = false, half = true))
            OpeningType.GAP, OpeningType.SLIDING -> emptyList()
        }
    }

    private fun leaf(o: Opening, fromA: Boolean, half: Boolean): Leaf {
        val dx = (o.b.x - o.a.x).toDouble()
        val dy = (o.b.y - o.a.y).toDouble()
        val len = hypot(dx, dy)
        val left = o.swing == Swing.LEFT
        // нормаль раскрытия относительно A→B (одна для обеих створок)
        val nx = if (left) dy else -dy
        val ny = if (left) -dx else dx
        val r = if (half) len / 2 else len
        val hx = (if (fromA) o.a.x else o.b.x).toDouble()
        val hy = (if (fromA) o.a.y else o.b.y).toDouble()
        val ux = (if (fromA) dx else -dx) / len   // направление закрытой створки от шарнира
        val uy = (if (fromA) dy else -dy) / len
        val closedAngle = Math.toDegrees(atan2(uy, ux))
        // поворот на ±90° от закрытого положения в сторону нормали
        val sweep = run {
            val cross = ux * ny - uy * nx   // >0: нормаль по часовой от u в экранной системе
            if (cross > 0) 90.0 else -90.0
        }
        val nLen = hypot(nx, ny)
        return Leaf(
            hingeX = hx, hingeY = hy,
            closedEndX = hx + ux * r, closedEndY = hy + uy * r,
            openEndX = hx + nx / nLen * r, openEndY = hy + ny / nLen * r,
            radius = r, arcStartDeg = closedAngle, arcSweepDeg = sweep,
        )
    }
}
