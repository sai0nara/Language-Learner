# Spaced Repetition (1d → 2d → 7d Verification) — Product Specification

> Polyglot fixed-interval interval verification state machine (`VERIFYING_1D` → `VERIFYING_2D` → `VERIFYING_7D` → `LEARNED`) in `SpacedRepetitionAlgorithm`, queried via `SrsDao` and rendered as contextual `2x2` + `VocabWordCard` verification in `SpacedRepetitionScreen`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/spaced-repetition.md` by replacing free-form SM-2/FSRS flashcard grading with the deterministic Polyglot Words verification pipeline (`processVerificationAnswer` in `SpacedRepetitionAlgorithm.kt`), surfaced via due verification items (`dueVerifyingItems`) in `SpacedRepetitionScreen`.

## Architecture

- **Verification State Machine:** `SpacedRepetitionAlgorithm` defines states `UNSEEN`, `LEARNING`, `VERIFYING_1D`, `VERIFYING_2D`, `VERIFYING_7D`, and `LEARNED`, paired with pure transitions `processVocabAnswer` and `processVerificationAnswer` (while retaining `calculateNextReview` compatibility for legacy unit checks).
- **Persistence:** `SrsDao` exposes `getDueVerifyingItems(now)` and `getDueVerifyingCount(now)` filtered to `VERIFYING_%` states with `dueAt <= now`.
- **Presentation:** `SpacedRepetitionScreen` collects `dueVerifyingItems` and `allVocab` from `LanguageLearnerViewModel` to assemble contextual `2x2` verification quizzes and `VocabWordCard` remediation on errors.

## Data flow

1. Words reaching `5` points in `VocabDrillScreen` enter `VERIFYING_1D` with `dueAt = now + 1 day`.
2. `LanguageLearnerViewModel` exposes `dueVerifyingItems` and `dueVerifyingCount` (`CurriculumRepository.getDueVerifyingItems`, `getDueVerifyingCount`).
3. On a due verification prompt, `SpacedRepetitionScreen` renders the word and 4 contextual translation options.
4. Correct answers invoke `viewModel.submitVerificationAnswer(item, isCorrect = true)`: advancing `VERIFYING_1D` -> `VERIFYING_2D` (`+2d`), `VERIFYING_2D` -> `VERIFYING_7D` (`+7d`), and `VERIFYING_7D` -> `LEARNED`.
5. Incorrect answers record `isCorrect = false` (demoting `points` back to `4` and `state` back to `LEARNING`, incrementing `LessonEntity.vocabLearnedPercent` accuracy accurately) and display the interactive `VocabWordCard` before continuing.

## Components

| Component | File | Responsibility |
|---|---|---|
| `SpacedRepetitionAlgorithm` | `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` | `VERIFYING_1D -> 2D -> 7D -> LEARNED` transitions and demotion back to `LEARNING` (`points = 4`). |
| `SpacedRepetitionScreen` | `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` | Due verification `2x2` quiz UI, `VocabWordCard` error reveal, and empty queue state. |
| `SrsDao` | `app/src/main/java/com/example/data/local/SrsDao.kt` | `getDueVerifyingItems`, `getDueVerifyingCount`, and SRS row upserts. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Orchestrates verification updates and recomputes `vocabLearnedPercent`. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Learner misses a `VERIFYING_7D` or `VERIFYING_2D` word | Demotes directly to `LEARNING` at `4` points so it returns to `VocabDrillScreen` without resetting all progress to zero; recalculates `vocabLearnedPercent`. |
| Due verification queue becomes empty | Displays `"Очередь чиста!"` completion card with a return button. |
| Concurrent updates from drill and verification flows | Room DAO queries and `CurriculumRepository` recalculate `vocabLearnedPercent` from canonical `srs_reviews` rows. |

## Dependencies

- Room (`SrsDao`) and Kotlin Coroutines `StateFlow`.

## Cross-references

- `Docs/prd/spaced-repetition.md` — the requirements this specification implements.
- `Docs/tests/spaced-repetition.md` — the test cases that verify this design.
- `Docs/psd/vocab-drills.md` — entry point graduating words at `5` points into `VERIFYING_1D`.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — `1d -> 2d -> 7d -> LEARNED` verification transitions.
- `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` — verification `2x2` + `VocabWordCard` UI.
- `app/src/main/java/com/example/data/local/SrsDao.kt` — due verification Room queries.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — `recordVerificationResult` and `recalculateVocabLearnedPercent`.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `dueVerifyingItems` and `submitVerificationAnswer`.
- `Docs/prd/spaced-repetition.md` — requirements this specification implements.
- `Docs/tests/spaced-repetition.md` — test cases.
