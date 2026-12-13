---
title: The Directeur Sportif's Guide
eyebrow: For instructors
summary: How to run the Kotlin Grand Tour in five days. The timetable, what to prepare the week before, how to run the room, where students get stuck on each stage, and how to run the Queen Stage.
---

In a stage race the directeur sportif rides in the team car. They don't pedal: they read the race, call the plan over the radio and hand up a spare wheel when someone punctures. That's your job for five days. This page has everything that isn't for students.

## The course at a glance

- **Five days, 22 lessons**: 9 road books (briefings you present), 12 stages (labs), the Queen Stage (the capstone) and one team-car how-to on testing.
- **Six hours of planned content a day**, 9:00 to 16:30 with breaks. There's no slack built in: when a stage runs long, the KOM climbs are what you drop.
- **One app all week.** Peloton starts as a banner and a few `TODO()`s and ends as a web service. Each stage starts from the checkpoint the stage before it ended on, so nobody is ever stuck behind.
- **Every output on the site comes from a real run** on JDK 25 and Kotlin 2.5.0, so students should see the same lines. The coroutine timings on Day 4 come from simulated delays, so they barely change between laptops.
- **One deck per day** on [the Slides page](page:slides), with speaker notes.

## Timetable

### Day 1 · Prologue

| Time | Session | Minutes |
|---|---|---:|
| 9:00 | [1.1 Why Kotlin](lesson:why-kotlin) | 45 |
| 9:45 | [1.2 Stage 1 · Clip In](lesson:clip-in) | 75 |
| 11:00 | Break | 15 |
| 11:15 | [1.3 Null safety](lesson:null-safety) | 45 |
| 12:00 | Lunch | 60 |
| 13:00 | [1.4 Stage 2 · Flat Stage](lesson:flat-stage) | 90 |
| 14:30 | Break | 15 |
| 14:45 | [1.5 Stage 3 · Intermediate Sprint](lesson:intermediate-sprint) | 105 |

### Day 2 · Rolling Hills

| Time | Session | Minutes |
|---|---|---:|
| 9:00 | [2.1 Classes and types](lesson:classes-and-types) | 60 |
| 10:00 | Break | 15 |
| 10:15 | [2.2 Stage 4 · Team Presentation](lesson:team-presentation) | 120 |
| 12:15 | Lunch | 60 |
| 13:15 | [2.3 Stage 5 · The Jerseys](lesson:the-jerseys) | 120 |
| 15:15 | Break | 15 |
| 15:30 | [2.4 Testing Kotlin](lesson:testing-kotlin) | 60 |

### Day 3 · The Mountains

| Time | Session | Minutes |
|---|---|---:|
| 9:00 | [3.1 Idiomatic Kotlin](lesson:idiomatic-kotlin) | 60 |
| 10:00 | Break | 15 |
| 10:15 | [3.2 Stage 6 · Route Book](lesson:route-book) | 110 |
| 12:05 | Lunch | 60 |
| 13:05 | [3.3 Stage 7 · The Descent](lesson:the-descent) | 100 |
| 14:45 | Break | 15 |
| 15:00 | [3.4 Stage 8 · Neutral Service](lesson:neutral-service) | 90 |

### Day 4 · Time Trial

| Time | Session | Minutes |
|---|---|---:|
| 9:00 | [4.1 Coroutines](lesson:coroutines) | 75 |
| 10:15 | Break | 15 |
| 10:30 | [4.2 Stage 9 · Time Checks](lesson:time-checks) | 105 |
| 12:15 | Lunch | 60 |
| 13:15 | [4.3 Flow](lesson:flow) | 75 |
| 14:30 | Break | 15 |
| 14:45 | [4.4 Stage 10 · Live Race](lesson:live-race) | 105 |

### Day 5 · Final Stage

| Time | Session | Minutes |
|---|---|---:|
| 9:00 | [5.1 Kotlin on the server](lesson:kotlin-on-the-server) | 60 |
| 10:00 | Break | 15 |
| 10:15 | [5.2 Stage 11 · Finish Line](lesson:finish-line) | 90 |
| 11:45 | Lunch | 60 |
| 12:45 | [5.3 Stage 12 · Live Coverage](lesson:live-coverage) | 75 |
| 14:00 | Break | 15 |
| 14:15 | [5.4 The Queen Stage](lesson:the-queen-stage) | 105 |
| 16:00 | [5.5 Podium](lesson:podium) | 30 |

## The week before

1. **Send students [Setup](page:setup)** and ask them to finish it the day before, on a good network. Its step 4 downloads Gradle, the Kotlin compiler and every library the week needs. Ask everyone to reply with the last line of `scripts/preflight.sh`.
2. **Run the setup yourself on the machine you'll present from**, then run `scripts/verify-all.sh`. All 15 projects must end on a ✅ line.
3. **VS Code users: tell them the Kotlin extension asks questions first.** Kotlin by JetBrains is an Alpha, about 1.1 GB, and asks a few questions (starting with a region) the first time it starts. The **Kotlin** item in the status bar stays crossed out until they're answered. Students should open a project once before Day 1.
4. **IntelliJ IDEA users: one trust click.** The first project they open asks whether to trust it. Ticking **Trust all projects in 'kotlin-grand-tour' folder** saves them 14 more clicks during the week.
5. **Plan for a bad network.** A student who finished setup has everything in `~/.gradle`. If the Wi-Fi dies, `--offline` on any Gradle command stops it trying the network. Behind a company proxy, see the [setup troubleshooting](page:setup#troubleshooting).
6. **Know the checkpoints.** Every stage's "Start from" box names its folder, and the test line says where it ends:

| Folder | What Peloton can do | Tests | Start of |
|---|---|---|---|
| `starter` | Print a banner, then stop at `TODO()` | ❌ 9 of 9 | Stage 1 |
| `checkpoints/01-prologue` | Format and add race times | ✅ 9 | Stage 2 |
| `checkpoints/02-flat-stage` | Read a stage's results file | ✅ 18 | Stage 3 |
| `checkpoints/03-intermediate-sprint` | Print a stage report | ✅ 26 | Stage 4 |
| `checkpoints/04-team-presentation` | Model the race in types | ✅ 32 | Stage 5 |
| `checkpoints/05-the-jerseys` | Rank all four classifications | ✅ 40 | Stage 6 |
| `checkpoints/06-route-book` | Describe the route in a Kotlin DSL | ✅ 46 | Stage 7 |
| `checkpoints/07-descent` | Validate jury files and report every problem | ✅ 52 | Stage 8 |
| `checkpoints/08-neutral-service` | Work with Java, both ways | ✅ 57 | Stage 9 |
| `checkpoints/09-time-checks` | Ask three feeds at once | ✅ 62 | Stage 10 |
| `checkpoints/10-live-race` | Stream a stage as a Flow | ✅ 68 | Stage 11 |
| `checkpoints/11-finish-line` | Answer HTTP requests with JSON | ✅ 76 | Stage 12 |
| `checkpoints/12-live-coverage` | Take corrections and stream live | ✅ 80 | (the end of Stage 12) |
| `queen-stage` | Stage 12, plus ten failing acceptance tests | ❌ 10 of 90 | The Queen Stage |
| `checkpoints/99-queen-stage` | Everything | ✅ 90 | (the answer) |

## Running the room

- **Let the compiler teach.** Most stages quote a real compiler error on purpose. When a student is stuck, ask them to read the error out loud before you say anything. Kotlin's errors usually name the fix.
- **Predict, then run.** Before a run with an interesting result (which test fails, what `report 6` prints, how long "at once" takes), ask for a show of hands. Wrong guesses are where the learning is.
- **The quick check comes right after the action.** Every step has one. Take a show of hands on it before you move on: it's the cheapest way to find who's lost.
- **Hints first; the answers fold away.** Every hint and answer is on the page behind a click. Encourage hints first, but don't police it.
- **Fast finishers climb.** Every stage ends with KOM climbs, each with a hint and an answer, and each adds one passing test. Nobody needs to finish them.
- **Behind? Jump to the next checkpoint.** A student who hasn't finished a stage starts the next one from its "Start from" folder. Ask them to read the solution diff at the end of the stage they skipped.
- **Use the Feed Zone for recaps.** Start each morning with two minutes on [the takeaways page](page:takeaways): ask three students for the one they'd keep from yesterday.

## Stage notes: where students get stuck

**Stage 1 · Clip In.** Almost every problem is a JDK that isn't 25 in the IDE's terminal: "Gradle requires JVM 17 or later to run" means an old `java` on the PATH. Running the tests twice prints nothing the second time (Gradle skipped them); `--rerun` forces them. The Java-to-Kotlin converter is IntelliJ IDEA only: VS Code users read the converted code in Step 8.

**Stage 2 · Flat Stage.** The compiler errors in the lab (`String?` vs `String`, `.let` without `?`, `map` where `mapNotNull` belongs) are the ones students really hit; point at the step that quotes theirs. `stage 9` crashes with `FileNotFoundException`, which one KOM climb fixes.

**Stage 3 · Intermediate Sprint.** The lanterne rouge test is weak on purpose: `results.last()` passes it, and Step 8 shows `report 6` naming a rider outside the time limit. Let students find it; that's the takeaway. Nothing tests the "three finishers" rule for the team of the day either, since every team in the data has three.

**Stage 4 · Team Presentation.** Going from 03 to 04 replaces `CsvTest` and `StageReportTest` as well as adding `ModelTest`: students copy all three. In IntelliJ IDEA, {{key:show-intentions}} on a red `when` offers **Add remaining branches**.

**Stage 5 · The Jerseys.** None of the 40 tests checks the tie rule. `sortedBy { it.second }` passes them all but puts Brekke ahead of Quintanar. That's the exercise in 2.4.

**2.4 Testing Kotlin.** A misspelled `--tests` filter prints `✅ 0 tests passed` and then fails with "No tests found". Read the second line, not the first.

**Stage 6 · Route Book.** The stage adds `val Int.seconds: RaceTime`, and `kotlin.time` has its own `Int.seconds`. In a file that imports `kotlin.time.Duration.Companion.seconds` (Day 4's tests do), the import wins. The solution diff is noisier than the change, because two functions moved in `StageReport.kt`.

**Stage 7 · The Descent.** Students write the first four `CheckedTest` tests by hand, then replace the file with the solution's in Step 5; make sure they don't skip the hand-written part. `validate` with no file prints only the banner.

**Stage 8 · Neutral Service.** To see the `NullPointerException`, students delete five JSpecify annotation pieces from the Java file and then put them back. Anyone who gets lost can copy `TransponderLog.java` from the checkpoint. `@JvmExposeBoxed` needs `@OptIn`, and the error says so.

**Stage 9 · Time Checks.** After editing the build files, IntelliJ IDEA needs **Load Gradle Changes** (the small elephant over the editor). `feeds.map { async { … }.await() }` looks parallel but isn't; the tests catch it. The test "one broken feed cancels the others" also passes with `supervisorScope`: ask fast finishers why `coroutineScope` is still the right choice.

**Stage 10 · Live Race.** `distinctUntilChanged` drops nothing on the course data, because every 20 km gap differs from the last; the lab says so, and a KOM climb shows it working at 5 km. The final scoreboard shows `+0:07` while the chasers really finish 8 s down, because `StageWon` doesn't update the gap. It makes a good question for the room.

**Stage 11 · Finish Line.** A server still running from the last try holds the port: stop it with IntelliJ IDEA's red **Stop** button or <kbd>Ctrl</kbd>+<kbd>C</kbd>. Windows users type `curl.exe`, not `curl`.

**Stage 12 · Live Coverage.** `/live/9` answers `200 OK` with an empty stream, because an SSE route sends its headers before the handler runs; the Cat 1 climb fixes it. The POST route doesn't check that a jury file belongs to the stage in the URL. The new `private val json` in `Api.kt` looks unused; it's used once.

## Running the Queen Stage

The capstone has no step-by-step: ten acceptance tests fail, and each of the four parts has a mission brief, two hints and an answer.

1. **Brief for five minutes:** run `./gradlew -q test --tests QueenStageTest` on the projector, show `❌ 10 of 10 tests failed`, and point at the `Queen stage, part N` stubs.
2. **Keep a board.** One row per student, one column per part. A part counts when its tests pass. Everyone works on their own.
3. **At 45 minutes, read Part 1's first hint to the room** for anyone still on it: Part 2 builds on it.
4. **The finale:** at the end, post the stage 7 jury decision from the projector and watch Mats Halvorsen take the yellow jersey. Then walk through the solution diff for the part most people found hardest.

Stage 12's POST route works out `changed` from the race it read *before* the correction, which could go stale if two corrections arrive at once. The Queen Stage solution fixes it; Part 4 points it out.

## Podium and certificates

The [Podium](lesson:podium) is 30 minutes: the week in one table, five ideas to take back to work, and where to ride next. Close by asking each student for the one idea they'll use on Monday.

The [Finisher's Certificate](page:certificate) fills in from each student's progress in their browser. It reads "In training" until every lesson is marked complete, so leave five minutes for students to tick the last ones and print or save it.

## Changing the course

Every page is a Markdown file under `site/content/`; `site/CONTENT_GUIDE.md` has the conventions. Before you change a quoted output, rerun the command and paste what you get: students will run it too. After changing any project, run `scripts/verify-all.sh` and update its expected line if the test count changed.
