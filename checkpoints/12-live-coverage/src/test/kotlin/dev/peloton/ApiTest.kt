package dev.peloton

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ApiTest {
    private val race = Race.load()

    /** Starts Peloton in memory, with no network, and gives the test a client that reads JSON. */
    private fun peloton(test: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        application { peloton(RaceDesk(race)) }
        test(createClient { install(ContentNegotiation) { json() } })
    }

    @Test
    fun `the home page says hello`() = peloton { client ->
        assertEquals("🚴 Peloton API · 7 stages · 72 riders", client.get("/").bodyAsText())
    }

    @Test
    fun `a rider by bib`() = peloton { client ->
        assertEquals(RiderDto(41, "Iñigo Sarasola", "Smart Cast CC", "ESP", 1997), client.get("/riders/41").body())
    }

    @Test
    fun `an unknown bib is 404 with a message`() = peloton { client ->
        val response = client.get("/riders/999")
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals(ErrorDto("No rider with bib 999"), response.body())
    }

    @Test
    fun `a bib that isn't a number is 400`() = peloton { client ->
        val response = client.get("/riders/abc")
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(ErrorDto("bib must be a whole number, not 'abc'"), response.body())
    }

    @Test
    fun `stage results list every rider, with riders who didn't finish last`() = peloton { client ->
        val results: List<ResultDto> = client.get("/stages/4/results").body()
        assertEquals(72, results.size)
        assertEquals(ResultDto(1, 41, "Iñigo Sarasola", "4:11:47"), results.first())
        assertEquals(ResultDto(null, 94, "Kenji Moriyama", "DNF"), results.last())
    }

    @Test
    fun `the yellow jersey classification has times and gaps`() = peloton { client ->
        val (first, second) = client.get("/classifications/yellow").body<List<StandingDto>>()
        assertEquals("Andrés Quintanar", first.name)
        assertNull(first.gap)
        assertEquals("+0:01", second.gap)
    }

    @Test
    fun `the jerseys endpoint names all four leaders`() = peloton { client ->
        val jerseys: List<JerseyDto> = client.get("/jerseys").body()
        assertEquals(listOf("yellow", "green", "polka-dot", "white"), jerseys.map { it.jersey })
    }

    @Test
    fun `an unknown jersey is 404`() = peloton { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/classifications/pink").status)
    }
}
