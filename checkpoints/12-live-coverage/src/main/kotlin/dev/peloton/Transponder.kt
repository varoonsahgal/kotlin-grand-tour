package dev.peloton

import dev.peloton.transponder.TransponderLog
import java.nio.file.Path

/** A finish time where the transponder and the official results disagree. */
data class Mismatch(val bib: Int, val transponder: RaceTime, val official: RaceTime)

/** Compares the finish times in a transponder log with the official results of [stageNumber]. */
fun crossCheck(race: Race, stageNumber: Int, log: Path): List<Mismatch> {
    val stage = race.stage(stageNumber)
    val official = race.results(stageNumber).associate { it.bib to it.time }
    return TransponderLog.readAll(log)
        .filter { it.isFinish(stage.km) }
        .mapNotNull { reading ->
            val officialTime = official[reading.bib] ?: return@mapNotNull null
            val chipTime = RaceTime(reading.seconds)
            if (chipTime == officialTime) null else Mismatch(reading.bib, chipTime, officialTime)
        }
}
