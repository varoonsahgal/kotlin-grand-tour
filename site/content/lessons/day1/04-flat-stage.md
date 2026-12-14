---
title: "Stage 2 · Flat Stage: Parse the Results"
short: Flat Stage
number: "1.4"
day: 1
kind: lab
minutes: 90
summary: Read the real start list and stage results into data classes, turn every blank field into null at the edge, and print a stage's top ten without a single !!.
objectives:
  - Model optional data with nullable properties in a data class
  - Parse CSV lines with toIntOrNull, ?: return null, ifBlank and ?.let
  - Read a file into a list with mapNotNull and a default argument
  - Print a results table that handles missing riders, nations and times with ?. and ?:
start: checkpoints/01-prologue
solution: checkpoints/02-flat-stage
---

Stage 1's functions worked on numbers you typed in. Now Peloton reads the real race: 72 riders and seven stages of results, including two riders with no nation and riders who didn't finish. By the end of this stage, `./gradlew -q run --args="stage 4"` prints Stage 4's top ten with their gaps, a dash for Tom Ashdown's missing nation, and the rider who abandoned, and the code never uses `!!`. Keep the [null safety](lesson:null-safety) briefing open: this is where you use it.

## Step 1: Read the data

Open the `checkpoints/01-prologue` folder in your IDE. Then open `data/riders.csv`:

```csv title="data/riders.csv"
# Kotlin Island Grand Tour 2026 · official start list
bib,name,team,nation,born
1,Mats Halvorsen,Coroutine Cycling,NOR,1999
2,Pieter Damsma,Coroutine Cycling,NED,1996
```

Line 19 is `25,Grégoire Masson,Null Safety Pro,,1995`: two commas in a row, so his nation is blank. Now open `data/results/stage-4.csv`, whose lines are in finishing order:

```csv title="data/results/stage-4.csv"
# Stage 4 · Granite Ridge → Mount Bytecode · 151.2 km
bib,time,bonus,sprint,kom,status
41,4:11:47,10,0,40,
1,4:11:55,6,0,20,
```

The last line is `94,,0,0,0,DNF`: rider 94 did not finish, so he has no time. Every file starts with a comment and a header, which your parser must skip. (`data/README.md` has the full race rules.)

## Step 2: Model a rider and a result

A **data class** is Kotlin's answer to a Java record: you list the properties, and the compiler writes the constructor, `equals`, `hashCode` and a readable `toString`. Day 2 covers them properly. Here, what matters is the `?` on each property that can be missing. Create two files next to `Main.kt`:

```kotlin title="Rider.kt"
package dev.peloton

/** A rider on the start list. [nation] is null when the start list leaves it blank. */
data class Rider(
    val bib: Int,
    val name: String,
    val team: String,
    val nation: String?,
    val born: Int,
)
```

```kotlin title="StageResult.kt"
package dev.peloton

/**
 * One line of a stage's results, in finishing order.
 * [time] is null for a rider who didn't finish (DNF) or didn't start (DNS).
 * [status] is null for a normal finish, otherwise "DNF", "DNS" or "OTL" (outside the time limit).
 */
data class StageResult(
    val bib: Int,
    val time: Int?,
    val bonus: Int,
    val sprint: Int,
    val kom: Int,
    val status: String?,
)
```

The trailing comma after the last property is allowed, and makes adding a property a one-line change. Run the tests to check that everything compiles:

```console
$ ./gradlew -q test
✅ 9 tests passed
```

```quiz
? A rider outside the time limit (OTL) has a time but is out of the race. Why does `StageResult` keep `time` and `status` as two separate nullable properties?
+ Because the two go missing independently: an OTL rider has a time and a status, a DNF rider has a status and no time
- Because a data class can have only one property of each type
- So that `status` can be computed from `time` later
> A normal finisher has a time and no status, a DNF or DNS rider has a status and no time, and an OTL rider has both. Two nullable properties describe all three cases.
```

## Step 3: Parse a rider

Create `Csv.kt` and write `parseRider`. It returns a `Rider` for a rider's line and `null` for the comment, the header and blank lines:

```kotlin title="Csv.kt"
package dev.peloton

/** Parses one line of riders.csv. Returns null for the header, comments and blank lines. */
fun parseRider(line: String): Rider? {
    // split on commas and trim, then build a Rider
}
```

> [!HINT] How do I tell a rider's line from the header and the comment?
> A rider's line starts with a number. `fields[0].toIntOrNull()` is `null` for `"bib"`, for `"# Kotlin Island…"` and for an empty line, and `?: return null` stops there.

> [!HINT] How does a blank nation become `null`?
> `fields[3].ifBlank { null }` keeps `"SWE"` and turns `""` into `null`. Named arguments (`bib = bib, name = fields[1], …`) keep the constructor call readable.

> [!ANSWER]
> ```kotlin title="Csv.kt"
> fun parseRider(line: String): Rider? {
>     val fields = line.split(",").map { it.trim() }
>     val bib = fields[0].toIntOrNull() ?: return null
>     return Rider(
>         bib = bib,
>         name = fields[1],
>         team = fields[2],
>         nation = fields[3].ifBlank { null },
>         born = fields[4].toInt(),
>     )
> }
> ```

If you'd declared `nation` as a plain `String` in Step 2, the compiler would stop you here, because `ifBlank { null }` can produce `null`:

```text
e: …/src/main/kotlin/dev/peloton/Csv.kt:11:18 Argument type mismatch: actual type is 'String?', but 'String' was expected.
```

Try the parser before any tests exist. Add three lines at the end of `main` in `Main.kt`:

```kotlin title="Main.kt"
    println(parseRider("13,Kai Lindqvist,Lambda Velo,SWE,1997"))
    println(parseRider("76,Tom Ashdown,Data Class Racing,,1999"))
    println(parseRider("bib,name,team,nation,born"))
```

```console
$ ./gradlew -q run
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 2 · Kotlin Harbour → Lighthouse Point · 182.5 km
   Winner 4:15:32 · 42.9 km/h
   Last rider +3:29
Rider(bib=13, name=Kai Lindqvist, team=Lambda Velo, nation=SWE, born=1997)
Rider(bib=76, name=Tom Ashdown, team=Data Class Racing, nation=null, born=1999)
null
```

That readable `Rider(bib=13, …)` is the data class's generated `toString`. Tom Ashdown's nation is a real `null`, not an empty string, and the header is "not a rider".

> [!KEY] Turn missing data into `null` at the edge
> Parse blank fields into `null` once, where the text comes in. From then on, the types say what can be missing, and the compiler checks every use.

## Step 4: Parse a result

`parseResult` follows the same pattern, with one twist: the time must go through Stage 1's `parseTime`, but only when there is one. Start with the obvious version and replace the three `println` lines in `main` with two new ones:

```kotlin title="Csv.kt"
/** Parses one line of a stage's results. Returns null for the header, comments and blank lines. */
fun parseResult(line: String): StageResult? {
    val fields = line.split(",").map { it.trim() }
    val bib = fields[0].toIntOrNull() ?: return null
    return StageResult(
        bib = bib,
        time = parseTime(fields[1]),
        bonus = fields[2].toInt(),
        sprint = fields[3].toInt(),
        kom = fields[4].toInt(),
        status = fields[5].ifBlank { null },
    )
}
```

```kotlin title="Main.kt"
    println(parseResult("41,4:11:47,10,0,40,"))
    println(parseResult("94,,0,0,0,DNF"))
```

```console
$ ./gradlew -q run
...
StageResult(bib=41, time=15107, bonus=10, sprint=0, kom=40, status=null)
Exception in thread "main" java.lang.IllegalArgumentException: Expected h:mm:ss but got ''
	at dev.peloton.RaceTimeKt.parseTime(RaceTime.kt:14)
	at dev.peloton.CsvKt.parseResult(Csv.kt:22)
```

Stage 1's `require` caught the rider who didn't finish. Fix the `time` line so that `parseTime` runs only for a non-blank time.

> [!HINT] How do I run `parseTime` only when there's a value?
> First make a blank time `null` with `ifBlank { null }`. Then a safe call to `let`, written `?.let { parseTime(it) }`, runs the block for a value and gives `null` for `null`.

> [!ANSWER]
> ```kotlin title="Csv.kt"
>         time = fields[1].ifBlank { null }?.let { parseTime(it) },
> ```

Leave out the `?` before `let` and the compiler explains why it's needed: `Argument type mismatch: actual type is 'String?', but 'String' was expected.` With the safe call:

```console
$ ./gradlew -q run
...
StageResult(bib=41, time=15107, bonus=10, sprint=0, kom=40, status=null)
StageResult(bib=94, time=null, bonus=0, sprint=0, kom=0, status=DNF)
```

> [!KEY] `?.let` runs code only when there's a value
> `value?.let { f(it) }` calls `f` for a non-null value and gives `null` otherwise. It's the one-line form of "if it's there, convert it".

```quiz
? Line `106,5:45:39,0,0,0,OTL` is a rider outside the time limit. What does `parseResult` return for it?
- `null`, because the rider is out of the race
- A `StageResult` with `time = null` and `status = "OTL"`
+ A `StageResult` with `time = 20739` and `status = "OTL"`
> The time isn't blank, so `?.let` parses it, and the status isn't blank either. Being out of the race is shown by the status, not by a missing time.
```

## Step 5: Read the files and bring in the tests

Now read whole files. Add these to `Csv.kt`, with `import java.io.File` under the `package` line:

```kotlin title="Csv.kt"
fun readRiders(file: File = File("data/riders.csv")): List<Rider> =
    file.readLines().mapNotNull { parseRider(it) }

fun readResults(stage: Int): List<StageResult> =
    File("data/results/stage-$stage.csv").readLines().mapNotNull { parseResult(it) }
```

`readLines()` is a Kotlin extension on `java.io.File` that returns a `List<String>`. `mapNotNull` calls `parseRider` on each line and keeps only the non-null results, so the comment and the header disappear in the same pass. Write `map` instead and the compiler notices that the list would contain nulls:

```text
e: …/src/main/kotlin/dev/peloton/Csv.kt:33:28 Return type mismatch: expected 'Rider', actual 'Rider?'.
```

The default argument on `readRiders` means the app calls `readRiders()`, while a test could hand it a different file. Paths such as `data/riders.csv` are relative to the project folder: Gradle runs the tests and the app there.

Everything `CsvTest` needs now exists, so bring it in from the solution folder and run it:

```console
$ cp ../02-flat-stage/src/test/kotlin/dev/peloton/CsvTest.kt src/test/kotlin/dev/peloton/
$ ./gradlew -q test
✅ 18 tests passed
```

Nine tests from Stage 1, nine new ones. Open `CsvTest.kt` and read them: they check a blank nation, a DNF, an OTL rider, the 72-rider start list and Stage 2's winner.

```quiz
? `readRiders()` returns 72 riders, but `riders.csv` has 74 lines. Where did the other two go?
- `readLines()` skips lines that start with `#` or a letter
+ `parseRider` returned `null` for the comment and the header, and `mapNotNull` dropped those nulls
- The 72 is a test assumption; the list really has 74 entries
> `mapNotNull` keeps only non-null results. The comment line and the header don't start with a number, so `parseRider` returns `null` for both.
```

## Step 6: Print the stage

Now replace all of `Main.kt` (the three test `println`s go too) with a `stage` command:

```kotlin title="Main.kt"
package dev.peloton

fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    when (args.firstOrNull()) {
        "stage" -> printStage(args.getOrNull(1)?.toIntOrNull() ?: 1)
        else -> println("Usage: stage <number>")
    }
}

fun printStage(stage: Int) {
    val riders = readRiders().associateBy { it.bib }
    val results = readResults(stage)
    val winnerTime = requireNotNull(results.first().time) { "The stage winner has no time" }

    println("🏁 Stage $stage · ${results.size} riders")
    results.take(10).forEachIndexed { index, result ->
        println(resultLine(index + 1, result, riders[result.bib], winnerTime))
    }
    for (result in results.filter { it.status != null }) {
        println("   ${result.status}  ${riders[result.bib]?.name ?: "Unknown rider #${result.bib}"}")
    }
}
```

Every null in `main` is handled where it appears. `args.firstOrNull()` is `null` when there are no arguments, so the `when` falls to `else`. `args.getOrNull(1)?.toIntOrNull() ?: 1` means "the second argument as a number, or Stage 1". `associateBy` builds a `Map<Int, Rider>` keyed by bib, and looking up a bib gives a `Rider?`, because the bib might not be on the start list. The winner's time can't be missing in good data, so `requireNotNull` says so with a message.

Each line of the table comes from `resultLine`. Add it below `printStage`:

```kotlin title="Main.kt"
fun resultLine(place: Int, result: StageResult, rider: Rider?, winnerTime: Int): String {
    val name = rider?.name ?: "Unknown rider"
    val nation = rider?.nation ?: "—"
    val team = rider?.team ?: ""
    val time = when {
        result.time == null -> result.status ?: "?"
        place == 1 -> formatTime(result.time)
        else -> formatGap(result.time - winnerTime)
    }
    return "${place.toString().padStart(3)}  ${name.padEnd(20)} ${nation.padEnd(3)}  ${team.padEnd(20)} ${time.padStart(8)}"
}
```

The first `when` branch rules out a missing time, so the compiler smart-casts `result.time` to `Int` in the other two. Delete that branch to see what it saves you:

```text
e: …/src/main/kotlin/dev/peloton/Main.kt:30:34 Argument type mismatch: actual type is 'Int?', but 'Int' was expected.
e: …/src/main/kotlin/dev/peloton/Main.kt:31:39 Unsafe operator call on receiver of nullable type 'Int?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
```

Put it back and run Stage 4:

```console
$ ./gradlew -q run --args="stage 4"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 4 · 72 riders
  1  Iñigo Sarasola       ESP  Smart Cast CC         4:11:47
  2  Mats Halvorsen       NOR  Coroutine Cycling       +0:08
  3  Andrés Quintanar     COL  Sealed Class Racing     +0:08
  4  Jonas Vermeulen      BEL  Extension Velo          +0:21
  5  Tom Ashdown          —    Data Class Racing       +2:13
  6  Dario Mancuso        ITA  Elvis Express           +2:13
  7  Santiago Ibarra      MEX  Extension Velo          +2:13
  8  Mathis Garnier       FRA  Companion Pro Team      +2:13
  9  Yuto Arakawa         JPN  Null Safety Pro         +2:13
 10  Yohannes Tesfay      ERI  Flow Motion             +2:13
   DNF  Kenji Moriyama
```

To pass arguments from the IDE:

- **IntelliJ IDEA:** click the green ▶ next to `fun main`, then edit the run configuration it created (*Run › Edit Configurations…*) and set **Program arguments** to `stage 4`.
- **VS Code:** *Terminal › Run Task…* › **Peloton: run**, and accept the default `stage 4` or type another.

<!-- screenshot: intellij-program-arguments · IntelliJ IDEA's Run/Debug Configurations dialog for MainKt with Program arguments set to stage 4 -->

<!-- screenshot: vscode-run-task-args · VS Code's input box from the Peloton: run task, with the default "stage 4" filled in -->

Try `stage 6` (a rider outside the time limit) and no arguments at all:

```console
$ ./gradlew -q run --args="stage 6"
🚴 Peloton · Kotlin 2.5.0 · JDK 25
🏁 Stage 6 · 70 riders
  1  Andrés Quintanar     COL  Sealed Class Racing   5:02:39
  2  Mats Halvorsen       NOR  Coroutine Cycling        s.t.
...
   OTL  Sergio Bastida
$ ./gradlew -q run
🚴 Peloton · Kotlin 2.5.0 · JDK 25
Usage: stage <number>
```

```quiz
? What does `./gradlew -q run --args="stage x"` print, and why?
- `Usage: stage <number>`, because `x` isn't a number
- A `NumberFormatException`, because `x` can't be converted
+ Stage 1's table, because `"x".toIntOrNull()` is `null` and `?: 1` supplies Stage 1
> The first argument is `"stage"`, so the `stage` branch runs. `toIntOrNull()` turns `"x"` into `null`, and the Elvis operator falls back to 1, so you get `🏁 Stage 1 · 72 riders`.
```

## ✅ Done when

- [ ] `./gradlew -q test` prints `✅ 18 tests passed`
- [ ] `./gradlew -q run --args="stage 4"` shows `—` for Tom Ashdown's nation and `DNF  Kenji Moriyama` at the end
- [ ] Your code contains no `!!`

## ⛰️ KOM climbs

> [!CHALLENGE] Cat 3 · Find a rider by name
> Add `findRider(riders: List<Rider>, query: String): Rider?` to `Csv.kt`. It returns the first rider whose name contains `query`, ignoring upper and lower case, or `null`. Add this test to `CsvTest`; you're done when the summary line goes up by one (`✅ 19 tests passed` if this is your first climb).
>
> ```kotlin title="CsvTest.kt"
> @Test
> fun `finds a rider by part of the name`() {
>     assertEquals(76, findRider(readRiders(), "ashdown")?.bib)
>     assertNull(findRider(readRiders(), "Merckx"))
> }
> ```
>
> > [!HINT] Which function finds one element, or nothing?
> > `firstOrNull { condition }` returns the first element that matches, or `null` when none does.
>
> > [!HINT] How do I ignore case?
> > `String.contains` takes a named argument: `contains(query, ignoreCase = true)`.
>
> > [!ANSWER]
> > ```kotlin title="Csv.kt"
> > /** The first rider whose name contains [query], ignoring upper and lower case, or null if nobody matches. */
> > fun findRider(riders: List<Rider>, query: String): Rider? =
> >     riders.firstOrNull { it.name.contains(query, ignoreCase = true) }
> > ```
> >
> > On the reference solution, the tests print `✅ 19 tests passed`. The test's `?.bib` is needed because `findRider` returns a `Rider?`.

> [!CHALLENGE] Cat 2 · A stage that hasn't been raced
> `./gradlew -q run --args="stage 9"` currently crashes with `java.io.FileNotFoundException: data/results/stage-9.csv (No such file or directory)`. Make `readResults` return an empty list for a stage with no file, and make `printStage` print `🏁 Stage 9 hasn't been raced` instead. Add this test; you're done when the summary line goes up by one and the app prints that line.
>
> ```kotlin title="CsvTest.kt"
> @Test
> fun `a stage that wasn't raced has no results`() {
>     assertEquals(emptyList(), readResults(9))
> }
> ```
>
> > [!HINT] How do I make "the file, if it exists" nullable?
> > `file.takeIf { it.exists() }` is the file when the condition holds and `null` when it doesn't. A safe call then reads it only if it's there.
>
> > [!HINT] How do I turn a nullable list into an empty one?
> > `?.readLines()` gives a `List<String>?`; `.orEmpty()` turns `null` into an empty list. In `printStage`, check `results.isEmpty()` before `results.first()`, print the message and `return`.
>
> > [!ANSWER]
> > ```kotlin title="Csv.kt"
> > fun readResults(stage: Int): List<StageResult> =
> >     File("data/results/stage-$stage.csv")
> >         .takeIf { it.exists() }
> >         ?.readLines()
> >         .orEmpty()
> >         .mapNotNull { parseResult(it) }
> > ```
> >
> > ```kotlin title="Main.kt"
> >     val results = readResults(stage)
> >     if (results.isEmpty()) {
> >         println("🏁 Stage $stage hasn't been raced")
> >         return
> >     }
> > ```
> >
> > ```console
> > $ ./gradlew -q run --args="stage 9"
> > 🚴 Peloton · Kotlin 2.5.0 · JDK 25
> > 🏁 Stage 9 hasn't been raced
> > ```
> >
> > On the reference solution, the tests print `✅ 19 tests passed`.

> [!CHALLENGE] Cat 1 · Survive a broken line
> `parseRider("13,Kai Lindqvist")` throws `java.lang.IndexOutOfBoundsException: Index 2 out of bounds for length 2`. Make `parseRider` return `null` for a line with missing fields or a birth year that isn't a number, still without `!!` or `try`. Add this test; you're done when the summary line goes up by one and Stage 4's table hasn't changed.
>
> ```kotlin title="CsvTest.kt"
> @Test
> fun `a broken line is not a rider`() {
>     assertNull(parseRider("13,Kai Lindqvist"))
>     assertNull(parseRider("13,Kai Lindqvist,Lambda Velo,SWE,nineteen"))
> }
> ```
>
> > [!HINT] Is there a safe version of `fields[2]`?
> > `fields.getOrNull(2)` returns `null` instead of throwing when the index is out of range.
>
> > [!HINT] Can `?: return null` go inside the constructor call?
> > Yes: `return` is an expression, so `name = fields.getOrNull(1) ?: return null` works as an argument. For the year, chain `?.toIntOrNull()` before the Elvis.
>
> > [!ANSWER]
> > ```kotlin title="Csv.kt"
> > fun parseRider(line: String): Rider? {
> >     val fields = line.split(",").map { it.trim() }
> >     val bib = fields[0].toIntOrNull() ?: return null
> >     return Rider(
> >         bib = bib,
> >         name = fields.getOrNull(1) ?: return null,
> >         team = fields.getOrNull(2) ?: return null,
> >         nation = fields.getOrNull(3)?.ifBlank { null },
> >         born = fields.getOrNull(4)?.toIntOrNull() ?: return null,
> >     )
> > }
> > ```
> >
> > On the reference solution, the tests print `✅ 19 tests passed`, and `stage 4` prints the same table as before. Think about the trade-off: a broken line now disappears silently, so a real start list would also want a warning.

> [!TAKEAWAYS]
> - **A data class with nullable properties says exactly which data can be missing**: `Rider.nation` is a `String?`, while `Rider.name` is always there.
> - **Parse blank fields into `null` once, at the edge**, with `ifBlank { null }`, so the rest of Peloton works with types instead of empty strings.
> - **`value?.let { f(it) }` calls `f` only when the value isn't null**, which is how `parseResult` parses a time only when there is one.
> - **`mapNotNull` transforms a list and drops the nulls in one pass**, so `readRiders` turns 74 lines into 72 riders.
> - **A map lookup such as `riders[result.bib]` returns a nullable value**, and `?.` with `?:` turns a missing rider into a placeholder instead of a crash.

```quiz
? Why does `Rider` declare `nation: String?` rather than storing `""` for a blank nation?
+ With `String?` the compiler forces every use to handle the missing case; an empty string would slip through silently
- Empty strings aren't allowed in Kotlin data classes
- `String?` takes less memory than an empty `String`
> An empty string looks like a real value, so code would print it or compare it without thinking. `String?` makes the compiler ask "what if it's missing?" at every use, which is why the table shows `—`.

? `printStage` uses `requireNotNull(results.first().time)` but `resultLine` uses `?:` for a missing time. Why the difference?
+ A winner without a time means the data is broken, while a DNF rider without a time is normal and gets a placeholder
- `requireNotNull` only works on the first element of a list
- `resultLine` can't throw exceptions because it returns a `String`
> Missing values that are a normal part of the race get a fallback with `?:`. A value that must be there (the stage winner's time) gets `requireNotNull` with a message, so broken data fails loudly.

? `args.getOrNull(1)?.toIntOrNull() ?: 1`. When does the `?: 1` fallback apply?
- Only when there are no arguments at all
- Only when the second argument isn't a number
+ When there's no second argument or when it isn't a number
> `getOrNull(1)` is `null` without a second argument, and `toIntOrNull()` is `null` for text that isn't a number. The safe call passes either `null` along, and the Elvis operator supplies Stage 1.

? You change `mapNotNull` to `map` in `readRiders`. What happens?
+ The build fails: `map` would make a `List<Rider?>`, and `readRiders` promises a `List<Rider>`
- It compiles, and the list has 74 entries, two of them `null`
- It compiles, and the comment and header lines throw at run time
> The compiler tracks nullability inside generic types too, so a list that could contain `null` can't be returned as `List<Rider>`. The error says "Return type mismatch: expected 'Rider', actual 'Rider?'".
```
