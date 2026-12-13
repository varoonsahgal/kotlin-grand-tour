package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals

class StageReportTest {
    private val race = Race.load()

    @Test
    fun `finishers leave out riders who didn't finish`() {
        val results = race.results(4)
        assertEquals(results.size - 1, results.finishers().size)
    }

    @Test
    fun `in a time trial riders finish alone, in a sprint they finish together`() {
        assertEquals(44, race.results(1).groupsOnTheRoad().size)
        assertEquals(3, race.results(2).groupsOnTheRoad().size)
    }

    @Test
    fun `the front group on stage 4 is the winner alone`() {
        assertEquals(listOf(41), race.results(4).groupsOnTheRoad().first().map { it.bib })
    }

    @Test
    fun `the team of the day counts each team's three best times`() {
        assertEquals("Coroutine Cycling" to RaceTime(54_725), teamOfTheDay(race.results(6), race.riders))
    }

    @Test
    fun `the lanterne rouge is the last finisher, not a rider outside the time limit`() {
        assertEquals(33, race.results(2).lanterneRouge()?.bib)
    }

    @Test
    fun `top scorers are sorted by the points you choose`() {
        assertEquals(listOf(41, 52, 1), race.results(4).topScorers(3) { it.kom }.map { it.bib })
    }

    @Test
    fun `nations in the top 10 count blank nations as a dash`() {
        assertEquals(1, nationsInTop(race.results(4), race.riders, 10).toMap()["—"])
    }

    @Test
    fun `the race has seven stages`() {
        assertEquals(7, race.stages.size)
    }
}
