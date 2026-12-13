package dev.peloton

import java.util.Locale

fun main() {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")

    val km = 182.5
    val winner = parseTime("4:15:32")
    val lastRider = parseTime("4:19:01")

    println("🏁 Stage 2 · Kotlin Harbour → Lighthouse Point · $km km")
    println("   Winner ${formatTime(winner)} · ${"%.1f".format(Locale.ROOT, averageSpeed(km, winner))} km/h")
    println("   Last rider ${formatGap(lastRider - winner)}")
}
