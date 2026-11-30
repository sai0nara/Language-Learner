# Vocabulary Matching Drills — Test Cases

> Verifies `0–5` point transitions (`+1` / `-2` clamped `0..4`, `5` at `LEARNED`), `15`-word active `LEARNING` batching (`selectActiveVocabBatch`), `Тренировка` (`2x2` + `VocabWordCard`) and `Словарь` tab in `VocabDrillScreen`, graduation to `VERIFYING_1D`, and isolation from rolling-100 `lesson_answers`.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` | `applyWordAnswer` `+1` / `-2` deltas, clamping, `markWordIntroduced`, `selectActiveVocabBatch`, and graduation to `VERIFYING_1D` (`4` pts, `+24h`). |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `VocabDao` persistence, `recordWordAttempt`, `refreshLessonVocabProgress` (`vocabLearnedPercent`), and zero mutation of `lesson_answers`. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/VocabDrillTest.kt` | `Тренировка` / `Словарь` tab switching, `VocabWordCard` preview for `exposures == 0`, `"Карточка слова"` `-2` peek penalty, `2x2` drill choices, error card reveal, and progress indicators. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Point ladder `+1` and graduation at `4` pts | Unseen vocab card at `points = 0` | Record 4 consecutive unassisted correct drill answers | Increments `0 -> 4` and transitions state from `LEARNING` to `VERIFYING_1D` (`dueAt = now + 24h`). |
| T-2 | Error or Word Card peek `-2` penalty floors at `0` | Vocab card at `points = 0` or `points = 3` | Submit wrong choice or tap `"Карточка слова"` | Displays `VocabWordCard` remediation, penalizes `-2` (clamped at `0`), and keeps `state = LEARNING`. |
| T-3 | Strict isolation from sentence progression | Lesson 1 unlocked (`masteryScore = 0.0f`), Lesson 2 locked | Complete vocab drill answers | `vocabLearnedPercent` increments, while `lesson_answers` remains empty and Lesson 2 stays locked. |
| T-4 | `Тренировка` vs `Словарь` tabs | `VocabDrillScreen` rendered | Switch to `Словарь` tab and back to `Тренировка` | Lists lesson dictionary entries with 0–5 progress indicators without applying `-2` penalties. |

## Manual checks

- Automatic target-word pronunciation on card display and visual contrast of 0–5 progress indicators.

## Cross-references

- `Docs/prd/vocab-drills.md` — the requirements under test.
- `Docs/psd/vocab-drills.md` — the design the cases verify.
- `Docs/tests/spaced-repetition.md` — `1d -> 2d -> 7d -> LEARNED` verification tests after reaching `VERIFYING_1D` (`4` pts).
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` — `applyWordAnswer` and batch selection unit checks.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `VocabDao`, `recordWordAttempt`, and `vocabLearnedPercent` tests.
- `app/src/test/java/com/example/qa/VocabDrillTest.kt` — Robolectric Compose QA suite for `VocabDrillScreen`.
- `Docs/prd/vocab-drills.md` — requirements under test.
- `Docs/psd/vocab-drills.md` — design the cases verify.
