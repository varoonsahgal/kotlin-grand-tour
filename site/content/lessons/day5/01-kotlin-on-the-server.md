---
title: "Kotlin on the Server: Ktor, JSON and Live Streams"
short: Kotlin on the Server
number: "5.1"
day: 5
kind: handout
minutes: 60
summary: How a Ktor service is put together (an engine, plugins and routes), why its JSON goes out as @Serializable DTOs, how StatusPages turns exceptions into clean errors, how testApplication tests it all without a network, and how Server-Sent Events stream a Flow to clients.
objectives:
  - Describe a Ktor service as an engine, plugins and routes, and say where Peloton's code fits
  - Explain why an API sends `@Serializable` DTOs instead of domain types, and why nullable fields need `= null`
  - Turn exceptions into consistent JSON errors with StatusPages
  - Test routes in memory with `testApplication`
  - Explain how Server-Sent Events turn a Flow into a live HTTP stream
---

On the final stage of a Grand Tour, the race comes into town and everyone gets to see it. Today Peloton does the same. Everything you've built this week (the null-safe parsing, the sealed outcomes, the classifications, the coroutines and the live Flow) goes behind an HTTP API that any client can call. The tool is **Ktor**, JetBrains' Kotlin framework for servers and clients. This road book explains the five ideas you'll use in the labs; the code comes from Peloton's `Api.kt` and `RaceDesk.kt`.

## Ktor in one picture

A Ktor service is three things: an **engine** that listens on a port, **plugins** that every request passes through, and **routes** that answer particular paths. Think of a post room. The engine is the door where the post arrives, plugins are the stamps every letter gets on its way in and out, and routing sorts each letter into the right pigeonhole by its address.

In Peloton that's two places. `main` starts the engine and installs the API:

```kotlin title="Main.kt"
"serve" -> embeddedServer(Netty, port = stage ?: 8080) { peloton(race) }.start(wait = true)
```

The API itself is one extension function on `Application`. It installs plugins, then declares routes:

```kotlin title="Api.kt"
fun Application.peloton(race: Race) {
    install(ContentNegotiation) { json(Json { prettyPrint = true; explicitNulls = false }) }
    install(StatusPages) { /* exceptions → JSON errors, below */ }

    routing {
        get("/riders/{bib}") {
            val bib = call.intParameter("bib")
            val rider = race.rider(bib) ?: throw NotFoundException("No rider with bib $bib")
            call.respond(rider.toDto())
        }
    }
}
```

Nothing is hidden: no classpath scanning, no annotations deciding what runs. If a plugin isn't installed, it isn't there. `routing { get(...) { } }` is a DSL made of lambdas with receivers, the same idea as Day 3's route book, and every handler is a suspend function. Ktor is built on coroutines, so a request that waits (for a database, or for the next event of a live stage) suspends instead of holding a thread.

That also means many requests run at the same time, so anything they share must be safe to read while it changes. Stage 12's `RaceDesk` keeps the race in a `MutableStateFlow` and swaps in a corrected copy in one atomic step:

```kotlin title="RaceDesk.kt"
fun applyCorrection(stage: Int, results: List<StageResult>) {
    state.update { current -> current.withResults(stage, results) }
}
```

> [!KEY] A Ktor service is an engine, plugins and routes
> The engine listens, `install(...)` adds behaviour to every call, and `routing { }` maps paths to suspend handlers. You can read the whole service top to bottom in one function.

> [!NOTE]
> Directeur's note: what about Spring Boot? If your team already runs Spring, Kotlin fits right in: Spring supports Kotlin officially, Spring Boot 4 uses Kotlin 2.2 as its baseline, controllers can be suspend functions, and the `kotlin("plugin.spring")` compiler plugin opens the classes Spring needs to proxy. IntelliJ IDEA's free tier includes a Spring Boot project wizard. Spring brings a huge ecosystem (data access, security, metrics) and conventions many teams already know; Ktor is smaller and more explicit, which makes it a good place to *learn* how a Kotlin service fits together. Everything from this week (null safety, data and sealed classes, coroutines) carries over to either.

```quiz
? Peloton's server answers JSON, but you delete `install(ContentNegotiation) { ... }`. What has changed?
- Nothing: Ktor detects JSON automatically because `kotlinx.serialization` is on the classpath
+ No plugin converts `RiderDto` to JSON any more, so `call.respond(rider.toDto())` no longer produces JSON
- The routes stop matching, because routing depends on content negotiation
> In Ktor, behaviour exists only if you install it. Content negotiation is the plugin that turns objects into JSON for `call.respond`; routing doesn't depend on it.
```

## JSON: DTOs and kotlinx.serialization

Peloton's API sends **DTOs** (data transfer objects), small `@Serializable` data classes written for clients, never its domain types. A DTO is like a press release: the team's internal notes stay inside, and the public gets a version written for it.

```kotlin title="Api.kt"
@Serializable
data class RiderDto(val bib: Int, val name: String, val team: String, val nation: String? = null, val born: Int)

fun Rider.toDto() = RiderDto(bib, name, team, nation, born)
```

Three reasons. The JSON stays stable while the model changes: on Day 2 you reshaped `StageResult` around a sealed `Outcome`, and a client shouldn't have to care. Values go out in the shape clients want: `RaceTime` is a value class holding seconds, but `ResultDto` sends `"4:11:47"`. And only what you list is sent, so a new internal field can't leak out by accident.

`@Serializable` works with the **kotlinx.serialization compiler plugin**, which writes each class's serializer at compile time, with no reflection. Forget the plugin in `build.gradle.kts` and the code still compiles (the annotation comes from the library), but the first request fails with a 500 and this in the log:

```text
kotlinx.serialization.SerializationException: Serializer for class 'RiderDto' is not found.
Please ensure that class is marked as '@Serializable' and that the serialization compiler plugin is applied.
```

Respond with the domain `Rider` instead of a `RiderDto` and you get the same error, for `'Rider'`: the domain classes aren't serializable, on purpose.

Peloton's JSON settings say `explicitNulls = false`, so a null field is left out instead of being written as `null`. Tom Ashdown has no nation, so his JSON simply has no `nation` field. That's why every nullable DTO field also has `= null`. A client decoding with default settings expects every field without a default, and on a scratch copy where `nation` had no default, a test that read Tom Ashdown back failed with:

```text
kotlinx.serialization.MissingFieldException: Field 'nation' is required for type with serial name 'dev.peloton.RiderDto', but it was missing
```

> [!KEY] The DTOs are the API's contract
> Domain types are free to change; DTOs change only on purpose. With `explicitNulls = false`, give every nullable field `= null`, so a missing field has a meaning for every reader.

```quiz
? Why does `ResultDto` carry `result: String` (such as `"4:11:47"` or `"DNF"`) instead of the domain's `Outcome`?
+ The client gets a simple, stable value, and the sealed `Outcome` can change without breaking anyone
- `kotlinx.serialization` can't handle sealed interfaces
- Strings are faster to serialize than objects
> kotlinx.serialization can serialize sealed hierarchies, but then the JSON would mirror Peloton's internals. A DTO decides the public shape once.
```

## Errors: StatusPages

Routes report problems by throwing, and **StatusPages** turns each kind of exception into a response, in one place. It's the race jury: riders don't argue their own penalties at the roadside; the jury hands out every decision in the same format.

```kotlin title="Api.kt"
install(StatusPages) {
    exception<NotFoundException> { call, cause ->
        call.respond(HttpStatusCode.NotFound, ErrorDto(cause.message ?: "Not found"))
    }
    exception<BadRequestException> { call, cause ->
        call.respond(HttpStatusCode.BadRequest, ErrorDto(cause.message ?: "Bad request"))
    }
}
```

Without it, Ktor already answers 404 and 400 for those two exceptions, but with a plain-text body (`No rider with bib 999`), while every other answer is JSON. With it, every error has one shape:

```json
{
    "error": "No rider with bib 999"
}
```

Not every problem is an exception. In Stage 12, a jury file that fails validation comes back from Day 3's `checkResults` as `Checked.Invalid` holding every problem, and the route answers **422 Unprocessable Entity** with the whole list. Use an exception for "this request can't be served", and a value for "here's everything wrong with what you sent".

```quiz
? `GET /riders/abc` throws `BadRequestException` from `intParameter`. Where is the 400 response built?
- In the `get("/riders/{bib}")` handler, in a `try`/`catch`
+ In the StatusPages `exception<BadRequestException>` handler, which every route shares
- In Netty, which rejects paths that contain letters
> The handler only throws. StatusPages catches the exception and responds with an `ErrorDto`, so every route reports bad input the same way.
```

## Testing: the whole server, no network

`testApplication` starts your module in memory and gives you an HTTP client wired straight to it: no port, no Netty, no waiting. It's a turbo trainer: the real bike and the real legs, without the road. Peloton's tests install the same `peloton(...)` function that `main` does:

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

Routing, plugins, StatusPages and serialization all run for real. `response.body()` decodes the JSON back into an `ErrorDto`, and data class equality compares every field. That's also what caught the missing `= null` above: the test client reads JSON exactly as a real client would.

> [!KEY] `testApplication` runs the whole server, minus the network
> API tests are as fast as unit tests and check the JSON clients actually get. Install the same module the server uses, and test the real thing.

```quiz
? Why does `ApiTest` create a client with `install(ContentNegotiation) { json() }`?
- So the server knows to answer with JSON
+ So `response.body()` can decode the JSON into DTOs such as `ErrorDto`
- Because `testApplication` doesn't work without it
> The server's content negotiation writes JSON; the client's reads it. Without the client plugin, you could still read the body as text, but not as a `RiderDto` or an `ErrorDto`.
```

## Live: Server-Sent Events

**Server-Sent Events** (SSE) push a stream of events over one ordinary HTTP response that stays open. It's race radio: one channel, from the race to every listener. On Day 4 you built `liveStage`, a cold Flow of race events; serving it live takes one `collect`:

```kotlin title="Api.kt"
sse("/live/{number}") {
    val race = desk.race
    val stage = call.stageParameter(race)
    val tick = call.request.queryParameters["tick"]?.toLongOrNull() ?: 150
    liveStage(race, stage, tick.milliseconds).collect { event ->
        send(ServerSentEvent(data = Json.encodeToString(LiveEventDto(event.km, event.headline(race))), event = event.kind))
    }
}
```

The response has the type `text/event-stream`, and each event is an `event:` line, a `data:` line and a blank line, which `curl -N` prints as they arrive:

```text
event: summit
data: {"km":151.2,"headline":"Mount Bytecode: Iñigo Sarasola first over the top"}

event: finish
data: {"km":151.2,"headline":"Iñigo Sarasola wins the stage in 4:11:47"}
```

Because `liveStage` is cold, every client gets its own replay from the start, and `delay` suspends between events instead of blocking a thread. One catch: an `sse` route sends `200 OK` and its headers before your handler runs, so `/live/9` answers 200 with an empty stream, not 404. Stage 12's last KOM climb fixes that by checking the stage first.

```quiz
? Why can Peloton keep many live streams open without a thread for each one?
- SSE connections don't use the network until an event is sent
- Netty creates a new thread pool for every stream
+ Each stream is a coroutine, and `delay` between events suspends it, freeing the thread
> A waiting coroutine holds no thread. That's Day 4's structured concurrency, paying off on the server.
```

> [!TAKEAWAYS]
> - **A Ktor service is an engine, plugins and routes**: `embeddedServer(Netty)` listens, `install(...)` adds behaviour to every call, and `routing { }` maps paths to suspend handlers.
> - **An API should send `@Serializable` DTOs, not domain types**, so the JSON is a stable contract and values go out in the shape clients want, such as `"4:11:47"`.
> - **With `explicitNulls = false`, nullable DTO fields need `= null`**: the server leaves nulls out, and the default tells a client what a missing field means.
> - **StatusPages maps exceptions to responses in one place**, so routes simply throw `NotFoundException` or `BadRequestException` and every error comes back as the same JSON shape.
> - **`testApplication` runs a Ktor module in memory with a real client**, so API tests check the actual JSON without opening a port.
> - **Server-Sent Events stream a Flow over one open HTTP response**: inside `sse { }`, collect the flow and `send` each event.

```quiz
? Which part of a Ktor service decides that `GET /jerseys` runs your jersey code?
- The engine
- The ContentNegotiation plugin
+ Routing
> The engine accepts connections and plugins act on every call, but routing matches the method and path to a handler.

? You add `@Serializable` to a DTO, but the serialization plugin isn't in `build.gradle.kts`. When do you find out?
- At compile time, with an unknown-annotation error
+ At run time, when the first response fails with `Serializer for class '…' is not found`
- Never: Ktor falls back to reflection
> The annotation comes from the library, so the code compiles. The serializer would have been generated by the compiler plugin, so the first call to it fails.

? A jury file has six mistakes. Which design gives the client the most useful answer?
- Throw `BadRequestException` at the first mistake and let StatusPages answer 400
+ Collect every problem as a value and answer 422 with the whole list
- Answer 200 and ignore the bad lines
> Day 3's `checkResults` already collects every problem. Sending them all lets the client fix the file in one go.

? `/live/9` answers `200 OK` with an empty stream instead of `404`. Why?
- StatusPages ignores exceptions in streaming routes
+ An `sse` route commits `200 OK` and its headers before the handler runs, so the exception comes too late
- Stage 9 exists but has no events
> Once the stream is open, the status has been sent. To answer 404, the stage has to be checked before the stream starts.
```
