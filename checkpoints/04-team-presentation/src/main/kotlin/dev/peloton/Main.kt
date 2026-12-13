package dev.peloton

import java.util.Locale

fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    val race = Race.load()
    val stage = args.getOrNull(1)?.toIntOrNull() ?: 1
    when (args.firstOrNull()) {
        "stage" -> printStage(race, stage)
        "report" -> printReport(race, stage)
        else -> println("Usage: stage <number> | report <number>")
    }
}

fun printStage(race: Race, stageNumber: Int) {
    val stage = race.stage(stageNumber)
    val results = race.results(stageNumber)
    val winnerTime = requireNotNull(results.first().time) { "The stage winner has no time" }

    println("🏁 Stage ${stage.number} · ${stage.type.label} · ${results.size} riders")
    results.take(10).forEachIndexed { index, result ->
        println(resultLine(index + 1, result, race.rider(result.bib), winnerTime))
    }
    for (result in results.filterNot { it.finished }) {
        println("   ${describe(result.outcome).padEnd(4)} ${race.nameOf(result.bib)}")
    }
}

fun resultLine(place: Int, result: StageResult, rider: Rider?, winnerTime: RaceTime): String {
    val name = rider?.name ?: "Unknown rider"
    val nation = rider?.nation ?: "—"
    val team = rider?.team ?: ""
    val time = result.time
    val shown = when {
        time == null -> describe(result.outcome)
        place == 1 -> time.toString()
        else -> formatGap((time - winnerTime).seconds)
    }
    return "${place.toString().padStart(3)}  ${name.padEnd(20)} ${nation.padEnd(3)}  ${team.padEnd(20)} ${shown.padStart(8)}"
}

fun printReport(race: Race, stageNumber: Int) {
    val stage = race.stage(stageNumber)
    val results = race.results(stageNumber)
    fun name(result: StageResult) = race.nameOf(result.bib)

    val winner = results.first()
    val winnerTime = requireNotNull(winner.time)
    println("📋 Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type.label}")
    println("🥇 Winner          ${name(winner)} · $winnerTime · ${"%.1f".format(Locale.ROOT, averageSpeed(stage.km, winnerTime.seconds))} km/h")

    val groups = groupsOnTheRoad(results)
    println("🚴 Groups          ${groups.size}: " + groups.take(5).joinToString(" · ") { group ->
        val gap = requireNotNull(group.first().time) - winnerTime
        "${group.size} at ${formatGap(gap.seconds)}"
    } + if (groups.size > 5) " …" else "")

    teamOfTheDay(results, race.riders)?.let { (team, time) -> println("👥 Team of the day $team · $time") }
    lanterneRouge(results)?.let { last ->
        println("🔴 Lanterne rouge  ${name(last)} · ${formatGap((requireNotNull(last.time) - winnerTime).seconds)}")
    }

    val sprinters = topScorers(results, 3) { it.sprint }
    if (sprinters.isNotEmpty()) println("🟢 Sprint points   " + sprinters.joinToString(" · ") { "${name(it)} ${it.sprint}" })
    val climbers = topScorers(results, 3) { it.kom }
    if (climbers.isNotEmpty()) println("⛰️  Mountain points " + climbers.joinToString(" · ") { "${name(it)} ${it.kom}" })

    println("🌍 Top-10 nations  " + nationsInTop(results, race.riders, 10).joinToString(" · ") { (nation, count) -> "$nation $count" })
    val out = results.filterNot { it.finished }
    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${describe(it.outcome)})" })
}
