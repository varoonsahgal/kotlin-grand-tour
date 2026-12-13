package dev.peloton

/** Keeps the builders apart: inside a `stage { }` block you can't call `stage(...)` again by accident. */
@DslMarker
annotation class RouteDsl

/** The whole race route, written as Kotlin code instead of a CSV file. */
data class RouteBook(val race: String, val stages: List<Stage>)

/** Builds a route book: `routeBook("Name") { stage(1, StageType.FLAT) { ... } }`. */
fun routeBook(race: String, build: RouteBookBuilder.() -> Unit): RouteBook =
    RouteBookBuilder(race).apply(build).build()

@RouteDsl
class RouteBookBuilder(private val race: String) {
    private val stages = mutableListOf<Stage>()

    fun stage(number: Int, type: StageType, build: StageBuilder.() -> Unit) {
        stages += StageBuilder(number, type).apply(build).build()
    }

    fun build(): RouteBook {
        check(stages.map { it.number } == (1..stages.size).toList()) { "Stages must be numbered 1, 2, 3 … in order" }
        return RouteBook(race, stages.toList())
    }
}

@RouteDsl
class StageBuilder(private val number: Int, private val type: StageType) {
    var start: String = ""
    var finish: String = ""
    var km: Double = 0.0
    private val sprints = mutableListOf<Double>()
    private val climbs = mutableListOf<Climb>()

    /** A loop that starts and finishes in the same town. */
    fun circuit(town: String) {
        start = town
        finish = town
    }

    fun sprint(atKm: Double) {
        sprints += atKm
    }

    fun climb(name: String, category: Category, atKm: Double) {
        climbs += Climb(name, category, atKm)
    }

    fun build(): Stage {
        check(start.isNotBlank() && finish.isNotBlank()) { "Stage $number needs a start and a finish" }
        check(km > 0) { "Stage $number needs a distance" }
        val outside = (sprints + climbs.map { it.atKm }).filter { it !in 0.0..km }
        check(outside.isEmpty()) { "Stage $number is $km km long, but has points at km $outside" }
        return Stage(number, type, start, finish, km, sprints.sorted(), climbs.sortedBy { it.atKm })
    }
}
