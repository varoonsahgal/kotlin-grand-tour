---
title: "Flow: A Race That Arrives Over Time"
short: Flow
number: "4.3"
day: 4
kind: handout
minutes: 75
summary: Cold flows and the flow builder, operators that shape a stream, back-pressure with buffer and conflate, StateFlow and stateIn for a shared scoreboard, and flow tests that run in virtual time.
objectives:
  - Build a cold flow with `flow { }` and explain why nothing happens until it's collected
  - Shape a flow with `filterIsInstance`, `map`, `distinctUntilChanged` and `scan`
  - Choose between no buffer, `buffer()` and `conflate()` when the collector is slower than the flow
  - Turn a cold flow into a shared `StateFlow` with `stateIn`
  - Test flows with `runTest`, `toList`, `currentTime` and `backgroundScope`
---

In Stage 9 every question had one answer: ask a feed, get a time check. A live race is different. There's a gap check every 20 km, a sprint, a summit, then the finish, and each one arrives when it happens. Kotlin's type for values that arrive over time is **`Flow`**. It works like a Java `Stream` whose next value can take a while to come, and whose code can suspend while it waits. In [Stage 10](lesson:live-race) you'll turn every stage into a live feed, then into a scoreboard that anyone can read.

`Flow` is part of kotlinx-coroutines, the library you added in [Stage 9](lesson:time-checks), so there's nothing new to install. Everything in this road book builds on suspend functions from [the coroutines road book](lesson:coroutines).

## Cold flows: a tap you turn on

**A cold flow does nothing until someone collects it, and every collector gets its own run from the start.** It's a tap: no water runs until you turn it on, and each person who turns it on gets their own water. You build one with `flow { }` and send each value with `emit`:

```kotlin title="LiveRace.kt"
/** Replays a stage as a live feed, one event every [tick]. It's cold: each collector gets its own replay from km 0. */
fun liveStage(race: Race, stageNumber: Int, tick: Duration = 150.milliseconds): Flow<RaceEvent> = flow {
    for (event in raceEvents(race, stageNumber)) {
        delay(tick)
        emit(event)
    }
}
```

Calling `liveStage(race, 4)` only describes the feed. On its own, it prints nothing and waits for nothing. `collect` turns the tap on: it runs the `flow { }` block and hands each emitted event to your lambda.

```kotlin title="Main.kt"
liveStage(race, stage).collect { event ->
    val line = when (event) {
        is RaceEvent.GapCheck -> "⏱  gap ${event.gap.asGap()}"
        is RaceEvent.SprintWon -> "🟢 sprint won by ${race.nameOf(event.bib)}"
        is RaceEvent.SummitReached -> "⛰️  ${event.climb}: ${race.nameOf(event.bib)} first over the top"
        is RaceEvent.StageWon -> "🏁 ${race.nameOf(event.bib)} wins the stage in ${event.time}"
    }
    println("   km ${event.km.toString().padStart(5)}  $line")
}
```

`collect` is a suspend function: it returns when the flow has emitted its last event. Collect the same flow twice and the stage runs twice. In a test, two `toList()` calls on one `liveStage(race, 4)` gave 11 events each and moved the virtual clock to 3,300 ms, two full replays of 1,650 ms.

Compared with Java: a `Stream` is lazy too, but you can only use it once and it can't suspend. A `Flow` can be collected again and again, and both the producer and the collector can call suspend functions such as `delay`.

> [!KEY] A cold flow is a recipe, not a broadcast
> Nothing runs until `collect`, and each collector gets its own run from the first value. Two viewers of `liveStage` each watch the stage from km 0.

```quiz
? A colleague writes `val feed = liveStage(race, 4)` and nothing else. What has happened after that line?
+ Nothing yet: the flow has been described, but no event is produced until something collects it
- The stage has started in the background, and the events are queued for later
- The stage has run to the end, and the events are stored in `feed`
> A cold flow runs its `flow { }` block only when it's collected, once for each collector.
```

## Operators shape the stream

**An operator takes a flow and returns a new flow, and nothing runs until the end of the chain is collected.** Think of the race radio operator: everything that happens on the road comes in, but only the gap times go out to the team cars, and only when they've changed. Peloton's `gapChanges` does exactly that:

```kotlin title="LiveRace.kt"
/** The gap between the leaders and the chasers, each time it changes. */
fun Flow<RaceEvent>.gapChanges(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>().map { it.gap }.distinctUntilChanged()

/** The biggest gap so far, starting from zero and updated after every gap check. */
fun Flow<RaceEvent>.biggestGapSoFar(): Flow<RaceTime> =
    filterIsInstance<RaceEvent.GapCheck>().scan(RaceTime.ZERO) { biggest, check -> maxOf(biggest, check.gap) }
```

- `filterIsInstance<RaceEvent.GapCheck>()` keeps one type and gives you a `Flow<RaceEvent.GapCheck>`, so `it.gap` compiles without a cast.
- `map` changes each value, as on a list.
- `distinctUntilChanged()` drops a value that equals the one just before it.
- `scan` is a running total: it emits its starting value, then the result after every value. `fold` gives you only the final result; `scan` gives you every step on the way.

They're extension functions on `Flow`, so `gapChanges` is too, and it reads like a sentence. On Stage 4, `biggestGapSoFar()` emits `0:00:00` first, then `0:00:01` up to `0:00:07`, one for each gap check. On Stage 6, `gapChanges()` emits eight gaps, from `+0:01` to `+0:11`.

```quiz
? `biggestGapSoFar()` on Stage 4 emits eight values, but Stage 4 has only seven gap checks. Where does the extra one come from?
- `distinctUntilChanged` adds the finish time
+ `scan` emits its starting value, `RaceTime.ZERO`, before it sees any gap check
- `filterIsInstance` lets the `StageWon` event through as well
> `scan(initial) { … }` first emits `initial`, then one running result per value. That's why Stage 10's test checks that the first value is `RaceTime.ZERO`.
```

## Back-pressure: when the commentator can't keep up

**By default a flow runs at the speed of its collector: `emit` waits until the collector has finished with the value.** Picture a TV commentator. Events come every 150 ms, but describing each one takes 400 ms. Stage 10's `commentator 4` command collects Stage 4's 11 events three ways, with a `delay(400)` for each:

```kotlin title="Main.kt"
"every event" to liveStage(race, stage),
"buffer()" to liveStage(race, stage).buffer(),
"conflate()" to liveStage(race, stage).conflate(),
```

In three runs on a laptop:

| Collected with | Events described | Time | Why |
|---|---|---|---|
| nothing extra | 11 | 6,153–6,229 ms | the feed waits for the commentator: 11 × (150 + 400) ms |
| `buffer()` | 11 | 4,602–4,624 ms | the feed runs ahead into a queue; the commentator works through it, 400 ms each |
| `conflate()` | 5 | 2,171–2,174 ms | the commentator only takes the latest event and skips the ones there was no time for |

`buffer()` runs the producer in its own coroutine with a queue in between, so neither side waits for the other until the queue is full. `conflate()` keeps a queue of one: a new value replaces an old one that hasn't been taken yet. The conflated commentator described the events at km 20, 60, 97.5, 120 and 151.2. It skipped six, but it always gets the newest one, and that includes the finish.

Use `buffer()` when every value matters and you only want the two sides not to hold each other up. Use `conflate()` when only the latest value matters, as on a live scoreboard.

> [!KEY] Without a buffer, a slow collector slows the producer down
> `emit` suspends until the collector is done. `buffer()` lets the producer run ahead; `conflate()` drops values the collector had no time for.

```quiz
? A dashboard shows the current gap and needs a second to redraw. The feed sends a gap every 150 ms. Which fits best?
- No buffer, so the dashboard shows every gap in order
- `buffer()`, so the dashboard never misses a gap
+ `conflate()`, so each redraw shows the newest gap and old ones are skipped
> A dashboard only cares about the latest value. With `buffer()` it would fall further and further behind, drawing gaps that are already old.
```

## StateFlow: a scoreboard everyone can read

**A `StateFlow` is a hot flow that always holds one current value: it runs once, and every reader sees the latest value.** It's the big scoreboard by the finish line. It shows the current state to anyone who looks, and someone who arrives late sees the current score, not a replay from km 0. Stage 10 builds one from the cold live feed:

```kotlin title="LiveRace.kt"
fun Flow<RaceEvent>.scoreboard(race: Race, scope: CoroutineScope): StateFlow<Scoreboard> =
    scan(Scoreboard()) { board, event -> board.after(event, race) }
        .stateIn(scope, SharingStarted.Eagerly, Scoreboard())
```

`scan` folds each event into a new `Scoreboard`, a data class with the km, the gap and the latest headline. `stateIn` then turns the cold flow into a `StateFlow`. It starts one coroutine in `scope` that collects the upstream flow (`SharingStarted.Eagerly` means start straight away), and it begins with the value you pass, `Scoreboard()`, "Waiting for the start". `SharingStarted.WhileSubscribed()` would start the stage only when the first reader turns up.

A `StateFlow` behaves differently from a cold flow in four ways:

- It always has a value: `board.value` reads it without suspending.
- A new collector gets the current value at once, then every change.
- It skips a value equal to the current one, so a data class like `Scoreboard` works well in it.
- It never completes. `board.toList()` would wait forever, so read it with `first { it.finished }` or `value`.

If you want to set the value yourself, a `MutableStateFlow` has a `value` you can assign. Day 5's `RaceDesk` uses one.

> [!KEY] Cold flows replay, StateFlows share
> A cold flow runs once for every collector. A `StateFlow` runs once, in the scope you give `stateIn`, and every collector reads the same current value.

```quiz
? The scoreboard of Stage 4 is a `StateFlow`. A second reader starts collecting it at km 100. What does that reader see first?
- The first event of the stage, then a replay of everything up to km 100
- Nothing until the next event happens
+ The current board, with the gap and headline as of km 100, then each change after that
> A `StateFlow` hands every new collector its current value straight away. Only a cold flow replays from the start.
```

## Testing flows in virtual time

**`runTest` works for flows exactly as for suspend functions: delays are skipped, and `currentTime` says how much virtual time went by.** A cold flow that ends can be collected into a list:

```kotlin title="LiveRaceTest.kt"
@Test
fun `the live feed sends one event per tick`() = runTest {
    val events = liveStage(race, 4).toList()
    assertEquals(11, events.size)
    assertEquals(11 * 150L, currentTime)
}
```

A hot flow needs a scope to run in, and that scope should end with the test. That's what `backgroundScope` is for: coroutines started in it are cancelled when the test body finishes.

```kotlin title="LiveRaceTest.kt"
@Test
fun `the scoreboard holds the latest state of the stage`() = runTest {
    val board = liveStage(race, 4).scoreboard(race, backgroundScope)
    assertEquals(Scoreboard(), board.value)
    val final = board.first { it.finished }
    assertEquals(Scoreboard(151.2, RaceTime(7), "Iñigo Sarasola wins in 4:11:47", finished = true), final)
    assertEquals(11 * 150L, currentTime)
}
```

Stage 4's feed ends after the finish, so passing the test's own scope (`this`) would also work here. With a feed that never ends, it doesn't: `runTest` waits for every child of its scope, and the test fails once its timeout runs out. With a 3-second timeout, the failure message even tells you the fix:

```text
kotlinx.coroutines.test.UncompletedCoroutinesError: After waiting for 3s, there were active child jobs: ["coroutine#3":StandaloneCoroutine{Active}@1ba2cbae]. Use `TestScope.backgroundScope` to launch the coroutines that need to be cancelled when the test body finishes
```

Stage 10's six tests replay several whole stages and took 85–237 ms of real time in three runs.

```quiz
? Why does the scoreboard test pass `backgroundScope` to `scoreboard`, instead of starting the `StateFlow` in the test's own scope?
- `stateIn` only accepts `backgroundScope` inside `runTest`
+ Coroutines in `backgroundScope` are cancelled when the test body ends, so a hot flow can't keep the test waiting
- `backgroundScope` runs in real time, so the scoreboard sees real delays
> `runTest` waits for every child of its own scope. `backgroundScope` is for coroutines that should live only as long as the test body.
```

> [!TAKEAWAYS]
> - **A cold flow does nothing until it's collected**: `flow { emit(…) }` is a recipe, and every `collect` runs it again from the first value.
> - **Flow operators return new flows**: `filterIsInstance`, `map`, `distinctUntilChanged` and `scan` describe a pipeline that runs only when the end of it is collected.
> - **Without a buffer, a slow collector slows the producer down**: `buffer()` lets the producer run ahead into a queue, and `conflate()` keeps only the newest value.
> - **A `StateFlow` is a hot flow with one current value**: `stateIn` runs the upstream once in a scope, and every reader gets the latest value at once instead of a replay.
> - **A `StateFlow` never completes**: read it with `value` or `first { … }`, never `toList()`.
> - **`runTest` tests flows in virtual time**: collect cold flows with `toList()`, and start hot ones in `backgroundScope` so they stop when the test does.

```quiz
? You call `liveStage(race, 4)` once and collect the result twice, one collection after the other. How long does it take in virtual time?
- 1,650 ms: the second collection reuses the first one's events
+ 3,300 ms: each collection runs the stage again from km 0
- 0 ms: a flow that's been collected once is empty
> A cold flow runs its block once for every collector. Two collections of an 11-event feed with a 150 ms tick take 2 × 1,650 ms.

? In `gapChanges`, why does `map { it.gap }` compile without a cast to `RaceEvent.GapCheck`?
- `RaceEvent` has a `gap` property, so every event has one
+ `filterIsInstance<RaceEvent.GapCheck>()` returns a `Flow<RaceEvent.GapCheck>`, so the next operator sees that type
- `map` casts each value to the type its lambda needs
> `filterIsInstance` filters and narrows the type in one step, just like it does on a list.

? With `buffer()`, the commentator described all 11 events in about 4.6 seconds instead of about 6.2. Where did the time go?
- `buffer()` made the commentator's 400 ms delay shorter
- `buffer()` skipped the events the commentator had no time for
+ The feed no longer waited for the commentator: it ran ahead into a queue, so only the 11 × 400 ms of describing was left
> Without a buffer, each `emit` waits for the collector, so the 150 ms ticks and the 400 ms descriptions add up. With a buffer, the two overlap.

? Which code reads Stage 4's final scoreboard from a `StateFlow` without hanging?
- `board.toList().last()`
- `board.collect { }`, then read `board.value`
+ `board.first { it.finished }`
> A `StateFlow` never completes, so `toList()` and `collect` never return. `first { … }` returns as soon as a value matches, and cancels its collection.
```
