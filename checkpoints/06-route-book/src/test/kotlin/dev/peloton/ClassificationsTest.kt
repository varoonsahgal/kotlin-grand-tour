package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals

class ClassificationsTest {
    private val race = Race.load()

    @Test
    fun `Andrés Quintanar wins the race by one second`() {
        val (winner, second) = generalClassification(race)
        assertEquals("Andrés Quintanar", winner.rider.name)
        assertEquals("Mats Halvorsen", second.rider.name)
        assertEquals(RaceTime(1), second.gap)
    }

    @Test
    fun `without bonus seconds Mats Halvorsen would have won by three`() {
        val (winner, second) = generalClassification(race, withBonuses = false)
        assertEquals("Mats Halvorsen", winner.rider.name)
        assertEquals(RaceTime(3), second.gap)
    }

    @Test
    fun `riders who abandoned are not classified`() {
        val classified = generalClassification(race).map { it.rider.bib }
        assertEquals(69, classified.size)
        assertEquals(emptyList(), listOf(94, 115, 106).filter { it in classified })
    }

    @Test
    fun `the time trial winner leads after stage 1`() {
        assertEquals("Lars Brekke", generalClassification(race, afterStage = 1).first().rider.name)
    }

    @Test
    fun `the sprinter wins the points jersey`() {
        assertEquals(PointsStanding(race.riders.getValue(13), 166), pointsClassification(race).first())
    }

    @Test
    fun `the climber wins the mountains jersey`() {
        assertEquals(PointsStanding(race.riders.getValue(41), 75), mountainsClassification(race).first())
    }

    @Test
    fun `only riders born in 2001 or later race for the white jersey`() {
        val young = youngRiderClassification(race)
        assertEquals("Jonas Vermeulen", young.first().rider.name)
        assertEquals(RaceTime.ZERO, young.first().gap)
        assertEquals(true, young.all { it.rider.born >= 2001 })
    }

    @Test
    fun `four different riders wear the four jerseys`() {
        assertEquals(4, jerseys(race).values.toSet().size)
    }
}
