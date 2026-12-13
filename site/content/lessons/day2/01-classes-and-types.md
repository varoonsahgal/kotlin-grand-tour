---
title: "Classes and Types: Make Wrong States Impossible"
short: Classes and types
number: "2.1"
day: 2
kind: handout
minutes: 60
summary: Classes, data classes, value classes, enums, sealed interfaces and objects, each with one job in Peloton's race model, compared with what you already know from Java.
objectives:
  - Declare a class with properties in its constructor, and add a computed property
  - Use a data class's `copy`, equality and destructuring, and compare them with a Java record
  - Wrap a number in a value class with operators and `Comparable`
  - Model a closed set of cases with an enum or a sealed interface, and check them with a `when` that has no `else`
  - Choose between an `object`, a companion object and a `const val`
---

At the end of Day 1, Peloton knew the race as `Int`s and `String`s. A time was an `Int`, so was a bib, and the compiler was happy to add one to the other. A rider's status was a `String?` that was meant to say `"DNF"`, `"DNS"` or `"OTL"`, and a time of `null` was meant to go with it. Today you give each idea in the race its own type, so the compiler can catch those mistakes for you. This road book covers the six tools you'll use in [Stage 4](lesson:team-presentation) and [Stage 5](lesson:the-jerseys), each with the job it does in Peloton.

## Classes and properties

**A Kotlin class declares its fields, constructor and getters in one line.** The `val`s in the brackets after the class name are the primary constructor's parameters and also its properties:

```kotlin title="Race.kt"
class Race(
    val stages: List<Stage>,
    val riders: Map<Int, Rider>,
    private val results: Map<Int, List<StageResult>>,
) {
    fun results(stage: Int): List<StageResult> = results[stage].orEmpty()
}
```

In Java that's three fields, a constructor and two getters. `race.stages` calls a getter; there's no field access from outside. `private` hides `results`, so callers ask for one stage at a time.

A property doesn't need a field behind it. Think of a bike computer: it doesn't store your speed, it works it out from the wheel every time you look. A **computed property** does the same with a `get()`:

```kotlin title="StageResult.kt"
    /** True for a normal finish within the time limit. */
    val finished: Boolean
        get() = outcome is Outcome.Finished
```

Callers write `result.finished` and can't tell it apart from a stored property. Because it's worked out from `outcome` on every read, the two can never disagree.

```quiz
? `StageResult.finished` has a `get()` and no initial value. What happens when you read it twice?
- It's computed the first time and cached for the second read
- It doesn't compile: every `val` needs an initial value
+ The getter runs both times, so it always reflects the current `outcome`
> A property with a custom getter has no backing field. The getter runs on every read, so it's never out of date.
```

## Data classes

**A data class is a class that's only its values.** Picture a commissaire's result slip: two slips with the same bib, time and points describe the same result, and to correct one you fill in a new slip with one box changed. `data class` gives you exactly that: `equals`, `hashCode`, a readable `toString`, and `copy`.

```kotlin title="ModelTest.kt"
val result = StageResult(13, Outcome.Finished(RaceTime(15_332), bonus = 10))
val corrected = result.copy(sprint = 20)
```

```text
StageResult(bib=13, outcome=Finished(time=4:15:32, bonus=10), sprint=0, kom=0)
StageResult(bib=13, outcome=Finished(time=4:15:32, bonus=10), sprint=20, kom=0)
```

`==` calls `equals`, so `result == StageResult(13, Outcome.Finished(RaceTime(15_332), bonus = 10))` is `true`. (Kotlin's `===` is Java's `==`: the same object.)

You know most of this from Java records. The differences that matter:

| | Java record | Kotlin data class |
|---|---|---|
| `equals`, `hashCode`, `toString` | ✅ | ✅ |
| A copy with one value changed | Call the constructor again | `copy(sprint = 20)` |
| Take it apart | Record patterns in `instanceof` and `switch` (Java 21) | `val (bib, outcome) = result`, anywhere |
| Default values for parameters | No | `sprint: Int = 0` |

Destructuring calls `component1()`, `component2()` and so on, which a data class generates in the order of its constructor.

> [!WARNING]
> Crosswinds: positional destructuring goes by position, not by name. For Iñigo Sarasola's stage 4 result, `val (bib, kom) = result` compiles, and `kom` is the result's *second* property, its `outcome`: it printed `Finished(time=4:11:47, bonus=10)`. Kotlin 2.5.0 adds name-based destructuring: `(val kom, val sprint) = result` matches the property names, in any order.

```quiz
? A jury correction adds 20 sprint points to Kai Lindqvist's stage 2 result. What's the idiomatic way to get the corrected result?
- Set `result.sprint = 20`, since data classes are mutable
+ `result.copy(sprint = 20)`, which makes a new result with every other value unchanged
- Call `StageResult(...)` again and repeat every value by hand
> `sprint` is a `val`, so it can't be reassigned. `copy` takes named arguments for the values that change and keeps the rest, which is what a Java record makes you write by hand.
```

## Value classes

**A value class gives a number its own type at no run-time cost.** Money works this way: 5 euros and bib number 5 are both "5", but no shop takes a bib. `RaceTime` wraps the seconds in a type, with the operators a time needs:

```kotlin title="RaceTime.kt"
@JvmInline
value class RaceTime(val seconds: Int) : Comparable<RaceTime> {
    operator fun plus(other: RaceTime) = RaceTime(seconds + other.seconds)
    operator fun minus(other: RaceTime) = RaceTime(seconds - other.seconds)
    override fun compareTo(other: RaceTime) = seconds.compareTo(other.seconds)
    override fun toString() = formatTime(seconds)
}
```

`operator fun plus` makes `winner + gap` work; `Comparable` makes `<`, `sorted()` and `minOf` work. Write `winner + 41` and the compiler stops you: `Argument type mismatch: actual type is 'Int', but 'RaceTime' was expected.`

At run time the wrapper is gone. `javap` on the compiled `Outcome.Finished` shows a plain `int`:

```console
$ javap -p -cp build/classes/kotlin/main 'dev.peloton.Outcome$Finished'
  private final int time;
  public final int getTime-o3Zzp0U();
```

The odd suffix on `getTime` is a mangled name: it stops Java callers passing any `int` where a `RaceTime` belongs. A value class has exactly one property. Value classes with several properties are Experimental in Kotlin 2.5 (`-Xfull-value-classes`), so they're not in this course.

> [!KEY] A value class is a type for the compiler and an `int` for the JVM
> Use one whenever two numbers mean different things: times and bibs, euros and cents. You get the type check without paying for an extra object.

```quiz
? Why not use `typealias RaceTime = Int` instead of a value class?
+ A type alias is only another name for `Int`, so `winner + 41` would still compile
- A type alias is slower at run time than a value class
- Type aliases can't be used in function parameters
> A `typealias` doesn't create a new type: the compiler treats `RaceTime` and `Int` as the same thing. A value class is a real, separate type that happens to be stored as an `Int`.
```

## Enums and sealed interfaces

**When the list of cases is closed, say so in the type.** Think of the jury's form for each rider: exactly four boxes, *finished*, *outside the time limit*, *did not finish*, *did not start*, and only some have room for a time. Kotlin has two tools for a closed list.

An **enum** is a fixed set of values that share one shape. Each `StageType` carries a label and a points table, and can have functions:

```kotlin title="Stage.kt"
enum class StageType(val label: String, val finishPoints: List<Int>) {
    FLAT("Flat", listOf(50, 30, 20, 18, 16, 14, 12, 10, 8, 7, 6, 5, 4, 3, 2)),
    // HILLY, MOUNTAIN, TIME_TRIAL
    ;

    fun pointsFor(place: Int): Int = finishPoints.getOrElse(place - 1) { 0 }
}
```

`StageType.FLAT.pointsFor(1)` is 50, and `StageType.entries` lists them all: `[Flat, Hilly, Mountain, Time trial]` once you map them to labels.

A **sealed interface** is a fixed set of *types*, each with its own shape. That's the jury's form:

```kotlin title="Outcome.kt"
sealed interface Outcome {
    data class Finished(val time: RaceTime, val bonus: Int) : Outcome
    data class OutsideTimeLimit(val time: RaceTime) : Outcome
    data object DidNotFinish : Outcome
    data object DidNotStart : Outcome
}

fun describe(outcome: Outcome): String = when (outcome) {
    is Outcome.Finished -> outcome.time.toString()
    is Outcome.OutsideTimeLimit -> "OTL"
    Outcome.DidNotFinish -> "DNF"
    Outcome.DidNotStart -> "DNS"
}
```

All the subtypes live in the same package and module, so the compiler knows the full list. That makes the `when` **exhaustive** without an `else`. Add a fifth outcome and every such `when` stops compiling: `'when' expression must be exhaustive. Add the 'Disqualified' branch or an 'else' branch.` Inside the `Finished` branch, `outcome` is smart-cast, so `outcome.time` just works. Java 21 can do the same with sealed interfaces and pattern-matching `switch`, so this should feel familiar.

> [!KEY] Make the wrong state impossible to write
> With `time: Int?` and `status: String?`, nothing stopped a DNF with a time or a finish without one. With `Outcome`, a finish *has* a time and a DNF *can't* have one: there's no wrong combination left to test for.

```quiz
? When should Peloton use an enum rather than a sealed interface?
+ When every case has the same shape, like stage types that each have a label and a points table
- When the cases need to be checked by an exhaustive `when`
- When the set of cases might grow later
> Both are closed lists, both work with an exhaustive `when`, and both can grow, with the compiler pointing at every `when` to update. Pick a sealed interface when the cases carry different data, as `Finished` and `DidNotFinish` do.
```

## `object` and companion objects

**`object` declares a class and its only instance in one go.** A race has one jury: everybody refers to it by name, and nobody creates a second one. Peloton keeps its fixed rules in one:

```kotlin title="Classifications.kt"
object RaceRules {
    const val YOUNG_RIDER_BORN_FROM = 2001
}
```

`const val` makes a compile-time constant, inlined wherever it's used, and Java sees `public static final int YOUNG_RIDER_BORN_FROM`. It only works for primitives and `String`: `const val BAD = listOf(50, 30)` fails with `Const 'val' has type 'List<Int>'. Only primitive types and 'String' are allowed.`

A **companion object** is an object that belongs to a class. It's where Kotlin puts what Java would make `static`: factories and shared values.

```kotlin title="Race.kt"
class Race(/* ... */) {
    companion object {
        fun load(dir: File = File("data")): Race { /* read the CSV files */ }
    }
}

val race = Race.load()
```

`RaceTime` uses one for `RaceTime.ZERO` and `RaceTime.parse("4:11:47")`. From Java, `load` is `Race.Companion.load(...)` unless you mark it `@JvmStatic`; [Stage 8](lesson:neutral-service) covers that side.

The `data object`s in `Outcome` are objects too, with a readable `toString`: `DidNotFinish` prints `DidNotFinish`, while the plain `RaceRules` printed `dev.peloton.RaceRules@4eec7777`.

> [!KEY] Kotlin has no `static`: shared things live in an object
> A top-level `object` is a named singleton; a `companion object` holds a class's factories and constants, called through the class name.

```quiz
? `RaceTime.parse("4:11:47")` is in `RaceTime`'s companion object. Why not make it a constructor?
- Value classes can't have constructors
- Companion functions are compiled to faster bytecode than constructors
+ A named factory says what it does with its input, and the constructor stays a plain "seconds in"
> `RaceTime(15_107)` and `RaceTime.parse("4:11:47")` both build a time, but from different inputs. A companion-object function can have a name that says which one you're using.
```

> [!TAKEAWAYS]
> - **A Kotlin class declares its properties in its primary constructor**, and a computed property with a `get()` is worked out on every read, so it can never go stale.
> - **A data class adds `equals`, `hashCode`, `toString`, `copy` and destructuring**: like a Java record, plus `copy(sprint = 20)` and default parameter values.
> - **A value class such as `RaceTime` gives a number its own type**: the compiler rejects `winner + 41`, and the JVM still stores a plain `int`.
> - **Enums and sealed interfaces both model a closed list**: an enum when every case has the same shape, a sealed interface when the cases carry different data.
> - **A `when` over a sealed type with no `else` is checked again whenever a case is added**, so the compiler finds every place that needs to handle it.
> - **Kotlin has no `static`**: an `object` is a named singleton, a companion object holds a class's factories, and `const val` makes a compile-time constant.

```quiz
? Positional destructuring `val (bib, kom) = result` compiles, but `kom` holds the `outcome`. Why?
- `kom` is a reserved word in destructuring
+ Positional destructuring calls `component1()`, `component2()` in constructor order and ignores your variable names
- Data classes destructure in alphabetical order of property names
> `outcome` is `StageResult`'s second constructor parameter, so `component2()` returns it. Kotlin 2.5.0's name-based form, `(val kom, val sprint) = result`, matches by name instead.

? `describe` has a branch for each of the four outcomes and no `else`. A teammate adds `data object Disqualified : Outcome`. What happens?
- `describe` returns an empty string for disqualified riders
- The program throws a `NoWhenBranchMatchedException` the first time a rider is disqualified
+ The build fails until `describe` gets a branch for `Disqualified`
> The compiler knows every subtype of a sealed interface, so it checks that the `when` covers them all. A new subtype is a compile error, not a surprise in production.

? Which of these can be a `const val`?
+ `val YOUNG_RIDER_BORN_FROM = 2001`
- `val ZERO = RaceTime(0)`
- `val FLAT_POINTS = listOf(50, 30, 20)`
> Only primitives and `String` can be compile-time constants. A value class or a `List` is built at run time, so it stays a plain `val`.

? What does `@JvmInline value class RaceTime(val seconds: Int)` cost at run time, compared with a plain `Int`?
- One extra object per time, like any wrapper class
- A lookup on every call, because functions get mangled names
+ Usually nothing: a `RaceTime` property or parameter is compiled to an `int`
> The compiler replaces `RaceTime` with its `int` wherever it can, as `javap` shows. The mangled names are fixed at compile time and cost nothing when the code runs.
```
