---
day: 5
title: "Final Stage: Kotlin on the Server"
summary: Day 5 of the Kotlin Grand Tour. Peloton becomes a Ktor web service with JSON, clean errors, jury corrections and a live stream, then the Queen Stage capstone ties the week together.
---
<!-- .cover -->
# Kotlin <em>Grand Tour</em>

Day 5 · Final Stage: Kotlin on the server

Ktor 3.6.2 · Kotlin 2.5.0 · JDK 25

???
Last day. Ask the room: who has written a REST service in Java? Who has used Spring? Today everything from the week goes behind an HTTP API, and by the end of the afternoon a jury decision hands over the yellow jersey.

---
<!-- .chalk -->
## Today's route

- **5.1** Kotlin on the Server: engine, plugins, routes, JSON
- **5.2** Stage 11 · Finish Line: Peloton goes online
- **5.3** Stage 12 · Live Coverage: corrections and a live stream
- **5.4** The Queen Stage: four missions, ninety tests
- **5.5** Podium: the week in review

???
Two guided labs, then the capstone, where the tests are written and students write the code. Budget the afternoon for the Queen Stage.

---
<!-- .section -->
5.1 · Road book

## Kotlin on the Server

Ktor in one picture, JSON with DTOs, errors, tests and live streams.

---
## An engine, plugins and routes

```kotlin
embeddedServer(Netty, port = stage ?: 8080) { peloton(race) }.start(wait = true)

fun Application.peloton(race: Race) {
    install(ContentNegotiation) { json(Json { ... }) }
    routing {
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = race.rider(bib) ?: throw NotFoundException("...")
            call.respond(rider.toDto())
        }
    }
}
```

???
The post room analogy: the engine is the door, plugins stamp every letter in and out, routing sorts by address. Point out that every handler is a suspend function, and that routing is a DSL of lambdas with receivers, like Day 3's route book.

---
<!-- .big -->
If a plugin isn't installed, it *isn't there*.

???
No classpath scanning, no annotations deciding what runs. You can read the whole service top to bottom in one function. That's why we teach the ideas on Ktor.

---
## The API speaks DTOs

```kotlin
@Serializable
data class RiderDto(val bib: Int, val name: String, val team: String,
                    val nation: String? = null, val born: Int)
```

- The JSON stays stable while the domain model changes
- Values go out in the shape clients want: `"4:11:47"`, not seconds
- Only what you list is sent: nothing leaks by accident

???
A DTO is the press release, not the team's internal notes. The compiler plugin writes the serializer at compile time: no reflection.

---
## Why every nullable field has `= null`

- `explicitNulls = false`: Tom Ashdown's JSON has no `nation` field at all
- A client decoding with plain `json()` needs the default to fill it in
- Without `= null`, a test on a scratch copy failed with:

> `Field 'nation' is required for type with serial name 'dev.peloton.RiderDto', but it was missing`

???
This is the one that bites people in real projects: the server is fine, a client breaks. The test client in ApiTest caught it.

---
## Forget the plugin, find out at run time

> `Serializer for class 'RiderDto' is not found.` `Please ensure that class is marked as '@Serializable' and that the serialization compiler plugin is applied.`

- `@Serializable` comes from the library, so the code still compiles
- The serializer comes from the compiler plugin, so the request answers 500
- Respond with the domain `Rider` and you get the same error, for `'Rider'`

???
Ask: why does it compile at all? Because the annotation is just an annotation. The plugin is what turns it into code.

---
## Errors: StatusPages

```kotlin
install(StatusPages) {
    exception<NotFoundException> { call, cause ->
        call.respond(HttpStatusCode.NotFound, ErrorDto(cause.message ?: "Not found"))
    }
}
```

`GET /riders/999` → `404` with `{"error": "No rider with bib 999"}`

Routes throw. One block decides the status and body.

???
The race jury: riders don't argue penalties at the roadside. Without StatusPages, Ktor still answers 404 for NotFoundException, but with a plain-text body. Expected failures (a bad jury file) are values instead, and become a 422 with every problem.

---
## Tests: the whole server, no network

```kotlin
testApplication {
    application { peloton(race) }
    test(createClient { install(ContentNegotiation) { json() } })
}

val response = client.get("/riders/999")
assertEquals(HttpStatusCode.NotFound, response.status)
assertEquals(ErrorDto("No rider with bib 999"), response.body())
```

- Routing, plugins and serialization run for real: no port, no Netty

???
The turbo trainer: real bike, real legs, no road. The same peloton() function the server installs.

---
## Live: Server-Sent Events

```kotlin
sse("/live/{number}") {
    val race = desk.race
    val stage = call.stageParameter(race)
    liveStage(race, stage, tick.milliseconds).collect { event ->
        send(ServerSentEvent(data = ..., event = event.kind))
    }
}
```

- One ordinary `GET`, kept open: `Content-Type: text/event-stream`
- Each event: an `event:` line, a `data:` line, a blank line

???
Race radio: one channel, race to listener. Day 4's cold Flow, served with one collect. Each client gets its own replay, and delay suspends instead of holding a thread.

---
## What about Spring Boot?

- Spring supports Kotlin officially: Spring Boot 4 uses **Kotlin 2.2** as its baseline
- Controllers can be suspend functions; `kotlin("plugin.spring")` opens classes for proxies
- Spring brings the ecosystem; Ktor is smaller and more explicit
- Everything from this week carries over to either

???
Be fair: if your team runs Spring, keep it. IntelliJ IDEA's free tier has a Spring Boot wizard. We use Ktor because you can see every moving part.

---
<!-- .quiz -->
## You keep `@Serializable` but delete the serialization plugin. What happens?

- The build fails: unknown annotation
- Ktor falls back to reflection, same JSON
- It compiles, and `/riders/41` answers 500 {correct}

The serializer is written by the compiler plugin. Without it, Ktor can't find one at run time.

---
<!-- .section -->
5.2 · Stage

## Finish Line

Peloton goes online: riders, results, classifications and jerseys as JSON.

---
<!-- .lab -->
## Stage 11 · Finish Line

`checkpoints/10-live-race` → `checkpoints/11-finish-line`

- Add Ktor, kotlinx.serialization and Logback to the catalog and build
- Write the DTOs, the routes and `serve [port]`
- Errors as JSON with StatusPages; tests with `testApplication`

**Done when** `./gradlew -q test` prints **✅ 76 tests passed** and the server starts without warnings

???
Students start the server in one terminal and curl from a second. Windows users type curl.exe. Ctrl+C stops the server.

---
## The JDK 25 warning, and the real fix

```text
WARNING: A restricted method in java.lang.System has been called
...
```

```kts
application {
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}
```

- Netty loads a native library; since JDK 24 that needs permission
- The flag reaches `run` and the `installDist` start scripts

???
Don't let anyone hide it with Logback: it comes from the JDK, not a logger. Restricted methods will be blocked in a future release unless native access is enabled.

---
## What the API answers

```console
$ curl -s localhost:18080/riders/76
{
    "bib": 76,
    "name": "Tom Ashdown",
    "team": "Data Class Racing",
    "born": 1999
}
```

- No `nation` field: `explicitNulls = false` leaves nulls out
- `/riders/abc` answers `400 Bad Request` with a JSON `error`

???
Ten starts: Ktor reported 0.17 to 1.54 seconds to start, usually about 0.2. Show /stages/4/results: the winner has no gap, Kenji Moriyama (DNF) has no place.

---
<!-- .break -->
## 🍌 Feed zone · 15 minutes

Back for Stage 12: Live Coverage

---
<!-- .section -->
5.3 · Stage

## Live Coverage

Jury corrections on a running server, and a stage streamed live.

---
<!-- .lab -->
## Stage 12 · Live Coverage

`checkpoints/11-finish-line` → `checkpoints/12-live-coverage`

- Keep the race in a `RaceDesk` and swap corrections in atomically
- `POST /stages/{number}/corrections`: 422 with every problem, or apply it
- Stream a stage with SSE at `/live/{number}?tick=`

**Done when** `./gradlew -q test` prints **✅ 80 tests passed**

???
The first test run after switching to RaceDesk fails to compile: the test helper still passes a Race. That's the compiler finding the caller you forgot.

---
<!-- .code -->
## One desk, many readers

```kotlin
class RaceDesk(initial: Race) {
    private val state = MutableStateFlow(initial)

    val race: Race
        get() = state.value

    fun applyCorrection(stage: Int, results: List<StageResult>) {
        state.update { current -> current.withResults(stage, results) }
    }
}
```

???
The results board: note what it says, prepare the new version, swap only if it still says the same thing. update is a compare-and-set loop, which is why it takes a function. state.value = f(state.value) can lose a correction.

---
## A 422 that lists every problem

Posting `data/inbox/stage-5-jury.csv` answers `HTTP/1.1 422 Unprocessable Entity`:

- line 5: `bib 999 is not on the start list`
- line 6: `'4:2x:05' is not a time (h:mm:ss)`
- line 7: `bib 13 already appears on line 3`
- … six problems in one answer

The stage 3 decision applies: Emil Sandvik's green points drop **28 → 8**.

???
Day 3's checkResults, on the wire. The full output also has the negative bonus, the DSQ status and the line with two fields. Post the stage 3 file twice and changed comes back empty.

---
<!-- .quiz -->
## `curl -si localhost:18083/live/9` answers what?

- 404 with `{"error": "No stage 9"}`
- 400, because 9 isn't a stage number
- 200 OK with an empty event stream {correct}

An `sse` route sends its status and headers before the handler runs. The Cat 1 KOM climb checks the stage first.

---
<!-- .break -->
## 🍝 Lunch · 60 minutes

The Queen Stage after lunch

---
<!-- .section -->
5.4 · Stage

## The Queen Stage

The tests are written. Ten of them fail. Make all 90 pass.

---
<!-- .lab -->
## The Queen Stage

`queen-stage` → `checkpoints/99-queen-stage`

- Starts at **❌ 10 of 90 tests failed**; work with `--tests QueenStageTest`
- Four missions, each with what done looks like, two hints and a fold
- Search the project for `Queen stage` to find every stub

**Done when** `./gradlew -q test` prints **✅ 90 tests passed**

???
Less hand-holding on purpose. Encourage students to read each test before writing code. Walk the room; most questions are about Part 4.

---
## Four missions

| Part | Mission | Tests left failing |
|---|---|---|
| 1 | The team classification, and `teams [n]` | 7 of 90 |
| 2 | `GET /classifications/teams` | 6 of 90 |
| 3 | The breakaway alert in the live feed | 2 of 90 |
| 4 | The jury's history: `GET /stages/{n}/corrections` | 0: ✅ 90 passed |

???
Sealed Class Racing wins the team classification in 74:48:06, Extension Velo at +0:33. The alert comes at km 80.0 on stage 6.

---
## The compiler's to-do list

> `'when' expression must be exhaustive. Add the 'is BreakawayAlert' branch or an 'else' branch.`

- `BreakawayAlert` joined the sealed interface `RaceEvent`
- Every `when` without `else` broke: scoreboard, headline, kind, icon
- The starter filled each with a `TODO("Queen stage, part 3: …")`

???
Ask: what would have happened with an else branch everywhere? The alert would silently fall into it. This is why we avoided else all week.

---
<!-- .big -->
Three bonus seconds. Mats Halvorsen wins by *two*.

???
The stage 7 jury relegates Andrés Quintanar in the sprint: bonus 3 → 0, sprint 20 → 0. He led by one second; now Halvorsen leads by two.

---
<!-- .code -->
## The finale: on the record

After posting `data/inbox/stage-7-jury.csv`:

```console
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

???
Then show /classifications/yellow: Mats Halvorsen first in 24:48:22, Andrés Quintanar at +0:02, and /jerseys dresses Halvorsen in yellow.

---
<!-- .section -->
5.5 · Road book

## Podium

The week in review, five ideas to take back, and where to ride next.

---
## The week in one table

| Day | Peloton learned | The Kotlin idea |
|---|---|---|
| 1 | Parse results, count by team and nation | Nullable types, collections |
| 2 | A typed model, the four jerseys | Value, data and sealed classes |
| 3 | Route book DSL, jury checks, Java calling in | Extensions, errors as values, interop |
| 4 | Time checks at once, a live feed | Coroutines, Flow |
| 5 | A Ktor API, corrections, live stream | DTOs, atomic state, SSE |

???
Little was thrown away: Day 1's parser, Day 3's checkResults and Day 4's liveStage all ended up behind today's API. Next steps: Kotlin Multiplatform, Spring Boot with Kotlin, Exposed, Kotest, MockK.

---
<!-- .takeaways -->
## Day 5 debrief

- **A Ktor service is an engine, plugins and routes**: you can read it top to bottom
- **Send `@Serializable` DTOs, not domain types**, and give nullable fields `= null`
- **StatusPages turns exceptions into one JSON error shape**; `testApplication` tests it all in memory
- **Immutable state, swapped with `update`**, needs no locks
- **A Flow becomes a live HTTP stream** with `sse { }` and one `collect`

---
<!-- .end -->
## You've reached the <em>finish line</em>

Finish the Queen Stage, then collect your finisher's certificate
