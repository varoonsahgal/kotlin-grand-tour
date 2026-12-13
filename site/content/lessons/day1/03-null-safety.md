---
title: "Null Safety: Make \"Might Be Missing\" Part of the Type"
short: Null safety
number: "1.3"
day: 1
kind: handout
minutes: 45
summary: Nullable types, safe calls, the Elvis operator, early returns and smart casts, shown on the code that parses Peloton's start list and stage results, and why !! is a smell.
objectives:
  - Tell a nullable type from a non-null type and read the compiler errors that guard them
  - Chain safe calls with ?. and supply a fallback with ?:
  - Turn bad input into null with toIntOrNull and ifBlank, and stop early with ?: return null
  - Explain when the compiler smart-casts a nullable value to a non-null one
  - Choose requireNotNull with a message over !!
---

Two riders on the Kotlin Island start list have no nation, and a rider who abandons has no finishing time. In Java, those gaps travel through your code as `null` until something calls a method on one and a `NullPointerException` stops the race. Kotlin moves the question "might this be missing?" into the type, so the compiler checks every use before the code runs. This briefing uses the parsing code you'll write in Stage 2, [Csv.kt](repo:checkpoints/02-flat-stage/src/main/kotlin/dev/peloton/Csv.kt).

## Nullable types

**In Kotlin, `String` can never be null and `String?` can, and the compiler won't let you treat one as the other.** Think of a `String?` as a parcel with a "might be empty" label: you can pass it around freely, but you have to check inside before you use what's in it. Peloton's `Rider` says up front which field can be missing:

```kotlin title="Rider.kt"
/** A rider on the start list. [nation] is null when the start list leaves it blank. */
data class Rider(
    val bib: Int,
    val name: String,
    val team: String,
    val nation: String?,
    val born: Int,
)
```

The compiler holds you to it in both directions. Store `null` in a non-null type, as in a scratch file `Probe.kt` holding `val nation: String = null`, and the build stops:

```text
e: …/Probe.kt:3:22 Null cannot be a value of a non-null type 'String'.
```

Call a method on a nullable value without checking it, as in `nation.padEnd(3)` when `nation` is a `String?`, and it stops again:

```text
e: …/Main.kt:34:73 Unsafe call on receiver of nullable type 'String?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
```

These errors are the point. Every place a missing nation could have crashed Peloton is now a compile error you fix before the race starts.

> [!KEY] Kotlin makes "might be missing" part of the type
> `String?` can be null and `String` can't, and the compiler checks every use. A `NullPointerException` becomes a compile error you fix at your desk.

```quiz
? `Rider.name` is a `String` and `Rider.nation` is a `String?`. What does that tell a reader of the class?
+ Every rider has a name; a rider's nation may be missing, and code that uses it must handle that
- Both can be null, but `nation` is more likely to be
- `nation` is optional when you call the constructor, so you can leave it out
> The `?` is a promise checked by the compiler: `name` is always there and `nation` might not be. Nullable doesn't mean optional, though: the constructor still needs a value for `nation`, even if that value is `null`.
```

## Safe calls and the Elvis operator

**`?.` calls a method only when the value isn't null, and `?:` supplies a fallback when it is.** Together they replace most `if (x != null)` checks. With the riders in a map by bib (`readRiders().associateBy { it.bib }`), these three lines printed `null`, `3` and `Unknown rider`:

```kotlin
println(riders[76]?.nation?.length)            // Tom Ashdown has no nation: null
println(riders[13]?.nation?.length)            // Kai Lindqvist, "SWE": 3
println(riders[999]?.name ?: "Unknown rider")  // there's no bib 999: Unknown rider
```

Looking up a key in a map can fail, so `riders[76]` is a `Rider?`. Each `?.` passes `null` along instead of calling the next method, so a chain is null as soon as any link is. The **Elvis operator** `?:` works like the spare wheel in the team car: it's used only when the first one has failed. Stage 2's table uses it to print a dash for a missing nation:

```kotlin title="Main.kt"
val name = rider?.name ?: "Unknown rider"
val nation = rider?.nation ?: "—"
```

Both `name` and `nation` are plain `String`s now, so the rest of the function never thinks about null again.

```quiz
? `rider` is a `Rider?`. What type is `rider?.nation ?: "—"`?
- `String?`, because `nation` is nullable
- `Any`, because the two sides could have different types
+ `String`, because the Elvis operator replaces any `null` with `"—"`
> `rider?.nation` is a `String?`: null if the rider or the nation is missing. `?: "—"` replaces that null with a `String`, so the whole expression can't be null.
```

## Turning bad input into `null`, and stopping early

**Functions such as `toIntOrNull()` and `ifBlank { null }` turn "bad input" into `null`, and `?: return null` turns that `null` into an early exit.** Here is `parseRider`, which must return a `Rider` for a real line and `null` for the header, comments and blank lines:

```kotlin title="Csv.kt"
fun parseRider(line: String): Rider? {
    val fields = line.split(",").map { it.trim() }
    val bib = fields[0].toIntOrNull() ?: return null
    return Rider(
        bib = bib,
        name = fields[1],
        team = fields[2],
        nation = fields[3].ifBlank { null },
        born = fields[4].toInt(),
    )
}
```

`toInt()` throws on anything that isn't a number (`NumberFormatException: For input string: "1x"`). `toIntOrNull()` returns `null` instead. On `"13"`, `"bib"`, `""` and `" 7"` it gave `[13, null, null, null]`; the last one is null because of the space, which is why `parseRider` trims every field first.

`return null` is an expression in Kotlin, so it can sit on the right of `?:`. For the header line, `"bib".toIntOrNull()` is `null`, and the function returns at once; past that line, `bib` is a plain `Int`. A bouncer at the team bus works the same way: no valid pass, no entry, and everyone inside has one.

`ifBlank { null }` keeps text that has something in it and swaps blank text for `null`: `"SWE"`, `""` and `"  "` gave `[SWE, null, null]`. That's how a blank nation becomes `nation = null`.

A time needs one more step, because only a non-blank time should be parsed. `?.let { ... }` runs a block only when the value isn't null:

```kotlin title="Csv.kt"
time = fields[1].ifBlank { null }?.let { parseTime(it) },
```

Write `parseTime(fields[1])` instead and the rider who abandoned stops the program: `IllegalArgumentException: Expected h:mm:ss but got ''`. Write `.let` without the `?` and the compiler refuses, because `parseTime` needs a `String` and `it` could be null: `Argument type mismatch: actual type is 'String?', but 'String' was expected.`

> [!KEY] `?: return null` turns "not a number" into "not a rider"
> `toIntOrNull()` makes bad input `null`, and the Elvis operator turns that `null` into an early return. Past that line, the value is non-null, and the compiler knows it.

```quiz
? `parseResult("94,,0,0,0,DNF")` gives a result whose `time` is `null`. Which part of `fields[1].ifBlank { null }?.let { parseTime(it) }` makes sure `parseTime` never sees the empty text?
- `ifBlank` skips the field entirely
- `parseTime` returns `null` for blank text
+ `ifBlank { null }` turns `""` into `null`, and `?.let` skips the block when its receiver is `null`
> The safe call `?.let` runs `parseTime` only for a non-null value. For a DNF the field is blank, `ifBlank` makes it `null`, and the whole expression is `null` without calling `parseTime`.
```

## Smart casts

**After you check a value for null, the compiler treats it as non-null for as long as it can prove nothing changed it.** This is a **smart cast**. Like a commissaire who has checked a bike before the start, the compiler doesn't make you check again on every lap. Stage 2's table uses it:

```kotlin title="Main.kt"
val time = when {
    result.time == null -> result.status ?: "?"
    place == 1 -> formatTime(result.time)
    else -> formatGap(result.time - winnerTime)
}
```

`result.time` is an `Int?`, but in the second and third branches the first branch has already ruled out `null`, so it's an `Int`. Delete the first branch and both uses fail to compile:

```text
e: …/Main.kt:30:34 Argument type mismatch: actual type is 'Int?', but 'Int' was expected.
e: …/Main.kt:31:39 Unsafe operator call on receiver of nullable type 'Int?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
```

A smart cast needs a value that can't change between the check and the use: a local `val`, or a `val` property declared in the same module. Change `StageResult.time` to a `var` and the compiler can't promise that any more:

```text
e: …/Main.kt:31:34 Smart cast to 'Int' is impossible, because 'time' is a mutable property that could be mutated concurrently.
```

That's one more reason to prefer `val`.

```quiz
? Why does `formatGap(result.time - winnerTime)` compile in the `else` branch, when `result.time` is an `Int?`?
+ The first branch already handled `result.time == null`, so the compiler smart-casts it to `Int` in the branches after it
- `when` converts `null` to 0 in later branches
- The subtraction operator accepts nullable numbers
> Branches of a `when` are tried in order, so by the `else` the compiler knows `result.time` isn't null. That works because `time` is a `val`; as a `var` the smart cast is refused.
```

## `requireNotNull` instead of `!!`

**When a value really must be there, say so with `requireNotNull` and a message; don't silence the compiler with `!!`.** `!!` means "I promise this isn't null": it turns a `String?` into a `String` and throws if you were wrong. On the rider who abandoned Stage 4, the two styles fail like this:

```kotlin
dnf.time!! + 1
requireNotNull(dnf.time) { "Bib ${dnf.bib} has no time" }
```

```text
Exception in thread "main" java.lang.NullPointerException
Exception in thread "main" java.lang.IllegalArgumentException: Bib 94 has no time
```

The `!!` gives a bare `NullPointerException` with no message: the very crash null safety was meant to prevent. `requireNotNull` says what was missing and why it mattered. (Without a message it says `Required value was null.`) Stage 2 uses it where an empty winner's time would mean broken data:

```kotlin title="Main.kt"
val winnerTime = requireNotNull(results.first().time) { "The stage winner has no time" }
```

`!!` is a smell because it hides a decision. Each one asks a question worth answering: should this value be nullable at all? Is there a sensible fallback (`?:`)? Should the function stop early (`?: return`)? Or is it a broken assumption that deserves a message (`requireNotNull`)? Values that come from Java code are a special case, which [Stage 8](lesson:neutral-service) covers.

> [!KEY] `!!` is a promise without a reason
> `!!` throws a `NullPointerException` with no message when the promise breaks. Prefer a fallback with `?:`, an early return, or `requireNotNull` with a message that says what was missing.

```quiz
? A colleague's pull request adds `riders[result.bib]!!.name` to Stage 2's table. What's the best review comment?
- Fine: every bib in the results is on the start list, so it can never fail
+ Use `riders[result.bib]?.name ?: "Unknown rider"`, so a bib missing from the start list prints a placeholder instead of crashing
- Wrap the line in `try`/`catch (e: NullPointerException)`
> A missing bib is bad data, not a reason to stop the whole table. A safe call with an Elvis fallback keeps the program running and shows the problem, while `!!` would crash with a message-less `NullPointerException`.
```

> [!TAKEAWAYS]
> - **Kotlin makes "might be missing" part of the type**: `String?` can be null, `String` can't, and the compiler checks every use.
> - **A safe call `?.` passes `null` along instead of calling the method, and the Elvis operator `?:` supplies a fallback**, so `rider?.nation ?: "—"` is always a `String`.
> - **`toIntOrNull()` and `ifBlank { null }` turn bad or blank input into `null`**, and `?: return null` turns that `null` into an early return from a function such as `parseRider`.
> - **After a null check, the compiler smart-casts a value to its non-null type**, as long as it's a local `val` or a `val` property it can prove hasn't changed.
> - **`!!` throws a `NullPointerException` with no message**, so prefer `?:`, an early return, or `requireNotNull` with a message that says what was missing.

```quiz
? What does `"bib".toIntOrNull() ?: return null` do in `parseRider`?
- Throws `NumberFormatException`, which the caller catches
+ Returns `null` from `parseRider`, because `"bib"` isn't a number
- Sets `bib` to 0 and carries on
> `toIntOrNull()` gives `null` for text that isn't a number, and `?: return null` exits the function. That's how the header line becomes "not a rider".

? `riders[999]?.name ?: "Unknown rider"` prints `Unknown rider`. Why is `riders[999]` nullable in the first place?
+ Looking up a key that isn't in a map returns `null`, so `Map.get` returns `Rider?`
- Every value in a Kotlin map is nullable
- `associateBy` adds a `null` entry for missing bibs
> A map lookup can't promise the key exists, so `riders[999]` is a `Rider?`. The safe call and the Elvis operator turn "no such rider" into a readable placeholder.

? Which line does the compiler reject if `nation` is a `String?`?
- `val n = nation ?: "—"`
- `val length = nation?.length`
+ `val code = nation.uppercase()`
> Calling a method directly on a nullable value is an "unsafe call": the compiler asks for `?.` or a check first. The other two lines handle the null case.

? Why does `requireNotNull(results.first().time) { "The stage winner has no time" }` beat `results.first().time!!`?
- It's faster, because it skips the null check
- It returns 0 instead of throwing when the time is missing
+ It throws an `IllegalArgumentException` that says what was missing, where `!!` throws a `NullPointerException` with no message
> Both stop the program when the time is missing, but only `requireNotNull` explains why. Both return a non-null `Int` when the time is there.
```
