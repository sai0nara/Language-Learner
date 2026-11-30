# Multi-Lesson Exam Mode ("Экзамен") — Test Cases

> Verifies `ExamTaskGenerator` `10 * K` interleaved generation (`<= 50ms` for `160` tasks), locked-lesson checkbox disabling, hint-free `"Ой, ошибся"` exam execution with `autoCheckEnabled`/`autoAdvanceEnabled`, isolated `ExamSessionEntity` Room persistence, mid-exam abort dialog, and `"Повторить урок N"` remediation.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| Robolectric QA & Compose UI | `app/src/test/java/com/example/qa/ExamModeTest.kt` | `ExamTaskGenerator` 9-coordinate coverage and `< 50ms` benchmark, short/empty custom lesson fallback, `ExamSetupTab` locked/unlocked selection, hint-free `ExamScreen` runner, isolated `ExamSessionEntity` persistence, remediation callback, and abort confirmation dialog. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `ExamDao` persistence and Room v6 schema validation (`exam_sessions`). |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | `10 * K` interleaved generation & performance benchmark | All 16 built-in lessons + custom 3-sentence / 0-sentence lessons | Call `ExamTaskGenerator.generateExamTasks` (`tasksPerLesson = 10`) | Produces `160` tasks covering all `9` coordinates per lesson in `<= 50ms`; cycles short custom lessons to `10`; excludes empty lessons. |
| T-2 | Setup selector & locked lesson exclusion (AC-3) | Lessons 1–3 unlocked (`Lesson 1` completed), Lessons 4–16 locked | Open Tab `2` (`Экзамен`), tap `"Все открытые"`, then `"Сбросить выбор"` | Lesson 1 pre-selected; Lesson 4 checkbox disabled; `"Все открытые"` selects 3 lessons (`30 заданий`); clear disables CTA. |
| T-3 | Hint-free execution with `"Ой, ошибся"` & pacing toggles (AC-1) | 30-question exam active, `autoCheck = false`, `autoAdvance = false` | Tap tile, tap `undo_last_word_button`, rebuild, tap Check, tap `"Дальше"` | `sentence_hint_button` (`?`) does not exist; `"Ой, ошибся"` restores tile before check; header advances from question `1` to `2`. |
| T-4 | Isolated grading, `ExamSessionEntity`, & remediation (AC-2) | Lesson 1 `masteryScore = 4.8f` | Finish 10-question exam with `7/10` correct; tap `exam_remediate_lesson_1` | Displays `"3.5 / 5.0"` and `"Требует повторения"`; saves `ExamSessionEntity`; invokes remediation for Lesson 1; leaves training `masteryScore` at `4.8f`. |
| T-5 | Mid-exam abort confirmation | 10-question exam active at question `1` | Tap `exam_back_button` then `confirm_abort_exam_button` | Shows `"Прервать экзамен?"`, navigates back, and writes `0` rows to `exam_sessions`. |

## Manual checks

- Multi-lesson exam flow under `InputDifficultyMode.SPEECH` with hardware microphone input on a physical device.

## Cross-references

- `Docs/prd/exam-mode.md` — the requirements under test.
- `Docs/psd/exam-mode.md` — the design the cases verify.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/qa/ExamModeTest.kt` — unit, Room integration, and Robolectric Compose UI test suite for Exam Mode.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — Room v6 database schema and persistence checks.
- `Docs/prd/exam-mode.md` — requirements under test.
- `Docs/psd/exam-mode.md` — design the cases verify.
