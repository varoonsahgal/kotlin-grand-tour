package dev.peloton

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LiveRaceTest {
    private val race = Race.load()

    @Test
    fun `stage 4 has eleven events in road order, ending with the finish`() {
        val events = raceEvents(race, 4)
        assertEquals(11, events.size)
        assertEquals(events.sortedBy { it.km }, events)
        assertEquals(RaceEvent.StageWon(151.2, 41, RaceTime.parse("4:11:47")), events.last())
    }

    @Test
    fun `the live feed sends one event per tick`() = runTest {
        val events = liveStage(race, 4).toList()
        assertEquals(11, events.size)
        assertEquals(11 * 150L, currentTime)
    }

    @Test
    fun `gap changes leave out repeats`() = runTest {
        val gaps = liveStage(race, 6).gapChanges().toList()
        assertEquals(gaps.distinct(), gaps)
        assertEquals(gaps.zipWithNext().size, gaps.size - 1)
    }

    @Test
    fun `the biggest gap so far never goes down`() = runTest {
        val biggest = liveStage(race, 4).biggestGapSoFar().toList()
        assertEquals(RaceTime.ZERO, biggest.first())
        assertTrue(biggest.zipWithNext().all { (before, after) -> after >= before })
    }

    @Test
    fun `a slow collector with conflate skips events it had no time for`() = runTest {
        val seen = mutableListOf<RaceEvent>()
        liveStage(race, 4).conflate().collect { seen += it; delay(400) }
        assertTrue(seen.size < 11)
        assertEquals(raceEvents(race, 4).last(), seen.last())
    }

    @Test
    fun `the scoreboard holds the latest state of the stage`() = runTest {
        val board = liveStage(race, 4).scoreboard(race, backgroundScope)
        assertEquals(Scoreboard(), board.value)
        val final = board.first { it.finished }
        assertEquals(Scoreboard(151.2, RaceTime(7), "Iñigo Sarasola wins in 4:11:47", finished = true), final)
        assertEquals(11 * 150L, currentTime)
    }
}
