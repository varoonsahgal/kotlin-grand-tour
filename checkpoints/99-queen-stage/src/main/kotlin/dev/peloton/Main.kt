package dev.peloton

import dev.peloton.press.PressOffice
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Path
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTimedValue

fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    val race = Race.load()
    val stage = args.getOrNull(1)?.toIntOrNull()
    when (args.firstOrNull()) {
        "stage" -> printStage(race, stage ?: 1)
        "report" -> printReport(race, stage ?: 1)
        "gc" -> printGeneral(race, stage ?: race.stages.size, withBonuses = "--no-bonuses" !in args)
        "jerseys" -> printJerseys(race, stage ?: race.stages.size)
        "teams" -> printTeams(race, stage ?: race.stages.size)
        "yellow" -> printYellowHistory(race)
        "route" -> printRoute(race)
        "profile" -> print(profile(race.stage(stage ?: 1)))
        "validate" -> args.drop(1).forEach { printValidation(race, File(it)) }
        "transponder" -> printCrossCheck(race, stage ?: 4)
        "press" -> println("📰 ${PressOffice.finalRelease(race)}")
        "timecheck" -> runBlocking { printTimeChecks(race, stage ?: 6, args.getOrNull(2)?.toDoubleOrNull() ?: 120.0) }
        "live" -> runBlocking { if ("--gaps" in args) printGapChanges(race, stage ?: 6) else printLive(race, stage ?: 6) }
        "commentator" -> runBlocking { printCommentator(race, stage ?: 6) }
        "serve" -> embeddedServer(Netty, port = stage ?: 8080) { peloton(RaceDesk(race)) }.start(wait = true)
        else -> println(
            "Usage: stage <n> | report <n> | gc [n] [--no-bonuses] | jerseys [n] | teams [n] | yellow | route | profile <n> | " +
                "validate <file>… | transponder <n> | press | timecheck <n> <km> | live <n> [--gaps] | commentator <n> | serve [port]",
        )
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
        else -> (time - winnerTime).asGap()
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

    val groups = results.groupsOnTheRoad()
    println("🚴 Groups          ${groups.size}: " + groups.take(5).joinToString(" · ") { group ->
        val gap = requireNotNull(group.first().time) - winnerTime
        "${group.size} at ${gap.asGap()}"
    } + if (groups.size > 5) " …" else "")

    teamOfTheDay(results, race.riders)?.let { (team, time) -> println("👥 Team of the day $team · $time") }
    results.lanterneRouge()?.let { last ->
        println("🔴 Lanterne rouge  ${name(last)} · ${(requireNotNull(last.time) - winnerTime).asGap()}")
    }

    val sprinters = results.topScorers(3) { it.sprint }
    if (sprinters.isNotEmpty()) println("🟢 Sprint points   " + sprinters.joinToString(" · ") { "${name(it)} ${it.sprint}" })
    val climbers = results.topScorers(3) { it.kom }
    if (climbers.isNotEmpty()) println("⛰️  Mountain points " + climbers.joinToString(" · ") { "${name(it)} ${it.kom}" })

    println("🌍 Top-10 nations  " + nationsInTop(results, race.riders, 10).joinToString(" · ") { (nation, count) -> "$nation $count" })
    val out = results.filterNot { it.finished }
    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${describe(it.outcome)})" })
}

fun printGeneral(race: Race, afterStage: Int, withBonuses: Boolean) {
    val note = if (withBonuses) "" else " · without bonus seconds"
    println("🟡 General classification after stage $afterStage$note")
    generalClassification(race, afterStage, withBonuses).take(10).forEachIndexed { index, standing ->
        val shown = if (index == 0) standing.time.toString() else standing.gap.asGap()
        println("${(index + 1).toString().padStart(3)}  ${standing.rider.name.padEnd(20)} ${standing.rider.team.padEnd(20)} ${shown.padStart(8)}")
    }
}

fun printJerseys(race: Race, afterStage: Int) {
    println("🏆 Jerseys after stage $afterStage")
    for ((jersey, rider) in jerseys(race, afterStage)) {
        println("   ${jersey.emoji} ${jersey.title.padEnd(23)} ${rider.name} (${rider.team})")
    }
}

fun printYellowHistory(race: Race) {
    println("🟡 Who wore yellow")
    for (stage in 1..race.stages.size) {
        val (leader, second) = generalClassification(race, stage)
        println("   after stage $stage  ${leader.rider.name.padEnd(20)} by ${second.gap.seconds}s over ${second.rider.name}")
    }
}

fun printRoute(race: Race) {
    println("📖 ${kotlinIslandGrandTour.race} · ${race.stages.size} stages · ${race.stages.sumOf { it.km }} km")
    for (stage in race.stages) {
        val climbs = stage.climbs.joinToString { "${it.name} (${it.category.label})" }.ifEmpty { "no climbs" }
        val summit = if (stage.summitFinish) " · summit finish" else ""
        println("   ${stage.number}  ${stage.type.label.padEnd(10)} ${"${stage.start} → ${stage.finish}".padEnd(36)} ${stage.km.toString().padStart(5)} km · $climbs$summit")
    }
}

fun printValidation(race: Race, file: File) {
    when (val checked = checkResults(file.readLines(), race)) {
        is Checked.Invalid -> {
            val count = checked.problems.size
            println("❌ ${file.path} · $count ${if (count == 1) "problem" else "problems"}")
            for (problem in checked.problems) println("   line ${problem.line.toString().padEnd(3)} ${problem.message}")
        }
        is Checked.Valid -> {
            val stage = Regex("""stage-(\d+)""").find(file.name)?.groupValues?.get(1)?.toInt()
            val official = stage?.let { race.results(it) }.orEmpty()
            val changes = official.zip(checked.value).filter { (before, after) -> before != after }
            println("✅ ${file.path} · ${checked.value.size} results · ${changes.size} changed from the official stage ${stage ?: "?"} results")
            for ((before, after) in changes) println("   ${race.nameOf(after.bib)}: $before → $after")
        }
    }
}

fun printCrossCheck(race: Race, stage: Int) {
    val log = Path.of("data/transponder/stage-$stage.log")
    val mismatches = crossCheck(race, stage, log)
    val finishers = race.results(stage).finishers().size
    println("📡 Stage $stage transponder log · ${finishers - mismatches.size} of $finishers finish times match")
    for (m in mismatches) {
        println("   ⚠️  ${race.nameOf(m.bib)}: transponder ${m.transponder} · official ${m.official} (${(m.official - m.transponder).seconds} s)")
    }
}

suspend fun printTimeChecks(race: Race, stage: Int, km: Double) {
    val feeds = standardFeeds(race)
    println("⏱  Time checks · stage $stage · km $km")

    val (inTurn, inTurnTime) = measureTimedValue { timeChecksInTurn(feeds, stage, km) }
    println("   in turn      ${describe(inTurn).padEnd(48)} ${inTurnTime.inWholeMilliseconds} ms")

    val (atOnce, atOnceTime) = measureTimedValue { timeChecksAtOnce(feeds, stage, km) }
    println("   at once      ${describe(atOnce).padEnd(48)} ${atOnceTime.inWholeMilliseconds} ms")

    val withBroken = feeds + BrokenFeed("photo-finish")
    val (within, withinTime) = measureTimedValue { timeChecksWithin(withBroken, stage, km, patience = 400.milliseconds) }
    println("   within 400ms ${describe(within).padEnd(48)} ${withinTime.inWholeMilliseconds} ms")
}

private fun describe(checks: List<TimeCheck>) = checks.joinToString(" · ") { "${it.source} ${it.gap.asGap()}" }

suspend fun printLive(race: Race, stage: Int) {
    println("📺 Live · stage $stage · ${race.stage(stage).start} → ${race.stage(stage).finish}")
    liveStage(race, stage).withBreakawayAlert(5.seconds).collect { event ->
        val icon = when (event) {
            is RaceEvent.GapCheck -> "⏱ "
            is RaceEvent.SprintWon -> "🟢"
            is RaceEvent.SummitReached -> "⛰️ "
            is RaceEvent.StageWon -> "🏁"
            is RaceEvent.BreakawayAlert -> "🚨"
        }
        println("   km ${event.km.toString().padStart(5)}  $icon ${event.headline(race)}")
    }
}

suspend fun printGapChanges(race: Race, stage: Int) {
    println("⏱  Gap changes · stage $stage")
    liveStage(race, stage).gapChanges().collect { println("   ${it.asGap()}") }
}

/** A commentator needs 400 ms to describe each event, but the events come every 150 ms. */
suspend fun printCommentator(race: Race, stage: Int) {
    println("🎙️  Commentator · stage $stage · events every 150 ms · 400 ms to describe each one")
    for ((label, flow) in listOf(
        "every event" to liveStage(race, stage),
        "buffer()" to liveStage(race, stage).buffer(),
        "conflate()" to liveStage(race, stage).conflate(),
    )) {
        var described = 0
        val (_, time) = kotlin.time.measureTimedValue {
            flow.collect {
                delay(400)
                described++
            }
        }
        println("   ${label.padEnd(12)} described $described events in ${time.inWholeMilliseconds} ms")
    }
}

fun printTeams(race: Race, afterStage: Int) {
    println("👥 Team classification after stage $afterStage")
    teamClassification(race, afterStage).forEachIndexed { index, standing ->
        val shown = if (index == 0) standing.time.toString() else standing.gap.asGap()
        println("${(index + 1).toString().padStart(3)}  ${standing.team.padEnd(22)} ${shown.padStart(9)}")
    }
}
