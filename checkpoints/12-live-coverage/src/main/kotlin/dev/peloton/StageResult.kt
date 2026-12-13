package dev.peloton

/** One line of a stage's results, in finishing order. */
data class StageResult(
    val bib: Int,
    val outcome: Outcome,
    val sprint: Int = 0,
    val kom: Int = 0,
) {
    /** The rider's time, if they crossed the line. */
    val time: RaceTime?
        get() = when (outcome) {
            is Outcome.Finished -> outcome.time
            is Outcome.OutsideTimeLimit -> outcome.time
            Outcome.DidNotFinish, Outcome.DidNotStart -> null
        }

    val bonus: Int
        get() = (outcome as? Outcome.Finished)?.bonus ?: 0

    /** True for a normal finish within the time limit. */
    val finished: Boolean
        get() = outcome is Outcome.Finished
}
