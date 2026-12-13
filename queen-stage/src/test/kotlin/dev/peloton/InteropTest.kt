package dev.peloton

import dev.peloton.press.PressOffice
import dev.peloton.transponder.TransponderLog
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InteropTest {
    private val race = Race.load()
    private val log = Path.of("data/transponder/stage-4.log")

    @Test
    fun `Java getters read like Kotlin properties`() {
        val reading = TransponderLog.parseLine("T|41|151.2|15107")
        assertEquals(41, reading?.bib)
        assertEquals(151.2, reading?.km)
    }

    @Test
    fun `with JSpecify a heartbeat line is a nullable reading`() {
        assertNull(TransponderLog.parseLine("HEARTBEAT 10:00:00"))
    }

    @Test
    fun `the Java reader skips the lines it can't read`() {
        assertEquals(143, TransponderLog.readAll(log).size)
    }

    @Test
    fun `one finish time disagrees with the official results`() {
        assertEquals(listOf(Mismatch(61, RaceTime.parse("4:12:06"), RaceTime.parse("4:12:08"))), crossCheck(race, 4, log))
    }

    @Test
    fun `Java code can call Peloton's Kotlin classifications`() {
        assertEquals("Andrés Quintanar wins in 24:48:21, 1 s ahead of Mats Halvorsen.", PressOffice.finalRelease(race))
    }
}
