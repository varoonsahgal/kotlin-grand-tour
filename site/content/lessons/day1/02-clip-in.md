---
title: "Stage 1 · Clip In: Your First Kotlin Functions"
short: Clip In
number: "1.2"
day: 1
kind: lab
minutes: 75
summary: Check your machine, open Peloton in IntelliJ IDEA or VS Code, and turn nine red tests green by writing four small functions that format and parse race times.
objectives:
  - Open a Kotlin Gradle project and run its tests and its app from the IDE and the terminal
  - Write functions with block bodies, expression bodies and a private helper
  - Validate an argument with require and read a failing test's message
  - Avoid integer division when the answer should be a Double
  - Compare Java converted to Kotlin with idiomatic Kotlin
start: starter
solution: checkpoints/01-prologue
---

Time to clip in. Peloton's starter compiles and runs, but its four race-time functions are empty, so all nine tests fail. By the end of this stage they pass, and Peloton prints Stage 2's winning time, average speed and the gap to the last rider. Along the way you'll read real compiler errors and test failures, because that's how Kotlin talks to you all week.

## Step 1: Check your machine and open the project

From the repository's top folder, run the pre-race check:

```console
$ scripts/preflight.sh
🚴 Kotlin Grand Tour · pre-race check
  ✅ java 25
  ✅ git
  ✅ Gradle 9.9.4 (wrapper)
  ✅ IntelliJ IDEA

🟢 Ready to roll.
```

The IDE line depends on what you've installed: VS Code users see `✅ VS Code + Kotlin by JetBrains`. A 🟡 line is a warning you can live with; a ❌ line needs fixing first (the [setup page](page:setup) has the fixes).

Now open the `starter` folder itself, not the repository's top folder, because each project folder is its own Gradle build:

- **IntelliJ IDEA:** *File › Open…*, select `starter`, and trust the project. IntelliJ imports the Gradle build on its own.
- **VS Code:** *File › Open Folder…* and select `starter`. VS Code offers the recommended **Kotlin by JetBrains** extension; install it if you haven't. It's Alpha, and large (about 1.1 GB installed), because it bundles its own language server.

The first import takes a while: Gradle downloads the Kotlin compiler, and a JDK 25 if it can't find one. Then look around:

| File | What's in it |
|---|---|
| `src/main/kotlin/dev/peloton/RaceTime.kt` | Four functions, each a one-line `TODO`. You'll fill them in. |
| `src/main/kotlin/dev/peloton/Main.kt` | The app: prints a summary of Stage 2 using those four functions |
| `src/test/kotlin/dev/peloton/RaceTimeTest.kt` | Nine tests that say exactly what the functions must do |
| `src/main/java/dev/peloton/legacy/LegacyGapFormatter.java` | The old Java gap formatter, for the optional Step 8 |
| `data/` | The race: riders, stages and results (Stage 2 starts reading them) |

<!-- screenshot: intellij-starter-open · the starter project in IntelliJ IDEA, RaceTime.kt open with its four TODO functions, the Project tool window showing src/main/kotlin, src/main/java and data -->

## Step 2: Watch the tests fail

Open a terminal in the IDE ({{key:terminal}} in IntelliJ, {{key:vsc-terminal}} in VS Code) and run the tests:

```console
$ ./gradlew -q test
RaceTimeTest > a gap under an hour shows minutes and seconds() FAILED
    kotlin.NotImplementedError: An operation is not implemented: format a gap

RaceTimeTest > average speed is km per hour() FAILED
    kotlin.NotImplementedError: An operation is not implemented: compute an average speed

RaceTimeTest > pads minutes and seconds but not hours() FAILED
    kotlin.NotImplementedError: An operation is not implemented: format a race time
...
❌ 9 of 9 tests failed
```

(Trimmed: all nine failures are listed, in an order that can change from run to run, followed by Gradle's `BUILD FAILED` report.) You can run the same tests from the IDE:

- **IntelliJ IDEA:** open `RaceTimeTest.kt` and click the green ▶ in the gutter next to `class RaceTimeTest`.
- **VS Code:** *Terminal › Run Task…* › **Peloton: test**, which runs `./gradlew -q test` for you.

<!-- screenshot: intellij-test-gutter · the green run icons in the gutter next to class RaceTimeTest and each test function -->

Each function body is `TODO("format a race time")`. `TODO()` is a standard-library function that throws `NotImplementedError` with your text. Its return type is `Nothing`, a type that fits wherever any type is expected, so the starter compiles even though no function returns a real value.

Try the app too:

```console
$ ./gradlew -q run
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Exception in thread "main" kotlin.NotImplementedError: An operation is not implemented: parse a race time
	at dev.peloton.RaceTimeKt.parseTime(RaceTime.kt:7)
	at dev.peloton.MainKt.main(Main.kt:9)
	at dev.peloton.MainKt.main(Main.kt)
```

Notice `RaceTimeKt` and `MainKt`: the classes that [top-level functions compile into](lesson:why-kotlin#top-level-functions-live-in-racetimekt).

> [!KEY] `TODO()` compiles anywhere and fails when it runs
> `TODO()` returns `Nothing`, so it fits any return type and keeps the build green while you sketch. The moment it runs, it throws `NotImplementedError` with your message.

```quiz
? `fun formatTime(totalSeconds: Int): String = TODO("format a race time")` compiles without returning a `String`. Why?
- The compiler skips type checks for functions that contain `TODO`
- `TODO()` returns an empty string until you replace it
+ `TODO()` has the return type `Nothing`, which fits wherever any type is expected
> `Nothing` means "this never returns normally", so it can stand in for a `String`, an `Int` or anything else. At run time `TODO()` throws `NotImplementedError` instead of returning.
```

## Step 3: Format a race time

`formatTime(15332)` must return `"4:15:32"`: hours unpadded, minutes and seconds always two digits. Replace the first `TODO` with a block body, and add a small `private` helper at the bottom of the file:

```kotlin title="RaceTime.kt"
fun formatTime(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return "$hours:${twoDigits(minutes)}:${twoDigits(seconds)}"
}

// ... the other three functions ...

private fun twoDigits(n: Int): String = n.toString().padStart(2, '0')
```

A `private` top-level function is visible only inside its file. `padStart(2, '0')` pads on the left to two characters. If you skip it and write `"$hours:$minutes:$seconds"`, a test tells you straight away:

```text
RaceTimeTest > pads minutes and seconds but not hours() FAILED
    org.opentest4j.AssertionFailedError: expected: <0:09:58> but was: <0:9:58>
```

With `twoDigits` in place, two tests pass:

```console
$ ./gradlew -q test
...
❌ 7 of 9 tests failed
```

## Step 4: Parse a race time

`parseTime` goes the other way: `" 0:09:58 "` becomes `598`, and anything without three parts, such as `"15:32"`, must throw `IllegalArgumentException`. Write it:

```kotlin title="RaceTime.kt"
fun parseTime(text: String): Int {
    // trim, split on ":", check there are three parts, convert, add up
}
```

> [!HINT] How do I turn `"4:15:32"` into three numbers?
> `text.trim().split(":")` gives a `List<String>`. `.map { it.toInt() }` turns it into a `List<Int>`: `it` is the name Kotlin gives a lambda's single parameter.

> [!HINT] How do I get three variables out of a list?
> A **destructuring declaration** does it in one line: `val (hours, minutes, seconds) = parts.map { it.toInt() }`. For the check, `require(condition) { "message" }` throws `IllegalArgumentException` with your message when the condition is false.

> [!ANSWER]
> ```kotlin title="RaceTime.kt"
> fun parseTime(text: String): Int {
>     val parts = text.trim().split(":")
>     require(parts.size == 3) { "Expected h:mm:ss but got '$text'" }
>     val (hours, minutes, seconds) = parts.map { it.toInt() }
>     return hours * 3600 + minutes * 60 + seconds
> }
> ```

Run the tests. If you left out the `require`, one test still fails, and the message shows why:

```text
RaceTimeTest > parsing rejects a time without three parts() FAILED
    org.opentest4j.AssertionFailedError: Expected an exception of class java.lang.IllegalArgumentException to be thrown, but was java.lang.IndexOutOfBoundsException: Index 2 out of bounds for length 2
```

Destructuring asked a two-element list for its third element. With the `require`, you're down to four failures:

```console
$ ./gradlew -q test
...
❌ 4 of 9 tests failed
```

> [!KEY] `require` says "the caller got it wrong"
> `require(condition) { message }` throws `IllegalArgumentException` with your message when an argument is bad. It's the Kotlin way to write Java's `if (...) throw new IllegalArgumentException(...)`, and the message is built only when the check fails.

```quiz
? Without the `require`, `parseTime("15:32")` throws `IndexOutOfBoundsException`. Why is `IllegalArgumentException` with a message better?
+ It tells the caller their argument was wrong, and the message shows the bad input
- `IndexOutOfBoundsException` can't be caught in Kotlin
- `IllegalArgumentException` is faster to throw
> An `IndexOutOfBoundsException` points at Peloton's internals, while `IllegalArgumentException: Expected h:mm:ss but got '15:32'` tells the caller exactly what they passed and what was expected.
```

## Step 5: Format a gap with `when`

A gap is how far a rider finished behind the stage winner. Zero is `"s.t."` (same time), under an hour is `"+m:ss"` (8 → `"+0:08"`), and an hour or more uses the full time (3,723 → `"+1:02:03"`). That's three cases, so reach for a `when` expression with no argument, where each branch is a condition:

```kotlin title="RaceTime.kt"
fun formatGap(gapSeconds: Int): String = when {
    gapSeconds == 0 -> "s.t."
    // under an hour, and everything else
}
```

> [!HINT] How do I reuse what I already wrote?
> The "an hour or more" case is `formatTime` with a `+` in front. For the "under an hour" case, minutes are `gapSeconds / 60` (not padded) and seconds are `twoDigits(gapSeconds % 60)`.

> [!ANSWER]
> ```kotlin title="RaceTime.kt"
> fun formatGap(gapSeconds: Int): String = when {
>     gapSeconds == 0 -> "s.t."
>     gapSeconds < 3600 -> "+${gapSeconds / 60}:${twoDigits(gapSeconds % 60)}"
>     else -> "+${formatTime(gapSeconds)}"
> }
> ```

If you forget the `else`, the build stops before any test runs:

```text
e: file:///…/src/main/kotlin/dev/peloton/RaceTime.kt:20:42 'when' expression must be exhaustive. Add an 'else' branch.
```

A `when` that produces a value must have an answer for every input. With the `else`, one failure is left:

```console
$ ./gradlew -q test
...
❌ 1 of 9 tests failed
```

## Step 6: Average speed, without the integer trap

`averageSpeed(182.5, 15_332)` must be about 42.85 km/h: kilometres divided by hours. The obvious version has a bug. Type it in and run the tests:

```kotlin title="RaceTime.kt"
fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600)
```

```text
RaceTimeTest > average speed is km per hour() FAILED
    org.opentest4j.AssertionFailedError: Expected <42.85> with absolute tolerance <0.01>, actual <45.625>.
```

`seconds / 3600` is an `Int` divided by an `Int`, so Kotlin does integer division, exactly like Java: 15,332 / 3,600 is `4`, not `4.26`, and 182.5 / 4 is 45.625. Make one side a `Double`:

```kotlin title="RaceTime.kt"
fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600.0)
```

```console
$ ./gradlew -q test
✅ 9 tests passed
```

Clipped in. Run the same command again and it prints nothing: Gradle saw that nothing changed and skipped the tests. Add `--rerun` (`./gradlew -q test --rerun`) when you want them to run anyway.

> [!KEY] `Int / Int` is still an `Int`
> When both sides of `/` are `Int`, the answer is an `Int` and the fraction is dropped, just as in Java. Divide by `3600.0`, or call `.toDouble()`, whenever the answer should have a fraction.

```quiz
? Would `km * 3600 / seconds` have the integer-division bug?
- Yes: any division by `seconds` drops the fraction, because `seconds` is an `Int`
+ No: `km * 3600` is a `Double`, and a `Double` divided by an `Int` is a `Double`
- No, but only because Kotlin turns every `/` into floating-point division
> The left side decides: `km * 3600` is already a `Double`, so the division keeps its fraction. Kotlin doesn't make every division floating-point: `Int / Int` stays integer division.
```

## Step 7: Run Peloton

Run the app:

```console
$ ./gradlew -q run
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 2 · Kotlin Harbour → Lighthouse Point · 182.5 km
   Winner 4:15:32 · 42.9 km/h
   Last rider +3:29
```

- **IntelliJ IDEA:** click the green ▶ next to `fun main()` in `Main.kt`.
- **VS Code:** *Terminal › Run Task…* › **Peloton: run**. It asks for arguments (default `stage 4`); this stage's `main` ignores them, so press Enter. Stage 2 uses them.

The speed prints as `42.9` because `Main.kt` formats it with `"%.1f".format(Locale.ROOT, ...)`. `Locale.ROOT` keeps the decimal point a point on machines set to a language that writes a comma.

## Step 8 (optional): Convert the legacy Java

The timing team's old `LegacyGapFormatter.java` does the same job as your `formatGap`. Seeing what an automatic converter makes of it shows you what "idiomatic" Kotlin means.

- **IntelliJ IDEA:** open `LegacyGapFormatter.java` and choose {{menu:Code > Convert Java File to Kotlin File}}. IntelliJ replaces the Java file with a Kotlin file of the same name.
- **VS Code:** the Kotlin by JetBrains extension has no Java-to-Kotlin converter, so read IntelliJ's result below.

<!-- j2k-output: to be captured in IntelliJ -->

<!-- screenshot: intellij-j2k-result · the converted LegacyGapFormatter.kt in the editor, next to RaceTime.kt -->

Compare the converted code with your `formatGap` and look for three things:

- **Where the function lives.** Java has no top-level functions, so the converter keeps a class, and the `static` method usually ends up in a `companion object`. Yours is a plain top-level function.
- **Statements or one expression.** The converter keeps Java's shape: `if` statements and early `return`s. Yours is a single `when` expression.
- **How strings are built.** The converter generally keeps `String.format` calls. You used string templates.

Converted code is a useful starting point for a big migration, but it reads like Java written in Kotlin, so plan to tidy it by hand. Now delete the whole `src/main/java` folder (the reference solution has none) and check that nothing depended on it:

```console
$ ./gradlew -q test
✅ 9 tests passed
```

```quiz
? A Java-to-Kotlin converter turns a Java class of `static` methods into Kotlin. What will you usually want to change by hand?
- Nothing: converted code is already idiomatic Kotlin
- Add `!!` after every call so the code behaves like Java
+ Move the functions out of the class to the top level and turn `if`/`return` chains into expressions
> The converter keeps Java's structure, a class with a `companion object` and statement-by-statement logic. Top-level functions and expressions such as `when` are what idiomatic Kotlin looks like.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 9 tests passed`
- [ ] `./gradlew -q run` prints `Winner 4:15:32 · 42.9 km/h` and `Last rider +3:29`
- [ ] You've run the tests and the app from your IDE as well as the terminal
- [ ] `src/main/java` is gone (after converting it, if you're in IntelliJ IDEA)

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · Speed with a default
> Add `formatSpeed(km: Double, seconds: Int, decimals: Int = 1): String` to `RaceTime.kt`, returning text such as `"42.9 km/h"`. Use it in `Main.kt` in place of the `"%.1f".format(...)` call. Add this test to `RaceTimeTest`; you're done when `./gradlew -q test` prints one more passing test than before (`✅ 10 tests passed` if this is your first climb) and the app's output hasn't changed.
>
> ```kotlin title="RaceTimeTest.kt"
> @Test
> fun `speed is printed with one decimal by default`() {
>     assertEquals("42.9 km/h", formatSpeed(182.5, 15_332))
>     assertEquals("42.85 km/h", formatSpeed(182.5, 15_332, decimals = 2))
> }
> ```
>
> > [!HINT] What builds the text?
> > `Main.kt` already shows the way: `"%.1f".format(Locale.ROOT, value)`. The `1` needs to come from `decimals`.
>
> > [!HINT] Can a template build a format string?
> > Yes: `"%.${decimals}f km/h"` becomes `"%.1f km/h"` when `decimals` is 1. Don't forget `import java.util.Locale` at the top of `RaceTime.kt`.
>
> > [!ANSWER]
> > ```kotlin title="RaceTime.kt"
> > import java.util.Locale
> >
> > /** An average speed ready to print, for example "42.9 km/h". */
> > fun formatSpeed(km: Double, seconds: Int, decimals: Int = 1): String =
> >     "%.${decimals}f km/h".format(Locale.ROOT, averageSpeed(km, seconds))
> > ```
> >
> > ```kotlin title="Main.kt"
> > println("   Winner ${formatTime(winner)} · ${formatSpeed(km, winner)}")
> > ```
> >
> > `Main.kt` no longer needs its `Locale` import. The tests print `✅ 10 tests passed`, and `./gradlew -q run` still prints `Winner 4:15:32 · 42.9 km/h`.

> [!CHALLENGE] Cat 2 · Read a gap back
> Write `parseGap(text: String): Int`, the reverse of `formatGap`: `"s.t."` → 0, `"+3:29"` → 209, `"+1:02:03"` → 3723, and an `IllegalArgumentException` for anything else. You're done when this test passes too (`✅ 10 tests passed` on its own, one more if you did the Cat 3 climb):
>
> ```kotlin title="RaceTimeTest.kt"
> @Test
> fun `parseGap reads back what formatGap writes`() {
>     for (gap in listOf(0, 8, 209, 3_723)) {
>         assertEquals(gap, parseGap(formatGap(gap)))
>     }
>     assertFailsWith<IllegalArgumentException> { parseGap("3:29") }
> }
> ```
>
> > [!HINT] Deal with the special cases first
> > Trim the text, return 0 for `"s.t."`, then `require` that what's left starts with `"+"`. `removePrefix("+")` takes the sign off.
>
> > [!HINT] Two parts or three?
> > After splitting on `":"`, a `when (parts.size)` with branches `2 ->`, `3 ->` and `else -> throw IllegalArgumentException(...)` covers every shape.
>
> > [!ANSWER]
> > ```kotlin title="RaceTime.kt"
> > /** Reads a gap back to seconds: "s.t." → 0, "+3:29" → 209, "+1:02:03" → 3723. */
> > fun parseGap(text: String): Int {
> >     val gap = text.trim()
> >     if (gap == "s.t.") return 0
> >     require(gap.startsWith("+")) { "A gap starts with + but got '$text'" }
> >     val parts = gap.removePrefix("+").split(":").map { it.toInt() }
> >     return when (parts.size) {
> >         2 -> parts[0] * 60 + parts[1]
> >         3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
> >         else -> throw IllegalArgumentException("Expected +m:ss or +h:mm:ss but got '$text'")
> >     }
> > }
> > ```
> >
> > On the reference solution, this prints `✅ 10 tests passed`; with the Cat 3 climb as well, `✅ 11 tests passed`.

> [!CHALLENGE] Cat 1 · Let the standard library do the arithmetic
> A whole race takes more than 24 hours, so `formatTime` must never wrap at a day. Rewrite `formatTime` without `/ 3600` or `% 60`, using `kotlin.time.Duration`, and add this test. You're done when the tests pass (`✅ 10 tests passed` on the reference solution) and `./gradlew -q run` still prints `Winner 4:15:32`.
>
> ```kotlin title="RaceTimeTest.kt"
> @Test
> fun `an overall race time can pass 24 hours`() {
>     assertEquals("27:01:01", formatTime(97_261))
> }
> ```
>
> > [!HINT] How do I get a `Duration` from an `Int`?
> > `import kotlin.time.Duration.Companion.seconds`, then `totalSeconds.seconds` is a `Duration`.
>
> > [!HINT] How do I split it into parts?
> > `Duration.toComponents { ... }` hands its parts to a lambda. It has several versions: the one whose lambda takes four parameters starts with whole hours. The five-parameter version starts with days, and then `97_261` formats as `3:01:01`.
>
> > [!ANSWER]
> > ```kotlin title="RaceTime.kt"
> > import kotlin.time.Duration.Companion.seconds
> >
> > fun formatTime(totalSeconds: Int): String =
> >     totalSeconds.seconds.toComponents { hours, minutes, seconds, _ ->
> >         "$hours:${twoDigits(minutes)}:${twoDigits(seconds)}"
> >     }
> > ```
> >
> > The `_` skips the nanoseconds. The tests print `✅ 10 tests passed`. With the five-parameter version (`{ _, hours, minutes, seconds, _ -> ... }`) the new test fails with `expected: <27:01:01> but was: <3:01:01>`, because the hours left over after whole days are 3.

> [!TAKEAWAYS]
> - **`TODO()` returns `Nothing`, so it compiles in any function** and throws `NotImplementedError` with your message when it runs.
> - **A function whose body is one expression can use `=` instead of braces and `return`**, as in `fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600.0)`.
> - **`require(condition) { message }` rejects a bad argument with an `IllegalArgumentException`** whose message names the bad input.
> - **Dividing an `Int` by an `Int` gives an `Int` in Kotlin, as in Java**, so divide by `3600.0` when the result needs a fraction.
> - **A `when` expression without an argument picks the first branch whose condition is true**, and the compiler insists on an `else` when it produces a value.
> - **A Java-to-Kotlin converter keeps Java's structure**, so converted code usually needs tidying into top-level functions, expressions and string templates.

```quiz
? The first run of `./gradlew -q test` printed `✅ 9 tests passed`. The second run printed nothing. What happened?
- The tests failed silently
- `-q` hides the summary line after the first run
+ Gradle saw that neither the code nor the tests had changed and skipped the test task
> Gradle skips a task whose inputs haven't changed since it last succeeded. Change a file or add `--rerun` to run the tests again.

? `val (hours, minutes, seconds) = parts.map { it.toInt() }`. What does this line do?
+ It converts each part to an `Int` and assigns the first three elements of the list to three new values
- It creates a `Triple` called `hours` that holds all three numbers
- It declares three values and fails to compile unless `parts` has exactly three elements
> A destructuring declaration takes elements by position. It can't know the list's size at compile time, which is why a two-element list fails at run time with `IndexOutOfBoundsException` and why `parseTime` checks the size with `require` first.

? Why is `twoDigits` declared `private`?
- Kotlin requires helper functions to be private
- So that Java can call it as `RaceTimeKt.twoDigits`
+ It's a detail of `RaceTime.kt`, so `private` keeps it visible only inside that file
> A `private` top-level function is visible only in its own file. `formatTime` and `formatGap` use it; nothing else needs to.

? `formatGap(3_723)` returns `"+1:02:03"`. Which branch of the `when` produced it?
- `gapSeconds < 3600`, because 3,723 seconds is just over an hour
+ `else`, which puts a `+` in front of `formatTime(gapSeconds)`
- `gapSeconds == 0`, because the test passes
> 3,723 isn't 0 and isn't under 3,600, so the first two conditions are false and the `else` branch runs, reusing `formatTime` to show the hours.
```
