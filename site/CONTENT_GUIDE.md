# Content Guide: Writing Lessons for the Kotlin Grand Tour

Every page of the course site is a Markdown file in `site/content/`. This guide lists the conventions the site
understands and the voice the course is written in. **Clarity beats coverage**: when in doubt, cut.

## Where things live

| What | Where |
|---|---|
| Lessons | `site/content/lessons/day<N>/<NN>-<slug>.md` (the slug is the filename without the number prefix) |
| Other pages (setup, cheat sheet, takeaways, slides, instructor guide, finisher's certificate) | `site/content/pages/<slug>.md`. A page can drop in a generated block with an HTML comment on its own line: `<!-- takeaway-counter -->`, `<!-- certificate -->`, `<!-- rank-ladder -->` or `<!-- slide-decks -->` |
| Slide decks, one per day | `site/content/slides/day-<N>.md` (see [Slides](#slides)) |
| Screenshots | `site/assets/img/screenshots/` |
| Diagrams (hand-made SVG) | `site/assets/img/diagrams/` |
| Day titles, colours, repo URL, rider ranks | `site/course.config.mjs` |
| IntelliJ shortcut table | `site/shortcuts.mjs` |
| The app students build | `starter/`, `checkpoints/NN-*/`, `queen-stage/`, `checkpoints/99-queen-stage/` (each is a standalone Gradle build) |

## Front matter

```yaml
---
title: "Stage 2 · Flat Stage: Parse the Results"   # full title (page heading)
short: Flat Stage                          # short name for the sidebar and menu
number: "1.4"                              # day.position: controls the order
day: 1                                     # 1 Prologue · 2 Rolling Hills · 3 The Mountains · 4 Time Trial · 5 Final Stage
kind: lab                                  # handout (Road book) | lab (Stage) | howto (Team car)
minutes: 75                                # rough time budget
summary: One sentence shown on cards and in link previews.
objectives:                                # shown in the "On today's route" box: 3 to 5, each a verb phrase
  - Read a CSV line into a data class without a single !!
  - Turn blank fields into null and back into text with ?: and ?.let
start: checkpoints/01-prologue             # LABS ONLY: folder students start from
solution: checkpoints/02-flat-stage        # LABS ONLY: reference solution (a diff is generated automatically)
---
```

The page heading, the objectives box, the lab setup box (start and solution folders, test count), the solution diff
and prev/next navigation are generated. **Don't repeat them in the body.**

## The shape of a lesson

**Briefing (handout, 1,200–1,800 words).** A hook paragraph, then 3–5 `##` sections, each teaching one idea with one
everyday analogy, one short code example from Peloton, and one quick check. End with takeaways, then the stage quiz.

**Lab (Stage, 1,800–2,800 words).** A hook paragraph that says what Peloton can do by the end, then numbered steps
(`## Step 1: …`). Each step is small and ends in something the student runs and sees. One quick check per step or
two, placed right after the action. Then `## ✅ Done when`, then `## ⛰️ KOM climbs`, then takeaways, then the quiz.

## Body conventions

### Callouts (GitHub alert syntax)

```markdown
> [!NOTE]
> Directeur's note: background or context.

> [!TIP]
> Domestique tip: a helpful shortcut.

> [!IMPORTANT]
> Race rule: something students must do or must not skip.

> [!WARNING]
> Crosswinds: a common mistake and how to avoid it.

> [!CAUTION]
> Neutral zone: stop here and wait for the instructor.
```

Don't write the label yourself. The site adds it. **At most one of these per step**: prefer replacing a box to adding one.

### Key ideas

A **Key idea** is the one sentence a student should remember from a step, placed right where the idea lands. The
title is the punchline; the body (1–3 sentences) says why. Two to four per lesson.

```markdown
> [!KEY] `val` is a promise, not a freeze
> A `val` can't point at a different object, but the object itself can still change. Immutability comes from the type.
```

### Quick checks (one question, right after the action)

A `quiz` block with **one** question renders as a compact **Quick check**. Put one right after the step that teaches
the idea (not after the hints). Ask *why* or *what would happen if*, not "what did you just do". Three options; vary
the position of the right one; the explanation (1–2 sentences) names the right option in words, not "the second one".

````markdown
```quiz
? `parseRider` returns `Rider?`. Why does the header line come back as `null` instead of throwing?
- Kotlin's `split` skips header lines
+ `"bib".toIntOrNull()` is `null`, and `?: return null` stops there
- The CSV reader removes the first line
> `toIntOrNull` turns "not a number" into `null`, and the Elvis operator turns that `null` into an early return.
```
````

### Stage quiz (end of lesson)

The same `quiz` block with **3 to 5** questions renders as the **Stage quiz**. It goes last, after the takeaways.
`?` starts a question, `+` marks the one correct option, `-` a wrong one, `>` the explanation. Wrong answers must be
plausible misconceptions, never jokes. The build fails if a question has no correct answer or more than one.

### Feed Zone · Key Takeaways

Every lesson has exactly one takeaways block, just before the stage quiz:

```markdown
> [!TAKEAWAYS]
> - **Kotlin makes "might be missing" part of the type**: `String?` can be null, `String` can't, and the compiler checks every use.
```

- 4 to 6 bullets, each a complete sentence a student could repeat to a colleague a month later.
- Lead with the idea in **bold**, then a short clause of why or how.
- No new information: every bullet is taught above it.
- The build copies every block onto the [Takeaways page](page:takeaways), so each bullet must make sense out of
  context: say "`parseRider`" or "a sealed interface", not "this function".

### Hints, answers and KOM climbs

```markdown
> [!HINT] Why is `time` still nullable here?
> Folds away, labelled "Team car". The title is the question a stuck student would ask; the body nudges.

> [!ANSWER]
> Folds away too, labelled "Photo finish · solution".

> [!CHALLENGE] Cat 2 · Lose the `!!`
> A numbered "KOM climb" card with a "Summit reached" switch. Start the title with its category:
> Cat 3 (a short stretch), Cat 2, Cat 1 or HC (hors catégorie: hard).
>
> > [!HINT] Read the error first
> > Nest hints and the answer inside the challenge with a second `>`.
>
> > [!ANSWER]
> > ```kotlin
> > ...
> > ```
```

- Every lab ends with `## ⛰️ KOM climbs` (after "✅ Done when") with **two or three** challenges, ordered by category.
  Each says exactly what "done" looks like (a test that passes, an output), has **two hints** (a nudge, then nearly
  the answer) and one `[!ANSWER]`.
- **Every answer is real**: apply it to a scratch copy of the lab's solution checkpoint (never the checkpoint itself),
  run `./gradlew -q test` (and the app, if it prints something), and quote only real output.

### Code blocks

Always give a language, and a filename tab with `title="..."` for files:

````markdown
```kotlin title="Csv.kt"
fun parseRider(line: String): Rider? { ... }
```
````

Languages: `kotlin`, `java`, `kts` (Gradle build scripts), `toml` (the version catalog), `console`, `text`, `json`,
`http`, `csv`, `diff`. A `diff` block is highlighted as Kotlin unless you add `lang="java"` and so on.

Show commands and their output in one `console` block. Lines starting with `$ ` are commands; every other line is
output. The Copy button copies only the commands. Run the app with `./gradlew -q run --args="stage 4"` and the tests
with `./gradlew -q test` (the build prints one summary line such as `✅ 18 tests passed`). Windows users type
`gradlew.bat` instead of `./gradlew`; say that once, on the setup page, not in every lab.

### Both IDEs

Students choose **IntelliJ IDEA** (free tier) or **VS Code** with the free **Kotlin by JetBrains** extension. Steps
that are the same in both (editing code, running `./gradlew` in the built-in terminal) are written once. Where the
IDEs differ, write two short labelled lines:

```markdown
- **IntelliJ IDEA:** click the green ▶ in the gutter next to `class RaceTimeTest`.
- **VS Code:** run the task **Peloton: test** ({{key:find-action}} isn't needed: use *Terminal › Run Task…*).
```

IntelliJ shortcuts: `{{key:run}}`, `{{key:show-intentions}}` and the other names in `site/shortcuts.mjs`.
IntelliJ menu paths: `{{menu:Code > Convert Java File to Kotlin File}}`.

### Links

- Another lesson: `[Null safety](lesson:null-safety)`; a page: `[setup](page:setup)`; anchors work: `(lesson:null-safety#the-elvis-operator)`.
- Code in this repository: `[Csv.kt](repo:checkpoints/02-flat-stage/src/main/kotlin/dev/peloton/Csv.kt)`. Folders end in `/`.
- `npm run check` (in `site/`) fails on any link to a lesson, page, repo path or anchor that doesn't exist.

### Images

A paragraph that is only an image becomes a captioned figure. Start paths with `/assets/...` and reference only
images that exist. Where a screenshot would help but doesn't exist yet, leave an HTML comment on its own line:
`<!-- screenshot: intellij-test-gutter · the green run icon next to the test class -->`.

### Done when

Every lab has a checklist (it remembers its state in the browser):

```markdown
## ✅ Done when
- [ ] `./gradlew -q test` prints `✅ 18 tests passed`
- [ ] `./gradlew -q run --args="stage 4"` shows `—` for Tom Ashdown's nation
```

## Voice and style

- **Audience:** working Java developers (records, lambdas, streams, JUnit) who are new to Kotlin. Compare with Java
  when it helps ("like a Java record, but…"), never to sneer at Java.
- **Plain words, one analogy per idea.** Reach for an everyday analogy (a feed zone, a team car, a race radio, a
  parcel with a "might be empty" label) instead of another paragraph of definition.
- **Lead with the point.** Each section's first sentence states its conclusion. One idea per paragraph, at most 4
  sentences.
- **Define a term once, then use exactly that term** (nullable, platform type, suspend function: pick and stick).
- **Use the course's own code** (Peloton) for every example, with the real riders and stages.
- **Never invent output.** Quote only console output, compiler errors, test failures, JSON and timings you got from
  a real run on JDK 25. Timings vary: give the range from several runs.
- **Be precise about versions**: Kotlin 2.5.0, JDK 25, Gradle 9.9.4, kotlinx-coroutines 1.11.0, Ktor 3.6.2. When a
  release changed something, name it in one sentence.
- **Theme with a wink, not a wall.** One or two cycling touches per lesson. A pun never replaces a precise term.
- Every exercise is solo: never "pair up" or "with your neighbour".

## Slides

Each day has one deck: `site/content/slides/day-<N>.md`, served at `/slides/day-<N>/`. Decks use the same Markdown
as lessons.

```markdown
---
day: 1
title: "Prologue: Kotlin Basics and Null Safety"
summary: One sentence for the page's description.
---

<!-- .cover -->
# Kotlin <em>Grand Tour</em>

---

## A normal slide

- One idea per slide, three to five bullets

???
Speaker notes: what to say, what to demo, the question to ask the room.
```

- A line that is exactly `---` starts the next slide. `<!-- .layout -->` on a slide's first line picks its layout.
- `|||` on its own line starts the next column. `???` on its own line starts the speaker notes.

| Layout | Use it for |
|---|---|
| (none) | a heading and a few bullets, a short code block, a table or a callout |
| `.cover` | the first slide: `# Title` with an `<em>` word |
| `.section` | the start of each lesson: `1.4 · Stage` (or `· Road book`), then `## Lesson title`, then one sentence |
| `.big` | one statement in large type; `*emphasis*` is coloured in the day's colour |
| `.center` | anything centred |
| `.chalk` | the whiteboard: today's route, an analogy, "remember this" |
| `.split`, `.thirds` | two or three columns (`|||`) |
| `.code` | a slide that is mostly one code block |
| `.image` | one diagram or screenshot |
| `.steps` | bullets appear one press at a time |
| `.quiz` | `## Question?`, options with exactly one ending in ` {correct}`, then an optional explanation |
| `.lab` | a lab briefing: `## Stage N · Title`, the start → solution folders, what students do, **Done when** with the test count |
| `.takeaways` | the day's key takeaways |
| `.break` | `## 🍌 Feed zone · 15 minutes`: a break with a countdown |
| `.end` | the last slide |

**House rules for decks:** every slide fits on its 1280 × 720 sheet (a heading plus about 6 short bullets, or a code
block of about 14 lines of up to 75 characters); follow the day's lessons in order with a `.section` slide per lesson
and a `.lab` slide per lab; quote only code, output and numbers from the lessons; speaker notes on most slides.
