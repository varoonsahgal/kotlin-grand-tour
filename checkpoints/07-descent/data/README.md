# Race data: the Kotlin Island Grand Tour 2026

Every rider, team and town here is invented. The rules are simplified versions of real stage-race rules.

| File | What's in it |
|---|---|
| `riders.csv` | The start list: 72 riders in 12 teams of 6. Bibs run 1–6, 11–16 … 111–116. Two riders have a blank nation. |
| `stages.csv` | The 7 stages: number, type (FLAT, HILLY, MOUNTAIN, TIME_TRIAL), start, finish, distance in km. (From Stage 6 on, the route lives in Kotlin instead.) |
| `results/stage-N.csv` | Each stage's results **in finishing order**: bib, time (h:mm:ss), bonus seconds, sprint points, mountain (KOM) points, status. |
| `inbox/` | Jury corrections (from Stage 7 on). |
| `transponder/` | A timing-chip log (from Stage 8 on). |

## Results

- **Status** is blank for a normal finish, `DNF` (did not finish: no time), `DNS` (did not start: no time) or `OTL`
  (outside the time limit: has a time, but is out of the race).
- Riders who finish in the same group get the **same time**. A gap of zero is shown as `s.t.` (same time).
- A rider who abandons doesn't appear in later stages.

## The classifications (the four jerseys)

| Jersey | Classification | Rule |
|---|---|---|
| 🟡 Yellow | General | Lowest total time, minus bonus seconds. Only riders who finished every stage. A tie goes to the lower sum of stage places. |
| 🟢 Green | Points | Finish points by stage type (a flat-stage win is worth 50) plus intermediate sprint points. Highest total wins. |
| 🔴 Polka dot | Mountains | Most mountain points. |
| ⚪ White | Best young rider | The general classification, for riders born in 2001 or later. |

The team classification adds up each team's three best times on every stage.
