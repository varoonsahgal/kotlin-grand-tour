---
title: "Stage 4 · Team Presentation: Give the Race a Shape"
short: Team Presentation
number: "2.2"
day: 2
kind: lab
minutes: 120
summary: Replace Peloton's loose Ints and Strings with a RaceTime value class, a StageType enum, a sealed Outcome and a Race class, then watch the compiler find every place that has to change.
objectives:
  - Wrap race times in a value class that the compiler won't mix up with a bib number
  - Give each stage type its own label and points table with an enum
  - Model the four ways a stage can end as a sealed interface, checked by a `when` with no `else`
  - Rebuild `StageResult` on top of `Outcome` with computed properties
  - Load the whole race once with a companion-object factory, `Race.load()`
start: checkpoints/03-intermediate-sprint
solution: checkpoints/04-team-presentation
---

Before a Grand Tour starts, every team rides onto a stage in matching kit and the crowd learns who's who. Today Peloton's data gets the same treatment. Right now a race time is an `Int`, a stage type is a `String`, and a rider's status is a nullable `String` that should say `"DNF"`, `"DNS"` or `"OTL"`. Nothing stops you adding a bib number to a time or typing `"DFN"`. By the end of this stage those mistakes won't compile, `stage 4` will print the stage type, and adding a new kind of outcome will make the compiler point at every line that needs to know about it.

You'll use every idea from [Classes and types](lesson:classes-and-types). Keep it open in a tab.

## Step 1: A time that knows it's a time

Add this class to the end of `RaceTime.kt`, below the four functions that are already there (it uses `formatTime` and `parseTime`):

```kotlin title="RaceTime.kt"
/**
 * A race time or a gap, in whole seconds. At run time it's a plain Int: the wrapper costs nothing,
 * but the compiler won't let you mix it up with a bib number or a points total.
 */
@JvmInline
value class RaceTime(val seconds: Int) : Comparable<RaceTime> {
    operator fun plus(other: RaceTime) = RaceTime(seconds + other.seconds)
    operator fun minus(other: RaceTime) = RaceTime(seconds - other.seconds)
    override fun compareTo(other: RaceTime) = seconds.compareTo(other.seconds)
    override fun toString() = formatTime(seconds)

    companion object {
        val ZERO = RaceTime(0)
        fun parse(text: String) = RaceTime(parseTime(text))
    }
}
```

Each line earns its place. `operator fun plus` lets you write `a + b`. `Comparable` gives you `<`, `sorted()` and `minOf`. `toString` decides what a string template prints. The companion object holds `RaceTime.ZERO` and `RaceTime.parse("4:11:47")`, which you call on the class, like a Java static.

Try it. Add these three lines at the top of `main`, just under the `println` with the 🚴:

```kotlin title="Main.kt"
    val winner = RaceTime.parse("4:11:47")
    val chaser = winner + RaceTime(8)
    println("Winner $winner · chaser $chaser · gap ${chaser - winner} · faster: ${minOf(winner, chaser)}")
```

```console
$ ./gradlew -q run --args="stage 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Winner 4:11:47 · chaser 4:11:55 · gap 0:00:08 · faster: 4:11:47
🏁 Stage 4 · 72 riders
```

Now make the mistake the type exists to stop. Add `val oops = winner + 41` (41 is Iñigo Sarasola's bib) under the `val chaser` line and run again:

```console
$ ./gradlew -q run --args="stage 4"
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:9:25 Argument type mismatch: actual type is 'Int', but 'RaceTime' was expected.

FAILURE: Build failed with an exception.
```

<!-- screenshot: intellij-value-class-error · the red underline under 41 in "winner + 41" with the tooltip "Argument type mismatch: actual type is 'Int', but 'RaceTime' was expected." -->

Delete all four lines, then check that nothing else broke:

```console
$ ./gradlew -q test
✅ 26 tests passed
```

> [!KEY] A value class is a type for the compiler and a plain `Int` for the JVM
> `RaceTime` stops you adding a bib to a time, yet at run time it's stored as an `int`. You get the safety without paying for an extra object.

```quiz
? The gap printed as `0:00:08`, not `+0:08`. Why?
- `minus` loses the sign when it subtracts two times
- String templates always format numbers as `h:mm:ss`
+ A gap is still a `RaceTime`, and `RaceTime.toString` formats every value as `h:mm:ss`
> `toString` doesn't know whether a `RaceTime` is a total or a gap. That's why the result sheet keeps calling `formatGap(gap.seconds)` for gaps.
```

## Step 2: Stage types that carry their own data

A stage's type decides how it's shown and, from Stage 5, how many green-jersey points each finisher scores. Put both in an enum. In `Stage.kt`, replace the `Stage` class and `parseStage` with this, keeping the `package` and `import` lines at the top and `readStages` at the bottom for now:

```kotlin title="Stage.kt"
/** What kind of stage it is, and the points its first 15 finishers score toward the green jersey. */
enum class StageType(val label: String, val finishPoints: List<Int>) {
    FLAT("Flat", listOf(50, 30, 20, 18, 16, 14, 12, 10, 8, 7, 6, 5, 4, 3, 2)),
    HILLY("Hilly", listOf(30, 25, 22, 19, 17, 15, 13, 11, 9, 7, 6, 5, 4, 3, 2)),
    MOUNTAIN("Mountain", listOf(20, 17, 15, 13, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)),
    TIME_TRIAL("Time trial", listOf(20, 17, 15, 13, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1)),
    ;

    /** Points for finishing in [place] (1 = the winner). Outside the top 15 it's 0. */
    fun pointsFor(place: Int): Int = finishPoints.getOrElse(place - 1) { 0 }
}

data class Stage(
    val number: Int,
    val type: StageType,
    val start: String,
    val finish: String,
    val km: Double,
)

fun parseStage(line: String): Stage? {
    val fields = line.split(",").map { it.trim() }
    val number = fields[0].toIntOrNull() ?: return null
    return Stage(number, StageType.valueOf(fields[1]), fields[2], fields[3], fields[4].toDouble())
}
```

The semicolon after `TIME_TRIAL(...)` ends the list of constants; it's required when the enum has members after it. Run the report before you touch `Main.kt`:

```console
$ ./gradlew -q run --args="report 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📋 Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · MOUNTAIN
```

It still compiles, because a string template prints an enum constant's name. In `printReport`, change `${stage.type}` to `${stage.type.label}` and run it again:

```console
$ ./gradlew -q run --args="report 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📋 Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · Mountain
```

```quiz
? Someone types `SPRINT` as stage 5's type in `stages.csv`. What happens?
+ Peloton fails as it loads the stages, with `No enum constant dev.peloton.StageType.SPRINT`
- Stage 5 gets `null` as its type and the report prints "null"
- The compiler rejects the CSV file the next time you build
> `StageType.valueOf` throws an `IllegalArgumentException` for a name it doesn't know. With a `String` type, the typo would have travelled silently into every report.
```

## Step 3: One object for the whole race

Every command reads `riders.csv`, `stages.csv` and a results file on its own. Gather them into one class that's loaded once. Create `Race.kt`:

```kotlin title="Race.kt"
package dev.peloton

import java.io.File

/** Everything Peloton knows about the race: the route, the start list and every stage's results. */
class Race(
    val stages: List<Stage>,
    val riders: Map<Int, Rider>,
    private val results: Map<Int, List<StageResult>>,
) {
    fun stage(number: Int): Stage = stages.first { it.number == number }

    fun results(stage: Int): List<StageResult> = results[stage].orEmpty()

    fun rider(bib: Int): Rider? = riders[bib]

    fun nameOf(bib: Int): String = rider(bib)?.name ?: "Unknown rider #$bib"

    companion object {
        /** Reads stages.csv, riders.csv and results/stage-N.csv from [dir]. */
        fun load(dir: File = File("data")): Race {
            TODO("read the three kinds of file and build a Race")
        }
    }
}
```

The `val`s in the constructor are properties. `results` is `private`, so callers ask for one stage with `results(4)`: a property and a function can share a name.

> [!HINT] How do I build the map of results?
> Read the stages first. Then `stages.associate { stage -> stage.number to ... }` builds a `Map<Int, List<StageResult>>`, and `File(dir, "results/stage-${stage.number}.csv")` finds each file. `parseStage`, `parseRider` and `parseResult` already exist.

> [!ANSWER]
> ```kotlin title="Race.kt"
>         fun load(dir: File = File("data")): Race {
>             val stages = File(dir, "stages.csv").readLines().mapNotNull { parseStage(it) }
>             val riders = File(dir, "riders.csv").readLines().mapNotNull { parseRider(it) }
>             val results = stages.associate { stage ->
>                 stage.number to File(dir, "results/stage-${stage.number}.csv").readLines().mapNotNull { parseResult(it) }
>             }
>             return Race(stages, riders.associateBy { it.bib }, results)
>         }
> ```

Now point `Main.kt` at it. `main` loads the race once and passes it on; `printStage` gains the stage type in its heading:

```diff title="Main.kt"
+    val race = Race.load()
     val stage = args.getOrNull(1)?.toIntOrNull() ?: 1
     when (args.firstOrNull()) {
-        "stage" -> printStage(stage)
-        "report" -> printReport(stage)
+        "stage" -> printStage(race, stage)
+        "report" -> printReport(race, stage)
 ...
-fun printStage(stage: Int) {
-    val riders = readRiders().associateBy { it.bib }
-    val results = readResults(stage)
+fun printStage(race: Race, stageNumber: Int) {
+    val stage = race.stage(stageNumber)
+    val results = race.results(stageNumber)
 ...
-    println("🏁 Stage $stage · ${results.size} riders")
+    println("🏁 Stage ${stage.number} · ${stage.type.label} · ${results.size} riders")
 ...
-        println(resultLine(index + 1, result, riders[result.bib], winnerTime))
+        println(resultLine(index + 1, result, race.rider(result.bib), winnerTime))
 ...
-        println("   ${result.status}  ${riders[result.bib]?.name ?: "Unknown rider #${result.bib}"}")
+        println("   ${result.status}  ${race.nameOf(result.bib)}")
```

Do the same in `printReport`: take `race: Race, stageNumber: Int`, use `race.stage(...)`, `race.results(...)` and `race.nameOf(...)`, and pass `race.riders` to `teamOfTheDay` and `nationsInTop`. Leave `readRiders`, `readResults` and `readStages` in place for now: the old tests still call them.

```console
$ ./gradlew -q run --args="stage 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 4 · Mountain · 72 riders
  1  Iñigo Sarasola       ESP  Smart Cast CC         4:11:47
  2  Mats Halvorsen       NOR  Coroutine Cycling       +0:08
  3  Andrés Quintanar     COL  Sealed Class Racing     +0:08
...
   DNF  Kenji Moriyama
$ ./gradlew -q test
✅ 26 tests passed
```

```quiz
? Why is reading the files in `Race.load()`, in the companion object, better than reading them in `Race`'s constructor?
- Kotlin constructors aren't allowed to read files
+ The constructor stays "here are the parts", so a test can build a `Race` from lists, while `load` names the file reading
- Functions in a companion object run faster than constructors
> A companion-object factory is a named way in. `Race(stages, riders, results)` needs no files at all, and `Race.load()` says exactly what it does.
```

## Step 4: Four ways a stage can end

A rider's stage ends in one of four ways, and only some of them come with a time. Create `Outcome.kt`:

```kotlin title="Outcome.kt"
package dev.peloton

/** How a rider's stage ended. Every outcome is one of these four, and the compiler knows it. */
sealed interface Outcome {
    data class Finished(val time: RaceTime, val bonus: Int) : Outcome
    data class OutsideTimeLimit(val time: RaceTime) : Outcome
    data object DidNotFinish : Outcome
    data object DidNotStart : Outcome
}

/** A short label for result sheets. No `else` branch: add an outcome and this stops compiling. */
fun describe(outcome: Outcome): String = when (outcome) {
    is Outcome.Finished -> outcome.time.toString()
    is Outcome.OutsideTimeLimit -> "OTL"
    Outcome.DidNotFinish -> "DNF"
    Outcome.DidNotStart -> "DNS"
}
```

Outcomes that carry data are `data class`es; the two that don't are `data object`s, a single instance each. In `describe`, `is Outcome.Finished` smart-casts `outcome`, so you can read `outcome.time` on the right of the arrow. The objects need no `is`: there's only one of each. Run `./gradlew -q test` to check it compiles: still `✅ 26 tests passed`.

## Step 5: Rebuild `StageResult` on `Outcome`

Now the big change. A result no longer has a nullable time and a nullable status that must agree with each other: it has one `Outcome`. Replace `StageResult.kt`:

```kotlin title="StageResult.kt"
package dev.peloton

/** One line of a stage's results, in finishing order. */
data class StageResult(
    val bib: Int,
    val outcome: Outcome,
    val sprint: Int = 0,
    val kom: Int = 0,
) {
    /** The rider's time, if they crossed the line. */
    val time: RaceTime?
        get() = when (outcome) {
            is Outcome.Finished -> outcome.time
            is Outcome.OutsideTimeLimit -> outcome.time
            Outcome.DidNotFinish, Outcome.DidNotStart -> null
        }

    val bonus: Int
        get() = (outcome as? Outcome.Finished)?.bonus ?: 0

    /** True for a normal finish within the time limit. */
    val finished: Boolean
        get() = outcome is Outcome.Finished
}
```

`time`, `bonus` and `finished` are **computed properties**: a `get()` that runs on every read, with no field behind it. Callers still write `result.time`, but it can never disagree with `outcome`. In `Csv.kt`, replace the `return StageResult(...)` at the end of `parseResult` so it turns the status column into an `Outcome`:

```kotlin title="Csv.kt"
    val time = fields[1].ifBlank { null }?.let { RaceTime.parse(it) }
    val outcome = when (fields[5]) {
        "" -> Outcome.Finished(requireNotNull(time) { "Rider $bib finished without a time" }, bonus = fields[2].toInt())
        "OTL" -> Outcome.OutsideTimeLimit(requireNotNull(time) { "Rider $bib is OTL without a time" })
        "DNF" -> Outcome.DidNotFinish
        "DNS" -> Outcome.DidNotStart
        else -> error("Unknown status '${fields[5]}' for rider $bib")
    }
    return StageResult(bib, outcome, sprint = fields[3].toInt(), kom = fields[4].toInt())
```

This `when` needs its `else`: it's over a `String`, and a `String` can be anything. Now run the app and let the compiler write your to-do list:

```console
$ ./gradlew -q run --args="stage 4"
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:23:71 Argument type mismatch: actual type is 'RaceTime', but 'Int' was expected.
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:25:40 Unresolved reference 'status' on receiver of type 'StageResult'.
...
e: file:///…/src/main/kotlin/dev/peloton/Main.kt:37:27 Smart cast to 'RaceTime' is impossible, because 'time' is a property that has an open or custom getter.
...
e: file:///…/src/main/kotlin/dev/peloton/StageReport.kt:5:25 Unresolved reference 'status' on receiver of type 'StageResult'.
...
```

Mine listed 19 errors in two files (trimmed here). Each one is a place that used the old shape. Work down the list.

**`StageReport.kt`** needs two changes. `finishers` asks the result whether it finished, and the team time adds `RaceTime`s. `sum()` only knows numbers, so fold from `RaceTime.ZERO` with your `plus`:

```diff title="StageReport.kt"
-fun finishers(results: List<StageResult>): List<StageResult> =
-    results.filter { it.status == null }
+fun finishers(results: List<StageResult>): List<StageResult> = results.filter { it.finished }
 ...
-fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, Int>? =
+fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, RaceTime>? =
 ...
-        .mapValues { (_, teamResults) -> teamResults.mapNotNull { it.time }.sorted().take(3).sum() }
+        .mapValues { (_, teamResults) ->
+            teamResults.mapNotNull { it.time }.sorted().take(3).fold(RaceTime.ZERO) { sum, time -> sum + time }
+        }
```

`sorted()` works on a `List<RaceTime>` because `RaceTime` is `Comparable`.

**`Main.kt`** is mostly mechanical: wherever a time goes into `formatGap` or `averageSpeed`, pass `.seconds`; print a `RaceTime` directly instead of through `formatTime`; replace `status` with `finished` and `describe(result.outcome)`. The one that needs thought is the smart-cast error in `resultLine`. Read `result.time` once into a local `val`:

```kotlin title="Main.kt"
fun resultLine(place: Int, result: StageResult, rider: Rider?, winnerTime: RaceTime): String {
    val name = rider?.name ?: "Unknown rider"
    val nation = rider?.nation ?: "—"
    val team = rider?.team ?: ""
    val time = result.time
    val shown = when {
        time == null -> describe(result.outcome)
        place == 1 -> time.toString()
        else -> formatGap((time - winnerTime).seconds)
    }
    return "${place.toString().padStart(3)}  ${name.padEnd(20)} ${nation.padEnd(3)}  ${team.padEnd(20)} ${shown.padStart(8)}"
}
```

> [!ANSWER]
> The rest of the changes to `Main.kt`:
>
> ```diff title="Main.kt"
> -    for (result in results.filter { it.status != null }) {
> -        println("   ${result.status}  ${race.nameOf(result.bib)}")
> +    for (result in results.filterNot { it.finished }) {
> +        println("   ${describe(result.outcome).padEnd(4)} ${race.nameOf(result.bib)}")
>  ...
> -    println("🥇 Winner          ${name(winner)} · ${formatTime(winnerTime)} · ${"%.1f".format(Locale.ROOT, averageSpeed(stage.km, winnerTime))} km/h")
> +    println("🥇 Winner          ${name(winner)} · $winnerTime · ${"%.1f".format(Locale.ROOT, averageSpeed(stage.km, winnerTime.seconds))} km/h")
>  ...
> -        val gap = formatGap(requireNotNull(group.first().time) - winnerTime)
> -        "${group.size} at $gap"
> +        val gap = requireNotNull(group.first().time) - winnerTime
> +        "${group.size} at ${formatGap(gap.seconds)}"
>  ...
> -    teamOfTheDay(results, race.riders)?.let { (team, time) -> println("👥 Team of the day $team · ${formatTime(time)}") }
> +    teamOfTheDay(results, race.riders)?.let { (team, time) -> println("👥 Team of the day $team · $time") }
>  ...
> -        println("🔴 Lanterne rouge  ${name(last)} · ${formatGap(requireNotNull(last.time) - winnerTime)}")
> +        println("🔴 Lanterne rouge  ${name(last)} · ${formatGap((requireNotNull(last.time) - winnerTime).seconds)}")
>  ...
> -    val (_, out) = results.partition { it.status == null }
> -    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${it.status})" })
> +    val out = results.filterNot { it.finished }
> +    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${describe(it.outcome)})" })
> ```

Stage 6 has a rider outside the time limit. Check that `describe` labels him:

```console
$ ./gradlew -q run --args="stage 6"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 6 · Mountain · 70 riders
  1  Andrés Quintanar     COL  Sealed Class Racing   5:02:39
...
   OTL  Sergio Bastida
```

```quiz
? The compiler refused to smart-cast `result.time` after checking `result.time == null`, but accepts the local `val time = result.time`. Why?
- Value classes can never be smart-cast
+ `time` has a custom getter that runs on every read, so a second read might not match the null check
- Smart casts work inside `if` but not inside `when`
> A computed property is recomputed each time you read it, so the compiler can't promise two reads agree. A local `val` is read once and can't change, so checking it for `null` is enough.
```

Now the tests. The old `CsvTest` and `StageReportTest` build results the old way, so bring in the new versions along with the new `ModelTest`:

```console
$ cp ../04-team-presentation/src/test/kotlin/dev/peloton/ModelTest.kt src/test/kotlin/dev/peloton/
$ cp ../04-team-presentation/src/test/kotlin/dev/peloton/CsvTest.kt src/test/kotlin/dev/peloton/
$ cp ../04-team-presentation/src/test/kotlin/dev/peloton/StageReportTest.kt src/test/kotlin/dev/peloton/
```

Nothing calls `readRiders`, `readResults` or `readStages` any more. Delete them from `Csv.kt` and `Stage.kt`, with the `import java.io.File` lines they needed, and run the tests:

```console
$ ./gradlew -q test
✅ 32 tests passed
```

> [!KEY] Change the model, then let the compiler drive
> When you change a type, every place that relied on the old shape stops compiling. The error list is a complete to-do list; in a dynamically typed codebase you'd find those places one bug report at a time.

## Step 6: Break it on purpose

Race juries can disqualify a rider. See what Peloton thinks of that. Add one line to `Outcome`, under `DidNotStart`:

```kotlin title="Outcome.kt"
    data object Disqualified : Outcome
```

```console
$ ./gradlew -q test
e: file:///…/src/main/kotlin/dev/peloton/Outcome.kt:13:42 'when' expression must be exhaustive. Add the 'Disqualified' branch or an 'else' branch.
e: file:///…/src/main/kotlin/dev/peloton/StageResult.kt:12:17 'when' expression must be exhaustive. Add the 'Disqualified' branch or an 'else' branch.

FAILURE: Build failed with an exception.
```

The compiler found both `when`s that need an answer for the new case, and nothing else. In IntelliJ IDEA, put the caret on the red `when` and press {{key:show-intentions}}: **Add remaining branches** writes the missing branch for you. Remove the line again; the first KOM climb below does the job properly.

<!-- screenshot: intellij-when-exhaustive · the red underline on describe's when after adding Disqualified, with the "Add remaining branches" quick-fix open -->

> [!KEY] No `else` means the compiler is watching
> A `when` over a sealed type that names every case is checked again each time the type gains a case. An `else` branch switches that check off.

```quiz
? Suppose `describe` ended with `else -> "?"` instead of a branch for `DidNotStart`. What happens when you add `Disqualified`?
- The compiler still reports that the `when` must be exhaustive
- It doesn't compile, because `else` isn't allowed in a `when` over a sealed type
+ It compiles, and every disqualified rider is quietly shown as "?"
> An `else` branch matches every case, including ones that don't exist yet, so the compiler has nothing to warn you about. You'd find out from a confused reader of the result sheet.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 32 tests passed`
- [ ] `./gradlew -q run --args="stage 4"` prints `🏁 Stage 4 · Mountain · 72 riders`
- [ ] `./gradlew -q run --args="stage 6"` shows `OTL  Sergio Bastida`
- [ ] You've seen the compiler reject `winner + 41` and a fifth `Outcome` with no branches
- [ ] `readRiders`, `readResults` and `readStages` are gone: everything goes through `Race`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · No negative points
> A result with `sprint = -5` is a typo in the results file, not a penalty. Make `StageResult` refuse to exist with negative sprint or mountain points, and add this test to `ModelTest`. You're done when `./gradlew -q test` prints `✅ 33 tests passed`.
>
> ```kotlin title="ModelTest.kt"
>     @Test
>     fun `points can't be negative`() {
>         assertFailsWith<IllegalArgumentException> { StageResult(13, Outcome.DidNotStart, sprint = -5) }
>     }
> ```
>
> > [!HINT] Where does checking code go in a class with no constructor body?
> > A data class can have an `init` block. It runs every time an instance is created, including through `copy`.
>
> > [!HINT] Which function throws `IllegalArgumentException`?
> > `require(condition) { "message" }` throws `IllegalArgumentException` when the condition is false. Don't forget `import kotlin.test.assertFailsWith` in the test.
>
> > [!ANSWER]
> > ```kotlin title="StageResult.kt"
> > data class StageResult(
> >     val bib: Int,
> >     val outcome: Outcome,
> >     val sprint: Int = 0,
> >     val kom: Int = 0,
> > ) {
> >     init {
> >         require(sprint >= 0 && kom >= 0) { "Rider $bib has negative points: sprint $sprint, kom $kom" }
> >     }
> >     // time, bonus and finished as before
> > ```
> >
> > ```console
> > $ ./gradlew -q test
> > ✅ 33 tests passed
> > ```
> >
> > `copy` goes through the same constructor, so `result.copy(kom = -1)` fails too. It's the Kotlin version of a Java record's compact constructor.

> [!CHALLENGE] Cat 2 · Disqualified, for real
> Add `Outcome.Disqualified` and make Peloton read the status `DSQ`. A disqualified rider has no time, and the result sheet labels them `DSQ`. Add this test to `CsvTest`; you're done when `./gradlew -q test` prints `✅ 33 tests passed` (34 if you also did the Cat 3 climb).
>
> ```kotlin title="CsvTest.kt"
>     @Test
>     fun `a disqualified rider loses their time`() {
>         val result = parseResult("41,4:11:47,10,0,40,DSQ")
>         assertEquals(Outcome.Disqualified, result?.outcome)
>         assertNull(result?.time)
>         assertEquals("DSQ", describe(Outcome.Disqualified))
>     }
> ```
>
> > [!HINT] Let the compiler find the places
> > Add the `data object` first and build. You did this in Step 6: the errors name both places.
>
> > [!HINT] One place the compiler can't find
> > The `when (fields[5])` in `parseResult` has an `else`, so it compiles and throws `Unknown status 'DSQ'`. It needs a `"DSQ"` branch, added by hand.
>
> > [!ANSWER]
> > ```diff title="Outcome.kt"
> >      data object DidNotStart : Outcome
> > +    data object Disqualified : Outcome
> >  }
> >  ...
> >      Outcome.DidNotStart -> "DNS"
> > +    Outcome.Disqualified -> "DSQ"
> >  }
> > ```
> >
> > ```diff title="StageResult.kt"
> > -            Outcome.DidNotFinish, Outcome.DidNotStart -> null
> > +            Outcome.DidNotFinish, Outcome.DidNotStart, Outcome.Disqualified -> null
> > ```
> >
> > ```diff title="Csv.kt"
> >          "DNS" -> Outcome.DidNotStart
> > +        "DSQ" -> Outcome.Disqualified
> >          else -> error("Unknown status '${fields[5]}' for rider $bib")
> > ```
> >
> > ```console
> > $ ./gradlew -q test
> > ✅ 33 tests passed
> > ```
> >
> > Two of the three changes were found for you. The third hid behind an `else`, which is exactly why the `when`s over `Outcome` don't have one.

> [!TAKEAWAYS]
> - **A value class such as `RaceTime` gives a number its own type at no run-time cost**: the compiler rejects `winner + 41`, and the JVM still stores a plain `int`.
> - **An enum constant can carry data and behaviour**: `StageType.FLAT` knows its label and its points table, and `StageType.valueOf` rejects a stage type that doesn't exist.
> - **A sealed interface lists every case up front**, so a `when` over `Outcome` with no `else` stops compiling when a new outcome such as `Disqualified` appears.
> - **Computed properties keep derived data honest**: `StageResult.time` is worked out from `outcome` on every read, so the two can never disagree.
> - **A companion-object factory like `Race.load()` names the work it does**, while the constructor stays a plain list of parts that a test can fill in.
> - **After changing a type, the compiler's error list is your to-do list**: in Stage 4 it found 19 places in two files.

```quiz
? Why is `RaceTime` a value class rather than a `data class RaceTime(val seconds: Int)`?
- Data classes can't implement `Comparable`
+ A value class gives the same type safety without allocating an object for every time
- Only value classes can define operators such as `plus`
> Both would stop you mixing a time with a bib, and both can have operators and `Comparable`. The value class is stored as a plain `int` wherever it can be, which matters for thousands of results.

? `Outcome.DidNotFinish` is a `data object`, not a `data class`. Why?
- Objects are the only types allowed inside a sealed interface
- A `data class` must have at least two properties
+ It carries no data, so one shared instance is enough, and `==` and `toString` still behave well
> A `data object` is a single instance with a readable `toString` ("DidNotFinish"). There's nothing to tell one DNF apart from another, so there's no reason to create more than one.

? In `describe`, why does the `Finished` branch say `is Outcome.Finished` while the `DidNotFinish` branch has no `is`?
+ `Finished` is a class with many instances, so the branch checks the type (and smart-casts); `DidNotFinish` is a single object, so the branch compares with it
- `is` is only needed for the first branches of a `when`
- `DidNotFinish` can't be checked with `is` because it's a `data object`
> `is` tests the type, which also smart-casts `outcome` so you can read `outcome.time`. A bare object name compares by equality; `is Outcome.DidNotFinish` would also compile, but there's nothing to cast to.

? You change `StageResult.time` from an `Int?` to a `RaceTime?` and the build shows 19 errors. What's the best next step?
- Add `else` branches and `!!` until it compiles, then fix the logic
- Undo the change: 19 errors means the design is wrong
+ Work down the list: each error is a place that relied on the old type and needs a decision
> The errors are the full set of places affected by the change. Silencing them with `!!` or `else` throws away the safety you just added.
```
