package com.evacqr.android.feature.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.evacqr.domain.model.Pt
import kotlin.math.min

/**
 * Преобразование сетки в пиксели (spec/docs/COORDINATE_SYSTEM.md):
 *   px = ox + (x + 0.5) * cell,  cell = S / N,  S = min(W, H).
 * Плюс масштабирование пальцами: итоговая точка = базовая * zoom + pan.
 */
class MapTransform(canvas: Size, val gridSize: Int, val zoom: Float, val pan: Offset) {
    val side: Float = min(canvas.width, canvas.height)
    private val ox = (canvas.width - side) / 2f
    private val oy = (canvas.height - side) / 2f
    private val baseCell = side / gridSize
    /** Размер ячейки на экране с учётом масштаба. */
    val cell: Float = baseCell * zoom

    fun px(x: Double, y: Double) = Offset(
        (ox + (x + 0.5).toFloat() * baseCell) * zoom + pan.x,
        (oy + (y + 0.5).toFloat() * baseCell) * zoom + pan.y,
    )
    fun px(p: Pt) = px(p.x.toDouble(), p.y.toDouble())

    /** Прямоугольник всей сетки (границы ячеек). */
    fun planTopLeft() = Offset(ox * zoom + pan.x, oy * zoom + pan.y)
    fun planSize() = Size(side * zoom, side * zoom)
}
