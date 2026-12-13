package dev.peloton

import dev.peloton.Outcome.DidNotFinish
import dev.peloton.Outcome.Finished
import dev.peloton.Outcome.OutsideTimeLimit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CsvTest {
    private val race = Race.load()

    @Test
    fun `parses a rider`() {
        assertEquals(
            Rider(13, "Kai Lindqvist", "Lambda Velo", "SWE", 1997),
            parseRider("13,Kai Lindqvist,Lambda Velo,SWE,1997"),
        )
    }

    @Test
    fun `a blank nation is null`() {
        assertNull(parseRider("25,Grégoire Masson,Null Safety Pro,,1995")?.nation)
    }

    @Test
    fun `the header, comments and blank lines are not riders`() {
        assertNull(parseRider("bib,name,team,nation,born"))
        assertNull(parseRider("# Kotlin Island Grand Tour 2026 · official start list"))
        assertNull(parseRider(""))
    }

    @Test
    fun `parses a finisher's result`() {
        assertEquals(
            StageResult(41, Finished(RaceTime(15_107), bonus = 10), sprint = 0, kom = 40),
            parseResult("41,4:11:47,10,0,40,"),
        )
    }

    @Test
    fun `a rider who didn't finish has no time`() {
        val result = parseResult("94,,0,0,0,DNF")
        assertEquals(DidNotFinish, result?.outcome)
        assertNull(result?.time)
    }

    @Test
    fun `a rider outside the time limit keeps a time`() {
        assertEquals(StageResult(106, OutsideTimeLimit(RaceTime(20_739))), parseResult("106,5:45:39,0,0,0,OTL"))
    }

    @Test
    fun `the start list has 72 riders`() {
        assertEquals(72, race.riders.size)
    }

    @Test
    fun `stage 2 was won by bib 13 in 4 hours 15 minutes 32 seconds`() {
        val winner = race.results(2).first()
        assertEquals(13, winner.bib)
        assertEquals(RaceTime.parse("4:15:32"), winner.time)
    }

    @Test
    fun `one rider abandoned on stage 4`() {
        assertEquals(listOf(94), race.results(4).filter { it.outcome == DidNotFinish }.map { it.bib })
    }
}
