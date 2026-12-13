package dev.peloton

import kotlin.math.roundToInt

/** Draws a stage as one line of road: S for an intermediate sprint, ▲ for a climb, then a legend. */
fun profile(stage: Stage, width: Int = 60): String = buildString {
    val road = CharArray(width) { '─' }
    fun column(km: Double) = (km / stage.km * (width - 1)).roundToInt()
    stage.sprintsAtKm.forEach { road[column(it)] = 'S' }
    stage.climbs.forEach { road[column(it.atKm)] = '▲' }

    appendLine("🗺️  Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type.label}")
    appendLine("   ${road.concatToString()}")
    for (climb in stage.climbs) {
        val summit = if (climb.atKm == stage.km) " · summit finish" else ""
        appendLine("   ▲ km ${climb.atKm.toString().padStart(5)}  ${climb.name} (${climb.category.label})$summit")
    }
    stage.sprintsAtKm.forEach { appendLine("   S km ${it.toString().padStart(5)}  intermediate sprint") }
}
