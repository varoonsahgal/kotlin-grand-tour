package dev.peloton

import dev.peloton.Category.CAT_1
import dev.peloton.Category.CAT_2
import dev.peloton.Category.CAT_3
import dev.peloton.Category.CAT_4
import dev.peloton.Category.HC
import dev.peloton.StageType.FLAT
import dev.peloton.StageType.HILLY
import dev.peloton.StageType.MOUNTAIN
import dev.peloton.StageType.TIME_TRIAL

/** The 2026 route. It used to live in data/stages.csv. */
val kotlinIslandGrandTour = routeBook("Kotlin Island Grand Tour 2026") {
    stage(1, TIME_TRIAL) {
        circuit("Kotlin Harbour")
        km = 8.4
    }
    stage(2, FLAT) {
        start = "Kotlin Harbour"
        finish = "Lighthouse Point"
        km = 182.5
        sprint(atKm = 96.0)
        climb("Lighthouse Hill", CAT_4, atKm = 140.5)
    }
    stage(3, HILLY) {
        start = "Lighthouse Point"
        finish = "Granite Ridge"
        km = 164.0
        sprint(atKm = 82.0)
        climb("Smart Cast Climb", CAT_3, atKm = 104.0)
        climb("Granite Wall", CAT_2, atKm = 158.5)
    }
    stage(4, MOUNTAIN) {
        start = "Granite Ridge"
        finish = "Mount Bytecode"
        km = 151.2
        sprint(atKm = 61.0)
        climb("Col des Lambdas", CAT_1, atKm = 97.5)
        climb("Mount Bytecode", HC, atKm = 151.2)
    }
    stage(5, FLAT) {
        start = "Bytecode Valley"
        finish = "Port Gradle"
        km = 196.8
        climb("Valley Rise", CAT_4, atKm = 45.0)
        sprint(atKm = 110.0)
    }
    stage(6, MOUNTAIN) {
        start = "Port Gradle"
        finish = "Coroutine Pass"
        km = 178.3
        climb("Suspend Saddle", CAT_2, atKm = 58.0)
        sprint(atKm = 70.0)
        climb("Deadlock Ridge", CAT_1, atKm = 121.0)
        climb("Coroutine Pass", HC, atKm = 178.3)
    }
    stage(7, FLAT) {
        circuit("Kotlin City")
        km = 115.0
        sprint(atKm = 64.0)
    }
}
