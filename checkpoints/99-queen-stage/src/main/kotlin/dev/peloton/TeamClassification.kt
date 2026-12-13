package dev.peloton

/** One team's line in the team classification. [gap] is the time behind the leading team. */
data class TeamStanding(val team: String, val time: RaceTime, val gap: RaceTime)

/**
 * The team classification: on every stage, add up each team's three best times, then add up the stages.
 * A team needs three finishers on every stage to be classified. Lowest total first.
 */
fun teamClassification(race: Race, afterStage: Int = race.stages.size): List<TeamStanding> {
    val ranked = (1..afterStage)
        .flatMap { stage -> teamTimes(race.results(stage), race.riders).toList() }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .filterValues { it.size == afterStage }
        .mapValues { (_, times) -> times.fold(RaceTime.ZERO) { total, time -> total + time } }
        .toList()
        .sortedBy { it.second }
    val leaderTime = ranked.first().second
    return ranked.map { (team, time) -> TeamStanding(team, time, time - leaderTime) }
}

/** Each team's three best times on one stage, added up. Teams with fewer than three finishers are left out. */
fun teamTimes(results: List<StageResult>, riders: Map<Int, Rider>): Map<String, RaceTime> =
    results.finishers()
        .groupBy { riders[it.bib]?.team ?: "Unknown team" }
        .filterValues { it.size >= 3 }
        .mapValues { (_, teamResults) ->
            teamResults.mapNotNull { it.time }.sorted().take(3).fold(RaceTime.ZERO) { sum, time -> sum + time }
        }
