package dev.peloton

import java.io.File

/** One line of stages.csv. [type] is FLAT, HILLY, MOUNTAIN or TIME_TRIAL. */
data class Stage(
    val number: Int,
    val type: String,
    val start: String,
    val finish: String,
    val km: Double,
)

fun parseStage(line: String): Stage? {
    val fields = line.split(",").map { it.trim() }
    val number = fields[0].toIntOrNull() ?: return null
    return Stage(number, fields[1], fields[2], fields[3], fields[4].toDouble())
}

fun readStages(): List<Stage> = File("data/stages.csv").readLines().mapNotNull { parseStage(it) }
