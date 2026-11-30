# Curriculum Progression & Mastery Unlocking — Test Cases

> Verifies rolling-100 sentence progression (`4.5 / 5.0`), strict vocab isolation from lesson unlocking, persistent `TrainerSettingsRepository` preferences, 4-tab `CurriculumScreen` + `TrainerSettingsSheet` (including narrow-screen chip wrapping), and `LessonDetailScreen` resets.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/ExampleUnitTest.kt` | Rolling-100 mastery grade formula, `4.5 / 5.0` unlock threshold, and 16-lesson seed dataset integrity. |
| Robolectric Unit | `app/src/test/java/com/example/data/settings/TrainerSettingsRepositoryTest.kt` | `SharedPreferences` round-trip persistence for toggles, `InputDifficultyMode`, and `AccentPalette`. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | Idempotent 16-lesson seeding, rolling-100 pruning, `4.5 / 5.0` unlock threshold, vocab isolation, and single-lesson / global resets. |
| Robolectric QA | `app/src/test/java/com/example/qa/CurriculumProgressionTest.kt` | End-to-end UI and repository regression checks for locked lesson blocking, unlocking at `>= 90/100`, and progression flows. |
| Robolectric QA | `app/src/test/java/com/example/qa/PolyglotFsrsAndMatrixMasteryTest.kt` | Verification of two-tier progression rules, vocab percentage badges, and matrix telemetry updates. |
| Robolectric Compose UI | `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` | 4-tab `TabRow` navigation, `TrainerSettingsSheet` toggles/palettes/resets, narrow `w320dp-h640dp` `FlowRow` wrapping, and `LessonDetailScreen` controls. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Strict rolling-100 unlock threshold | Lesson 1 unlocked, Lesson 2 locked | Record 89/100 sentence answers, verify Lesson 2 locked, then record 90th correct | Lesson 1 `masteryScore` reaches `4.5`, `isCompleted` becomes `true`, and Lesson 2 unlocks. |
| T-2 | Vocabulary drills isolated from lesson unlock | Lesson 1 unlocked (`masteryScore = 0.0f`), Lesson 2 locked | Graduate all Lesson 1 vocab words to 5 points | `vocabLearnedPercent` reaches `100`, while `lesson_answers` remains empty and Lesson 2 stays locked. |
| T-3 | Settings sheet toggles & narrow-screen wrap | `CurriculumScreen` at `w320dp-h640dp` | Open `settings_button`, toggle switches/mode/palette (`Amber`), verify bounds | All `AccentPalette` chips wrap visibly with full unclipped labels and persist to `TrainerSettingsRepository`. |
| T-4 | Per-lesson and global progress reset | Lessons 1–2 unlocked with recorded progress | Confirm `"Сбросить прогресс урока"` or `"Сбросить весь прогресс"` | Resets scores, windows, and SRS counters while keeping curriculum rows intact. |

## Manual checks

- Visual verification of live accent palette swaps and dark/light theme transitions across physical device screen widths.

## Cross-references

- `Docs/prd/curriculum-progression.md` — the requirements under test.
- `Docs/psd/curriculum-progression.md` — the design the cases verify.
- [[unit-and-ui-tests]] — where the test suite is explained.

## Sources

- `app/src/test/java/com/example/ExampleUnitTest.kt` — mastery grade formula and seed dataset checks.
- `app/src/test/java/com/example/data/settings/TrainerSettingsRepositoryTest.kt` — `SharedPreferences` trainer settings tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — Room DAO, progression, vocab isolation, and reset tests.
- `app/src/test/java/com/example/qa/CurriculumProgressionTest.kt` — end-to-end progression QA suite.
- `app/src/test/java/com/example/qa/PolyglotFsrsAndMatrixMasteryTest.kt` — Polyglot progression and matrix mastery checks.
- `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` — Compose UI tests for 4-tab `CurriculumScreen`, `TrainerSettingsSheet`, and `LessonDetailScreen`.
- `Docs/prd/curriculum-progression.md` — requirements under test.
- `Docs/psd/curriculum-progression.md` — design the cases verify.
