---
title: "Stage 10 · Live Race: Stream the Stage as a Flow"
short: Live Race
number: "4.4"
day: 4
kind: lab
minutes: 105
summary: Model a stage's events as a sealed type, replay them as a cold flow, shape the feed with operators, measure buffer against conflate with a slow commentator, and share a scoreboard with stateIn.
objectives:
  - Model what happens in a stage as a sealed `RaceEvent` type
  - Replay a stage as a cold `Flow` with the `flow { }` builder, and collect it from `main`
  - Build `gapChanges` and `biggestGapSoFar` from flow operators
  - Measure how `buffer()` and `conflate()` change a slow collector's run
  - Share one run of a stage as a `StateFlow` scoreboard, and test it with `backgroundScope`
start: checkpoints/09-time-checks
solution: checkpoints/10-live-race
---

So far Peloton has read every stage after the finish. This stage makes it live. By the end, `live 4` replays Stage 4 event by event as it happens, `live 6 --gaps` follows only the gap between the leaders and the chasers, `commentator 4` shows what a slow reader does to a fast feed, and a scoreboard shares one run of the stage with anyone who wants to read it.

Open `checkpoints/09-time-checks` in your IDE and work in it. The ideas are in the [Flow road book](lesson:flow).

## Step 1: What happens in a stage

Four things happen during a Peloton stage: a gap check, an intermediate sprint, a summit, and the finish. Each happens at a km mark. That's a closed set of cases, so model it as a sealed interface (Day 2's tool for "one of these, and nothing else"). Create `src/main/kotlin/dev/peloton/LiveRace.kt`:

```kotlin title="LiveRace.kt"
package dev.peloton

/** Something that happens during a stage, at a point on the road. */
sealed interface RaceEvent {
    val km: Double

    data class GapCheck(override val km: Double, val gap: RaceTime) : RaceEvent
    data class SprintWon(override val km: Double, val bib: Int) : RaceEvent
    data class SummitReached(override val km: Double, val climb: String, val bib: Int) : RaceEvent
    data class StageWon(override val km: Double, val bib: Int, val time: RaceTime) : RaceEvent
}
```

`raceEvents` builds a stage's events from what Peloton already knows: a gap check every 20 km (using `gapAt` from Stage 9), each sprint and summit from the route book, and the finish. The stage's top sprint scorer wins every sprint and its top mountain scorer reaches every summit first; it's a replay, not real live data.

```kotlin title="LiveRace.kt"
/**
 * Every event of a stage in road order: a gap check every 20 km, each intermediate sprint (won by the
 * stage's top sprint scorer), each summit (reached first by its top mountain scorer), then the finish.
 */
fun raceEvents(race: Race, stageNumber: Int): List<RaceEvent> {
    val stage = race.stage(stageNumber)
    val results = race.results(stageNumber)
    val winner = results.first()
    val sprinter = results.topScorers(1) { it.sprint }.firstOrNull()?.bib ?: winner.bib
    val climber = results.topScorers(1) { it.kom }.firstOrNull()?.bib ?: winner.bib

    val gapChecks = generateSequence(20.0) { it + 20.0 }.takeWhile { it < stage.km }
        .map { km -> RaceEvent.GapCheck(km, RaceTime(gapAt(race, stageNumber, km))) }
        .toList()
    val sprints = stage.sprintsAtKm.map { RaceEvent.SprintWon(it, sprinter) }
    val summits = stage.climbs.map { RaceEvent.SummitReached(it.atKm, it.name, climber) }
    val finish = RaceEvent.StageWon(stage.km, winner.bib, requireNotNull(winner.time))

    return (gapChecks + sprints + summits).sortedBy { it.km } + finish
}
```

Now print a stage from the plain list. Add this to the end of `Main.kt`, and a `"live" -> printLive(race, stage ?: 6)` branch to the `when` in `main`, after `"timecheck"`:

```kotlin title="Main.kt"
fun printLive(race: Race, stage: Int) {
    println("📺 Live · stage $stage · ${race.stage(stage).start} → ${race.stage(stage).finish}")
    raceEvents(race, stage).forEach { event ->
        val line = when (event) {
            is RaceEvent.GapCheck -> "⏱  gap ${event.gap.asGap()}"
            is RaceEvent.SprintWon -> "🟢 sprint won by ${race.nameOf(event.bib)}"
            is RaceEvent.SummitReached -> "⛰️  ${event.climb}: ${race.nameOf(event.bib)} first over the top"
            is RaceEvent.StageWon -> "🏁 ${race.nameOf(event.bib)} wins the stage in ${event.time}"
        }
        println("   km ${event.km.toString().padStart(5)}  $line")
    }
}
```

```console
$ ./gradlew -q run --args="live 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📺 Live · stage 4 · Granite Ridge → Mount Bytecode
   km  20.0  ⏱  gap +0:01
   km  40.0  ⏱  gap +0:02
   km  60.0  ⏱  gap +0:03
   km  61.0  🟢 sprint won by Felix Brandauer
   km  80.0  ⏱  gap +0:04
   km  97.5  ⛰️  Col des Lambdas: Iñigo Sarasola first over the top
   km 100.0  ⏱  gap +0:05
   km 120.0  ⏱  gap +0:06
   km 140.0  ⏱  gap +0:07
   km 151.2  ⛰️  Mount Bytecode: Iñigo Sarasola first over the top
   km 151.2  🏁 Iñigo Sarasola wins the stage in 4:11:47
```

Eleven events, all printed at once. Correct, but hardly live: it's the newspaper report, not the TV coverage.

```quiz
? You delete the `is RaceEvent.SummitReached` branch from the `when` in `printLive`. What happens?
- It compiles, and summits print as an empty line
+ It doesn't compile: `'when' expression must be exhaustive. Add the 'is SummitReached' branch or an 'else' branch.`
- It compiles, and `printLive` throws when the first summit arrives
> `RaceEvent` is sealed, so the compiler knows every case, and a `when` used as a value has to cover all of them. That's the error you get if you try it.
```

## Step 2: Make it live

Turn the list into a feed that sends one event every 150 ms. Add this to `LiveRace.kt`, with the imports `kotlinx.coroutines.delay`, `kotlinx.coroutines.flow.Flow`, `kotlinx.coroutines.flow.flow`, `kotlin.time.Duration` and `kotlin.time.Duration.Companion.milliseconds`:

```kotlin title="LiveRace.kt"
/** Replays a stage as a live feed, one event every [tick]. It's cold: each collector gets its own replay from km 0. */
fun liveStage(race: Race, stageNumber: Int, tick: Duration = 150.milliseconds): Flow<RaceEvent> = flow {
    for (event in raceEvents(race, stageNumber)) {
        delay(tick)
        emit(event)
    }
}
```

`liveStage` isn't a suspend function: it returns at once with a description of the feed. The `flow { }` block is what runs, and it may suspend, because it only runs inside `collect`.

Now switch `printLive` over. It needs three small changes:

1. `fun printLive` becomes `suspend fun printLive`, because `collect` is a suspend function.
2. `raceEvents(race, stage).forEach { event ->` becomes `liveStage(race, stage).collect { event ->`.
3. In `main`, the call goes inside `runBlocking`: `"live" -> runBlocking { printLive(race, stage ?: 6) }`.

```console
$ ./gradlew -q run --args="live 4"
```

The output is the same as in Step 1, but now it arrives one line every 150 ms, like a live ticker: 11 events in about 1.65 seconds.

> [!KEY] `collect` turns the tap on
> `liveStage(race, 4)` only describes the feed. Each `collect` runs the `flow { }` block from the start, and returns when the last event has been emitted.

```quiz
? You write `"live" -> runBlocking { liveStage(race, stage ?: 6) }`, without `printLive`. What does `live 4` print after the banner?
- The 11 events, because `runBlocking` runs the flow
+ Nothing: the flow is created but never collected, so its block never runs
- A compiler error, because a flow must be collected
> A cold flow does nothing until it's collected, and the compiler doesn't insist that you collect it. Without `collect`, the `flow { }` block never runs.
```

## Step 3: Follow the gap

A team car only wants the gap, and only when it changes. Write two operator chains as extension functions on `Flow<RaceEvent>` in `LiveRace.kt`:

```kotlin title="LiveRace.kt"
/** The gap between the leaders and the chasers, each time it changes. */
fun Flow<RaceEvent>.gapChanges(): Flow<RaceTime> = TODO()

/** The biggest gap so far, starting from zero and updated after every gap check. */
fun Flow<RaceEvent>.biggestGapSoFar(): Flow<RaceTime> = TODO()
```

> [!HINT] Which operators do I need for `gapChanges`?
> Keep only the gap checks with `filterIsInstance<RaceEvent.GapCheck>()`, turn each one into its gap with `map`, then drop repeats with `distinctUntilChanged()`.

> [!HINT] How does `biggestGapSoFar` remember the biggest gap?
> `scan(RaceTime.ZERO) { biggest, check -> … }` carries a running value from one gap check to the next and emits it every time. `RaceTime` is `Comparable`, so `maxOf(biggest, check.gap)` works.

> [!ANSWER]
> ```kotlin title="LiveRace.kt"
> fun Flow<RaceEvent>.gapChanges(): Flow<RaceTime> =
>     filterIsInstance<RaceEvent.GapCheck>().map { it.gap }.distinctUntilChanged()
>
> fun Flow<RaceEvent>.biggestGapSoFar(): Flow<RaceTime> =
>     filterIsInstance<RaceEvent.GapCheck>().scan(RaceTime.ZERO) { biggest, check -> maxOf(biggest, check.gap) }
> ```
> The imports are `distinctUntilChanged`, `filterIsInstance`, `map` and `scan`, all from `kotlinx.coroutines.flow`.

Give `live` a `--gaps` option. Add this function to `Main.kt`, and change the `live` branch to `"live" -> runBlocking { if ("--gaps" in args) printGapChanges(race, stage ?: 6) else printLive(race, stage ?: 6) }`:

```kotlin title="Main.kt"
suspend fun printGapChanges(race: Race, stage: Int) {
    println("⏱  Gap changes · stage $stage")
    liveStage(race, stage).gapChanges().collect { println("   ${it.asGap()}") }
}
```

```console
$ ./gradlew -q run --args="live 6 --gaps"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
⏱  Gap changes · stage 6
   +0:01
   +0:03
   +0:04
   +0:05
   +0:07
   +0:08
   +0:09
   +0:11
```

Stage 6 has 13 events. Only the 8 gap checks get through, and they come out at the pace of the feed, because the operators wait for each event too. You'll find that `distinctUntilChanged` has nothing to drop: with a check only every 20 km, each gap differs from the last. The Cat 2 climb below makes the checks denser so you can watch it work. `biggestGapSoFar` gets its test in Step 5.

```quiz
? `gapChanges()` is called on `liveStage(race, 6)`. When does `filterIsInstance` start looking at events?
+ Only when `collect` is called on the end of the chain; until then, nothing runs
- As soon as `gapChanges()` is called, so the gaps are ready before anyone collects
- After the whole stage has been emitted, like a list operation
> Flow operators are lazy: each one wraps the flow before it. Collecting the last flow runs the whole chain, one event at a time.
```

## Step 4: The commentator can't keep up

A TV commentator needs 400 ms to describe an event, but the feed sends one every 150 ms. Add a `commentator` command that collects Stage 4 three ways and times each. Add this to `Main.kt`, with the imports `kotlinx.coroutines.delay`, `kotlinx.coroutines.flow.buffer` and `kotlinx.coroutines.flow.conflate`:

```kotlin title="Main.kt"
/** A commentator needs 400 ms to describe each event, but the events come every 150 ms. */
suspend fun printCommentator(race: Race, stage: Int) {
    println("🎙️  Commentator · stage $stage · events every 150 ms · 400 ms to describe each one")
    for ((label, flow) in listOf(
        "every event" to liveStage(race, stage),
        "buffer()" to liveStage(race, stage).buffer(),
        "conflate()" to liveStage(race, stage).conflate(),
    )) {
        var described = 0
        val (_, time) = kotlin.time.measureTimedValue {
            flow.collect {
                delay(400)
                described++
            }
        }
        println("   ${label.padEnd(12)} described $described events in ${time.inWholeMilliseconds} ms")
    }
}
```

Add the branch `"commentator" -> runBlocking { printCommentator(race, stage ?: 6) }`, and finish the usage text with `| live <n> [--gaps] | commentator <n>`. Before you run it, predict the three times.

```console
$ ./gradlew -q run --args="commentator 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🎙️  Commentator · stage 4 · events every 150 ms · 400 ms to describe each one
   every event  described 11 events in 6229 ms
   buffer()     described 11 events in 4624 ms
   conflate()   described 5 events in 2174 ms
```

In three runs: every event took 6,153–6,229 ms, `buffer()` 4,602–4,624 ms, and `conflate()` described 5 events in 2,171–2,174 ms.

- **Every event:** each `emit` waits until the commentator is done, so the feed slows to the commentator's pace: 11 × (150 + 400) = 6,050 ms, plus overhead.
- **`buffer()`:** the feed runs ahead into a queue in its own coroutine. Only the describing is left: 150 + 11 × 400 = 4,550 ms.
- **`conflate()`:** the commentator always takes the newest event and skips the rest. It still gets the finish, because the last event is always the newest.

```quiz
? Why did the commentator without a buffer take about 6.2 seconds, when the feed itself only lasts 1.65 seconds?
- The 400 ms `delay` in the collector also delays the commentator's clock
+ Each `emit` waits until the collector has finished with the value, so the 150 ms ticks and the 400 ms descriptions add up
- Without a buffer, the feed sends every event twice
> By default the producer and the collector take turns in one coroutine. `buffer()` puts them in separate coroutines so their waits overlap.
```

## Step 5: A scoreboard everyone can read

A TV graphic needs the state of the race right now: where the race is, the gap, and the latest headline. Add the `Scoreboard` and a function that folds one event into it to `LiveRace.kt`:

```kotlin title="LiveRace.kt"
/** What a TV graphic shows: where the race is, the current gap, and the latest thing that happened. */
data class Scoreboard(
    val km: Double = 0.0,
    val gap: RaceTime = RaceTime.ZERO,
    val latest: String = "Waiting for the start",
    val finished: Boolean = false,
)

/** Folds one event into the scoreboard. */
fun Scoreboard.after(event: RaceEvent, race: Race): Scoreboard = when (event) {
    is RaceEvent.GapCheck -> copy(km = event.km, gap = event.gap, latest = "Gap ${event.gap.asGap()} at km ${event.km}")
    is RaceEvent.SprintWon -> copy(km = event.km, latest = "${race.nameOf(event.bib)} wins the sprint")
    is RaceEvent.SummitReached -> copy(km = event.km, latest = "${race.nameOf(event.bib)} first over ${event.climb}")
    is RaceEvent.StageWon -> copy(km = event.km, latest = "${race.nameOf(event.bib)} wins in ${event.time}", finished = true)
}
```

Now the main event. Write `scoreboard`: it turns the live feed into a `StateFlow<Scoreboard>` that runs the stage once, in `scope`, and shares the latest board with every reader.

```kotlin title="LiveRace.kt"
/**
 * A scoreboard everyone can read. It's hot: the stage runs once, in [scope], and every reader shares it.
 * A new reader gets the latest board at once instead of a replay from km 0.
 */
fun Flow<RaceEvent>.scoreboard(race: Race, scope: CoroutineScope): StateFlow<Scoreboard> = TODO()
```

> [!HINT] How do I get from events to boards?
> The same way `biggestGapSoFar` got from gap checks to a running maximum: `scan(Scoreboard()) { board, event -> board.after(event, race) }` gives you a `Flow<Scoreboard>`.

> [!HINT] How do I make it a `StateFlow`?
> `.stateIn(scope, SharingStarted.Eagerly, Scoreboard())`: run it in `scope`, start now, and show an empty board until the first event.

> [!ANSWER]
> ```kotlin title="LiveRace.kt"
> fun Flow<RaceEvent>.scoreboard(race: Race, scope: CoroutineScope): StateFlow<Scoreboard> =
>     scan(Scoreboard()) { board, event -> board.after(event, race) }
>         .stateIn(scope, SharingStarted.Eagerly, Scoreboard())
> ```
> Import `kotlinx.coroutines.CoroutineScope`, and `SharingStarted`, `StateFlow` and `stateIn` from `kotlinx.coroutines.flow`.

No command reads the scoreboard yet (the Cat 1 climb adds one), so the tests are how you see it work. Bring them in from the solution folder:

```console
$ cp ../10-live-race/src/test/kotlin/dev/peloton/LiveRaceTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 68 tests passed
```

Read the scoreboard test in `LiveRaceTest.kt`:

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

Before any event, `board.value` is the empty board. `first { it.finished }` waits for the finish, 1,650 ms of virtual time later. The stage runs in `backgroundScope`, which `runTest` cancels when the test body ends, so a hot flow can never keep a test waiting. The six tests replayed whole stages and took 85–237 ms of real time in three runs.

- **IntelliJ IDEA:** click the green ▶ in the gutter next to `class LiveRaceTest`.
- **VS Code:** run the task **Peloton: test**.

<!-- screenshot: intellij-liveracetest · the six green LiveRaceTest tests in IntelliJ's Run window -->

> [!KEY] One run, many readers
> `stateIn` collects the cold feed once, in the scope you give it, and every reader of the `StateFlow` sees the same current board. A reader who joins late gets the latest board, not a replay.

```quiz
? Why does the test read the final board with `board.first { it.finished }` rather than `board.toList().last()`?
- `toList()` isn't defined for a `StateFlow`
- `toList()` would return only the first board
+ A `StateFlow` never completes, so `toList()` would wait forever; `first` returns as soon as a board matches
> Hot flows keep their current value forever and never signal "done". Read them with `value` or `first { … }`.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 68 tests passed`
- [ ] `./gradlew -q run --args="live 4"` prints Stage 4's 11 events one at a time, ending with `🏁 Iñigo Sarasola wins the stage in 4:11:47`
- [ ] `./gradlew -q run --args="live 6 --gaps"` prints 8 gaps, from `+0:01` to `+0:11`
- [ ] `./gradlew -q run --args="commentator 4"` shows `conflate()` describing 5 events in about 2.2 seconds

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · The biggest gap, live
> Add a `--biggest` option: `live 4 --biggest` prints `biggestGapSoFar()` for Stage 4, one line per value, the way `--gaps` prints `gapChanges()`. Done when it prints `s.t.` then `+0:01` up to `+0:07`.
>
> > [!HINT] Where does the option go?
> > Copy `printGapChanges` to a `printBiggestGap` that calls `biggestGapSoFar()`, and choose between the three printers in the `live` branch.
>
> > [!HINT] The `if` is getting long
> > A `when` without an argument reads better: `when { "--gaps" in args -> … ; "--biggest" in args -> … ; else -> printLive(…) }`.
>
> > [!ANSWER]
> > ```kotlin title="Main.kt"
> > "live" -> runBlocking {
> >     when {
> >         "--gaps" in args -> printGapChanges(race, stage ?: 6)
> >         "--biggest" in args -> printBiggestGap(race, stage ?: 6)
> >         else -> printLive(race, stage ?: 6)
> >     }
> > }
> > ```
> > ```kotlin title="Main.kt"
> > suspend fun printBiggestGap(race: Race, stage: Int) {
> >     println("📈 Biggest gap so far · stage $stage")
> >     liveStage(race, stage).biggestGapSoFar().collect { println("   ${it.asGap()}") }
> > }
> > ```
> > ```console
> > $ ./gradlew -q run --args="live 4 --biggest"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > 📈 Biggest gap so far · stage 4
> >    s.t.
> >    +0:01
> >    +0:02
> >    +0:03
> >    +0:04
> >    +0:05
> >    +0:06
> >    +0:07
> > ```
> > The first line is `scan`'s starting value, `RaceTime.ZERO`, which `asGap()` shows as `s.t.`. The tests still print `✅ 68 tests passed`.

> [!CHALLENGE] Cat 2 · Give `distinctUntilChanged` some work
> Add a `gapEvery: Double = 20.0` parameter to `raceEvents` and `liveStage`, so a feed can check the gap more often. Then add this test to `LiveRaceTest` (it also needs the import `kotlinx.coroutines.flow.filterIsInstance`). Done when `./gradlew -q test` prints `✅ 69 tests passed`.
>
> ```kotlin title="LiveRaceTest.kt"
> @Test
> fun `dense gap checks repeat gaps, and gap changes drop the repeats`() = runTest {
>     val checks = liveStage(race, 4, gapEvery = 5.0).filterIsInstance<RaceEvent.GapCheck>().toList()
>     val changes = liveStage(race, 4, gapEvery = 5.0).gapChanges().toList()
>     assertEquals(30, checks.size)
>     assertEquals(9, changes.size)
> }
> ```
>
> > [!HINT] Where is the 20 km hidden?
> > In `raceEvents`: `generateSequence(20.0) { it + 20.0 }`. Both 20s become `gapEvery`.
>
> > [!HINT] How does `liveStage` pass it on?
> > Add `gapEvery: Double = 20.0` after `tick`, and call `raceEvents(race, stageNumber, gapEvery)`. With default values, every existing call still compiles.
>
> > [!ANSWER]
> > ```kotlin title="LiveRace.kt"
> > fun raceEvents(race: Race, stageNumber: Int, gapEvery: Double = 20.0): List<RaceEvent> {
> >     // ...
> >     val gapChecks = generateSequence(gapEvery) { it + gapEvery }.takeWhile { it < stage.km }
> >     // ...
> > }
> >
> > fun liveStage(
> >     race: Race,
> >     stageNumber: Int,
> >     tick: Duration = 150.milliseconds,
> >     gapEvery: Double = 20.0,
> > ): Flow<RaceEvent> = flow {
> >     for (event in raceEvents(race, stageNumber, gapEvery)) {
> >         delay(tick)
> >         emit(event)
> >     }
> > }
> > ```
> > Checking every 5 km gives 30 gap checks on Stage 4: `s.t.`, then four `+0:01` in a row, four `+0:02` and so on up to `+0:08`. `gapChanges()` keeps 9 of them, one per new value. `./gradlew -q test` prints `✅ 69 tests passed`.

> [!CHALLENGE] Cat 1 · Put the scoreboard on screen
> Add a `--board` option: `live 4 --board` reads the `StateFlow` from `scoreboard` and prints every board until the stage is finished, then the program ends. Done when it prints 12 boards, from `Waiting for the start` to `Iñigo Sarasola wins in 4:11:47`, and returns to the prompt.
>
> > [!HINT] Which scope does `scoreboard` need?
> > Wrap the function body in `coroutineScope { … }` and pass `this`. When Stage 4's feed ends, the coroutine that `stateIn` started ends too, so the scope can finish.
>
> > [!HINT] My program never ends
> > A `StateFlow` never completes, so a plain `collect` on it never returns. `transformWhile { emit(it); !it.finished }` passes each board on and stops after the finished one (`takeWhile` would drop the finished board).
>
> > [!ANSWER]
> > ```kotlin title="Main.kt"
> > /** Reads the scoreboard StateFlow and prints each board until the stage is over. */
> > suspend fun printScoreboard(race: Race, stage: Int) = coroutineScope {
> >     println("📋 Scoreboard · stage $stage")
> >     val board = liveStage(race, stage).scoreboard(race, this)
> >     board.transformWhile { emit(it); !it.finished }
> >         .collect { println("   km ${it.km.toString().padStart(5)} · gap ${it.gap.asGap().padEnd(5)} · ${it.latest}") }
> > }
> > ```
> > Add `"--board" in args -> printScoreboard(race, stage ?: 6)` to the `live` branch (the `when` from the Cat 3 climb), and import `kotlinx.coroutines.coroutineScope` and `kotlinx.coroutines.flow.transformWhile`.
> > ```console
> > $ ./gradlew -q run --args="live 4 --board"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > 📋 Scoreboard · stage 4
> >    km   0.0 · gap s.t.  · Waiting for the start
> >    km  20.0 · gap +0:01 · Gap +0:01 at km 20.0
> >    km  40.0 · gap +0:02 · Gap +0:02 at km 40.0
> >    km  60.0 · gap +0:03 · Gap +0:03 at km 60.0
> >    km  61.0 · gap +0:03 · Felix Brandauer wins the sprint
> >    km  80.0 · gap +0:04 · Gap +0:04 at km 80.0
> >    km  97.5 · gap +0:04 · Iñigo Sarasola first over Col des Lambdas
> >    km 100.0 · gap +0:05 · Gap +0:05 at km 100.0
> >    km 120.0 · gap +0:06 · Gap +0:06 at km 120.0
> >    km 140.0 · gap +0:07 · Gap +0:07 at km 140.0
> >    km 151.2 · gap +0:07 · Iñigo Sarasola first over Mount Bytecode
> >    km 151.2 · gap +0:07 · Iñigo Sarasola wins in 4:11:47
> > ```
> > The gap stays put on sprint and summit boards, because only a gap check changes it. The tests still print `✅ 68 tests passed`.

> [!TAKEAWAYS]
> - **A sealed `RaceEvent` makes a `when` over events exhaustive**: forget a case and the build fails, so every printer handles every event.
> - **`liveStage` is a cold flow built with `flow { }`**: calling it does nothing, and every `collect` replays the stage from km 0, one event per tick.
> - **Flow operators such as `filterIsInstance`, `map`, `distinctUntilChanged` and `scan` build new flows**, so `gapChanges` and `biggestGapSoFar` are one-line extension functions.
> - **A slow collector slows a flow down unless you say otherwise**: Stage 4's commentator took about 6.2 s for every event, about 4.6 s with `buffer()`, and about 2.2 s for 5 events with `conflate()`.
> - **`stateIn` turns a cold flow into a shared `StateFlow`**: the stage runs once, every reader gets the latest board, and tests start it in `backgroundScope`.

```quiz
? Two parts of Peloton each call `collect` on the same `liveStage(race, 6)`. What happens?
- The second collector gets only the events that haven't been emitted yet
+ Each collector gets its own replay of Stage 6 from km 0
- The second `collect` throws, because a flow can only be collected once
> `liveStage` is cold: its `flow { }` block runs once for every collector. To share one run, turn it into a `StateFlow` with `stateIn`.

? Which events can get past `gapChanges()`'s first operator, `filterIsInstance<RaceEvent.GapCheck>()`?
- Every event, because each one has a `km`
+ Only the gap checks; sprints, summits and the finish are dropped
- Only gap checks whose gap differs from the one before
> `filterIsInstance` keeps one type. Dropping repeated gaps is the job of `distinctUntilChanged()`, at the end of the chain.

? With `conflate()`, why did the commentator still describe the finish, even though it skipped six events?
- `conflate()` never drops the last event of a stage by special rule
- The finish took longer to emit, so the commentator caught up
+ `conflate()` always hands the collector the newest value, and the finish is the last value the feed emits
> A conflated collector skips values it had no time for, but it never misses the most recent one, which is exactly what a live display wants.

? In Step 5, why does `scoreboard` take a `CoroutineScope` parameter?
+ `stateIn` starts a coroutine that collects the feed, and the scope decides how long that coroutine may live
- A `StateFlow` can only be created inside `runBlocking`
- The scope stores the board's value between readers
> Hot flows run in a coroutine of their own. Passing the scope keeps it structured: in tests that's `backgroundScope`, which `runTest` cancels when the test ends.
```
