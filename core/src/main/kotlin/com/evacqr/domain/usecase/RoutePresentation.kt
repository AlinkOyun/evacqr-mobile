package com.evacqr.domain.usecase

import com.evacqr.domain.model.Accessibility
import com.evacqr.domain.model.EvacqrPackage
import com.evacqr.domain.model.Exit
import com.evacqr.domain.model.Route
import com.evacqr.domain.model.RouteKind

/**
 * Какие маршруты показывать (spec/docs/ROUTING_MODEL.md, «Правила для приложения»).
 * Приложение ничего не вычисляет: только фильтрует и упорядочивает готовые маршруты.
 */
object RoutePresentation {
    /**
     * Обычный режим: основной и альтернативные.
     * Режим для маломобильных: только маршруты kind=2 к выходам с accessible=YES;
     * выход с «неизвестно» или «нет» не показывается как доступный.
     * Порядок: основной первым, затем по priority (0 = высший), затем по id.
     */
    fun visible(pkg: EvacqrPackage, accessibleMode: Boolean): List<Route> {
        val exits = pkg.exits.associateBy { it.id }
        return pkg.routes
            .filter { r ->
                if (accessibleMode) r.kind == RouteKind.ACCESSIBLE && exits[r.toExit]?.accessible == Accessibility.YES
                else r.kind != RouteKind.ACCESSIBLE
            }
            .sortedWith(compareBy<Route>({ if (it.kind == RouteKind.MAIN) 0 else 1 }, { it.priority }, { it.id }))
    }

    fun exitOf(pkg: EvacqrPackage, r: Route): Exit? = pkg.exits.firstOrNull { it.id == r.toExit }

    /** Есть ли в пакете маршруты для маломобильных вообще (чтобы решить, показывать ли переключатель). */
    fun hasAccessibleRoutes(pkg: EvacqrPackage) = pkg.routes.any { it.kind == RouteKind.ACCESSIBLE }
}
