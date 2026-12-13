package dev.peloton

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Queen Stage acceptance tests. Make them all pass. */
class QueenStageTest {
    private val race = Race.load()

    // Part 1 · The team classification

    @Test
    fun `Sealed Class Racing wins the team classification`() {
        val teams = teamClassification(race)
        assertEquals(12, teams.size)
        assertEquals(TeamStanding("Sealed Class Racing", RaceTime.parse("74:48:06"), RaceTime.ZERO), teams.first())
        assertEquals("Extension Velo" to RaceTime(33), teams[1].let { it.team to it.gap })
    }

    @Test
    fun `team gaps start at zero and never go down`() {
        val gaps = teamClassification(race).map { it.gap }
        assertEquals(RaceTime.ZERO, gaps.first())
        assertTrue(gaps.zipWithNext().all { (before, after) -> after >= before })
    }

    @Test
    fun `after stage 1 the team classification leader is the team of the day`() {
        val leader = teamClassification(race, afterStage = 1).first()
        assertEquals(teamOfTheDay(race.results(1), race.riders), leader.team to leader.time)
    }

    // Part 2 · The team classification on the API

    @Test
    fun `GET classifications teams lists every team, leader first`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(ContentNegotiation) { json() } }
        val teams: List<TeamStandingDto> = client.get("/classifications/teams").body()
        assertEquals(12, teams.size)
        assertEquals(TeamStandingDto(1, "Sealed Class Racing", "74:48:06"), teams.first())
        assertEquals("+55:57", teams.last().gap)
    }

    // Part 3 · Breakaway alerts on the live feed

    @Test
    fun `one alert, right after the first gap check that reaches the threshold`() = runTest {
        val events = liveStage(race, 6).withBreakawayAlert(RaceTime(5)).toList()
        val alerts = events.filterIsInstance<RaceEvent.BreakawayAlert>()
        assertEquals(listOf(RaceEvent.BreakawayAlert(80.0, RaceTime(5))), alerts)
        val alertAt = events.indexOf(alerts.single())
        assertEquals(RaceEvent.GapCheck(80.0, RaceTime(5)), events[alertAt - 1])
    }

    @Test
    fun `no alert when the gap never reaches the threshold`() = runTest {
        val events = liveStage(race, 2).withBreakawayAlert(RaceTime(30)).toList()
        assertEquals(raceEvents(race, 2), events)
    }

    @Test
    fun `the scoreboard shows the alert`() {
        val board = Scoreboard().after(RaceEvent.BreakawayAlert(80.0, RaceTime(5)), race)
        assertEquals("Breakaway! +0:05 at km 80.0", board.latest)
    }

    @Test
    fun `the live stream sends the alert as a breakaway event`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(SSE) }
        client.sse("/live/6?tick=1&alert=5") {
            val kinds = incoming.toList().map { it.event }
            assertEquals(1, kinds.count { it == "breakaway" })
        }
    }

    // Part 4 · The jury strikes

    @Test
    fun `no jury decisions until a correction is applied`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(ContentNegotiation) { json() } }
        assertEquals(emptyList(), client.get("/stages/7/corrections").body<List<JuryDecisionDto>>())
    }

    @Test
    fun `the stage 7 jury decision moves the yellow jersey`() = testApplication {
        application { peloton(RaceDesk(race)) }
        val client = createClient { install(ContentNegotiation) { json() } }
        client.post("/stages/7/corrections") {
            contentType(ContentType.Text.CSV)
            setBody(File("data/inbox/stage-7-jury.csv").readText())
        }
        val yellow = client.get("/jerseys").body<List<JerseyDto>>().first { it.jersey == "yellow" }
        assertEquals("Mats Halvorsen", yellow.name)
        assertEquals(
            listOf(JuryDecisionDto(7, listOf("Andrés Quintanar: bonus 3 → 0, sprint 20 → 0"))),
            client.get("/stages/7/corrections").body<List<JuryDecisionDto>>(),
        )
    }
}
