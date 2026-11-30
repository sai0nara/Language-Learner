# Spaced Repetition (1d → 2d → 7d Verification) — Test Cases

> Verifies Polyglot fixed-interval verification transitions (`VERIFYING_1D` -> `VERIFYING_2D` -> `VERIFYING_7D` -> `LEARNED`), `-2` rollback (`4 -> 2`, `state = LEARNING`) on mistakes/peeks, `SrsDao` due queries, and `SpacedRepetitionScreen` `2x2` verification UI.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` | `applyWordAnswer` `1d -> 2d -> 7d -> LEARNED` interval scheduling, `-2` rollback to `LEARNING` (`points = 2`), and `buildVerificationQueue` ordering/bounds. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `SrsDao.getDueVerifyingItems`, `getDueVerifyingCount`, and `recordWordAttemptById` DB persistence. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/SpacedRepetitionTest.kt` | Contextual `2x2` verification quiz UI, `VocabWordCard` remediation on wrong answer/peek, `-2` rollback flow, and `"Очередь чиста!"` empty state. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Verification ladder progression (`1d -> 2d -> 7d -> LEARNED`) | Card in `VERIFYING_1D` with `points = 4` | Submit 3 consecutive unassisted correct verification answers | Progresses `VERIFYING_1D` (`+48h`) -> `VERIFYING_2D` (`+168h`) -> `VERIFYING_7D` -> `LEARNED` (`points = 5`). |
| T-2 | Error or Word Card peek `-2` rollback | Card in `VERIFYING_2D` or `VERIFYING_7D` (`dueAt <= now`, `points = 4`) | Submit incorrect translation choice or peek Word Card | Displays `VocabWordCard` feedback and rolls card back `-2` to `LEARNING` with `points = 2`. |
| T-3 | Due verifying item filtering | Mix of `LEARNING`, locked lesson items, future `VERIFYING_1D`, and overdue `VERIFYING_1D` rows | Query `getDueVerifyingItems(now)` / `getDueVerifyingCount(now)` | Returns only overdue `VERIFYING_*` items from unlocked lessons (`dueAt <= now`). |
| T-4 | Empty due verification queue | `0` due verifying items | Render `SpacedRepetitionScreen` | Displays `"Очередь чиста!"` state with navigation back. |

## Manual checks

- End-to-end verification badge count update on `CurriculumScreen` Tab 1 after completing due reviews.

## Cross-references

- `Docs/prd/spaced-repetition.md` — the requirements under test.
- `Docs/psd/spaced-repetition.md` — the design the cases verify.
- `Docs/tests/vocab-drills.md` — initial `0..4` point training feeding `VERIFYING_1D`.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` — verification state-machine and interval unit tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `SrsDao` due verification query tests.
- `app/src/test/java/com/example/qa/SpacedRepetitionTest.kt` — `SpacedRepetitionScreen` `2x2` + `VocabWordCard` Compose QA suite.
- `Docs/prd/spaced-repetition.md` — requirements under test.
- `Docs/psd/spaced-repetition.md` — design the cases verify.
