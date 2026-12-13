package dev.peloton

import java.util.Locale

fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    val stage = args.getOrNull(1)?.toIntOrNull() ?: 1
    when (args.firstOrNull()) {
        "stage" -> printStage(stage)
        "report" -> printReport(stage)
        else -> println("Usage: stage <number> | report <number>")
    }
}

fun printStage(stage: Int) {
    val riders = readRiders().associateBy { it.bib }
    val results = readResults(stage)
    val winnerTime = requireNotNull(results.first().time) { "The stage winner has no time" }

    println("🏁 Stage $stage · ${results.size} riders")
    results.take(10).forEachIndexed { index, result ->
        println(resultLine(index + 1, result, riders[result.bib], winnerTime))
    }
    for (result in results.filter { it.status != null }) {
        println("   ${result.status}  ${riders[result.bib]?.name ?: "Unknown rider #${result.bib}"}")
    }
}

fun resultLine(place: Int, result: StageResult, rider: Rider?, winnerTime: Int): String {
    val name = rider?.name ?: "Unknown rider"
    val nation = rider?.nation ?: "—"
    val team = rider?.team ?: ""
    val time = when {
        result.time == null -> result.status ?: "?"
        place == 1 -> formatTime(result.time)
        else -> formatGap(result.time - winnerTime)
    }
    return "${place.toString().padStart(3)}  ${name.padEnd(20)} ${nation.padEnd(3)}  ${team.padEnd(20)} ${time.padStart(8)}"
}

fun printReport(stageNumber: Int) {
    val stage = readStages().first { it.number == stageNumber }
    val riders = readRiders().associateBy { it.bib }
    val results = readResults(stageNumber)
    fun name(result: StageResult) = riders[result.bib]?.name ?: "Unknown rider #${result.bib}"

    val winner = results.first()
    val winnerTime = requireNotNull(winner.time)
    println("📋 Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type}")
    println("🥇 Winner          ${name(winner)} · ${formatTime(winnerTime)} · ${"%.1f".format(Locale.ROOT, averageSpeed(stage.km, winnerTime))} km/h")

    val groups = groupsOnTheRoad(results)
    println("🚴 Groups          ${groups.size}: " + groups.take(5).joinToString(" · ") { group ->
        val gap = formatGap(requireNotNull(group.first().time) - winnerTime)
        "${group.size} at $gap"
    } + if (groups.size > 5) " …" else "")

    teamOfTheDay(results, riders)?.let { (team, time) -> println("👥 Team of the day $team · ${formatTime(time)}") }
    lanterneRouge(results)?.let { last ->
        println("🔴 Lanterne rouge  ${name(last)} · ${formatGap(requireNotNull(last.time) - winnerTime)}")
    }

    val sprinters = topScorers(results, 3) { it.sprint }
    if (sprinters.isNotEmpty()) println("🟢 Sprint points   " + sprinters.joinToString(" · ") { "${name(it)} ${it.sprint}" })
    val climbers = topScorers(results, 3) { it.kom }
    if (climbers.isNotEmpty()) println("⛰️  Mountain points " + climbers.joinToString(" · ") { "${name(it)} ${it.kom}" })

    println("🌍 Top-10 nations  " + nationsInTop(results, riders, 10).joinToString(" · ") { (nation, count) -> "$nation $count" })
    val (_, out) = results.partition { it.status == null }
    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${it.status})" })
}
