---
title: "Stage 3 · Intermediate Sprint: Let Collections Do the Counting"
short: Intermediate Sprint
number: "1.5"
day: 1
kind: lab
minutes: 105
summary: Build a stage report from the results with filter, groupBy, sortedByDescending, minByOrNull, groupingBy and partition, passing lambdas instead of writing loops.
objectives:
  - Filter, group, sort and count lists with Kotlin's collection functions and lambdas
  - Write a function that takes a function type as a parameter, and call it with a trailing lambda
  - Choose the OrNull version of a function when a list can be empty
  - Destructure pairs, map entries and the result of partition
start: checkpoints/02-flat-stage
solution: checkpoints/03-intermediate-sprint
---

The intermediate sprint is where the race gets counted: who's in front, who scored, who's out. In this stage Peloton learns to count too. You'll add a `report` command that prints a stage's route, winner, groups on the road, team of the day, lanterne rouge (the last rider still in the race), top scorers, nations and riders out, and you won't write a single loop. Kotlin's collection functions take a **lambda**, a block of code in braces passed like a value, and do the looping for you.

## Step 1: Read the stages

Open the `checkpoints/02-flat-stage` folder. The report's first line needs the route, which lives in `data/stages.csv`:

```csv title="data/stages.csv"
number,type,start,finish,km
1,TIME_TRIAL,Kotlin Harbour,Kotlin Harbour,8.4
2,FLAT,Kotlin Harbour,Lighthouse Point,182.5
4,MOUNTAIN,Granite Ridge,Mount Bytecode,151.2
```

(Trimmed: the file lists all seven stages.) Create `Stage.kt` with a data class `Stage(number: Int, type: String, start: String, finish: String, km: Double)`, a `parseStage(line: String): Stage?` and a `readStages(): List<Stage>`. It's the pattern from Stage 2, so try it without looking.

> [!ANSWER]
> ```kotlin title="Stage.kt"
> package dev.peloton
>
> import java.io.File
>
> /** One line of stages.csv. [type] is FLAT, HILLY, MOUNTAIN or TIME_TRIAL. */
> data class Stage(
>     val number: Int,
>     val type: String,
>     val start: String,
>     val finish: String,
>     val km: Double,
> )
>
> fun parseStage(line: String): Stage? {
>     val fields = line.split(",").map { it.trim() }
>     val number = fields[0].toIntOrNull() ?: return null
>     return Stage(number, fields[1], fields[2], fields[3], fields[4].toDouble())
> }
>
> fun readStages(): List<Stage> = File("data/stages.csv").readLines().mapNotNull { parseStage(it) }
> ```

```console
$ ./gradlew -q test
✅ 18 tests passed
```

## Step 2: Sketch the report and bring in the tests

The test file for this stage calls six report functions, so it can't compile until they all exist. Do what the starter did on Stage 1: write the signatures with `TODO()` bodies first. Create `StageReport.kt`:

```kotlin title="StageReport.kt"
package dev.peloton

/** Riders who crossed the line within the time limit, in finishing order. */
fun finishers(results: List<StageResult>): List<StageResult> = TODO("finishers")

/** Riders who finished together share a time: one group per distinct time, front group first. */
fun groupsOnTheRoad(results: List<StageResult>): List<List<StageResult>> = TODO("groups on the road")

/**
 * The team of the day: the lowest sum of each team's three best times.
 * Teams with fewer than three finishers can't win it.
 */
fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, Int>? = TODO("team of the day")

/** The last rider to finish within the time limit: in cycling, the "lanterne rouge". */
fun lanterneRouge(results: List<StageResult>): StageResult? = TODO("lanterne rouge")

/** The riders who scored, best first. [points] picks which points to count. */
fun topScorers(results: List<StageResult>, count: Int, points: (StageResult) -> Int): List<StageResult> =
    TODO("top scorers")

/** How many riders of each nation finished in the top [count], most first. Blank nations count as "—". */
fun nationsInTop(results: List<StageResult>, riders: Map<Int, Rider>, count: Int): List<Pair<String, Int>> =
    TODO("nations in the top")
```

`Pair<String, Int>` is Kotlin's built-in pair of two values; `"Lambda Velo" to 12` creates one. `(StageResult) -> Int` is a **function type**: "a function that takes a `StageResult` and returns an `Int`". Now bring in the tests:

```console
$ cp ../03-intermediate-sprint/src/test/kotlin/dev/peloton/StageReportTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
StageReportTest > nations in the top 10 count blank nations as a dash() FAILED
    kotlin.NotImplementedError: An operation is not implemented: nations in the top
...
❌ 7 of 26 tests failed
```

The eighth new test, `the race has seven stages`, already passes thanks to Step 1. The other seven are your route for this stage.

<!-- screenshot: intellij-stagereport-red · IntelliJ IDEA's Run tool window after running StageReportTest: seven tests red with NotImplementedError, the seven-stages test green -->

## Step 3: Finishers and the lanterne rouge

A finisher is a result with no status. `filter` keeps the elements for which a lambda returns `true`:

```kotlin title="StageReport.kt"
fun finishers(results: List<StageResult>): List<StageResult> =
    results.filter { it.status == null }
```

Three Kotlin habits are in that one line. When a lambda is a function's last argument, it goes after the parentheses, and empty parentheses can be dropped: that's a **trailing lambda**. A lambda with one parameter can call it `it`. And `filter` works on the list directly and returns a new `List`, with no `stream()` or `collect()`. The Java version is `results.stream().filter(r -> r.status() == null).toList()`.

The lanterne rouge is the last finisher. A list can be empty, so use the version that says so in its type:

```kotlin title="StageReport.kt"
fun lanterneRouge(results: List<StageResult>): StageResult? = finishers(results).lastOrNull()
```

```console
$ ./gradlew -q test
...
❌ 5 of 26 tests failed
```

> [!WARNING]
> The lanterne rouge test uses Stage 2, where every rider finished, so `results.last()` passes it too. It's still wrong: Step 8 shows what it does on Stage 6.

```quiz
? `finishers(results)` returns a new list. What happens to `results`?
- `filter` removes the riders who are out from `results`
- `results` becomes empty, because `filter` moves the elements
+ Nothing: `results` is a read-only `List`, and `filter` builds a new list
> Kotlin's `List` is read-only, and collection functions such as `filter` return a new list, leaving the original as it was. That's why you can call `finishers(results)` in several functions safely.
```

## Step 4: Groups on the road

Riders who finish together get the same time, so each distinct time is one group. `groupBy` sorts the finishers into buckets, the way a commissaire sorts riders into bunches at the line:

```kotlin title="StageReport.kt"
fun groupsOnTheRoad(results: List<StageResult>): List<List<StageResult>> =
    finishers(results).groupBy { it.time }.values.toList()
```

`groupBy` returns a `Map` from each key (here, a time) to the list of elements with that key. On the first six results of Stage 4, mapped to bibs to keep it short, it gave:

```text
{15107=[41], 15115=[1, 31], 15128=[61], 15240=[76, 52]}
```

The keys come out in the order they were first seen, and the results are in finishing order, so the front group is first. `.values.toList()` drops the keys and keeps the groups.

```console
$ ./gradlew -q test
...
❌ 3 of 26 tests failed
```

> [!KEY] `groupBy` keeps the order you gave it
> `groupBy` returns a map whose keys appear in the order they were first met. Group a list that's already in finishing order and the groups are in finishing order too.

```quiz
? Stage 1 is a time trial, where riders start one at a time. Why does `groupsOnTheRoad` find 44 groups there but only 3 on Stage 2?
+ In a time trial almost every rider has a different time, so most groups hold one rider; on the flat stage the bunch finished together
- `groupBy` limits the number of groups on a flat stage
- Stage 2 has fewer finishers than Stage 1
> `groupBy { it.time }` makes one group per distinct time. On a flat stage 64 riders shared the winner's time, so a handful of times covers everyone.
```

## Step 5: Top scorers, with a function as a parameter

The report needs the top three in sprint points and the top three in mountain points. That's one function with a parameter that says *which* points to count:

```kotlin title="StageReport.kt"
fun topScorers(results: List<StageResult>, count: Int, points: (StageResult) -> Int): List<StageResult> =
    results.filter { points(it) > 0 }.sortedByDescending(points).take(count)
```

`points(it)` calls the function you were given. `sortedByDescending(points)` passes it on unchanged, since it already has the shape `sortedByDescending` wants. Callers pass a trailing lambda: `topScorers(results, 3) { it.kom }`. Sort the wrong way, with `sortedBy`, and the test shows you the three lowest scorers:

```text
StageReportTest > top scorers are sorted by the points you choose() FAILED
    org.opentest4j.AssertionFailedError: expected: <[41, 52, 1]> but was: <[61, 45, 31]>
```

Kotlin's sorts are **stable**: riders with equal points keep their finishing order. To sort by several keys, `sortedWith(compareBy(...).thenBy(...))` builds the comparison; the Cat 2 climb uses it.

```console
$ ./gradlew -q test
...
❌ 2 of 26 tests failed
```

```quiz
? Why does `topScorers` take `points: (StageResult) -> Int` instead of a `String` such as `"kom"`?
- Kotlin can't compare strings inside a lambda
+ The caller passes the code that picks the points, so the compiler checks it, and any rule works without changing `topScorers`
- A function type runs faster than a `when` on a string
> `{ it.kom }` and `{ it.sprint }` are checked by the compiler, so a typo fails the build instead of returning nothing. A caller could even pass `{ it.sprint + it.kom }`.
```

## Step 6: Team of the day

The team of the day has the lowest sum of its three best times, and a team needs three finishers to count. This is a chain: each line takes the previous result and transforms it.

```kotlin title="StageReport.kt"
fun teamOfTheDay(results: List<StageResult>, riders: Map<Int, Rider>): Pair<String, Int>? =
    finishers(results)
        .groupBy { riders[it.bib]?.team ?: "Unknown team" }
        .filterValues { it.size >= 3 }
        .mapValues { (_, teamResults) -> teamResults.mapNotNull { it.time }.sorted().take(3).sum() }
        .minByOrNull { it.value }
        ?.toPair()
```

Read it line by line:

1. `groupBy` makes a map from each team to its finishers.
2. `filterValues` keeps the teams with at least three.
3. `mapValues` replaces each team's list with the sum of its three best times. `(_, teamResults)` **destructures** the map entry into its key and value, and `_` skips the key you don't need.
4. `minByOrNull` picks the entry with the smallest sum, as a `Map.Entry?`.
5. `?.toPair()` turns that entry into a `Pair`, when there is one.

The `OrNull` matters. `maxBy` and `minBy` throw on an empty collection, while `maxByOrNull` and `minByOrNull` return `null`. On Stage 4's results, `maxBy { it.kom }` gave bib 41 with 40 mountain points; on an empty list, `maxBy` threw a bare `java.util.NoSuchElementException` and `maxByOrNull` gave `null`.

```console
$ ./gradlew -q test
...
❌ 1 of 26 tests failed
```

> [!KEY] Reach for the `OrNull` version when a list can be empty
> `first`, `last`, `maxBy` and `minBy` throw on an empty list; `firstOrNull`, `lastOrNull`, `maxByOrNull` and `minByOrNull` return `null`. The nullable return type makes the caller handle "there isn't one".

## Step 7: Nations in the top ten

The last function counts nations in the top ten, with a dash for a blank nation. `groupingBy { ... }.eachCount()` counts elements per key without building the lists:

```kotlin title="StageReport.kt"
fun nationsInTop(results: List<StageResult>, riders: Map<Int, Rider>, count: Int): List<Pair<String, Int>> =
    finishers(results).take(count)
        .groupingBy { riders[it.bib]?.nation ?: "—" }
        .eachCount()
        .toList()
        .sortedByDescending { it.second }
```

`eachCount()` returns a `Map<String, Int>`, `toList()` turns it into a list of pairs, and `it.second` is a pair's second value. Forget the `?: "—"` and the compiler notices that a nation could be `null`, which the return type doesn't allow:

```text
e: …/src/main/kotlin/dev/peloton/StageReport.kt:32:5 Return type mismatch: expected 'List<Pair<String, Int>>', actual 'List<Pair<String?, Int>>'.
```

With the dash in place:

```console
$ ./gradlew -q test
✅ 26 tests passed
```

```quiz
? The compiler rejected `groupingBy { riders[it.bib]?.nation }` because of the return type. Why did the key become `String?`?
- `groupingBy` always makes its keys nullable
- `eachCount` turns missing keys into `null`
+ `riders[it.bib]` is a `Rider?` and `nation` is a `String?`, so the safe-call chain is a `String?` unless `?:` replaces the null
> The compiler tracks nullability through the lambda and into the generic type, so a nullable key turns into `List<Pair<String?, Int>>`. The Elvis operator gives every rider a real key, `"—"` when the nation is missing.
```

## Step 8: The report command

Now wire it up. In `Main.kt`, add `import java.util.Locale` under the `package` line, and make `main` read the stage number once and offer a second command:

```kotlin title="Main.kt"
fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    val stage = args.getOrNull(1)?.toIntOrNull() ?: 1
    when (args.firstOrNull()) {
        "stage" -> printStage(stage)
        "report" -> printReport(stage)
        else -> println("Usage: stage <number> | report <number>")
    }
}
```

Then add `printReport` at the end of the file. Most of it is formatting:

```kotlin title="Main.kt"
fun printReport(stageNumber: Int) {
    val stage = readStages().first { it.number == stageNumber }
    val riders = readRiders().associateBy { it.bib }
    val results = readResults(stageNumber)
    fun name(result: StageResult) = riders[result.bib]?.name ?: "Unknown rider #${result.bib}"

    val winner = results.first()
    val winnerTime = requireNotNull(winner.time)
    println("📋 Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type}")
    println("🥇 Winner          ${name(winner)} · ${formatTime(winnerTime)} · ${"%.1f".format(Locale.ROOT, averageSpeed(stage.km, winnerTime))} km/h")

    val groups = groupsOnTheRoad(results)
    println("🚴 Groups          ${groups.size}: " + groups.take(5).joinToString(" · ") { group ->
        val gap = formatGap(requireNotNull(group.first().time) - winnerTime)
        "${group.size} at $gap"
    } + if (groups.size > 5) " …" else "")

    teamOfTheDay(results, riders)?.let { (team, time) -> println("👥 Team of the day $team · ${formatTime(time)}") }
    lanterneRouge(results)?.let { last ->
        println("🔴 Lanterne rouge  ${name(last)} · ${formatGap(requireNotNull(last.time) - winnerTime)}")
    }

    val sprinters = topScorers(results, 3) { it.sprint }
    if (sprinters.isNotEmpty()) println("🟢 Sprint points   " + sprinters.joinToString(" · ") { "${name(it)} ${it.sprint}" })
    val climbers = topScorers(results, 3) { it.kom }
    if (climbers.isNotEmpty()) println("⛰️  Mountain points " + climbers.joinToString(" · ") { "${name(it)} ${it.kom}" })

    println("🌍 Top-10 nations  " + nationsInTop(results, riders, 10).joinToString(" · ") { (nation, count) -> "$nation $count" })
    val (_, out) = results.partition { it.status == null }
    if (out.isNotEmpty()) println("❌ Out             " + out.joinToString(" · ") { "${name(it)} (${it.status})" })
}
```

Four things in it are new:

- `fun name(...)` is a **local function**: declared inside `printReport`, visible only there.
- `?.let { (team, time) -> ... }` runs only when there is a team of the day, and destructures the `Pair` into two values.
- `joinToString(" · ") { ... }` turns each element into text with a lambda and joins the pieces, the job Java's `Collectors.joining` does.
- `partition` splits a list in two, the elements that match and the rest, and `val (_, out)` keeps only the second.

Run it:

```console
$ ./gradlew -q run --args="report 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📋 Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · MOUNTAIN
🥇 Winner          Iñigo Sarasola · 4:11:47 · 36.0 km/h
🚴 Groups          6: 1 at s.t. · 2 at +0:08 · 1 at +0:21 · 10 at +2:13 · 24 at +8:48 …
👥 Team of the day Flow Motion · 12:42:00
🔴 Lanterne rouge  Luca Vianello · +21:40
🟢 Sprint points   Felix Brandauer 20 · Pablo Etxeberria 17 · Dario Mancuso 15
⛰️  Mountain points Iñigo Sarasola 40 · Dario Mancuso 25 · Mats Halvorsen 20
🌍 Top-10 nations  ESP 1 · NOR 1 · COL 1 · BEL 1 · — 1 · ITA 1 · MEX 1 · FRA 1 · JPN 1 · ERI 1
❌ Out             Kenji Moriyama (DNF)
```

(In VS Code, run **Peloton: run** and type `report 4`; in IntelliJ IDEA, change the run configuration's program arguments.) Now try Stage 6, where one rider finished outside the time limit:

```console
$ ./gradlew -q run --args="report 6"
...
🔴 Lanterne rouge  Ward Claeys · +24:22
...
❌ Out             Sergio Bastida (OTL)
```


Remember the warning in Step 3? With `lanterneRouge` written as `results.last()`, all 26 tests still pass, but `report 6` prints `🔴 Lanterne rouge  Sergio Bastida · +43:00`, a rider who is out of the race, and `report 4` stops with `java.lang.IllegalArgumentException: Required value was null.` because its last line is the rider who didn't finish. Passing tests show what the tests check, not that the code is right.

```quiz
? `val (_, out) = results.partition { it.status == null }`. What is `out` on Stage 4?
+ The results whose status isn't null: here, only Kenji Moriyama's DNF
- The riders who finished, because `partition` puts matches second
- A `Map` from status to riders
> `partition` returns a `Pair` of lists: first the elements that match, then the rest. On Stage 4 that's 71 finishers and 1 rider out, and `_` skips the first list.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 26 tests passed`
- [ ] `./gradlew -q run --args="report 4"` prints the report above, ending with `❌ Out             Kenji Moriyama (DNF)`
- [ ] `./gradlew -q run --args="report 6"` names Ward Claeys, not Sergio Bastida, as the lanterne rouge
- [ ] `StageReport.kt` has no `for` or `while` loops

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · Best young rider of the day
> The white jersey goes to the best rider born in 2001 or later. Add `bestYoungRider(results: List<StageResult>, riders: Map<Int, Rider>): StageResult?` to `StageReport.kt` and a `⚪ Best young` line to the report, after the team of the day. Add this test; you're done when the summary line goes up by one (`✅ 27 tests passed` on the reference solution) and `report 4` names Jonas Vermeulen.
>
> ```kotlin title="StageReportTest.kt"
> @Test
> fun `the best young rider is the first finisher born in 2001 or later`() {
>     assertEquals(61, bestYoungRider(readResults(4), riders)?.bib)
> }
> ```
>
> > [!HINT] Which function finds the first match?
> > The finishers are already in order, so `firstOrNull { ... }` on `finishers(results)` finds the best young rider, or `null` if there isn't one.
>
> > [!HINT] The birth year is behind two nullable steps
> > `riders[it.bib]?.born` is an `Int?`. Give it a fallback before comparing: `(riders[it.bib]?.born ?: 0) >= 2001`.
>
> > [!ANSWER]
> > ```kotlin title="StageReport.kt"
> > /** The first finisher born in 2001 or later: the stage's best young rider. */
> > fun bestYoungRider(results: List<StageResult>, riders: Map<Int, Rider>): StageResult? =
> >     finishers(results).firstOrNull { (riders[it.bib]?.born ?: 0) >= 2001 }
> > ```
> >
> > ```kotlin title="Main.kt"
> >     bestYoungRider(results, riders)?.let { young ->
> >         println("⚪ Best young      ${name(young)} · ${formatGap(requireNotNull(young.time) - winnerTime)}")
> >     }
> > ```
> >
> > The tests print `✅ 27 tests passed`, and `report 4` prints `⚪ Best young      Jonas Vermeulen · +0:21`.

> [!CHALLENGE] Cat 2 · Break ties alphabetically
> On Stage 2, eight nations have one rider each in the top ten, and they're listed in the order they were met. Make `nationsInTop` list nations with the same count alphabetically. Add this test; you're done when the summary line goes up by one and `report 2` prints `🌍 Top-10 nations  ESP 2 · AUS 1 · BEL 1 · FRA 1 · GER 1 · ITA 1 · JPN 1 · NZL 1 · SWE 1`.
>
> ```kotlin title="StageReportTest.kt"
> @Test
> fun `nations with the same count are listed alphabetically`() {
>     assertEquals(listOf("ESP" to 2, "AUS" to 1, "BEL" to 1), nationsInTop(readResults(2), riders, 10).take(3))
> }
> ```
>
> > [!HINT] What does the test say now?
> > Before you change anything, it fails with `expected: <[(ESP, 2), (AUS, 1), (BEL, 1)]> but was: <[(ESP, 2), (SWE, 1), (AUS, 1)]>`. You need a sort with two keys.
>
> > [!HINT] How do I build a two-key comparison?
> > `sortedWith(comparator)` sorts with any `Comparator`. `compareByDescending<Pair<String, Int>> { it.second }` sorts by count, most first, and `.thenBy { it.first }` breaks ties by name. The type in angle brackets tells the compiler what `it` is.
>
> > [!ANSWER]
> > ```kotlin title="StageReport.kt"
> >         .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
> > ```
> >
> > This replaces the `.sortedByDescending { it.second }` line. The tests print `✅ 27 tests passed` on the reference solution. On Stage 4, every nation has one rider, and the dash for a blank nation now sorts last: `BEL 1 · COL 1 · ERI 1 · ESP 1 · FRA 1 · ITA 1 · JPN 1 · MEX 1 · NOR 1 · — 1`.

> [!CHALLENGE] Cat 1 · The biggest gap on the road
> Add `biggestGap(results: List<StageResult>): Int?`: the largest time gap, in seconds, between two groups that follow each other on the road, or `null` when everyone finished together. Add a `✂️  Biggest gap` line to the report after the groups. Add this test; you're done when the summary line goes up by one and `report 2` prints `✂️  Biggest gap     +3:07`.
>
> ```kotlin title="StageReportTest.kt"
> @Test
> fun `the biggest gap is between the second and third groups on stage 2`() {
>     assertEquals(187, biggestGap(readResults(2)))
>     assertEquals(null, biggestGap(readResults(2).take(5)))
> }
> ```
>
> > [!HINT] How do I compare each group with the next one?
> > Turn the groups into their times first (`groupsOnTheRoad(results).map { requireNotNull(it.first().time) }`). Then `zipWithNext { front, chase -> chase - front }` gives the gap between each neighbouring pair.
>
> > [!HINT] What if there's only one group?
> > Then there are no pairs, and the list of gaps is empty. `.max()` throws a bare `java.util.NoSuchElementException` on an empty list; which function returns `null` instead?
>
> > [!ANSWER]
> > ```kotlin title="StageReport.kt"
> > /** The largest time gap between two groups on the road, in seconds, or null if everyone finished together. */
> > fun biggestGap(results: List<StageResult>): Int? =
> >     groupsOnTheRoad(results)
> >         .map { requireNotNull(it.first().time) }
> >         .zipWithNext { front, chase -> chase - front }
> >         .maxOrNull()
> > ```
> >
> > ```kotlin title="Main.kt"
> >     biggestGap(results)?.let { println("✂️  Biggest gap     ${formatGap(it)}") }
> > ```
> >
> > The tests print `✅ 27 tests passed` on the reference solution. `report 2` prints `✂️  Biggest gap     +3:07` (the three riders who finished 3:07 behind the second group), and `report 4` prints `+12:52`.

> [!TAKEAWAYS]
> - **Kotlin's collection functions work directly on a `List` and return a new one**: `results.filter { it.status == null }` needs no `stream()` or `collect()`.
> - **A trailing lambda goes after the parentheses, and a one-parameter lambda can call its parameter `it`**, as in `topScorers(results, 3) { it.kom }`.
> - **A parameter with a function type such as `(StageResult) -> Int` lets the caller choose the rule**, so one `topScorers` serves sprint points, mountain points or any mix.
> - **`groupBy` returns a map whose keys keep the order they were first met**, so grouping results in finishing order puts the front group first.
> - **`maxBy`, `minBy`, `first` and `last` throw on an empty list, while their `OrNull` versions return `null`**, and the nullable type makes the caller handle the empty case.
> - **Passing tests prove only what the tests check**: `lanterneRouge` written as `results.last()` passes every test but names a rider outside the time limit on Stage 6.

```quiz
? Which call sorts the scorers by the points you pass in, highest first?
- `results.sortedBy(points)`
- `results.sortedWith(points)`
+ `results.sortedByDescending(points)`
> `sortedByDescending` takes a function that picks the sort key, and `points` is exactly that. `sortedBy` sorts lowest first, and `sortedWith` takes a `Comparator`, not a key function.

? `teamOfTheDay` returns `Pair<String, Int>?`. Why is the return type nullable?
+ If no team has three finishers, `minByOrNull` has nothing to choose from and returns `null`
- Because `Pair` is always nullable in Kotlin
- Because `groupBy` returns `null` for an empty list
> After `filterValues { it.size >= 3 }` the map could be empty. `minByOrNull` returns `null` then, and `?.toPair()` passes that `null` on, so callers handle it with `?.let`.

? What does `groupingBy { ... }.eachCount()` give you that `groupBy { ... }` doesn't?
- Keys sorted alphabetically
+ The number of elements per key, without building a list for each key
- Nullable keys
> `groupBy` builds a `Map<K, List<V>>`; `groupingBy { }.eachCount()` builds a `Map<K, Int>` of counts directly. Both keep the keys in the order they were first met.

? In `teamResults.mapNotNull { it.time }.sorted().take(3).sum()`, why `mapNotNull` rather than `map`?
- `map` doesn't work on lists of data classes
- `mapNotNull` sorts the times as it goes
+ `time` is an `Int?`, and `sorted()` and `sum()` need a list of non-null `Int`s
> `mapNotNull` keeps only the non-null times, giving a `List<Int>`. With `map` the list is a `List<Int?>`, and the build fails: `sorted()` is "inapplicable because of a receiver type mismatch. Actual receiver type is 'List<Int?>'".
```
