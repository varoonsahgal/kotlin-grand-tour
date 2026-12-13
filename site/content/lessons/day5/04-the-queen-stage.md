---
title: "The Queen Stage: Four Missions, Ninety Tests"
short: The Queen Stage
number: "5.4"
day: 5
kind: lab
minutes: 105
summary: The capstone. The acceptance tests are already written and ten of them fail. Add the team classification, put it on the API, raise a breakaway alert in the live feed, and keep a history of jury decisions, until all 90 tests pass and a stage 7 correction hands over the yellow jersey.
objectives:
  - Read failing acceptance tests and `TODO` stubs to work out what to build
  - Build the team classification from collection operations and serve it as JSON
  - Write your own Flow operator and handle a new case of a sealed interface everywhere the compiler asks
  - Keep the race and its correction history in one immutable state, changed with `updateAndGet`
  - Finish with `✅ 90 tests passed` and a jury decision that moves the yellow jersey
start: queen-stage
solution: checkpoints/99-queen-stage
---

The queen stage is the hardest day of a Grand Tour: the highest climbs, the biggest gaps, the day the race is decided. Yours works differently from the stages before it. Nobody walks you up the mountain step by step: the acceptance tests are already written, ten of them fail, and your job is to make them pass. Each part below gives you a mission brief, what done looks like, two hints and a solution in a fold. Try each part on your own first. Everything you need, you've used this week.

## Step 1: Read the start line

Open `queen-stage` and run the tests:

```console
$ ./gradlew -q test
QueenStageTest > the stage 7 jury decision moves the yellow jersey() FAILED
...
QueenStageTest > Sealed Class Racing wins the team classification() FAILED
    kotlin.NotImplementedError: An operation is not implemented: Queen stage, part 1: the team classification
...
❌ 10 of 90 tests failed
```

(Trimmed: each failure prints its reason.) The 80 tests from Stages 1 to 12 still pass; the 10 new ones are in `QueenStageTest.kt`, grouped by part. While you work, run only those:

```console
$ ./gradlew -q test --tests QueenStageTest
❌ 10 of 10 tests failed
```

The code tells you where to work. Every gap is a `TODO("Queen stage, part N: …")` or a comment that starts with `// Queen stage, part N`.

- **IntelliJ IDEA:** search the project with {{menu:Edit > Find > Find in Files…}} for `Queen stage`. Run a single test with the green ▶ in the gutter next to it.
- **VS Code:** search in files ({{key:vsc-find-files}}) for `Queen stage`.

<!-- screenshot: intellij-find-queen-stage · Find in Files listing the "Queen stage, part N" stubs and comments -->

`TODO()` is a standard library function that throws `NotImplementedError` with your message. Its return type is `Nothing`, so it fits anywhere a value is expected: that's how `teamClassification` can compile without a body.

> [!KEY] The failing tests are the route book
> Read a test before you write the code. Its name says what to build, its assertions say exactly what done looks like, and the failure message says how far you are.

## Step 2: Part 1 · The team classification

**Mission brief.** The race rules say: *the team classification adds up each team's three best times on every stage.* A team needs three finishers on every stage to be classified, and the lowest total leads. Write `teamClassification(race, afterStage)` in `TeamClassification.kt`. Then add a `teams [n]` command to `Main.kt` that prints it, so the race director can read it in a terminal.

**Done looks like.** The three Part 1 tests pass, and the full run reads `❌ 7 of 90 tests failed`. The command shows the leader's time and everyone else's gap:

```console
$ ./gradlew -q run --args="teams"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
👥 Team classification after stage 7
  1  Sealed Class Racing     74:48:06
  2  Extension Velo             +0:33
  3  Coroutine Cycling         +13:52
  4  Elvis Express             +17:28
  5  Companion Pro Team        +23:54
  6  Lambda Velo               +24:00
  7  Smart Cast CC             +26:24
  8  Data Class Racing         +30:59
  9  Flow Motion               +37:18
 10  Null Safety Pro           +39:45
 11  Inline Squadra            +40:39
 12  Suspend Racing            +55:57
```

> [!HINT] Half of it already exists
> Look at `teamOfTheDay` in `StageReport.kt`. It already adds up each team's three best times for *one* stage, then picks the minimum. Pull the summing part out into `teamTimes(results, riders): Map<String, RaceTime>` and let both functions use it. (One test checks that the leader after stage 1 is the team of the day, so they must agree.)

> [!HINT] From stages to standings
> For each stage in `1..afterStage`, take `teamTimes(...).toList()` and `flatMap` them into one list of `(team, time)` pairs. `groupBy` with a `valueTransform` gives each team its list of stage times; keep the teams whose list has `afterStage` entries, add them up with `fold(RaceTime.ZERO)`, sort, and subtract the leader's time for the gap.

> [!ANSWER]
> ```kotlin title="TeamClassification.kt"
> fun teamClassification(race: Race, afterStage: Int = race.stages.size): List<TeamStanding> {
>     val ranked = (1..afterStage)
>         .flatMap { stage -> teamTimes(race.results(stage), race.riders).toList() }
>         .groupBy(keySelector = { it.first }, valueTransform = { it.second })
>         .filterValues { it.size == afterStage }
>         .mapValues { (_, times) -> times.fold(RaceTime.ZERO) { total, time -> total + time } }
>         .toList()
>         .sortedBy { it.second }
>     val leaderTime = ranked.first().second
>     return ranked.map { (team, time) -> TeamStanding(team, time, time - leaderTime) }
> }
>
> /** Each team's three best times on one stage, added up. Teams with fewer than three finishers are left out. */
> fun teamTimes(results: List<StageResult>, riders: Map<Int, Rider>): Map<String, RaceTime> =
>     results.finishers()
>         .groupBy { riders[it.bib]?.team ?: "Unknown team" }
>         .filterValues { it.size >= 3 }
>         .mapValues { (_, teamResults) ->
>             teamResults.mapNotNull { it.time }.sorted().take(3).fold(RaceTime.ZERO) { sum, time -> sum + time }
>         }
> ```
>
> ```kotlin title="StageReport.kt"
> fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, RaceTime>? =
>     teamTimes(results, riders).minByOrNull { it.value }?.toPair()
> ```
>
> ```kotlin title="Main.kt"
> "teams" -> printTeams(race, stage ?: race.stages.size)
> ```
>
> ```kotlin title="Main.kt"
> fun printTeams(race: Race, afterStage: Int) {
>     println("👥 Team classification after stage $afterStage")
>     teamClassification(race, afterStage).forEachIndexed { index, standing ->
>         val shown = if (index == 0) standing.time.toString() else standing.gap.asGap()
>         println("${(index + 1).toString().padStart(3)}  ${standing.team.padEnd(22)} ${shown.padStart(9)}")
>     }
> }
> ```
>
> `RaceTime` is the value class from Day 2, with `plus`, `minus` and `compareTo`, so `fold`, `sortedBy` and `time - leaderTime` all read like arithmetic on plain numbers.

## Step 3: Part 2 · Teams on the API

**Mission brief.** `GET /classifications/teams` should answer with every team, leader first, as the `TeamStandingDto`s that are already declared in `Api.kt`: a place, the team, its total time as text, and a gap for everyone but the leader.

**Done looks like.** The Part 2 test passes (`❌ 6 of 90 tests failed`), and with the server running:

```console
$ curl -s localhost:18086/classifications/teams
[
    {
        "place": 1,
        "team": "Sealed Class Racing",
        "time": "74:48:06"
    },
    {
        "place": 2,
        "team": "Extension Velo",
        "time": "74:48:39",
        "gap": "+0:33"
    },
    ...
    {
        "place": 12,
        "team": "Suspend Racing",
        "time": "75:44:03",
        "gap": "+55:57"
    }
]
```

> [!HINT] What does the failing test get today?
> It gets `{"error": "No jersey called teams"}`: the request lands in `/classifications/{jersey}`, which doesn't know a jersey called `teams`. You need a route of its own for `/classifications/teams`.

> [!HINT] The same shape as the jerseys
> `teamClassification(desk.race).mapIndexed { index, standing -> TeamStandingDto(...) }`, with `standing.time.toString()` for the time and `if (index == 0) null else standing.gap.asGap()` for the gap.

> [!ANSWER]
> ```kotlin title="Api.kt"
> get("/classifications/teams") {
>     call.respond(teamClassification(desk.race).mapIndexed { index, standing ->
>         TeamStandingDto(index + 1, standing.team, standing.time.toString(), if (index == 0) null else standing.gap.asGap())
>     })
> }
> ```

```quiz
? You declare `get("/classifications/teams")` *after* `get("/classifications/{jersey}")`. What does `/classifications/teams` answer?
- `404` with `No jersey called teams`, because the first matching route wins
+ The team classification: Ktor prefers the route whose segment matches exactly over one with a parameter
- A startup error, because two routes overlap
> Ktor doesn't pick routes in declaration order: it picks the best match, and a constant segment like `teams` beats a `{jersey}` parameter. Tried both ways, the Part 2 test passes either way.
```

## Step 4: Part 3 · The breakaway alert

**Mission brief.** TV directors want a siren when a breakaway gets serious. Write the Flow operator `withBreakawayAlert(threshold)`: it passes every event through unchanged, and adds one `RaceEvent.BreakawayAlert` right after the *first* gap check whose gap reaches the threshold. Then make the new event show up everywhere an event can go: the scoreboard, the headline, the event kind, the terminal's icon, and the live stream, but only for clients that ask with `?alert=5`, so existing clients see exactly the stream they saw before.

**Done looks like.** All four Part 3 tests pass (`❌ 2 of 90 tests failed`). The scoreboard says `Breakaway! +0:05 at km 80.0` (a test checks that text). `live 6` raises the alert at 5 seconds:

```console
$ ./gradlew -q run --args="live 6"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📺 Live · stage 6 · Port Gradle → Coroutine Pass
   km  20.0  ⏱  gap +0:01
   km  40.0  ⏱  gap +0:03
   km  58.0  ⛰️  Suspend Saddle: Iñigo Sarasola first over the top
   km  60.0  ⏱  gap +0:04
   km  70.0  🟢 sprint won by Pieter Damsma
   km  80.0  ⏱  gap +0:05
   km  80.0  🚨 breakaway! the leaders are +0:05 clear
   km 100.0  ⏱  gap +0:07
   km 120.0  ⏱  gap +0:08
   km 121.0  ⛰️  Deadlock Ridge: Iñigo Sarasola first over the top
   km 140.0  ⏱  gap +0:09
   km 160.0  ⏱  gap +0:11
   km 178.3  ⛰️  Coroutine Pass: Iñigo Sarasola first over the top
   km 178.3  🏁 Andrés Quintanar wins the stage in 5:02:39
```

And `curl -sN "localhost:18086/live/6?alert=5"` includes one `event: breakaway` with `data: {"km":80.0,"headline":"breakaway! the leaders are +0:05 clear"}`: 14 events instead of 13.

Notice how the starter found all the places for you. Adding `BreakawayAlert` to the sealed interface `RaceEvent` made every `when` over events incomplete, and the starter filled each one with a `TODO`. Delete one of those branches and the compiler points straight at it:

```text
e: file:///…/src/main/kotlin/dev/peloton/LiveRace.kt:105:13 'when' expression must be exhaustive. Add the 'is BreakawayAlert' branch or an 'else' branch.
```

> [!KEY] A new case of a sealed type is a to-do list from the compiler
> Because no `when` over `RaceEvent` has an `else`, adding `BreakawayAlert` breaks the build at every place that must decide what an alert means. Nothing gets forgotten, and nothing compiles until it's handled.

> [!HINT] How do I write my own operator?
> An operator is an extension function that returns a new `flow { }`. Inside the builder, `collect` the upstream (`this@withBreakawayAlert`, or simply `collect`, since you're in an extension) and `emit` each event. A `var alerted = false` declared *inside* `flow { }` remembers whether you've already raised the alarm.

> [!HINT] When to emit the alert
> Emit the event first, then check: `if (!alerted && event is RaceEvent.GapCheck && event.gap >= threshold)`. Smart casting makes `event.gap` available after the `is` check. In the `sse` route, read `alert` with `toIntOrNull()` and apply the operator only when it isn't null.

> [!ANSWER]
> ```kotlin title="LiveRace.kt"
> fun Flow<RaceEvent>.withBreakawayAlert(threshold: RaceTime): Flow<RaceEvent> = flow {
>     var alerted = false
>     collect { event ->
>         emit(event)
>         if (!alerted && event is RaceEvent.GapCheck && event.gap >= threshold) {
>             alerted = true
>             emit(RaceEvent.BreakawayAlert(event.km, event.gap))
>         }
>     }
> }
> ```
>
> The four `TODO` branches:
>
> ```kotlin title="LiveRace.kt"
> // Scoreboard.after
> is RaceEvent.BreakawayAlert -> copy(km = event.km, latest = "Breakaway! ${event.gap.asGap()} at km ${event.km}")
> // headline
> is RaceEvent.BreakawayAlert -> "breakaway! the leaders are ${gap.asGap()} clear"
> // kind
> is RaceEvent.BreakawayAlert -> "breakaway"
> ```
>
> ```kotlin title="Main.kt"
> // printLive: alert at 5 seconds, with its own icon
> liveStage(race, stage).withBreakawayAlert(5.seconds).collect { event ->
>     val icon = when (event) {
>         // ... the other four branches stay as they are
>         is RaceEvent.BreakawayAlert -> "🚨"
>     }
> ```
>
> ```kotlin title="Api.kt"
> sse("/live/{number}") {
>     val race = desk.race
>     val stage = call.stageParameter(race)
>     val tick = call.request.queryParameters["tick"]?.toLongOrNull() ?: 150
>     // Alerts only for clients that ask for them (?alert=5), so existing clients get the same stream as before.
>     val alert = call.request.queryParameters["alert"]?.toIntOrNull()
>     val events = liveStage(race, stage, tick.milliseconds)
>     (if (alert == null) events else events.withBreakawayAlert(RaceTime(alert))).collect { event ->
>         // Compact JSON: one event, one data: line.
>         send(ServerSentEvent(data = Json.encodeToString(LiveEventDto(event.km, event.headline(race))), event = event.kind))
>     }
> }
> ```
>
> `5.seconds` is Peloton's own `Int.seconds` extension from `RaceTime.kt`, which makes a `RaceTime`, not the standard library's `Duration`.

```quiz
? Why does `var alerted = false` belong *inside* `flow { }` rather than just before it?
+ Code inside the builder runs again for each collector, so every collection starts with its own flag
- Variables outside a `flow { }` can't be changed from inside it
- It makes no difference: a flow is only ever collected once
> A cold flow replays its builder for every collector. A flag declared outside is created once and shared, so the second collection would never alert. (The Cat 2 KOM climb catches exactly that bug.)
```

## Step 5: Part 4 · The jury strikes

**Mission brief.** Jury decisions must be on the record. `RaceDesk.history` should list every correction applied so far, oldest first, each with the riders whose results changed (`Change(before, after)`). `GET /stages/{number}/corrections` answers with that stage's decisions as `JuryDecisionDto`s, describing each change in words: `"Andrés Quintanar: bonus 3 → 0, sprint 20 → 0"`. A field that didn't change isn't mentioned.

**Done looks like.** `✅ 90 tests passed`. Before any correction, `curl -s localhost:18086/stages/7/corrections` answers `[]`.

> [!HINT] Why not a second `MutableStateFlow` for the history?
> Two flows can't change in one atomic step: a request could read the new race with the old history, or the other way round. Things that must change together belong in one value. Make a `data class DeskState(val race: Race, val history: List<Correction> = emptyList())` and keep *that* in the `MutableStateFlow`.

> [!HINT] Measure the change against the race you replace
> Use `state.updateAndGet { current -> ... }`: compute the changes inside the lambda by zipping `current.race.results(stage)` with the new results, and return a new `DeskState` with the new race and `current.history + Correction(...)`. `updateAndGet` returns the new state, so `applyCorrection` can return its `.history.last()`, and the POST route can use those changes instead of computing its own. To describe a change, build a list of `"bonus ${before.bonus} → ${after.bonus}".takeIf { before.bonus != after.bonus }` and friends, then `listOfNotNull(...)` and `joinToString(", ")`.

> [!ANSWER]
> ```kotlin title="RaceDesk.kt"
> /** The race and every correction applied to it, kept together so they always change together. */
> data class DeskState(val race: Race, val history: List<Correction> = emptyList())
>
> class RaceDesk(initial: Race) {
>     private val state = MutableStateFlow(DeskState(initial))
>
>     /** The race as it stands right now. */
>     val race: Race
>         get() = state.value.race
>
>     /** Every correction applied so far, oldest first. */
>     val history: List<Correction>
>         get() = state.value.history
>
>     fun applyCorrection(stage: Int, results: List<StageResult>): Correction =
>         state.updateAndGet { current ->
>             val changes = current.race.results(stage).zip(results)
>                 .filter { (before, after) -> before != after }
>                 .map { (before, after) -> Change(before, after) }
>             DeskState(current.race.withResults(stage, results), current.history + Correction(stage, changes))
>         }.history.last()
> }
> ```
>
> ```kotlin title="Api.kt"
> // In the POST route's Checked.Valid branch:
> is Checked.Valid -> {
>     val correction = desk.applyCorrection(stage, checked.value)
>     call.respond(CorrectionDto(stage, checked.value.size, correction.changes.map { race.nameOf(it.after.bib) }))
> }
> ```
>
> ```kotlin title="Api.kt"
> get("/stages/{number}/corrections") {
>     val race = desk.race
>     val stage = call.stageParameter(race)
>     call.respond(desk.history.filter { it.stage == stage }.map { correction ->
>         JuryDecisionDto(stage, correction.changes.map { "${race.nameOf(it.after.bib)}: ${describe(it)}" })
>     })
> }
> ```
>
> ```kotlin title="Api.kt"
> /** What a jury correction changed for one rider, for example "bonus 3 → 0, sprint 20 → 0". */
> fun describe(change: Change): String {
>     val (before, after) = change
>     return listOfNotNull(
>         "result ${describe(before.outcome)} → ${describe(after.outcome)}".takeIf { describe(before.outcome) != describe(after.outcome) },
>         "bonus ${before.bonus} → ${after.bonus}".takeIf { before.bonus != after.bonus },
>         "sprint ${before.sprint} → ${after.sprint}".takeIf { before.sprint != after.sprint },
>         "kom ${before.kom} → ${after.kom}".takeIf { before.kom != after.kom },
>     ).joinToString(", ")
> }
> ```
>
> Computing the changes inside `updateAndGet` matters: if two corrections race, the losing one retries with the newer race, and its changes are measured against what it actually replaced. Stage 12's route computed them from the snapshot it read first, which could be out of date by the time it applied.

> [!KEY] State that changes together lives in one value
> `DeskState` puts the race and its history in one immutable object, and one `updateAndGet` replaces both. No reader can ever see a corrected race without the decision that corrected it.

## Step 6: The finale

All 90 green. Now watch the race be decided. Start the server:

```console
$ ./gradlew -q run --args="serve 18086"
```

In a second terminal, read the yellow jersey standings. Andrés Quintanar leads Mats Halvorsen by one second:

```console
$ curl -s localhost:18086/classifications/yellow
[
    {
        "place": 1,
        "bib": 31,
        "name": "Andrés Quintanar",
        "team": "Sealed Class Racing",
        "time": "24:48:21"
    },
    {
        "place": 2,
        "bib": 1,
        "name": "Mats Halvorsen",
        "team": "Coroutine Cycling",
        "time": "24:48:22",
        "gap": "+0:01"
    },
    ...
]
```

But the jury has been reviewing the stage 7 sprint. Its decision is in `data/inbox/stage-7-jury.csv`, and its first line says it all: `bib 31 relegated in the intermediate sprint for leaving his line: bonus seconds removed`. Post it:

```console
$ curl -s -X POST -H "Content-Type: text/csv" --data-binary @data/inbox/stage-7-jury.csv localhost:18086/stages/7/corrections
{
    "stage": 7,
    "results": 69,
    "changed": [
        "Andrés Quintanar"
    ]
}
$ curl -s localhost:18086/classifications/yellow
[
    {
        "place": 1,
        "bib": 1,
        "name": "Mats Halvorsen",
        "team": "Coroutine Cycling",
        "time": "24:48:22"
    },
    {
        "place": 2,
        "bib": 31,
        "name": "Andrés Quintanar",
        "team": "Sealed Class Racing",
        "time": "24:48:24",
        "gap": "+0:02"
    },
    ...
]
$ curl -s localhost:18086/stages/7/corrections
[
    {
        "stage": 7,
        "changes": [
            "Andrés Quintanar: bonus 3 → 0, sprint 20 → 0"
        ]
    }
]
```

Three bonus seconds, and the Grand Tour changes hands: Mats Halvorsen wins by two seconds, and `/jerseys` now dresses him in yellow. The decision is on the record, with exactly what changed and for whom. Stop the server.

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 90 tests passed`
- [ ] `./gradlew -q run --args="teams"` puts Sealed Class Racing first in 74:48:06
- [ ] `./gradlew -q run --args="live 6"` raises 🚨 at km 80.0
- [ ] After you post the stage 7 jury decision, `/classifications/yellow` puts Mats Halvorsen first

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · The team classification after any stage
> Let `/classifications/teams?after=1` answer the standings after stage 1 (no `after` means after the last stage). Done when Smart Cast CC leads in `0:30:32`, matching `teams 1` in the terminal, and a test for it passes (`✅ 91 tests passed`).
>
> > [!HINT] It's already a parameter
> > `teamClassification` takes `afterStage`. The route only has to read it from `call.request.queryParameters`.
>
> > [!HINT] A default
> > `call.request.queryParameters["after"]?.toIntOrNull() ?: race.stages.size`, with `val race = desk.race` read once at the top.
>
> > [!ANSWER]
> > ```kotlin title="Api.kt"
> > get("/classifications/teams") {
> >     val race = desk.race
> >     val after = call.request.queryParameters["after"]?.toIntOrNull() ?: race.stages.size
> >     call.respond(teamClassification(race, after).mapIndexed { index, standing ->
> >         TeamStandingDto(index + 1, standing.team, standing.time.toString(), if (index == 0) null else standing.gap.asGap())
> >     })
> > }
> > ```
> >
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `the team classification after stage 1`() = testApplication {
> >     application { peloton(RaceDesk(race)) }
> >     val client = createClient { install(ContentNegotiation) { json() } }
> >     val leader = client.get("/classifications/teams?after=1").body<List<TeamStandingDto>>().first()
> >     assertEquals(TeamStandingDto(1, "Smart Cast CC", "0:30:32"), leader)
> > }
> > ```
> >
> > ```console
> > $ curl -s "localhost:18087/classifications/teams?after=1"
> > [
> >     {
> >         "place": 1,
> >         "team": "Smart Cast CC",
> >         "time": "0:30:32"
> >     },
> >     ...
> > ```

> [!CHALLENGE] Cat 2 · Collect it twice
> The acceptance tests collect each alert flow once. Write a test that builds `liveStage(race, 6).withBreakawayAlert(RaceTime(5))` once, collects it twice, and expects one alert each time. Then move `var alerted = false` *outside* the `flow { }` builder and watch your test catch the bug that all ten acceptance tests miss. Done when the test passes with the flag back inside (`✅ 91 tests passed`).
>
> > [!HINT] A virtual-time test
> > `runTest { }` from kotlinx-coroutines-test skips the `delay`s, as on Day 4. Call `toList()` on the same flow twice.
>
> > [!HINT] Counting alerts
> > `events.toList().count { it is RaceEvent.BreakawayAlert }` should be `1`, both times.
>
> > [!ANSWER]
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `an alert flow can be collected twice`() = runTest {
> >     val events = liveStage(race, 6).withBreakawayAlert(RaceTime(5))
> >     assertEquals(1, events.toList().count { it is RaceEvent.BreakawayAlert })
> >     assertEquals(1, events.toList().count { it is RaceEvent.BreakawayAlert })
> > }
> > ```
> >
> > With the flag outside the builder (`var alerted = false` followed by `return flow { ... }`), every acceptance test still passes, but this one doesn't:
> >
> > ```text
> > KomTest > an alert flow can be collected twice() FAILED
> >     org.opentest4j.AssertionFailedError: expected: <1> but was: <0>
> > ```
> >
> > The second collection reused the flag the first one had already set. Put it back inside `flow { }` and the test passes.

> [!CHALLENGE] HC · Who's in yellow, live
> Add an SSE route `/live/jerseys` that sends the yellow jersey holder's name as an `event: yellow` straight away, and again every time a correction changes who's in yellow. Done when a `curl -sN` left open prints Andrés Quintanar, then Mats Halvorsen the moment you post the stage 7 decision from another terminal, and a test proves it (`✅ 91 tests passed`).
>
> > [!HINT] The desk is already a stream
> > `RaceDesk` keeps its state in a `MutableStateFlow`, and a `StateFlow` is a `Flow` that emits the current value and then every new one. Expose `val races: Flow<Race> = state.map { it.race }`.
>
> > [!HINT] Only when the jersey moves
> > In the route: `desk.races.map { jerseys(it).getValue(Jersey.YELLOW).name }.distinctUntilChanged().collect { send(ServerSentEvent(data = it, event = "yellow")) }`. `/live/jerseys` and `/live/{number}` can live side by side: the exact segment wins. In the test, collect `incoming.take(2)` and post the correction after the first event.
>
> > [!ANSWER]
> > ```kotlin title="RaceDesk.kt"
> > /** The race now, then again after every correction. */
> > val races: Flow<Race> = state.map { it.race }
> > ```
> >
> > ```kotlin title="Api.kt"
> > sse("/live/jerseys") {
> >     desk.races.map { jerseys(it).getValue(Jersey.YELLOW).name }.distinctUntilChanged().collect { name ->
> >         send(ServerSentEvent(data = name, event = "yellow"))
> >     }
> > }
> > ```
> >
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `the yellow jersey stream follows the jury`() = testApplication {
> >     application { peloton(RaceDesk(race)) }
> >     val client = createClient { install(SSE) }
> >     val names = mutableListOf<String>()
> >     client.sse("/live/jerseys") {
> >         incoming.take(2).collect { event ->
> >             names += event.data.orEmpty()
> >             if (names.size == 1) client.post("/stages/7/corrections") { setBody(File("data/inbox/stage-7-jury.csv").readText()) }
> >         }
> >     }
> >     assertEquals(listOf("Andrés Quintanar", "Mats Halvorsen"), names)
> > }
> > ```
> >
> > With `curl -sN localhost:18087/live/jerseys` open and the stage 7 decision posted from another terminal:
> >
> > ```console
> > $ curl -sN localhost:18087/live/jerseys
> > event: yellow
> > data: Andrés Quintanar
> >
> > event: yellow
> > data: Mats Halvorsen
> >
> > ```
> >
> > This stream never ends by itself, because a `StateFlow` never completes. That's the payoff of keeping the desk in a `MutableStateFlow` rather than an `AtomicReference`: the same state you update atomically is also a stream anyone can watch. With all three climbs, the line reads `✅ 93 tests passed`.

> [!TAKEAWAYS]
> - **Failing acceptance tests are a precise specification**: a test's name says what to build, its assertions say what done looks like, and `./gradlew -q test --tests QueenStageTest` shows how far you are.
> - **`TODO("…")` throws `NotImplementedError` and has the type `Nothing`**, so an unfinished function still compiles and fails loudly, with your message, when it runs.
> - **Adding a case to a sealed interface makes every `when` without `else` a compile error until it handles the new case**, so `BreakawayAlert` can't be forgotten in the scoreboard, the headline, the stream or the terminal.
> - **A custom Flow operator is an extension function that returns `flow { collect { … emit(…) } }`**, and any state it needs belongs inside the builder, so each collection starts fresh.
> - **State that must change together belongs in one immutable value**: `DeskState` holds the race and its correction history, and one `updateAndGet` replaces both atomically.

```quiz
? The Part 2 test fails with `Unexpected JSON token ... JSON input: {"error": "No jersey called teams"}`. What does that tell you?
- The serializer for `TeamStandingDto` is missing
+ The request reached `/classifications/{jersey}`, so there's no route for `/classifications/teams` yet
- The team classification returned an empty list
> The body is an `ErrorDto` from the jersey route's `NotFoundException`. The test expected a JSON array, and got an object instead.

? `teamClassification` keeps only teams whose list of stage times has `afterStage` entries. Why?
- To drop teams whose riders have a blank nation
- Because `groupBy` creates duplicate entries otherwise
+ A team needs three finishers on every stage; a team missing from one stage's `teamTimes` would otherwise look faster than it is
> `teamTimes` leaves out a team with fewer than three finishers on that stage. Summing only the stages a team did complete would give it an unfairly low total.

? Why does `applyCorrection` compute the changes inside `updateAndGet` instead of before calling it?
+ If another correction lands first, `updateAndGet` retries with the newer race, so the changes are measured against what was really replaced
- `updateAndGet` is faster than `update`
- Code outside the lambda can't read the current state
> The lambda may run more than once, each time with the latest `current`. Changes computed from an earlier snapshot could describe a race that no longer exists.

? Which design keeps a reader from ever seeing a corrected race without the jury decision that corrected it?
- A `MutableStateFlow<Race>` and a separate `MutableStateFlow<List<Correction>>`, updated one after the other
- A `synchronized` block around reads of the history only
+ One `MutableStateFlow<DeskState>` holding both, replaced by a single `updateAndGet`
> Two separate flows change at two different moments, and a reader can fall in between. One immutable value swapped atomically has no in-between.
```
