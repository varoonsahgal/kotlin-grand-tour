package dev.peloton

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class LiveCoverageTest {
    private val race = Race.load()

    @Test
    fun `the live stream sends every event of the stage`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(SSE) }
        client.sse("/live/4?tick=1") {
            val events = incoming.toList()
            assertEquals(11, events.size)
            assertEquals("finish", events.last().event)
            assertEquals(
                LiveEventDto(151.2, "Iñigo Sarasola wins the stage in 4:11:47"),
                Json.decodeFromString<LiveEventDto>(events.last().data.orEmpty()),
            )
        }
    }

    @Test
    fun `a broken correction is 422 with every problem`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(ContentNegotiation) { json() } }
        val response = client.post("/stages/5/corrections") {
            contentType(ContentType.Text.CSV)
            setBody(File("data/inbox/stage-5-jury.csv").readText())
        }
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        assertEquals(ProblemDto(5, "bib 999 is not on the start list"), response.body<List<ProblemDto>>().first())
        assertEquals(6, response.body<List<ProblemDto>>().size)
    }

    @Test
    fun `a valid correction replaces the stage's results`() = testApplication {
        val desk = RaceDesk(race)
        application { peloton(desk) }
        val client = createClient { install(ContentNegotiation) { json() } }
        val response = client.post("/stages/3/corrections") {
            contentType(ContentType.Text.CSV)
            setBody(File("data/inbox/stage-3-jury.csv").readText())
        }
        assertEquals(CorrectionDto(stage = 3, results = 72, changed = listOf("Emil Sandvik")), response.body())
        assertEquals(0, desk.race.results(3).single { it.bib == 45 }.bonus)
        assertEquals(3, race.results(3).single { it.bib == 45 }.bonus)
    }

    @Test
    fun `a correction for a stage that doesn't exist is 404`() = testApplication {
        application { peloton(RaceDesk(race)) }
        assertEquals(HttpStatusCode.NotFound, client.post("/stages/9/corrections") { setBody("") }.status)
    }
}
