---
title: "Idiomatic Kotlin: Extensions, Scope Functions and Builders"
short: Idiomatic Kotlin
number: "3.1"
day: 3
kind: handout
minutes: 60
summary: "The four tools that make Kotlin read like Kotlin, all from Peloton's Stage 6 code: extension functions and properties, the five scope functions, lambdas with receivers, and type-safe builders fenced with @DslMarker."
objectives:
  - Write extension functions and properties, and explain why they are static calls underneath
  - Choose between `let`, `run`, `with`, `apply` and `also` with one rule of thumb
  - Read a function type with a receiver, such as `StageBuilder.() -> Unit`
  - Explain how `buildString`, `buildList` and a `routeBook { }` DSL work, and what `@DslMarker` prevents
---

The mountains are where a stage race is decided, and Day 3 is where Kotlin starts to feel like Kotlin. Nothing today is new syntax for its own sake. Four tools, extension functions, scope functions, lambdas with receivers and builders, combine into code that reads like the domain: `results.finishers()`, `2.minutes + 13.seconds`, and a whole race route written as `routeBook { stage(4, MOUNTAIN) { … } }`. Every example below comes from Peloton's Stage 6, which you'll build in the [Route Book](lesson:route-book) lab.

## Extension functions and properties

An extension function adds a function to a type you don't own, without touching the type. Think of a clip-on bike computer: it bolts to the handlebar and shows new numbers, but nobody opened the frame. Peloton's stage report helpers all take a list of results, so they read better as extensions on that list:

```kotlin title="StageReport.kt"
/** Riders who crossed the line within the time limit, in finishing order. */
fun List<StageResult>.finishers(): List<StageResult> = filter { it.finished }

/** The last rider to finish within the time limit: in cycling, the "lanterne rouge". */
fun List<StageResult>.lanterneRouge(): StageResult? = finishers().lastOrNull()
```

The type before the dot is the **receiver**. Inside the body, `this` is the list, so `filter { … }` and `finishers()` need no prefix. Callers write `race.results(4).lanterneRouge()`, and an IDE offers it in the completion list after the dot. **Extension properties** work the same way, but have no backing field, so they're always written as a getter:

```kotlin title="RaceTime.kt"
val Int.seconds: RaceTime get() = RaceTime(this)
val Int.minutes: RaceTime get() = RaceTime(this * 60)
```

Now `2.minutes + 13.seconds` is a `RaceTime` of 133 seconds, just as the race radio would say it.

Underneath, an extension is a plain static method with the receiver as its first parameter. `javap` shows it:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.StageReportKt
Compiled from "StageReport.kt"
public final class dev.peloton.StageReportKt {
  public static final java.util.List<dev.peloton.StageResult> finishers(java.util.List<dev.peloton.StageResult>);
  …
```

(Trimmed.) That has two consequences. First, an extension is chosen at compile time from the **declared** type, not the run-time type. With `fun Outcome.label() = "an outcome"` and `fun Outcome.Finished.label() = "a finish"`, a value declared as `val outcome: Outcome = Outcome.Finished(…)` prints `an outcome`. Second, there's no monkey-patching: an extension can't replace a member or read private state. Try to "override" `RaceTime.toString()` with `fun RaceTime.toString() = "shadowed"` in a scratch file, `Probe.kt`, and the compiler warns that it will never be called (Gradle shows warnings when you leave out `-q`):

```text
w: file:///…/Probe.kt:6:14 This extension is shadowed by a member: 'fun toString(): String' defined in 'dev.peloton.RaceTime'.
```

> [!KEY] An extension function is a static method with a nicer call site
> `results.finishers()` compiles to `StageReportKt.finishers(results)`. It's resolved from the declared type at compile time, a member with the same name always wins, and the class itself never changes.

```quiz
? `outcome` is declared as `Outcome` but holds an `Outcome.Finished`. Both `Outcome.label()` and `Outcome.Finished.label()` exist. Which one does `outcome.label()` call?
- `Outcome.Finished.label()`, because that's the object's real class
+ `Outcome.label()`, because extensions are chosen from the declared type at compile time
- Neither: two extensions with the same name don't compile
> An extension is a static call, so the compiler picks it from the type it can see, `Outcome`. Only members are dispatched on the run-time class.
```

## The five scope functions

`let`, `run`, `with`, `apply` and `also` each run a block of code with an object in reach. Think of handing your bike to a mechanic: either you get the bike back, adjusted, or you get back an answer about it ("your chain needs replacing"). The five differ in two ways: what they **return**, and whether the object is `it` or `this` inside the block.

| Function | Inside the block | Returns | Reach for it when |
|---|---|---|---|
| `let` | `it` | the block's result | you have a nullable value: `x?.let { … }` |
| `run` | `this` | the block's result | you compute something from one object's members |
| `with(x)` | `this` | the block's result | the same as `run`, with the object passed in |
| `apply` | `this` | the object | you set up an object, such as a builder |
| `also` | `it` | the object | you do something on the side, such as logging |

**The rule of thumb: decide what you want back.** If you want the object itself, use `apply` to configure it or `also` for a side effect. If you want a new result, use `let` after `?.`, and `run` (or `with`) otherwise. Peloton uses the two most common ones all the time:

```kotlin title="Csv.kt and RouteBook.kt"
val time = fields[1].ifBlank { null }?.let { RaceTime.parse(it) }

stages += StageBuilder(number, type).apply(build).build()
```

The first line parses a time only if the field isn't blank; otherwise `time` is `null`. The second creates a builder, runs the stage's block on it, gets the same builder back and builds the `Stage`. The other three, with stage 4 of the route:

```kotlin
val climbing = stage.run { "$number: ${climbs.size} climbs in $km km" }   // 4: 2 climbs in 151.2 km
val title = with(stage) { "$start → $finish" }                            // Granite Ridge → Mount Bytecode
val stages = kotlinIslandGrandTour.stages.also { println("📖 ${it.size} stages loaded") }
```

> [!TIP]
> Scope functions are seasoning, not the meal. One per expression reads well; three nested ones, each with its own `it`, don't. If you have to stop and work out what `it` means, use a named variable instead.

```quiz
? You want to log how many stages the route book has, and keep the list in a variable. Which scope function fits?
- `let`, because it gives you `it`
+ `also`, because it hands the list back unchanged after the side effect
- `run`, because it can read `size` without a prefix
> You want the object back, so it's `apply` or `also`, and logging is a side effect, so it's `also`. `let` and `run` would return the block's result, here the `Unit` from `println`.
```

## Lambdas with receivers

A normal lambda receives its object as a parameter: `(StageBuilder) -> Unit` is called as `block(builder)`, and inside you write `it.km = 151.2`. A **lambda with a receiver**, written `StageBuilder.() -> Unit`, is called on the object instead, and inside the block that object is `this`. It's like standing in a team's workshop: every tool on the wall is in reach without saying whose it is. So you write `km = 151.2`.

That's the whole trick behind `apply`, whose block has the type `T.() -> Unit`. It's also how the standard library's builders work. `buildString` runs your block on a fresh `StringBuilder` and returns the finished `String`; `buildList` does the same with a `MutableList` and returns a read-only `List`. Peloton's stage profile is one `buildString`:

```kotlin title="Profile.kt"
fun profile(stage: Stage, width: Int = 60): String = buildString {
    val road = CharArray(width) { '─' }
    fun column(km: Double) = (km / stage.km * (width - 1)).roundToInt()
    stage.sprintsAtKm.forEach { road[column(it)] = 'S' }
    stage.climbs.forEach { road[column(it.atKm)] = '▲' }

    appendLine("🗺️  Stage ${stage.number} · ${stage.start} → ${stage.finish} · ${stage.km} km · ${stage.type.label}")
    appendLine("   ${road.concatToString()}")
    // … then one line per climb and per sprint
}
```

`appendLine` needs no prefix because the receiver is the `StringBuilder`. A `buildList` collects the same marks as a list:

```kotlin
val marks = buildList {
    stage.sprintsAtKm.forEach { add("S at km $it") }
    stage.climbs.forEach { add("▲ at km ${it.atKm}") }
}
// [S at km 61.0, ▲ at km 97.5, ▲ at km 151.2]
```

> [!KEY] The receiver decides what a bare name means
> In a lambda of type `T.() -> Unit`, `this` is a `T`, so `appendLine(…)`, `add(…)` or `km = …` call members of that object. Change the receiver and the same words mean something else.

```quiz
? What's the difference between a parameter of type `(StringBuilder) -> Unit` and one of type `StringBuilder.() -> Unit`?
- The second one can only be called once
+ In the second, the `StringBuilder` is `this` inside the lambda, so you call `append(…)` without a prefix
- The second one returns the `StringBuilder` automatically
> Both lambdas get a `StringBuilder`. A plain lambda receives it as `it`; a lambda with a receiver makes it `this`. What a function returns is up to the function, as `buildString` returning a `String` shows.
```

## Type-safe builders and `@DslMarker`

Put the pieces together and you get a **type-safe builder**, often called a DSL (domain-specific language). It has three parts: a function that takes a lambda with a receiver, a builder class whose members are the DSL's words, and a `build()` that checks everything and makes an immutable result.

```kotlin title="RouteBook.kt"
fun routeBook(race: String, build: RouteBookBuilder.() -> Unit): RouteBook =
    RouteBookBuilder(race).apply(build).build()
```

```kotlin title="KotlinIslandGrandTour.kt"
val kotlinIslandGrandTour = routeBook("Kotlin Island Grand Tour 2026") {
    stage(4, MOUNTAIN) {
        start = "Granite Ridge"
        finish = "Mount Bytecode"
        km = 151.2
        sprint(atKm = 61.0)
        climb("Col des Lambdas", CAT_1, atKm = 97.5)
        climb("Mount Bytecode", HC, atKm = 151.2)
    }
    // …
}
```

It looks like a configuration file, but it's ordinary Kotlin: `stage(…)` is a member of `RouteBookBuilder`, the `{ … }` after it is a trailing lambda with a `StageBuilder` receiver, and `km = 151.2` sets a property on that builder. Your IDE completes it, the compiler type-checks it, and `build()` can reject a sprint at km 300 with `check`.

Nested blocks have one weak spot. Inside `stage { }`, the outer `RouteBookBuilder` is still a receiver, so a `stage(…)` call there quietly goes to the outer builder. Think of team radio channels: the rider on the stage channel can still talk on the route channel without noticing. **`@DslMarker`** mutes the outer channel. Mark an annotation class with it and put that annotation on every builder:

```kotlin title="RouteBook.kt"
@DslMarker
annotation class RouteDsl

@RouteDsl
class RouteBookBuilder(private val race: String) { /* … */ }

@RouteDsl
class StageBuilder(private val number: Int, private val type: StageType) { /* … */ }
```

Now a `stage(…)` call nested inside a stage block is a compile error:

```text
e: file:///…/KotlinIslandGrandTour.kt:57:5 'fun stage(number: Int, type: StageType, build: StageBuilder.() -> Unit): Unit' cannot be called in this context with an implicit receiver. Use an explicit receiver if necessary.
```

If you really do mean the outer builder, name it: `this@routeBook.stage(…)`.

> [!KEY] A DSL is a function, a builder and a lambda with a receiver
> `routeBook { … }` runs your block with `apply` on a builder and finishes with `build()`. `@DslMarker` stops inner blocks from reaching outer builders by accident.

```quiz
? Why does `@DslMarker` help in `routeBook { stage(6, MOUNTAIN) { … } }`?
- It makes the builders' properties read-only after `build()`
+ Inside the stage block, it stops calls to the outer `RouteBookBuilder` through the implicit receiver
- It lets the compiler check that stages are numbered in order
> Without the marker, both builders are implicit receivers inside the inner block, so `stage(…)` there would silently add a stage to the outer route. The numbering rule is checked by `build()`, not by the marker.
```

> [!TAKEAWAYS]
> - **An extension function such as `List<StageResult>.finishers()` is a static method with a nicer call site**: it's chosen from the declared type at compile time, a member with the same name always wins, and the class never changes.
> - **Extension properties have no backing field**, so `val Int.minutes: RaceTime` is a getter that computes its value on every call.
> - **Choose a scope function by what you want back**: the object itself with `apply` (configure) or `also` (side effect), or the block's result with `let` (after `?.`) or `run` and `with`.
> - **A lambda with a receiver, such as `StageBuilder.() -> Unit`, runs with that object as `this`**, which is how `apply`, `buildString` and `buildList` let you call members without a prefix.
> - **A type-safe builder is a function that takes a lambda with a receiver, a builder class and a `build()` that validates**, and `@DslMarker` stops nested blocks from calling outer builders by accident.

```quiz
? Which statement about extension functions is true?
- They are added to the class at run time, so Java sees them as members
+ They compile to static methods that take the receiver as their first parameter
- They can override a member function with the same signature
> `javap` shows `finishers` as a static method of `StageReportKt`. The class is untouched, and a member with the same signature always wins over an extension.

? `fields[1].ifBlank { null }?.let { RaceTime.parse(it) }`: what is the result when the time field is blank?
+ `null`, because `?.let` skips the block when the value is `null`
- An exception from `RaceTime.parse("")`
- The empty string
> `ifBlank { null }` turns a blank field into `null`, and the safe call `?.` skips `let` entirely, so the whole expression is `null`.

? Which scope function does `routeBook` use to run your block on a new `RouteBookBuilder`, and why that one?
- `let`, because the builder is passed as `it`
- `run`, because it returns the block's result
+ `apply`, because it runs the block with the builder as `this` and returns the builder, ready for `build()`
> `RouteBookBuilder(race).apply(build).build()`: `apply` gives the block the builder as its receiver and hands back the same builder, so `build()` can follow.

? Inside `buildList { … }`, what does `add("S at km 61.0")` add to?
- A list you must declare before the block
+ The `MutableList` that `buildList` passes as the block's receiver
- `System.out`
> `buildList` creates a `MutableList`, runs your block with it as `this`, and returns it as a read-only `List`.
```
