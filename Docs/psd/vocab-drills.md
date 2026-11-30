# Polyglot Words (0–5 Point Vocab Trainer) — Product Specification

> Two-tab `VocabDrillScreen` (`Тренировка` and `Словарь`) backed by `SpacedRepetitionAlgorithm.applyWordAnswer` (`0..5` points with `+1 / -2`), `15`-word active batch selection (`selectActiveVocabBatch`), and strict isolation from rolling-100 `lesson_answers`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/vocab-drills.md` using a `0–5` point mastery ladder per vocabulary word (`SrsReviewEntity`), separating contextual recognition drills (`Тренировка`) from dictionary inspection (`Словарь`) inside `VocabDrillScreen`. Vocabulary drill answers never mutate `lesson_answers` or lesson sentence progression.

## Architecture

- **Point State Machine:** `SpacedRepetitionAlgorithm.applyWordAnswer` increments `points` by `+1` on an unassisted correct answer (up to `4 -> VERIFYING_1D` `+24h`, then `+48h -> VERIFYING_2D`, `+168h -> VERIFYING_7D`, and `5 -> LEARNED`) and penalizes `-2` (clamped `0..4`, resetting `verificationStage = 0` and `state = LEARNING`) on a mistake or `"Карточка слова"` peek (`wordCardOpened = true`).
- **Batching:** `SpacedRepetitionAlgorithm.selectActiveVocabBatch` caps the active drill pool per lesson at `ACTIVE_BATCH_LIMIT` (`15` words), ordering overdue `VERIFYING_*` -> `LEARNING` -> `UNSEEN`.
- **Presentation:** `VocabDrillScreen` hosts two tabs: `Тренировка` (`2x2` recognition cards plus read-only `VocabWordCard` introduction when `exposures == 0`, mid-prompt `"Карточка слова"` peek, and error correction) and `Словарь` (searchable/inspectable lesson lexicon with point bars).

## Data flow

1. Opening `VocabDrillScreen` loads `activeVocab` and `activeLessonSrs` (`SrsDao.observeSrsItemsByLesson`) and selects up to `15` words via `selectActiveVocabBatch`.
2. In `Тренировка`, unseen (`exposures == 0`) words present a read-only `VocabWordCard` introduction calling `LanguageLearnerViewModel.markWordIntroduced` -> `CurriculumRepository.markWordIntroduced` before entering the `2x2` choice quiz; mid-prompt peeks or wrong choices reveal `VocabWordCard` feedback and re-queue for extra session practice.
3. Answering calls `LanguageLearnerViewModel.recordWordAttempt`, delegating to `CurriculumRepository.recordWordAttempt`: applies `SpacedRepetitionAlgorithm.applyWordAnswer` and recomputes `LessonEntity.vocabLearnedPercent` via `CurriculumRepository.refreshLessonVocabProgress`.
4. Rolling-100 `lesson_answers` and `LessonEntity.masteryScore` are left untouched.

## Components

| Component | File | Responsibility |
|---|---|---|
| `VocabDrillScreen` | `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` | Renders `Тренировка` (`2x2` + `VocabWordCard`) and `Словарь` dictionary list. |
| `SpacedRepetitionAlgorithm` | `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` | `applyWordAnswer`, `markWordIntroduced`, and `selectActiveVocabBatch` `0–5` state machine. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Isolated `markWordIntroduced`, `recordWordAttempt`, and `refreshLessonVocabProgress` (`vocabLearnedPercent`). |
| `SrsDao` / `VocabDao` | `app/src/main/java/com/example/data/local/SrsDao.kt` | Queries active lesson SRS items and vocabulary rows. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Repeated wrong answers or Word Card peeks (`-2`) | `points` floors cleanly at `0` without underflow; `VocabWordCard` shows translation before continuing. |
| Word reaches `4` points (`UNSEEN`/`LEARNING`) | Transitions to `VERIFYING_1D` (`dueAt = now + 24h`) for delayed verification in `SpacedRepetitionScreen`. |
| Lesson has fewer than `4` total words | Choice generator deduplicates distractors cleanly without duplicate buttons. |

## Dependencies

- Room (`SrsDao`, `VocabDao`, `LessonDao`) and Moshi for distractor parsing.

## Cross-references

- `Docs/prd/vocab-drills.md` — the requirements this specification implements.
- `Docs/tests/vocab-drills.md` — the test cases that verify this design.
- `Docs/psd/spaced-repetition.md` — `1d -> 2d -> 7d -> LEARNED` verification pipeline entered at `4` points.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` — `Тренировка` and `Словарь` tabs and `VocabWordCard`.
- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — `applyWordAnswer`, `markWordIntroduced`, and `selectActiveVocabBatch`.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — `recordWordAttempt` and `refreshLessonVocabProgress`.
- `app/src/main/java/com/example/data/local/SrsDao.kt` — SRS batch and verification queries.
- `app/src/main/java/com/example/data/local/VocabDao.kt` — vocabulary DAO queries.
- `Docs/prd/vocab-drills.md` — requirements this specification implements.
- `Docs/tests/vocab-drills.md` — test cases.
