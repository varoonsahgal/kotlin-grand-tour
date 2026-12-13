package dev.peloton

/** Parses one line of riders.csv. Returns null for the header, comments and blank lines. */
fun parseRider(line: String): Rider? {
    val fields = line.split(",").map { it.trim() }
    val bib = fields[0].toIntOrNull() ?: return null
    return Rider(
        bib = bib,
        name = fields[1],
        team = fields[2],
        nation = fields[3].ifBlank { null },
        born = fields[4].toInt(),
    )
}

/** Parses one line of a stage's results. Returns null for the header, comments and blank lines. */
fun parseResult(line: String): StageResult? {
    val fields = line.split(",").map { it.trim() }
    val bib = fields[0].toIntOrNull() ?: return null
    val time = fields[1].ifBlank { null }?.let { RaceTime.parse(it) }
    val outcome = when (fields[5]) {
        "" -> Outcome.Finished(requireNotNull(time) { "Rider $bib finished without a time" }, bonus = fields[2].toInt())
        "OTL" -> Outcome.OutsideTimeLimit(requireNotNull(time) { "Rider $bib is OTL without a time" })
        "DNF" -> Outcome.DidNotFinish
        "DNS" -> Outcome.DidNotStart
        else -> error("Unknown status '${fields[5]}' for rider $bib")
    }
    return StageResult(bib, outcome, sprint = fields[3].toInt(), kom = fields[4].toInt())
}
