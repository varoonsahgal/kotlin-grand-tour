package dev.peloton

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class CheckedTest {
    private val race = Race.load()

    @Test
    fun `parseOrNull returns null instead of throwing`() {
        assertEquals(RaceTime(16_145), RaceTime.parseOrNull("4:29:05"))
        assertNull(RaceTime.parseOrNull("4:2x:05"))
    }

    @Test
    fun `parseTime rejects 61 minutes`() {
        assertFailsWith<IllegalArgumentException> { parseTime("4:61:05") }
    }

    @Test
    fun `one line can have several problems`() {
        val checked = checkLine(9, "999,4:2x:05,-4,0,0,DSQ", race)
        assertIs<Checked.Invalid>(checked)
        assertEquals(4, checked.problems.size)
    }

    @Test
    fun `the corrected stage 3 file is valid`() {
        val checked = checkResults(File("data/inbox/stage-3-jury.csv").readLines(), race)
        assertIs<Checked.Valid<List<StageResult>>>(checked)
        assertEquals(race.results(3).size, checked.value.size)
    }

    @Test
    fun `the stage 5 jury file reports every problem with its line number`() {
        val checked = checkResults(File("data/inbox/stage-5-jury.csv").readLines(), race)
        assertIs<Checked.Invalid>(checked)
        assertEquals(
            listOf(
                Problem.UnknownRider(5, 999),
                Problem.BadTime(6, "4:2x:05"),
                Problem.DuplicateRider(7, 13, firstLine = 3),
                Problem.NegativeNumber(8, "bonus", -4),
                Problem.UnknownStatus(9, "DSQ"),
                Problem.MissingFields(10, 2),
            ),
            checked.problems,
        )
    }

    @Test
    fun `one Invalid can stand in for any Checked type`() {
        val invalid = Checked.Invalid(listOf(Problem.UnknownRider(1, 999)))
        val results: Checked<List<StageResult>> = invalid
        val rider: Checked<Rider> = invalid
        assertEquals<Any>(results, rider)
    }
}
