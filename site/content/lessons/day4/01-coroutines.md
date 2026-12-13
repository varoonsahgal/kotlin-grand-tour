---
title: "Coroutines: Wait Without Blocking"
short: Coroutines
number: "4.1"
day: 4
kind: handout
minutes: 75
summary: Suspend functions, structured concurrency with coroutineScope, launch and async, timeouts and cancellation, dispatchers, a fair look at Java 25 virtual threads, and tests that run in virtual time.
objectives:
  - Explain what a suspend function does while it waits, and why that frees the thread
  - Run work at the same time with `coroutineScope`, `async` and `awaitAll`, and choose between `launch` and `async`
  - Put a time limit on work with `withTimeoutOrNull`, and say where cancellation can stop a coroutine
  - Compare Kotlin coroutines with Java 25 virtual threads fairly
  - Test suspend functions in virtual time with `runTest` and `currentTime`
---

Halfway through Stage 6, the race director wants a time check: how far ahead is the breakaway at km 120? Peloton can ask three sources. The race motorbike answers in 300 ms, the TV helicopter in 500 ms and the race radio in 200 ms. Ask them one after another and you wait a whole second. Ask all three at once and you wait half a second, as long as the slowest. This road book is about the second way: **coroutines**, Kotlin's way of waiting for many things at once without tying up a thread for each one. You'll build it in the next stage, [Time Checks](lesson:time-checks).

Coroutines come in two parts. The language gives you one keyword, `suspend`. The library, **kotlinx-coroutines 1.11.0**, gives you `delay`, `async`, `launch`, timeouts, test tools and Flow. Stage 9 adds the library to Peloton's build.

## Suspend functions pause without blocking

**A suspend function can stop halfway, give its thread back while it waits, and carry on later.** Think of a café buzzer. You order, take the buzzer and sit down, and the barista serves the next customer instead of standing still while your milk steams. When your order is ready, the buzzer calls you back. A coroutine that waits does the same thing: it says "wake me in 300 ms", and the thread serves other coroutines in the meantime.

Every timing source in Peloton is a `TimingFeed`, and asking one for a time check is a suspend function:

```kotlin title="TimeChecks.kt"
interface TimingFeed {
    val name: String
    suspend fun timeCheck(stage: Int, km: Double): TimeCheck
}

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
```

`delay` is the coroutine version of `Thread.sleep`: it pauses this coroutine, not the thread. The compiler keeps track of which functions can pause. Call a suspend function from an ordinary function and the build stops:

```text
Suspend function 'suspend fun timeChecksInTurn(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck>' can only be called from a coroutine or another suspend function.
```

So somewhere, ordinary code has to start the first coroutine. In Peloton that happens in `main`, with `runBlocking`. It starts a coroutine and blocks the calling thread until the coroutine finishes. Use it in `main` and nowhere else (tests have `runTest`, below).

```kotlin title="Main.kt"
"timecheck" -> runBlocking { printTimeChecks(race, stage ?: 6, args.getOrNull(2)?.toDoubleOrNull() ?: 120.0) }
```

> [!KEY] `suspend` means "may pause here", not "runs in the background"
> A suspend function runs top to bottom like any other function. Calling one doesn't start anything new. It just may hand its thread back at `delay` or another suspend call, and carry on later.

```quiz
? You swap `delay(latency)` in `SimulatedFeed` for `Thread.sleep(latency.inWholeMilliseconds)`. Asking all three feeds at once used to take about 500 ms. What happens now?
- It still takes about 500 ms, because both calls wait for the same time
- It doesn't compile, because blocking calls aren't allowed in a suspend function
+ It takes about 1,000 ms, because each sleep holds the one thread and the feeds can't wait side by side
> It compiles without a word, but `Thread.sleep` blocks the thread. Peloton's coroutines share the `main` thread, so the three waits happen one after another: in a real run, asking "at once" took 1,017–1,020 ms.
```

## Structured concurrency: no rider left on the road

**Every coroutine starts inside a scope, and a scope doesn't finish until all of its children have.** Think of a team time trial. The team starts together, its time is taken when its riders are in, and if the team abandons, every rider stops. Nobody is left out on the road. That rule is called **structured concurrency**, and `coroutineScope` is the function that sets it up:

```kotlin title="TimeChecks.kt"
suspend fun timeChecksAtOnce(feeds: List<TimingFeed>, stage: Int, km: Double): List<TimeCheck> = coroutineScope {
    feeds.map { feed -> async { feed.timeCheck(stage, km) } }.awaitAll()
}
```

`async` starts a child coroutine and hands back a `Deferred<TimeCheck>`: a promise of an answer, like a `CompletableFuture`. `awaitAll()` suspends until every answer is in and returns them **in list order**, whichever feed answered first. Three runs of Stage 9 on a laptop took 1,023–1,033 ms in turn and 507–515 ms at once.

The scope also handles failure. If one child throws, the scope cancels the other children and rethrows the exception to its caller. In Stage 9 you'll add a feed whose radio link is down: it fails after 100 ms, and the whole call gives up after 109 ms instead of waiting 500 ms for the helicopter.

Two functions start a child coroutine. Pick by whether you want something back:

| Start it with | You get | Use it when |
|---|---|---|
| `launch { … }` | a `Job` you can wait for or cancel | you want work done, not a value (write a log, send a message) |
| `async { … }` | a `Deferred<T>`: call `await()` for the value | you want a result back |

In Java you'd write `supplyAsync` and `allOf(...).join()`. The difference is what happens on failure: `allOf` lets the other futures keep running, while `coroutineScope` cancels them for you.

> [!KEY] A scope waits for every child, and one failure cancels the rest
> `coroutineScope` returns only when all its children have finished. If one fails, it cancels the others and rethrows, so no coroutine keeps running after the function returns.

```quiz
? A colleague writes `feeds.map { feed -> async { feed.timeCheck(stage, km) }.await() }`. How long does it take with the motorbike (300 ms), helicopter (500 ms) and radio (200 ms)?
- About 500 ms, the same as `awaitAll`
+ About 1,000 ms, because each `await()` waits before the next `async` starts
- About 200 ms, because the fastest answer wins
> Calling `await()` inside `map` waits for each feed before the next one is even asked, so the feeds run in turn. Start every `async` first, then call `awaitAll()`.
```

## Timeouts and cancellation: the time cut

**`withTimeoutOrNull` gives a piece of work a deadline, and returns `null` if the work misses it.** It's the race's time cut: a rider who finishes outside the time limit is out of the race (Peloton's results mark them `OTL`). Stage 9 uses it to ask every feed but wait only 400 ms:

```kotlin title="TimeChecks.kt"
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
```

With a broken feed added, this returns the motorbike and the radio in about 410 ms. The helicopter was too slow and is left out; the broken feed failed and is left out.

When time is up, `withTimeoutOrNull` **cancels** the work inside it. Cancellation in coroutines is cooperative: a coroutine only stops at a **suspension point**, such as `delay`, `await` or another suspend call from kotlinx-coroutines. There it gets a `CancellationException`, which unwinds it like any exception. Code that never reaches one doesn't stop. With `Thread.sleep` instead of `delay`, the 400 ms limit cut nothing: the call took 1,117–1,124 ms and still returned the helicopter.

Because cancellation travels as an exception, don't catch it by accident. `timeChecksWithin` catches `FeedDownException`, not `Exception`. A `catch (e: Exception)` around a suspend call (or a `runCatching`) would also catch the `CancellationException` and let a cancelled coroutine carry on.

> [!KEY] Cancellation lands at suspension points
> Cancelling a coroutine asks it to stop. It does so at its next `delay`, `await` or other suspend call, as a `CancellationException`. Catch only the exceptions you expect, so that one gets through.

```quiz
? Why does `timeChecksWithin` catch `FeedDownException` rather than `Exception`?
- Exceptions thrown inside `async` aren't subclasses of `Exception`
- Kotlin doesn't allow `catch (e: Exception)` inside a suspend function
+ `catch (e: Exception)` would also catch the `CancellationException` that stops a coroutine, so a cancelled one could carry on
> Cancellation is delivered as a `CancellationException`. Catching only the failure you expect, `FeedDownException`, keeps cancellation working.
```

## Threads, dispatchers and Java's virtual threads

**A dispatcher decides which threads a coroutine runs on.** `Dispatchers.Default` has as many threads as the machine has CPU cores, for CPU-heavy work. `Dispatchers.IO` is a bigger pool for blocking calls such as files and JDBC. `Dispatchers.Main` is the UI thread in Android and desktop apps. You switch with `withContext(Dispatchers.IO) { … }`. Peloton never needs to: `runBlocking` runs all its coroutines on the `main` thread, and the three feeds still wait side by side, because waiting with `delay` doesn't need a thread.

Java has its own answer to "waiting is expensive": **virtual threads**, a standard feature since Java 21 (no flag on JDK 25). A virtual thread that blocks is set aside and its carrier thread runs something else, much as a coroutine hands its thread back at `delay`. Here is a fair comparison:

| | Java virtual threads | Kotlin coroutines |
|---|---|---|
| How you write it | Plain blocking code, no new keyword | `suspend` functions; the type shows where code can pause |
| Existing blocking libraries (JDBC, `Thread.sleep`) | Get cheaper with no changes | Block the thread; move them to `Dispatchers.IO` |
| Structured concurrency | `StructuredTaskScope` is still a preview API in JDK 25 | `coroutineScope`, stable |
| Cancellation | `Thread.interrupt()` | Built in, at suspension points |
| Streams of values | Not included | Flow ([next road book](lesson:flow)) |

On JDK 25, `StructuredTaskScope` doesn't compile without `--enable-preview`: javac says `StructuredTaskScope is a preview API and is disabled by default.` The two also mix. `Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()` is a dispatcher that runs coroutines on virtual threads, which is handy when coroutine code has to call a blocking Java library. A rule of thumb: in a Java codebase full of blocking calls, virtual threads are the cheap upgrade; in Kotlin code, coroutines add structure, cancellation and Flow.

```quiz
? Which statement about JDK 25 is true?
- Virtual threads still need `--enable-preview`
- Kotlin coroutines run on virtual threads unless you say otherwise
+ Virtual threads are standard, but Java's structured concurrency API, `StructuredTaskScope`, is still a preview
> Virtual threads need no flag, while `StructuredTaskScope` fails to compile without `--enable-preview`. Coroutines use their own dispatchers unless you hand them a virtual-thread one.
```

## Testing in virtual time

**`runTest` runs a test as a coroutine with a virtual clock: `delay` doesn't wait, it moves the clock forward.** It's a race replay you can fast-forward. The clock on screen still reads 4:11:47 at the finish, but you watched the whole stage in seconds. `currentTime` reads the virtual clock in milliseconds:

```kotlin title="TimeChecksTest.kt"
// currentTime reads the test's virtual clock. It still needs an opt-in in kotlinx-coroutines 1.11.
@OptIn(ExperimentalCoroutinesApi::class)
class TimeChecksTest {
    private val race = Race.load()
    private val feeds = standardFeeds(race)

    @Test
    fun `asking at once takes as long as the slowest feed`() = runTest {
        timeChecksAtOnce(feeds, stage = 6, km = 120.0)
        assertEquals(500, currentTime)
    }
}
```

The assertion is exact, and it passes on every run, on any machine. Peloton's five time-check tests cover two seconds of virtual waiting, plus a 10-second delay that gets cancelled, and finish in 75–87 ms of real time. Leave out the `@OptIn` and the tests still run, but the compiler warns at every `currentTime`: `This declaration needs opt-in.` (Gradle's `-q` hides warnings, so you'll only see it without `-q`.)

Virtual time only covers coroutine waits. The `Thread.sleep` version from earlier failed these tests with `expected: <500> but was: <0>`: the thread really slept, and the virtual clock never moved.

> [!KEY] Under `runTest`, delays are instant and exact
> The virtual clock jumps straight to the next `delay`, so a test of a 500 ms operation takes milliseconds, and `currentTime` can be checked with `assertEquals`.

```quiz
? The test `asking in turn takes as long as all the feeds added up` checks that `currentTime` is exactly `1_000`. The real command took 1,023–1,033 ms. Why can the test use `assertEquals`?
+ Under `runTest`, each `delay` moves a virtual clock instead of waiting, so the clock reads exactly 300 + 500 + 200
- `runTest` rounds times to the nearest 100 ms
- The tests run with a faster dispatcher that removes the overhead
> Virtual time has no overhead and no noise: the clock advances by exactly each delay. That makes timing assertions in coroutine tests exact and repeatable.
```

> [!TAKEAWAYS]
> - **A suspend function can pause without blocking its thread**: at `delay` or another suspend call it hands the thread back, and it carries on later.
> - **`coroutineScope` waits for all of its children**: `async` plus `awaitAll` asks for several results at once, and if one child fails, the scope cancels the rest and rethrows.
> - **Use `launch` for work and `async` for results**: `launch` returns a `Job`, `async` returns a `Deferred` whose value you `await`.
> - **`withTimeoutOrNull` is a time cut**: it cancels work that runs too long and returns `null`, and cancellation lands at suspension points as a `CancellationException` you must not swallow.
> - **Virtual threads make blocking cheap; coroutines add structure, cancellation and Flow**: on JDK 25 virtual threads are standard, `StructuredTaskScope` is still a preview, and `asCoroutineDispatcher()` lets the two work together.
> - **`runTest` runs coroutine tests in virtual time**: delays are instant, and `currentTime` gives exact timings you can assert on.

```quiz
? What does `runBlocking` do in Peloton's `main`?
- It runs the time checks on a background thread so `main` can return at once
+ It starts a coroutine and blocks the `main` thread until that coroutine has finished
- It turns every blocking call inside it into a suspending one
> `runBlocking` is the bridge from ordinary code into coroutines. It blocks the calling thread, which is right in `main` and wrong almost everywhere else.

? Peloton's `timecheck` command runs every coroutine on the single `main` thread, yet asking three feeds at once takes about 500 ms, not 1,000 ms. Why?
- `async` quietly starts a new thread for each feed
- `awaitAll` returns as soon as the fastest feed answers
+ While a feed waits in `delay`, it has handed the thread back, so all three waits overlap on one thread
> Waiting with `delay` doesn't use a thread. One thread can keep many suspended coroutines, and it runs each one again when its delay ends.

? In `timeChecksAtOnce`, a broken feed throws after 100 ms while the helicopter is still waiting. What happens?
+ The scope cancels the helicopter and the other feeds, and `timeChecksAtOnce` throws `FeedDownException` after about 100 ms
- The helicopter finishes, and `awaitAll` returns the three good answers without the broken one
- `timeChecksAtOnce` waits the full 500 ms, then throws `FeedDownException`
> One failed child makes `coroutineScope` cancel its other children and rethrow the failure. In Stage 9 the call gave up after 109 ms.

? The radio answers first, then the motorbike, then the helicopter. In which order does `awaitAll()` return the feeds `[moto, helicopter, radio]`?
- Radio, motorbike, helicopter: the order they answered
+ Motorbike, helicopter, radio: the order of the list
- Any order: it depends on the dispatcher
> `awaitAll` returns results in the same order as the list of `Deferred` values, whichever finished first.

? A coroutine runs a long calculation that never calls a suspend function, inside `withTimeoutOrNull(400.milliseconds)`. What happens at 400 ms?
- It's stopped immediately, wherever it is
- It returns `null` at once, and the calculation is thrown away
+ Nothing yet: cancellation is cooperative, so it can only stop when it reaches a suspension point
> Cancellation is delivered at suspension points such as `delay` or `await`. Code that never reaches one keeps going, which is what happened with `Thread.sleep` in the feeds.
```
