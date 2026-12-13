---
title: "Stage 9 · Time Checks: Ask Every Feed at Once"
short: Time Checks
number: "4.2"
day: 4
kind: lab
minutes: 105
summary: Add kotlinx-coroutines to Peloton, ask three timing feeds in turn, at once and against the clock, watch a broken feed cancel the rest, and test it all in virtual time.
objectives:
  - Add kotlinx-coroutines 1.11.0 to the build through the version catalog
  - Call suspend functions from `main` with `runBlocking`
  - Ask several feeds at once with `coroutineScope`, `async` and `awaitAll`, and measure the difference
  - Leave out slow and broken feeds with `withTimeoutOrNull`
  - Check timings exactly with `runTest` and `currentTime`
start: checkpoints/08-neutral-service
solution: checkpoints/09-time-checks
---

The race director wants the gap between the breakaway and the chasers, and Peloton can ask three sources: the race motorbike, the TV helicopter and the race radio. By the end of this stage, `timecheck 6 120` asks all three in three different ways and times each one: one after another, all at once, and all at once with a 400 ms time limit that leaves out a slow feed and a broken one. Then you'll test those timings to the millisecond without waiting for a single one.

Open `checkpoints/08-neutral-service` in your IDE and work in it. The [coroutines road book](lesson:coroutines) explains every idea you'll use here.

## Step 1: Add kotlinx-coroutines to the build

Coroutines live in a library. Add two entries to the version catalog: the library itself, and its test tools.

```toml title="gradle/libs.versions.toml"
[versions]
kotlin = "2.5.0"
jspecify = "1.0.0"
coroutines = "1.11.0"

[libraries]
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
jspecify = { module = "org.jspecify:jspecify", version.ref = "jspecify" }
```

Then use them in the build. Gradle turns the dashes into dots: `kotlinx-coroutines-core` becomes `libs.kotlinx.coroutines.core`.

```kts title="build.gradle.kts"
dependencies {
    implementation(libs.jspecify)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- **IntelliJ IDEA:** click **Load Gradle Changes** (the small elephant button that appears over the editor) so the IDE knows about the new library.
- **VS Code:** save both files and give the Kotlin extension a moment to re-import the build.

Run the tests to check that the build still works:

```console
$ ./gradlew -q test
✅ 57 tests passed
```

## Step 2: Three timing feeds

Create `src/main/kotlin/dev/peloton/TimeChecks.kt`. A `TimeCheck` is one source's answer. A `TimingFeed` is anywhere you can ask for one, and asking takes a while, like a radio call, so `timeCheck` is a suspend function.

```kotlin title="TimeChecks.kt"
package dev.peloton

import kotlinx.coroutines.delay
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
```

There are no real radios on Kotlin Island, so two classes pretend. `SimulatedFeed` waits for its `latency`, then works the gap out from the stage results. `BrokenFeed` waits, then throws.

```kotlin title="TimeChecks.kt"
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
```

`gapAt` reuses `groupsOnTheRoad` from Stage 5: the gap between the first two groups at the finish, scaled down to `km`. Then come the three feeds Peloton uses. The helicopter is the slowest, and it's one second out.

```kotlin title="TimeChecks.kt"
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
```

`delay` is the line that matters: it pauses the coroutine for `latency` without holding a thread. Nothing calls these feeds yet, so check that everything compiles:

```console
$ ./gradlew -q test
✅ 57 tests passed
```

## Step 3: Ask in turn

Start with the slow way. Add this to `TimeChecks.kt`:

```kotlin title="TimeChecks.kt"
/** Asks the feeds one after another. It takes as long as all of them added up. */
suspend fun timeChecksInTurn(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> =
    feeds.map { it.timeCheck(stage, km) }
```

`map` takes an ordinary lambda, yet you call a suspend function inside it. That works because `map` is an `inline` function: its lambda is copied into `timeChecksInTurn`, which is a suspend function.

Now print it. Add this to the end of `Main.kt`, together with the import `kotlin.time.measureTimedValue`. Leave out `suspend` on purpose for now:

```kotlin title="Main.kt"
fun printTimeChecks(race: Race, stage: Int, km: Double) {
    val feeds = standardFeeds(race)
    println("⏱  Time checks · stage $stage · km $km")

    val (inTurn, inTurnTime) = measureTimedValue { timeChecksInTurn(feeds, stage, km) }
    println("   in turn      ${describe(inTurn).padEnd(48)} ${inTurnTime.inWholeMilliseconds} ms")
}

private fun describe(checks: List<TimeCheck>) = checks.joinToString(" · ") { "${it.source} ${it.gap.asGap()}" }
```

Add a `timecheck` branch to the `when` in `main`, just after `"press"`, and add `| timecheck <n> <km>` to the usage text:

```kotlin title="Main.kt"
"timecheck" -> printTimeChecks(race, stage ?: 6, args.getOrNull(2)?.toDoubleOrNull() ?: 120.0)
```

Run it, and the compiler stops you:

```console
$ ./gradlew -q run --args="timecheck 6 120"
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:153:52 Suspend function 'suspend fun timeChecksInTurn(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck>' can only be called from a coroutine or another suspend function.
```

Gradle's `BUILD FAILED` report follows; the `e:` line is the one to read, and your line numbers may differ. Follow the compiler. Make `printTimeChecks` a `suspend fun`, run again, and the same error moves up to `main`:

```text
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:24:24 Suspend function 'suspend fun printTimeChecks(race: Race, stage: Int, km: Double): Unit' can only be called from a coroutine or another suspend function.
```

`main` is where ordinary code meets coroutines, so that's where the bridge goes. Wrap the call in `runBlocking` (import `kotlinx.coroutines.runBlocking`):

```kotlin title="Main.kt"
"timecheck" -> runBlocking { printTimeChecks(race, stage ?: 6, args.getOrNull(2)?.toDoubleOrNull() ?: 120.0) }
```

```console
$ ./gradlew -q run --args="timecheck 6 120"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
⏱  Time checks · stage 6 · km 120.0
   in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1025 ms
```

Three runs took 1,020–1,027 ms: the 300 + 500 + 200 ms of the three feeds, plus a little overhead. The helicopter's `+0:09` is its one-second error.

- **IntelliJ IDEA:** type the command in the built-in terminal ({{key:terminal}}).
- **VS Code:** run the task **Peloton: run** and type `timecheck 6 120` when it asks for the arguments.

<!-- screenshot: intellij-suspend-gutter · the suspend-call icon in IntelliJ's gutter next to it.timeCheck(stage, km) in timeChecksInTurn -->

```quiz
? Why does `runBlocking` go in `main`, and not inside `printTimeChecks`?
- `runBlocking` only compiles inside a function called `main`
+ `main` is the one place ordinary code has to start coroutines; inside a suspend function, `runBlocking` would block a thread that other coroutines could use
- Inside `printTimeChecks` it would run the feeds at the same time, which changes the result
> `runBlocking` blocks its thread until the coroutine finishes. That's the job at the edge of a program, in `main`. Inside suspend code, just call other suspend functions.
```

## Step 4: Ask at once

Now ask all three feeds at the same time. Add `timeChecksAtOnce` to `TimeChecks.kt`:

```kotlin title="TimeChecks.kt"
/** Asks every feed at once. It takes as long as the slowest; if one fails, the others are cancelled. */
suspend fun timeChecksAtOnce(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> = TODO()
```

> [!HINT] Which three functions do I need?
> Open a scope with `coroutineScope { … }`. Inside it, start one `async { … }` per feed, which gives you a `List<Deferred<TimeCheck>>`, then wait for all of them with `awaitAll()`.

> [!HINT] I get "'async' can not be called without the corresponding coroutine scope"
> `async` only works inside a scope. Make the whole body a scope: `= coroutineScope { feeds.map { feed -> async { … } }.awaitAll() }`.

> [!ANSWER]
> ```kotlin title="TimeChecks.kt"
> suspend fun timeChecksAtOnce(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> = coroutineScope {
>     feeds.map { feed -> async { feed.timeCheck(stage, km) } }.awaitAll()
> }
> ```
> The imports are `kotlinx.coroutines.async`, `kotlinx.coroutines.awaitAll` and `kotlinx.coroutines.coroutineScope`.

Print it under the "in turn" line in `printTimeChecks`:

```kotlin title="Main.kt"
    val (atOnce, atOnceTime) = measureTimedValue { timeChecksAtOnce(feeds, stage, km) }
    println("   at once      ${describe(atOnce).padEnd(48)} ${atOnceTime.inWholeMilliseconds} ms")
```

```console
$ ./gradlew -q run --args="timecheck 6 120"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
⏱  Time checks · stage 6 · km 120.0
   in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1025 ms
   at once      moto +0:08 · helicopter +0:09 · radio +0:08      512 ms
```

Three runs took 508–516 ms at once: as long as the helicopter, the slowest feed. And all three coroutines ran on the same thread, `main`, because `runBlocking` has only that one. They waited side by side because waiting with `delay` doesn't need a thread.

> [!KEY] Waiting at once costs the slowest wait, not the sum
> With `async` and `awaitAll`, three waits of 300, 500 and 200 ms overlap and take about 500 ms, even on a single thread.

```quiz
? The radio answers first, after 200 ms. Why does "at once" still print `moto`, `helicopter`, `radio` in that order?
- The motorbike's answer is copied to the front because it was asked first
- `coroutineScope` sorts the results by feed name
+ `awaitAll` returns the results in the order of the list of `Deferred` values, whichever finished first
> The answers arrive in any order, but `awaitAll` puts each result where its `async` was in the list, so the output matches `standardFeeds`.
```

## Step 5: When a feed breaks

What happens if one feed fails while the others are still waiting? Find out with a short experiment. Add this to the end of `printTimeChecks` for now:

```kotlin title="Main.kt"
    val (_, brokenTime) = measureTimedValue {
        try {
            timeChecksAtOnce(feeds + BrokenFeed("photo-finish"), stage, km)
        } catch (e: FeedDownException) {
            println("   one broken   ${e.message}")
        }
    }
    println("   gave up after ${brokenTime.inWholeMilliseconds} ms")
```

```console
$ ./gradlew -q run --args="timecheck 6 120"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
⏱  Time checks · stage 6 · km 120.0
   in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1046 ms
   at once      moto +0:08 · helicopter +0:09 · radio +0:08      506 ms
   one broken   photo-finish is down
   gave up after 109 ms
```

It gave up after 109 ms in all three runs, not 500. The photo-finish feed threw at 100 ms. `coroutineScope` then cancelled the motorbike, the helicopter and the radio, which were still in their `delay`, and rethrew `FeedDownException` to its caller, where the `try` caught it like an exception from any ordinary function. Without the `try`, the program stops with `Exception in thread "main" dev.peloton.FeedDownException: photo-finish is down`.

Delete the experiment before you go on: the next step handles broken feeds properly.

```quiz
? The helicopter needs 500 ms. Why did the call give up after 109 ms instead of waiting for it?
- `awaitAll` gives up on any feed slower than 100 ms
+ When one child failed, `coroutineScope` cancelled the other children and rethrew the failure straight away
- The helicopter crashed too, because all the feeds share one thread
> Structured concurrency: a failed child makes the scope cancel its siblings. They were suspended in `delay`, a suspension point, so they stopped at once.
```

## Step 6: Ask with patience

A real race director won't wait for a slow helicopter, and won't let one dead radio spoil every time check. Write `timeChecksWithin`: ask every feed at once, wait at most `patience` for each, and leave out the ones that are too slow or down.

```kotlin title="TimeChecks.kt"
/** Asks every feed at once, waits at most [patience], and leaves out feeds that are too slow or down. */
suspend fun timeChecksWithin(feeds: List<TimingFeed>, stage: Int, km: Double, patience: Duration): List<TimeCheck> =
    TODO()
```

> [!HINT] How do I give up on a slow feed?
> Start from `timeChecksAtOnce`. Inside each `async`, wrap the call in `withTimeoutOrNull(patience) { … }`: it returns `null` if the feed is too slow. Then `filterNotNull()` the list from `awaitAll()`.

> [!HINT] How do I keep a broken feed from cancelling the others?
> Catch the failure inside its own `async`, so the scope never sees it: `try { withTimeoutOrNull(…) { … } } catch (e: FeedDownException) { null }`. Catch `FeedDownException`, not `Exception`, so cancellation still gets through.

> [!ANSWER]
> ```kotlin title="TimeChecks.kt"
> suspend fun timeChecksWithin(feeds: List<TimingFeed>, stage: Int, km: Double, patience: Duration): List<TimeCheck> =
>     coroutineScope {
>         feeds.map { feed ->
>             async {
>                 try {
>                     withTimeoutOrNull(patience) { feed.timeCheck(stage, km) }
>                 } catch (e: FeedDownException) {
>                     null
>                 }
>             }
>         }.awaitAll().filterNotNull()
>     }
> ```
> Import `kotlinx.coroutines.withTimeoutOrNull`.

Print it last in `printTimeChecks`, with the broken feed added (import `kotlin.time.Duration.Companion.milliseconds`):

```kotlin title="Main.kt"
    val withBroken = feeds + BrokenFeed("photo-finish")
    val (within, withinTime) = measureTimedValue { timeChecksWithin(withBroken, stage, km, patience = 400.milliseconds) }
    println("   within 400ms ${describe(within).padEnd(48)} ${withinTime.inWholeMilliseconds} ms")
```

```console
$ ./gradlew -q run --args="timecheck 6 120"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
⏱  Time checks · stage 6 · km 120.0
   in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1023 ms
   at once      moto +0:08 · helicopter +0:09 · radio +0:08      512 ms
   within 400ms moto +0:08 · radio +0:08                         406 ms
```

In three runs: 1,023–1,033 ms in turn, 507–515 ms at once, and 406–409 ms within 400 ms. The helicopter missed the time cut, the photo-finish feed was down, and the motorbike and the radio made it.

> [!KEY] Handle a child's failure inside the child
> A failure caught inside its own `async` becomes an ordinary value, here `null`, and the scope never cancels anything. Let it escape and `coroutineScope` cancels every sibling.

```quiz
? In `timeChecksWithin`, the `try` sits inside each `async`. What would happen if you moved it outside, around the whole `coroutineScope`?
- The same result: the broken feed is still left out
+ The broken feed would cancel the whole scope, so you'd get no time checks at all, just the caught exception
- The helicopter would be included, because the timeout no longer applies
> Caught inside its own `async`, the failure becomes `null` and the scope never sees it. Caught outside, it has already cancelled every sibling, exactly as in Step 5.
```

## Step 7: Test in virtual time

Bring in the tests from the solution folder and run them:

```console
$ cp ../09-time-checks/src/test/kotlin/dev/peloton/TimeChecksTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 62 tests passed
```

Open `TimeChecksTest.kt`. Every coroutine test is `= runTest { … }`, and checks the clock with `currentTime`:

```kotlin title="TimeChecksTest.kt"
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
```

The slow feed would wait 10 seconds. Instead, it sees the `CancellationException` that Step 5 talked about, records it and rethrows it, and the virtual clock stops at exactly 100 ms. `runTest` skips every `delay` by moving its virtual clock, so the five time-check tests cover two seconds of virtual waiting and took 75–87 ms of real time in three runs. The class is marked `@OptIn(ExperimentalCoroutinesApi::class)` because `currentTime` still needs an opt-in in kotlinx-coroutines 1.11.

- **IntelliJ IDEA:** click the green ▶ in the gutter next to `class TimeChecksTest`. The Run window lists each test with its time.
- **VS Code:** run the task **Peloton: test**.

<!-- screenshot: intellij-timechecks-tests · the five green TimeChecksTest tests and their run times in IntelliJ's Run window -->

> [!WARNING]
> Crosswinds: `feeds.map { feed -> async { feed.timeCheck(stage, km) }.await() }` looks like "at once", but each `await()` waits before the next feed is asked. The tests catch it: `asking at once takes as long as the slowest feed()` fails with `expected: <500> but was: <1000>`. Start every `async` first, then `awaitAll()`.

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 62 tests passed`
- [ ] `./gradlew -q run --args="timecheck 6 120"` prints three timed lines: "at once" takes about half as long as "in turn", and "within 400ms" lists only `moto` and `radio`
- [ ] You've seen a broken feed make `timeChecksAtOnce` give up after about 100 ms, and deleted the experiment

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · One thread, three waits
> Prove that the three feeds share one thread. Make each `SimulatedFeed` print its name and the name of the thread it's on just after its `delay`. Done when `timecheck 6 120` shows every feed answering on thread `main`, and the "at once" answers arriving in a different order from the printed list.
>
> > [!HINT] Where do I find the thread's name?
> > `Thread.currentThread().name`, the same call as in Java.
>
> > [!HINT] Where does the line go?
> > In `SimulatedFeed.timeCheck`, between `delay(latency)` and `return`: `println("   $name answered on thread ${Thread.currentThread().name}")`.
>
> > [!ANSWER]
> > ```kotlin title="TimeChecks.kt"
> > override suspend fun timeCheck(stage: Int, km: Double): TimeCheck {
> >     delay(latency)
> >     println("   $name answered on thread ${Thread.currentThread().name}")
> >     return TimeCheck(name, km, RaceTime(gapAt(race, stage, km) + error))
> > }
> > ```
> > ```console
> > $ ./gradlew -q run --args="timecheck 6 120"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > ⏱  Time checks · stage 6 · km 120.0
> >    moto answered on thread main
> >    helicopter answered on thread main
> >    radio answered on thread main
> >    in turn      moto +0:08 · helicopter +0:09 · radio +0:08      1065 ms
> >    radio answered on thread main
> >    moto answered on thread main
> >    helicopter answered on thread main
> >    at once      moto +0:08 · helicopter +0:09 · radio +0:08      515 ms
> >    radio answered on thread main
> >    moto answered on thread main
> >    within 400ms moto +0:08 · radio +0:08                         411 ms
> > ```
> > At once, the radio answers first and the helicopter last, all on `main`, and `awaitAll` still returns them in list order. Change `runBlocking {` to `runBlocking(Dispatchers.Default) {` in `main` and the names become `DefaultDispatcher-worker-…`. The tests still pass with `✅ 62 tests passed`. Remove the `println` when you're done.

> [!CHALLENGE] Cat 2 · Keep going without the broken feed
> Write `timeChecksSurviving(feeds, stage, km)`: ask every feed at once, wait for all of them however long they take, and leave out the ones that fail. Use `supervisorScope` instead of `coroutineScope`. Add this test to `TimeChecksTest`. Done when `./gradlew -q test` prints `✅ 63 tests passed`.
>
> ```kotlin title="TimeChecksTest.kt"
> @Test
> fun `a broken feed doesn't stop the others in a supervisor scope`() = runTest {
>     val checks = timeChecksSurviving(feeds + BrokenFeed("photo-finish"), 6, 120.0)
>     assertEquals(listOf("moto", "helicopter", "radio"), checks.map { it.source })
>     assertEquals(500, currentTime)
> }
> ```
>
> > [!HINT] What does `supervisorScope` change?
> > In a `supervisorScope`, a failed child doesn't cancel its siblings. Its exception waits inside its `Deferred` and is thrown when you call `await()` on it.
>
> > [!HINT] So where do I catch it?
> > Await each `Deferred` on its own: `.mapNotNull { answer -> try { answer.await() } catch (e: FeedDownException) { null } }`. Try `coroutineScope` in its place and the test fails with `dev.peloton.FeedDownException: photo-finish is down`.
>
> > [!ANSWER]
> > ```kotlin title="TimeChecks.kt"
> > /** Asks every feed at once and keeps every answer that comes back: a broken feed doesn't cancel the others. */
> > suspend fun timeChecksSurviving(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> = supervisorScope {
> >     feeds.map { feed -> async { feed.timeCheck(stage, km) } }
> >         .mapNotNull { answer ->
> >             try {
> >                 answer.await()
> >             } catch (e: FeedDownException) {
> >                 null
> >             }
> >         }
> > }
> > ```
> > Import `kotlinx.coroutines.supervisorScope`. `./gradlew -q test` prints `✅ 63 tests passed`.

> [!CHALLENGE] Cat 1 · First answer wins
> Write `firstTimeCheck(feeds, stage, km): TimeCheck`: ask every feed at once, return the first answer, and cancel the slower feeds. Add this test. Done when `./gradlew -q test` prints `✅ 63 tests passed` (`✅ 64 tests passed` if you climbed the Cat 2 as well).
>
> ```kotlin title="TimeChecksTest.kt"
> @Test
> fun `the first answer wins and the others are cancelled`() = runTest {
>     val first = firstTimeCheck(feeds, stage = 6, km = 120.0)
>     assertEquals("radio", first.source)
>     assertEquals(200, currentTime)
> }
> ```
>
> > [!HINT] How do I wait for whichever finishes first?
> > `select` (in `kotlinx.coroutines.selects`) waits for the first of several things. Each `Deferred` offers an `onAwait` clause: `select { answers.forEach { answer -> answer.onAwait { it } } }`.
>
> > [!HINT] The test says `expected: <200> but was: <500>`
> > You have the radio's answer, but `coroutineScope` still waits for the other children before it returns. Call `cancel()` on every `Deferred` once `select` has picked a winner.
>
> > [!ANSWER]
> > ```kotlin title="TimeChecks.kt"
> > /** Asks every feed at once and returns the first answer. The slower feeds are cancelled. */
> > suspend fun firstTimeCheck(feeds: List<TimingFeed>, stage: Int, km: Double): TimeCheck = coroutineScope {
> >     val answers = feeds.map { feed -> async { feed.timeCheck(stage, km) } }
> >     val first = select { answers.forEach { answer -> answer.onAwait { it } } }
> >     answers.forEach { it.cancel() }
> >     first
> > }
> > ```
> > Import `kotlinx.coroutines.selects.select`. `./gradlew -q test` prints `✅ 63 tests passed`, or `✅ 64 tests passed` with the Cat 2 climb.

> [!TAKEAWAYS]
> - **`runBlocking` is the bridge from `main` into coroutines**: the compiler won't let ordinary code call a suspend function, so the call chain has to start in a coroutine.
> - **`coroutineScope` with `async` and `awaitAll` asks for several results at once**: three feeds of 300, 500 and 200 ms took about 510 ms instead of about 1,020 ms, even on one thread.
> - **One failed child cancels its siblings in `coroutineScope`**: a feed that broke after 100 ms made `timeChecksAtOnce` give up after 109 ms instead of waiting for the helicopter.
> - **`withTimeoutOrNull` plus a narrow `catch` inside each `async` leaves out slow and broken feeds** without cancelling the good ones.
> - **`runTest` checks coroutine timings exactly**: `currentTime` reads a virtual clock, so a test can assert that asking at once took exactly 500 ms, in a few milliseconds of real time.

```quiz
? In Step 3, why did the compiler reject `printTimeChecks` before you added `suspend`?
- `measureTimedValue` can't measure suspend functions
+ It called `timeChecksInTurn`, a suspend function, and only a coroutine or another suspend function may do that
- `printTimeChecks` was private, and suspend functions must be public
> A suspend function can pause, so only code that can pause too may call it. `measureTimedValue` is inline, so its lambda counts as part of `printTimeChecks`.

? In Step 5, the broken feed throws at 100 ms. What happens to the radio, which would have answered at 200 ms?
- It answers at 200 ms, and its answer is thrown away
- It keeps running in the background after `timeChecksAtOnce` has thrown
+ It's cancelled at 100 ms while it's suspended in `delay`
> `coroutineScope` cancels every other child as soon as one fails, and `delay` is a suspension point, so the radio stops at once. A scope never leaves a child running after it returns.

? Why does `timeChecksWithin` return `moto` and `radio` but not `helicopter`?
- The helicopter's answer had an error of one second, so it was filtered out
+ The helicopter needs 500 ms, so `withTimeoutOrNull(400.milliseconds)` cancelled it and returned `null`
- `awaitAll` stops after the first two answers
> `withTimeoutOrNull` is the time cut: work that isn't done in time is cancelled and becomes `null`, and `filterNotNull()` leaves it out.

? `TimeChecksTest` asserts `assertEquals(400, currentTime)` after `timeChecksWithin`. Why isn't that test flaky, when the real command took 406–409 ms?
- The test machine is quicker than a laptop
- `runTest` ignores timeouts, so the test only counts the feeds' delays
+ Under `runTest`, delays and timeouts run on a virtual clock that moves by exactly the time asked for
> Virtual time has no overhead: the clock jumps from one scheduled event to the next, so `currentTime` is exact on every run.
```
