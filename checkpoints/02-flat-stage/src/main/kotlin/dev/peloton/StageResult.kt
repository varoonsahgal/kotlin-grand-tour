package dev.peloton

/**
 * One line of a stage's results, in finishing order.
 * [time] is null for a rider who didn't finish (DNF) or didn't start (DNS).
 * [status] is null for a normal finish, otherwise "DNF", "DNS" or "OTL" (outside the time limit).
 */
data class StageResult(
    val bib: Int,
    val time: Int?,
    val bonus: Int,
    val sprint: Int,
    val kom: Int,
    val status: String?,
)
