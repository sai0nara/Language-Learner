# Spaced Repetition (1d → 2d → 7d Verification) — Product Specification

> Polyglot fixed-interval verification state machine (`VERIFYING_1D` -> `VERIFYING_2D` -> `VERIFYING_7D` -> `LEARNED`) in `SpacedRepetitionAlgorithm`, queried via `SrsDao` and rendered as contextual `2x2` + `VocabWordCard` verification in `SpacedRepetitionScreen`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/spaced-repetition.md` using the deterministic Polyglot Words verification state machine (`applyWordAnswer` and `buildVerificationQueue` in `SpacedRepetitionAlgorithm.kt`), surfaced via due unlocked-lesson verification items (`dueVerifyingItems`) in `SpacedRepetitionScreen`.

## Architecture

- **Verification State Machine:** `SpacedRepetitionAlgorithm` defines states `UNSEEN`, `LEARNING`, `VERIFYING_1D`, `VERIFYING_2D`, `VERIFYING_7D`, and `LEARNED`, paired with `markWordIntroduced`, `applyWordAnswer`, `selectActiveVocabBatch`, and `buildVerificationQueue`.
- **Persistence:** `SrsDao` exposes `getDueVerifyingItems(now)` and `getDueVerifyingCount(now)` filtered to unlocked lessons (`isUnlocked = 1`) and `VERIFYING_%` states with `dueAt <= now`.
- **Presentation:** `SpacedRepetitionScreen` collects `dueVerifyingItems` and `allVocab` from `LanguageLearnerViewModel` to assemble contextual `2x2` verification quizzes and `VocabWordCard` remediation on errors or peeks.

## Data flow

1. Words reaching `4` points in `VocabDrillScreen` enter `VERIFYING_1D` (`verificationStage = 1`, `dueAt = now + 24h`).
2. `LanguageLearnerViewModel` exposes `dueVerifyingItems` and `dueVerifyingCount` (`CurriculumRepository.getDueVerifyingItems`, `getDueVerifyingCount`).
3. On a due verification prompt, `SpacedRepetitionScreen` renders the word and 4 contextual translation options.
4. Correct answers invoke `viewModel.recordVerificationAttempt(item, isCorrect = true)` -> `CurriculumRepository.recordWordAttemptById`: advancing `VERIFYING_1D` -> `VERIFYING_2D` (`+48h`, stage 2), `VERIFYING_2D` -> `VERIFYING_7D` (`+168h`, stage 3), and `VERIFYING_7D` -> `LEARNED` (`points = 5`, stage 4, `dueAt = Long.MAX_VALUE`).
5. Incorrect answers or mid-prompt `"Карточка слова"` peeks record `isCorrect = false` / `wordCardOpened = true` (rolling back `-2` points: `4 -> 2`, `verificationStage = 0`, `state = LEARNING`, recomputing `LessonEntity.vocabLearnedPercent` via `refreshLessonVocabProgress`) and display `VocabWordCard`.

## Components

| Component | File | Responsibility |
|---|---|---|
| `SpacedRepetitionAlgorithm` | `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` | `applyWordAnswer` (`1d -> 2d -> 7d -> LEARNED` transitions and `-2` rollback `4 -> 2` to `LEARNING`) and `buildVerificationQueue`. |
| `SpacedRepetitionScreen` | `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` | Due verification `2x2` quiz UI, `VocabWordCard` error reveal, and empty queue state. |
| `SrsDao` | `app/src/main/java/com/example/data/local/SrsDao.kt` | `getDueVerifyingItems`, `getDueVerifyingCount`, and SRS row upserts. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Orchestrates `recordWordAttemptById` verification updates and `refreshLessonVocabProgress`. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Learner misses a `VERIFYING_*` word or peeks Word Card | Applies `-2` rollback (`4 -> 2`), resets `verificationStage = 0` and `state = LEARNING` so it returns to `VocabDrillScreen`, and recalculates `vocabLearnedPercent`. |
| Due verification queue becomes empty | Displays `"Очередь чиста!"` completion card with a back button. |
| Locked lesson contains SRS items | `SrsDao.getDueVerifyingItems` joins `lessons` and excludes `!isUnlocked` lessons. |

## Dependencies

- Room (`SrsDao`) and Kotlin Coroutines `StateFlow`.

## Cross-references

- `Docs/prd/spaced-repetition.md` — the requirements this specification implements.
- `Docs/tests/spaced-repetition.md` — the test cases that verify this design.
- `Docs/psd/vocab-drills.md` — entry point graduating words at `4` points into `VERIFYING_1D`.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — `applyWordAnswer` and `buildVerificationQueue` transitions.
- `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` — verification `2x2` + `VocabWordCard` UI.
- `app/src/main/java/com/example/data/local/SrsDao.kt` — due verification Room queries.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — `recordWordAttemptById` and `refreshLessonVocabProgress`.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `dueVerifyingItems` and `recordVerificationAttempt`.
- `Docs/prd/spaced-repetition.md` — requirements this specification implements.
- `Docs/tests/spaced-repetition.md` — test cases.
