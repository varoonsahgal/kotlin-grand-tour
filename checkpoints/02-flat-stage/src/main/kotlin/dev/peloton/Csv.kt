package dev.peloton

import java.io.File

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
    return StageResult(
        bib = bib,
        time = fields[1].ifBlank { null }?.let { parseTime(it) },
        bonus = fields[2].toInt(),
        sprint = fields[3].toInt(),
        kom = fields[4].toInt(),
        status = fields[5].ifBlank { null },
    )
}

fun readRiders(file: File = File("data/riders.csv")): List<Rider> =
    file.readLines().mapNotNull { parseRider(it) }

fun readResults(stage: Int): List<StageResult> =
    File("data/results/stage-$stage.csv").readLines().mapNotNull { parseResult(it) }
