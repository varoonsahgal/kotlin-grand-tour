package dev.peloton

/** What kind of stage it is, and the points its first 15 finishers score toward the green jersey. */
enum class StageType(val label: String, val finishPoints: List<Int>) {
    FLAT("Flat", listOf(50, 30, 20, 18, 16, 14, 12, 10, 8, 7, 6, 5, 4, 3, 2)),
    HILLY("Hilly", listOf(30, 25, 22, 19, 17, 15, 13, 11, 9, 7, 6, 5, 4, 3, 2)),
    MOUNTAIN("Mountain", listOf(20, 17, 15, 13, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)),
    TIME_TRIAL("Time trial", listOf(20, 17, 15, 13, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)),
    ;

    /** Points for finishing in [place] (1 = the winner). Outside the top 15 it's 0. */
    fun pointsFor(place: Int): Int = finishPoints.getOrElse(place - 1) { 0 }
}

data class Stage(
    val number: Int,
    val type: StageType,
    val start: String,
    val finish: String,
    val km: Double,
)

fun parseStage(line: String): Stage? {
    val fields = line.split(",").map { it.trim() }
    val number = fields[0].toIntOrNull() ?: return null
    return Stage(number, StageType.valueOf(fields[1]), fields[2], fields[3], fields[4].toDouble())
}
