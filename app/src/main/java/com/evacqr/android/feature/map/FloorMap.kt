package com.evacqr.android.feature.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evacqr.android.feature.navigation.RouteStyle
import com.evacqr.domain.geometry.DoorGeometry
import com.evacqr.domain.model.*
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private val PlanBg = Color.White
private val WallColor = Color(0xFF1A1A1A)
private val QrColor = Color(0xFF0D47A1)
private val ExitColor = Color(0xFF00522B)

/**
 * План этажа. Рисует только уже проверенный [EvacqrPackage].
 * [routes] приходят отфильтрованными (RoutePresentation), [selectedRouteId] выделяется.
 */
@Composable
fun FloorMap(
    pkg: EvacqrPackage,
    routes: List<Route>,
    selectedRouteId: Int?,
    exitLabel: (ExitType) -> String,
    youAreHere: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    var zoom by remember(pkg) { mutableFloatStateOf(1f) }
    var pan by remember(pkg) { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier
            .fillMaxSize()
            .semantics { contentDescription = description }
            .pointerInput(pkg) {
                detectTransformGestures { centroid, panChange, zoomChange, _ ->
                    val newZoom = (zoom * zoomChange).coerceIn(1f, 8f)
                    val k = newZoom / zoom
                    // точка под пальцами остаётся на месте
                    var p = Offset(centroid.x - (centroid.x - pan.x) * k, centroid.y - (centroid.y - pan.y) * k) + panChange
                    // карта не уходит за край экрана
                    p = Offset(
                        p.x.coerceIn(size.width * (1f - newZoom), 0f),
                        p.y.coerceIn(size.height * (1f - newZoom), 0f),
                    )
                    zoom = newZoom
                    pan = p
                }
            },
    ) {
        val tf = MapTransform(size, pkg.gridSize, zoom, pan)
        drawRect(Color(0xFFE6E6E6)) // фон вне плана
        drawRect(PlanBg, tf.planTopLeft(), tf.planSize())
        drawWalls(pkg, tf)
        drawOpenings(pkg, tf)
        drawRoutes(pkg, routes, selectedRouteId, tf)
        drawExits(pkg, tf, measurer, exitLabel, routes.firstOrNull { it.id == selectedRouteId }?.toExit)
        pkg.qr?.let { drawQr(it, tf, measurer, youAreHere) }
        drawNorth(pkg.planOrientation, size)
    }
}

/** Толщина стены в пикселях: width в 1/4 ячейки; 0 = по умолчанию на стороне приложения. */
private fun wallPx(width: Int, tf: MapTransform): Float {
    val cells = if (width == 0) 0.6f else width / 4f
    return max(cells * tf.cell, 3f)
}

private fun DrawScope.drawWalls(pkg: EvacqrPackage, tf: MapTransform) {
    for (w in pkg.walls) {
        val path = Path()
        w.line.points.forEachIndexed { i, p -> val o = tf.px(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        if (w.line.closed) path.close()
        val base = wallPx(w.width, tf)
        val width = when (w.kind) {
            WallKind.OUTER -> base * 1.5f
            WallKind.PARTITION -> base * 0.7f
            WallKind.SOLID -> base
        }
        drawPath(path, WallColor, style = Stroke(width = width, cap = StrokeCap.Square, join = StrokeJoin.Miter))
    }
}

private fun DrawScope.drawOpenings(pkg: EvacqrPackage, tf: MapTransform) {
    val maxWall = pkg.walls.maxOfOrNull { wallPx(it.width, tf) * if (it.kind == WallKind.OUTER) 1.5f else 1f } ?: 3f
    for (o in pkg.openings) {
        val a = tf.px(o.a)
        val b = tf.px(o.b)
        // 1. стереть стену вдоль A→B (с запасом по толщине)
        drawLine(PlanBg, a, b, strokeWidth = maxWall * 1.6f, cap = StrokeCap.Butt)
        // 2. символ
        val thin = max(tf.cell * 0.25f, 2f)
        when (o.type) {
            OpeningType.GAP -> Unit
            OpeningType.SLIDING -> drawLine(WallColor, a, b, strokeWidth = thin, pathEffect = PathEffect.dashPathEffect(floatArrayOf(thin * 3, thin * 2)))
            OpeningType.DOOR, OpeningType.DOUBLE, OpeningType.FIRE -> {
                val leafColor = if (o.type == OpeningType.FIRE) Color(0xFFC62828) else WallColor
                if (o.swing == Swing.NONE) {
                    drawLine(leafColor, a, b, strokeWidth = thin)
                } else for (leaf in DoorGeometry.leaves(o)) {
                    val h = tf.px(leaf.hingeX, leaf.hingeY)
                    val ce = tf.px(leaf.closedEndX, leaf.closedEndY)
                    drawLine(leafColor, h, ce, strokeWidth = thin * 1.4f)   // створка в закрытом положении
                    val r = leaf.radius.toFloat() * tf.cell
                    drawArc(                                                  // дуга раскрытия
                        color = leafColor, startAngle = leaf.arcStartDeg.toFloat(), sweepAngle = leaf.arcSweepDeg.toFloat(),
                        useCenter = false, topLeft = Offset(h.x - r, h.y - r), size = Size(2 * r, 2 * r),
                        style = Stroke(width = thin * 0.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(thin * 2, thin * 2))),
                    )
                }
                if (o.type == OpeningType.FIRE) drawCircle(leafColor, radius = thin * 1.6f, center = Offset((a.x + b.x) / 2, (a.y + b.y) / 2))
            }
        }
    }
}

private fun DrawScope.drawRoutes(pkg: EvacqrPackage, routes: List<Route>, selectedId: Int?, tf: MapTransform) {
    // невыбранные снизу, выбранный сверху
    val ordered = routes.sortedBy { it.id == selectedId }
    for (r in ordered) {
        val selected = r.id == selectedId
        val style = RouteStyle.of(r.kind)
        val path = Path()
        r.line.points.forEachIndexed { i, p -> val o = tf.px(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        val w = if (selected) dpx(7) else dpx(4)
        // светлая подложка отделяет линию от стен
        drawPath(path, Color.White.copy(alpha = if (selected) 1f else 0.8f), style = Stroke(w + dpx(5) / 2, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val effect = style.dashDp?.let { PathEffect.dashPathEffect(floatArrayOf(dpx(it[0]) * (w / dpx(4)), dpx(it[1]) * (w / dpx(4)))) }
        drawPath(path, style.color.copy(alpha = if (selected) 1f else 0.75f), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
        if (selected) drawArrows(r, tf, style.color)
    }
}

private fun DrawScope.drawArrows(r: Route, tf: MapTransform, color: Color) {
    val minLen = dpx(36)
    r.line.points.zipWithNext().forEach { (p, q) ->
        val a = tf.px(p); val b = tf.px(q)
        val len = hypot(b.x - a.x, b.y - a.y)
        if (len < minLen) return@forEach
        val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
        drawTriangle(mid, (b.x - a.x) / len, (b.y - a.y) / len, dpx(9), Color.White, outline = color)
    }
}

/** Треугольник-стрелка в точке [c] по направлению (dx, dy). */
private fun DrawScope.drawTriangle(c: Offset, dx: Float, dy: Float, s: Float, fill: Color, outline: Color) {
    val nx = -dy; val ny = dx
    val path = Path().apply {
        moveTo(c.x + dx * s, c.y + dy * s)
        lineTo(c.x - dx * s * 0.7f + nx * s * 0.8f, c.y - dy * s * 0.7f + ny * s * 0.8f)
        lineTo(c.x - dx * s * 0.7f - nx * s * 0.8f, c.y - dy * s * 0.7f - ny * s * 0.8f)
        close()
    }
    drawPath(path, fill)
    drawPath(path, outline, style = Stroke(dpx(2)))
}

private fun DrawScope.drawExits(pkg: EvacqrPackage, tf: MapTransform, m: TextMeasurer, label: (ExitType) -> String, targetId: Int?) {
    for (e in pkg.exits) {
        val c = tf.px(e.pos)
        val half = dpx(9)
        if (e.id == targetId) drawRect(Color.Black, Offset(c.x - half - dpx(4), c.y - half - dpx(4)), Size(2 * (half + dpx(4)), 2 * (half + dpx(4))))
        drawRect(ExitColor, Offset(c.x - half, c.y - half), Size(2 * half, 2 * half))
        drawRect(Color.White, Offset(c.x - half, c.y - half), Size(2 * half, 2 * half), style = Stroke(dpx(2)))
        val t = m.measure(label(e.type), TextStyle(fontSize = 12.sp, color = Color.White))
        val pad = dpx(4)
        val tl = Offset(c.x - t.size.width / 2f, c.y + half + dpx(3))
        drawRect(ExitColor, Offset(tl.x - pad, tl.y), Size(t.size.width + 2 * pad, t.size.height.toFloat()))
        drawText(t, topLeft = tl)
    }
}

private fun DrawScope.drawQr(q: QrPoint, tf: MapTransform, m: TextMeasurer, text: String) {
    val c = tf.px(q.pos)
    // qr_orientation: k*45° по часовой от «вверх по плану»; вверх = (0, −1)
    val a = Math.toRadians(q.orientation * 45.0)
    val dx = sin(a).toFloat(); val dy = (-cos(a)).toFloat()
    drawCircle(Color.White, dpx(15), c)
    drawCircle(QrColor, dpx(12), c)
    drawTriangle(Offset(c.x + dx * dpx(20), c.y + dy * dpx(20)), dx, dy, dpx(9), QrColor, outline = Color.White)
    val t = m.measure(text, TextStyle(fontSize = 13.sp, color = Color.White))
    val tl = Offset(c.x - t.size.width / 2f, c.y - dpx(30) - t.size.height)
    drawRect(QrColor, Offset(tl.x - dpx(5), tl.y - dpx(2)), Size(t.size.width + dpx(10), t.size.height + dpx(4)))
    drawText(t, topLeft = tl)
}

/** Стрелка на север в углу экрана. «Верх плана» смотрит на азимут k*45°, поэтому север повёрнут на −k*45°. */
private fun DrawScope.drawNorth(planOrientation: Int, canvas: Size) {
    val c = Offset(canvas.width - dpx(28), dpx(28))
    val a = Math.toRadians(-planOrientation * 45.0)
    val dx = sin(a).toFloat(); val dy = (-cos(a)).toFloat()
    drawCircle(Color.White.copy(alpha = 0.9f), dpx(20), c)
    drawCircle(Color.Black, dpx(20), c, style = Stroke(dpx(1.5f)))
    drawTriangle(c, dx, dy, dpx(11), Color.Black, outline = Color.Black)
}

/** dp → px: DrawScope сам является Density. */
private fun DrawScope.dpx(v: Number): Float = v.toFloat().dp.toPx()
