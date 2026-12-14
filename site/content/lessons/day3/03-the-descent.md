---
title: "Stage 7 · The Descent: Handle Bad Input Without Crashing"
short: The Descent
number: "3.3"
day: 3
kind: lab
minutes: 100
summary: "Check the jury's hand-typed result files, reporting every problem with its line number instead of crashing on the first, using require, runCatching, a sealed Problem type and a Checked<out T> result."
objectives:
  - Make a function refuse bad arguments with `require`
  - Turn an exception into `null` with `runCatching { … }.getOrNull()`
  - Model every way a line can be wrong as a sealed `Problem` type
  - Return `Checked<out T>` with `Valid` and `Invalid`, and explain why `Invalid` is a `Checked<Nothing>`
  - Choose between an exception, `null` and a sealed result with one rule
start: checkpoints/06-route-book
solution: checkpoints/07-descent
---

The descent is where races are lost: one bad line and you're in the ditch. Peloton's parsers ride the same way. Feed `parseResult` a typo and it throws, and the rest of the file is never read. At the finish of stage 5, the jury typed a correction file by hand, and it has six mistakes on six different lines. By the end of this stage, `validate` reads a jury file and either confirms it or lists every problem with its line number, and you'll have one rule for when to throw, when to return `null` and when to return a sealed result.

## Step 1: Make `parseTime` keep its promise

`parseTime` promises to read `h:mm:ss`. What does it do with `4:61:05`? Find out with a test. Create `src/test/kotlin/dev/peloton/CheckedTest.kt` (it has every import this stage needs, so some are unused for now):

```kotlin title="CheckedTest.kt"
package dev.peloton

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class CheckedTest {
    private val race = Race.load()

    @Test
    fun `parseTime rejects 61 minutes`() {
        assertFailsWith<IllegalArgumentException> { parseTime("4:61:05") }
    }
}
```

```console
$ ./gradlew -q test
CheckedTest > parseTime rejects 61 minutes() FAILED
    org.opentest4j.AssertionFailedError: Expected an exception of class java.lang.IllegalArgumentException to be thrown, but was completed successfully with the result: <18065>.
❌ 1 of 47 tests failed
```

(Trimmed: Gradle's failure summary follows.) 18,065 seconds is 5:01:05. The typo became a believable time, which is worse than a crash.

<!-- screenshot: intellij-test-failure-61-minutes · the Run tool window with the failing test parseTime rejects 61 minutes and the message ending in <18065> -->

Add one line to `parseTime` in `RaceTime.kt`, after the destructuring:

```kotlin title="RaceTime.kt"
    val (hours, minutes, seconds) = parts.map { it.toInt() }
    require(minutes in 0..59 && seconds in 0..59) { "Minutes and seconds must be 0–59 in '$text'" }
```

```console
$ ./gradlew -q test
✅ 47 tests passed
```

`require` throws `IllegalArgumentException` when the caller passed something wrong. You met its sibling `check` in the route book: it throws `IllegalStateException` when the object's own state is wrong. Both take a lazy message, so the string is only built when the check fails.

```quiz
? Why is `require` a better fit than `check` in `parseTime`?
+ The problem is the argument the caller passed, and `require` says so with an `IllegalArgumentException`
- `require` is faster because its message is lazy
- `check` can only be used inside classes
> Use `require` for bad arguments and `check` for bad state. Both have lazy messages; the difference is which exception they throw, and so whose mistake it reports.
```

## Step 2: Turn "not a time" into `null`

The checker you're about to write needs to ask "is this text a time?" without a crash. Wrap the throwing function. Add this to the end of `RaceTime.kt`:

```kotlin title="RaceTime.kt"
/** Like [RaceTime.parse], but returns null instead of throwing for text that isn't a time. */
fun RaceTime.Companion.parseOrNull(text: String): RaceTime? = runCatching { parse(text) }.getOrNull()
```

Two things are new. `runCatching { … }` runs the block and catches whatever it throws, returning a `Result` that's either the value or the exception; `getOrNull()` keeps the value and turns the exception into `null`. And `RaceTime.Companion.parseOrNull` is an extension on the companion object, so you call it like a static method: `RaceTime.parseOrNull("4:2x:05")`. The standard library uses the same naming habit: `toInt()` throws, `toIntOrNull()` doesn't.

Add a test inside `CheckedTest`:

```kotlin title="CheckedTest.kt"
    @Test
    fun `parseOrNull returns null instead of throwing`() {
        assertEquals(RaceTime(16_145), RaceTime.parseOrNull("4:29:05"))
        assertNull(RaceTime.parseOrNull("4:2x:05"))
    }
```

```console
$ ./gradlew -q test
✅ 48 tests passed
```

> [!WARNING]
> `runCatching` catches every exception, including ones you never meant to hide. Keep its block as small as `parse(text)`, so the only thing it can swallow is "this isn't a time".

## Step 3: Name every problem with a sealed type

`null` says "no", but the jury needs to know **why** and **where**. Think of a doctor's chart: not just "unwell", but a list of findings, each with a name. Create `src/main/kotlin/dev/peloton/Checked.kt` with one data class per kind of problem. Each one carries its line number and builds its own message:

```kotlin title="Checked.kt"
package dev.peloton

/** One thing wrong with one line of a results file. */
sealed interface Problem {
    val line: Int
    val message: String

    data class MissingFields(override val line: Int, val found: Int) : Problem {
        override val message get() = "expected 6 fields but found $found"
    }

    data class NotANumber(override val line: Int, val field: String, val text: String) : Problem {
        override val message get() = "$field '$text' is not a number"
    }

    data class NegativeNumber(override val line: Int, val field: String, val value: Int) : Problem {
        override val message get() = "$field can't be negative ($value)"
    }

    data class MissingTime(override val line: Int) : Problem {
        override val message get() = "a rider who finished needs a time"
    }

    data class BadTime(override val line: Int, val text: String) : Problem {
        override val message get() = "'$text' is not a time (h:mm:ss)"
    }

    data class UnknownStatus(override val line: Int, val status: String) : Problem {
        override val message get() = "unknown status '$status' (expected DNF, DNS or OTL)"
    }

    data class UnknownRider(override val line: Int, val bib: Int) : Problem {
        override val message get() = "bib $bib is not on the start list"
    }

    data class DuplicateRider(override val line: Int, val bib: Int, val firstLine: Int) : Problem {
        override val message get() = "bib $bib already appears on line $firstLine"
    }
}
```

Now the result type. A check either produces a value or a list of problems, never both:

```kotlin title="Checked.kt"
/**
 * Either a value, or every problem that stopped us building it.
 * `out T` and `Nothing` let one Invalid stand in for any Checked<T>.
 */
sealed interface Checked<out T> {
    data class Valid<T>(val value: T) : Checked<T>
    data class Invalid(val problems: List<Problem>) : Checked<Nothing>
}
```

`Invalid` has no value, so its type argument is `Nothing`, the type with no values at all. `Nothing` is a subtype of every type, and `out T` says that a `Checked<Nothing>` may be used wherever a `Checked<StageResult>` (or any other `Checked<T>`) is expected. Add a test that proves it:

```kotlin title="CheckedTest.kt"
    @Test
    fun `one Invalid can stand in for any Checked type`() {
        val invalid = Checked.Invalid(listOf(Problem.UnknownRider(1, 999)))
        val results: Checked<List<StageResult>> = invalid
        val rider: Checked<Rider> = invalid
        assertEquals<Any>(results, rider)
    }
```

`./gradlew -q test` prints `✅ 49 tests passed`. Now delete the `out` in `Checked<out T>` and run the tests again:

```console
$ ./gradlew -q test
e: file:///…/src/test/kotlin/dev/peloton/CheckedTest.kt:26:51 Initializer type mismatch: expected 'Checked<List<StageResult>>', actual 'Checked.Invalid'.
e: file:///…/src/test/kotlin/dev/peloton/CheckedTest.kt:27:37 Initializer type mismatch: expected 'Checked<Rider>', actual 'Checked.Invalid'.
```

(Trimmed.) Put `out` back.

> [!KEY] `out T` plus `Nothing` makes one failure fit every result type
> `Invalid` is a `Checked<Nothing>`, and because `Checked` is covariant (`out T`), it's also a `Checked<StageResult>`, a `Checked<Rider>` and so on. One failure class serves every check you'll ever write.

```quiz
? `Checked.Invalid` extends `Checked<Nothing>`. Why not `Checked<Any>`?
+ `Nothing` is a subtype of every type, so with `out T` an `Invalid` fits any `Checked<T>`; `Checked<Any>` would fit only `Checked<Any>`
- `Nothing` uses less memory than `Any`
- `Any` can't be used as a type argument of a sealed interface
> With `out T`, `Checked<A>` is a subtype of `Checked<B>` whenever `A` is a subtype of `B`. Only `Nothing` is a subtype of everything, so only `Checked<Nothing>` can stand in for every result type.
```

## Step 4: Check one line, and keep going

Write `checkLine` at the end of `Checked.kt`:

```kotlin title="Checked.kt"
/** Checks one line: collects every problem on it, and builds the result only if there are none. */
fun checkLine(line: Int, text: String, race: Race): Checked<StageResult>
```

The rules, in order:

1. Not exactly 6 fields? Return `Invalid` with one `MissingFields` at once: there's nothing sensible left to check.
2. Otherwise **collect** problems, don't stop at the first: `bib`, `bonus`, `sprint` and `kom` must be whole numbers (`NotANumber`) and not negative (`NegativeNumber`); the bib must be on the start list (`UnknownRider`); a normal finisher or an OTL rider needs a time (`MissingTime`); a time that's present must parse (`BadTime`); the status must be blank, `DNF`, `DNS` or `OTL` (`UnknownStatus`).
3. No problems? Then `parseResult(text)` is safe: return `Valid` with its result.

> [!HINT] How do I collect problems without a mutable variable outside?
> `buildList { … }` is to lists what `buildString` is to strings: inside the block you call `add(…)`, and it returns the finished `List`. A local function inside the block, `fun checkNumber(field: String, text: String): Int?`, can add a problem and still return the number, so you can look the bib up.

> [!HINT] Five fields have names, the sixth doesn't
> `val (bibText, timeText, bonusText, sprintText, komText) = fields` works because lists have `component1()` to `component5()`. There's no `component6()`, so take the status with `fields[5]`. For the time, `RaceTime.parseOrNull(timeText) == null` is your `BadTime` test.

> [!ANSWER]
> ```kotlin title="Checked.kt"
> fun checkLine(line: Int, text: String, race: Race): Checked<StageResult> {
>     val fields = text.split(",").map { it.trim() }
>     if (fields.size != 6) return Checked.Invalid(listOf(Problem.MissingFields(line, fields.size)))
>     val (bibText, timeText, bonusText, sprintText, komText) = fields
>     val status = fields[5]
>
>     val problems = buildList {
>         fun checkNumber(field: String, text: String): Int? {
>             val value = text.toIntOrNull()
>             when {
>                 value == null -> add(Problem.NotANumber(line, field, text))
>                 value < 0 -> add(Problem.NegativeNumber(line, field, value))
>             }
>             return value
>         }
>
>         val bib = checkNumber("bib", bibText)
>         if (bib != null && race.rider(bib) == null) add(Problem.UnknownRider(line, bib))
>         when {
>             timeText.isEmpty() && status in setOf("", "OTL") -> add(Problem.MissingTime(line))
>             timeText.isNotEmpty() && RaceTime.parseOrNull(timeText) == null -> add(Problem.BadTime(line, timeText))
>         }
>         checkNumber("bonus", bonusText)
>         checkNumber("sprint", sprintText)
>         checkNumber("kom", komText)
>         if (status !in setOf("", "DNF", "DNS", "OTL")) add(Problem.UnknownStatus(line, status))
>     }
>
>     if (problems.isNotEmpty()) return Checked.Invalid(problems)
>     val result = parseResult(text) ?: error("Line $line passed every check but didn't parse")
>     return Checked.Valid(result)
> }
> ```

Add the test. `assertIs` checks the type and smart-casts `checked`, so the next line can read `problems`:

```kotlin title="CheckedTest.kt"
    @Test
    fun `one line can have several problems`() {
        val checked = checkLine(9, "999,4:2x:05,-4,0,0,DSQ", race)
        assertIs<Checked.Invalid>(checked)
        assertEquals(4, checked.problems.size)
    }
```

`./gradlew -q test` prints `✅ 50 tests passed`.

```quiz
? The last line of `checkLine` calls `error("Line $line passed every check but didn't parse")`. Why is an exception right here, when the rest of the function avoids them?
+ If every check passed and `parseResult` still fails, Peloton has a bug, and no jury member can fix that by editing the file
- `error` is the only way to return `Nothing` from a function
- Exceptions are faster than building another `Invalid`
> Problems in the file are expected, so they become values the jury can read. A check that disagrees with the parser is a programmer's mistake, so it should fail loudly.
```

## Step 5: Check the whole file

Some problems only show up across lines: the same bib twice. Add `checkResults` to `Checked.kt`. It skips blank lines, comments and the header, runs `checkLine` on the rest, and remembers the first line of each bib:

```kotlin title="Checked.kt"
/** Checks a whole results file and reports every problem, instead of stopping at the first. */
fun checkResults(lines: List<String>, race: Race): Checked<List<StageResult>> {
    val results = mutableListOf<StageResult>()
    val problems = mutableListOf<Problem>()
    val firstLineOf = mutableMapOf<Int, Int>()

    for ((index, text) in lines.withIndex()) {
        val lineNumber = index + 1
        if (text.isBlank() || text.startsWith("#") || text.startsWith("bib,")) continue
        when (val checked = checkLine(lineNumber, text, race)) {
            is Checked.Invalid -> problems += checked.problems
            is Checked.Valid -> {
                val result = checked.value
                val first = firstLineOf.putIfAbsent(result.bib, lineNumber)
                if (first != null) problems += Problem.DuplicateRider(lineNumber, result.bib, first)
                else results += result
            }
        }
    }
    return if (problems.isEmpty()) Checked.Valid(results) else Checked.Invalid(problems)
}
```

The `when` has no `else`: `Checked` is sealed, so the compiler knows `Invalid` and `Valid` are the only cases. Now copy the jury's files and the full test file from the solution. The test file has the four tests you wrote plus two that read the jury files:

```console
$ cp -R ../07-descent/data/inbox data/
$ cp ../07-descent/src/test/kotlin/dev/peloton/CheckedTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 52 tests passed
```

## Step 6: Give the jury a `validate` command

Add `import java.io.File` to `Main.kt`, the branch `"validate" -> args.drop(1).forEach { printValidation(race, File(it)) }` to `main` (and `| validate <file>…` to the usage line), and this function:

```kotlin title="Main.kt"
fun printValidation(race: Race, file: File) {
    when (val checked = checkResults(file.readLines(), race)) {
        is Checked.Invalid -> {
            val count = checked.problems.size
            println("❌ ${file.path} · $count ${if (count == 1) "problem" else "problems"}")
            for (problem in checked.problems) println("   line ${problem.line.toString().padEnd(3)} ${problem.message}")
        }
        is Checked.Valid -> {
            val stage = Regex("""stage-(\d+)""").find(file.name)?.groupValues?.get(1)?.toInt()
            val official = stage?.let { race.results(it) }.orEmpty()
            val changes = official.zip(checked.value).filter { (before, after) -> before != after }
            println("✅ ${file.path} · ${checked.value.size} results · ${changes.size} changed from the official stage ${stage ?: "?"} results")
            for ((before, after) in changes) println("   ${race.nameOf(after.bib)}: $before → $after")
        }
    }
}
```

For a valid file, it compares the correction with the official results, line by line, and shows what changed. Run it on both jury files:

```console
$ ./gradlew -q run --args="validate data/inbox/stage-3-jury.csv data/inbox/stage-5-jury.csv"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
✅ data/inbox/stage-3-jury.csv · 72 results · 1 changed from the official stage 3 results
   Emil Sandvik: StageResult(bib=45, outcome=Finished(time=3:58:43, bonus=3), sprint=20, kom=8) → StageResult(bib=45, outcome=Finished(time=3:58:43, bonus=0), sprint=0, kom=8)
❌ data/inbox/stage-5-jury.csv · 6 problems
   line 5   bib 999 is not on the start list
   line 6   '4:2x:05' is not a time (h:mm:ss)
   line 7   bib 13 already appears on line 3
   line 8   bonus can't be negative (-4)
   line 9   unknown status 'DSQ' (expected DNF, DNS or OTL)
   line 10  expected 6 fields but found 2
```


The stage 3 file is a real jury decision: Emil Sandvik was relegated in the sprint and lost his bonus and sprint points. The stage 5 file gets a full list of problems in one pass, so the jury can fix them all at once. Now ask for a file that doesn't exist:

```console
$ ./gradlew -q run --args="validate data/inbox/nope.csv"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Exception in thread "main" java.io.FileNotFoundException: data/inbox/nope.csv (No such file or directory)
```

(Trimmed.) That's still an exception, and that's right: a missing file isn't a mistake on a line, and nothing `checkResults` returns could describe it.

> [!KEY] Ask who will act on the failure
> If it's a bug or a broken environment that nobody can fix where it happens, **throw** (`require`, `check`, `error`). If "no answer" is all the caller needs, **return `null`** (`parseOrNull`). If the caller needs to know why, and act on it, **return a sealed result** (`Checked`).

> [!NOTE]
> Kotlin's designers are exploring "rich errors", error types built into the language. Nothing has shipped as of Kotlin 2.5.0 and there's no compiler flag for it, so a sealed type like `Checked` is how you model errors as values today.

```quiz
? A new `RaceTime.parse` caller only needs to know whether a text field holds a valid time, and then moves on. Which style fits?
+ `RaceTime.parseOrNull`, because "not a time" needs no explanation here
- A sealed result with one subclass per kind of bad time
- Let `parse` throw and catch the exception at the caller
> When the only question is "is there an answer?", `null` says it with the least ceremony, and the compiler makes the caller handle it. A sealed result earns its place when the caller needs the reasons.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 52 tests passed`
- [ ] `validate data/inbox/stage-5-jury.csv` lists six problems, each with its line number
- [ ] `validate data/inbox/stage-3-jury.csv` shows Emil Sandvik's one change
- [ ] You can say when Peloton throws, when it returns `null` and when it returns `Checked`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · A rider who didn't finish has no time
> A `DNF` or `DNS` rider never crossed the line, so a time on their line is a typo. Add a `TimeWithoutFinish` problem with the message `"a DNF rider can't have a time"` (or `DNS`), and a test showing that `checkLine(4, "61,4:29:05,0,0,0,DNF", race)` returns exactly that one problem. Done when `./gradlew -q test` prints `✅ 53 tests passed`.
>
> > [!HINT] Where does the new rule go?
> > A new `data class` inside `Problem`, shaped like `UnknownStatus`, and a new branch in the `when` about the time in `checkLine`.
>
> > [!HINT] The condition
> > `timeText.isNotEmpty() && status in setOf("DNF", "DNS")`. Compare the whole result in the test: `assertEquals(Checked.Invalid(listOf(Problem.TimeWithoutFinish(4, "DNF"))), checked)`, which works because both are data classes.
>
> > [!ANSWER]
> > ```kotlin title="Checked.kt"
> > data class TimeWithoutFinish(override val line: Int, val status: String) : Problem {
> >     override val message get() = "a $status rider can't have a time"
> > }
> > ```
> >
> > In `checkLine`, after the `BadTime` branch:
> >
> > ```kotlin title="Checked.kt"
> > timeText.isNotEmpty() && status in setOf("DNF", "DNS") -> add(Problem.TimeWithoutFinish(line, status))
> > ```
> >
> > ```kotlin title="CheckedTest.kt"
> > @Test
> > fun `a rider who didn't finish can't have a time`() {
> >     val checked = checkLine(4, "61,4:29:05,0,0,0,DNF", race)
> >     assertEquals(Checked.Invalid(listOf(Problem.TimeWithoutFinish(4, "DNF"))), checked)
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 53 tests passed`, and both jury files validate exactly as before.

> [!CHALLENGE] Cat 2 · `map` for `Checked`
> Write `fun <T, R> Checked<T>.map(transform: (T) -> R): Checked<R>`: it transforms the value of a `Valid` and passes an `Invalid` through untouched. Test it on both jury files: the stage 3 file mapped with `{ it.size }` is `Checked.Valid(72)`, and the stage 5 file comes back equal to itself. Done when `./gradlew -q test` prints `✅ 53 tests passed`.
>
> > [!HINT] Two cases, no `else`
> > `when (this) { is Checked.Valid -> …; is Checked.Invalid -> … }`. A smart cast gives you `value` in the first branch.
>
> > [!HINT] Why can the `Invalid` branch return `this`?
> > It's a `Checked<Nothing>`, and with `out T` that's also a `Checked<R>`, whatever `R` is. In the test, compare with `assertEquals<Any>(…)`: the two sides have different type arguments, and without `<Any>` the compiler can't infer one type for both.
>
> > [!ANSWER]
> > ```kotlin title="Checked.kt"
> > /** Transforms the value of a Valid, and passes an Invalid through untouched. */
> > fun <T, R> Checked<T>.map(transform: (T) -> R): Checked<R> = when (this) {
> >     is Checked.Valid -> Checked.Valid(transform(value))
> >     is Checked.Invalid -> this
> > }
> > ```
> >
> > ```kotlin title="CheckedTest.kt"
> > @Test
> > fun `map changes a Valid value and passes an Invalid through`() {
> >     val stage3 = checkResults(File("data/inbox/stage-3-jury.csv").readLines(), race)
> >     assertEquals(Checked.Valid(72), stage3.map { it.size })
> >     val stage5 = checkResults(File("data/inbox/stage-5-jury.csv").readLines(), race)
> >     assertEquals<Any>(stage5, stage5.map { it.size })
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 53 tests passed`.

> [!CHALLENGE] Cat 1 · Nobody overtakes on the results sheet
> Results are in finishing order, so a finisher's time can never be lower than the time of the finisher above them. Add a `FasterThanAhead(line, time, ahead)` problem with the message `"$time is faster than the rider ahead ($ahead)"`, found by `checkResults`, and a test with three lines where the third rider (4:11:50) is faster than the second (4:11:55). Done when `./gradlew -q test` prints `✅ 53 tests passed` and every official file in `data/results/` still validates.
>
> > [!HINT] Why `checkResults` and not `checkLine`?
> > `checkLine` sees one line at a time. Only `checkResults` walks the file in order, so it can remember the last finisher's time in a `var timeAhead: RaceTime? = null`.
>
> > [!HINT] Which riders count?
> > Only normal finishers: `result.finished && result.time != null`. OTL riders have a time but finish behind everyone, and DNF riders have none. `RaceTime` is `Comparable`, so `time < ahead` works.
>
> > [!ANSWER]
> > ```kotlin title="Checked.kt"
> > data class FasterThanAhead(override val line: Int, val time: RaceTime, val ahead: RaceTime) : Problem {
> >     override val message get() = "$time is faster than the rider ahead ($ahead)"
> > }
> > ```
> >
> > In `checkResults`, declare `var timeAhead: RaceTime? = null` next to `firstLineOf`, and add this to the end of the `is Checked.Valid` branch:
> >
> > ```kotlin title="Checked.kt"
> > val time = result.time
> > if (result.finished && time != null) {
> >     val ahead = timeAhead
> >     if (ahead != null && time < ahead) problems += Problem.FasterThanAhead(lineNumber, time, ahead)
> >     timeAhead = time
> > }
> > ```
> >
> > ```kotlin title="CheckedTest.kt"
> > @Test
> > fun `a finisher can't be faster than the rider ahead`() {
> >     val lines = listOf("41,4:11:47,10,0,0,", "52,4:11:55,6,0,0,", "1,4:11:50,4,0,0,")
> >     assertEquals(
> >         Checked.Invalid(listOf(Problem.FasterThanAhead(3, RaceTime.parse("4:11:50"), RaceTime.parse("4:11:55")))),
> >         checkResults(lines, race),
> >     )
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 53 tests passed`. All seven official files still pass, for example:
> >
> > ```console
> > $ ./gradlew -q run --args="validate data/results/stage-4.csv"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > ✅ data/results/stage-4.csv · 72 results · 0 changed from the official stage 4 results
> > ```

> [!TAKEAWAYS]
> - **`require` rejects a bad argument and `check` rejects a bad state**: both throw (`IllegalArgumentException` and `IllegalStateException`) with a lazily built message.
> - **`runCatching { … }.getOrNull()` turns a throwing call into a nullable one**, as in `RaceTime.parseOrNull`; keep its block tiny, because it catches everything.
> - **A sealed `Problem` type names every way input can be wrong**, with the data and message each one needs, and a `when` over it needs no `else`.
> - **`Checked<out T>` with `Invalid : Checked<Nothing>` lets one failure type stand in for every result type**, because `Nothing` is a subtype of everything and `out` passes that on.
> - **Collecting problems instead of stopping at the first** lets `validate` report all six mistakes in the stage 5 jury file in one run.
> - **Choose by who acts on the failure**: throw for bugs and broken environments, return `null` when absence needs no reason, return a sealed result when the caller needs the reasons.

```quiz
? `parseTime("4:61:05")` used to return 18,065. What does it do after this stage?
+ It throws `IllegalArgumentException`, because `require` rejects 61 minutes
- It returns `null`
- It returns a `Checked.Invalid` with a `BadTime` problem
> `parseTime` still throws on bad input; that's its contract. Callers who want "no time" instead of an exception use `RaceTime.parseOrNull`, and the jury sees `BadTime` through `checkLine`.

? Why does `checkLine` return `Checked<StageResult>` instead of `StageResult?`
- `StageResult?` can't be used inside `buildList`
+ `null` could only say "this line is bad", but the jury needs every problem on the line, with its line number
- Nullable types are slower than sealed interfaces on the JVM
> A sealed result carries the reasons. `null` is fine when the caller only needs "yes or no", as with `parseOrNull`.

? `checkResults` handles `checkLine`'s result with `when (val checked = …) { is Checked.Invalid -> …; is Checked.Valid -> … }`. What happens if you add a third subclass to `Checked`?
- Nothing: the new case is silently ignored
+ That `when` stops compiling until you handle the new case, because `Checked` is sealed
- It compiles, and the new case throws at run time
> A `when` used as an expression or statement over a sealed type must cover every subclass. Adding one turns every incomplete `when` into a compile error, so no case is forgotten.

? The stage 5 jury file has six mistakes. How many runs of `validate` does it take to see them all?
+ One: `checkResults` collects every problem before it returns
- Six: each run stops at the first mistake
- Two: one for line problems and one for duplicate bibs
> `checkLine` collects every problem on a line and `checkResults` collects every line's problems, including duplicates, so one run reports all six.
```
