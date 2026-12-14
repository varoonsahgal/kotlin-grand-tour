---
title: "Stage 8 · Neutral Service: Kotlin and Java, Both Ways"
short: Neutral Service
number: "3.4"
day: 3
kind: lab
minutes: 90
summary: "Call the timing company's Java code from Kotlin, meet a platform type's NullPointerException and turn it into a compile error with JSpecify, then let a Java press office call Peloton's Kotlin with @file:JvmName, @JvmOverloads and @JvmExposeBoxed."
objectives:
  - Call Java from Kotlin, with getters read as properties
  - Explain what a platform type is, and watch one cause a `NullPointerException`
  - Turn that crash into a compile error with JSpecify's `@NullMarked` and `@Nullable`
  - Make Kotlin code callable from Java with `@file:JvmName`, `@JvmOverloads` and `@JvmExposeBoxed`
  - Read value-class name mangling with `javap`
start: checkpoints/07-descent
solution: checkpoints/08-neutral-service
---

In a real race, the neutral service car helps any rider who punctures, whatever their team. Today Peloton plays that part between two languages. The timing company's chip reader is old Java code, and the press office writes its releases in Java. By the end of this stage, `transponder 4` checks stage 4's finish times against the chips, `press` prints a release written in Java from Peloton's Kotlin results, and you'll have seen the same `null` mistake twice: once as a crash, once as a compile error.

## Step 1: Bring the timing company's Java code in

Java files go in `src/main/java`, next to `src/main/kotlin`. The Kotlin Gradle plugin compiles both: the Kotlin compiler reads the Java sources, then `javac` compiles them against the Kotlin classes. Copy the reader and a chip log from the solution:

```console
$ mkdir -p src/main/java/dev/peloton/transponder
$ cp ../08-neutral-service/src/main/java/dev/peloton/transponder/*.java src/main/java/dev/peloton/transponder/
$ cp -R ../08-neutral-service/data/transponder data/
$ head -4 data/transponder/stage-4.log
# ChipTime 3000 · stage 4 · Granite Ridge → Mount Bytecode
HEARTBEAT 10:00:00
T|45|61.0|6074
T|24|61.0|6075
```

A reading is `T|bib|km|seconds since the start`. The solution's `TransponderLog.java` already has JSpecify annotations, which you'll add properly in Step 3. For now, make it look like the code the timing company actually sent: delete the five marked pieces.

```diff lang="java" title="TransponderLog.java"
 import java.util.List;
-import org.jspecify.annotations.NullMarked;
-import org.jspecify.annotations.Nullable;
 …
-@NullMarked
 public class TransponderLog {
 …
-    public static @Nullable TransponderReading parseLine(String line) {
+    public static TransponderReading parseLine(String line) {
 …
-            @Nullable TransponderReading reading = parseLine(line);
+            TransponderReading reading = parseLine(line);
```

The Javadoc says it: `parseLine` returns `null` for a heartbeat. Only the comment says so. Check that the mixed build works: `./gradlew -q test` prints `✅ 52 tests passed`.

## Step 2: Call Java from Kotlin, and crash

Kotlin reads Java getters as properties: `reading.bib` calls `getBib()` and `reading.seconds` calls `getSeconds()`. `isFinish(km)` takes an argument, so it stays a method call. (A Java record works the same way: `reading.bib` would call the component accessor `bib()`.)

Write a first draft of the cross-check in a new file, `src/main/kotlin/dev/peloton/Transponder.kt`. It reads the log line by line and lets `parseLine` do the work:

```kotlin title="Transponder.kt"
package dev.peloton

import dev.peloton.transponder.TransponderLog
import java.nio.file.Files
import java.nio.file.Path

/** A finish time where the transponder and the official results disagree. */
data class Mismatch(val bib: Int, val transponder: RaceTime, val official: RaceTime)

/** Compares the finish times in a transponder log with the official results of [stageNumber]. */
fun crossCheck(race: Race, stageNumber: Int, log: Path): List<Mismatch> {
    val stage = race.stage(stageNumber)
    val official = race.results(stageNumber).associate { it.bib to it.time }
    return Files.readAllLines(log)
        .map { TransponderLog.parseLine(it) }
        .filter { it.isFinish(stage.km) }
        .mapNotNull { reading ->
            val officialTime = official[reading.bib] ?: return@mapNotNull null
            val chipTime = RaceTime(reading.seconds)
            if (chipTime == officialTime) null else Mismatch(reading.bib, chipTime, officialTime)
        }
}
```

In `Main.kt`, add `import java.nio.file.Path`, the branch `"transponder" -> printCrossCheck(race, stage ?: 4)` (and `| transponder <n>` to the usage line), and this function:

```kotlin title="Main.kt"
fun printCrossCheck(race: Race, stage: Int) {
    val log = Path.of("data/transponder/stage-$stage.log")
    val mismatches = crossCheck(race, stage, log)
    val finishers = race.results(stage).finishers().size
    println("📡 Stage $stage transponder log · ${finishers - mismatches.size} of $finishers finish times match")
    for (m in mismatches) {
        println("   ⚠️  ${race.nameOf(m.bib)}: transponder ${m.transponder} · official ${m.official} (${(m.official - m.transponder).seconds} s)")
    }
}
```

It compiles without a single warning. Run it:

```console
$ ./gradlew -q run --args="transponder 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Exception in thread "main" java.lang.NullPointerException: Cannot invoke "dev.peloton.transponder.TransponderReading.isFinish(double)" because "it" is null
	at dev.peloton.TransponderKt.crossCheck(Transponder.kt:16)
```

(Trimmed.) A `NullPointerException` in Kotlin code, from the log's first line, the comment. How did the compiler let it through? Ask it what type `parseLine` returns. Create `src/main/kotlin/dev/peloton/Probe.kt`, which deliberately assigns to the wrong type:

```kotlin title="Probe.kt"
package dev.peloton

import dev.peloton.transponder.TransponderLog
import java.nio.file.Path

val probe1: String = TransponderLog.parseLine("T|41|151.2|15107")
val probe2: String = TransponderLog.readAll(Path.of("x"))
```

```console
$ ./gradlew -q test
e: file:///…/src/main/kotlin/dev/peloton/Probe.kt:6:37 Initializer type mismatch: expected 'String', actual 'TransponderReading!'.
e: file:///…/src/main/kotlin/dev/peloton/Probe.kt:7:37 Initializer type mismatch: expected 'String', actual '(Mutable)List<TransponderReading!>!'.
```

(Trimmed.) The `!` marks a **platform type**: a type from Java that Kotlin knows nothing about. `TransponderReading!` means "`TransponderReading` or `TransponderReading?`, you decide", and Kotlin lets you treat it as non-null without a check, the way Java would. Delete `Probe.kt`.

<!-- screenshot: intellij-platform-type-hover · hovering TransponderLog.parseLine in Transponder.kt before JSpecify, with the type shown as TransponderReading! -->

> [!KEY] A platform type is Kotlin saying "I don't know"
> Unannotated Java types arrive as platform types (`TransponderReading!`). The compiler lets you use them as non-null, so null safety ends where the Java code begins.

```quiz
? Why did `.filter { it.isFinish(stage.km) }` compile, when `parseLine` can return `null`?
+ `parseLine` returns a platform type, so Kotlin lets you choose, and doesn't check the call
- Kotlin assumes every Java method returns a non-null value
- The Kotlin compiler doesn't read Java code, so it can't know the return type
> The compiler does read `TransponderLog.java`, but without annotations it can't tell whether `null` is possible. A platform type leaves that decision to you, and here the decision was wrong.
```

## Step 3: Tell Kotlin the truth with JSpecify

**JSpecify** is a small, standard set of nullness annotations for Java. Think of it as the label on a parcel: "may be empty". Add the library to the version catalog and the build:

```toml title="gradle/libs.versions.toml"
[versions]
kotlin = "2.5.0"
jspecify = "1.0.0"

[libraries]
jspecify = { module = "org.jspecify:jspecify", version.ref = "jspecify" }
```

```kts title="build.gradle.kts"
dependencies {
    implementation(libs.jspecify)
    testImplementation(kotlin("test"))
}
```

Now put the annotations back by copying the solution's `TransponderLog.java` again:

```console
$ cp ../08-neutral-service/src/main/java/dev/peloton/transponder/TransponderLog.java src/main/java/dev/peloton/transponder/
```

`@NullMarked` on the class says "nothing here is null unless it says so", and `@Nullable` on `parseLine` says so. Run the cross-check again:

```console
$ ./gradlew -q run --args="transponder 4"
e: file:///…/src/main/kotlin/dev/peloton/Transponder.kt:16:21 Unsafe call on receiver of nullable type 'TransponderReading?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
```

(Trimmed: three more errors follow, one for each use of `reading`.) Same code, same mistake, but now it's a compile error. With the annotations, `parseLine` returns `TransponderReading?` and `readAll` returns `(Mutable)List<TransponderReading>`, with no `!` left.

Fix the draft. The Java class already has a method that skips the lines it can't read, so use it:

```kotlin title="Transponder.kt"
package dev.peloton

import dev.peloton.transponder.TransponderLog
import java.nio.file.Path

/** A finish time where the transponder and the official results disagree. */
data class Mismatch(val bib: Int, val transponder: RaceTime, val official: RaceTime)

/** Compares the finish times in a transponder log with the official results of [stageNumber]. */
fun crossCheck(race: Race, stageNumber: Int, log: Path): List<Mismatch> {
    val stage = race.stage(stageNumber)
    val official = race.results(stageNumber).associate { it.bib to it.time }
    return TransponderLog.readAll(log)
        .filter { it.isFinish(stage.km) }
        .mapNotNull { reading ->
            val officialTime = official[reading.bib] ?: return@mapNotNull null
            val chipTime = RaceTime(reading.seconds)
            if (chipTime == officialTime) null else Mismatch(reading.bib, chipTime, officialTime)
        }
}
```

```console
$ ./gradlew -q run --args="transponder 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📡 Stage 4 transponder log · 70 of 71 finish times match
   ⚠️  Jonas Vermeulen: transponder 4:12:06 · official 4:12:08 (2 s)
```

One chip and one official time disagree by two seconds: a question for the race jury.

> [!KEY] Annotate the Java side and the crash becomes a compile error
> With `@NullMarked` and `@Nullable`, Kotlin reads Java types as `T` or `T?` instead of platform types, and a JSpecify mismatch is a compile error. Annotating the Java code you call is the cheapest null safety you'll ever buy.

```quiz
? `TransponderLog` is `@NullMarked`, and `readAll` has no `@Nullable` anywhere. How does Kotlin see its return type?
+ `(Mutable)List<TransponderReading>`: the list and its elements are non-null
- `List<TransponderReading?>?`, because Java can always return `null`
- `(Mutable)List<TransponderReading!>!`, because only `@Nullable` changes anything
> `@NullMarked` makes "non-null" the default for every type in the class, so only the types marked `@Nullable` become nullable in Kotlin.
```

## Step 4: Let Java call Peloton: `@file:JvmName`

Now the other direction. The press office's release is a Java class that calls Peloton's Kotlin classifications. Copy it in, and give `Main.kt` a `press` command: add `import dev.peloton.press.PressOffice`, the branch `"press" -> println("📰 ${PressOffice.finalRelease(race)}")` and `| press` in the usage line.

```console
$ mkdir -p src/main/java/dev/peloton/press
$ cp ../08-neutral-service/src/main/java/dev/peloton/press/PressOffice.java src/main/java/dev/peloton/press/
```

```java title="PressOffice.java"
public static String finalRelease(Race race) {
    List<TimeStanding> gc = Classifications.generalClassification(race);
    TimeStanding winner = gc.get(0);
    TimeStanding second = gc.get(1);
    return winner.getRider().getName() + " wins in " + winner.getTime()
            + ", " + second.getGap().getSeconds() + " s ahead of " + second.getRider().getName() + ".";
}
```

This is the Java the press office wants to write. `javac` doesn't agree yet:

```console
$ ./gradlew -q run --args="press"
/…/src/main/java/dev/peloton/press/PressOffice.java:3: error: cannot find symbol
import dev.peloton.Classifications;
                  ^
  symbol:   class Classifications
  location: package dev.peloton
…
4 errors
```

(Trimmed.) Four errors, and each one is a Kotlin feature that Java can't see. Start with the class name. Kotlin puts the top-level functions of `Classifications.kt` in a class named after the file:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.ClassificationsKt
Compiled from "Classifications.kt"
public final class dev.peloton.ClassificationsKt {
  public static final java.util.List<dev.peloton.TimeStanding> generalClassification(dev.peloton.Race, int, boolean);
  public static java.util.List generalClassification$default(dev.peloton.Race, int, boolean, int, java.lang.Object);
  …
```

(Trimmed.) Rename that class with a file annotation. It goes on the very first line of `Classifications.kt`, before `package`:

```kotlin title="Classifications.kt"
@file:JvmName("Classifications")

package dev.peloton
```

```console
$ ./gradlew -q run --args="press"
/…/src/main/java/dev/peloton/press/PressOffice.java:12: error: method generalClassification in class Classifications cannot be applied to given types;
        List<TimeStanding> gc = Classifications.generalClassification(race);
                                               ^
  required: Race,int,boolean
  found:    Race
  reason: actual and formal argument lists differ in length
…
3 errors
```

(Trimmed.) The class is found. Kotlin callers never notice the rename.

## Step 5: Default arguments for Java: `@JvmOverloads`

Java has no default arguments. The `javap` output above shows what Kotlin compiles instead: one method with every parameter, plus a synthetic `$default` helper that Kotlin callers use and Java can't. `@JvmOverloads` asks for the Java-style overloads too. Put it on `generalClassification`:

```kotlin title="Classifications.kt"
@JvmOverloads
fun generalClassification(
    race: Race,
    afterStage: Int = race.stages.size,
    withBonuses: Boolean = true,
): List<TimeStanding> {
```

```console
$ ./gradlew -q run --args="press"
…
2 errors
$ javap -cp build/classes/kotlin/main dev.peloton.Classifications | grep generalClassification
  public static final java.util.List<dev.peloton.TimeStanding> generalClassification(dev.peloton.Race, int, boolean);
  public static java.util.List generalClassification$default(dev.peloton.Race, int, boolean, int, java.lang.Object);
  public static final java.util.List<dev.peloton.TimeStanding> generalClassification(dev.peloton.Race, int);
  public static final java.util.List<dev.peloton.TimeStanding> generalClassification(dev.peloton.Race);
  public static final int access$generalClassification$placeSum(kotlin.ranges.IntRange, dev.peloton.Race, int);
```

Now there's a one-argument and a two-argument version, each filling in the defaults from the right. Two errors left: `getTime()` and `getGap()`.

```quiz
? With `@JvmOverloads`, which call can Java make?
+ `generalClassification(race, 4)`, leaving `withBonuses` at its default
- `generalClassification(race, false)`, skipping `afterStage`
- Any combination, because Java gets one overload for each subset of parameters
> `@JvmOverloads` drops default parameters from the end only: `(race)`, `(race, afterStage)` and the full `(race, afterStage, withBonuses)`. To skip a parameter in the middle, Java must pass every argument.
```

## Step 6: Value classes and Java: name mangling

`TimeStanding` has a `time` and a `gap` of type `RaceTime`, the value class from Day 2. Look at what Java sees:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.TimeStanding
Compiled from "Classifications.kt"
public final class dev.peloton.TimeStanding {
  public final dev.peloton.Rider getRider();
  public final int getTime-o3Zzp0U();
  public final int getGap-o3Zzp0U();
  …
```

(Trimmed.) At run time a `RaceTime` is a plain `int`, so the getter returns `int`. Kotlin **mangles** the name of every function whose signature mentions a value class: it adds a hash, here `-o3Zzp0U`. That keeps `fun f(time: RaceTime)` from clashing with `fun f(seconds: Int)`, and because a Java identifier can't contain `-`, Java can't call these methods and bypass the type.

Kotlin 2.5 can add Java-friendly versions next to the mangled ones with `@JvmExposeBoxed`. It's still experimental, so it needs an opt-in too:

```kotlin title="Classifications.kt"
/** One rider's line in a classification by time. [gap] is the time behind the leader. */
@OptIn(ExperimentalStdlibApi::class)
@JvmExposeBoxed
data class TimeStanding(val rider: Rider, val time: RaceTime, val gap: RaceTime)
```

Leave out the `@OptIn` line and the build tells you why it's there:

```console
$ ./gradlew -q run --args="press"
e: file:///…/src/main/kotlin/dev/peloton/Classifications.kt:19:2 This declaration needs opt-in. Its usage must be marked with '@kotlin.ExperimentalStdlibApi' or '@OptIn(kotlin.ExperimentalStdlibApi::class)'
```

(Trimmed.) With both lines in place, `javap` shows a boxed getter next to each mangled one, and a public constructor Java can call:

```console
$ javap -cp build/classes/kotlin/main dev.peloton.TimeStanding
Compiled from "Classifications.kt"
public final class dev.peloton.TimeStanding {
  public dev.peloton.TimeStanding(dev.peloton.Rider, dev.peloton.RaceTime, dev.peloton.RaceTime);
  public final dev.peloton.Rider getRider();
  public final int getTime-o3Zzp0U();
  public final dev.peloton.RaceTime getTime();
  public final int getGap-o3Zzp0U();
  public final dev.peloton.RaceTime getGap();
  …
```

(Trimmed.) The boxed getters return a real `RaceTime` object, which costs an allocation, so Kotlin keeps calling the fast mangled ones. Run the press release, then bring in the interop tests:

```console
$ ./gradlew -q run --args="press"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
📰 Andrés Quintanar wins in 24:48:21, 1 s ahead of Mats Halvorsen.
$ cp ../08-neutral-service/src/test/kotlin/dev/peloton/InteropTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 57 tests passed
```


> [!KEY] Kotlin features need a Java-shaped door
> File classes, default arguments and value classes don't exist in Java. `@file:JvmName`, `@JvmOverloads` and `@JvmExposeBoxed` each add a door Java can use, and Kotlin callers don't change at all.

```quiz
? Why does Kotlin name the getter `getTime-o3Zzp0U()` instead of `getTime()`?
+ At run time the getter returns a plain `int`, and the mangled name keeps that signature from clashing with others and out of Java's reach
- To stop Java code from reading the time at all
- The JVM can't load a method that returns a value class
> At run time `RaceTime` is an `int`. The hash makes the signature unique, and the `-`, which Java identifiers can't contain, keeps Java from bypassing the type. `@JvmExposeBoxed` adds a separate `getTime()` that returns a boxed `RaceTime`.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 57 tests passed`
- [ ] `./gradlew -q run --args="transponder 4"` reports `70 of 71 finish times match` and the 2-second disagreement
- [ ] `./gradlew -q run --args="press"` prints the release from Java
- [ ] You've seen the `NullPointerException` without JSpecify and the `Unsafe call` error with it
- [ ] You've found `getTime-o3Zzp0U()` with `javap`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · A release after any stage
> Add `PressOffice.stageRelease(Race race, int stage)` in Java, returning `"After stage 4, Iñigo Sarasola leads by 1 s."` for stage 4, and a test for it in `InteropTest`. Done when `./gradlew -q test` prints `✅ 58 tests passed`.
>
> > [!HINT] Which overload?
> > `@JvmOverloads` already gave Java `generalClassification(race, stage)`. Copy the shape of `finalRelease`.
>
> > [!HINT] The leader's margin
> > The leader is `gc.get(0)`; the margin is the second rider's gap: `gc.get(1).getGap().getSeconds()`.
>
> > [!ANSWER]
> > ```java title="PressOffice.java"
> > public static String stageRelease(Race race, int stage) {
> >     List<TimeStanding> gc = Classifications.generalClassification(race, stage);
> >     TimeStanding leader = gc.get(0);
> >     TimeStanding second = gc.get(1);
> >     return "After stage " + stage + ", " + leader.getRider().getName() + " leads by "
> >             + second.getGap().getSeconds() + " s.";
> > }
> > ```
> >
> > ```kotlin title="InteropTest.kt"
> > @Test
> > fun `the press office can ask for any stage`() {
> >     assertEquals("After stage 4, Iñigo Sarasola leads by 1 s.", PressOffice.stageRelease(race, 4))
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 58 tests passed`.

> [!CHALLENGE] Cat 2 · The lanterne rouge, from Java
> The press office wants `PressOffice.lanterneRouge(Race race, int stage)`, returning `"Luca Vianello is the lanterne rouge of stage 4."`. Call Peloton's extension function `lanterneRouge` from Java, give its file class a nicer name than `StageReportKt`, and handle the case where nobody finished. Done when a new test passes and `./gradlew -q test` prints `✅ 58 tests passed`.
>
> > [!HINT] What does an extension look like from Java?
> > A static method whose first parameter is the receiver: `lanterneRouge(race.results(stage))`. Add `@file:JvmName("StageReport")` to `StageReport.kt` and import `dev.peloton.StageReport` and `dev.peloton.StageResult` in Java.
>
> > [!HINT] Can it return null?
> > In Kotlin it returns `StageResult?`. Java has no such type, so check for `null` yourself. (Kotlin marks the return value with `org.jetbrains.annotations.Nullable` in the bytecode, which IDEs use to warn Java callers.)
>
> > [!ANSWER]
> > ```kotlin title="StageReport.kt"
> > @file:JvmName("StageReport")
> >
> > package dev.peloton
> > ```
> >
> > ```java title="PressOffice.java"
> > public static String lanterneRouge(Race race, int stage) {
> >     StageResult last = StageReport.lanterneRouge(race.results(stage));
> >     if (last == null) {
> >         return "Nobody finished stage " + stage + ".";
> >     }
> >     return race.nameOf(last.getBib()) + " is the lanterne rouge of stage " + stage + ".";
> > }
> > ```
> >
> > ```kotlin title="InteropTest.kt"
> > @Test
> > fun `Java can call an extension function`() {
> >     assertEquals("Luca Vianello is the lanterne rouge of stage 4.", PressOffice.lanterneRouge(race, 4))
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 58 tests passed`.

> [!CHALLENGE] Cat 1 · Java does the sums
> The jury may give the winner a time penalty. Add `PressOffice.withPenalty(Race race, int penaltySeconds)` that returns the winner's new total as text, using `new RaceTime(penaltySeconds)` and `RaceTime`'s `plus` from Java. For a 20-second penalty it returns `"24:48:41"`. Done when a new test passes and `./gradlew -q test` prints `✅ 58 tests passed`.
>
> > [!HINT] What stops Java?
> > Write the Java first. `javac` says: `error: cannot find symbol` for `constructor RaceTime(int)`. In `javap`, `RaceTime` only has mangled statics such as `plus-8BbYDTk(int, int)` and a `constructor-impl(int)`.
>
> > [!HINT] The same door, on a different class
> > `@JvmExposeBoxed` also works on a value class itself: it adds a public constructor and boxed versions of its functions. Don't forget the opt-in.
>
> > [!ANSWER]
> > ```kotlin title="RaceTime.kt"
> > @OptIn(ExperimentalStdlibApi::class)
> > @JvmExposeBoxed
> > @JvmInline
> > value class RaceTime(val seconds: Int) : Comparable<RaceTime> {
> > ```
> >
> > ```java title="PressOffice.java"
> > /** The winner's final time if the jury gives them a time penalty. */
> > public static String withPenalty(Race race, int penaltySeconds) {
> >     RaceTime winnerTime = Classifications.generalClassification(race).get(0).getTime();
> >     return winnerTime.plus(new RaceTime(penaltySeconds)).toString();
> > }
> > ```
> >
> > Add `import dev.peloton.RaceTime;` to `PressOffice.java`, and the test:
> >
> > ```kotlin title="InteropTest.kt"
> > @Test
> > fun `Java can make and add race times`() {
> >     assertEquals("24:48:41", PressOffice.withPenalty(race, 20))
> > }
> > ```
> >
> > `./gradlew -q test` prints `✅ 58 tests passed`. `javap` on `RaceTime` now also lists `public dev.peloton.RaceTime(int);` and `public final dev.peloton.RaceTime plus(dev.peloton.RaceTime);`.

> [!TAKEAWAYS]
> - **Kotlin reads Java getters as properties**, so `reading.bib` calls `getBib()`, and Java code needs no changes to be called from Kotlin.
> - **An unannotated Java type is a platform type such as `TransponderReading!`**: Kotlin lets you use it as non-null without a check, which is how `crossCheck`'s first draft compiled and then threw a `NullPointerException`.
> - **JSpecify's `@NullMarked` and `@Nullable` turn platform types into `T` and `T?`**, so the same mistake becomes a compile error ("Unsafe call on receiver of nullable type").
> - **`@file:JvmName` renames a file's class** (`ClassificationsKt` becomes `Classifications`), and **`@JvmOverloads` gives Java the overloads that default arguments imply**, dropping parameters from the end.
> - **Functions that take or return a value class get mangled names like `getTime-o3Zzp0U()`** that Java can't call; `@JvmExposeBoxed`, experimental in Kotlin 2.5 and so behind `@OptIn(ExperimentalStdlibApi::class)`, adds boxed versions Java can use.

```quiz
? A Java method has no nullness annotations and returns `String`. What type does Kotlin give it?
- `String`, because Kotlin trusts Java's declared types
- `String?`, because any Java reference could be null
+ `String!`, a platform type: Kotlin lets you treat it either way and checks neither
> Without annotations Kotlin can't know, so it doesn't guess. A platform type keeps Java interop convenient, at the price of moving the null check to you.

? After `@NullMarked` and `@Nullable`, the old `crossCheck` draft stops compiling. Which change makes it correct?
- Add `!!` after `parseLine(it)`
+ Use `TransponderLog.readAll(log)`, or `mapNotNull { TransponderLog.parseLine(it) }`, so only real readings reach `isFinish`
- Annotate `crossCheck` with `@Nullable` as well
> `!!` would compile and crash on the first comment line, just like before. Skipping the lines that aren't readings fixes the logic, and both `readAll` and `mapNotNull` do that.

? Why must `@file:JvmName("Classifications")` come before `package dev.peloton`?
+ It annotates the whole file, and file annotations must come before the package directive
- `JvmName` only works in files without a package
- So that Java sees the class in the default package
> `@file:` annotations apply to the file itself, including the class Kotlin generates for its top-level functions. The class stays in `dev.peloton`, under its new name.

? Kotlin code calls `standing.time` on a `@JvmExposeBoxed` `TimeStanding`. Which getter runs?
- `getTime()`, the boxed one, because it now exists
+ `getTime-o3Zzp0U()`, the mangled one that returns a plain `int`, with no allocation
- Whichever was declared first
> `@JvmExposeBoxed` adds doors for Java only. Kotlin keeps using the mangled getter, so the value class stays free at run time.
```
