# 3x3 Grammar Matrices & Guides — Test Cases

> Verifies `GrammarGuideEntity` JSON import, 3x3 `GrammarMatrixScreen` interaction, `GrammarQuickHintSheet` coordinate pre-selection inside `SentencePracticeScreen`, and Lesson Detail weak-cell heatmap remediation.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| Robolectric unit | `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` | Parsing `grammar` and `matrix` JSON into `GrammarGuideEntity`. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `GrammarDao` insert, lookup by `lessonId`, cascade delete, and `recordMatrixCellAttempt` aggregation. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/GrammarMatrixTest.kt` | Standalone 3x3 matrix screen interactions plus `GrammarQuickHintSheet` modal pre-selection (`PAST` / `NEGATIVE`, etc.) without leaving exercise state. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/PolyglotFsrsAndMatrixMasteryTest.kt` | Lesson Detail `MatrixHeatmapSection` status badges and `"Drill Weak Cells"` remediation launch. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Standalone 3x3 matrix cell detail | Lesson 1 `GrammarGuideEntity` seeded | Tap cells across `Past`/`Present`/`Future` × `Affirmative`/`Negative`/`Interrogative` | Updates detail card formula/example and dispatches target-language audio. |
| T-2 | `GrammarQuickHintSheet` modal pre-selection | Sheet opened with `initialTense = "PAST"`, `initialForm = "NEGATIVE"` | Render `GrammarQuickHintSheet` and inspect selected cell | Opens directly focused on Past Negative example and grammar formula without altering exercise state. |
| T-3 | Weak-cell heatmap remediation | Lesson has `WEAK` matrix coordinate in `matrixStatsJson` | Open `LessonDetailScreen`, tap `"Drill Weak Cells"` | Navigates to `SentencePracticeScreen` filtered to weak coordinates. |

## Manual checks

- Visual inspection of `MatrixHeatmapSection` emerald/coral/neutral badges across light and dark themes.

## Cross-references

- `Docs/prd/grammar-matrices.md` — the requirements under test.
- `Docs/psd/grammar-matrices.md` — the design the cases verify.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` — JSON grammar matrix import test.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `GrammarDao` and matrix stats persistence tests.
- `app/src/test/java/com/example/qa/GrammarMatrixTest.kt` — `GrammarMatrixScreen` and `GrammarQuickHintSheet` Compose UI QA suite.
- `app/src/test/java/com/example/qa/PolyglotFsrsAndMatrixMasteryTest.kt` — `MatrixHeatmapSection` and weak-cell drill QA tests.
- `Docs/prd/grammar-matrices.md` — requirements under test.
- `Docs/psd/grammar-matrices.md` — design the cases verify.
