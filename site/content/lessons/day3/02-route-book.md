---
title: "Stage 6 · Route Book: Write the Race in Kotlin"
short: Route Book
number: "3.2"
day: 3
kind: lab
minutes: 110
summary: "Move the race route out of stages.csv and into a type-safe Kotlin DSL, fence it with @DslMarker and builder checks, draw each stage's profile with buildString, and turn Peloton's helpers into extension functions."
objectives:
  - Turn top-level helpers into extension functions on `List<StageResult>` and call them like members
  - Add extension properties so that `2.minutes + 13.seconds` is a `RaceTime`
  - Build a `routeBook { stage(…) { … } }` DSL from lambdas with receivers and `apply`
  - Validate the route with `check` and fence the builders with `@DslMarker`
  - Draw a stage profile with `buildString`
start: checkpoints/05-the-jerseys
solution: checkpoints/06-route-book
---

Every road book in a real stage race opens with the route: towns, distances, climbs and sprints. Peloton keeps its route in `data/stages.csv`, which knows nothing about climbs and can't stop you typing a sprint at km 300 of a 180 km stage. By the end of this stage the CSV file is gone. The route is Kotlin code in a `routeBook { … }` block that the compiler and your own checks guard, `route` and `profile 4` print it, and the stage report reads like `results.finishers()`.

## Step 1: Make the helpers extension functions

`StageReport.kt` has helpers such as `finishers(results)`. They all take a `List<StageResult>` first, which makes that list the natural **receiver**. Turn the first four into extension functions: put the receiver type before the name, and use `this` (or nothing at all) where you used `results`.

```kotlin title="StageReport.kt"
/** Riders who crossed the line within the time limit, in finishing order. */
fun List<StageResult>.finishers(): List<StageResult> = filter { it.finished }

/** Riders who finished together share a time: one group per distinct time, front group first. */
fun List<StageResult>.groupsOnTheRoad(): List<List<StageResult>> =
    finishers().groupBy { it.time }.values.toList()

/** The last rider to finish within the time limit: in cycling, the "lanterne rouge". */
fun List<StageResult>.lanterneRouge(): StageResult? = finishers().lastOrNull()

/** The riders who scored, best first. [points] picks which points to count. */
fun List<StageResult>.topScorers(count: Int, points: (StageResult) -> Int): List<StageResult> =
    filter { points(it) > 0 }.sortedByDescending(points).take(count)
```

Now fix the callers. In `teamOfTheDay` and `nationsInTop`, `finishers(results)` becomes `results.finishers()`. In `Classifications.kt` (the points classification) and in `printReport` in `Main.kt`, write `results.finishers()`, `results.groupsOnTheRoad()`, `results.lanterneRouge()?.let { … }` and `results.topScorers(3) { it.sprint }`. Then run the tests:

```console
$ ./gradlew -q test
e: file:///…/src/test/kotlin/dev/peloton/StageReportTest.kt:12:40 Candidate 'fun List<StageResult>.finishers(): List<StageResult>' is inapplicable because of a receiver type mismatch. Actual receiver type is 'StageReportTest'.
```

(Trimmed: there's one error per old-style call.) Read it closely: the compiler found `finishers` but needed a `List<StageResult>` to call it on, and the only receiver in sight was `this`, the test class. The tests still use the old style, so bring in the solution's version:

```console
$ cp ../06-route-book/src/test/kotlin/dev/peloton/StageReportTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 40 tests passed
```

Now look at what the compiler made of your extensions:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.StageReportKt
Compiled from "StageReport.kt"
public final class dev.peloton.StageReportKt {
  public static final java.util.List<dev.peloton.StageResult> finishers(java.util.List<dev.peloton.StageResult>);
  public static final java.util.List<java.util.List<dev.peloton.StageResult>> groupsOnTheRoad(java.util.List<dev.peloton.StageResult>);
  …
```

(Trimmed.) The receiver became the first parameter of a plain `static` method.

> [!KEY] An extension function is a static method with a nicer call site
> `results.finishers()` compiles to `StageReportKt.finishers(results)`. Nothing is added to `List`, so an extension can't see private members and can't override anything.

<!-- screenshot: intellij-extension-completion · the completion list after typing results. in Main.kt, with finishers() and groupsOnTheRoad() in it -->

```quiz
? The press office's Java code needs the finishers of stage 4. How does it call `finishers`?
+ `StageReportKt.finishers(results)`
- `results.finishers()`, the same as Kotlin
- It can't: extension functions exist only in Kotlin
> An extension is compiled to a static method of the file's class, with the receiver as its first parameter. Java calls `StageReportKt.finishers(results)` like any other static method.
```

## Step 2: Speak the race radio

The race radio says "the chasers are at two minutes thirteen". Make Peloton say it too. Add an extension function and two extension properties at the end of `RaceTime.kt`:

```kotlin title="RaceTime.kt"
/** This time shown as a gap behind the winner: "s.t.", "+0:08" or "+1:02:03". */
fun RaceTime.asGap(): String = formatGap(seconds)

val Int.seconds: RaceTime get() = RaceTime(this)
val Int.minutes: RaceTime get() = RaceTime(this * 60)
```

Now `2.minutes + 13.seconds` is a `RaceTime` of 133 seconds. In `Main.kt`, replace the four `formatGap(x.seconds)` calls with `x.asGap()`, for example:

```diff title="Main.kt"
-        else -> formatGap((time - winnerTime).seconds)
+        else -> (time - winnerTime).asGap()
```

The report must not change:

```console
$ ./gradlew -q run --args="report 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📋 Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · Mountain
🥇 Winner          Iñigo Sarasola · 4:11:47 · 36.0 km/h
🚴 Groups          6: 1 at s.t. · 2 at +0:08 · 1 at +0:21 · 10 at +2:13 · 24 at +8:48 …
👥 Team of the day Flow Motion · 12:42:00
🔴 Lanterne rouge  Luca Vianello · +21:40
```

(Trimmed.) Inside `asGap`, `seconds` is `RaceTime`'s own property, because the receiver is a `RaceTime`. `Int.seconds` only applies where the receiver is an `Int`.

> [!WARNING]
> On Day 4 you'll import `kotlin.time.Duration.Companion.seconds`. In a file with that import, `13.seconds` is a `Duration`, not a `RaceTime`: an explicit import beats a declaration from your own package.

```quiz
? Why does `Int.seconds` need `get()` instead of `= RaceTime(this)`?
- `get()` makes the property lazy, so it's computed only once
- A `val` with `=` would be the same constant for every `Int`
+ An extension can't add a field to `Int`, so the only thing it can do is compute its value on every call
> Extension properties have no backing field: there's nowhere to store a value for each `Int`. So they must be written as a getter, which runs each time.
```

## Step 3: Give each stage its climbs

A route book needs more than towns and a distance. Add climbs and sprints to `Stage.kt`, above and inside `data class Stage`:

```kotlin title="Stage.kt"
/** How hard a climb is, from the easiest (Cat 4) to "beyond category" (HC). */
enum class Category(val label: String) {
    CAT_4("Cat 4"), CAT_3("Cat 3"), CAT_2("Cat 2"), CAT_1("Cat 1"), HC("HC"),
}

data class Climb(val name: String, val category: Category, val atKm: Double)

data class Stage(
    val number: Int,
    val type: StageType,
    val start: String,
    val finish: String,
    val km: Double,
    val sprintsAtKm: List<Double> = emptyList(),
    val climbs: List<Climb> = emptyList(),
) {
    /** True when the stage ends at the top of its last climb. */
    val summitFinish: Boolean
        get() = climbs.lastOrNull()?.atKm == km
}
```

The two new fields have default values, so `parseStage` still compiles. Check that nothing broke: `./gradlew -q test` still prints `✅ 40 tests passed`.

## Step 4: Build the builders

A **builder** collects settings, checks them and then makes the finished object, like a team mechanic who assembles a bike from parts and checks the brakes before handing it over. Create `RouteBook.kt`. The key is the parameter type `RouteBookBuilder.() -> Unit`: a **lambda with a receiver**. Inside the lambda, `this` is the builder, so you can call `stage(…)` without saying whose.

```kotlin title="RouteBook.kt"
package dev.peloton

/** The whole race route, written as Kotlin code instead of a CSV file. */
data class RouteBook(val race: String, val stages: List<Stage>)

/** Builds a route book: `routeBook("Name") { stage(1, StageType.FLAT) { ... } }`. */
fun routeBook(race: String, build: RouteBookBuilder.() -> Unit): RouteBook =
    RouteBookBuilder(race).apply(build).build()

class RouteBookBuilder(private val race: String) {
    private val stages = mutableListOf<Stage>()

    fun stage(number: Int, type: StageType, build: StageBuilder.() -> Unit) {
        stages += StageBuilder(number, type).apply(build).build()
    }

    fun build(): RouteBook {
        check(stages.map { it.number } == (1..stages.size).toList()) { "Stages must be numbered 1, 2, 3 … in order" }
        return RouteBook(race, stages.toList())
    }
}

class StageBuilder(private val number: Int, private val type: StageType) {
    var start: String = ""
    var finish: String = ""
    var km: Double = 0.0
    private val sprints = mutableListOf<Double>()
    private val climbs = mutableListOf<Climb>()

    /** A loop that starts and finishes in the same town. */
    fun circuit(town: String) {
        start = town
        finish = town
    }

    fun sprint(atKm: Double) {
        sprints += atKm
    }

    fun climb(name: String, category: Category, atKm: Double) {
        climbs += Climb(name, category, atKm)
    }

    fun build(): Stage = TODO("check the stage, then make it")
}
```

`apply(build)` runs your lambda with the new builder as `this` and returns the builder, so `.build()` can follow straight on.

Now write `StageBuilder.build()` yourself. It must reject three mistakes with `check` (which throws `IllegalStateException`): a missing start or finish, a distance that isn't positive, and a sprint or climb outside `0.0..km`. Then it returns a `Stage` with the sprints sorted and the climbs sorted by `atKm`. Use this exact message for the third rule, because a test checks it: `"Stage 1 is 100.0 km long, but has points at km [120.0]"`.

> [!HINT] How do I find the points outside the stage in one expression?
> Put every km in one list: `sprints + climbs.map { it.atKm }`. Then `filter { it !in 0.0..km }` keeps the bad ones, and the list prints as `[120.0]` in a string template.

> [!ANSWER]
> ```kotlin title="RouteBook.kt"
> fun build(): Stage {
>     check(start.isNotBlank() && finish.isNotBlank()) { "Stage $number needs a start and a finish" }
>     check(km > 0) { "Stage $number needs a distance" }
>     val outside = (sprints + climbs.map { it.atKm }).filter { it !in 0.0..km }
>     check(outside.isEmpty()) { "Stage $number is $km km long, but has points at km $outside" }
>     return Stage(number, type, start, finish, km, sprints.sorted(), climbs.sortedBy { it.atKm })
> }
> ```

Nothing uses the builders yet, so `./gradlew -q test` still prints `✅ 40 tests passed`.

> [!KEY] A DSL is a function that takes a lambda with a receiver
> `routeBook("…") { stage(…) { km = 151.2 } }` is ordinary Kotlin: function calls, trailing lambdas and property assignments. The receiver decides which `stage` and which `km` each line means.

```quiz
? In `stage(4, MOUNTAIN) { km = 151.2 }`, what does `km = 151.2` set?
- A local variable called `km` inside the lambda
- The `km` property of the finished `Stage`
+ The `km` property of the `StageBuilder` that `stage` just created
> The lambda's type is `StageBuilder.() -> Unit`, and `stage` runs it with `apply` on a new `StageBuilder`. So `km` means `this.km` on that builder; the `Stage` is made later, by `build()`.
```

## Step 5: Write the route and retire stages.csv

Copy the route from the solution and open it:

```console
$ cp ../06-route-book/src/main/kotlin/dev/peloton/KotlinIslandGrandTour.kt src/main/kotlin/dev/peloton/
```

```kotlin title="KotlinIslandGrandTour.kt"
/** The 2026 route. It used to live in data/stages.csv. */
val kotlinIslandGrandTour = routeBook("Kotlin Island Grand Tour 2026") {
    stage(1, TIME_TRIAL) {
        circuit("Kotlin Harbour")
        km = 8.4
    }
    stage(2, FLAT) {
        start = "Kotlin Harbour"
        finish = "Lighthouse Point"
        km = 182.5
        sprint(atKm = 96.0)
        climb("Lighthouse Hill", CAT_4, atKm = 140.5)
    }
    // … stages 3 to 7
}
```

The imports at the top (`import dev.peloton.Category.CAT_4` and so on) let you write `CAT_4` instead of `Category.CAT_4`. Now make the race read its stages from the route book, in `Race.kt`:

```kotlin title="Race.kt"
        /** Takes the route from [route] and reads riders.csv and results/stage-N.csv from [dir]. */
        fun load(dir: File = File("data"), route: RouteBook = kotlinIslandGrandTour): Race {
            val stages = route.stages
```

Delete `data/stages.csv` and the `parseStage` function in `Stage.kt`: nothing reads them any more. Then add a `route` command to `Main.kt`: the branch `"route" -> printRoute(race)` in `main` (add `| route` to the usage line too) and this function:

```kotlin title="Main.kt"
fun printRoute(race: Race) {
    println("📖 ${kotlinIslandGrandTour.race} · ${race.stages.size} stages · ${race.stages.sumOf { it.km }} km")
    for (stage in race.stages) {
        val climbs = stage.climbs.joinToString { "${it.name} (${it.category.label})" }.ifEmpty { "no climbs" }
        val summit = if (stage.summitFinish) " · summit finish" else ""
        println("   ${stage.number}  ${stage.type.label.padEnd(10)} ${"${stage.start} → ${stage.finish}".padEnd(36)} ${stage.km.toString().padStart(5)} km · $climbs$summit")
    }
}
```

```console
$ ./gradlew -q run --args="route"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📖 Kotlin Island Grand Tour 2026 · 7 stages · 996.2 km
   1  Time trial Kotlin Harbour → Kotlin Harbour        8.4 km · no climbs
   2  Flat       Kotlin Harbour → Lighthouse Point    182.5 km · Lighthouse Hill (Cat 4)
   3  Hilly      Lighthouse Point → Granite Ridge     164.0 km · Smart Cast Climb (Cat 3), Granite Wall (Cat 2)
   4  Mountain   Granite Ridge → Mount Bytecode       151.2 km · Col des Lambdas (Cat 1), Mount Bytecode (HC) · summit finish
   5  Flat       Bytecode Valley → Port Gradle        196.8 km · Valley Rise (Cat 4)
   6  Mountain   Port Gradle → Coroutine Pass         178.3 km · Suspend Saddle (Cat 2), Deadlock Ridge (Cat 1), Coroutine Pass (HC) · summit finish
   7  Flat       Kotlin City → Kotlin City            115.0 km · no climbs
```

Now break it on purpose. Change stage 2's sprint to `sprint(atKm = 196.0)` and run `route` again:

```console
$ ./gradlew -q run --args="route"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Exception in thread "main" java.lang.ExceptionInInitializerError
	at dev.peloton.Race$Companion.load$default(Race.kt:21)
	at dev.peloton.MainKt.main(Main.kt:7)
Caused by: java.lang.IllegalStateException: Stage 2 is 182.5 km long, but has points at km [196.0]
```

(Trimmed.) Your `check` caught it before Peloton printed a single line. Put the sprint back at `96.0`.

```quiz
? `kotlinIslandGrandTour` is a top-level `val`. When do the builder checks run?
+ The first time Peloton uses `kotlinIslandGrandTour`, when the JVM initializes the class for that file
- At compile time, because the route is written in Kotlin
- Only when a test calls `routeBook`
> A top-level `val` is set up when its file's class is initialized. That's why the failure arrives wrapped in an `ExceptionInInitializerError` with the real `IllegalStateException` under "Caused by".
```

## Step 6: Fence the builders with `@DslMarker`

Builders have one weak spot: inside a `stage { }` block, the outer `RouteBookBuilder` is a receiver too. See it for yourself. In `KotlinIslandGrandTour.kt`, move stage 6's closing `}` down below stage 7, as if you'd forgotten it, so that `stage(7, FLAT) { … }` sits inside stage 6. Run `route`:

```console
$ ./gradlew -q run --args="route"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Exception in thread "main" java.lang.ExceptionInInitializerError
	at dev.peloton.Race$Companion.load$default(Race.kt:21)
	at dev.peloton.MainKt.main(Main.kt:7)
Caused by: java.lang.IllegalStateException: Stages must be numbered 1, 2, 3 … in order
```

(Trimmed.) It compiled: the inner `stage(…)` quietly went to the outer builder and added stage 7 before stage 6. Your check saved you, but its message doesn't say where the mistake is. Add a marker annotation at the top of `RouteBook.kt` and put it on both builder classes:

```kotlin title="RouteBook.kt"
/** Keeps the builders apart: inside a `stage { }` block you can't call `stage(...)` again by accident. */
@DslMarker
annotation class RouteDsl

@RouteDsl
class RouteBookBuilder(private val race: String) { /* … */ }

@RouteDsl
class StageBuilder(private val number: Int, private val type: StageType) { /* … */ }
```

```console
$ ./gradlew -q run --args="route"
e: file:///…/src/main/kotlin/dev/peloton/KotlinIslandGrandTour.kt:57:5 'fun stage(number: Int, type: StageType, build: StageBuilder.() -> Unit): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
```

(Trimmed.) Now the mistake is a compile error on the exact line. Put stage 6's `}` back where it belongs and check that `route` works again.

<!-- screenshot: intellij-dsl-marker-error · the red underline under the nested stage(7, FLAT) call, with the "cannot be called in this context with an implicit receiver" tooltip -->

> [!KEY] `@DslMarker` turns a scope leak into a compile error
> When two builders carry the same marker, the inner lambda can only call the outer builder through an explicit receiver. Mistakes that used to compile and misbehave now stop at the line that's wrong.

```quiz
? With `@RouteDsl` in place, how could you still call the outer builder's `stage` inside a stage block, if you really meant to?
+ Name the receiver: `this@routeBook.stage(7, FLAT) { … }`
- Remove `@RouteDsl` from `StageBuilder` only
- You can't: `@DslMarker` makes the outer builder unreachable
> The marker blocks implicit calls only. A labelled `this@routeBook` names the outer receiver explicitly, which is what the error message suggests. (Removing the marker from one class would work too, but it would turn the protection off for everyone.)
```

## Step 7: Draw the profile with `buildString`

The last piece is a picture of each stage: one line of road with `S` for a sprint and `▲` for a climb. `buildString { }` is a builder from the standard library: its lambda has a `StringBuilder` as its receiver, so `append` and `appendLine` need no prefix, and it returns the finished `String`. Create `Profile.kt`:

```kotlin title="Profile.kt"
package dev.peloton

import kotlin.math.roundToInt

/** Draws a stage as one line of road: S for an intermediate sprint, ▲ for a climb, then a legend. */
fun profile(stage: Stage, width: Int = 60): String = buildString {
    val road = CharArray(width) { '─' }
    fun column(km: Double) = (km / stage.km * (width - 1)).roundToInt()
    stage.sprintsAtKm.forEach { road[column(it)] = 'S' }
    stage.climbs.forEach { road[column(it.atKm)] = '▲' }

    appendLine("🗺️  Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type.label}")
    appendLine("   ${road.concatToString()}")
    for (climb in stage.climbs) {
        val summit = if (climb.atKm == stage.km) " · summit finish" else ""
        appendLine("   ▲ km ${climb.atKm.toString().padStart(5)}  ${climb.name} (${climb.category.label})$summit")
    }
    stage.sprintsAtKm.forEach { appendLine("   S km ${it.toString().padStart(5)}  intermediate sprint") }
}
```

Add `"profile" -> print(profile(race.stage(stage ?: 1)))` to `main` (and `| profile <n>` to the usage line), then ride up Mount Bytecode:

```console
$ ./gradlew -q run --args="profile 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🗺️  Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km · Mountain
   ────────────────────────S─────────────▲────────────────────▲
   ▲ km  97.5  Col des Lambdas (Cat 1)
   ▲ km 151.2  Mount Bytecode (HC) · summit finish
   S km  61.0  intermediate sprint
```


Every piece the route book tests need is in place now. Bring them in:

```console
$ cp ../06-route-book/src/test/kotlin/dev/peloton/RouteBookTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 46 tests passed
```

```quiz
? Inside `buildString { … }`, which object does `appendLine(…)` add to?
- A new `String` for each call, joined at the end
- `System.out`, like `println`
+ The `StringBuilder` that `buildString` passes as the lambda's receiver
> `buildString` creates a `StringBuilder`, runs your lambda with it as `this`, and returns `toString()` of the result. It's the same lambda-with-receiver trick as `routeBook`.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 46 tests passed`
- [ ] `./gradlew -q run --args="route"` lists 7 stages and 996.2 km
- [ ] `./gradlew -q run --args="profile 4"` draws one `S` and two `▲` on the road
- [ ] `data/stages.csv` and `parseStage` are gone
- [ ] You've seen the `@DslMarker` compile error for a `stage` nested in a `stage`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · Hours on the radio
> Add an `Int.hours` extension property, and a test in `RouteBookTest` showing that `4.hours + 11.minutes + 47.seconds` is the stage 4 winner's time, `RaceTime.parse("4:11:47")`. Done when `./gradlew -q test` prints `✅ 47 tests passed`.
>
> > [!HINT] Where does it go?
> > Next to `Int.seconds` and `Int.minutes` in `RaceTime.kt`, with the same shape.
>
> > [!HINT] How many seconds?
> > An hour is 3,600 seconds: `get() = RaceTime(this * 3600)`.
>
> > [!ANSWER]
> > ```kotlin title="RaceTime.kt"
> > val Int.hours: RaceTime get() = RaceTime(this * 3600)
> > ```
> >
> > ```kotlin title="RouteBookTest.kt"
> > @Test
> > fun `the stage 4 winner's time, the way the radio says it`() {
> >     assertEquals(RaceTime.parse("4:11:47"), 4.hours + 11.minutes + 47.seconds)
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 47 tests passed`.

> [!CHALLENGE] Cat 2 · No sprints in a time trial
> In a time trial, riders start one by one, so an intermediate sprint makes no sense. Make the builder reject one with the message `"Stage 1 is a time trial: it can't have intermediate sprints"`, and add a test for it. Done when `./gradlew -q test` prints `✅ 47 tests passed` and `route` still works.
>
> > [!HINT] Which function knows the stage type?
> > `StageBuilder` gets `type` in its constructor. Add one more `check` to its `build()`.
>
> > [!HINT] Say it as one condition
> > "Not a time trial, or no sprints": `type != StageType.TIME_TRIAL || sprints.isEmpty()`. Copy the shape of the test `a climb past the finish line is rejected`.
>
> > [!ANSWER]
> > ```kotlin title="RouteBook.kt"
> > check(type != StageType.TIME_TRIAL || sprints.isEmpty()) { "Stage $number is a time trial: it can't have intermediate sprints" }
> > ```
> >
> > ```kotlin title="RouteBookTest.kt"
> > @Test
> > fun `a time trial has no intermediate sprints`() {
> >     val error = assertFailsWith<IllegalStateException> {
> >         routeBook("Broken") {
> >             stage(1, StageType.TIME_TRIAL) {
> >                 circuit("Kotlin Harbour")
> >                 km = 8.4
> >                 sprint(atKm = 4.0)
> >             }
> >         }
> >     }
> >     assertEquals("Stage 1 is a time trial: it can't have intermediate sprints", error.message)
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 47 tests passed`, and `route` prints the same seven stages as before.

> [!CHALLENGE] Cat 1 · A summit finish, in any order
> Stages 4 and 6 repeat the distance for their last climb: `climb("Mount Bytecode", HC, atKm = 151.2)`. Add `summit(name, category)` to `StageBuilder` so they can write `summit("Mount Bytecode", HC)` instead, and make it work even when it's written **before** `km = …`. Use it in both stages, and add a test where `summit` comes first. Done when `./gradlew -q test` prints `✅ 47 tests passed` and `route` still shows both summit finishes.
>
> > [!HINT] Why can't `summit` just call `climb(name, category, km)`?
> > The lambda runs top to bottom. If `summit` comes first, `km` is still `0.0` when it runs.
>
> > [!HINT] Remember now, decide later
> > Store the name and category in a private `var summit: Pair<String, Category>? = null`, and turn it into a `Climb` in `build()`, once `km` is known (after the distance check).
>
> > [!ANSWER]
> > ```kotlin title="RouteBook.kt"
> > private var summit: Pair<String, Category>? = null
> >
> > /** The stage finishes at the top of this climb. Its km is filled in by build(), so the order doesn't matter. */
> > fun summit(name: String, category: Category) {
> >     summit = name to category
> > }
> >
> > fun build(): Stage {
> >     check(start.isNotBlank() && finish.isNotBlank()) { "Stage $number needs a start and a finish" }
> >     check(km > 0) { "Stage $number needs a distance" }
> >     summit?.let { (name, category) -> climbs += Climb(name, category, km) }
> >     // … the rest of build() as before
> > }
> > ```
> >
> > In `KotlinIslandGrandTour.kt`, write `summit("Mount Bytecode", HC)` and `summit("Coroutine Pass", HC)`. The test:
> >
> > ```kotlin title="RouteBookTest.kt"
> > @Test
> > fun `a summit can be written before the distance`() {
> >     val book = routeBook("Test") {
> >         stage(1, StageType.MOUNTAIN) {
> >             summit("Mount Bytecode", Category.HC)
> >             circuit("Granite Ridge")
> >             km = 151.2
> >         }
> >     }
> >     assertEquals(Climb("Mount Bytecode", Category.HC, 151.2), book.stages.single().climbs.last())
> >     assertTrue(book.stages.single().summitFinish)
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 47 tests passed`, and `route` and `profile 6` print exactly what they printed before.

> [!TAKEAWAYS]
> - **An extension function like `List<StageResult>.finishers()` reads like a member but compiles to a static method** (`StageReportKt.finishers(results)`), so it adds nothing to the class and can't see its private parts.
> - **Extension properties have no backing field**: `val Int.minutes: RaceTime get() = RaceTime(this * 60)` computes its value on every call.
> - **A Kotlin DSL is a function that takes a lambda with a receiver**: `routeBook` runs your block with `apply` on a builder, so `stage(…)` and `km = …` are calls on that builder.
> - **Builders are the place to validate**: `check` in `build()` rejects an impossible route the moment it's built, with a message that says what's wrong.
> - **`@DslMarker` stops an inner block from calling an outer builder by accident**, turning a silently wrong route into a compile error on the line that's wrong.
> - **`buildString { }` is the standard library's own builder**: its lambda's receiver is a `StringBuilder`, and it returns the finished `String`.

```quiz
? Why can't an extension function on `Race` read `Race`'s private `results` map?
- Extensions can only read `val` properties
+ It compiles to a static method in another class, so it has no more access than any other outside code
- It can, as long as it's declared in the same package
> An extension doesn't go inside the class: `fun Race.x()` becomes a static method that takes the `Race` as a parameter. Private members stay private to it.

? `routeBook` is declared as `fun routeBook(race: String, build: RouteBookBuilder.() -> Unit)`. What does `RouteBookBuilder.() -> Unit` mean?
- A function that returns a `RouteBookBuilder`
- An extension function that must be declared at the top level
+ A lambda that runs with a `RouteBookBuilder` as `this`
> It's a function type with a receiver. Inside the lambda you can call the builder's members, such as `stage(…)`, without naming the builder.

? Without `@DslMarker`, stage 7 is accidentally written inside stage 6's block. What happens?
- The compiler reports an error at the nested `stage` call
+ It compiles, the inner call goes to the outer `RouteBookBuilder`, and only the numbering `check` catches it when the route is built
- Stage 7 becomes a climb of stage 6
> Both builders are receivers inside the inner block, so `stage(…)` resolves to the outer one. The marker is what turns this into a compile error.

? `Profile.kt` builds the profile with `buildString { appendLine(…) }`. What does `profile(stage)` return?
+ The finished `String`
- The `StringBuilder`, so the caller can keep appending
- `Unit`, because `appendLine` prints as it goes
> `buildString` creates a `StringBuilder`, runs the block on it and returns its contents as a `String`. `Main.kt` then prints it with `print`.
```
