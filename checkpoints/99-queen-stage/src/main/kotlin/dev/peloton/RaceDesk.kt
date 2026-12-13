package dev.peloton

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet

/** One rider's result before and after a jury correction. */
data class Change(val before: StageResult, val after: StageResult)

/** A jury correction that was applied to a stage. */
data class Correction(val stage: Int, val changes: List<Change>)

/** The race and every correction applied to it, kept together so they always change together. */
data class DeskState(val race: Race, val history: List<Correction> = emptyList())

/**
 * The race as it stands right now. Many requests read it at once, and a jury correction can change it at any
 * moment. A correction builds a new [DeskState] and swaps it in with one atomic [updateAndGet].
 */
class RaceDesk(initial: Race) {
    private val state = MutableStateFlow(DeskState(initial))

    /** The race as it stands right now. */
    val race: Race
        get() = state.value.race

    /** Every correction applied so far, oldest first. */
    val history: List<Correction>
        get() = state.value.history

    fun applyCorrection(stage: Int, results: List<StageResult>): Correction =
        state.updateAndGet { current ->
            val changes = current.race.results(stage).zip(results)
                .filter { (before, after) -> before != after }
                .map { (before, after) -> Change(before, after) }
            DeskState(current.race.withResults(stage, results), current.history + Correction(stage, changes))
        }.history.last()
}
