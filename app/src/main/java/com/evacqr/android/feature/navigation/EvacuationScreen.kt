package com.evacqr.android.feature.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evacqr.android.R
import com.evacqr.android.feature.map.FloorMap
import com.evacqr.domain.model.*
import com.evacqr.domain.usecase.RoutePresentation
import kotlin.math.roundToInt

@Composable
fun EvacuationScreen(pkg: EvacqrPackage) {
    // Состояние привязано к пакету: новая ссылка сбрасывает выбор.
    var accessibleMode by remember(pkg) { mutableStateOf(false) }
    val routes = remember(pkg, accessibleMode) { RoutePresentation.visible(pkg, accessibleMode) }
    var selectedId by remember(pkg, accessibleMode) { mutableStateOf<Int?>(routes.firstOrNull()?.id) }

    // Ресурсы читаются в composable-контексте, а не внутри Canvas.
    val labels = ExitType.entries.associateWith { stringResource(it.labelRes()) }
    val youAreHere = stringResource(R.string.you_are_here)
    val description = "${stringResource(R.string.floor_fmt, pkg.floorLabel)}. " +
        "Выходов: ${pkg.exits.size}. Маршрутов показано: ${routes.size}."

    Column(Modifier.fillMaxSize()) {
        DisclaimerBanner()
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (pkg.floorLabel.isNotEmpty()) {
                Text(stringResource(R.string.floor_fmt, pkg.floorLabel), fontSize = 22.sp, color = Color.Black)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            FloorMap(
                pkg = pkg, routes = routes, selectedRouteId = selectedId,
                exitLabel = { labels.getValue(it) }, youAreHere = youAreHere,
                description = description,
            )
        }
        RoutePanel(
            pkg = pkg, routes = routes, selectedId = selectedId, onSelect = { selectedId = it },
            accessibleMode = accessibleMode, onAccessibleMode = { accessibleMode = it },
        )
    }
}

@Composable
private fun DisclaimerBanner() {
    var details by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFFFE082)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.banner_main), Modifier.weight(1f), fontSize = 14.sp, lineHeight = 18.sp, color = Color.Black)
        TextButton(onClick = { details = true }) { Text(stringResource(R.string.banner_more), color = Color.Black) }
    }
    if (details) {
        AlertDialog(
            onDismissRequest = { details = false },
            title = { Text(stringResource(R.string.banner_details_title)) },
            text = { Text(stringResource(R.string.banner_details_body), fontSize = 16.sp, lineHeight = 22.sp) },
            confirmButton = { TextButton(onClick = { details = false }) { Text(stringResource(R.string.banner_close)) } },
        )
    }
}

@Composable
private fun RoutePanel(
    pkg: EvacqrPackage, routes: List<Route>, selectedId: Int?, onSelect: (Int) -> Unit,
    accessibleMode: Boolean, onAccessibleMode: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Color(0xFFF2F2F2)).padding(8.dp)) {
        if (routes.isEmpty()) {
            Text(
                stringResource(if (accessibleMode) R.string.no_accessible else R.string.no_routes),
                Modifier.padding(8.dp), fontSize = 18.sp, lineHeight = 24.sp, color = Color.Black,
            )
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                routes.forEach { r -> RouteButton(pkg, r, r.id == selectedId) { onSelect(r.id) } }
            }
        }
        if (RoutePresentation.hasAccessibleRoutes(pkg)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.accessible_mode), Modifier.weight(1f), fontSize = 16.sp, color = Color.Black)
                Switch(checked = accessibleMode, onCheckedChange = onAccessibleMode)
            }
        }
    }
}

@Composable
private fun RouteButton(pkg: EvacqrPackage, r: Route, selected: Boolean, onClick: () -> Unit) {
    val style = RouteStyle.of(r.kind)
    val kind = stringResource(
        when (r.kind) { RouteKind.MAIN -> R.string.route_main; RouteKind.ALTERNATE -> R.string.route_alt; RouteKind.ACCESSIBLE -> R.string.route_acc },
    )
    val exit = RoutePresentation.exitOf(pkg, r)
    val exitName = exit?.let { stringResource(it.type.labelRes()) }
    val meters = pkg.routeLengthMeters(r)?.roundToInt()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) style.color else Color.White,
        contentColor = if (selected) Color.White else Color.Black,
        border = BorderStroke(3.dp, style.color),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(kind, fontSize = 18.sp)
            Text(
                listOfNotNull(exitName, meters?.let { stringResource(R.string.route_length_fmt, it) }).joinToString(" · "),
                fontSize = 14.sp,
            )
        }
    }
}

/** Название типа выхода (строковый ресурс). */
internal fun ExitType.labelRes(): Int = when (this) {
    ExitType.OUTSIDE -> R.string.exit_outside
    ExitType.EMERGENCY -> R.string.exit_emergency
    ExitType.STAIRS -> R.string.exit_stairs
    ExitType.REFUGE -> R.string.exit_refuge
}
