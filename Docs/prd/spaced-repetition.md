# Spaced Word Verification (Polyglot `0–5` Point Ladder) — Product Requirements

> Consolidates vocabulary into long-term memory via Polyglot Words' `0–5` point state machine and fixed `1d -> 2d -> 7d` delayed verification intervals.

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt`, `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt`, and `app/src/main/java/com/example/data/local/SrsDao.kt` implement the pure Polyglot Words retention engine (replacing FSRS v5 and manual `Again / Hard / Good / Easy` self-grading buttons). Words reach `4` points during initial study (`Docs/prd/vocab-drills.md`) and must pass three fixed delayed verification checks—after `1` day (`24h`), `2` days (`48h`), and `7` days (`168h`)—to earn their `5th` point (`LEARNED`). Any error or Word Card peek during delayed verification deducts `-2` points (`4 -> 2`) and returns the word to active batch learning.

## Goals / Non-goals

**Goals**

- Replace floating-point FSRS v5 (`stability`, `difficulty`, retrievability `R`, latency timers) and manual 4-button flashcard self-grading with the deterministic Polyglot Words `0–5` point state machine (`UNSEEN`, `LEARNING`, `VERIFYING_1D`, `VERIFYING_2D`, `VERIFYING_7D`, `LEARNED`).
- Enforce fixed multi-day verification intervals (`+24h`, `+48h`, `+168h` measured from the timestamp of the previous answer) before awarding point `5 / 5`.
- Penalize mistakes or Word Card peeks during verification by `-2` points (`4 -> 2`), demoting the word back to `LEARNING` so fragile recall is re-drilled in a `15`-word active batch.
- Surface due verification items on the `"Повторение"` tab (`CurriculumScreen` badge + `SpacedRepetitionScreen` contextual multiple-choice trainer) without ever locking lessons.

**Non-goals**

- Manual `Again / Hard / Good / Easy` self-rating buttons or response-latency timers.
- Scheduling full sentences inside `srs_reviews` (sentence retention is audited via rolling-100 lesson grades in `Docs/prd/curriculum-progression.md` and multi-lesson exams in `Docs/prd/exam-mode.md`).
- Multi-device cloud synchronization in Phase 1.

## User stories

- As a learner, I want words that reach `4` points today to reappear automatically after `1` day, `2` days, and `7` days so that my `5 / 5` ("Выучено") status guarantees multi-day retention.
- As a learner, if I forget a `4`-point word during its delayed check or open its Word Card hint, I want its score reduced to `2` points and returned to active rotation so I re-consolidate it before restarting the `1d -> 2d -> 7d` cycle.
- As a learner, I want a badge on the `"Повторение"` tab showing the exact count of unlocked-lesson words currently due for verification, while keeping all unlocked lessons accessible regardless of review backlog size.

## Functional requirements

- **FR-1 (Polyglot Word State Machine & Fixed Intervals):**
  - Each `SrsReviewEntity` tracks `id` (`vocabId`), `lessonId`, `points` (`0..5`), `exposures` (`>= 0`), `verificationStage` (`0..4`), `state`, `dueAt` (epoch ms; `Long.MAX_VALUE` when `LEARNED`), and `lastReviewedAt` (epoch ms):
    1. `UNSEEN`: `points = 0`, `exposures = 0`, `verificationStage = 0`.
    2. `LEARNING`: `points in 0..3`, `exposures >= 1`, `verificationStage = 0`, `dueAt <= now`. Correct answer increments `points + 1`; mistake/peek sets `points = max(0, points - 2)`.
    3. `VERIFYING_1D`: Entered when `points` transitions `3 -> 4`; sets `verificationStage = 1`, `dueAt = now + 86_400_000L` (`+24` hours).
    4. `VERIFYING_2D`: Entered when a due `VERIFYING_1D` item is answered correctly without peeking; `points` remains `4`, sets `verificationStage = 2`, `dueAt = now + 172_800_000L` (`+48` hours).
    5. `VERIFYING_7D`: Entered when a due `VERIFYING_2D` item is answered correctly without peeking; `points` remains `4`, sets `verificationStage = 3`, `dueAt = now + 604_800_000L` (`+168` hours).
    6. `LEARNED`: Entered when a due `VERIFYING_7D` item is answered correctly without peeking; increments `points = 5`, sets `verificationStage = 4`, `dueAt = Long.MAX_VALUE`, retiring the word from automatic review queues.
- **FR-2 (Verification Failure & Word Card Peek Rollback):**
  - When an item in `VERIFYING_1D`, `VERIFYING_2D`, or `VERIFYING_7D` receives an incorrect answer OR the learner opens its **Word Card** before answering:
    - Deduct `2` points: `points = 2` (`4 - 2`).
    - Reset `verificationStage = 0`, `state = LEARNING`, and `dueAt = now`.
    - Display the **Word Card** (`targetWordLatin`, `partOfSpeech`, `sourceTranslation`, `exampleSentence`, audio) and place the word into the active `15`-word session batch until two unassisted correct answers restore it to `points = 4` (`VERIFYING_1D`).
- **FR-3 (`"Повторение"` Queue Construction & Badge Count):**
  - `dueSrsCount` counts only items belonging to unlocked lessons (`lesson.isUnlocked == true`) where `state in {VERIFYING_1D, VERIFYING_2D, VERIFYING_7D}` and `dueAt <= now`.
  - Opening `SpacedRepetitionScreen` builds an active batch of up to `15` items ordered by:
    1. Overdue verification items (`state in {VERIFYING_1D, VERIFYING_2D, VERIFYING_7D} && dueAt <= now`) sorted by ascending `dueAt` (oldest due first).
    2. In-progress `LEARNING` items (`points in 1..3` from unlocked lessons) if fewer than `15` verification items are due and the learner opts to continue daily word practice.
  - Uses the same `2x2` contextual translation choice UI + Word Card peek + automatic audio playback as `VocabDrillScreen` (no manual self-grading buttons).
- **FR-4 (Empty Queue & Non-Blocking Guarantee):**
  - When `0` unlocked-lesson words have `dueAt <= now`, `SpacedRepetitionScreen` renders the Empty / Clean Queue state (`"Очередь чиста!"`) displaying the count of `LEARNED` (`5/5`) words, the count of words currently awaiting `1d / 2d / 7d` timers, the timestamp of the next upcoming verification, and a `"Вернуться к урокам"` button.
  - Overdue verification backlogs never lock or restrict access to unlocked lessons or Exam Mode.

## Non-functional requirements

- **Offline-first determinism:** All interval arithmetic (`+24h`, `+48h`, `+168h`), queue queries, and `0–5` point updates run locally in Room using injectable epoch-millisecond clocks for deterministic unit testing.
- **Ergonomics:** All quiz option cards and navigation buttons enforce `>= 48dp x 48dp` touch targets.

## Acceptance criteria

- **AC-1 (`1d -> 2d -> 7d -> LEARNED` Happy Path):** Given a word reaches `points = 4` at `t0`, when it is answered correctly at `t1 = t0 + 24h` (`VERIFYING_2D`, `dueAt = t1 + 48h`), answered correctly at `t2 = t1 + 48h` (`VERIFYING_7D`, `dueAt = t2 + 168h`), and answered correctly at `t3 = t2 + 168h`, then `points` becomes `5`, `state` becomes `LEARNED`, and `dueSrsCount` excludes it.
- **AC-2 (Rollback on Delayed Review Error):** Given a word is in `VERIFYING_7D` (`points = 4`, `verificationStage = 3`) and `now >= dueAt`, when the learner selects an incorrect option (or opens the Word Card), then `points` drops to `2`, `state` reverts to `LEARNING`, `verificationStage` resets to `0`, and the Word Card is displayed.
- **AC-3 (Locked Lesson Exclusion):** Given Lesson 3 is `isUnlocked = false`, when words seeded for Lesson 3 exist in the database, then `dueSrsCount` and `SpacedRepetitionScreen` exclude Lesson 3 words until Lesson 3 is unlocked.

Further specification and verification scenarios live in `Docs/psd/spaced-repetition.md` and `Docs/tests/spaced-repetition.md`.

## Out of scope

- Cloud synchronization of `srs_reviews` across multiple devices.

## Cross-references

- `Docs/psd/spaced-repetition.md` — the specification that implements these requirements.
- `Docs/tests/spaced-repetition.md` — the test cases that verify them.
- `Docs/prd/vocab-drills.md` — primary `0 -> 4` point acquisition in `15`-word batches.
- `Docs/prd/curriculum-progression.md` — `"Повторение"` tab badge and lesson vocabulary `%` calculation.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — point-ladder state machine and interval scheduling.
- `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` — delayed word verification UI.
- `app/src/main/java/com/example/data/local/SrsDao.kt` — due-word queries and point updates.
- `Docs/psd/spaced-repetition.md` — product specification.
- `Docs/tests/spaced-repetition.md` — test cases.
