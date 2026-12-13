---
day: 1
title: "Prologue: Kotlin Basics and Null Safety"
summary: Day 1 of the Kotlin Grand Tour. Why Kotlin for Java developers, first functions, null safety, and collections and lambdas, on the Peloton race-results app.
---

<!-- .cover -->
# Kotlin <em>Grand Tour</em>

Day 1 · Prologue: Kotlin basics and null safety

Five days, one race-results app, Kotlin 2.5.0 on JDK 25

???
Welcome. Ask the room: who has read Kotlin code? Who has written some? Who has shipped some? By tonight everyone will have parsed a real race's results without a single `!!`.

---

<!-- .chalk -->
## Today's route

- **1.1** Why Kotlin: same JVM, less ceremony
- **1.2** Stage 1 · Clip In: your first functions
- **1.3** Null safety: "might be missing" in the type
- **1.4** Stage 2 · Flat Stage: parse the results
- **1.5** Stage 3 · Intermediate Sprint: collections do the counting

???
Two briefings, three labs. The app is Peloton: a CLI today, a typed domain model tomorrow, a Ktor service on Friday. Every lab starts from the previous lab's solution folder, so nobody falls behind for good.

---

<!-- .section -->
1.1 · Road book

## Why Kotlin

Same JVM, same bytecode, less ceremony.

---

## Same JVM, same bytecode

| Class in the starter | Written in | `javap -v` says |
|---|---|---|
| `dev.peloton.RaceTimeKt` | Kotlin | `major version: 69` |
| `dev.peloton.legacy.LegacyGapFormatter` | Java | `major version: 69` |

- Kotlin and Java classes: same format, same JVM, one Gradle build
- Java calls Kotlin: `RaceTimeKt.formatGap(209)` returns `"+3:29"`
- Bring Kotlin in one file at a time

???
Version 69 is the Java 25 class-file format. The starter has one Java class next to the Kotlin; one `./gradlew -q test` builds both. Analogy: a new frame on the same wheels and gears.

---

## What Kotlin adds

| Kotlin gives you | Instead of | When |
|---|---|---|
| **Null safety** | `NullPointerException` in production | Today |
| **Less ceremony** | Overloads, explicit types, boilerplate | Today, Day 2 |
| **Coroutines** | Callbacks, futures, thread pools | Day 4 |

- Used on Android, with Spring Boot 4, in Ktor, in Kotlin Multiplatform
- IntelliJ IDEA (free) or VS Code with Kotlin by JetBrains (Alpha)

???
Keep it short: the labs make the case better than a slide. Mention that Gradle downloads the Kotlin compiler; nobody installs Kotlin by hand.

---

<!-- .code -->
## Kotlin for Java eyes

```kotlin
val winner = parseTime("4:15:32")  // an Int, inferred
var leader = "Lars Brekke"
leader = "Kai Lindqvist"           // fine: a var
winner = 0                         // 'val' cannot be reassigned.

fun averageSpeed(km: Double, seconds: Int): Double =
    km / (seconds / 3600.0)

fun readRiders(file: File = File("data/riders.csv")) = ...
```

???
Left: val is a bib number, fixed for the race; var is the race leader, who changes. Right: an expression body, and a default argument that replaces a ladder of overloads. Named arguments too: `absoluteTolerance = 0.01` in the tests.

---

<!-- .code -->
## `if` and `when` are expressions

```kotlin
fun formatGap(gapSeconds: Int): String = when {
    gapSeconds == 0 -> "s.t."
    gapSeconds < 3600 -> "+${gapSeconds / 60}:${twoDigits(gapSeconds % 60)}"
    else -> "+${formatTime(gapSeconds)}"
}
```

Leave out `else`: `'when' expression must be exhaustive. Add an 'else' branch.`

???
No ternary operator, because `if (place == 1) formatTime(time) else formatGap(...)` already is one. The first true branch wins, like a finish-line judge giving every rider one verdict.

---

<!-- .code -->
## Top-level functions live in `RaceTimeKt`

```console
$ javap -cp build/classes/kotlin/main dev.peloton.RaceTimeKt
Compiled from "RaceTime.kt"
public final class dev.peloton.RaceTimeKt {
  public static final java.lang.String formatTime(int);
  public static final int parseTime(java.lang.String);
  public static final java.lang.String formatGap(int);
  public static final double averageSpeed(double, int);
}
```

???
`Main.kt` becomes `MainKt`, which is why build.gradle.kts says `mainClass = "dev.peloton.MainKt"`. Students will see these names in stack traces in the next ten minutes. Stage 8 renames one with `@file:JvmName`.

---

<!-- .quiz -->
## Java wants Peloton's `formatTime` from `RaceTime.kt`. What does it call?

- `new RaceTime().formatTime(15332)`
- `RaceTime.formatTime(15332)`
- `RaceTimeKt.formatTime(15332)` {correct}

Top-level functions become static methods of a class named after the file.

---

<!-- .section -->
1.2 · Stage

## Clip In

Four small functions, nine red tests turned green.

---

<!-- .lab -->
## Stage 1 · Clip In

`starter` → `checkpoints/01-prologue`

- Run `scripts/preflight.sh`, open `starter/` in IntelliJ IDEA or VS Code
- Watch 9 tests fail, then write `formatTime`, `parseTime`, `formatGap`, `averageSpeed`
- Run Peloton; optionally convert the legacy Java file and compare

**Done when** `./gradlew -q test` prints `✅ 9 tests passed`

???
Most first-hour problems are the IDE opening the repository's top folder instead of `starter/`. Each project folder is its own Gradle build. VS Code users: the Kotlin extension is about 1.1 GB because it bundles its language server, so the first open takes a while.

---

## Red first: `./gradlew -q test`

```text
RaceTimeTest > average speed is km per hour() FAILED
    kotlin.NotImplementedError: An operation is not implemented: compute an average speed
...
❌ 9 of 9 tests failed
```

- `TODO()` returns `Nothing`, so it fits any return type
- It compiles anywhere and throws when it runs

???
Ask: why does the starter compile at all when no function returns a value? Answer: `Nothing`. The failure order changes from run to run.

---

## Three traps, three real messages

| You wrote | The test said |
|---|---|
| `"$hours:$minutes:$seconds"` | `expected: <0:09:58> but was: <0:9:58>` |
| `parseTime` without `require` | `... but was java.lang.IndexOutOfBoundsException: Index 2 out of bounds for length 2` |
| `km / (seconds / 3600)` | `Expected <42.85> with absolute tolerance <0.01>, actual <45.625>.` |

???
Each one is a teaching moment in the lab. Let them hit at least one for real: reading a failure message is the skill.

---

<!-- .big -->
`Int / Int` is still an *Int*

???
15,332 / 3,600 is 4, not 4.26, so the speed came out as 45.625. Kotlin behaves like Java here. Divide by `3600.0`.

---

## Optional: convert the legacy Java

- IntelliJ IDEA: *Code › Convert Java File to Kotlin File* on `LegacyGapFormatter.java`
- VS Code: no converter in the extension; read IntelliJ's result on the lab page
- Look for: a class with a `companion object`, `if`/`return` chains, `String.format`
- Then delete `src/main/java`: still `✅ 9 tests passed`

???
The point isn't the converter; it's seeing what idiomatic Kotlin is by contrast. Converted code is a fine start for a migration and always needs tidying.

---

<!-- .break -->
## 🍌 Feed zone · 15 minutes

Back for null safety

---

<!-- .section -->
1.3 · Road book

## Null safety

Make "might be missing" part of the type.

---

<!-- .big -->
`String?` can be null. `String` *can't*.

???
Two riders have no nation; DNF riders have no time. In Java those nulls travel until an NPE. In Kotlin the compiler checks every use. Analogy: a parcel with a "might be empty" label.

---

<!-- .code -->
## Safe calls and the Elvis operator

```kotlin
println(riders[76]?.nation?.length)            // null
println(riders[13]?.nation?.length)            // 3
println(riders[999]?.name ?: "Unknown rider")  // Unknown rider

val nation = rider?.nation ?: "—"              // a plain String
```

???
These are real outputs. A map lookup can fail, so `riders[76]` is a `Rider?`. The Elvis operator is the spare wheel in the team car: used only when the first one has failed.

---

## Stop early with `?: return null`

```kotlin
fun parseRider(line: String): Rider? {
    val fields = line.split(",").map { it.trim() }
    val bib = fields[0].toIntOrNull() ?: return null
    return Rider(
        bib = bib,
        name = fields[1],
        team = fields[2],
        nation = fields[3].ifBlank { null },
        born = fields[4].toInt(),
    )
}
```

???
`"bib".toIntOrNull()` is null, so the header returns null. Past that line `bib` is an `Int`. `ifBlank { null }` turns a blank nation into a real null. Ask: why trim first? Because `" 7".toIntOrNull()` is null too.

---

## Smart casts

```kotlin
val time = when {
    result.time == null -> result.status ?: "?"
    place == 1 -> formatTime(result.time)
    else -> formatGap(result.time - winnerTime)
}
```

- After the null check, `result.time` is an `Int`
- Make `time` a `var`: `Smart cast to 'Int' is impossible, because 'time' is a mutable property that could be mutated concurrently.`

???
Commissaire analogy: the bike was checked at the start, no need to check it every lap, unless someone could swap it. One more reason to prefer val.

---

## `!!` versus `requireNotNull`

```kotlin
dnf.time!! + 1
requireNotNull(dnf.time) { "Bib ${dnf.bib} has no time" }
```

```text
Exception in thread "main" java.lang.NullPointerException
Exception in thread "main" java.lang.IllegalArgumentException: Bib 94 has no time
```

- The first says nothing; the second says what was missing

???
`!!` is a promise without a reason: the bare NPE null safety was meant to prevent. Every `!!` hides a question: should it be nullable? Is there a fallback? Should we return early? Or does broken data deserve a message?

---

<!-- .quiz -->
## `rider` is a `Rider?`. What type is `rider?.nation ?: "—"`?

- `String?`, because `nation` is nullable
- `String`, because `?:` replaces any null with `"—"` {correct}
- `Any`, because the two sides could differ

The safe call gives a `String?`; the Elvis operator removes the null.

---

<!-- .section -->
1.4 · Stage

## Flat Stage

Parse the real start list and results, without a single `!!`.

---

<!-- .lab -->
## Stage 2 · Flat Stage

`checkpoints/01-prologue` → `checkpoints/02-flat-stage`

- Model `Rider` and `StageResult` as data classes with nullable fields
- Write `parseRider`, `parseResult`, `readRiders`, `readResults`
- Print a stage's top ten with `./gradlew -q run --args="stage 4"`

**Done when** `./gradlew -q test` prints `✅ 18 tests passed` and Tom Ashdown's nation shows `—`

???
The most common mistake: `parseTime(fields[1])` for a DNF line, which throws `Expected h:mm:ss but got ''`. The fix is `ifBlank { null }?.let { parseTime(it) }`. CsvTest comes in at Step 5, once everything it needs compiles.

---

<!-- .code -->
## Stage 4, read from the files

```console
$ ./gradlew -q run --args="stage 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 4 · 72 riders
  1  Iñigo Sarasola       ESP  Smart Cast CC         4:11:47
  2  Mats Halvorsen       NOR  Coroutine Cycling       +0:08
  3  Andrés Quintanar     COL  Sealed Class Racing     +0:08
  4  Jonas Vermeulen      BEL  Extension Velo          +0:21
  5  Tom Ashdown          —    Data Class Racing       +2:13
...
   DNF  Kenji Moriyama
```

???
Point at the dash and the DNF line: both are nulls handled with `?:`, not with checks scattered through the code. `--args="stage x"` falls back to Stage 1, thanks to `toIntOrNull() ?: 1`.

---

<!-- .section -->
1.5 · Stage

## Intermediate Sprint

Let collections do the counting.

---

<!-- .lab -->
## Stage 3 · Intermediate Sprint

`checkpoints/02-flat-stage` → `checkpoints/03-intermediate-sprint`

- Read `stages.csv`; sketch six report functions with `TODO()`
- Fill them in with `filter`, `groupBy`, `sortedByDescending`, `minByOrNull`, `groupingBy`
- Add a `report` command and run `report 4` and `report 6`

**Done when** `./gradlew -q test` prints `✅ 26 tests passed` and `StageReport.kt` has no loops

???
The test file needs all six functions, so students write TODO stubs first, as the starter did on Stage 1: 7 of 26 fail, then the count drops function by function.

---

<!-- .chalk -->
## The functions that do the counting

- `filter { }` keeps what matches · `partition { }` splits in two
- `groupBy { }` buckets by key, in first-seen order
- `sortedByDescending(points)` · `sortedWith(compareBy…)`
- `maxBy` / `minBy` throw on empty · `…OrNull` returns `null`
- `groupingBy { }.eachCount()` counts per key
- `joinToString(" · ") { }` builds the text

???
All work on a List directly and return a new one: no stream(), no collect(). A trailing lambda goes after the parentheses; a one-parameter lambda calls it `it`. `topScorers(results, 3) { it.kom }` takes a function type, `(StageResult) -> Int`.

---

<!-- .code -->
## The report

```console
$ ./gradlew -q run --args="report 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📋 Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · MOUNTAIN
🥇 Winner          Iñigo Sarasola · 4:11:47 · 36.0 km/h
...
👥 Team of the day Flow Motion · 12:42:00
🔴 Lanterne rouge  Luca Vianello · +21:40
...
❌ Out             Kenji Moriyama (DNF)
```

???
The full report also has the groups on the road, sprint and mountain points and the top-10 nations. The lanterne rouge is the last rider still in the race.

---

<!-- .big -->
Passing tests prove only what the *tests* check

???
`lanterneRouge` written as `results.last()` passes all 26 tests, because the test uses Stage 2, where everyone finished. But `report 6` names Sergio Bastida, who is outside the time limit, and `report 4` stops with "Required value was null." Run the app, not just the tests.

---

<!-- .quiz -->
## `teamOfTheDay` returns `Pair<String, Int>?`. Why nullable?

- If no team has three finishers, `minByOrNull` has nothing to pick {correct}
- `Pair` is always nullable in Kotlin
- `groupBy` returns `null` for an empty list

The `OrNull` version turns "there isn't one" into `null`, and the caller handles it with `?.let`.

---

<!-- .takeaways -->
## Day 1 debrief

- **Kotlin compiles to ordinary JVM class files**, so it shares one build with Java
- **`val` first, types inferred, `if` and `when` produce values**
- **`String?` can be null, `String` can't**, and the compiler checks every use
- **`?.`, `?:` and `?: return null` replace null checks**; `requireNotNull` beats `!!`
- **Collection functions and lambdas replace loops**; pick the `OrNull` version when a list can be empty

---

<!-- .end -->
## See you on the <em>Rolling Hills</em>

Tomorrow: classes and types, the team presentation, the four jerseys, and testing Kotlin
