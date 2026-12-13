package dev.peloton

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// What the API sends. These are separate from the domain classes, so the JSON can stay
// stable while the model changes, and times go out as "4:11:47" instead of a number of seconds.
// Every nullable field has a default of null: the server leaves nulls out (explicitNulls = false),
// and a client reading the JSON back needs to know what a missing field means.

@Serializable
data class RiderDto(val bib: Int, val name: String, val team: String, val nation: String? = null, val born: Int)

@Serializable
data class ResultDto(val place: Int? = null, val bib: Int, val name: String, val result: String, val gap: String? = null)

@Serializable
data class StandingDto(
    val place: Int,
    val bib: Int,
    val name: String,
    val team: String,
    val time: String? = null,
    val gap: String? = null,
    val points: Int? = null,
)

@Serializable
data class JerseyDto(val jersey: String, val title: String, val bib: Int, val name: String, val team: String)

@Serializable
data class ErrorDto(val error: String)

fun Rider.toDto() = RiderDto(bib, name, team, nation, born)

/** Peloton's HTTP API. Everything is read from [race]. */
fun Application.peloton(race: Race) {
    install(ContentNegotiation) {
        json(Json { prettyPrint = true; explicitNulls = false })
    }
    install(StatusPages) {
        exception<NotFoundException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorDto(cause.message ?: "Not found"))
        }
        exception<BadRequestException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorDto(cause.message ?: "Bad request"))
        }
    }

    routing {
        get("/") {
            call.respondText("🚴 Peloton API · ${race.stages.size} stages · ${race.riders.size} riders")
        }
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = race.rider(bib) ?: throw NotFoundException("No rider with bib $bib")
            call.respond(rider.toDto())
        }
        get("/stages/{number}/results") {
            val number = call.intParameter("number")
            if (race.stages.none { it.number == number }) throw NotFoundException("No stage $number")
            call.respond(stageResults(race, number))
        }
        get("/classifications/{jersey}") {
            val name = call.parameters["jersey"].orEmpty()
            val jersey = Jersey.entries.find { it.slug == name } ?: throw NotFoundException("No jersey called $name")
            call.respond(standings(race, jersey))
        }
        get("/jerseys") {
            call.respond(jerseys(race).map { (jersey, rider) -> JerseyDto(jersey.slug, jersey.title, rider.bib, rider.name, rider.team) })
        }
    }
}

/** A path parameter that must be a whole number: answers 400 Bad Request if it isn't. */
fun ApplicationCall.intParameter(name: String): Int =
    parameters[name]?.toIntOrNull() ?: throw BadRequestException("$name must be a whole number, not '${parameters[name]}'")

/** How a jersey appears in URLs: YELLOW → "yellow", POLKA_DOT → "polka-dot". */
val Jersey.slug: String
    get() = name.lowercase().replace('_', '-')

fun stageResults(race: Race, stage: Int): List<ResultDto> {
    val results = race.results(stage)
    val winnerTime = requireNotNull(results.first().time)
    return results.mapIndexed { index, result ->
        val time = result.time
        ResultDto(
            place = if (result.finished) index + 1 else null,
            bib = result.bib,
            name = race.nameOf(result.bib),
            result = describe(result.outcome),
            gap = if (result.finished && time != null && index > 0) (time - winnerTime).asGap() else null,
        )
    }
}

fun standings(race: Race, jersey: Jersey): List<StandingDto> = when (jersey) {
    Jersey.YELLOW -> generalClassification(race).toDtos()
    Jersey.WHITE -> youngRiderClassification(race).toDtos()
    Jersey.GREEN -> pointsClassification(race).toPointsDtos()
    Jersey.POLKA_DOT -> mountainsClassification(race).toPointsDtos()
}

private fun List<TimeStanding>.toDtos() = mapIndexed { index, s ->
    StandingDto(index + 1, s.rider.bib, s.rider.name, s.rider.team, time = s.time.toString(), gap = if (index == 0) null else s.gap.asGap())
}

private fun List<PointsStanding>.toPointsDtos() = mapIndexed { index, s ->
    StandingDto(index + 1, s.rider.bib, s.rider.name, s.rider.team, points = s.points)
}
