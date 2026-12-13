---
title: "Testing Kotlin: How Peloton's Tests Work"
short: Testing Kotlin
number: "2.4"
day: 2
kind: howto
minutes: 60
summary: How the course's tests are wired (kotlin.test on JUnit 5), the assertions they use, how the build prints one summary line, how to run one test from the terminal or your IDE, and how to read a failure.
objectives:
  - Explain how `kotlin("test")` and `useJUnitPlatform()` turn into JUnit 5 tests
  - Write a test with `assertEquals`, `assertNull`, `assertTrue` and `assertFailsWith`
  - Run one test class or one test from the terminal, IntelliJ IDEA or VS Code
  - Read a failing test's output and find what went wrong
  - Pin down an untested race rule with a test of your own
---

A team car follows the riders all day with spare wheels and a toolbox, and nobody notices it until something goes wrong. Peloton's tests are your team car. You've run `./gradlew -q test` after every step of every stage; this page opens the toolbox: how the tests are wired, how to run just one, and how to read the output when one fails. It ends with a short exercise in your Stage 5 project.

## How the tests are wired

**Two lines in `build.gradle.kts` give you JUnit 5 with Kotlin's assertions.** Every project folder has the same setup:

```kts title="build.gradle.kts"
dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // testLogging and the summary listener: see below
}
```

`kotlin("test")` is the `kotlin-test` library. Because the test task uses the JUnit Platform, the Kotlin Gradle plugin adds the JUnit 5 flavour of it for you. Gradle's dependency report shows the chain (trimmed):

```console
$ ./gradlew -q dependencies --configuration testRuntimeClasspath
...
+--- org.jetbrains.kotlin:kotlin-test -> 2.5.0
|    +--- org.jetbrains.kotlin:kotlin-stdlib:2.5.0 (*)
|    \--- org.jetbrains.kotlin:kotlin-test-junit5:2.5.0
|         +--- org.jetbrains.kotlin:kotlin-test:2.5.0 (*)
|         +--- org.junit.jupiter:junit-jupiter-engine:5.10.1
...
```

So the tests are ordinary JUnit 5 tests. On the JVM, `kotlin.test.Test` *is* JUnit's annotation: `javap` on the compiled `ModelTest` shows `org.junit.jupiter.api.Test` on every test method. Anything that runs JUnit 5 (Gradle, IntelliJ IDEA, a CI server) runs these tests.

## Writing a test

**A test is a class with `@Test` functions, and the name can be a sentence.** Kotlin lets you put any name in backticks, so the test says what the race rule is:

```kotlin title="ClassificationsTest.kt"
class ClassificationsTest {
    private val race = Race.load()

    @Test
    fun `Andrés Quintanar wins the race by one second`() {
        val (winner, second) = generalClassification(race)
        assertEquals("Andrés Quintanar", winner.rider.name)
        assertEquals("Mats Halvorsen", second.rider.name)
        assertEquals(RaceTime(1), second.gap)
    }
}
```

JUnit 5 creates a new instance of the class for every test, so `race` is loaded fresh each time. The course's 40 tests use only four assertions, all from `kotlin.test`:

| Assertion | Uses | Example from the tests |
|---|---|---|
| `assertEquals(expected, actual)` | 50 | `assertEquals(50, StageType.FLAT.pointsFor(1))` |
| `assertNull(value)` | 5 | `assertNull(result?.time)` |
| `assertTrue(condition)` | 1 | `assertTrue(winner < chaser)` |
| `assertFailsWith<T> { … }` | 1 | `assertFailsWith<IllegalArgumentException> { parseTime("15:32") }` |

For a `Double`, give `assertEquals` a tolerance: `assertEquals(42.85, averageSpeed(182.5, 15_332), absoluteTolerance = 0.01)`. `assertFailsWith` returns the exception it caught, so you can check its message too. Expected value first, actual second, as in JUnit.

Day 2's types pay off here. Data classes compare by value, so `assertEquals(StageResult(...), parseResult(...))` checks every field at once, and a `RaceTime` in a failure prints as a time, not a number of seconds.

```quiz
? `RaceTimeTest` checks `averageSpeed(182.5, 15_332)` with `absoluteTolerance = 0.01`. Why not `assertEquals(42.85, averageSpeed(182.5, 15_332))`?
- `assertEquals` can't compare `Double`s at all
+ The result is 42.85 only after rounding, and two `Double`s are equal only if every bit matches
- The tolerance makes the test run faster
> Floating-point arithmetic rarely gives exactly the decimal you wrote. A tolerance says "close enough", which is what the stage report means when it prints one decimal.
```

## The one summary line

**`✅ 40 tests passed` comes from a few lines in the build, not from Gradle itself.** Gradle with `-q` normally prints nothing for passing tests. The course's `build.gradle.kts` adds two things to the test task:

```kts title="build.gradle.kts"
    testLogging {
        // Show each failing test and why, also with ./gradlew -q test.
        quiet {
            events("failed")
            exceptionFormat = TestExceptionFormat.FULL
            showStackTraces = false
        }
    }
    // Prints one summary line after the tests, even with ./gradlew -q test.
    addTestListener(object : TestListener {
        // beforeSuite, beforeTest and afterTest do nothing
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent != null) return
            val skipped = if (result.skippedTestCount > 0) " · ${result.skippedTestCount} skipped" else ""
            println(
                if (result.failedTestCount == 0L) "✅ ${result.testCount} tests passed$skipped"
                else "❌ ${result.failedTestCount} of ${result.testCount} tests failed$skipped"
            )
        }
    })
```

`testLogging` makes each failing test print its name and its assertion message, without a stack trace. The listener waits for the outermost suite (the one with no parent) and prints one line. It's written in Kotlin too: `build.gradle.kts` is a Kotlin script, with `object : TestListener` and string templates.

> [!WARNING]
> Crosswinds: run the tests twice without changing anything and the second run prints nothing at all. Gradle sees that nothing has changed since the last successful run and skips the test task. Add `--rerun` to force it:
>
> ```console
> $ ./gradlew -q test
> ✅ 40 tests passed
> $ ./gradlew -q test
> $ ./gradlew -q test --rerun
> ✅ 40 tests passed
> ```

## Running one test

**`--tests` picks a class, a single test or a pattern.** Use the class's full name, add the test's name after a dot, and put the whole thing in single quotes so the spaces survive the shell:

```console
$ ./gradlew -q test --tests 'dev.peloton.ClassificationsTest'
✅ 8 tests passed
$ ./gradlew -q test --tests 'dev.peloton.ClassificationsTest.the climber wins the mountains jersey'
✅ 1 test passed
$ ./gradlew -q test --tests '*jersey*'
✅ 4 tests passed
```

The summary line counts only the tests that ran. A misspelled filter fails, after a misleading first line:

```console
$ ./gradlew -q test --tests 'dev.peloton.ClassificationTest'
✅ 0 tests passed

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':test'.
> No tests found for given includes: [dev.peloton.ClassificationTest](--tests filter)
```

From your IDE:

- **IntelliJ IDEA:** click the green ▶ in the gutter next to `class ClassificationsTest` (all its tests) or next to one `fun` (that test), or put the caret inside a test and press {{key:run-context}}. The results open in the Run tool window, with the backtick names as written. IntelliJ runs tests through Gradle by default, so the same `✅` line appears in its console. {{key:rerun-tests}} runs them again.
- **VS Code:** run the task **Peloton: test** (*Terminal › Run Task…*; it's the folder's default test task). For one class or one test, type the `--tests` command in the integrated terminal ({{key:vsc-terminal}}).

<!-- screenshot: intellij-test-gutter · the green run icons next to class ClassificationsTest and its test functions, with the Run tool window showing 8 passed tests by their backtick names -->

<!-- screenshot: vscode-run-test-task · VS Code's Run Task list with "Peloton: test" and "Peloton: run", and the terminal showing ✅ 40 tests passed -->

```quiz
? You fix a typo in `printJerseys` in `Main.kt`, then run `./gradlew -q test` and see `✅ 40 tests passed`. You run it again straight away. What do you see?
+ Nothing: the inputs haven't changed since the last successful run, so Gradle skips the test task
- `✅ 40 tests passed` again, because Gradle always reruns tests
- `✅ 0 tests passed`, because the tests already ran
> Gradle's up-to-date check skips a task whose inputs and outputs haven't changed. The listener only prints when tests actually run; `--rerun` forces them.
```

## Reading a failure

**Read the first three lines; the rest is Gradle saying the same thing louder.** Here's `ClassificationsTest` with its expected gap changed from `RaceTime(1)` to `RaceTime(2)`:

```console
$ ./gradlew -q test

ClassificationsTest > Andrés Quintanar wins the race by one second() FAILED
    org.opentest4j.AssertionFailedError: expected: <0:00:02> but was: <0:00:01>
❌ 1 of 40 tests failed

40 tests completed, 1 failed

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':test'.
> There were failing tests. See the report at: file:///…/build/reports/tests/test/index.html
```

Line one names the class and the test. Line two is the assertion's message: what the test expected, then what the code produced, both printed with `RaceTime.toString`. Line three is the course's summary. Everything after it is Gradle's build-failure footer. The build hides stack traces to keep this short; the HTML report it links to has them, with the line number of the failing assertion.

`assertFailsWith` has two ways to fail, and the message tells you which:

```text
Expected an exception of class java.lang.IllegalArgumentException to be thrown, but was completed successfully with the result: <932>.
```

```text
Expected an exception of class java.lang.IllegalStateException to be thrown, but was java.lang.IllegalArgumentException: Expected h:mm:ss but got '15:32'
```

The first came from `parseTime("0:15:32")`, which is a valid time; the second from expecting the wrong exception type.

> [!KEY] Expected, then actual: read the message before the code
> `expected: <0:00:02> but was: <0:00:01>` already tells you which side is wrong. Decide whether the test or the code is mistaken before you change either.

## Other tools

`kotlin.test` covers everything in this course. Two libraries many Kotlin teams add: **Kotest** (6.2.7, which needs JDK 11+ and Kotlin 2.2+) brings spec styles, matchers such as `shouldBe` and property-based testing, and **MockK** (1.14.13) is a mocking library built for Kotlin's final classes, objects and coroutines.

## Your turn: pin down the tie rule

The README says: "A tie goes to the lower sum of stage places." Stage 5 implemented it with `thenBy { placeSum(it.first) }`, but none of the 40 tests checks it. Write one, in your Stage 5 project (`checkpoints/05-the-jerseys` or your own). This is the exercise:

1. Find a tie. `./gradlew -q run --args="gc 3"` shows Andrés Quintanar and Lars Brekke both `+0:02` behind Mats Halvorsen.
2. Add a test to `ClassificationsTest` that says who's second and who's third after stage 3, and that their times are equal.
3. Run it alone with `--tests`, then run all the tests.

> [!HINT] How do I get the second and third riders?
> `val (_, second, third) = generalClassification(race, afterStage = 3)` destructures the first three standings; `_` skips the leader.

> [!ANSWER]
> ```kotlin title="ClassificationsTest.kt"
>     @Test
>     fun `a tie on time goes to the lower sum of stage places`() {
>         val (_, second, third) = generalClassification(race, afterStage = 3)
>         assertEquals(second.time, third.time)
>         assertEquals("Andrés Quintanar", second.rider.name)
>         assertEquals("Lars Brekke", third.rider.name)
>     }
> ```
>
> ```console
> $ ./gradlew -q test --tests 'dev.peloton.ClassificationsTest.a tie on time goes to the lower sum of stage places'
> ✅ 1 test passed
> $ ./gradlew -q test
> ✅ 41 tests passed
> ```

Now prove your test can fail. In `generalClassification`, replace the `sortedWith(...)` line with `.sortedBy { it.second }`, which forgets the tie rule, and run the tests:

```console
$ ./gradlew -q test

ClassificationsTest > a tie on time goes to the lower sum of stage places() FAILED
    org.opentest4j.AssertionFailedError: expected: <Andrés Quintanar> but was: <Lars Brekke>
❌ 1 of 41 tests failed
```

Your test caught it, and it's the only one that did: the other 40 still pass without the tie rule. Brekke moves up because he won stage 1, and without `thenBy` a tie keeps riders in the order they first appeared. The stage-6 tie in `yellow` wouldn't have caught it either: Halvorsen finished ahead of Quintanar on stage 1, so he leads with or without the rule. Put the `sortedWith(...)` line back.

> [!KEY] A test you haven't seen fail hasn't proved anything
> Break the code on purpose once. If the test still passes, it's testing something else.

> [!TAKEAWAYS]
> - **`testImplementation(kotlin("test"))` with `useJUnitPlatform()` gives you JUnit 5**: the Kotlin Gradle plugin adds `kotlin-test-junit5`, and `kotlin.test.Test` is JUnit's own `@Test`.
> - **Peloton's tests use four `kotlin.test` assertions**: `assertEquals` (with `absoluteTolerance` for a `Double`), `assertNull`, `assertTrue` and `assertFailsWith`.
> - **The `✅ N tests passed` line comes from a test listener in `build.gradle.kts`**, and Gradle skips an up-to-date test task, so a second run with no changes prints nothing unless you add `--rerun`.
> - **`./gradlew -q test --tests 'dev.peloton.ClassificationsTest.the climber wins the mountains jersey'` runs one test**: quote the filter, and use `*` for a pattern.
> - **A failing test prints its name and `expected: <…> but was: <…>` first**; everything below that is Gradle's footer, and the HTML report has the stack trace.
> - **The README's tie rule was untested until you wrote a test that fails without `thenBy`**: all 40 original tests pass with the rule removed.

```quiz
? A colleague asks why the course's tests import `kotlin.test.Test` instead of `org.junit.jupiter.api.Test`. What do you tell them?
+ With the JUnit 5 flavour of `kotlin-test`, `kotlin.test.Test` is JUnit's `@Test` under a Kotlin name, so either import works the same
- `kotlin.test.Test` is a separate test runner that replaces JUnit
- JUnit's `@Test` doesn't work on functions with backtick names
> `javap` shows `org.junit.jupiter.api.Test` on the compiled test methods. The `kotlin.test` names keep test code independent of the framework, which matters for multiplatform projects.

? `./gradlew -q test --tests 'dev.peloton.ClassificationTest'` prints `✅ 0 tests passed` and then fails. What went wrong?
- The class has no tests yet
- `--tests` only accepts a single test, not a class
+ The class name is misspelled (it's `ClassificationsTest`), so the filter matched nothing
> Gradle reports `No tests found for given includes`. The listener still printed its line for a run of zero tests, so read past it to Gradle's message.

? A test fails with `expected: <Andrés Quintanar> but was: <Lars Brekke>`. Which statement is true?
- The test expected Lars Brekke, and the code returned Andrés Quintanar
+ The test expected Andrés Quintanar, and the code returned Lars Brekke
- The message can't tell you which value came from the code
> `kotlin.test` assertions take the expected value first and the actual value second, and the message keeps that order.

? Your new tie-break test passes on the first run. What should you do before trusting it?
+ Break the rule it checks, for example by removing `thenBy`, and confirm the test fails
- Nothing: a passing test is a working test
- Run it ten times to make sure it's stable
> A test that can't fail protects nothing. Removing the tie rule made your test fail while every other test passed, which proves it checks the rule.
```
