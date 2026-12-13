---
title: "Stage 11 · Finish Line: Peloton Goes Online"
short: Finish Line
number: "5.2"
day: 5
kind: lab
minutes: 90
summary: Turn Peloton into a Ktor web service with JSON endpoints for riders, stage results, classifications and jerseys, errors that answer in JSON, and tests that run the whole server in memory.
objectives:
  - Add Ktor, kotlinx.serialization and Logback to the version catalog and the build
  - Serve riders, stage results, classifications and jerseys as JSON with `@Serializable` DTOs
  - Turn missing riders and bad numbers into 404 and 400 answers with StatusPages
  - Start the server with `serve [port]` and query it with `curl`
  - Test every route with `testApplication`, with no network
start: checkpoints/10-live-race
solution: checkpoints/11-finish-line
---

All week Peloton has printed to a terminal. By the end of this stage it answers HTTP requests: `curl localhost:18080/riders/41` returns Iñigo Sarasola as JSON, a bib that doesn't exist gets a 404 with a message, and eight new tests start the whole server in memory and check every route. The [road book](lesson:kotlin-on-the-server) explains the ideas; here you build them, one route at a time.

## Step 1: Bring Ktor into the build

Every version lives in the version catalog. Add Ktor and Logback to `[versions]`, the libraries to `[libraries]`, and the serialization compiler plugin to `[plugins]`:

```toml title="gradle/libs.versions.toml"
[versions]
# ... kotlin, jspecify and coroutines stay as they are
ktor = "3.6.2"
logback = "1.6.8"

[libraries]
# ... the three existing libraries stay as they are
ktor-server-netty = { module = "io.ktor:ktor-server-netty", version.ref = "ktor" }
ktor-server-content-negotiation = { module = "io.ktor:ktor-server-content-negotiation", version.ref = "ktor" }
ktor-server-status-pages = { module = "io.ktor:ktor-server-status-pages", version.ref = "ktor" }
ktor-serialization-kotlinx-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-server-test-host = { module = "io.ktor:ktor-server-test-host", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
logback-classic = { module = "ch.qos.logback:logback-classic", version.ref = "logback" }

[plugins]
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

Then use them in the build. The serialization plugin shares Kotlin's version, because it's part of the compiler:

```kts title="build.gradle.kts"
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

dependencies {
    implementation(libs.jspecify)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.logback.classic)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
}
```

Ktor logs through SLF4J, and Logback prints those logs. Copy the solution's short Logback configuration (it logs at INFO, and keeps Netty's chatter down to warnings):

```console
$ mkdir -p src/main/resources
$ cp ../11-finish-line/src/main/resources/logback.xml src/main/resources/
```

If your IDE offers to reload the Gradle project, accept (IntelliJ IDEA shows a small elephant button when the build files change), then check that nothing broke:

```console
$ ./gradlew -q test
✅ 68 tests passed
```

You didn't list kotlinx-serialization-json yourself: `ktor-serialization-kotlinx-json` brings it along. `./gradlew -q dependencyInsight --dependency kotlinx-serialization-json --configuration runtimeClasspath` shows that Ktor 3.6.2 picks version 1.11.0.

## Step 2: A first route

Create `Api.kt` with a DTO for a rider and Peloton's first two routes:

```kotlin title="Api.kt"
package dev.peloton

// imports: copy them from the solution's Api.kt, or add each one with the IDE's quick fix

@Serializable
data class RiderDto(val bib: Int, val name: String, val team: String, val nation: String? = null, val born: Int)

fun Rider.toDto() = RiderDto(bib, name, team, nation, born)

/** Peloton's HTTP API. Everything is read from [race]. */
fun Application.peloton(race: Race) {
    install(ContentNegotiation) {
        json(Json { prettyPrint = true; explicitNulls = false })
    }

    routing {
        get("/") {
            call.respondText("🚴 Peloton API · ${race.stages.size} stages · ${race.riders.size} riders")
        }
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = race.rider(bib) ?: throw NotFoundException("No rider with bib $bib")
            call.respond(rider.toDto())
        }
    }
}

/** A path parameter that must be a whole number: answers 400 Bad Request if it isn't. */
fun ApplicationCall.intParameter(name: String): Int =
    parameters[name]?.toIntOrNull() ?: throw BadRequestException("$name must be a whole number, not '${parameters[name]}'")
```

The imports are the only tedious part: take them from the top of `../11-finish-line/src/main/kotlin/dev/peloton/Api.kt`, or put the cursor on each red name and use the quick fix ({{key:show-intentions}} in IntelliJ IDEA, {{key:vsc-quick-fix}} in VS Code).

Read it top to bottom. `RiderDto` is what goes over the wire: `@Serializable` asks the compiler plugin to write its JSON serializer. `Application.peloton` is an extension function, so the whole API is one function you can install in a real server or a test. `routing { get(...) { } }` is a DSL built from lambdas with receivers, like the route book on Day 3, and each handler is a suspend function. `call` is the request and its response.

Now add the `serve` command to `main`. `stage` is the second argument as a number, so `serve 18080` listens on port 18080 and plain `serve` on 8080:

```kotlin title="Main.kt"
"serve" -> embeddedServer(Netty, port = stage ?: 8080) { peloton(race) }.start(wait = true)
```

Add `| serve [port]` to the usage line too. Start the server:

```console
$ ./gradlew -q run --args="serve 18080"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
10:30:37.946 INFO  i.k.s.Application - Autoreload is disabled because the development mode is off.
10:30:38.039 INFO  i.k.s.Application - Application started in 0.213 seconds.
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::loadLibrary has been called by io.netty.util.internal.NativeLibraryUtil in an unnamed module (file:~/.gradle/caches/modules-2/files-2.1/io.netty/netty-common/4.2.20.Final/e87b2bbdc7b7ebcb59ab5c29576e40a423e0661b/netty-common-4.2.20.Final.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled

10:30:38.142 INFO  i.k.s.Application - Responding at http://0.0.0.0:18080
```

The server keeps running and the terminal stays busy. (In VS Code, the task **Peloton: run** asks for the arguments: type `serve 18080`.) Ignore the four warnings for a minute: Step 3 deals with them. Open a second terminal and ask for a rider:

```console
$ curl -s localhost:18080/riders/41
{
    "bib": 41,
    "name": "Iñigo Sarasola",
    "team": "Smart Cast CC",
    "nation": "ESP",
    "born": 1997
}
$ curl -s localhost:18080/riders/76
{
    "bib": 76,
    "name": "Tom Ashdown",
    "team": "Data Class Racing",
    "born": 1999
}
```

Tom Ashdown has no nation, and his JSON has no `nation` field at all. That's `explicitNulls = false`: the server leaves out null fields instead of writing `"nation": null`. A browser works too for any `GET`; on Windows, type `curl.exe`. Stop the server with **Ctrl+C** in its terminal (or IntelliJ IDEA's red **Stop** button).

> [!KEY] The API speaks DTOs, not domain types
> `RiderDto` is a small, `@Serializable` copy of what clients see. The domain model can change all it likes; the JSON only changes when you change a DTO on purpose.

```quiz
? You delete `alias(libs.plugins.kotlin.serialization)` from the build but keep `@Serializable` on `RiderDto`. What happens?
- The build fails: `@Serializable` is an unknown annotation
+ It compiles, and `/riders/41` answers 500 because Ktor can't find a serializer for `RiderDto`
- Ktor falls back to reflection and the JSON looks the same
> The annotation comes from the library, so the code compiles. The serializer is written by the compiler plugin, so without it the server logs `Serializer for class 'RiderDto' is not found.` and answers 500 Internal Server Error.
```

## Step 3: Allow Netty its native library

The warnings come from the JDK, not from Ktor. Netty, the engine under Ktor, loads a native library for faster networking with `System.loadLibrary`, and since JDK 24 the JDK warns when code calls such a **restricted method** without permission. In a future release the call will be blocked, so the fix isn't to hide the warning but to grant the permission, on the command line where it belongs:

```kts title="build.gradle.kts"
application {
    mainClass = "dev.peloton.MainKt"
    // Netty loads a native library; JDK 24+ asks you to allow that explicitly.
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}
```

`ALL-UNNAMED` means "all code on the classpath", which is where Netty sits. `applicationDefaultJvmArgs` reaches both the `run` task and the start scripts that `./gradlew installDist` writes, so the server starts the same way in development and when you ship it. Start it again:

```console
$ ./gradlew -q run --args="serve 18080"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
10:31:01.796 INFO  i.k.s.Application - Autoreload is disabled because the development mode is off.
10:31:01.871 INFO  i.k.s.Application - Application started in 0.176 seconds.
10:31:01.964 INFO  i.k.s.Application - Responding at http://0.0.0.0:18080
```

No warnings. Across ten starts on one laptop, Ktor reported between 0.17 and 1.54 seconds to start the application, usually about 0.2. Leave it running for the next step, or stop and restart it after each change.

## Step 4: Errors that answer in JSON

Ask for a rider who doesn't exist, and for a bib that isn't a number (`-i` shows the status line and headers):

```console
$ curl -si localhost:18080/riders/999
HTTP/1.1 404 Not Found
Content-Length: 21
Content-Type: text/plain; charset=UTF-8

No rider with bib 999
$ curl -si localhost:18080/riders/abc
HTTP/1.1 400 Bad Request
Content-Length: 37
Content-Type: text/plain; charset=UTF-8

bib must be a whole number, not 'abc'
```

The status codes are already right: Ktor turns `NotFoundException` into 404 and `BadRequestException` into 400 by itself. But the body is plain text, while every other answer is JSON, so a client would need two parsers. Add an `ErrorDto` and install **StatusPages**, which maps exceptions to responses in one place:

```kotlin title="Api.kt"
@Serializable
data class ErrorDto(val error: String)
```

```kotlin title="Api.kt"
fun Application.peloton(race: Race) {
    install(ContentNegotiation) {
        json(Json { prettyPrint = true; explicitNulls = false })
    }
    install(StatusPages) {
        exception<NotFoundException> { call, cause ->
            call.respond(HttpStatusCode.NotFound, ErrorDto(cause.message ?: "Not found"))
        }
        exception<BadRequestException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, ErrorDto(cause.message ?: "Bad request"))
        }
    }

    routing {
        // ... the two routes stay as they are
    }
}
```

Restart the server and ask again:

```console
$ curl -si localhost:18080/riders/999
HTTP/1.1 404 Not Found
Content-Length: 40
Content-Type: application/json

{
    "error": "No rider with bib 999"
}
$ curl -si localhost:18080/riders/abc
HTTP/1.1 400 Bad Request
Content-Length: 56
Content-Type: application/json

{
    "error": "bib must be a whole number, not 'abc'"
}
```

The route handlers didn't change. They still say what went wrong by throwing, and StatusPages decides how that looks on the wire.

> [!KEY] Throw in the route, answer in StatusPages
> A handler throws `NotFoundException` or `BadRequestException` with a clear message, and one StatusPages block turns every such exception into the same JSON shape. Every route gets consistent errors without a `try` in sight.

```quiz
? `curl -si localhost:18080/nowhere` answers `404 Not Found` with `Content-Length: 0`. Why doesn't StatusPages add an `ErrorDto`?
- StatusPages only works for routes declared before it
+ No route matched, so nothing threw a `NotFoundException`: the handlers above only map exceptions
- `ErrorDto` can only be sent with a 400 status
> Your `exception<NotFoundException>` handler runs when a route throws. An unknown path never reaches a route, so Ktor sends its own empty 404. (A KOM climb below fixes that with a status handler.)
```

## Step 5: Results, classifications and jerseys

Now the rest of the API. Three more DTOs: a line of stage results, a line of a classification, and a jersey holder. Every nullable field gets `= null`, for a reason you'll see in Step 6:

```kotlin title="Api.kt"
@Serializable
data class ResultDto(val place: Int? = null, val bib: Int, val name: String, val result: String, val gap: String? = null)

@Serializable
data class StandingDto(
    val place: Int,
    val bib: Int,
    val name: String,
    val team: String,
    val time: String? = null,
    val gap: String? = null,
    val points: Int? = null,
)

@Serializable
data class JerseyDto(val jersey: String, val title: String, val bib: Int, val name: String, val team: String)
```

Add three routes inside `routing { }`:

```kotlin title="Api.kt"
get("/stages/{number}/results") {
    val number = call.intParameter("number")
    if (race.stages.none { it.number == number }) throw NotFoundException("No stage $number")
    call.respond(stageResults(race, number))
}
get("/classifications/{jersey}") {
    val name = call.parameters["jersey"].orEmpty()
    val jersey = Jersey.entries.find { it.slug == name } ?: throw NotFoundException("No jersey called $name")
    call.respond(standings(race, jersey))
}
get("/jerseys") {
    call.respond(jerseys(race).map { (jersey, rider) -> JerseyDto(jersey.slug, jersey.title, rider.bib, rider.name, rider.team) })
}
```

They need three helpers that turn domain objects into DTOs. Write them below `intParameter`. `stageResults` should give a place only to riders who finished, and a gap to every finisher except the winner, formatted with `asGap()`. `standings` picks the right classification for a `Jersey`.

```kotlin title="Api.kt"
/** How a jersey appears in URLs: YELLOW → "yellow", POLKA_DOT → "polka-dot". */
val Jersey.slug: String
    get() = name.lowercase().replace('_', '-')

fun stageResults(race: Race, stage: Int): List<ResultDto> = TODO()

fun standings(race: Race, jersey: Jersey): List<StandingDto> = TODO()
```

> [!HINT] How do I build each `ResultDto`?
> `mapIndexed` gives you each result with its index. `result.finished` says whether there's a place, `describe(result.outcome)` gives `"4:11:47"` or `"DNF"`, and `(time - winnerTime).asGap()` gives `"+0:08"`. For `standings`, a `when (jersey)` over the four entries calls `generalClassification`, `youngRiderClassification`, `pointsClassification` and `mountainsClassification`.

> [!ANSWER]
> ```kotlin title="Api.kt"
> fun stageResults(race: Race, stage: Int): List<ResultDto> {
>     val results = race.results(stage)
>     val winnerTime = requireNotNull(results.first().time)
>     return results.mapIndexed { index, result ->
>         val time = result.time
>         ResultDto(
>             place = if (result.finished) index + 1 else null,
>             bib = result.bib,
>             name = race.nameOf(result.bib),
>             result = describe(result.outcome),
>             gap = if (result.finished && time != null && index > 0) (time - winnerTime).asGap() else null,
>         )
>     }
> }
>
> fun standings(race: Race, jersey: Jersey): List<StandingDto> = when (jersey) {
>     Jersey.YELLOW -> generalClassification(race).toDtos()
>     Jersey.WHITE -> youngRiderClassification(race).toDtos()
>     Jersey.GREEN -> pointsClassification(race).toPointsDtos()
>     Jersey.POLKA_DOT -> mountainsClassification(race).toPointsDtos()
> }
>
> private fun List<TimeStanding>.toDtos() = mapIndexed { index, s ->
>     StandingDto(index + 1, s.rider.bib, s.rider.name, s.rider.team, time = s.time.toString(), gap = if (index == 0) null else s.gap.asGap())
> }
>
> private fun List<PointsStanding>.toPointsDtos() = mapIndexed { index, s ->
>     StandingDto(index + 1, s.rider.bib, s.rider.name, s.rider.team, points = s.points)
> }
> ```
>
> The `when` has no `else`: it covers all four jerseys, so a fifth jersey would be a compile error here instead of a surprise in production.

Restart the server and look at stage 4. The winner has no gap and Kenji Moriyama, who abandoned, has no place (trimmed in the middle):

```console
$ curl -s localhost:18080/stages/4/results
[
    {
        "place": 1,
        "bib": 41,
        "name": "Iñigo Sarasola",
        "result": "4:11:47"
    },
    {
        "place": 2,
        "bib": 1,
        "name": "Mats Halvorsen",
        "result": "4:11:55",
        "gap": "+0:08"
    },
    ...
    {
        "bib": 94,
        "name": "Kenji Moriyama",
        "result": "DNF"
    }
]
$ curl -s localhost:18080/jerseys
[
    {
        "jersey": "yellow",
        "title": "General classification",
        "bib": 31,
        "name": "Andrés Quintanar",
        "team": "Sealed Class Racing"
    },
    ...
]
$ curl -si localhost:18080/classifications/pink
HTTP/1.1 404 Not Found
Content-Length: 40
Content-Type: application/json

{
    "error": "No jersey called pink"
}
```

`/classifications/yellow` lists 69 riders, led by Andrés Quintanar in 24:48:21 with Mats Halvorsen at `+0:01`; `/classifications/green` gives points instead (Kai Lindqvist, 166). Stop the server.

## Step 6: Test it without a network

`curl` proves it works today. Tests prove it still works next month. Ktor's `testApplication` starts your module in memory, with no port and no Netty, and hands you an HTTP client that talks straight to it. Bring in the solution's tests:

```console
$ cp ../11-finish-line/src/test/kotlin/dev/peloton/ApiTest.kt src/test/kotlin/dev/peloton/
```

Open it. One helper starts Peloton for each test and gives it a client that reads JSON back into your DTOs:

```kotlin title="ApiTest.kt"
private fun peloton(test: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
    application { peloton(race) }
    test(createClient { install(ContentNegotiation) { json() } })
}

@Test
fun `an unknown bib is 404 with a message`() = peloton { client ->
    val response = client.get("/riders/999")
    assertEquals(HttpStatusCode.NotFound, response.status)
    assertEquals(ErrorDto("No rider with bib 999"), response.body())
}
```

`response.body()` decodes the JSON into an `ErrorDto`, and the data class's `equals` compares every field. Run everything:

```console
$ ./gradlew -q test
✅ 76 tests passed
```

<!-- screenshot: intellij-api-tests · the Run tool window with ApiTest's eight tests green -->

Now the promised reason for `= null`. The test client uses plain `json()`, which expects every field without a default to be present. Here's what happened on a scratch copy where `RiderDto` said `val nation: String?` without `= null`, and a test asked for Tom Ashdown:

```text
ApiTest > a rider with no nation() FAILED
    io.ktor.serialization.JsonConvertException: Illegal input: Field 'nation' is required for type with serial name 'dev.peloton.RiderDto', but it was missing at path: $
```

The server left out the null (Step 2), so the client found no `nation` field and had nothing to fill it with. The default `= null` tells every reader what a missing field means.

> [!KEY] `testApplication` runs the whole server in memory
> Routing, content negotiation, StatusPages and serialization all run for real, but nothing opens a port. API tests are as fast and reliable as unit tests, and they check the JSON a client actually gets.

```quiz
? The server is configured with `explicitNulls = false`. Why does every nullable DTO field still need `= null`?
- Without it the server writes `"gap": null` anyway
- Kotlin doesn't allow a nullable constructor parameter without a default
+ The server leaves nulls out, so a client decoding with default settings needs the default to fill in a missing field
> `explicitNulls = false` only changes what the server writes. A reader using plain `Json` treats a missing field with no default as an error: `Field 'nation' is required ... but it was missing`.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 76 tests passed`
- [ ] `./gradlew -q run --args="serve 18080"` starts without any `WARNING:` lines
- [ ] `curl -s localhost:18080/riders/76` shows Tom Ashdown with no `nation` field
- [ ] `curl -si localhost:18080/riders/abc` answers `400 Bad Request` with a JSON `error`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · The rider with no nation
> Add a test to `ApiTest` that asks for bib 76 and expects a `RiderDto` whose `nation` is `null`. Done when it passes and the test line reads `✅ 77 tests passed`.
>
> > [!HINT] Copy the closest test
> > `a rider by bib` already decodes a `RiderDto`. Copy it and change the bib and the expected rider.
>
> > [!HINT] What does Tom Ashdown look like?
> > `RiderDto(76, "Tom Ashdown", "Data Class Racing", null, 1999)`. Then try it once without `= null` on `nation` to see the failure from Step 6 yourself.
>
> > [!ANSWER]
> > ```kotlin title="ApiTest.kt"
> > @Test
> > fun `a rider with no nation`() = peloton { client ->
> >     assertEquals(RiderDto(76, "Tom Ashdown", "Data Class Racing", null, 1999), client.get("/riders/76").body())
> > }
> > ```
> >
> > ```console
> > $ ./gradlew -q test
> > ✅ 77 tests passed
> > ```

> [!CHALLENGE] Cat 2 · Riders by nation
> Add `GET /riders?nation=NOR`, which lists the riders of one nation as `RiderDto`s (all 72 riders when there's no `nation`). Done when `curl -s "localhost:18080/riders?nation=NOR"` lists five riders, starting with Mats Halvorsen, and a test for it passes (one more test on the line).
>
> > [!HINT] Where do query parameters live?
> > Path parameters are in `call.parameters`; the part after `?` is in `call.request.queryParameters`. A missing one is `null`.
>
> > [!HINT] Almost there
> > `race.riders.values.filter { nation == null || it.nation == nation }.map { it.toDto() }`. Declare the route as `get("/riders")`, next to `/riders/{bib}`.
>
> > [!ANSWER]
> > ```kotlin title="Api.kt"
> > get("/riders") {
> >     val nation = call.request.queryParameters["nation"]
> >     call.respond(race.riders.values.filter { nation == null || it.nation == nation }.map { it.toDto() })
> > }
> > ```
> >
> > ```kotlin title="KomTest.kt"
> > @Test
> > fun `riders from one nation`() = testApplication {
> >     application { peloton(race) }
> >     val client = createClient { install(ContentNegotiation) { json() } }
> >     val riders: List<RiderDto> = client.get("/riders?nation=NOR").body()
> >     assertEquals(listOf(1, 45, 66, 85, 91), riders.map { it.bib })
> > }
> > ```
> >
> > ```console
> > $ curl -s "localhost:18080/riders?nation=NOR" | grep name
> >         "name": "Mats Halvorsen",
> >         "name": "Emil Sandvik",
> >         "name": "Henrik Aas",
> >         "name": "Sindre Myhre",
> >         "name": "Lars Brekke",
> > ```
> >
> > `curl -s "localhost:18080/riders?nation=XYZ"` answers `[]`: an empty list is a fine answer to a search, so it isn't a 404.

> [!CHALLENGE] Cat 1 · A JSON 404 for every wrong turn
> Make `curl -si localhost:18080/nowhere` answer `404 Not Found` with `{"error": "Nothing at /nowhere"}`, while `/riders/999` still says `No rider with bib 999`. Done when a test for `/nowhere` passes alongside the other 76.
>
> > [!HINT] StatusPages handles more than exceptions
> > Besides `exception<T> { }`, StatusPages has `status(HttpStatusCode.NotFound) { call, status -> }`, which runs when a response with that status has no body of its own.
>
> > [!HINT] The path
> > `call.request.path()` (import `io.ktor.server.request.path`) gives `/nowhere`.
>
> > [!ANSWER]
> > ```kotlin title="Api.kt"
> > install(StatusPages) {
> >     // ... the two exception handlers stay as they are
> >     status(HttpStatusCode.NotFound) { call, status ->
> >         call.respond(status, ErrorDto("Nothing at ${call.request.path()}"))
> >     }
> > }
> > ```
> >
> > ```console
> > $ curl -si localhost:18080/nowhere
> > HTTP/1.1 404 Not Found
> > Content-Length: 38
> > Content-Type: application/json
> >
> > {
> >     "error": "Nothing at /nowhere"
> > }
> > $ curl -s localhost:18080/riders/999
> > {
> >     "error": "No rider with bib 999"
> > }
> > ```
> >
> > The status handler leaves responses that already have a body alone, so the route's own message survives. With all three climbs and their tests, the line reads `✅ 79 tests passed`.

> [!TAKEAWAYS]
> - **A Ktor server is an engine, plugins and routes**: `embeddedServer(Netty)` listens, `install(...)` adds behaviour such as JSON and error handling, and `routing { get(...) }` maps paths to suspend handlers.
> - **An API should send `@Serializable` DTOs, not domain types**, so the JSON stays stable while the model changes, and times go out as `"4:11:47"` instead of a number of seconds.
> - **The kotlinx.serialization compiler plugin writes each serializer at compile time**; without the plugin, `@Serializable` still compiles but Ktor fails at run time with "Serializer for class … is not found".
> - **With `explicitNulls = false` the server leaves null fields out**, so every nullable DTO field needs `= null` to tell clients what a missing field means.
> - **StatusPages turns exceptions into consistent JSON errors**: route handlers throw `NotFoundException` or `BadRequestException`, and one block decides the status and body.
> - **`testApplication` runs a Ktor module in memory with a real HTTP client**, so API tests check the actual JSON without opening a port.

```quiz
? Why does `Application.peloton(race)` exist as its own function instead of living inside `main`?
- Ktor requires every module to be an extension function
+ So a real Netty server and `testApplication` can install exactly the same API
- Extension functions run faster than code in `main`
> `main` installs it in `embeddedServer(Netty, ...)`; the tests install it with `application { peloton(race) }`. One function, two hosts, no duplicated routes.

? A route handler throws `NotFoundException("No stage 9")`. With StatusPages installed as in this stage, what does the client get?
- `500 Internal Server Error`, because the exception wasn't caught in the route
- `404 Not Found` with the text `No stage 9`
+ `404 Not Found` with `{"error": "No stage 9"}`
> The `exception<NotFoundException>` handler catches it and responds with an `ErrorDto`. Without StatusPages, Ktor would still send 404, but with a plain-text body.

? On JDK 25 the server prints `WARNING: A restricted method in java.lang.System has been called`. What's the right fix?
+ Add `--enable-native-access=ALL-UNNAMED` to `applicationDefaultJvmArgs`, so the JVM grants native access to classpath code
- Turn Logback's level for `io.netty` down to `ERROR`
- Downgrade to JDK 21, where the warning doesn't exist
> The warning comes from the JDK itself, not from a logger, so Logback can't hide it. Granting native access on the command line is the supported fix, and `applicationDefaultJvmArgs` puts the flag into both `run` and the start scripts.

? `curl -s localhost:18080/stages/4/results` shows no `place` for Kenji Moriyama. Why?
- The JSON encoder drops fields it can't format
+ He didn't finish, so `place` is `null`, and `explicitNulls = false` leaves null fields out
- `ResultDto` has no `place` field for riders with a DNF
> `stageResults` sets `place = if (result.finished) index + 1 else null`. A null field simply isn't written.
```
