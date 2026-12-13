package dev.peloton

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** One rider's result before and after a jury correction. */
data class Change(val before: StageResult, val after: StageResult)

/** A jury correction that was applied to a stage. */
data class Correction(val stage: Int, val changes: List<Change>)

/**
 * The race as it stands right now. Many requests read it at once, and a jury correction can change it at any
 * moment. [Race] never changes, so a correction builds a new one and swaps it in with one atomic [update].
 */
class RaceDesk(initial: Race) {
    private val state = MutableStateFlow(initial)

    /** The race as it stands right now. */
    val race: Race
        get() = state.value

    /** Every correction applied so far, oldest first. */
    val history: List<Correction>
        get() = emptyList() // Queen stage, part 4: remember each correction

    fun applyCorrection(stage: Int, results: List<StageResult>) {
        state.update { current -> current.withResults(stage, results) }
    }
}
