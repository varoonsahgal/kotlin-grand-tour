---
title: "Stage 5 · The Jerseys: Four Classifications"
short: The Jerseys
number: "2.3"
day: 2
kind: lab
minutes: 120
summary: Build the general, points, mountains and young rider classifications on Stage 4's types, and find out that bonus seconds decide the Kotlin Island Grand Tour by one second.
objectives:
  - Rank riders by total time with `compareBy` and `thenBy`, tie-break included
  - Read one case of a sealed type with `as?` and an early return
  - Destructure a list, a pair and a map entry
  - Keep the race's fixed rules in an `object` with a `const val`
  - Map each `Jersey` to its leader and print the four jerseys from the command line
start: checkpoints/04-team-presentation
solution: checkpoints/05-the-jerseys
---

Seven stages, 72 riders, four jerseys. In Stage 4 you gave the race a shape; now Peloton works out who wears what. By the end of this stage it has four new commands: `gc` prints the general classification, `gc --no-bonuses` shows what would have happened without bonus seconds, `yellow` shows who led after each stage, and `jerseys` names all four leaders. You'll also find out that the race was decided by a single second, and that the bonus seconds decided who got it.

The rules are in [`data/README.md`](repo:checkpoints/05-the-jerseys/data/README.md). Read the table of four jerseys before you start: every rule in it becomes a few lines of Kotlin today.

## Step 1: The general classification

The yellow jersey goes to the lowest total time, minus bonus seconds, among riders who finished every stage. Create `Classifications.kt` with a data class for one line of a time classification:

```kotlin title="Classifications.kt"
package dev.peloton

/** One rider's line in a classification by time. [gap] is the time behind the leader. */
data class TimeStanding(val rider: Rider, val time: RaceTime, val gap: RaceTime)
```

First, a helper that says what one result counts for. Only a normal finish counts, and only `Outcome.Finished` has bonus seconds:

```kotlin title="Classifications.kt"
/** A finisher's stage time, minus their bonus seconds if [withBonuses]. Null if they didn't finish. */
private fun classifiedTime(result: StageResult, withBonuses: Boolean): RaceTime? {
    TODO("the finisher's time, with or without the bonus")
}
```

> [!HINT] How do I get at `bonus` without a `when`?
> `result.outcome as? Outcome.Finished` is the outcome as a `Finished`, or `null` if it's anything else. Put `?: return null` after it and the rest of the function only runs for finishers.

> [!ANSWER]
> ```kotlin title="Classifications.kt"
> private fun classifiedTime(result: StageResult, withBonuses: Boolean): RaceTime? {
>     val finished = result.outcome as? Outcome.Finished ?: return null
>     return if (withBonuses) finished.time - RaceTime(finished.bonus) else finished.time
> }
> ```

> [!KEY] `as?` plus `?: return` picks out one case of a sealed type
> When only one case matters, a safe cast with an early return is shorter than a `when`, and everything after it is smart-cast to that case.

Now the classification itself. Read it as a pipeline, top to bottom:

```kotlin title="Classifications.kt"
/**
 * The general classification after [afterStage]: each rider's total time, minus bonus seconds,
 * for riders who finished every stage. A tie goes to the rider with the lower sum of stage places.
 */
fun generalClassification(
    race: Race,
    afterStage: Int = race.stages.size,
    withBonuses: Boolean = true,
): List<TimeStanding> {
    val stages = 1..afterStage
    val timesByRider: Map<Int, List<RaceTime>> = stages
        .flatMap { race.results(it) }
        .mapNotNull { result -> classifiedTime(result, withBonuses)?.let { time -> result.bib to time } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .filterValues { it.size == afterStage }

    fun placeSum(bib: Int) = stages.sumOf { stage -> race.results(stage).indexOfFirst { it.bib == bib } + 1 }

    val ranked = timesByRider
        .mapValues { (_, times) -> times.fold(RaceTime.ZERO) { total, time -> total + time } }
        .toList()
        .sortedWith(compareBy<Pair<Int, RaceTime>> { it.second }.thenBy { placeSum(it.first) })

    val leaderTime = ranked.first().second
    return ranked.map { (bib, total) -> TimeStanding(race.riders.getValue(bib), total, total - leaderTime) }
}
```

Every result of every stage so far becomes a `(bib, time)` pair; non-finishers drop out in `mapNotNull`. `groupBy` collects each rider's times, and `filterValues { it.size == afterStage }` keeps only riders with a time on every stage. Then the times are added up with your `RaceTime.plus`, sorted, and turned into standings. `placeSum` is a **local function**: it lives inside `generalClassification` and can see `race` and `stages`. The default arguments mean `generalClassification(race)` is the whole race with bonuses.

Now the command. In `Main.kt`, make the stage number optional, because `gc` defaults to the last stage, and add a printer:

```diff title="Main.kt"
-    val stage = args.getOrNull(1)?.toIntOrNull() ?: 1
+    val stage = args.getOrNull(1)?.toIntOrNull()
     when (args.firstOrNull()) {
-        "stage" -> printStage(race, stage)
-        "report" -> printReport(race, stage)
-        else -> println("Usage: stage <number> | report <number>")
+        "stage" -> printStage(race, stage ?: 1)
+        "report" -> printReport(race, stage ?: 1)
+        "gc" -> printGeneral(race, stage ?: race.stages.size, withBonuses = "--no-bonuses" !in args)
+        else -> println("Usage: stage <n> | report <n> | gc [n] [--no-bonuses]")
     }
```

```kotlin title="Main.kt"
fun printGeneral(race: Race, afterStage: Int, withBonuses: Boolean) {
    val note = if (withBonuses) "" else " · without bonus seconds"
    println("🟡 General classification after stage $afterStage$note")
    generalClassification(race, afterStage, withBonuses).take(10).forEachIndexed { index, standing ->
        val shown = if (index == 0) standing.time.toString() else formatGap(standing.gap.seconds)
        println("${(index + 1).toString().padStart(3)}  ${standing.rider.name.padEnd(20)} ${standing.rider.team.padEnd(20)} ${shown.padStart(8)}")
    }
}
```

Run it, with and without the bonus seconds. In VS Code you can also run the task **Peloton: run** and type `gc --no-bonuses` at its prompt.

```console
$ ./gradlew -q run --args="gc"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🟡 General classification after stage 7
  1  Andrés Quintanar     Sealed Class Racing  24:48:21
  2  Mats Halvorsen       Coroutine Cycling       +0:01
  3  Jonas Vermeulen      Extension Velo          +0:43
  4  Iñigo Sarasola       Smart Cast CC           +0:48
  5  Hugo Ribeiro         Sealed Class Racing    +10:57
  6  Dario Mancuso        Elvis Express          +11:24
  7  Santiago Ibarra      Extension Velo         +11:39
  8  Tom Ashdown          Data Class Racing      +12:03
  9  Mathis Garnier       Companion Pro Team     +17:41
 10  Ruben Castaño        Lambda Velo            +17:44
$ ./gradlew -q run --args="gc --no-bonuses"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🟡 General classification after stage 7 · without bonus seconds
  1  Mats Halvorsen       Coroutine Cycling    24:48:41
  2  Andrés Quintanar     Sealed Class Racing     +0:03
  3  Jonas Vermeulen      Extension Velo          +0:27
  4  Iñigo Sarasola       Smart Cast CC           +0:38
  5  Hugo Ribeiro         Sealed Class Racing    +10:37
  6  Dario Mancuso        Elvis Express          +11:04
  7  Santiago Ibarra      Extension Velo         +11:21
  8  Tom Ashdown          Data Class Racing      +11:43
  9  Mathis Garnier       Companion Pro Team     +17:21
 10  Ruben Castaño        Lambda Velo            +17:24
```

Andrés Quintanar wins the Kotlin Island Grand Tour by one second. Without the bonus seconds, Mats Halvorsen would have won by three.

```quiz
? Without bonuses Halvorsen leads by 3 seconds; with them, Quintanar leads by 1. How many more bonus seconds did Quintanar collect over the seven stages?
- 1
- 3
+ 4
> Bonuses turned a 3-second deficit into a 1-second lead, a swing of 4 seconds. The results files agree: Quintanar collected 23 bonus seconds and Halvorsen 19.
```

## Step 2: Who wore yellow

A Grand Tour's story is who led after each stage. Add a command that prints the leader and the runner-up after every stage:

```kotlin title="Main.kt"
fun printYellowHistory(race: Race) {
    println("🟡 Who wore yellow")
    for (stage in 1..race.stages.size) {
        val (leader, second) = generalClassification(race, stage)
        println("   after stage $stage  ${leader.rider.name.padEnd(20)} by ${second.gap.seconds}s over ${second.rider.name}")
    }
}
```

`val (leader, second) = ...` destructures a `List`: lists have `component1()` to `component5()`, so this takes the first two standings. Add `"yellow" -> printYellowHistory(race)` to the `when` in `main`, and `| yellow` to the usage line.

```console
$ ./gradlew -q run --args="yellow"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🟡 Who wore yellow
   after stage 1  Lars Brekke          by 3s over Mats Halvorsen
   after stage 2  Lars Brekke          by 3s over Mats Halvorsen
   after stage 3  Mats Halvorsen       by 2s over Andrés Quintanar
   after stage 4  Iñigo Sarasola       by 1s over Mats Halvorsen
   after stage 5  Iñigo Sarasola       by 1s over Mats Halvorsen
   after stage 6  Mats Halvorsen       by 0s over Andrés Quintanar
   after stage 7  Andrés Quintanar     by 1s over Mats Halvorsen
```

Look at stage 6: "by 0s". Halvorsen and Quintanar have exactly the same total time, and the README's tie rule decides: the lower sum of stage places. Over the first six stages Halvorsen's places add up to 51 and Quintanar's to 54, so `thenBy { placeSum(it.first) }` puts Halvorsen in yellow.

> [!KEY] `compareBy { … }.thenBy { … }` is a rule book for sorting
> The first selector decides; the next one is asked only on a tie. You can read the README's "lowest time, then lowest sum of places" straight off the code.

```quiz
? If you replaced the `sortedWith(...)` with `sortedBy { it.second }`, who would lead after stage 6?
- Nobody: `sortedBy` throws when two values are equal
+ Halvorsen anyway, because `sortedBy` keeps tied riders in the order they first appeared, and he finished ahead of Quintanar on stage 1
- Quintanar, because `sortedBy` puts the later rider first on a tie
> Kotlin's sorts are stable, and `groupBy` keeps riders in the order it first met them: stage 1's finishing order. Here that happens to give the right answer, which is exactly why the rule deserves a test of its own ([Team car](lesson:testing-kotlin) has you write it).
```

## Step 3: Green and polka dot

The points and mountains classifications rank riders by points instead of time. Add a second standing type:

```kotlin title="Classifications.kt"
/** One rider's line in a classification by points. */
data class PointsStanding(val rider: Rider, val points: Int)
```

Both classifications share their last step: add up `(bib, points)` pairs and rank the riders who are still in the race. Here's that helper, and the mountains classification that uses it:

```kotlin title="Classifications.kt"
/** The mountains classification: points from the climbs. Only riders still in the race can win it. */
fun mountainsClassification(race: Race, afterStage: Int = race.stages.size): List<PointsStanding> {
    val gc = generalClassification(race, afterStage)
    val scores = (1..afterStage).flatMap { stage -> race.results(stage).map { it.bib to it.kom } }
    return ranked(scores, gc)
}

/** Adds up (bib, points) pairs and ranks the riders still in [gc], most points first. */
private fun ranked(scores: List<Pair<Int, Int>>, gc: List<TimeStanding>): List<PointsStanding> {
    val gcPlace = gc.withIndex().associate { (index, standing) -> standing.rider.bib to index + 1 }
    return scores
        .groupingBy { it.first }
        .fold(0) { total, (_, points) -> total + points }
        .filter { (bib, points) -> bib in gcPlace && points > 0 }
        .map { (bib, points) -> PointsStanding(gc[gcPlace.getValue(bib) - 1].rider, points) }
        .sortedWith(compareByDescending<PointsStanding> { it.points }.thenBy { gcPlace.getValue(it.rider.bib) })
}
```

`groupingBy { … }.fold(0) { … }` adds up each rider's points without building a list per rider. A tie goes to the rider higher in the general classification.

Now write the points classification yourself. A rider scores finish points, which depend on the stage type, plus the intermediate sprint points from the results file:

```kotlin title="Classifications.kt"
/**
 * The points classification: finish points (they depend on the stage type) plus intermediate sprint points.
 * Only riders still in the race can win it. A tie goes to the rider higher in the general classification.
 */
fun pointsClassification(race: Race, afterStage: Int = race.stages.size): List<PointsStanding> {
    TODO("finish points plus sprint points, ranked")
}
```

> [!HINT] Where do the finish points come from?
> You wrote them in Stage 4: `race.stage(n).type.pointsFor(place)`. Only riders in `finishers(results)` score them, and their place is their index plus one: `mapIndexed` gives you both.

> [!ANSWER]
> ```kotlin title="Classifications.kt"
> fun pointsClassification(race: Race, afterStage: Int = race.stages.size): List<PointsStanding> {
>     val gc = generalClassification(race, afterStage)
>     val scores = (1..afterStage).flatMap { stageNumber ->
>         val type = race.stage(stageNumber).type
>         val results = race.results(stageNumber)
>         val finishPoints = finishers(results).mapIndexed { index, result -> result.bib to type.pointsFor(index + 1) }
>         val sprintPoints = results.map { it.bib to it.sprint }
>         finishPoints + sprintPoints
>     }
>     return ranked(scores, gc)
> }
> ```

Now name the jerseys with an enum, and map each one to its leader. Add these to `Classifications.kt`. The map has three jerseys for now; the white one comes in Step 4:

```kotlin title="Classifications.kt"
enum class Jersey(val emoji: String, val title: String) {
    YELLOW("🟡", "General classification"),
    GREEN("🟢", "Points"),
    POLKA_DOT("🔴", "Mountains"),
    WHITE("⚪", "Best young rider"),
}

/** Who leads each classification after [afterStage]. */
fun jerseys(race: Race, afterStage: Int = race.stages.size): Map<Jersey, Rider> = mapOf(
    Jersey.YELLOW to generalClassification(race, afterStage).first().rider,
    Jersey.GREEN to pointsClassification(race, afterStage).first().rider,
    Jersey.POLKA_DOT to mountainsClassification(race, afterStage).first().rider,
)
```

In `Main.kt`, add `"jerseys" -> printJerseys(race, stage ?: race.stages.size)` to the `when`, `| jerseys [n]` to the usage line, and this printer. `for ((jersey, rider) in map)` destructures each map entry into its key and value:

```kotlin title="Main.kt"
fun printJerseys(race: Race, afterStage: Int) {
    println("🏆 Jerseys after stage $afterStage")
    for ((jersey, rider) in jerseys(race, afterStage)) {
        println("   ${jersey.emoji} ${jersey.title.padEnd(23)} ${rider.name} (${rider.team})")
    }
}
```

```console
$ ./gradlew -q run --args="jerseys"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏆 Jerseys after stage 7
   🟡 General classification  Andrés Quintanar (Sealed Class Racing)
   🟢 Points                  Kai Lindqvist (Lambda Velo)
   🔴 Mountains               Iñigo Sarasola (Smart Cast CC)
$ ./gradlew -q run --args="jerseys 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏆 Jerseys after stage 4
   🟡 General classification  Iñigo Sarasola (Smart Cast CC)
   🟢 Points                  Mats Halvorsen (Coroutine Cycling)
   🔴 Mountains               Iñigo Sarasola (Smart Cast CC)
```

After his stage-4 win on Mount Bytecode, Iñigo Sarasola leads two classifications at once.

```quiz
? Quentin Royer didn't start stage 5, but his 15 sprint points from stage 2 are still in the results files. Why can't he win the points classification?
- `finishers` removes all of his results from every stage
+ `ranked` keeps only riders who are in the general classification, and he didn't finish every stage
- His points are reset to zero when `parseResult` reads `DNS`
> His points are still added up, but `bib in gcPlace` filters him out. The README says only riders still in the race can win, and the general classification is the list of riders still in the race.
```

## Step 4: The white jersey and the rule book

The white jersey is the general classification for riders born in 2001 or later. A year like 2001 shouldn't hide inside a function: it's a rule of the race. Put it in an `object` at the top of `Classifications.kt`:

```kotlin title="Classifications.kt"
/** The race's fixed rules, in one place. */
object RaceRules {
    /** Riders born in this year or later race for the white jersey (they're under 26 in 2026). */
    const val YOUNG_RIDER_BORN_FROM = 2001
}
```

`const val` makes it a compile-time constant, inlined wherever it's used. Now write the classification:

```kotlin title="Classifications.kt"
/** The young rider classification: the general classification, for riders born in 2001 or later. */
fun youngRiderClassification(race: Race, afterStage: Int = race.stages.size): List<TimeStanding> {
    TODO("the GC, young riders only, with gaps to the best young rider")
}
```

> [!HINT] The gaps are wrong if I only filter
> After `filter`, every `gap` is still the gap to the overall leader. Jonas Vermeulen is third overall, 43 seconds down, but he leads the white jersey, so his gap there must be zero. A data class's `copy` changes one value and keeps the rest.

> [!ANSWER]
> ```kotlin title="Classifications.kt"
> fun youngRiderClassification(race: Race, afterStage: Int = race.stages.size): List<TimeStanding> {
>     val young = generalClassification(race, afterStage).filter { it.rider.born >= RaceRules.YOUNG_RIDER_BORN_FROM }
>     val leaderTime = young.first().time
>     return young.map { it.copy(gap = it.time - leaderTime) }
> }
> ```

Add the fourth jersey to the map: `Jersey.WHITE to youngRiderClassification(race, afterStage).first().rider`. Then run it:

```console
$ ./gradlew -q run --args="jerseys"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏆 Jerseys after stage 7
   🟡 General classification  Andrés Quintanar (Sealed Class Racing)
   🟢 Points                  Kai Lindqvist (Lambda Velo)
   🔴 Mountains               Iñigo Sarasola (Smart Cast CC)
   ⚪ Best young rider        Jonas Vermeulen (Extension Velo)
```

Four jerseys, four different riders. Bring in the tests that pin every classification down, and run them:

```console
$ cp ../05-the-jerseys/src/test/kotlin/dev/peloton/ClassificationsTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 40 tests passed
```

> [!KEY] Rules belong in one named place
> `RaceRules.YOUNG_RIDER_BORN_FROM` says what 2001 means everywhere it's used. When next year's race moves the cut-off to 2002, there's one line to change.

```quiz
? `youngRiderClassification` ends with `young.map { it.copy(gap = it.time - leaderTime) }`. What would go wrong without the `copy`?
- Nothing: `filter` already recalculates the gaps
- The test would fail because `TimeStanding` can't be filtered
+ The white jersey leader would show a gap of 0:43, his gap to the overall leader, instead of zero
> `filter` keeps standings as they are, gaps included. `copy` builds a new standing with the gap measured from the best young rider and every other value unchanged.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 40 tests passed`
- [ ] `./gradlew -q run --args="gc"` puts Andrés Quintanar first, `+0:01` ahead of Mats Halvorsen
- [ ] `./gradlew -q run --args="gc --no-bonuses"` puts Mats Halvorsen first
- [ ] `./gradlew -q run --args="yellow"` shows the 0-second tie after stage 6
- [ ] `./gradlew -q run --args="jerseys"` names four different riders

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · The green jersey standings
> `jerseys` shows only the leader. Add a `points [n]` command that prints the top 10 of the points classification, with each rider's team and points. You're done when `./gradlew -q run --args="points"` puts Kai Lindqvist first with 166 points, and the tests still print `✅ 40 tests passed`.
>
> > [!HINT] Copy the shape you already have
> > `printGeneral` already prints a top 10 with `take(10).forEachIndexed`. A `PointsStanding` has `rider` and `points`.
>
> > [!HINT] Don't forget the plumbing
> > The new command needs a branch in `main`'s `when` (with `stage ?: race.stages.size`) and a mention in the usage line.
>
> > [!ANSWER]
> > ```kotlin title="Main.kt"
> >         "points" -> printPoints(race, stage ?: race.stages.size)
> > ```
> >
> > ```kotlin title="Main.kt"
> > fun printPoints(race: Race, afterStage: Int) {
> >     println("🟢 Points classification after stage $afterStage")
> >     pointsClassification(race, afterStage).take(10).forEachIndexed { index, standing ->
> >         println("${(index + 1).toString().padStart(3)}  ${standing.rider.name.padEnd(20)} ${standing.rider.team.padEnd(20)} ${standing.points.toString().padStart(4)}")
> >     }
> > }
> > ```
> >
> > ```console
> > $ ./gradlew -q run --args="points"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > 🟢 Points classification after stage 7
> >   1  Kai Lindqvist        Lambda Velo           166
> >   2  Mats Halvorsen       Coroutine Cycling     105
> >   3  Andrés Quintanar     Sealed Class Racing   102
> >   4  Callum Brady         Flow Motion            80
> >   5  Iñigo Sarasola       Smart Cast CC          66
> > ...
> > ```

> [!CHALLENGE] Cat 2 · The team classification
> The README's last rule: "The team classification adds up each team's three best times on every stage." Write `fun teamClassification(race: Race, afterStage: Int = race.stages.size): List<Pair<String, RaceTime>>`, lowest total first, counting only teams with three finishers on every stage. Add this test to `ClassificationsTest`; you're done when `./gradlew -q test` prints `✅ 41 tests passed`.
>
> ```kotlin title="ClassificationsTest.kt"
>     @Test
>     fun `Sealed Class Racing wins the team classification`() {
>         assertEquals("Sealed Class Racing" to RaceTime.parse("74:48:06"), teamClassification(race).first())
>     }
> ```
>
> > [!HINT] One stage at a time
> > For a single stage, this is `teamOfTheDay` without the `minByOrNull`: group the finishers by team, keep teams with at least three, and fold each team's three best times.
>
> > [!HINT] Then across the stages
> > `flatMap` over the stages to get `(team, time)` pairs, then do what `generalClassification` does: `groupBy` team, keep teams with a time on every stage, and fold the totals.
>
> > [!ANSWER]
> > ```kotlin title="Classifications.kt"
> > fun teamClassification(race: Race, afterStage: Int = race.stages.size): List<Pair<String, RaceTime>> =
> >     (1..afterStage)
> >         .flatMap { stage ->
> >             finishers(race.results(stage))
> >                 .groupBy { race.rider(it.bib)?.team ?: "Unknown team" }
> >                 .filterValues { it.size >= 3 }
> >                 .map { (team, results) ->
> >                     team to results.mapNotNull { it.time }.sorted().take(3).fold(RaceTime.ZERO) { sum, time -> sum + time }
> >                 }
> >         }
> >         .groupBy(keySelector = { it.first }, valueTransform = { it.second })
> >         .filterValues { it.size == afterStage }
> >         .mapValues { (_, times) -> times.fold(RaceTime.ZERO) { total, time -> total + time } }
> >         .toList()
> >         .sortedBy { it.second }
> > ```
> >
> > ```console
> > $ ./gradlew -q test
> > ✅ 41 tests passed
> > ```
> >
> > All 12 teams are classified. Sealed Class Racing, with Quintanar and Hugo Ribeiro in the top five, wins by 33 seconds over Extension Velo.

> [!CHALLENGE] Cat 1 · Jerseys that know their own leader
> `jerseys()` lists the four jerseys a second time, in a `mapOf`. Give `Jersey` an abstract function `leader(race: Race, afterStage: Int): Rider` that each constant implements, so `jerseys()` becomes one line over `Jersey.entries`. You're done when the tests still print `✅ 40 tests passed` and the `jerseys` output hasn't changed.
>
> > [!HINT] An enum constant can have a body
> > Declare `abstract fun leader(...)` after the constants (with a `;` after the last one), then give each constant a body: `YELLOW("🟡", "General classification") { override fun leader(...) = ... },`.
>
> > [!HINT] From a list to a map
> > `Jersey.entries.associateWith { it.leader(race, afterStage) }` builds a `Map<Jersey, Rider>` in the order the constants are declared.
>
> > [!ANSWER]
> > ```kotlin title="Classifications.kt"
> > enum class Jersey(val emoji: String, val title: String) {
> >     YELLOW("🟡", "General classification") {
> >         override fun leader(race: Race, afterStage: Int) = generalClassification(race, afterStage).first().rider
> >     },
> >     GREEN("🟢", "Points") {
> >         override fun leader(race: Race, afterStage: Int) = pointsClassification(race, afterStage).first().rider
> >     },
> >     POLKA_DOT("🔴", "Mountains") {
> >         override fun leader(race: Race, afterStage: Int) = mountainsClassification(race, afterStage).first().rider
> >     },
> >     WHITE("⚪", "Best young rider") {
> >         override fun leader(race: Race, afterStage: Int) = youngRiderClassification(race, afterStage).first().rider
> >     },
> >     ;
> >
> >     /** Who wears this jersey after [afterStage]. */
> >     abstract fun leader(race: Race, afterStage: Int): Rider
> > }
> >
> > fun jerseys(race: Race, afterStage: Int = race.stages.size): Map<Jersey, Rider> =
> >     Jersey.entries.associateWith { it.leader(race, afterStage) }
> > ```
> >
> > ```console
> > $ ./gradlew -q test
> > ✅ 40 tests passed
> > ```
> >
> > The payoff: add a jersey without a body, say `RED_NUMBER("🟥", "Most combative"),`, and the compiler stops you with `Enum entry 'Jersey.RED_NUMBER' does not implement abstract member:` followed by `fun leader(race: Race, afterStage: Int): Rider`. With the `mapOf`, a new jersey would silently have no leader.

> [!TAKEAWAYS]
> - **`generalClassification` is one pipeline**: `flatMap` the results, `mapNotNull` to finishers' times, `groupBy` rider, keep riders with a time on every stage, `fold` the totals and sort.
> - **`compareBy { … }.thenBy { … }` writes a tie-break rule as code**: lowest total time first, then the lowest sum of stage places, as the README says.
> - **`result.outcome as? Outcome.Finished ?: return null` reads one case of a sealed type**, with everything after it smart-cast to that case.
> - **Kotlin destructures lists, pairs and map entries**: `val (leader, second) = standings` and `for ((jersey, rider) in jerseys)` name the parts instead of indexing them.
> - **Fixed rules belong in an `object` with `const val`**, so `RaceRules.YOUNG_RIDER_BORN_FROM` names what 2001 means wherever it's used.
> - **The Kotlin Island Grand Tour was won on bonus seconds**: Andrés Quintanar beat Mats Halvorsen by 1 second, and would have lost by 3 without them.

```quiz
? Why does `generalClassification` keep only riders whose list of times has `afterStage` entries?
+ Only riders who finished every stage are classified, and a rider who abandoned has fewer times
- To remove riders whose times are `null`
- `groupBy` creates duplicate entries that need to be removed
> `mapNotNull` drops every result without a classified time, so a rider who abandoned on stage 4 has only three times after stage 6. Checking the size is how the README's "finished every stage" rule becomes code.

? `val (leader, second) = generalClassification(race, stage)` destructures a `List<TimeStanding>`. What does it compile to?
+ Calls to the list's `component1()` and `component2()`, which return elements 0 and 1
- A `Pair` built from the first two elements
- A loop that stops after two elements
> Lists provide `component1()` to `component5()`, just as data classes provide one per property. Destructuring is only a shorter way of calling them.

? Why is the cut-off year a `const val` in `object RaceRules`, rather than `2001` written inside `youngRiderClassification`?
- `const val` makes the comparison faster than a literal
- Kotlin doesn't allow numeric literals inside a `filter`
+ The name explains what 2001 means and keeps the rule in one place, with no run-time cost because it's inlined
> A `const val` is inlined at compile time, so it costs the same as the literal. What it adds is a name and a single place to change the rule.

? The `jerseys` command shows Iñigo Sarasola in yellow and polka dot after stage 4. What does that tell you about the code?
+ Nothing is wrong: each classification is worked out on its own, and one rider can lead several
- `jerseys()` has a bug, because a `Map` can't hold the same value twice
- The mountains classification is reading the general classification's results by mistake
> A `Map` needs unique keys, not unique values. Sarasola won the stage to Mount Bytecode, which gave him time and the most mountain points at once.
```
