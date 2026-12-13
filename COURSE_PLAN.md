# Kotlin Grand Tour: course plan

A 5-day, hands-on Kotlin course for working Java developers. Theme: a cycling stage race. Students build one
app, **Peloton**, a race-results service, and it grows all week: a CLI on Day 1, a typed domain model on Day 2,
idiomatic and Java-friendly code on Day 3, coroutines and Flow on Day 4, and a Ktor web service on Day 5.

This answers the learner feedback from earlier bootcamps: "one afternoon or less for Kotlin", and a request for one
realistic service that builds up over the course instead of many shallow topics.

## Versions (checked 2026-12-13)

| Tool | Version |
|---|---|
| Kotlin | 2.5.0 (2 Dec 2026) |
| JDK | 25 LTS (Temurin 25.0.5.1) |
| Gradle | 9.9.4 (wrapper in every project folder) |
| kotlinx-coroutines | 1.11.0 |
| kotlinx-serialization-json | 1.11.0 (brought in by Ktor 3.6.2; 1.13.0 is the newest release) |
| Ktor | 3.6.2 |
| IntelliJ IDEA | 2026.x, free tier (Kotlin is fully supported in the free tier) |
| VS Code | "Kotlin by JetBrains" (`JetBrains.kotlin-server`, free, Alpha) |

## House style (applies to every lesson)

- Clarity first: plain words, one everyday analogy per idea, cut before adding.
- Every exercise is solo.
- One 3-option **quick check** (a one-question `quiz` block) right after the action that teaches it.
- **Key idea** callouts (`> [!KEY] punchy title`) at the moment of learning: one sentence a student could repeat.
- One **Feed Zone · Key Takeaways** block (4–6 bullets) just before the end-of-lesson quiz.
- Never invent output: every console line, error message and number comes from a real run.
- Labs end with "✅ Done when", then 2–3 **KOM climbs** (challenges), each with 2 hints and a verified answer.

## Days and lessons

| Day | Theme | Lessons |
|---|---|---|
| 1 | **Prologue** · Kotlin basics and null safety | 1.1 Why Kotlin (briefing) · 1.2 Stage 1 Clip In (lab) · 1.3 Null safety (briefing) · 1.4 Stage 2 Flat Stage (lab) · 1.5 Stage 3 Intermediate Sprint (lab) |
| 2 | **Rolling Hills** · modelling with types | 2.1 Classes and types (briefing) · 2.2 Stage 4 Team Presentation (lab) · 2.3 Stage 5 The Jerseys (lab) · 2.4 Testing Kotlin (team car how-to) |
| 3 | **The Mountains** · idiomatic Kotlin | 3.1 Extensions, scope functions, lambdas with receivers (briefing) · 3.2 Stage 6 Route Book DSL (lab) · 3.3 Stage 7 The Descent: errors (lab) · 3.4 Stage 8 Neutral Service: Java interop (lab) |
| 4 | **Time Trial** · coroutines and Flow | 4.1 Coroutines (briefing) · 4.2 Stage 9 Time Checks (lab) · 4.3 Flow (briefing) · 4.4 Stage 10 Live Race (lab) |
| 5 | **Final Stage** · Kotlin on the server | 5.1 Kotlin on the server (briefing) · 5.2 Stage 11 Finish Line: Ktor API (lab) · 5.3 Stage 12 Live Coverage (lab) · 5.4 The Queen Stage (capstone) · 5.5 Podium (wrap-up) |

## Project folders

| Folder | What it is |
|---|---|
| `starter/` | Start of Stage 1 |
| `checkpoints/NN-*` | Reference solution after each stage (the next stage starts here) |
| `queen-stage/` | Capstone start: Stage 12 plus failing acceptance tests |
| `checkpoints/99-queen-stage` | Capstone reference solution |
| `site/` | The course site (engine from the JVM Grand Prix, rethemed) |

## Race data (fictional)

The **Kotlin Island Grand Tour**: 7 stages, 12 teams of 6 riders (bibs 1–6, 11–16 … 111–116). All riders, teams
and places are invented. Classification rules are simplified and written down in `starter/data/README.md`.
