package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals

class StageReportTest {
    private val riders = readRiders().associateBy { it.bib }

    @Test
    fun `finishers leave out riders who didn't finish`() {
        val results = readResults(4)
        assertEquals(results.size - 1, finishers(results).size)
    }

    @Test
    fun `in a time trial riders finish alone, in a sprint they finish together`() {
        assertEquals(44, groupsOnTheRoad(readResults(1)).size)
        assertEquals(3, groupsOnTheRoad(readResults(2)).size)
    }

    @Test
    fun `the front group on stage 4 is the winner alone`() {
        assertEquals(listOf(41), groupsOnTheRoad(readResults(4)).first().map { it.bib })
    }

    @Test
    fun `the team of the day counts each team's three best times`() {
        assertEquals("Coroutine Cycling" to 54_725, teamOfTheDay(readResults(6), riders))
    }

    @Test
    fun `the lanterne rouge is the last finisher, not a rider outside the time limit`() {
        assertEquals(33, lanterneRouge(readResults(2))?.bib)
    }

    @Test
    fun `top scorers are sorted by the points you choose`() {
        assertEquals(listOf(41, 52, 1), topScorers(readResults(4), 3) { it.kom }.map { it.bib })
    }

    @Test
    fun `nations in the top 10 count blank nations as a dash`() {
        assertEquals(1, nationsInTop(readResults(4), riders, 10).toMap()["—"])
    }

    @Test
    fun `the race has seven stages`() {
        assertEquals(7, readStages().size)
    }
}
