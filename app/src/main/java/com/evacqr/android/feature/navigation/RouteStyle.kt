package com.evacqr.android.feature.navigation

import androidx.compose.ui.graphics.Color
import com.evacqr.domain.model.RouteKind

/** Вид линии маршрута. Тип различается не только цветом, но и рисунком линии (для дальтоников и бликов на экране). */
class RouteStyle(val color: Color, val dashDp: FloatArray?) {
    companion object {
        fun of(kind: RouteKind) = when (kind) {
            RouteKind.MAIN -> RouteStyle(Color(0xFF00873E), null)                       // сплошная зелёная
            RouteKind.ALTERNATE -> RouteStyle(Color(0xFFD35400), floatArrayOf(12f, 8f))  // пунктир, оранжевая
            RouteKind.ACCESSIBLE -> RouteStyle(Color(0xFF6A1B9A), floatArrayOf(2f, 8f))  // точки, фиолетовая
        }
    }
}
