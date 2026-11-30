# Polyglot Words (0–5 Point Vocab Trainer) — Product Specification

> Two-tab `VocabDrillScreen` (`Тренировка` and `Словарь`) backed by `SpacedRepetitionAlgorithm.processVocabAnswer` (`0..5` points), `15`-word active `LEARNING` batching in `SrsDao`, and strict isolation from rolling-100 `lesson_answers`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/vocab-drills.md` using a `0–5` point mastery ladder per vocabulary word (`SrsReviewEntity`), separating contextual recognition drills (`Тренировка`) from dictionary inspection (`Словарь`) inside `VocabDrillScreen`. Vocabulary drill answers never mutate `lesson_answers` or lesson sentence progression.

## Architecture

- **Point State Machine:** `SpacedRepetitionAlgorithm.processVocabAnswer` increments `points` by `+1` on a correct answer (up to `5`) and penalizes `-1` on a mistake (floored at `0`).
- **Batching:** `SrsDao` limits the active `LEARNING` pool per lesson up to `15` words (`getVocabStudyBatch`) and promotes `UNSEEN` words when open slots exist (`CurriculumRepository.ensureVocabBatchPopulated`).
- **Presentation:** `VocabDrillScreen` hosts two tabs: `Тренировка` (`2x2` recognition cards plus read-only `VocabWordCard` preview on new words and error correction) and `Словарь` (searchable/inspectable lesson lexicon with point bars).

## Data flow

1. Opening `VocabDrillScreen` ensures active lesson words are enrolled in `srs_reviews` (`UNSEEN` with `0` points) and tops up the active `LEARNING` batch via `CurriculumRepository.ensureVocabBatchPopulated`.
2. In `Тренировка`, unseen (`exposures == 0`) words present a read-only `VocabWordCard` introduction (`"Запомнить"`) before entering the `2x2` choice quiz; missed quiz items reveal `VocabWordCard` feedback (`"Понятно"` / `"Дальше"`) and re-queue for extra session practice.
3. Answering calls `LanguageLearnerViewModel.submitVocabDrillAnswer`, delegating to `CurriculumRepository.recordVocabDrillResult`: computes updated `points` via `SpacedRepetitionAlgorithm.processVocabAnswer`, graduates words reaching `5` points to `VERIFYING_1D` (`dueAt = now + 1 day`), and recomputes `LessonEntity.vocabLearnedPercent` (`recalculateVocabLearnedPercent`).
4. Rolling-100 `lesson_answers` and `LessonEntity.masteryScore` are left untouched.

## Components

| Component | File | Responsibility |
|---|---|---|
| `VocabDrillScreen` | `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` | Renders `Тренировка` (`2x2` + `VocabWordCard`) and `Словарь` dictionary list. |
| `SpacedRepetitionAlgorithm` | `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` | `processVocabAnswer` `0–5` point delta and graduation to `VERIFYING_1D`. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Batch filling (`15` words), isolated vocab mastery updates, and `vocabLearnedPercent` computation. |
| `SrsDao` / `VocabDao` | `app/src/main/java/com/example/data/local/SrsDao.kt` | Queries active lesson learning batches and vocabulary rows. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Repeated wrong answers on a word | `points` floors cleanly at `0` without underflow; `VocabWordCard` shows translation before continuing. |
| Word graduates (`points == 5`) mid-session | Enters `VERIFYING_1D` (`dueAt = now + 1d`) and opens a batch slot for the next `UNSEEN` word. |
| Lesson has fewer than `4` total words | Choice generator deduplicates distractors cleanly without duplicate buttons. |

## Dependencies

- Room (`SrsDao`, `VocabDao`, `LessonDao`) and Moshi for distractor parsing.

## Cross-references

- `Docs/prd/vocab-drills.md` — the requirements this specification implements.
- `Docs/tests/vocab-drills.md` — the test cases that verify this design.
- `Docs/psd/spaced-repetition.md` — `1d -> 2d -> 7d -> LEARNED` verification pipeline triggered at `5` points.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` — `Тренировка` and `Словарь` tabs and `VocabWordCard`.
- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — `processVocabAnswer` `0–5` point state machine.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — batch filling and `recalculateVocabLearnedPercent`.
- `app/src/main/java/com/example/data/local/SrsDao.kt` — SRS batch and verification queries.
- `app/src/main/java/com/example/data/local/VocabDao.kt` — vocabulary DAO queries.
- `Docs/prd/vocab-drills.md` — requirements this specification implements.
- `Docs/tests/vocab-drills.md` — test cases.
