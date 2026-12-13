---
title: Cheat Sheet
eyebrow: Kotlin for Java eyes
summary: The Kotlin you write this week, next to the Java you already know, plus the Gradle commands and IDE shortcuts. Keep it open in a second tab.
---

One page of the Kotlin used in the course, with the Java it replaces where that helps. Every example is from Peloton.

## Basics

| Java | Kotlin | Note |
|---|---|---|
| `final String name = "Kai";` | `val name = "Kai"` | `val` can't be reassigned; the type is inferred |
| `int lap = 1;` | `var lap = 1` | `var` can be reassigned |
| `"Stage " + n + ": " + km + " km"` | `"Stage $n: $km km"` | `${expr}` for anything longer than a name |
| `static String formatTime(int s) { … }` | `fun formatTime(seconds: Int): String { … }` | top-level function: no class needed |
| `return a + b;` in a one-line method | `fun total(a: Int, b: Int) = a + b` | expression body, return type inferred |
| overloads for defaults | `fun gc(after: Int = 7, withBonuses: Boolean = true)` | call with `gc(withBonuses = false)` |
| `cond ? a : b` | `if (cond) a else b` | `if` is an expression |
| `switch` | `when (x) { 1 -> …; in 2..5 -> …; else -> … }` | `when` is an expression too |
| `for (int i = 1; i <= 7; i++)` | `for (i in 1..7)` | also `until`, `downTo`, `step` |
| `throw new IllegalArgumentException(…)` | `require(km > 0) { "km must be positive" }` | `check(…)` for state, `error("…")` to fail |
| unfinished method | `TODO("format a gap")` | throws `NotImplementedError` |

Kotlin has no checked exceptions, no `new`, and no semicolons at line ends. `==` calls `equals`; `===` compares references.

## Null safety

| Write | Means |
|---|---|
| `String?` | might be null; `String` never is |
| `rider?.nation` | `null` if `rider` is null, otherwise its nation |
| `nation ?: "—"` | the Elvis operator: a fallback when the left side is null |
| `val bib = parts[0].toIntOrNull() ?: return null` | give up early when a value is missing |
| `text.ifBlank { null }` | turn `""` into `null` |
| `if (time != null) time + 1` | a smart cast: inside the `if`, `time` is an `Int` |
| `rider?.let { println(it.name) }` | run a block only when not null |
| `requireNotNull(rider) { "no rider $bib" }` | fail with a message you chose |
| `rider!!` | "trust me": throws `NullPointerException` if null. Avoid it |

A Java method without nullability annotations returns a **platform type** (`String!`): Kotlin can't check it. JSpecify's `@NullMarked` and `@Nullable` on the Java side fix that.

## Classes and types

```kotlin title="The shapes you'll use"
data class Rider(val bib: Int, val name: String, val team: String, val nation: String?)   // equals, hashCode, toString, copy
@JvmInline value class RaceTime(val seconds: Int)          // a type with no runtime cost
enum class StageType(val label: String) { FLAT("Flat"), MOUNTAIN("Mountain") }
sealed interface Outcome {                                   // a closed family: when() can be exhaustive
    data class Finished(val time: RaceTime, val bonus: Int) : Outcome
    data object DidNotFinish : Outcome
}
object RaceRules { const val YOUNG_RIDER_BORN_FROM = 2001 }  // a singleton
class Race(val stages: List<Stage>) {
    companion object { fun load(dir: Path): Race = TODO() }  // Race.load(dir), like a static factory
}
```

| Want | Write |
|---|---|
| A changed copy of a data class | `result.copy(bonus = 0)` |
| Unpack a data class | `val (bib, name) = rider` |
| Exhaustive check, no `else` | `when (outcome) { is Finished -> …; DidNotFinish -> … }` |
| Operators on your type | `operator fun plus(other: RaceTime) = RaceTime(seconds + other.seconds)` |
| A computed property | `val finished: Boolean get() = outcome is Outcome.Finished` |

## Collections and lambdas

Read-only by default: `listOf`, `setOf`, `mapOf`. Mutable when you ask: `mutableListOf`, `buildList { add(…) }`.

| Want | Write |
|---|---|
| Transform, keep some | `results.map { it.bib }`, `results.filter { it.finished }` |
| Transform and drop nulls | `lines.mapNotNull(::parseRider)` |
| Group | `riders.groupBy { it.team }` → `Map<String, List<Rider>>` |
| Count per key | `riders.groupingBy { it.nation }.eachCount()` |
| Split in two | `val (finished, out) = results.partition { it.finished }` |
| Index by key | `riders.associateBy { it.bib }` → `Map<Int, Rider>` |
| Sort by several keys | `sortedWith(compareBy<Standing> { it.time }.thenBy { it.places })` |
| Best and worst | `maxBy { it.points }`, `minByOrNull { it.time }` |
| Positions | `for ((i, r) in standings.withIndex())` |
| Pairs | `names.zip(times)` |
| Lazy pipeline | `asSequence()` … `toList()` |

`it` is the single parameter of a lambda. A lambda that's the last argument goes outside the parentheses: `results.sortedBy { it.time }`.

## Idiomatic Kotlin

| Want | Write |
|---|---|
| Add a function to a type you don't own | `fun List<StageResult>.finishers() = filter { it.finished }` |
| An extension property | `val Int.minutes get() = RaceTime(this * 60)` |
| Build a string | `buildString { appendLine("Stage $n") }` |
| Configure an object | `StageBuilder().apply { sprint(80.0) }` |
| Do something on the side | `parse(line).also { log(it) }` |
| Null-safe transform | `nation?.let { flagOf(it) }` |
| A type-safe builder (DSL) | `routeBook { stage(1) { climb("Mount Bytecode", HC, atKm = 151.2) } }` with `@DslMarker` |
| Catch into a value | `runCatching { parseTime(text) }.getOrNull()` |
| An error as a value | `sealed interface Checked<out T>`, with `Valid(value)` and `Invalid(problems)` |

**Choosing a scope function:** `let` for null checks and transforms (`it`), `apply` to configure an object (`this`, returns the object), `also` for side effects (`it`, returns the object), `run` and `with` to compute a result from an object (`this`).

## Java interop

| On the Kotlin side | Effect in Java |
|---|---|
| `@file:JvmName("Classifications")` | top-level functions live in class `Classifications`, not `ClassificationsKt` |
| `@JvmOverloads fun gc(race: Race, after: Int = 7)` | Java gets one overload per default argument |
| `@JvmStatic` in a companion object | a real static method |
| `@JvmExposeBoxed` (opt-in in 2.5) | Java can call functions that take or return value classes |
| a property `val name` | a getter `getName()` |

## Coroutines and Flow

```kotlin title="The patterns from Day 4"
suspend fun timeCheck(feed: TimingFeed): TimeCheck = feed.read()      // can pause, doesn't block a thread

suspend fun allAtOnce(feeds: List<TimingFeed>) = coroutineScope {     // structured: waits for its children
    feeds.map { async { it.read() } }.awaitAll()
}

val fast = withTimeoutOrNull(400) { allAtOnce(feeds) }                // null if it takes longer

fun events(): Flow<RaceEvent> = flow { emit(StageWon(31)) }           // cold: runs per collector
val board: StateFlow<Scoreboard> = events().scan(Scoreboard()) { b, e -> b.after(e) }
    .stateIn(scope, SharingStarted.Eagerly, Scoreboard())             // hot: always has a value
```

| Want | Write |
|---|---|
| Test with virtual time | `runTest { … }` (delays are skipped; `currentTime` shows the virtual clock) |
| Keep only one kind of event | `filterIsInstance<GapCheck>()` |
| Skip repeats | `distinctUntilChanged()` |
| A slow collector | `buffer()` (queue) or `conflate()` (keep only the latest) |
| Change state atomically | `state.update { it.withResults(stage, results) }` |

## Ktor

```kotlin title="A route, JSON, an error"
fun Application.peloton(race: Race) {
    install(ContentNegotiation) { json(Json { explicitNulls = false }) }
    routing {
        get("/riders/{bib}") {
            val bib = call.parameters["bib"]?.toIntOrNull() ?: return@get call.respond(HttpStatusCode.BadRequest)
            call.respond(RiderDto.of(race.rider(bib) ?: return@get call.respond(HttpStatusCode.NotFound)))
        }
    }
}
```

Test with `testApplication { application { peloton(race) }; client.get("/riders/1") }`.

## Gradle

| Command | Does |
|---|---|
| `./gradlew -q test` | compiles and runs the tests; prints `✅ N tests passed` or the failures |
| `./gradlew -q test --tests 'dev.peloton.CsvTest'` | one test class (`*Csv*` patterns work too) |
| `./gradlew -q run --args="gc 4 --no-bonuses"` | runs Peloton with arguments |
| `./gradlew -q run` | prints a summary or lists the commands the stage knows |
| `./gradlew build` | compile, test and package |

Versions live in `gradle/libs.versions.toml` (the version catalog); `build.gradle.kts` refers to them as `libs.…`. On Windows, type `gradlew.bat` instead of `./gradlew`.

## IntelliJ IDEA shortcuts

| | |
|---|---|
| Show context actions (quick fixes, "add import", "convert to…") | {{key:show-intentions}} |
| Run the test or `main` under the cursor | {{key:run-context}} |
| Rerun the last run | {{key:run}} |
| Show the inferred type of an expression | {{key:type-info}} |
| Convert a Java file to Kotlin | {{key:convert-java-to-kotlin}} |
| Show the bytecode Kotlin generates | {{key:show-bytecode}} |
| Go to declaration · find usages | {{key:go-to-declaration}} · {{key:find-usages}} |
| Rename · reformat | {{key:rename}} · {{key:reformat}} |
| Search everywhere · find action | {{key:search-everywhere}} · {{key:find-action}} |

## VS Code shortcuts

| | |
|---|---|
| Command Palette | {{key:vsc-palette}} |
| Quick fix | {{key:vsc-quick-fix}} |
| Go to definition · rename | {{key:vsc-definition}} · {{key:vsc-rename}} |
| Terminal | {{key:vsc-terminal}} |
| Run a task (**Peloton: test**, **Peloton: run**) | {{menu:Terminal > Run Task…}} |
