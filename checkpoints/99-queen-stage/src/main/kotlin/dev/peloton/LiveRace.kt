package dev.peloton

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Something that happens during a stage, at a point on the road. */
sealed interface RaceEvent {
    val km: Double

    data class GapCheck(override val km: Double, val gap: RaceTime) : RaceEvent
    data class SprintWon(override val km: Double, val bib: Int) : RaceEvent
    data class SummitReached(override val km: Double, val climb: String, val bib: Int) : RaceEvent
    data class StageWon(override val km: Double, val bib: Int, val time: RaceTime) : RaceEvent
    data class BreakawayAlert(override val km: Double, val gap: RaceTime) : RaceEvent
}

/**
 * Every event of a stage in road order: a gap check every 20 km, each intermediate sprint (won by the
 * stage's top sprint scorer), each summit (reached first by its top mountain scorer), then the finish.
 */
fun raceEvents(race: Race, stageNumber: Int): List<RaceEvent> {
    val stage = race.stage(stageNumber)
    val results = race.results(stageNumber)
    val winner = results.first()
    val sprinter = results.topScorers(1) { it.sprint }.firstOrNull()?.bib ?: winner.bib
    val climber = results.topScorers(1) { it.kom }.firstOrNull()?.bib ?: winner.bib

    val gapChecks = generateSequence(20.0) { it + 20.0 }.takeWhile { it < stage.km }
        .map { km -> RaceEvent.GapCheck(km, RaceTime(gapAt(race, stageNumber, km))) }
        .toList()
    val sprints = stage.sprintsAtKm.map { RaceEvent.SprintWon(it, sprinter) }
    val summits = stage.climbs.map { RaceEvent.SummitReached(it.atKm, it.name, climber) }
    val finish = RaceEvent.StageWon(stage.km, winner.bib, requireNotNull(winner.time))

    return (gapChecks + sprints + summits).sortedBy { it.km } + finish
}

/** Replays a stage as a live feed, one event every [tick]. It's cold: each collector gets its own replay from km 0. */
fun liveStage(race: Race, stageNumber: Int, tick: Duration = 150.milliseconds): Flow<RaceEvent> = flow {
    for (event in raceEvents(race, stageNumber)) {
        delay(tick)
        emit(event)
    }
}

/** The gap between the leaders and the chasers, each time it changes. */
fun Flow<RaceEvent>.gapChanges(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>().map { it.gap }.distinctUntilChanged()

/** The biggest gap so far, starting from zero and updated after every gap check. */
fun Flow<RaceEvent>.biggestGapSoFar(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>().scan(RaceTime.ZERO) { biggest, check -> maxOf(biggest, check.gap) }

/** Passes every event through, and adds one [RaceEvent.BreakawayAlert] the first time the gap reaches [threshold]. */
fun Flow<RaceEvent>.withBreakawayAlert(threshold: RaceTime): Flow<RaceEvent> = flow {
    var alerted = false
    collect { event ->
        emit(event)
        if (!alerted && event is RaceEvent.GapCheck && event.gap >= threshold) {
            alerted = true
            emit(RaceEvent.BreakawayAlert(event.km, event.gap))
        }
    }
}

/** What a TV graphic shows: where the race is, the current gap, and the latest thing that happened. */
data class Scoreboard(
    val km: Double = 0.0,
    val gap: RaceTime = RaceTime.ZERO,
    val latest: String = "Waiting for the start",
    val finished: Boolean = false,
)

/** Folds one event into the scoreboard. */
fun Scoreboard.after(event: RaceEvent, race: Race): Scoreboard = when (event) {
    is RaceEvent.GapCheck -> copy(km = event.km, gap = event.gap, latest = "Gap ${event.gap.asGap()} at km ${event.km}")
    is RaceEvent.SprintWon -> copy(km = event.km, latest = "${race.nameOf(event.bib)} wins the sprint")
    is RaceEvent.SummitReached -> copy(km = event.km, latest = "${race.nameOf(event.bib)} first over ${event.climb}")
    is RaceEvent.StageWon -> copy(km = event.km, latest = "${race.nameOf(event.bib)} wins in ${event.time}", finished = true)
    is RaceEvent.BreakawayAlert -> copy(km = event.km, latest = "Breakaway! ${event.gap.asGap()} at km ${event.km}")
}

/**
 * A scoreboard everyone can read. It's hot: the stage runs once, in [scope], and every reader shares it.
 * A new reader gets the latest board at once instead of a replay from km 0.
 */
fun Flow<RaceEvent>.scoreboard(race: Race, scope: CoroutineScope): StateFlow<Scoreboard> =
    scan(Scoreboard()) { board, event -> board.after(event, race) }
        .stateIn(scope, SharingStarted.Eagerly, Scoreboard())

/** One line of commentary for an event. */
fun RaceEvent.headline(race: Race): String = when (this) {
    is RaceEvent.GapCheck -> "gap ${gap.asGap()}"
    is RaceEvent.SprintWon -> "sprint won by ${race.nameOf(bib)}"
    is RaceEvent.SummitReached -> "$climb: ${race.nameOf(bib)} first over the top"
    is RaceEvent.StageWon -> "${race.nameOf(bib)} wins the stage in $time"
    is RaceEvent.BreakawayAlert -> "breakaway! the leaders are ${gap.asGap()} clear"
}

/** A short name for the kind of event, used as the event type in the live stream. */
val RaceEvent.kind: String
    get() = when (this) {
        is RaceEvent.GapCheck -> "gap"
        is RaceEvent.SprintWon -> "sprint"
        is RaceEvent.SummitReached -> "summit"
        is RaceEvent.StageWon -> "finish"
        is RaceEvent.BreakawayAlert -> "breakaway"
    }
