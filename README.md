# 🚴 Kotlin Grand Tour

**Five days from Java to idiomatic Kotlin.** A five-day, hands-on Kotlin course for Java developers, on Kotlin 2.5.0 and JDK 25 LTS. You spend it building one app, **Peloton**, the results service for a (fictional) seven-stage bike race, and it grows every day: a CLI on Day 1, a typed race model on Day 2, idiomatic and Java-friendly code on Day 3, coroutines and Flow on Day 4, and a Ktor web service with a live feed on Day 5.

**Course site: <https://varoonsahgal.github.io/kotlin-grand-tour/>**

<!-- generated:totals -->
**5 days · 22 lessons · 13 hands-on stages · about 30 hours of class time.** Every stage ends with a checklist and KOM climbs (challenges), and every lesson ends with its key takeaways and a quiz.
<!-- /generated:totals -->

| Day | Stage | You'll learn |
|---|---|---|
| 1 | 🟣 **Prologue:** Kotlin basics and null safety | Functions, `val`, `when`, string templates; parsing real CSV without a single `!!`; collections and lambdas that do the counting |
| 2 | 🟢 **Rolling Hills:** modelling with types | Data classes, value classes, enums and sealed interfaces that make wrong states impossible; the four jersey classifications; testing Kotlin |
| 3 | 🔴 **The Mountains:** idiomatic Kotlin | Extension functions and scope functions, a type-safe route-book DSL, errors as values, and Java and Kotlin calling each other |
| 4 | 🟠 **Time Trial:** coroutines and Flow | Suspend functions, structured concurrency, timeouts and cancellation, a live race feed with Flow and StateFlow, all tested in virtual time |
| 5 | 🟡 **Final Stage:** Kotlin on the server | A Ktor API with kotlinx.serialization, a live Server-Sent Events stream, atomic state for jury corrections, and the Queen Stage capstone |

Every stage works in **IntelliJ IDEA** (the free tier) and in **VS Code** with the free **Kotlin by JetBrains** extension. Every project folder is its own Gradle build with the Gradle Wrapper, so you don't install Kotlin or Gradle yourself.

## Quick start

You need JDK 25 and Git. The [setup guide](https://varoonsahgal.github.io/kotlin-grand-tour/setup/) has the details.

```console
$ git clone https://github.com/varoonsahgal/kotlin-grand-tour.git
$ cd kotlin-grand-tour
$ scripts/preflight.sh
$ scripts/verify-all.sh
```

`preflight.sh` checks your tools; `verify-all.sh` builds and tests every project (and downloads everything the week needs). Then open [Stage 1](https://varoonsahgal.github.io/kotlin-grand-tour/lessons/clip-in/).

## What's in the repository

<!-- generated:projects -->
| Folder | Used in | Tests |
|---|---|---|
| [`starter`](starter/) | Stage 1 | 9 |
| [`checkpoints/01-prologue`](checkpoints/01-prologue/) | Stage 1, Stage 2 | 9 |
| [`checkpoints/02-flat-stage`](checkpoints/02-flat-stage/) | Stage 2, Stage 3 | 18 |
| [`checkpoints/03-intermediate-sprint`](checkpoints/03-intermediate-sprint/) | Stage 3, Stage 4 | 26 |
| [`checkpoints/04-team-presentation`](checkpoints/04-team-presentation/) | Stage 4, Stage 5 | 32 |
| [`checkpoints/05-the-jerseys`](checkpoints/05-the-jerseys/) | Stage 5, Stage 6 | 40 |
| [`checkpoints/06-route-book`](checkpoints/06-route-book/) | Stage 6, Stage 7 | 46 |
| [`checkpoints/07-descent`](checkpoints/07-descent/) | Stage 7, Stage 8 | 52 |
| [`checkpoints/08-neutral-service`](checkpoints/08-neutral-service/) | Stage 8, Stage 9 | 57 |
| [`checkpoints/09-time-checks`](checkpoints/09-time-checks/) | Stage 9, Stage 10 | 62 |
| [`checkpoints/10-live-race`](checkpoints/10-live-race/) | Stage 10, Stage 11 | 68 |
| [`checkpoints/11-finish-line`](checkpoints/11-finish-line/) | Stage 11, Stage 12 | 76 |
| [`checkpoints/12-live-coverage`](checkpoints/12-live-coverage/) | Stage 12 | 80 |
| [`queen-stage`](queen-stage/) | The Queen Stage | 90 |
| [`checkpoints/99-queen-stage`](checkpoints/99-queen-stage/) | The Queen Stage | 90 |
<!-- /generated:projects -->

| Folder | Contents |
|---|---|
| [`scripts/`](scripts/) | `preflight.sh` (checks your machine) and `verify-all.sh` (builds and tests every project and checks each result) |
| [`site/`](site/) | The course site: Markdown lessons, slide decks and the static-site builder |

The race data in each project's `data/` folder is invented: every rider, team and town. [`starter/data/README.md`](starter/data/README.md) explains the files and the (simplified) race rules.

## For instructors

The [instructor guide](https://varoonsahgal.github.io/kotlin-grand-tour/instructor/) has the timetable, what to prepare, and where each stage tends to go wrong. There's one [slide deck per day](https://varoonsahgal.github.io/kotlin-grand-tour/slides/), with speaker notes.

## Working on the site

```console
$ cd site
$ npm ci
$ npm run dev        # build and serve at http://localhost:4000, rebuilding on change
$ npm run check      # fail on broken links, missing takeaways or KOM climbs
$ npm test           # unit tests for the builder and the content rules
```

Lessons live in `site/content/`, and [`site/CONTENT_GUIDE.md`](site/CONTENT_GUIDE.md) explains the conventions. The READMEs in each project folder, and the generated tables above, come from the lessons: after changing a lesson's front matter, run `cd site && node scripts/checkpoint-readmes.mjs`. Every push to `main` rebuilds and publishes the site with GitHub Actions.
