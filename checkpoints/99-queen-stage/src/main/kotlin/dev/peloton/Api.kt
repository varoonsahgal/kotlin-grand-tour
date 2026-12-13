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
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.server.sse.sse
import io.ktor.sse.ServerSentEvent
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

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

@Serializable
data class ProblemDto(val line: Int, val problem: String)

@Serializable
data class CorrectionDto(val stage: Int, val results: Int, val changed: List<String>)

@Serializable
data class LiveEventDto(val km: Double, val headline: String)

@Serializable
data class TeamStandingDto(val place: Int, val team: String, val time: String, val gap: String? = null)

@Serializable
data class JuryDecisionDto(val stage: Int, val changes: List<String>)

fun Rider.toDto() = RiderDto(bib, name, team, nation, born)

private val json = Json { prettyPrint = true; explicitNulls = false }

/** Peloton's HTTP API. Every request reads the race as it stands at that moment from [desk]. */
fun Application.peloton(desk: RaceDesk) {
    install(ContentNegotiation) { json(json) }
    install(SSE)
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
            val race = desk.race
            call.respondText("🚴 Peloton API · ${race.stages.size} stages · ${race.riders.size} riders")
        }
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = desk.race.rider(bib) ?: throw NotFoundException("No rider with bib $bib")
            call.respond(rider.toDto())
        }
        get("/stages/{number}/results") {
            val race = desk.race
            call.respond(stageResults(race, call.stageParameter(race)))
        }
        get("/classifications/teams") {
            call.respond(teamClassification(desk.race).mapIndexed { index, standing ->
                TeamStandingDto(index + 1, standing.team, standing.time.toString(), if (index == 0) null else standing.gap.asGap())
            })
        }
        get("/classifications/{jersey}") {
            val name = call.parameters["jersey"].orEmpty()
            val jersey = Jersey.entries.find { it.slug == name } ?: throw NotFoundException("No jersey called $name")
            call.respond(standings(desk.race, jersey))
        }
        get("/jerseys") {
            call.respond(jerseys(desk.race).map { (jersey, rider) -> JerseyDto(jersey.slug, jersey.title, rider.bib, rider.name, rider.team) })
        }
        post("/stages/{number}/corrections") {
            val race = desk.race
            val stage = call.stageParameter(race)
            when (val checked = checkResults(call.receiveText().lines(), race)) {
                is Checked.Invalid -> call.respond(
                    HttpStatusCode.UnprocessableEntity,
                    checked.problems.map { ProblemDto(it.line, it.message) },
                )
                is Checked.Valid -> {
                    val correction = desk.applyCorrection(stage, checked.value)
                    call.respond(CorrectionDto(stage, checked.value.size, correction.changes.map { race.nameOf(it.after.bib) }))
                }
            }
        }
        get("/stages/{number}/corrections") {
            val race = desk.race
            val stage = call.stageParameter(race)
            call.respond(desk.history.filter { it.stage == stage }.map { correction ->
                JuryDecisionDto(stage, correction.changes.map { "${race.nameOf(it.after.bib)}: ${describe(it)}" })
            })
        }
        sse("/live/{number}") {
            val race = desk.race
            val stage = call.stageParameter(race)
            val tick = call.request.queryParameters["tick"]?.toLongOrNull() ?: 150
            // Alerts only for clients that ask for them (?alert=5), so existing clients get the same stream as before.
            val alert = call.request.queryParameters["alert"]?.toIntOrNull()
            val events = liveStage(race, stage, tick.milliseconds)
            (if (alert == null) events else events.withBreakawayAlert(RaceTime(alert))).collect { event ->
                // Compact JSON: one event, one data: line.
                send(ServerSentEvent(data = Json.encodeToString(LiveEventDto(event.km, event.headline(race))), event = event.kind))
            }
        }
    }
}

/** A path parameter that must be a whole number: answers 400 Bad Request if it isn't. */
fun ApplicationCall.intParameter(name: String): Int =
    parameters[name]?.toIntOrNull() ?: throw BadRequestException("$name must be a whole number, not '${parameters[name]}'")

/** The {number} path parameter, checked against the race's stages: 400 if it isn't a number, 404 if there's no such stage. */
fun ApplicationCall.stageParameter(race: Race): Int {
    val number = intParameter("number")
    if (race.stages.none { it.number == number }) throw NotFoundException("No stage $number")
    return number
}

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

/** What a jury correction changed for one rider, for example "bonus 3 → 0, sprint 20 → 0". */
fun describe(change: Change): String {
    val (before, after) = change
    return listOfNotNull(
        "result ${describe(before.outcome)} → ${describe(after.outcome)}".takeIf { describe(before.outcome) != describe(after.outcome) },
        "bonus ${before.bonus} → ${after.bonus}".takeIf { before.bonus != after.bonus },
        "sprint ${before.sprint} → ${after.sprint}".takeIf { before.sprint != after.sprint },
        "kom ${before.kom} → ${after.kom}".takeIf { before.kom != after.kom },
    ).joinToString(", ")
}
