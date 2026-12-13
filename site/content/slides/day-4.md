---
day: 4
title: "Time Trial: Coroutines and Flow"
summary: Day 4 of the Kotlin Grand Tour. Suspend functions, structured concurrency, timeouts and cancellation, Java's virtual threads, then a live race feed with Flow and StateFlow, all tested in virtual time.
---
<!-- .cover -->
# Kotlin <em>Grand Tour</em>

Day 4 · Time Trial: coroutines and Flow

Two stages against the clock: Peloton waits for many things at once, then goes live

???
Welcome back. Yesterday Peloton became idiomatic and Java-friendly. Today it learns to wait: for three timing feeds at once, then for a whole stage arriving event by event. Ask the room: who has written CompletableFuture chains they'd rather not debug again?

---
<!-- .chalk -->
## Today's route

- **4.1** Road book · Coroutines: wait without blocking
- **4.2** Stage 9 · Time Checks: ask every feed at once
- **4.3** Road book · Flow: a race that arrives over time
- **4.4** Stage 10 · Live Race: stream the stage as a flow

???
Two road books, two stages. Everything comes from one library, kotlinx-coroutines 1.11.0, which Stage 9 adds to the build.

---
<!-- .section -->
4.1 · Road book

## Coroutines

Suspend functions, structured concurrency, timeouts, and tests that never wait.

---
## The question of the day

- Halfway through Stage 6: how far ahead is the breakaway at km 120?
- Three sources: **moto** 300 ms, **helicopter** 500 ms, **radio** 200 ms
- One after another: about a second
- All at once: about half a second, as long as the slowest

???
This is the whole of Stage 9 in four lines. Ask: in Java, how would you ask three slow services at once today? Expect ExecutorService, CompletableFuture, maybe virtual threads. We'll compare at the end of the road book.

---
<!-- .chalk -->
## A suspend function is a café buzzer

- You order, take the buzzer, sit down
- The barista serves the next customer instead of waiting for your milk
- The buzzer calls you back when it's ready
- **A coroutine that waits hands its thread back**

???
One analogy for the whole morning. The thread is the barista. delay is the buzzer. Thread.sleep is standing at the counter staring at the milk jug.

---
<!-- .code -->
## Every feed is a suspend function

```kotlin
interface TimingFeed {
    val name: String
    suspend fun timeCheck(stage: Int, km: Double): TimeCheck
}

override suspend fun timeCheck(stage: Int, km: Double): TimeCheck {
    delay(latency)
    return TimeCheck(name, km, RaceTime(gapAt(race, stage, km) + error))
}
```

???
delay pauses the coroutine, not the thread. The second block is SimulatedFeed's timeCheck. Stress: suspend means "may pause here", not "runs in the background". Calling it starts nothing new.

---
## The compiler keeps track

```text
Suspend function 'suspend fun timeChecksInTurn(…)' can only be
called from a coroutine or another suspend function.
```

- Only suspend code may call suspend code
- Ordinary code starts the first coroutine with **`runBlocking`**
- In `main`, and nowhere else: tests have `runTest`

???
That's the real error, shortened to fit. In the lab students hit it twice on purpose: first in printTimeChecks, then in main, and fix it by following the compiler up to main.

---
<!-- .code -->
## Structured concurrency: no rider left on the road

```kotlin
suspend fun timeChecksAtOnce(
    feeds: List<TimingFeed>, stage: Int, km: Double,
): List<TimeCheck> = coroutineScope {
    feeds.map { feed -> async { feed.timeCheck(stage, km) } }.awaitAll()
}
```

- The scope returns only when **every child** has finished
- One child fails: the scope **cancels the rest** and rethrows

???
Analogy: a team time trial. Start together, finish when the riders are in, and if the team abandons, everyone stops. awaitAll returns results in list order, whatever order they answered in.

---
## `launch` or `async`?

| Start it with | You get | Use it when |
|---|---|---|
| `launch { … }` | a `Job` | you want work done |
| `async { … }` | a `Deferred<T>`, then `await()` | you want a result |

- Java's `allOf(...).join()` lets the other futures run on after a failure
- `coroutineScope` cancels them for you

???
Ask: which one does Peloton need for time checks? async, because we want the answers back.

---
## Timeouts: the time cut

```kotlin
withTimeoutOrNull(patience) { feed.timeCheck(stage, km) }
```

- Too slow? The work is **cancelled**, and you get `null`
- Cancellation is cooperative: it lands at **suspension points**
- It arrives as a `CancellationException`: catch `FeedDownException`, never `Exception`

???
Riders outside the time limit are out of the race: Peloton's results mark them OTL. Same idea. The narrow catch matters: catch Exception or use runCatching around a suspend call and a cancelled coroutine carries on.

---
## Blocking breaks all of it

| Feeds that wait with | at once | within 400 ms |
|---|---|---|
| `delay` | 507–515 ms | 406–409 ms, helicopter cut |
| `Thread.sleep` | 1,017–1,020 ms | 1,117–1,124 ms, helicopter kept |

- `Thread.sleep` compiles fine in a suspend function
- It holds the one thread, so nothing overlaps and nothing can be cancelled

???
Real runs, three each. The second row is the trap: no compiler error, just slow code and a timeout that does nothing. If a library only blocks, move it to Dispatchers.IO.

---
## Coroutines and Java's virtual threads

| | Virtual threads | Coroutines |
|---|---|---|
| You write | plain blocking code | `suspend` functions |
| Blocking libraries | get cheaper as they are | move to `Dispatchers.IO` |
| Structured concurrency | preview in JDK 25 | stable |
| Streams of values | not included | Flow |

They mix: `Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`

???
Be fair. Virtual threads are standard since Java 21 and need no flag on JDK 25; they're the cheap upgrade for a blocking Java codebase. StructuredTaskScope still fails to compile without --enable-preview on JDK 25. In Kotlin code, coroutines bring structure, cancellation and Flow.

---
<!-- .code -->
## Tests that never wait

```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
class TimeChecksTest {
    @Test
    fun `asking at once takes as long as the slowest feed`() = runTest {
        timeChecksAtOnce(feeds, stage = 6, km = 120.0)
        assertEquals(500, currentTime)
    }
}
```

Five tests, two seconds of virtual waiting, 75–87 ms of real time

???
runTest is a race replay you can fast-forward. currentTime still needs the opt-in in kotlinx-coroutines 1.11; without it the compiler warns, and -q hides the warning.

---
<!-- .quiz -->
## `async { … }.await()` inside `map`: how long for the three feeds?

- About 500 ms, like `awaitAll`
- About 200 ms, the fastest feed
- About 1,000 ms: each `await()` waits before the next feed is asked {correct}

The test catches it: `expected: <500> but was: <1000>`.

---
<!-- .lab -->
## Stage 9 · Time Checks

`checkpoints/08-neutral-service` → `checkpoints/09-time-checks`

- Add kotlinx-coroutines 1.11.0 through the version catalog
- Ask three feeds in turn, at once, and within 400 ms
- Break one feed on purpose and time the fallout
- Test every timing in virtual time

**Done when** `./gradlew -q test` prints `✅ 62 tests passed`

???
Students start from the Stage 8 solution. Watch for Gradle changes not loaded in IntelliJ after Step 1. The usual slip in Step 4 is await inside map; the tests catch it in Step 7.

---
## What students will see

```text
⏱  Time checks · stage 6 · km 120.0
   in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1023 ms
   at once      moto +0:08 · helicopter +0:09 · radio +0:08      512 ms
   within 400ms moto +0:08 · radio +0:08                         406 ms
```

- Three runs: 1,023–1,033 · 507–515 · 406–409 ms
- The helicopter's `+0:09` is its one-second error

???
Ask: why is "at once" about 500 and not about 200? Because awaitAll waits for the slowest. Why is "within" about 400? The time cut.

---
## One broken feed

```text
   one broken   photo-finish is down
   gave up after 109 ms
```

- The photo-finish feed throws at 100 ms
- `coroutineScope` cancels moto, helicopter and radio in their `delay`
- The exception comes out like any other: catch it with `try`

???
This is Step 5's temporary experiment: 109 ms in all three runs. Without the try, the program stops with Exception in thread "main" dev.peloton.FeedDownException: photo-finish is down.

---
<!-- .break -->
## 🍌 Feed zone · 15 minutes

Back for Flow

---
<!-- .section -->
4.3 · Road book

## Flow

Cold flows, operators, back-pressure, and a scoreboard everyone can read.

---
<!-- .chalk -->
## Two pictures for the afternoon

- **A cold flow is a tap**: nothing runs until you turn it on, and each person gets their own water
- **A StateFlow is a scoreboard**: one race, many readers, and latecomers see the current score

???
Every Flow question this afternoon comes back to these two pictures. Cold: liveStage. Hot: the scoreboard.

---
## A cold flow: `liveStage`

```kotlin
fun liveStage(
    race: Race, stageNumber: Int, tick: Duration = 150.milliseconds,
): Flow<RaceEvent> = flow {
    for (event in raceEvents(race, stageNumber)) {
        delay(tick)
        emit(event)
    }
}
```

- Calling it does nothing; `collect` runs the block
- Collected twice: 11 + 11 events, 3,300 ms of virtual time

???
Compare with Java streams: lazy too, but single use and unable to suspend. A flow can be collected again and again, and both sides can call delay.

---
## Operators shape the stream

```kotlin
fun Flow<RaceEvent>.gapChanges(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>()
        .map { it.gap }
        .distinctUntilChanged()

fun Flow<RaceEvent>.biggestGapSoFar(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>()
        .scan(RaceTime.ZERO) { biggest, check -> maxOf(biggest, check.gap) }
```

- `filterIsInstance` filters and narrows the type
- `scan` emits its start value, then every running result

???
The race radio operator: everything comes in, only gap changes go out. On the course data distinctUntilChanged has nothing to drop yet; the Cat 2 climb checks every 5 km and it drops 21 of 30.

---
## The commentator can't keep up

Events every 150 ms, 400 ms to describe each, Stage 4's 11 events:

| Collected with | Described | Time (three runs) |
|---|---|---|
| nothing extra | 11 | 6,153–6,229 ms |
| `buffer()` | 11 | 4,602–4,624 ms |
| `conflate()` | 5 | 2,171–2,174 ms |

- Without a buffer, `emit` waits for the collector
- `buffer()` lets the feed run ahead; `conflate()` keeps only the newest

???
Ask the room to predict before showing the table. 11 × (150 + 400) = 6,050. With a buffer, 150 + 11 × 400 = 4,550. Conflate still gets the finish, because the last value is always the newest.

---
<!-- .code -->
## A StateFlow scoreboard

```kotlin
fun Flow<RaceEvent>.scoreboard(
    race: Race,
    scope: CoroutineScope,
): StateFlow<Scoreboard> =
    scan(Scoreboard()) { board, event -> board.after(event, race) }
        .stateIn(scope, SharingStarted.Eagerly, Scoreboard())
```

- Always has a `value`; a new reader gets it at once
- Runs the stage **once**, in `scope`, for every reader
- **Never completes**: read it with `first { it.finished }`, not `toList()`

???
Hot versus cold in one slide. Day 5's RaceDesk uses a MutableStateFlow, which you set yourself.

---
## Testing hot flows: `backgroundScope`

```kotlin
val board = liveStage(race, 4).scoreboard(race, backgroundScope)
val final = board.first { it.finished }
```

- `backgroundScope` is cancelled when the test body ends
- Start a never-ending feed in the test's own scope instead, and `runTest` says:

```text
UncompletedCoroutinesError: After waiting for 3s, there were active
child jobs: […]. Use `TestScope.backgroundScope` to launch …
```

???
That run used runTest(timeout = 3.seconds) with a feed that never ends. Stage 4's feed does end, so this or backgroundScope both pass there; backgroundScope is the habit to build.

---
<!-- .quiz -->
## A dashboard needs a second to redraw, and gaps arrive every 150 ms. Which fits?

- No buffer, so it shows every gap in order
- `buffer()`, so it never misses a gap
- `conflate()`, so each redraw shows the newest gap {correct}

With `buffer()` the dashboard falls further and further behind.

---
<!-- .lab -->
## Stage 10 · Live Race

`checkpoints/09-time-checks` → `checkpoints/10-live-race`

- A sealed `RaceEvent`, then a cold `liveStage` feed
- `live 6 --gaps` with `gapChanges`; `biggestGapSoFar` with `scan`
- `commentator 4`: no buffer, `buffer()`, `conflate()`
- A `Scoreboard` shared with `stateIn`

**Done when** `./gradlew -q test` prints `✅ 68 tests passed`

???
Step 1 prints the stage from a plain list, all at once; Step 2 swaps forEach for collect and it becomes a live ticker. That one-line change is the moment to point at.

---
## Stage 4, live

```text
📺 Live · stage 4 · Granite Ridge → Mount Bytecode
   km  20.0  ⏱  gap +0:01
   km  61.0  🟢 sprint won by Felix Brandauer
   km  97.5  ⛰️  Col des Lambdas: Iñigo Sarasola first over the top
   km 151.2  ⛰️  Mount Bytecode: Iñigo Sarasola first over the top
   km 151.2  🏁 Iñigo Sarasola wins the stage in 4:11:47
```

Trimmed to five of the 11 events · one line every 150 ms, about 1.65 seconds in all

???
Trimmed: the real run has seven gap checks. The when over RaceEvent has no else branch, because the type is sealed; delete a branch and the build fails.

---
<!-- .takeaways -->
## Day 4 debrief

- **A suspend function pauses without blocking its thread**, and `runBlocking` starts the first coroutine in `main`
- **`coroutineScope` waits for every child**, and one failure cancels the rest
- **`withTimeoutOrNull` is a time cut**; cancellation lands at suspension points
- **A cold flow runs once per collector; a `StateFlow` runs once for everyone**
- **`buffer()` and `conflate()` decide what a slow collector does**
- **`runTest` runs it all in virtual time**: exact, and fast

---
<!-- .end -->
## See you at the <em>Final Stage</em>

Tomorrow: Peloton becomes a Ktor web service, and `liveStage` goes out to the world
