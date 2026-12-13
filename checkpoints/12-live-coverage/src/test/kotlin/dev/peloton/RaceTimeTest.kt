package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RaceTimeTest {

    @Test
    fun `formats a stage time as h mm ss`() {
        assertEquals("4:15:32", formatTime(15_332))
    }

    @Test
    fun `pads minutes and seconds but not hours`() {
        assertEquals("0:09:58", formatTime(598))
    }

    @Test
    fun `parses a stage time`() {
        assertEquals(15_332, parseTime("4:15:32"))
    }

    @Test
    fun `parsing ignores spaces around the time`() {
        assertEquals(598, parseTime(" 0:09:58 "))
    }

    @Test
    fun `parsing rejects a time without three parts`() {
        assertFailsWith<IllegalArgumentException> { parseTime("15:32") }
    }

    @Test
    fun `the same time is s t`() {
        assertEquals("s.t.", formatGap(0))
    }

    @Test
    fun `a gap under an hour shows minutes and seconds`() {
        assertEquals("+0:08", formatGap(8))
        assertEquals("+3:29", formatGap(209))
    }

    @Test
    fun `a gap of an hour or more shows hours`() {
        assertEquals("+1:02:03", formatGap(3_723))
    }

    @Test
    fun `average speed is km per hour`() {
        assertEquals(42.85, averageSpeed(182.5, 15_332), absoluteTolerance = 0.01)
    }
}
