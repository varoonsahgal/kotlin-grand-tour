package dev.peloton

/** Riders who crossed the line within the time limit, in finishing order. */
fun List<StageResult>.finishers(): List<StageResult> = filter { it.finished }

/** Riders who finished together share a time: one group per distinct time, front group first. */
fun List<StageResult>.groupsOnTheRoad(): List<List<StageResult>> =
    finishers().groupBy { it.time }.values.toList()

/** The last rider to finish within the time limit: in cycling, the "lanterne rouge". */
fun List<StageResult>.lanterneRouge(): StageResult? = finishers().lastOrNull()

/** The riders who scored, best first. [points] picks which points to count. */
fun List<StageResult>.topScorers(count: Int, points: (StageResult) -> Int): List<StageResult> =
    filter { points(it) > 0 }.sortedByDescending(points).take(count)

/**
 * The team of the day: the lowest sum of each team's three best times.
 * Teams with fewer than three finishers can't win it.
 */
fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, RaceTime>? =
    results.finishers()
        .groupBy { riders[it.bib]?.team ?: "Unknown team" }
        .filterValues { it.size >= 3 }
        .mapValues { (_, teamResults) ->
            teamResults.mapNotNull { it.time }.sorted().take(3).fold(RaceTime.ZERO) { sum, time -> sum + time }
        }
        .minByOrNull { it.value }
        ?.toPair()

/** How many riders of each nation finished in the top [count], most first. Blank nations count as "—". */
fun nationsInTop(results: List<StageResult>, riders: Map<Int, Rider>, count: Int): List<Pair<String, Int>> =
    results.finishers().take(count)
        .groupingBy { riders[it.bib]?.nation ?: "—" }
        .eachCount()
        .toList()
        .sortedByDescending { it.second }
