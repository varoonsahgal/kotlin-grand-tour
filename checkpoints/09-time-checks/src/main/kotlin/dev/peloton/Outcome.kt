package dev.peloton

/** How a rider's stage ended. Every outcome is one of these four, and the compiler knows it. */
sealed interface Outcome {
    data class Finished(val time: RaceTime, val bonus: Int) : Outcome
    data class OutsideTimeLimit(val time: RaceTime) : Outcome
    data object DidNotFinish : Outcome
    data object DidNotStart : Outcome
}

/** A short label for result sheets. No `else` branch: add an outcome and this stops compiling. */
fun describe(outcome: Outcome): String = when (outcome) {
    is Outcome.Finished -> outcome.time.toString()
    is Outcome.OutsideTimeLimit -> "OTL"
    Outcome.DidNotFinish -> "DNF"
    Outcome.DidNotStart -> "DNS"
}
