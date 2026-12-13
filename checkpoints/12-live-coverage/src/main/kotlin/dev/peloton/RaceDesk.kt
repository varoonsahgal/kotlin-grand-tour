package dev.peloton

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The race as it stands right now. Many requests read it at once, and a jury correction can change it at any
 * moment. [Race] never changes, so a correction builds a new one and swaps it in with one atomic [update].
 */
class RaceDesk(initial: Race) {
    private val state = MutableStateFlow(initial)

    /** The race as it stands right now. */
    val race: Race
        get() = state.value

    fun applyCorrection(stage: Int, results: List<StageResult>) {
        state.update { current -> current.withResults(stage, results) }
    }
}
