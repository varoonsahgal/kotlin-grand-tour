package dev.peloton

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The gap between the leaders and the first chasers at [km], as one source reported it. */
data class TimeCheck(val source: String, val km: Double, val gap: RaceTime)

/** Thrown by a feed whose radio link is down. */
class FeedDownException(feed: String) : RuntimeException("$feed is down")

/** Somewhere the race director can ask for a time check. Asking takes a while, like a radio call. */
interface TimingFeed {
    val name: String
    suspend fun timeCheck(stage: Int, km: Double): TimeCheck
}

/**
 * A feed that answers after [latency]. It works the gap out from the stage results: the gap at the finish
 * between the front group and the next one, scaled to how far into the stage [km] is, plus its own [error].
 */
class SimulatedFeed(
    override val name: String,
    private val latency: Duration,
    private val race: Race,
    private val error: Int = 0,
) : TimingFeed {
    override suspend fun timeCheck(stage: Int, km: Double): TimeCheck {
        delay(latency)
        return TimeCheck(name, km, RaceTime(gapAt(race, stage, km) + error))
    }
}

/** A feed that always fails, after [latency]. */
class BrokenFeed(override val name: String, private val latency: Duration = 100.milliseconds) : TimingFeed {
    override suspend fun timeCheck(stage: Int, km: Double): TimeCheck {
        delay(latency)
        throw FeedDownException(name)
    }
}

/** The gap in seconds between the front group and the next group, scaled to [km]. */
fun gapAt(race: Race, stage: Int, km: Double): Int {
    val groups = race.results(stage).groupsOnTheRoad()
    val front = requireNotNull(groups[0].first().time)
    val chasers = requireNotNull(groups.getOrNull(1)?.first()?.time ?: front)
    return ((chasers - front).seconds * km / race.stage(stage).km).roundToInt()
}

/** The three feeds Peloton uses: the race motorbike, the TV helicopter and the race radio. */
fun standardFeeds(race: Race): List<TimingFeed> = listOf(
    SimulatedFeed("moto", 300.milliseconds, race),
    SimulatedFeed("helicopter", 500.milliseconds, race, error = 1),
    SimulatedFeed("radio", 200.milliseconds, race),
)

/** Asks the feeds one after another. It takes as long as all of them added up. */
suspend fun timeChecksInTurn(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> =
    feeds.map { it.timeCheck(stage, km) }

/** Asks every feed at once. It takes as long as the slowest; if one fails, the others are cancelled. */
suspend fun timeChecksAtOnce(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> = coroutineScope {
    feeds.map { feed -> async { feed.timeCheck(stage, km) } }.awaitAll()
}

/** Asks every feed at once, waits at most [patience], and leaves out feeds that are too slow or down. */
suspend fun timeChecksWithin(feeds: List<TimingFeed>, stage: Int, km: Double, patience: Duration): List<TimeCheck> =
    coroutineScope {
        feeds.map { feed ->
            async {
                try {
                    withTimeoutOrNull(patience) { feed.timeCheck(stage, km) }
                } catch (e: FeedDownException) {
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }
