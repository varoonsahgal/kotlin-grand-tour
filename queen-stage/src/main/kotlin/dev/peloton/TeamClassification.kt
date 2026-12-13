package dev.peloton

/** One team's line in the team classification. [gap] is the time behind the leading team. */
data class TeamStanding(val team: String, val time: RaceTime, val gap: RaceTime)

/**
 * The team classification: on every stage, add up each team's three best times, then add up the stages.
 * A team needs three finishers on every stage to be classified. Lowest total first.
 */
fun teamClassification(race: Race, afterStage: Int = race.stages.size): List<TeamStanding> =
    TODO("Queen stage, part 1: the team classification")
