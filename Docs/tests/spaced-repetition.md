# Spaced Repetition (1d → 2d → 7d Verification) — Test Cases

> Verifies Polyglot fixed-interval interval verification transitions (`VERIFYING_1D` -> `VERIFYING_2D` -> `VERIFYING_7D` -> `LEARNED`), demotion back to `LEARNING` (`points = 4`) on errors, `SrsDao` due queries, and `SpacedRepetitionScreen` `2x2` verification UI.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` | `processVerificationAnswer` `1d -> 2d -> 7d -> LEARNED` interval scheduling, error demotion to `LEARNING` (`points = 4`), and legacy `calculateNextReview` compatibility. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `SrsDao.getDueVerifyingItems`, `getDueVerifyingCount`, and `recordVerificationResult` DB persistence. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/SpacedRepetitionTest.kt` | Contextual `2x2` verification quiz UI, `VocabWordCard` remediation on wrong answer, demotion + retry flow, and `"Очередь чиста!"` empty state. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Verification ladder progression (`1d -> 2d -> 7d -> LEARNED`) | Card in `VERIFYING_1D` with `points = 5` | Submit 3 consecutive correct verification answers | Progresses `VERIFYING_1D` (`+2d`) -> `VERIFYING_2D` (`+7d`) -> `VERIFYING_7D` -> `LEARNED`. |
| T-2 | Error demotion to `LEARNING` | Card in `VERIFYING_2D` or `VERIFYING_7D` (`dueAt <= now`) | Submit incorrect translation choice | Displays `VocabWordCard` feedback and demotes card to `LEARNING` with `points = 4` (requiring 1 point back in `VocabDrillScreen`). |
| T-3 | Due verifying item filtering | Mix of `LEARNING`, future `VERIFYING_1D`, and overdue `VERIFYING_1D` rows | Query `getDueVerifyingItems(now)` / `getDueVerifyingCount(now)` | Returns only overdue `VERIFYING_*` items (`dueAt <= now`). |
| T-4 | Empty due verification queue | `0` due verifying items | Render `SpacedRepetitionScreen` | Displays `"Очередь чиста!"` state with navigation back. |

## Manual checks

- End-to-end verification badge count update on `CurriculumScreen` Tab 1 after completing due reviews.

## Cross-references

- `Docs/prd/spaced-repetition.md` — the requirements under test.
- `Docs/psd/spaced-repetition.md` — the design the cases verify.
- `Docs/tests/vocab-drills.md` — initial `0..5` point training feeding `VERIFYING_1D`.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` — verification state-machine and interval unit tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `SrsDao` due verification query tests.
- `app/src/test/java/com/example/qa/SpacedRepetitionTest.kt` — `SpacedRepetitionScreen` `2x2` + `VocabWordCard` Compose QA suite.
- `Docs/prd/spaced-repetition.md` — requirements under test.
- `Docs/psd/spaced-repetition.md` — design the cases verify.
