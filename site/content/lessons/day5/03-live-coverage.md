---
title: "Stage 12 · Live Coverage: Corrections and a Live Stream"
short: Live Coverage
number: "5.3"
day: 5
kind: lab
minutes: 75
summary: Let the jury correct results while the server runs, with a 422 that lists every problem in a bad file, keep the race in a MutableStateFlow that changes in one atomic step, and stream a stage live to any client with Server-Sent Events.
objectives:
  - Keep changing state in a `RaceDesk` and swap in a new `Race` with one atomic `MutableStateFlow.update`
  - Accept a jury correction with `POST`, answering 422 with every problem when the file is wrong
  - Stream a stage's events to clients with Server-Sent Events, at a speed set by `?tick=`
  - Test a POST and a live stream with `testApplication`
start: checkpoints/11-finish-line
solution: checkpoints/12-live-coverage
---

Peloton's API can read the race, but a race doesn't sit still. The jury relegates a sprinter, and the standings must change while people are reading them. Fans want to follow a stage as it happens, not refresh a page. By the end of this stage, `POST /stages/3/corrections` changes the results on a running server (or answers 422 with a list of everything wrong in the file), and `curl -sN localhost:18083/live/4` prints stage 4 event by event. You'll reuse two things you already have: `checkResults` from Day 3 and the `liveStage` Flow from Day 4.

## Step 1: One desk, many readers

So far `peloton(race)` captures one `Race` for the server's whole life. Corrections need a race that can change, while hundreds of requests read it at the same moment.

The plan has two parts. `Race` stays immutable, so a correction builds a *new* race instead of editing the old one. Then one small class, `RaceDesk`, holds "the race right now" and swaps in the new one. Add the copy method to `Race`:

```kotlin title="Race.kt"
/** A copy of this race with [stage]'s results replaced. The original doesn't change. */
fun withResults(stage: Int, newResults: List<StageResult>): Race = Race(stages, riders, results + (stage to newResults))
```

`results + (stage to newResults)` builds a new map with that one entry replaced; the old map is untouched. Now create the desk:

```kotlin title="RaceDesk.kt"
package dev.peloton

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The race as it stands right now. Many requests read it at once, and a jury correction can change it at any
 * moment. [Race] never changes, so a correction builds a new one and swaps it in with one atomic [update].
 */
class RaceDesk(initial: Race) {
    private val state = MutableStateFlow(initial)

    /** The race as it stands right now. */
    val race: Race
        get() = state.value

    fun applyCorrection(stage: Int, results: List<StageResult>) {
        state.update { current -> current.withResults(stage, results) }
    }
}
```

`update` works like the results board at the finish. The official notes what the board says, prepares the new version, and swaps it in only if the board still says the same thing. If another official changed it in the meantime, they start again from the new board. That's a compare-and-set loop, and it's why `update` takes a function: it may run more than once. The tempting `state.value = state.value.withResults(...)` has no such check, so two corrections at the same moment can both start from the same old race, and the second one silently erases the first.

> [!KEY] Immutable state plus one atomic swap needs no locks
> Readers grab `desk.race` and get a complete, consistent race that never changes under them. Writers build a new race and swap it in with `update`, which retries if someone else got there first.

Now give the API the desk instead of a race. Every handler reads `desk.race` once, at the start, so the whole request works on one snapshot even if a correction lands halfway through:

```kotlin title="Api.kt"
/** Peloton's HTTP API. Every request reads the race as it stands at that moment from [desk]. */
fun Application.peloton(desk: RaceDesk) {
    // ... install(...) blocks stay as they are
    routing {
        get("/") {
            val race = desk.race
            call.respondText("🚴 Peloton API · ${race.stages.size} stages · ${race.riders.size} riders")
        }
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = desk.race.rider(bib) ?: throw NotFoundException("No rider with bib $bib")
            call.respond(rider.toDto())
        }
        // ... and the same in the other three routes: read desk.race once
    }
}
```

In `Main.kt`, `serve` now builds the desk: `{ peloton(RaceDesk(race)) }`. Run the tests:

```console
$ ./gradlew -q test
e: file:///…/src/test/kotlin/dev/peloton/ApiTest.kt:21:23 None of the following candidates is applicable:

fun peloton(test: suspend ApplicationTestBuilder.(HttpClient) -> Unit): Unit:
  Argument type mismatch: actual type is 'Race', but 'suspend ApplicationTestBuilder.(HttpClient) -> Unit' was expected.

fun Application.peloton(desk: RaceDesk): Unit:
  Argument type mismatch: actual type is 'Race', but 'RaceDesk' was expected.
```

The compiler found the one caller you forgot: the test helper still hands over a `Race`. (It also lists the test file's own `peloton` helper as a candidate, because it has the same name.) Fix line 21 of `ApiTest.kt` to `application { peloton(RaceDesk(race)) }`, or copy the solution's version:

```console
$ cp ../12-live-coverage/src/test/kotlin/dev/peloton/ApiTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 76 tests passed
```

```quiz
? A correction for stage 3 and one for stage 5 arrive at the same moment, and `applyCorrection` uses `state.value = state.value.withResults(stage, results)`. What can go wrong?
- Nothing: the two corrections touch different stages
+ Both read the same old race, and whichever writes second throws away the other's correction
- The JVM throws a `ConcurrentModificationException`
> Each builds its new race from the value it read. If both read before either writes, the second write replaces a race that still has the old results for the other stage. `update` re-reads and retries when the value changed under it.
```

## Step 2: Accept jury corrections

A jury correction is a results file, posted as the request body: `POST /stages/3/corrections`. On Day 3 you wrote `checkResults`, which returns `Checked.Valid` with the results or `Checked.Invalid` with *every* problem in the file. The API just has to translate those two cases into HTTP.

First, both stage routes now need the same check on `{number}`, so pull it into a helper next to `intParameter`, and use it in `/stages/{number}/results`:

```kotlin title="Api.kt"
/** The {number} path parameter, checked against the race's stages: 400 if it isn't a number, 404 if there's no such stage. */
fun ApplicationCall.stageParameter(race: Race): Int {
    val number = intParameter("number")
    if (race.stages.none { it.number == number }) throw NotFoundException("No stage $number")
    return number
}
```

```kotlin title="Api.kt"
get("/stages/{number}/results") {
    val race = desk.race
    call.respond(stageResults(race, call.stageParameter(race)))
}
```

Then two DTOs, one for a problem and one for a correction that went through:

```kotlin title="Api.kt"
@Serializable
data class ProblemDto(val line: Int, val problem: String)

@Serializable
data class CorrectionDto(val stage: Int, val results: Int, val changed: List<String>)
```

Now write the route. Read the body with `call.receiveText()`, check its lines against the race, and answer **422 Unprocessable Entity** with the problems, or apply the correction and say which riders' results changed:

```kotlin title="Api.kt"
post("/stages/{number}/corrections") {
    val race = desk.race
    val stage = call.stageParameter(race)
    when (val checked = checkResults(call.receiveText().lines(), race)) {
        is Checked.Invalid -> TODO("422 with a ProblemDto per problem")
        is Checked.Valid -> TODO("apply it, then answer with a CorrectionDto")
    }
}
```

> [!HINT] How do I find the riders whose results changed?
> Results are in finishing order, so `race.results(stage).zip(checked.value)` pairs each old line with its new one. Keep the pairs where `before != after` (data classes compare every field) and map them to `race.nameOf(after.bib)`. For the 422, `call.respond(HttpStatusCode.UnprocessableEntity, ...)` takes a status first.

> [!ANSWER]
> ```kotlin title="Api.kt"
> post("/stages/{number}/corrections") {
>     val race = desk.race
>     val stage = call.stageParameter(race)
>     when (val checked = checkResults(call.receiveText().lines(), race)) {
>         is Checked.Invalid -> call.respond(
>             HttpStatusCode.UnprocessableEntity,
>             checked.problems.map { ProblemDto(it.line, it.message) },
>         )
>         is Checked.Valid -> {
>             val changed = race.results(stage).zip(checked.value)
>                 .filter { (before, after) -> before != after }
>                 .map { (_, after) -> race.nameOf(after.bib) }
>             desk.applyCorrection(stage, checked.value)
>             call.respond(CorrectionDto(stage, checked.value.size, changed))
>         }
>     }
> }
> ```
>
> The `when` over the sealed `Checked` needs no `else`, and inside each branch `checked` is smart-cast, so `checked.problems` and `checked.value` just work.

Start the server and post the stage 5 jury file, which was typed in a hurry at the finish line. `--data-binary @file` sends the file exactly as it is:

```console
$ ./gradlew -q run --args="serve 18083"
```

```console
$ curl -si -X POST --data-binary @data/inbox/stage-5-jury.csv -H "Content-Type: text/csv" localhost:18083/stages/5/corrections
HTTP/1.1 422 Unprocessable Entity
Content-Length: 528
Content-Type: application/json

[
    {
        "line": 5,
        "problem": "bib 999 is not on the start list"
    },
    {
        "line": 6,
        "problem": "'4:2x:05' is not a time (h:mm:ss)"
    },
    {
        "line": 7,
        "problem": "bib 13 already appears on line 3"
    },
    {
        "line": 8,
        "problem": "bonus can't be negative (-4)"
    },
    {
        "line": 9,
        "problem": "unknown status 'DSQ' (expected DNF, DNS or OTL)"
    },
    {
        "line": 10,
        "problem": "expected 6 fields but found 2"
    }
]
```

Six problems in one answer, each with its line number. A client can fix the whole file in one go instead of discovering mistakes one request at a time. Nothing was applied.

> [!KEY] A 422 that lists every problem is errors-as-values on the wire
> `Checked.Invalid` already holds every problem, so the API sends them all. 400 says "I couldn't read your request"; 422 says "I read it, and here's what's wrong with its content".

Now a correction that's right. The stage 3 jury relegated Emil Sandvik (bib 45) in the intermediate sprint: his bonus seconds and sprint points are gone. Watch the green jersey standings before and after:

```console
$ curl -s localhost:18083/classifications/green | grep -B2 -A2 "Emil Sandvik"
        "place": 27,
        "bib": 45,
        "name": "Emil Sandvik",
        "team": "Smart Cast CC",
        "points": 28
$ curl -s -X POST -H "Content-Type: text/csv" --data-binary @data/inbox/stage-3-jury.csv localhost:18083/stages/3/corrections
{
    "stage": 3,
    "results": 72,
    "changed": [
        "Emil Sandvik"
    ]
}
$ curl -s localhost:18083/classifications/green | grep -B2 -A2 "Emil Sandvik"
        "place": 56,
        "bib": 45,
        "name": "Emil Sandvik",
        "team": "Smart Cast CC",
        "points": 8
```

The next request after the correction saw the new race, with no restart. Post the same file again and the answer is `"changed": []`: nothing differs from the race as it now stands. The desk lives in memory, so restarting the server reloads the original files.

```quiz
? The stage 5 file has six problems. Why does the API answer with all six instead of stopping at the first?
- Ktor's `receiveText()` checks every line
- 422 responses must always contain a list
+ `checkResults` collects every problem into `Checked.Invalid`, and the route sends that whole list
> The validation from Day 3 doesn't throw at the first bad line: it keeps going and returns every problem as a value. The route maps each `Problem` to a `ProblemDto`.
```

## Step 3: The live stream

On Day 4, `liveStage(race, 4)` became a cold Flow: each collector gets its own replay of the stage, one event every `tick`. **Server-Sent Events** (SSE) is the simplest way to push such a stream over HTTP: the client makes one ordinary `GET`, and the server keeps the response open and writes events into it as they happen. It's like a race radio: one channel, from the race to you.

Add the SSE plugin to the catalog and the build:

```toml title="gradle/libs.versions.toml"
ktor-server-sse = { module = "io.ktor:ktor-server-sse", version.ref = "ktor" }
```

```kts title="build.gradle.kts"
implementation(libs.ktor.server.sse)
```

Each event needs a line of text and a short name for its kind. Both belong next to `RaceEvent`, in `LiveRace.kt`, so the terminal and the API describe events the same way:

```kotlin title="LiveRace.kt"
/** One line of commentary for an event. */
fun RaceEvent.headline(race: Race): String = when (this) {
    is RaceEvent.GapCheck -> "gap ${gap.asGap()}"
    is RaceEvent.SprintWon -> "sprint won by ${race.nameOf(bib)}"
    is RaceEvent.SummitReached -> "$climb: ${race.nameOf(bib)} first over the top"
    is RaceEvent.StageWon -> "${race.nameOf(bib)} wins the stage in $time"
}

/** A short name for the kind of event, used as the event type in the live stream. */
val RaceEvent.kind: String
    get() = when (this) {
        is RaceEvent.GapCheck -> "gap"
        is RaceEvent.SprintWon -> "sprint"
        is RaceEvent.SummitReached -> "summit"
        is RaceEvent.StageWon -> "finish"
    }
```

In `printLive` (`Main.kt`), keep only the icon in the `when` and print `"$icon ${event.headline(race)}"`: `./gradlew -q run --args="live 4"` prints exactly what it did before. Then add a DTO, install the plugin, and add the route:

```kotlin title="Api.kt"
@Serializable
data class LiveEventDto(val km: Double, val headline: String)
```

```kotlin title="Api.kt"
install(SSE)
```

```kotlin title="Api.kt"
sse("/live/{number}") {
    val race = desk.race
    val stage = call.stageParameter(race)
    val tick = call.request.queryParameters["tick"]?.toLongOrNull() ?: 150
    liveStage(race, stage, tick.milliseconds).collect { event ->
        // Compact JSON: one event, one data: line.
        send(ServerSentEvent(data = Json.encodeToString(LiveEventDto(event.km, event.headline(race))), event = event.kind))
    }
}
```

That's the whole bridge from Flow to HTTP: `collect` the flow, `send` each event. The handler is a suspend function, so `delay` inside `liveStage` suspends without holding a thread. `?tick=` sets the speed, which is how the tests will replay a stage in a millisecond per event. `Json.encodeToString` here uses the default, compact `Json`, because one event should be one `data:` line.

Restart the server and listen. `-N` tells curl to print each event as it arrives instead of buffering (`-s` hides its progress meter):

```console
$ curl -sN localhost:18083/live/4
event: gap
data: {"km":20.0,"headline":"gap +0:01"}

event: gap
data: {"km":40.0,"headline":"gap +0:02"}

event: gap
data: {"km":60.0,"headline":"gap +0:03"}

event: sprint
data: {"km":61.0,"headline":"sprint won by Felix Brandauer"}

event: gap
data: {"km":80.0,"headline":"gap +0:04"}

event: summit
data: {"km":97.5,"headline":"Col des Lambdas: Iñigo Sarasola first over the top"}

event: gap
data: {"km":100.0,"headline":"gap +0:05"}

event: gap
data: {"km":120.0,"headline":"gap +0:06"}

event: gap
data: {"km":140.0,"headline":"gap +0:07"}

event: summit
data: {"km":151.2,"headline":"Mount Bytecode: Iñigo Sarasola first over the top"}

event: finish
data: {"km":151.2,"headline":"Iñigo Sarasola wins the stage in 4:11:47"}

```

The events arrive one by one, and the stream ends after the finish. Eleven events at 150 ms each: three runs took 1.72 to 1.75 seconds from start to end. Each event is an `event:` line with its kind, a `data:` line with the JSON, and a blank line. `curl -si` shows the response is `Content-Type: text/event-stream`, which is also what a browser's `EventSource` reads.

> [!KEY] A Flow becomes a live HTTP stream with one `collect`
> Inside `sse { }`, collect any Flow and `send` each item as a `ServerSentEvent`. Cold flows replay per client, `delay` suspends instead of blocking, and when a client hangs up, the next `send` fails and the collection stops.

```quiz
? Two fans open `/live/4` a few seconds apart. What does the second fan see?
- Only the events that haven't happened yet, like live TV
+ The whole stage from km 20, because `liveStage` is cold and each collector gets its own replay
- Nothing until the first fan's stream ends
> Each SSE request runs the handler, which collects `liveStage` afresh. A cold flow starts from the beginning for every collector. (Day 4's `scoreboard` shows the hot alternative: one shared stage that every reader joins.)
```

## Step 4: Test the POST and the stream

Bring in the solution's tests for this stage:

```console
$ cp ../12-live-coverage/src/test/kotlin/dev/peloton/LiveCoverageTest.kt src/test/kotlin/dev/peloton/
```

Two of them are worth reading. The stream test installs the client side of SSE, replays stage 4 at one millisecond per event, and checks the last event:

```kotlin title="LiveCoverageTest.kt"
val client = createClient { install(SSE) }
client.sse("/live/4?tick=1") {
    val events = incoming.toList()
    assertEquals(11, events.size)
    assertEquals("finish", events.last().event)
```

`incoming` is a Flow of events, so `toList()` collects until the server ends the stream. The correction test keeps its own `desk` so it can check the new race directly, and the old `race` too:

```kotlin title="LiveCoverageTest.kt"
assertEquals(CorrectionDto(stage = 3, results = 72, changed = listOf("Emil Sandvik")), response.body())
assertEquals(0, desk.race.results(3).single { it.bib == 45 }.bonus)
assertEquals(3, race.results(3).single { it.bib == 45 }.bonus)
```

The last line is the immutability promise as a test: the original `Race` still says 3 bonus seconds. Run everything:

```console
$ ./gradlew -q test
✅ 80 tests passed
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 80 tests passed`
- [ ] Posting `data/inbox/stage-5-jury.csv` answers `422 Unprocessable Entity` with six problems
- [ ] Posting `data/inbox/stage-3-jury.csv` answers `"changed": ["Emil Sandvik"]`, and his green jersey points drop from 28 to 8
- [ ] `curl -sN localhost:18083/live/4` prints eleven events, ending with `finish`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · The same correction twice
> Write a test that posts the stage 3 jury file twice to the same server and checks that the second answer's `changed` is empty. Done when it passes and the line reads `✅ 81 tests passed`.
>
> > [!HINT] One server, two posts
> > Inside one `testApplication`, call `client.post(...)` twice with the same body. Only the second response matters.
>
> > [!HINT] Reading the body
> > `val second: CorrectionDto = client.post("/stages/3/corrections") { setBody(jury) }.body()`, then `assertEquals(emptyList(), second.changed)`.
>
> > [!ANSWER]
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `the same correction twice changes nothing the second time`() = testApplication {
> >     application { peloton(RaceDesk(race)) }
> >     val client = createClient { install(ContentNegotiation) { json() } }
> >     val jury = File("data/inbox/stage-3-jury.csv").readText()
> >     client.post("/stages/3/corrections") { setBody(jury) }
> >     val second: CorrectionDto = client.post("/stages/3/corrections") { setBody(jury) }.body()
> >     assertEquals(emptyList(), second.changed)
> > }
> > ```
> >
> > It passes: `✅ 81 tests passed`. Applying a correction twice lands in the same place, which is exactly what you want when a nervous client retries a POST.

> [!CHALLENGE] Cat 2 · Only the summits
> Let clients choose which kinds of event they get: `/live/4?only=summit,finish` should send just the two summits and the finish. Done when that `curl -sN` prints three events and a test for it passes (one more test on the line).
>
> > [!HINT] It's a Flow
> > Everything you learned on Day 4 works inside the handler. Which operator drops the items you don't want?
>
> > [!HINT] Almost there
> > `val only = call.request.queryParameters["only"]?.split(",")`, then `.filter { only == null || it.kind in only }` between `liveStage(...)` and `.collect`.
>
> > [!ANSWER]
> > ```kotlin title="Api.kt"
> > val only = call.request.queryParameters["only"]?.split(",")
> > liveStage(race, stage, tick.milliseconds)
> >     .filter { only == null || it.kind in only }
> >     .collect { event ->
> >         send(ServerSentEvent(data = Json.encodeToString(LiveEventDto(event.km, event.headline(race))), event = event.kind))
> >     }
> > ```
> >
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `only the summits`() = testApplication {
> >     application { peloton(RaceDesk(race)) }
> >     val client = createClient { install(SSE) }
> >     client.sse("/live/4?tick=1&only=summit,finish") {
> >         assertEquals(listOf("summit", "summit", "finish"), incoming.toList().map { it.event })
> >     }
> > }
> > ```
> >
> > ```console
> > $ curl -sN "localhost:18083/live/4?only=summit,finish"
> > event: summit
> > data: {"km":97.5,"headline":"Col des Lambdas: Iñigo Sarasola first over the top"}
> >
> > event: summit
> > data: {"km":151.2,"headline":"Mount Bytecode: Iñigo Sarasola first over the top"}
> >
> > event: finish
> > data: {"km":151.2,"headline":"Iñigo Sarasola wins the stage in 4:11:47"}
> > ```

> [!CHALLENGE] Cat 1 · A 404 before the stream starts
> Try `curl -si localhost:18083/live/9`. There's no stage 9, yet the answer is `HTTP/1.1 200 OK` with `Content-Type: text/event-stream` and an empty stream. A test that expects 404 fails with `expected: <404 Not Found> but was: <200 OK>`. Make `/live/9` answer 404 with `{"error": "No stage 9"}`. Done when such a test passes.
>
> > [!HINT] Why 200?
> > An `sse` route sends its status and headers *before* your handler runs: that's what opens the stream. By the time `stageParameter` throws, the 200 is already on its way, and StatusPages can't take it back. The check has to happen earlier.
>
> > [!HINT] Run code before the handler
> > Wrap the route in `route("/live/{number}") { ... sse { ... } }` and install a route-scoped plugin there, made with `createRouteScopedPlugin`, whose `onCall { call -> }` calls `call.stageParameter(desk.race)`. An exception thrown there still reaches StatusPages.
>
> > [!ANSWER]
> > ```kotlin title="Api.kt"
> > // In peloton(desk), before routing { }:
> > // Checks the stage before a live stream starts, while a 404 can still be sent.
> > val checkStage = createRouteScopedPlugin("CheckStage") {
> >     onCall { call -> call.stageParameter(desk.race) }
> > }
> >
> > // Inside routing { }, in place of sse("/live/{number}") { ... }:
> > route("/live/{number}") {
> >     install(checkStage)
> >     sse {
> >         // ... the same body as before
> >     }
> > }
> > ```
> >
> > ```console
> > $ curl -si localhost:18083/live/9
> > HTTP/1.1 404 Not Found
> > Content-Length: 29
> > Content-Type: application/json
> >
> > {
> >     "error": "No stage 9"
> > }
> > ```
> >
> > `/live/abc` now answers `400 Bad Request` too. With all three climbs and their tests, the line reads `✅ 83 tests passed`.

> [!TAKEAWAYS]
> - **Keep shared state immutable and swap it atomically**: `RaceDesk` holds a `Race` in a `MutableStateFlow`, and a correction builds a new `Race` and swaps it in with `update`, so readers never see half a change.
> - **`MutableStateFlow.update` is a compare-and-set loop**: it retries the function if the value changed meanwhile, which `state.value = f(state.value)` doesn't, so two writers can't erase each other's work.
> - **Read the shared state once per request**: `val race = desk.race` at the top of a handler gives the whole request one consistent snapshot.
> - **Validation that collects every problem becomes a 422 with a list**: `Checked.Invalid` maps straight to `422 Unprocessable Entity` and one `ProblemDto` per line that's wrong.
> - **Server-Sent Events turn a Flow into a live HTTP stream**: inside `sse { }`, collect the flow and `send` each item as a `ServerSentEvent` with an `event:` type and a `data:` payload.

```quiz
? Why does `RaceDesk` build a new `Race` with `withResults` instead of changing the old one's results map?
- `MutableStateFlow` can only hold data classes
+ Requests in progress keep reading the old race safely, and the swap to the new one is a single atomic step
- Ktor would otherwise cache the old JSON
> An immutable `Race` can be shared by any number of readers without locks. The only thing that changes is which race the desk points at, and `update` changes that atomically.

? A jury file has a bib that isn't on the start list and a negative bonus. Which status does `POST /stages/5/corrections` answer with?
- `400 Bad Request`
+ `422 Unprocessable Entity`, with both problems in the body
- `404 Not Found`, because the bib doesn't exist
> The request itself is fine (a valid stage, a readable body); its content is wrong. That's what 422 means, and the body lists every problem `checkResults` found.

? What does `?tick=1` change in `/live/4?tick=1`?
- It sends only the first event
- It skips the `delay` entirely
+ It replays the stage with 1 ms between events instead of 150 ms
> The route reads `tick` from the query string and passes `tick.milliseconds` to `liveStage`, which `delay`s that long before each event. The tests use it to replay a whole stage in a few milliseconds.

? `curl -si localhost:18083/live/9` answers `200 OK` with an empty stream, even though `stageParameter` throws `NotFoundException`. Why?
+ An `sse` route sends its status and headers before the handler runs, so it's too late to answer 404
- StatusPages doesn't handle exceptions in GET routes
- `NotFoundException` is ignored when the content type is `text/event-stream`
> Opening the stream means committing to 200 first. To answer 404, check the stage before the stream starts, as the Cat 1 KOM climb does with a route-scoped plugin.
```
