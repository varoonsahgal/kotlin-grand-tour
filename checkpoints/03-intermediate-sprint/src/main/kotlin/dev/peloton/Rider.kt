package dev.peloton

/** A rider on the start list. [nation] is null when the start list leaves it blank. */
data class Rider(
    val bib: Int,
    val name: String,
    val team: String,
    val nation: String?,
    val born: Int,
)
