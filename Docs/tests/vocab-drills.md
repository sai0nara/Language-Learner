# Polyglot Words (0–5 Point Vocab Trainer) — Test Cases

> Verifies `0–5` point transitions (`+1` / `-1` clamped `0..5`), `15`-word active `LEARNING` batching, `Тренировка` (`2x2` + `VocabWordCard`) and `Словарь` tab in `VocabDrillScreen`, graduation to `VERIFYING_1D`, and isolation from rolling-100 `lesson_answers`.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` | `processVocabAnswer` `0..5` deltas, clamping, `exposures`, and graduation to `VERIFYING_1D` (`+1d`). |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `VocabDao` persistence, 15-word batch population, `recordVocabDrillResult`, `vocabLearnedPercent`, and zero mutation of `lesson_answers`. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/VocabDrillTest.kt` | `Тренировка` / `Словарь` tab switching, `VocabWordCard` preview for `exposures == 0`, `2x2` drill choices, error card reveal, and progress bar updates. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Point ladder `+1` / `-1` and graduation at `5` | Unseen vocab card at `points = 0` | Record 5 consecutive correct drill answers | Increments `0 -> 5` and transitions state from `LEARNING` to `VERIFYING_1D` (`dueAt = now + 1d`). |
| T-2 | Error demotion floors at `0` | Vocab card at `points = 0` | Submit wrong choice in `2x2` drill | Displays `VocabWordCard` remediation, re-queues word, and keeps `points >= 0`. |
| T-3 | Strict isolation from sentence progression | Lesson 1 unlocked (`masteryScore = 0.0f`), Lesson 2 locked | Complete vocab drill answers | `vocabLearnedPercent` increments, while `lesson_answers` remains empty and Lesson 2 stays locked. |
| T-4 | `Тренировка` vs `Словарь` tabs | `VocabDrillScreen` rendered | Switch to `Словарь` tab and back to `Тренировка` | Lists lesson dictionary entries with 0–5 progress indicators separately from active `2x2` quiz cards. |

## Manual checks

- Automatic target-word pronunciation on card display and visual contrast of 0–5 progress indicators.

## Cross-references

- `Docs/prd/vocab-drills.md` — the requirements under test.
- `Docs/psd/vocab-drills.md` — the design the cases verify.
- `Docs/tests/spaced-repetition.md` — `1d -> 2d -> 7d -> LEARNED` verification tests after graduation at `5` points.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` — `processVocabAnswer` unit checks.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `VocabDao`, batching, and `vocabLearnedPercent` tests.
- `app/src/test/java/com/example/qa/VocabDrillTest.kt` — Robolectric Compose QA suite for `VocabDrillScreen`.
- `Docs/prd/vocab-drills.md` — requirements under test.
- `Docs/psd/vocab-drills.md` — design the cases verify.
