package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RouteBookTest {

    @Test
    fun `the route book has the seven stages that used to be in stages csv`() {
        val stages = kotlinIslandGrandTour.stages
        assertEquals(7, stages.size)
        assertEquals(Stage(1, StageType.TIME_TRIAL, "Kotlin Harbour", "Kotlin Harbour", 8.4), stages.first())
        assertEquals(996.2, stages.sumOf { it.km }, absoluteTolerance = 0.001)
    }

    @Test
    fun `two mountain stages finish on a summit`() {
        assertEquals(listOf(4, 6), kotlinIslandGrandTour.stages.filter { it.summitFinish }.map { it.number })
    }

    @Test
    fun `a climb past the finish line is rejected`() {
        val error = assertFailsWith<IllegalStateException> {
            routeBook("Broken") {
                stage(1, StageType.HILLY) {
                    circuit("Anywhere")
                    km = 100.0
                    climb("Too Far", Category.CAT_3, atKm = 120.0)
                }
            }
        }
        assertEquals("Stage 1 is 100.0 km long, but has points at km [120.0]", error.message)
    }

    @Test
    fun `stages must be numbered in order`() {
        assertFailsWith<IllegalStateException> {
            routeBook("Broken") {
                stage(2, StageType.FLAT) { circuit("Anywhere"); km = 50.0 }
            }
        }
    }

    @Test
    fun `the profile marks sprints and climbs on the road`() {
        val road = profile(kotlinIslandGrandTour.stages[3]).lines()[1]
        assertEquals(1, road.count { it == 'S' })
        assertEquals(2, road.count { it == '▲' })
        assertTrue(road.trim().endsWith('▲'))
    }

    @Test
    fun `extension properties read like the race radio`() {
        assertEquals(RaceTime(133), 2.minutes + 13.seconds)
        assertEquals("+2:13", (2.minutes + 13.seconds).asGap())
    }
}
