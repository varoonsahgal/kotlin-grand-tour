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

/** How hard a climb is, from the easiest (Cat 4) to "beyond category" (HC). */
enum class Category(val label: String) {
    CAT_4("Cat 4"), CAT_3("Cat 3"), CAT_2("Cat 2"), CAT_1("Cat 1"), HC("HC"),
}

data class Climb(val name: String, val category: Category, val atKm: Double)

data class Stage(
    val number: Int,
    val type: StageType,
    val start: String,
    val finish: String,
    val km: Double,
    val sprintsAtKm: List<Double> = emptyList(),
    val climbs: List<Climb> = emptyList(),
) {
    /** True when the stage ends at the top of its last climb. */
    val summitFinish: Boolean
        get() = climbs.lastOrNull()?.atKm == km
}
