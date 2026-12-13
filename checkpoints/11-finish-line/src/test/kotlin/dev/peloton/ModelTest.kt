package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelTest {

    @Test
    fun `race times add, subtract and compare`() {
        val winner = RaceTime.parse("4:11:47")
        val chaser = RaceTime.parse("4:11:55")
        assertEquals(RaceTime(8), chaser - winner)
        assertEquals(RaceTime.parse("8:23:42"), winner + chaser)
        assertTrue(winner < chaser)
    }

    @Test
    fun `a race time prints as h mm ss`() {
        assertEquals("Stage time 4:11:47", "Stage time ${RaceTime(15_107)}")
    }

    @Test
    fun `stage types carry their points table`() {
        assertEquals(50, StageType.FLAT.pointsFor(1))
        assertEquals(1, StageType.MOUNTAIN.pointsFor(15))
        assertEquals(0, StageType.HILLY.pointsFor(16))
    }

    @Test
    fun `data classes compare by value and copy with changes`() {
        val result = StageResult(13, Outcome.Finished(RaceTime(15_332), bonus = 10))
        val corrected = result.copy(sprint = 20)
        assertEquals(StageResult(13, Outcome.Finished(RaceTime(15_332), bonus = 10), sprint = 20), corrected)
        assertEquals(result.bib, corrected.bib)
    }

    @Test
    fun `every outcome has a label`() {
        val labels = listOf(
            Outcome.Finished(RaceTime(598), bonus = 0),
            Outcome.OutsideTimeLimit(RaceTime(20_739)),
            Outcome.DidNotFinish,
            Outcome.DidNotStart,
        ).map { describe(it) }
        assertEquals(listOf("0:09:58", "OTL", "DNF", "DNS"), labels)
    }

    @Test
    fun `stage 5 has a rider who didn't start`() {
        val race = Race.load()
        assertEquals("Quentin Royer", race.results(5).single { it.outcome == Outcome.DidNotStart }.let { race.nameOf(it.bib) })
    }
}
