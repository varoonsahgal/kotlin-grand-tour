package dev.peloton

import java.io.File

/** Everything Peloton knows about the race: the route, the start list and every stage's results. */
class Race(
    val stages: List<Stage>,
    val riders: Map<Int, Rider>,
    private val results: Map<Int, List<StageResult>>,
) {
    fun stage(number: Int): Stage = stages.first { it.number == number }

    fun results(stage: Int): List<StageResult> = results[stage].orEmpty()

    fun rider(bib: Int): Rider? = riders[bib]

    fun nameOf(bib: Int): String = rider(bib)?.name ?: "Unknown rider #$bib"

    /** A copy of this race with [stage]'s results replaced. The original doesn't change. */
    fun withResults(stage: Int, newResults: List<StageResult>): Race = Race(stages, riders, results + (stage to newResults))

    companion object {
        /** Takes the route from [route] and reads riders.csv and results/stage-N.csv from [dir]. */
        fun load(dir: File = File("data"), route: RouteBook = kotlinIslandGrandTour): Race {
            val stages = route.stages
            val riders = File(dir, "riders.csv").readLines().mapNotNull { parseRider(it) }
            val results = stages.associate { stage ->
                stage.number to File(dir, "results/stage-${stage.number}.csv").readLines().mapNotNull { parseResult(it) }
            }
            return Race(stages, riders.associateBy { it.bib }, results)
        }
    }
}
