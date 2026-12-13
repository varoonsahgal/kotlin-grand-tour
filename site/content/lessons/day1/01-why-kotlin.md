---
title: "Why Kotlin: Same JVM, Less Ceremony"
short: Why Kotlin
number: "1.1"
day: 1
kind: handout
minutes: 45
summary: Why a Java team picks Kotlin, and a short tour of the Kotlin you need for Stage 1, from val and var to top-level functions and the class they compile into.
objectives:
  - Explain why Kotlin and Java can share one build, one JVM and one set of libraries
  - Name what Kotlin adds for a Java team: null safety, less ceremony and coroutines
  - Read and write val and var, expression bodies, default and named arguments and string templates
  - Use if and when as expressions that produce a value
  - Find the class a file of top-level functions compiles into, with javap
---

You already know the hard part. Kotlin runs on the JVM you use every day, calls the Java libraries you already trust, and compiles to the same `.class` files. This briefing explains what Kotlin adds on top, then walks through just enough of the language to finish Stage 1: by lunch, Peloton will turn `15332` seconds into `4:15:32`.

## Same JVM, same bytecode

**Kotlin compiles to ordinary JVM bytecode, so Kotlin and Java live in one build and call each other directly.** Switching is like fitting a new frame to your bike: the wheels, the gears and the roads stay the same. Peloton's starter proves it. It has Kotlin files in `src/main/kotlin` and one old Java class, `LegacyGapFormatter`, in `src/main/java`, and a single `./gradlew -q test` compiles both.

`javap -v` prints a class file's format version. Both kinds of class say the same thing:

```console
$ javap -v -cp build/classes/kotlin/main dev.peloton.RaceTimeKt | grep major
  major version: 69
$ javap -v -cp build/classes/java/main dev.peloton.legacy.LegacyGapFormatter | grep major
  major version: 69
```

Version 69 is the Java 25 class-file format. The build sets `jvmToolchain(25)` in `build.gradle.kts`, and Kotlin 2.5.0 compiles for that target. The JVM can't tell which language a class came from.

Calls go both ways. Kotlin calls any Java library as if it were Kotlin, and Java calls Kotlin too:

```java
String gap = RaceTimeKt.formatGap(209);   // "+3:29"
```

Kotlin even protects itself at the border. When Java passed `null` to `parseTime`, which takes a non-null `String`, the call failed at once with a message naming the parameter:

```text
java.lang.NullPointerException: Parameter specified as non-null is null: method dev.peloton.RaceTimeKt.parseTime, parameter text
```

> [!KEY] Kotlin is a JVM language, not a new platform
> Kotlin and Java compile to the same class files, run on the same JVM and share one Gradle build. You can bring Kotlin into a Java codebase one file at a time.

```quiz
? Your team has a large Java service. Why can you add Kotlin to it one file at a time?
- Kotlin ships its own virtual machine, which runs beside the JVM
+ Kotlin compiles to ordinary JVM class files, so Kotlin and Java classes call each other directly in one build
- Gradle translates the Kotlin files into Java source before compiling them
> Kotlin compiles to ordinary JVM class files (Peloton's are version 69, the same as its Java class), so both languages share one JVM and one build. No separate runtime and no source translation are involved.
```

## What Kotlin adds

**Kotlin keeps the JVM and changes the language: nulls are checked by the compiler, everyday code is shorter, and concurrency gets a simpler model.** Here is what that means for this week:

| Kotlin gives you | What it replaces in Java | You'll use it |
|---|---|---|
| **Null safety**: `String?` may be null, `String` can't be, and the compiler checks every use | `@Nullable` comments, defensive `if (x != null)` checks, `NullPointerException` in production | [Null safety](lesson:null-safety), today |
| **Less ceremony**: type inference, expression bodies, default arguments, data classes | Explicit types everywhere, overloads, hand-written `equals` and `toString` | Today and [Day 2](lesson:classes-and-types) |
| **Coroutines**: `suspend` functions and structured concurrency (kotlinx-coroutines 1.11.0) | Callbacks, `CompletableFuture` chains, thread pools by hand | [Day 4](lesson:coroutines) |

Kotlin is used well beyond Android, where Google recommends it. Spring Boot 4 supports it with Kotlin 2.2 as its baseline, Ktor (Day 5) is a server framework written in Kotlin, and Kotlin Multiplatform is stable for sharing code between Android, iOS, desktop and server. IntelliJ IDEA's free edition supports Kotlin fully, and VS Code has the free **Kotlin by JetBrains** extension (still Alpha).

> [!NOTE]
> Directeur's note: this course uses Kotlin 2.5.0 (released 2 December 2026), JDK 25 and Gradle 9.9.4. Every project folder pins the Kotlin version in `gradle/libs.versions.toml`, so you never install Kotlin by hand: Gradle downloads the compiler.

## Kotlin for Java eyes: values and functions

**Kotlin reads like Java with the noise taken out: the type comes after the name, and you can usually leave it off.** Here are the five things Stage 1 needs.

**`val` and `var`.** A `val` can't be reassigned, like a `final` local in Java; a `var` can. Think of a `val` as a rider's bib number, fixed for the whole race, and a `var` as the race leader, who can change every stage:

```kotlin
val winner = parseTime("4:15:32")   // an Int: Kotlin infers the type
var leader = "Lars Brekke"
leader = "Kai Lindqvist"            // fine: leader is a var
winner = 0                          // doesn't compile
```

The last line stops the build with `'val' cannot be reassigned.` Use `val` by default and `var` only when the value really changes.

**Type inference.** `winner` is an `Int` because `parseTime` returns one. You write the type where it helps the reader (function parameters and public return types) and let the compiler work it out elsewhere.

**Functions with expression bodies.** `fun name(params): ReturnType { ... }` is a normal function. When the body is a single expression, write `=` and drop the braces and the `return`:

```kotlin title="RaceTime.kt"
fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600.0)
```

**Default and named arguments.** A parameter can have a default value, so one function replaces a ladder of Java overloads. Any argument can be passed by name, which makes a call read like a sentence. Peloton uses both:

```kotlin
fun readRiders(file: File = File("data/riders.csv")): List<Rider> = ...   // Stage 2

readRiders()                                                               // uses the default file
assertEquals(42.85, averageSpeed(182.5, 15_332), absoluteTolerance = 0.01)  // a named argument
```

(`15_332` is just `15332`: underscores make long numbers readable.)

**String templates.** `$name` puts a value into a string and `${...}` puts in any expression, so you don't count `%s` slots:

```kotlin
"$hours:${twoDigits(minutes)}:${twoDigits(seconds)}"   // "4:15:32"
```

> [!KEY] Write `val` first, and let the compiler infer the type
> A `val` can't be reassigned, so the reader knows it holds the same value from start to finish. Spell out types on function signatures, where they document the contract, and leave them off local values.

```quiz
? In Java you'd write three overloads of `readRiders`: no argument, a file name, a `File`. What does Kotlin use instead?
- A builder object with a `build()` method
- Annotations that generate the overloads at compile time
+ One function whose parameter has a default value, `file: File = File("data/riders.csv")`
> A default argument covers the "no argument" case, and callers who need another file pass one, by position or by name. One function replaces the ladder of overloads.
```

## `if` and `when` are expressions

**In Kotlin, `if` and `when` produce a value, so you assign or return their result instead of setting a variable in each branch.** That's why Kotlin has no `?:` ternary operator: `if ... else` already is one.

```kotlin
fun gapLabel(place: Int, time: Int, winnerTime: Int): String =
    if (place == 1) formatTime(time) else formatGap(time - winnerTime)
```

For the stage winner (place 1, `4:15:32`) this returns `"4:15:32"`; for a rider who finished at `4:19:01` it returns `"+3:29"`.

`when` is Java's `switch` expression without its limits: each branch can test any condition, and the first one that's true gives the result. A finish-line judge works the same way: every rider gets exactly one verdict. This is Stage 1's `formatGap`:

```kotlin title="RaceTime.kt"
fun formatGap(gapSeconds: Int): String = when {
    gapSeconds == 0 -> "s.t."
    gapSeconds < 3600 -> "+${gapSeconds / 60}:${twoDigits(gapSeconds % 60)}"
    else -> "+${formatTime(gapSeconds)}"
}
```

Because the `when` must produce a `String`, the compiler insists on an answer for every case. Leave out the `else` and the build stops with `'when' expression must be exhaustive. Add an 'else' branch.`

> [!KEY] Branches return values, not side effects
> Write `val x = if (...) a else b` or `= when { ... }` instead of declaring `x` first and assigning it in each branch. The compiler then checks that every path produces a value.

```quiz
? You delete the `else ->` line from `formatGap`. What happens?
+ The build fails: a `when` used as an expression must cover every case
- It compiles, and a gap of 3,723 seconds returns `null`
- It compiles, and a gap of 3,723 seconds throws a `NoSuchElementException`
> A `when` that produces a value must be exhaustive, so the compiler stops the build with "'when' expression must be exhaustive". It never silently returns nothing.
```

## Top-level functions live in `RaceTimeKt`

**A Kotlin function doesn't have to sit inside a class, and the compiler puts the functions of a file into a class named after the file.** `RaceTime.kt` holds four functions and no class at all. The JVM only knows classes, so Kotlin gathers them into `RaceTimeKt`, like a team car that carries the spare wheels for the whole team. After Stage 1, from the `starter` folder:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.RaceTimeKt
Compiled from "RaceTime.kt"
public final class dev.peloton.RaceTimeKt {
  public static final java.lang.String formatTime(int);
  public static final int parseTime(java.lang.String);
  public static final java.lang.String formatGap(int);
  public static final double averageSpeed(double, int);
}
```

Each function becomes a `public static final` method, which is why Java calls `RaceTimeKt.formatGap(209)`. (Add `-p` to see the private helper too: `private static final java.lang.String twoDigits(int);`.) `Main.kt` becomes `MainKt`, which is why `build.gradle.kts` says `mainClass = "dev.peloton.MainKt"`. You'll meet the name again in stack traces, such as `at dev.peloton.RaceTimeKt.parseTime(RaceTime.kt:7)`. In [Stage 8](lesson:neutral-service) you'll give a file's class a friendlier name for Java callers with `@file:JvmName`.

```quiz
? A Java colleague wants to call Peloton's `formatTime`, which lives in `RaceTime.kt`. What do they write?
- `new RaceTime().formatTime(15332)`
- `RaceTime.formatTime(15332)`
+ `RaceTimeKt.formatTime(15332)`
> Top-level functions in `RaceTime.kt` compile to static methods of a class called `RaceTimeKt`, so Java calls `RaceTimeKt.formatTime(15332)`. There's no `RaceTime` class to construct.
```

> [!TAKEAWAYS]
> - **Kotlin compiles to ordinary JVM class files**: Peloton's Kotlin and Java classes are both class-file version 69, share one Gradle build and call each other directly.
> - **Kotlin adds null safety, less ceremony and coroutines** on top of the JVM and the Java libraries a team already uses.
> - **`val` can't be reassigned and `var` can**, and Kotlin infers the type of a local value from the expression that sets it.
> - **Default and named arguments replace Java overloads**: `readRiders(file: File = File("data/riders.csv"))` can be called with no argument at all.
> - **`if` and `when` are expressions that produce a value**, and a `when` used as an expression must cover every case or the build fails.
> - **Top-level functions in a file such as `RaceTime.kt` compile to static methods of a class named `RaceTimeKt`**, which is the name Java callers and stack traces use.

```quiz
? Why does Kotlin have no `condition ? a : b` operator?
+ `if (condition) a else b` is already an expression that produces a value
- It was removed in Kotlin 2.0 for readability
- The Elvis operator `?:` does the same job for every condition
> `if ... else` returns a value in Kotlin, so it does the ternary's job. The Elvis operator `?:` is different: it supplies a fallback when the left side is `null`, which the [null safety](lesson:null-safety) briefing covers.

? Which line compiles?
- `val winner = parseTime("4:15:32"); winner = 0`
+ `var leader = "Lars Brekke"; leader = "Kai Lindqvist"`
- `val leader: String = 15332`
> A `var` can be reassigned, so `leader = "Kai Lindqvist"` is fine. A `val` can't be reassigned, and an `Int` can't be stored in a `String`.

? `fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600.0)`. What does the `=` mean?
- `averageSpeed` is a variable holding a lambda
- The function is evaluated once and its result cached
+ The function's body is the single expression after `=`, and its value is returned
> An expression body replaces `{ return ... }` when the function is one expression. It's still an ordinary function, called afresh every time.

? `build.gradle.kts` says `mainClass = "dev.peloton.MainKt"`, but the project has no class called `MainKt`. Why does it work?
+ The Kotlin compiler puts the top-level functions of `Main.kt`, including `main`, into a class named `MainKt`
- Gradle adds the `Kt` suffix to every main class
- `MainKt` is a class in the Kotlin standard library that finds your `main` function
> Top-level functions compile into a class named after their file: `Main.kt` becomes `MainKt`, and `javap` shows `public static void main(java.lang.String[])` inside it.
```
