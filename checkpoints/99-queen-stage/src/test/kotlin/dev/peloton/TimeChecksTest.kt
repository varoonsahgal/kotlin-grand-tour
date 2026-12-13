package dev.peloton

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// currentTime reads the test's virtual clock. It still needs an opt-in in kotlinx-coroutines 1.11.
@OptIn(ExperimentalCoroutinesApi::class)
class TimeChecksTest {
    private val race = Race.load()
    private val feeds = standardFeeds(race)

    @Test
    fun `the gap at km 120 of stage 6 is 8 seconds`() {
        assertEquals(8, gapAt(race, stage = 6, km = 120.0))
    }

    @Test
    fun `asking in turn takes as long as all the feeds added up`() = runTest {
        val checks = timeChecksInTurn(feeds, stage = 6, km = 120.0)
        assertEquals(listOf("moto", "helicopter", "radio"), checks.map { it.source })
        assertEquals(1_000, currentTime)
    }

    @Test
    fun `asking at once takes as long as the slowest feed`() = runTest {
        timeChecksAtOnce(feeds, stage = 6, km = 120.0)
        assertEquals(500, currentTime)
    }

    @Test
    fun `one broken feed cancels the others`() = runTest {
        var slowFeedCancelled = false
        val slowFeed = object : TimingFeed {
            override val name = "slow"
            override suspend fun timeCheck(stage: Int, km: Double): TimeCheck {
                try {
                    delay(10.seconds)
                    error("never gets here")
                } catch (e: CancellationException) {
                    slowFeedCancelled = true
                    throw e
                }
            }
        }
        assertFailsWith<FeedDownException> { timeChecksAtOnce(listOf(slowFeed, BrokenFeed("photo-finish")), 6, 120.0) }
        assertTrue(slowFeedCancelled)
        assertEquals(100, currentTime)
    }

    @Test
    fun `asking with patience leaves out slow and broken feeds`() = runTest {
        val checks = timeChecksWithin(feeds + BrokenFeed("photo-finish"), 6, 120.0, patience = 400.milliseconds)
        assertEquals(listOf("moto", "radio"), checks.map { it.source })
        assertEquals(400, currentTime)
    }
}
