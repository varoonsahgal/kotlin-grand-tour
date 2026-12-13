package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CsvTest {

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
        assertEquals(StageResult(41, 15_107, 10, 0, 40, null), parseResult("41,4:11:47,10,0,40,"))
    }

    @Test
    fun `a rider who didn't finish has no time`() {
        val result = parseResult("94,,0,0,0,DNF")
        assertNull(result?.time)
        assertEquals("DNF", result?.status)
    }

    @Test
    fun `a rider outside the time limit keeps a time`() {
        assertEquals(StageResult(106, 20_739, 0, 0, 0, "OTL"), parseResult("106,5:45:39,0,0,0,OTL"))
    }

    @Test
    fun `the start list has 72 riders`() {
        assertEquals(72, readRiders().size)
    }

    @Test
    fun `stage 2 was won by bib 13 in 4 hours 15 minutes 32 seconds`() {
        val winner = readResults(2).first()
        assertEquals(13, winner.bib)
        assertEquals(parseTime("4:15:32"), winner.time)
    }

    @Test
    fun `one rider abandoned on stage 4`() {
        assertEquals(listOf(94), readResults(4).filter { it.status == "DNF" }.map { it.bib })
    }
}
