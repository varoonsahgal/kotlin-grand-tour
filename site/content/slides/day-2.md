---
day: 2
title: "Rolling Hills: Modelling with Types"
summary: Day 2 of the Kotlin Grand Tour. Classes, data classes, value classes, enums, sealed interfaces and objects; Stage 4 gives Peloton a typed model, Stage 5 builds the four jersey classifications, and the team car opens up the tests.
---

<!-- .cover -->
# Kotlin <em>Grand Tour</em>

Day 2 · Rolling Hills: modelling with types

One race, one app, Kotlin 2.5.0 on JDK 25

???
Welcome back. Yesterday Peloton learned to read the race; today it learns what the race *is*. Ask the room: who has had a bug where two `int`s got swapped, a user id passed as an order id? That's today's enemy.

---

<!-- .chalk -->
## Today's route

- **2.1** Road book · Classes and types
- **2.2** Stage 4 · Team Presentation: give the race a shape
- **2.3** Stage 5 · The Jerseys: four classifications
- **2.4** Team car · Testing Kotlin

???
About an hour for the road book, two hours for each stage, and an hour for testing. Lunch comes after Stage 4.

---

<!-- .big -->
Make the wrong state *impossible to write*.

???
The thread through the whole day. At the end of Day 1 a DNF could have a time and a finish could have none; nothing in the types stopped it. By lunch, those states won't compile.

---

<!-- .section -->
2.1 · Road book

## Classes and types

Six tools, each with one job in Peloton's race model.

---

## Classes and properties

```kotlin
class Race(
    val stages: List<Stage>,
    val riders: Map<Int, Rider>,
    private val results: Map<Int, List<StageResult>>,
)

val finished: Boolean  // in StageResult
    get() = outcome is Outcome.Finished
```

- Constructor `val`s are properties: fields, constructor and getters in one
- A **computed property** runs its `get()` on every read: it can't go stale

???
Analogy from the road book: a bike computer doesn't store your speed, it works it out every time you look. That's a computed property. Java equivalent of the class header: three fields, a constructor, two getters.

---

## Data classes and Java records

| | Java record | Kotlin data class |
|---|---|---|
| `equals`, `hashCode`, `toString` | ✅ | ✅ |
| A copy with one value changed | the constructor again | `copy(sprint = 20)` |
| Take it apart | record patterns (Java 21) | `val (bib, outcome) = result` |
| Default parameter values | no | `sprint: Int = 0` |

???
Most of this is familiar. The two things Java developers miss most are copy with named arguments and default values. `===` in Kotlin is Java's `==`.

---

<!-- .code -->
## Crosswinds: destructuring goes by position

Iñigo Sarasola's stage 4 result, two ways:

```kotlin
val (bib, kom) = result            // by position
// bib=41 kom=Finished(time=4:11:47, bonus=10)
```

```kotlin
(val kom, val sprint) = result     // Kotlin 2.5.0: by name
// kom=40 sprint=0
```

???
`component2()` of StageResult is the outcome, whatever you call the variable. Kotlin 2.5.0 made name-based destructuring the default for the new `(val a, val b)` form. Both outputs are real runs.

---

## Value classes: a number with a type

```kotlin
@JvmInline
value class RaceTime(val seconds: Int) : Comparable<RaceTime> {
    operator fun plus(other: RaceTime) = RaceTime(seconds + other.seconds)
    operator fun minus(other: RaceTime) = RaceTime(seconds - other.seconds)
    override fun compareTo(other: RaceTime) = seconds.compareTo(other.seconds)
    override fun toString() = formatTime(seconds)
}
```

`winner + 41` → `Argument type mismatch: actual type is 'Int', but 'RaceTime' was expected.`

???
Analogy: 5 euros and bib number 5 are both "5", but no shop takes a bib. Operators give `+` and `-`; Comparable gives `<`, `sorted()` and `minOf`.

---

## At run time, it's an `int`

```console
$ javap -p -cp build/classes/kotlin/main 'dev.peloton.Outcome$Finished'
  private final int time;
  public final int getTime-o3Zzp0U();
```

- The wrapper disappears: no object per time
- The mangled name keeps Java from passing any `int` as a `RaceTime`
- One property only; multi-field value classes are Experimental in 2.5

???
This is the slide that convinces Java developers. Same safety as a wrapper class, the cost of a primitive. Name mangling comes back in Stage 8 on Java interop.

---

<!-- .split -->
## A closed list: enum or sealed?

```kotlin
enum class StageType(
    val label: String,
    val finishPoints: List<Int>,
) {
    FLAT("Flat", listOf(50, 30, ...)),
    // HILLY, MOUNTAIN, TIME_TRIAL
}
```

Every case has the **same shape**

|||

```kotlin
sealed interface Outcome {
    data class Finished(
        val time: RaceTime,
        val bonus: Int,
    ) : Outcome
    data class OutsideTimeLimit(
        val time: RaceTime) : Outcome
    data object DidNotFinish : Outcome
    data object DidNotStart : Outcome
}
```

Each case has **its own shape**

???
The jury's form: four boxes, and only two have room for a time. With `time: Int?` and `status: String?` nothing stopped a DNF with a time. Now it can't be written.

---

<!-- .code -->
## No `else`: the compiler is watching

```kotlin
fun describe(outcome: Outcome): String = when (outcome) {
    is Outcome.Finished -> outcome.time.toString()
    is Outcome.OutsideTimeLimit -> "OTL"
    Outcome.DidNotFinish -> "DNF"
    Outcome.DidNotStart -> "DNS"
}
```

Add a fifth outcome: `'when' expression must be exhaustive. Add the 'Disqualified' branch or an 'else' branch.`

???
`is` smart-casts, so `outcome.time` works in the first branch. Objects need no `is`. Java 21 does this too with sealed interfaces and pattern-matching switch, so it should feel familiar.

---

## `object`, companion objects, `const val`

```kotlin
object RaceRules {
    const val YOUNG_RIDER_BORN_FROM = 2001
}
class Race(/* ... */) {
    companion object {
        fun load(dir: File = File("data")): Race { /* ... */ }
    }
}
```

- Kotlin has no `static`: shared things live in an object
- `const val`: primitives and `String` only, inlined at compile time

???
Analogy: the race has one jury, and everyone refers to it by name. From Java, `load` is `Race.Companion.load(...)` unless marked `@JvmStatic`. `const val BAD = listOf(50, 30)` fails: "Only primitive types and 'String' are allowed."

---

<!-- .quiz -->
## `val (bib, kom) = result`. What is in `kom`?

- The result's mountain points, 40
- The result's `outcome`, because positional destructuring ignores names {correct}
- Nothing: it doesn't compile

`component2()` is the second constructor parameter, `outcome`. Kotlin 2.5.0's `(val kom, val sprint) = result` matches by name.

???
Give them ten seconds. Most people say 40. The output on the earlier slide is the proof.

---

<!-- .section -->
2.2 · Stage

## Team Presentation

Replace loose `Int`s and `String`s with a typed race model.

---

<!-- .lab -->
## Stage 4 · Team Presentation

`checkpoints/03-intermediate-sprint` → `checkpoints/04-team-presentation`

- `RaceTime` value class, then `StageType` enum
- `Race` with `companion object { fun load() }`
- Sealed `Outcome`, then `StageResult` with computed properties
- Break it on purpose: a fifth `Outcome`

**Done when** `./gradlew -q test` prints `✅ 32 tests passed` and `stage 4` prints `🏁 Stage 4 · Mountain · 72 riders`

???
The tests stay at 26 through Step 4. In Step 5 they bring in three test files from the solution folder, two of which replace old versions. Common snag: forgetting to delete readRiders, readResults and readStages at the end.

---

## Let the compiler drive

Change `StageResult`, run the app, and get a to-do list: **19 errors in two files**

- `Unresolved reference 'status' on receiver of type 'StageResult'.`
- `Argument type mismatch: actual type is 'RaceTime', but 'Int' was expected.`
- `Smart cast to 'RaceTime' is impossible, because 'time' is a property that has an open or custom getter.`

Fix: `val time = result.time`, then check the local

???
The smart-cast error is the teaching moment: a computed property runs its getter on every read, so the compiler can't trust two reads to agree. A local val is read once. And `sum()` doesn't know RaceTime, so the team time folds from RaceTime.ZERO.

---

## Break it on purpose

```kotlin
    data object Disqualified : Outcome
```

- `Outcome.kt:13:42` and `StageResult.kt:12:17`, both with:
- `'when' expression must be exhaustive. Add the 'Disqualified' branch or an 'else' branch.`
- Two `when`s need an answer, and the compiler found both

???
Demo it live if you can. In IntelliJ, Alt+Enter on the red `when` offers "Add remaining branches". The Cat 2 climb makes DSQ real, including the one place the compiler can't find: parseResult's String `when`, which has an `else`.

---

<!-- .quiz -->
## `describe` ends with `else -> "?"`. You add `Disqualified`. What happens?

- The compiler still reports that the `when` must be exhaustive
- It doesn't compile: `else` isn't allowed over a sealed type
- It compiles, and disqualified riders quietly show as "?" {correct}

An `else` matches every case, including ones that don't exist yet.

???
This is why the `when`s over Outcome have no `else`. The `when` over a String in parseResult does need one.

---

<!-- .break -->
## 🍌 Feed zone · 60 minutes

Stage 5 after lunch: the jerseys

---

<!-- .section -->
2.3 · Stage

## The Jerseys

General, points, mountains and young rider classifications, on Stage 4's types.

---

<!-- .lab -->
## Stage 5 · The Jerseys

`checkpoints/04-team-presentation` → `checkpoints/05-the-jerseys`

- `generalClassification` and the `gc` command, with and without bonuses
- `yellow`: who led after each stage
- Points and mountains, the `Jersey` enum, the `jerseys` command
- `object RaceRules` and the white jersey

**Done when** `./gradlew -q test` prints `✅ 40 tests passed` and `jerseys` names four different riders

???
Point them at data/README.md first: every rule in its jersey table becomes a few lines of Kotlin. ClassificationsTest only compiles at the end, so they check each step by running a command.

---

<!-- .code -->
## Decided by one second

```console
$ ./gradlew -q run --args="gc"
🟡 General classification after stage 7
  1  Andrés Quintanar     Sealed Class Racing  24:48:21
  2  Mats Halvorsen       Coroutine Cycling       +0:01
  3  Jonas Vermeulen      Extension Velo          +0:43
...
$ ./gradlew -q run --args="gc --no-bonuses"
🟡 General classification after stage 7 · without bonus seconds
  1  Mats Halvorsen       Coroutine Cycling    24:48:41
  2  Andrés Quintanar     Sealed Class Racing     +0:03
...
```

???
The 🚴 banner line is trimmed from both runs. Quintanar collected 23 bonus seconds, Halvorsen 19: a 4-second swing turned a 3-second deficit into a 1-second win.

---

## One case of a sealed type: `as?`

```kotlin
private fun classifiedTime(
    result: StageResult,
    withBonuses: Boolean,
): RaceTime? {
    val finished = result.outcome as? Outcome.Finished ?: return null
    return if (withBonuses) finished.time - RaceTime(finished.bonus)
    else finished.time
}
```

- `as?` gives the `Finished` or `null`; `?: return null` stops there
- Everything after it is smart-cast to `Finished`

???
When only one case matters, this is shorter than a `when`. Only Finished has bonus seconds, and OTL riders aren't classified, so this is the whole rule.

---

## The tie rule, as code

```kotlin
.sortedWith(compareBy<Pair<Int, RaceTime>> { it.second }
    .thenBy { placeSum(it.first) })
```

```text
   after stage 6  Mats Halvorsen       by 0s over Andrés Quintanar
```

- Same total time after stage 6: places add up to 51 against 54
- `thenBy` is only asked when the first selector ties

???
Read the README's rule off the code: lowest time, then lowest sum of stage places. Ask: what if we used sortedBy alone? Hold the answer for the team car: it's the exercise.

---

<!-- .code -->
## Four jerseys, four riders

```console
$ ./gradlew -q run --args="jerseys"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏆 Jerseys after stage 7
   🟡 General classification  Andrés Quintanar (Sealed Class Racing)
   🟢 Points                  Kai Lindqvist (Lambda Velo)
   🔴 Mountains               Iñigo Sarasola (Smart Cast CC)
   ⚪ Best young rider        Jonas Vermeulen (Extension Velo)
```

???
`for ((jersey, rider) in jerseys(race))` destructures each map entry. The white jersey uses copy(gap = ...) so Vermeulen's gap is zero, not his 43 seconds to Quintanar. After stage 4, Sarasola wears yellow and polka dot at once.

---

<!-- .quiz -->
## Halvorsen leads by 3s without bonuses; Quintanar by 1s with them. How many more bonus seconds did Quintanar collect?

- 1
- 3
- 4 {correct}

A 4-second swing: 23 bonus seconds against 19.

???
Quick arithmetic, but it checks they understand what the bonus does to the total.

---

<!-- .section -->
2.4 · Team car

## Testing Kotlin

How the tests you've run all week work, and how to read one that fails.

---

## How the tests are wired

- `testImplementation(kotlin("test"))` plus `useJUnitPlatform()`
- The Kotlin Gradle plugin adds `kotlin-test-junit5`: JUnit Jupiter 5.10.1
- `kotlin.test.Test` compiles to `org.junit.jupiter.api.Test`
- Four assertions in 40 tests: `assertEquals`, `assertNull`, `assertTrue`, `assertFailsWith`
- `✅ 40 tests passed` comes from a test listener in `build.gradle.kts`

???
Backtick names make each test a sentence about a race rule. Kotest 6.2.7 and MockK 1.14.13 are the libraries many teams add; this course doesn't need them.

---

## Running one test

```console
$ ./gradlew -q test --tests 'dev.peloton.ClassificationsTest'
✅ 8 tests passed
$ ./gradlew -q test --tests '*jersey*'
✅ 4 tests passed
$ ./gradlew -q test
$ ./gradlew -q test --rerun
✅ 40 tests passed
```

A second run with nothing changed prints nothing: Gradle skips the up-to-date task

???
The empty line is the one that surprises people. Also: a misspelled filter prints "✅ 0 tests passed" before Gradle fails with "No tests found for given includes".

---

## Reading a failure

```text
ClassificationsTest > Andrés Quintanar wins the race by one second() FAILED
    org.opentest4j.AssertionFailedError: expected: <0:00:02> but was: <0:00:01>
❌ 1 of 40 tests failed
```

- Which test, then expected, then actual, then the summary
- Everything below is Gradle's footer; the HTML report has the stack trace

???
The times print as times because RaceTime overrides toString. Day 2's types make test failures readable too.

---

<!-- .big -->
40 tests pass *without* the tie rule. Write the 41st.

???
The exercise: a test for "a tie goes to the lower sum of stage places". The stage-6 tie can't catch the bug, because Halvorsen was ahead on stage 1 anyway. After stage 3, Quintanar and Brekke are both +0:02; with sortedBy alone, Brekke jumps ahead. Their test should fail with "expected: <Andrés Quintanar> but was: <Lars Brekke>".

---

<!-- .takeaways -->
## Day 2 debrief

- **A value class gives a number its own type** and still runs as an `int`
- **Sealed interfaces make wrong states impossible to write**, and a `when` with no `else` finds every place a new case must be handled
- **Change the model, then let the compiler drive**: 19 errors, one to-do list
- **`compareBy { … }.thenBy { … }` writes a tie rule as code**
- **A test you haven't seen fail hasn't proved anything**

???
Ask each person for the one idea they'd tell a colleague. The Takeaways page collects every lesson's list.

---

<!-- .end -->
## See you in <em>the mountains</em>

Tomorrow: extension functions, a route-book DSL, errors as values and Java interop
