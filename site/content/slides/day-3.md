---
day: 3
title: "The Mountains: Idiomatic Kotlin"
summary: Day 3 of the Kotlin Grand Tour. Extension functions, scope functions, lambdas with receivers and a route-book DSL, errors as values with a sealed Checked type, and Kotlin and Java calling each other.
---

<!-- .cover -->
# Kotlin <em>Grand Tour</em>

Day 3 · The Mountains: idiomatic Kotlin

The climbs that make Kotlin feel like Kotlin

???
Welcome back. Yesterday Peloton got a typed model and four jerseys. Today nothing new is added to the race itself: we make the code read like the race, make it survive bad input, and make it work with Java in both directions. By tonight `stages.csv` is gone and the press office's Java code is reading Peloton's results.

---

<!-- .chalk -->
## Today's route

- **3.1** Idiomatic Kotlin: extensions, scope functions, builders
- **3.2** Stage 6 · Route Book: the race route as a Kotlin DSL
- **3.3** Stage 7 · The Descent: bad input without crashing
- **3.4** Stage 8 · Neutral Service: Kotlin and Java, both ways

???
One briefing, three labs: about an hour of road book, then three stages of 90 to 110 minutes. Each lab starts from the previous solution folder: 05-the-jerseys, then 06, 07, and we finish on 08-neutral-service with 57 tests.

---

<!-- .section -->
3.1 · Road book

## Idiomatic Kotlin

Four tools that make code read like the domain.

---

## Extension functions

```kotlin
fun List<StageResult>.finishers(): List<StageResult> =
    filter { it.finished }

val Int.minutes: RaceTime get() = RaceTime(this * 60)
```

- Call it like a member: `race.results(4).finishers()`
- `this` is the receiver, so `filter` needs no prefix
- Extension properties have no backing field: always a getter
- `2.minutes + 13.seconds` is a `RaceTime` of 133 seconds

???
Analogy: a clip-on bike computer. It bolts to the handlebar and shows new numbers, but nobody opened the frame. Ask: where would this live in Java? A `StageResults` utility class with a static method. That's exactly what it compiles to, next slide.

---

## Static underneath: no monkey-patching

- `results.finishers()` compiles to `StageReportKt.finishers(results)`
- Chosen from the **declared** type at compile time
- A member with the same name always wins:

```text
This extension is shadowed by a member: 'fun toString(): String'
defined in 'dev.peloton.RaceTime'.
```

???
Demo in the scratch copy if there's time: `javap -cp build/classes/kotlin/main dev.peloton.StageReportKt` lists `public static final ... finishers(java.util.List<...>)`. The warning (wrapped here onto two lines) is what you get for `fun RaceTime.toString() = "shadowed"`; Gradle only shows warnings without `-q`.

---

<!-- .quiz -->
## `outcome` is declared as `Outcome` but holds an `Outcome.Finished`. Which extension does `outcome.label()` call?

- `Outcome.Finished.label()`, the object's real class
- `Outcome.label()`, from the declared type {correct}
- Neither: two extensions with the same name don't compile

Extensions are static calls, so the compiler picks them from the type it can see. Only members are dispatched at run time.

---

## The five scope functions

| Function | Inside | Returns | Reach for it when |
|---|---|---|---|
| `let` | `it` | block result | after `?.` |
| `run` | `this` | block result | computing from one object |
| `with(x)` | `this` | block result | the same, object passed in |
| `apply` | `this` | the object | setting up a builder |
| `also` | `it` | the object | a side effect, such as logging |

???
Analogy: hand your bike to a mechanic. Either you get the bike back, adjusted (`apply`, `also`), or you get an answer about it (`let`, `run`, `with`). Peloton's real uses: `fields[1].ifBlank { null }?.let { RaceTime.parse(it) }` in Csv.kt and `StageBuilder(number, type).apply(build).build()` in RouteBook.kt.

---

<!-- .big -->
Pick a scope function by what you want *back*

???
The object itself: `apply` to configure, `also` for a side effect. A new result: `let` after `?.`, otherwise `run` or `with`. And if you have to stop and work out what `it` means, use a named variable instead.

---

<!-- .split -->
## Lambdas with receivers

```kotlin
// a plain lambda: the builder is `it`
(StageBuilder) -> Unit
{ it.km = 151.2 }
```

|||

```kotlin
// a lambda with a receiver: it's `this`
StageBuilder.() -> Unit
{ km = 151.2 }
```

???
Analogy: standing in the team's workshop, every tool on the wall is in reach without saying whose it is. `apply` takes a `T.() -> Unit`; so do `buildString` (receiver: a `StringBuilder`) and `buildList` (a `MutableList`). Same trick, three places.

---

<!-- .code -->
## `buildString` draws the profile

```kotlin
fun profile(stage: Stage, width: Int = 60): String = buildString {
    val road = CharArray(width) { '─' }
    fun column(km: Double) = (km / stage.km * (width - 1)).roundToInt()
    stage.sprintsAtKm.forEach { road[column(it)] = 'S' }
    stage.climbs.forEach { road[column(it.atKm)] = '▲' }
    appendLine("   ${road.concatToString()}")
    // … plus a heading and one line per climb and sprint
}
```

???
`appendLine` has no prefix because the receiver is the StringBuilder, and `buildString` returns the finished String. Point at the local function `column`: Kotlin lets you declare functions inside functions. The real Profile.kt also prints a heading line first.

---

<!-- .code -->
## A type-safe builder

```kotlin
fun routeBook(race: String, build: RouteBookBuilder.() -> Unit): RouteBook =
    RouteBookBuilder(race).apply(build).build()

val kotlinIslandGrandTour = routeBook("Kotlin Island Grand Tour 2026") {
    stage(4, MOUNTAIN) {
        start = "Granite Ridge"
        finish = "Mount Bytecode"
        km = 151.2
        climb("Mount Bytecode", HC, atKm = 151.2)
    }
}
```

???
Three parts: a function that takes a lambda with a receiver, a builder whose members are the words, and a `build()` that validates with `check`. It looks like a config file, but it's ordinary Kotlin: completion, type checking, refactoring all work. (Slide trimmed: the real route has seven stages, and stage 4 also has a sprint and a Cat 1 climb.)

---

## `@DslMarker` fences the builders

```kotlin
@DslMarker
annotation class RouteDsl

@RouteDsl class RouteBookBuilder(…)
@RouteDsl class StageBuilder(…)
```

- Without it, `stage(…)` inside a stage block goes to the outer builder
- With it: *"cannot be called in this context with an implicit receiver"*
- Really mean it? `this@routeBook.stage(…)`

???
Analogy: team radio channels. Without the marker, the rider on the stage channel can still talk on the route channel without noticing. The marker mutes the outer channel unless you call it by name. In the lab, students nest stage 7 inside stage 6 and see both the runtime failure and, with the marker, the compile error on line 57.

---

<!-- .section -->
3.2 · Stage

## Route Book

The race route moves from a CSV file into Kotlin.

---

<!-- .lab -->
## Stage 6 · Route Book

`checkpoints/05-the-jerseys` → `checkpoints/06-route-book`

- Turn the stage-report helpers into extensions; add `asGap`, `Int.seconds`, `Int.minutes`
- Build `routeBook { stage(…) { … } }` with validations in `build()`
- Retire `stages.csv`, fence the builders with `@DslMarker`, draw `profile 4`

**Done when** `./gradlew -q test` prints `✅ 46 tests passed`

???
Seven steps. Step 1's compile error is a good one to read aloud: "receiver type mismatch. Actual receiver type is 'StageReportTest'". It means the old call style is looking for a list receiver and only finds the test class. Students copy KotlinIslandGrandTour.kt from the solution, because the climbs and sprints are new data.

---

<!-- .code -->
## What students see at the end

```console
$ ./gradlew -q run --args="profile 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🗺️  Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · Mountain
   ────────────────────────S─────────────▲────────────────────▲
   ▲ km  97.5  Col des Lambdas (Cat 1)
   ▲ km 151.2  Mount Bytecode (HC) · summit finish
   S km  61.0  intermediate sprint
```

???
The sprint at km 61, Col des Lambdas at 97.5, and the summit finish at 151.2, which is why the last ▲ sits at the very end of the road. `route` lists all seven stages, 996.2 km in total. Ask: what happens if someone types a sprint at km 196 on a 182.5 km stage? The `check` in `build()` throws before Peloton prints a line.

---

<!-- .break -->
## 🍌 Feed zone · 15 minutes

Back for the descent

---

<!-- .section -->
3.3 · Stage

## The Descent

Handle bad input without crashing.

---

<!-- .chalk -->
## Ask who will act on the failure

- **A bug or a broken environment** → throw: `require`, `check`, `error`
- **"No answer" is enough** → return `null`: `RaceTime.parseOrNull`
- **The caller needs the reasons** → return a sealed result: `Checked`

???
This is the one rule to leave on the whiteboard all afternoon. A missing file is still an exception (`FileNotFoundException`): nothing a checker returns could describe it. A time that isn't a time, when you only need yes or no, is `null`. The jury, who must fix six mistakes in one file, gets a `Checked.Invalid` with every problem and its line number.

---

<!-- .code -->
## One failure type fits every result

```kotlin
sealed interface Checked<out T> {
    data class Valid<T>(val value: T) : Checked<T>
    data class Invalid(val problems: List<Problem>) : Checked<Nothing>
}
```

- `Nothing` is a subtype of every type
- `out T` passes that on: `Invalid` is a `Checked<StageResult>`, a `Checked<Rider>`…
- Remove `out` and the test fails to compile: *"Initializer type mismatch"*

???
`Problem` is a sealed interface with eight data classes, each with a line number and a message. Rich errors, error types built into the language, are being explored by the Kotlin team, but nothing has shipped in 2.5.0 and there's no flag, so a sealed type is how you model errors as values today.

---

<!-- .lab -->
## Stage 7 · The Descent

`checkpoints/06-route-book` → `checkpoints/07-descent`

- Test first: `parseTime("4:61:05")` returns 18065; fix it with `require`
- `RaceTime.parseOrNull` with `runCatching`; a sealed `Problem`; `Checked<out T>`
- `checkLine` and `checkResults` collect every problem; a `validate` command

**Done when** `./gradlew -q test` prints `✅ 52 tests passed`

???
Students write the first four tests themselves, then replace the file with the solution's CheckedTest.kt in Step 5, which adds the two that read the jury files. They also copy data/inbox from the solution. checkLine is the step worth thinking through: it has two hints and an answer fold.

---

<!-- .code -->
## Six mistakes, one run

```console
$ ./gradlew -q run --args="validate data/inbox/stage-5-jury.csv"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
❌ data/inbox/stage-5-jury.csv · 6 problems
   line 5   bib 999 is not on the start list
   line 6   '4:2x:05' is not a time (h:mm:ss)
   line 7   bib 13 already appears on line 3
   line 8   bonus can't be negative (-4)
   line 9   unknown status 'DSQ' (expected DNF, DNS or OTL)
   line 10  expected 6 fields but found 2
```

???
Compare with the old parser, which threw on line 5 and never read the rest. The stage 3 jury file validates and shows one change: Emil Sandvik relegated in the sprint, losing his bonus and his sprint points.

---

<!-- .quiz -->
## A caller only needs to know whether a text field holds a valid time. Which style fits?

- A sealed result with one subclass per kind of bad time
- `RaceTime.parseOrNull`, returning `null` {correct}
- Let `parse` throw and catch the exception at the caller

"Not a time" needs no explanation here, and the compiler makes the caller handle the `null`.

---

<!-- .section -->
3.4 · Stage

## Neutral Service

Kotlin and Java, both ways.

---

<!-- .split -->
## Java to Kotlin: platform types

```kotlin
Files.readAllLines(log)
  .map { TransponderLog.parseLine(it) }
  .filter { it.isFinish(stage.km) }
```

- Compiles: `parseLine` returns `TransponderReading!`
- Runs: `NullPointerException` on the first line, a comment

|||

```java
@NullMarked
public class TransponderLog {
    public static @Nullable
    TransponderReading parseLine(
        String line)
```

- Now: *"Unsafe call on receiver of nullable type 'TransponderReading?'"*
- Fix: `TransponderLog.readAll(log)`

???
A platform type is Kotlin saying "I don't know": you may treat it as nullable or not, and the compiler checks neither. JSpecify (1.0.0, one dependency) labels the parcel. Same code, same mistake: first a crash, then a compile error. The cross-check then finds 70 of 71 finish times matching and one 2-second disagreement for Jonas Vermeulen.

---

## Kotlin to Java: three doors

| Java's error | Kotlin feature | The door |
|---|---|---|
| `cannot find symbol` `Classifications` | file class `ClassificationsKt` | `@file:JvmName` |
| `argument lists differ in length` | default arguments | `@JvmOverloads` |
| `cannot find symbol` `getTime()` | value class `RaceTime` | `@JvmExposeBoxed` |

???
Students paste PressOffice.java and get four javac errors, then remove them one annotation at a time. `@JvmOverloads` drops parameters from the end only. `@JvmExposeBoxed` is experimental in 2.5, so it needs `@OptIn(ExperimentalStdlibApi::class)`; without it the build says "This declaration needs opt-in".

---

<!-- .code -->
## Name mangling, seen with `javap`

```console
$ javap -cp build/classes/kotlin/main dev.peloton.TimeStanding
Compiled from "Classifications.kt"
public final class dev.peloton.TimeStanding {
  …
  public final dev.peloton.Rider getRider();
  public final int getTime-o3Zzp0U();
  public final dev.peloton.RaceTime getTime();
  …
```

???
This is after `@JvmExposeBoxed`. Before it, only the mangled `int getTime-o3Zzp0U()` existed. At run time a RaceTime is a plain int; the hash keeps signatures from clashing, and the dash, illegal in Java identifiers, keeps Java out. Kotlin code still calls the mangled getter, so the value class stays free.

---

<!-- .lab -->
## Stage 8 · Neutral Service

`checkpoints/07-descent` → `checkpoints/08-neutral-service`

- Bring in the Java transponder reader; crash with an NPE, then fix it with JSpecify
- Run `transponder 4`: 70 of 71 finish times match
- Let Java's `PressOffice` call Peloton: `@file:JvmName`, `@JvmOverloads`, `@JvmExposeBoxed`

**Done when** `./gradlew -q test` prints `✅ 57 tests passed`

???
Students first remove the JSpecify annotations from the copied TransponderLog.java, so they can see the crash; in Step 3 they copy the file again. A Probe.kt with a deliberate type mismatch shows the platform type `TransponderReading!` in the compiler's own words. The release: "Andrés Quintanar wins in 24:48:21, 1 s ahead of Mats Halvorsen."

---

<!-- .quiz -->
## With `@JvmOverloads`, which call can Java make?

- `generalClassification(race, false)`, skipping `afterStage`
- `generalClassification(race, 4)` {correct}
- Any combination of the three parameters

`@JvmOverloads` drops default parameters from the end only: `(race)`, `(race, afterStage)` and the full signature.

---

<!-- .takeaways -->
## Day 3 debrief

- **Extensions are static calls with a nicer call site**: no monkey-patching
- **Pick a scope function by what you want back**: the object, or the block's result
- **A DSL is a function, a builder and a lambda with a receiver**; `@DslMarker` fences it
- **Throw for bugs, return `null` when no reason is needed, return a sealed result when it is**
- **Annotate Java with JSpecify**, and give Java doors into Kotlin with `@Jvm…` annotations

---

<!-- .end -->
## See you at the <em>Time Trial</em>

Tomorrow: coroutines, time checks, Flow and a live race
