@file:JvmName("Classifications")

package dev.peloton

/** The race's fixed rules, in one place. */
object RaceRules {
    /** Riders born in this year or later race for the white jersey (they're under 26 in 2026). */
    const val YOUNG_RIDER_BORN_FROM = 2001
}

enum class Jersey(val emoji: String, val title: String) {
    YELLOW("🟡", "General classification"),
    GREEN("🟢", "Points"),
    POLKA_DOT("🔴", "Mountains"),
    WHITE("⚪", "Best young rider"),
}

/** One rider's line in a classification by time. [gap] is the time behind the leader. */
@OptIn(ExperimentalStdlibApi::class)
@JvmExposeBoxed
data class TimeStanding(val rider: Rider, val time: RaceTime, val gap: RaceTime)

/** One rider's line in a classification by points. */
data class PointsStanding(val rider: Rider, val points: Int)

/**
 * The general classification after [afterStage]: each rider's total time, minus bonus seconds,
 * for riders who finished every stage. A tie goes to the rider with the lower sum of stage places.
 */
@JvmOverloads
fun generalClassification(
    race: Race,
    afterStage: Int = race.stages.size,
    withBonuses: Boolean = true,
): List<TimeStanding> {
    val stages = 1..afterStage
    val timesByRider: Map<Int, List<RaceTime>> = stages
        .flatMap { race.results(it) }
        .mapNotNull { result -> classifiedTime(result, withBonuses)?.let { time -> result.bib to time } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .filterValues { it.size == afterStage }

    fun placeSum(bib: Int) = stages.sumOf { stage -> race.results(stage).indexOfFirst { it.bib == bib } + 1 }

    val ranked = timesByRider
        .mapValues { (_, times) -> times.fold(RaceTime.ZERO) { total, time -> total + time } }
        .toList()
        .sortedWith(compareBy<Pair<Int, RaceTime>> { it.second }.thenBy { placeSum(it.first) })

    val leaderTime = ranked.first().second
    return ranked.map { (bib, total) -> TimeStanding(race.riders.getValue(bib), total, total - leaderTime) }
}

/** A finisher's stage time, minus their bonus seconds if [withBonuses]. Null if they didn't finish. */
private fun classifiedTime(result: StageResult, withBonuses: Boolean): RaceTime? {
    val finished = result.outcome as? Outcome.Finished ?: return null
    return if (withBonuses) finished.time - RaceTime(finished.bonus) else finished.time
}

/**
 * The points classification: finish points (they depend on the stage type) plus intermediate sprint points.
 * Only riders still in the race can win it. A tie goes to the rider higher in the general classification.
 */
fun pointsClassification(race: Race, afterStage: Int = race.stages.size): List<PointsStanding> {
    val gc = generalClassification(race, afterStage)
    val scores = (1..afterStage).flatMap { stageNumber ->
        val type = race.stage(stageNumber).type
        val results = race.results(stageNumber)
        val finishPoints = results.finishers().mapIndexed { index, result -> result.bib to type.pointsFor(index + 1) }
        val sprintPoints = results.map { it.bib to it.sprint }
        finishPoints + sprintPoints
    }
    return ranked(scores, gc)
}

/** The mountains classification: points from the climbs. Only riders still in the race can win it. */
fun mountainsClassification(race: Race, afterStage: Int = race.stages.size): List<PointsStanding> {
    val gc = generalClassification(race, afterStage)
    val scores = (1..afterStage).flatMap { stage -> race.results(stage).map { it.bib to it.kom } }
    return ranked(scores, gc)
}

/** Adds up (bib, points) pairs and ranks the riders still in [gc], most points first. */
private fun ranked(scores: List<Pair<Int, Int>>, gc: List<TimeStanding>): List<PointsStanding> {
    val gcPlace = gc.withIndex().associate { (index, standing) -> standing.rider.bib to index + 1 }
    return scores
        .groupingBy { it.first }
        .fold(0) { total, (_, points) -> total + points }
        .filter { (bib, points) -> bib in gcPlace && points > 0 }
        .map { (bib, points) -> PointsStanding(gc[gcPlace.getValue(bib) - 1].rider, points) }
        .sortedWith(compareByDescending<PointsStanding> { it.points }.thenBy { gcPlace.getValue(it.rider.bib) })
}

/** The young rider classification: the general classification, for riders born in 2001 or later. */
fun youngRiderClassification(race: Race, afterStage: Int = race.stages.size): List<TimeStanding> {
    val young = generalClassification(race, afterStage).filter { it.rider.born >= RaceRules.YOUNG_RIDER_BORN_FROM }
    val leaderTime = young.first().time
    return young.map { it.copy(gap = it.time - leaderTime) }
}

/** Who leads each classification after [afterStage]. */
fun jerseys(race: Race, afterStage: Int = race.stages.size): Map<Jersey, Rider> = mapOf(
    Jersey.YELLOW to generalClassification(race, afterStage).first().rider,
    Jersey.GREEN to pointsClassification(race, afterStage).first().rider,
    Jersey.POLKA_DOT to mountainsClassification(race, afterStage).first().rider,
    Jersey.WHITE to youngRiderClassification(race, afterStage).first().rider,
)
