---
title: "Podium: The Week in Review"
short: Podium
number: "5.5"
day: 5
kind: handout
minutes: 30
summary: The whole Grand Tour on one page, from a CLI that reads a CSV to a live web service; the five Kotlin ideas to take back to work; and where to ride next.
objectives:
  - Connect each day's Peloton feature to the Kotlin idea behind it
  - Name five Kotlin ideas you can use at work on Monday
  - Pick a next step: Kotlin Multiplatform, Spring Boot with Kotlin, Exposed, Kotest or MockK
---

Five days ago Peloton printed one line, its banner, and then stopped at its first `TODO()`. Today it's a web service: it parses results without a single `!!`, models a stage race in types the compiler checks, streams a stage live, and lets the jury hand the yellow jersey from Andrés Quintanar to Mats Halvorsen with one `POST`. Time to step onto the podium and look back down the road.

## The week in one table

| Day | What Peloton learned | The Kotlin idea behind it |
|---|---|---|
| 1 · Prologue | Read the start list and results, print a stage, count by team and nation | Nullable types with `?.` and `?:`, collection operations |
| 2 · Rolling Hills | A typed race model and the four jersey classifications, under test | Value classes, data classes, sealed types and an exhaustive `when` |
| 3 · The Mountains | A route book DSL, jury files checked line by line, Java classes calling in | Extension functions, lambdas with receivers, errors as values, Java interop |
| 4 · Time Trial | Time checks from several sources at once, a live race feed | Suspend functions, structured concurrency, Flow |
| 5 · Final Stage | A Ktor API, jury corrections, a live stream, the Queen Stage | `@Serializable` DTOs, immutable state swapped atomically, Server-Sent Events |

Notice how little each day threw away. The parser from Day 1 still feeds the API, Day 3's `checkResults` became a 422 response, and Day 4's `liveStage` became an HTTP stream with one `collect`.

> [!KEY] Small, well-typed pieces compound
> Each day's functions took clear types and returned clear types, so the next day could build on them without opening them up again. The web service on Day 5 is mostly glue.

## Five ideas to take back to work

These are the ideas that pay off in any Kotlin codebase, not just a race-results service.

1. **Put "might be missing" in the type.** A `String?` must be handled before use, and a `String` can't be null. Tom Ashdown's blank nation never crashed anything all week.
2. **Make wrong states impossible to write.** `RaceTime` can't be mixed up with a bib, and a `when` over a sealed type has no `else`, so adding `BreakawayAlert` made the compiler list every place that had to handle it.
3. **Return expected failures as values.** A jury file full of mistakes isn't exceptional, it's Tuesday. `Checked.Invalid` carried every problem, and the API sent them all in one answer.
4. **Give concurrency a structure.** Coroutines live in a scope and are cancelled with it. A Flow describes a stream once and runs it per collector. Shared state is an immutable value swapped with `update`, not a lock.
5. **Start small: Kotlin and Java share one build.** Stage 8's Java `PressOffice` called Kotlin code and Kotlin read Java's `TransponderLog`. You can add Kotlin to an existing Java project one test or one class at a time.

> [!KEY] The compiler is your team car
> Nullable types, sealed hierarchies and exhaustive `when` move whole kinds of bugs from production to compile time. Every one of the five ideas above lets the compiler check something you used to check by hand.

## Where to ride next

You know enough Kotlin to be productive. Here's where to go from here, depending on your work.

- **Kotlin Multiplatform** shares Kotlin code across platforms. It's Stable on Android, iOS, desktop, server and JS, and Compose Multiplatform (1.13.0) shares the UI too, Stable on iOS and desktop and Beta on the web.
- **Spring Boot with Kotlin.** If your services run on Spring, Kotlin is a first-class citizen there: Spring Boot 4 uses Kotlin 2.2 as its baseline, and everything from this week carries over.
- **Exposed** is JetBrains' SQL library for Kotlin (1.6.1 at the time of writing): a natural next step after Peloton's in-memory race.
- **Kotest** (6.2.7) is a test framework for Kotlin; version 6 needs JDK 11 or later and Kotlin 2.2 or later.
- **MockK** (1.14.13) is a mocking library for Kotlin, for tests that need test doubles.

The [cheat sheet](page:cheat-sheet) has the syntax from all five days on one page, and the [takeaways page](page:takeaways) collects every lesson's key takeaways. When you've finished the Queen Stage, collect your [finisher's certificate](page:certificate).

```quiz
? On Day 5, the Queen Stage added `BreakawayAlert` to the sealed interface `RaceEvent`. Which of the five ideas made sure no screen forgot to handle it?
- Return expected failures as values
+ Make wrong states impossible to write: every `when` without `else` stopped compiling until it handled the new case
- Give concurrency a structure
> Exhaustive `when` over a sealed type turns "did we handle every case?" into a compile error instead of a code review question.
```

> [!TAKEAWAYS]
> - **Peloton grew without being rewritten**: Day 1's parser, Day 3's `checkResults` and Day 4's `liveStage` all ended up behind Day 5's API, because each day built on types and functions that already worked.
> - **Nullable types, sealed hierarchies and an exhaustive `when` let the Kotlin compiler catch whole kinds of bugs** that Java code usually leaves to tests and code review.
> - **Expected failures work best as values**: `Checked.Invalid` carried every problem in a jury file, so the API could send them all in one answer.
> - **Kotlin's concurrency has structure**: coroutines are scoped and cancellable, Flow describes a stream once, and shared state can be an immutable value swapped atomically with `MutableStateFlow.update`.
> - **Kotlin and Java can share one build**, so a Java team can adopt Kotlin one test or one class at a time.

```quiz
? A teammate asks where to start with Kotlin in your company's large Java service. Which suggestion matches what Stage 8 showed?
- Rewrite the service in Kotlin before adding any new features
+ Add Kotlin to the existing build, starting with a test or one new class, and call it from Java as needed
- Start a separate Kotlin service and copy the Java code into it
> Kotlin and Java compile together and call each other directly, so adoption can be gradual.

? Which statement about the Queen Stage's `RaceDesk` is true?
- It locks the race with `synchronized` while a correction is applied
+ It keeps the race and its history in one immutable value and replaces it with one atomic `updateAndGet`
- It writes every correction back to the CSV files
> Readers always see a consistent `DeskState`, and writers never block them. The corrections live in memory: restarting the server reloads the original files.

? Your team runs Spring Boot 4. What does that mean for the Kotlin you learned this week?
- You'd need Ktor to use coroutines
+ It carries over: Spring Boot 4 uses Kotlin 2.2 as its baseline, and null safety, data and sealed classes and coroutines work the same
- Spring Boot only supports Kotlin through a Java compatibility layer
> The language is the same on any framework. Spring adds its own conventions, not a different Kotlin.
```
