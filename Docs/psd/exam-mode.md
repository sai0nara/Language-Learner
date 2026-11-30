# Multi-Lesson Exam Mode ("Экзамен") — Product Specification

> Interleaved `10 * K` task generation in `ExamTaskGenerator`, hint-free multi-mode execution and isolated `0.0–5.0` scorecard breakdown in `ExamScreen`, and `ExamSessionEntity` history persistence via `ExamDao`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/exam-mode.md` by dedicating Tab `2` (`Экзамен`) of `CurriculumScreen` to `ExamSetupTab`, orchestrating an interleaved `10`-question-per-lesson exam queue in `LanguageLearnerViewModel`, running hint-free questions in `ExamScreen`, and persisting finished diagnostics in `exam_sessions` (`ExamDao`) without touching rolling-100 training metrics.

## Architecture

- **Task Generator:** `ExamTaskGenerator` samples `10` distinct tasks per selected unlocked lesson (prioritizing `1` prompt per each of the `9` `(PAST|PRESENT|FUTURE) × (AFFIRMATIVE|NEGATIVE|INTERROGATIVE)` coordinates plus `1` randomized slot, with cyclical fallback for short custom lessons and exclusion of empty lessons) and uniformly shuffles the combined `10 * K` list.
- **ViewModel State:** `LanguageLearnerViewModel` exposes `examState: StateFlow<ExamUiState>` and `recentExams: StateFlow<List<ExamSessionEntity>>`, plus Moshi-serialized `LessonExamResult` JSON breakdowns.
- **UI & Navigation:** `CurriculumScreen` embeds `ExamSetupTab`; `MainActivity` routes `Screen.Exam` to `ExamScreen`, which intercepts back presses via `BackHandler` to prompt before aborting and offers `"Повторить урок N"` remediation directly to `SentencePracticeScreen`.

## Data flow

1. In `ExamSetupTab`, completed & unlocked lessons are pre-selected (falling back to Lesson 1 if none are completed); locked (`!isUnlocked`) lesson checkboxes remain disabled and excluded from `"Все открытые"`.
2. Tapping `"Начать экзамен (<10 * K> заданий)"` invokes `viewModel.startExam(selectedIds)`, building the `10 * K` interleaved queue via `ExamTaskGenerator.generateExamTasks` (`<= 50ms` for all 16 lessons).
3. `ExamScreen` renders each question (`"Экзамен • Вопрос i из N"`) with `?` quick hints omitted, `"Ой, ошибся"` enabled pre-validation in `TILES` mode, and `autoCheckEnabled` / `autoAdvanceEnabled` / `InputDifficultyMode` (`TILES | KEYBOARD | SPEECH`) settings respected.
4. Each evaluation records `viewModel.recordExamAnswer(lessonId, isCorrect)` into memory only (`0` re-queues, `0` writes to `lesson_answers` or `LessonEntity`).
5. Advancing past the final prompt computes `overallGrade` and sorted `LessonExamResult` rows, persists an `ExamSessionEntity` via `ExamDao`, and displays per-lesson `"Зачет"` (`>= 4.5`) / `"Требует повторения"` (`< 4.5` + `"Повторить урок N"`) badges.

## Components

| Component | File | Responsibility |
|---|---|---|
| `ExamTaskGenerator` | `app/src/main/java/com/example/data/generator/ExamTaskGenerator.kt` | Samples `10` matrix-diverse tasks per lesson, shuffles uniformly, and extracts expected/distractor tokens. |
| `ExamScreen` & `ExamSetupTab` | `app/src/main/java/com/example/ui/screens/ExamScreen.kt` | Lesson multi-selector tab, hint-free exam runner, mid-exam abort confirmation, and results scorecard. |
| `LanguageLearnerViewModel` | `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` | Manages `ExamUiState`, `recentExams`, grading math, and Moshi `LessonExamResult` serialization. |
| `ExamDao` & `ExamSessionEntity` | `app/src/main/java/com/example/data/local/ExamDao.kt` | Persists and queries completed exam sessions in Room v6. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Provides synchronous per-lesson sentence fetch and exam session DAO wrappers. |
| `MainActivity` & `CurriculumScreen` | `app/src/main/java/com/example/MainActivity.kt` | Hosts `ExamSetupTab` on Tab 2 and routes `Screen.Exam` and remediation jumps. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Selected custom lesson has `1..9` sentences and no paradigm | `ExamTaskGenerator` cycles shuffled prompts to `10` items cleanly. |
| Selected lesson has `0` sentences | Excluded from `tasks` and surfaced in `excludedEmptyLessonTitles` inline notice on `ExamSetupTab`. |
| Learner navigates back while `currentIndex < totalQuestions` | `BackHandler` and top-bar Back open `"Прервать экзамен?"`; confirming calls `abortExam()` with zero DB persistence. |
| Exam answers contain mistakes on a mastered lesson | Exam scorecard reflects diagnostic grade (`< 4.5`), while training `LessonEntity.masteryScore` and `lesson_answers` stay completely isolated. |

## Dependencies

- Room (`ExamDao` / `ExamSessionEntity`), Moshi (`@JsonClass` for `LessonExamResult`), and Jetpack Compose Material 3.

## Cross-references

- `Docs/prd/exam-mode.md` — the requirements this specification implements.
- `Docs/tests/exam-mode.md` — the test cases that verify this design.
- `Docs/psd/sentence-practice.md` — shared token cleanup and input mode helpers.
- `Docs/psd/pronunciation-mode.md` — optional `SPEECH` oral input inside exams.
- [[ui-layer]] — UI layer and ViewModel orchestration.

## Sources

- `app/src/main/java/com/example/data/generator/ExamTaskGenerator.kt` — `10 * K` interleaved task generator.
- `app/src/main/java/com/example/ui/screens/ExamScreen.kt` — setup tab, exam runner, abort dialog, and results breakdown.
- `app/src/main/java/com/example/data/local/ExamDao.kt` — Room DAO for `exam_sessions`.
- `app/src/main/java/com/example/data/model/Entities.kt` — `ExamSessionEntity` schema definition.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `ExamUiState`, `startExam`, `recordExamAnswer`, `advanceExamQuestion`, `abortExam`.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — exam session repository methods.
- `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` — Tab 2 (`tab_exam`) host wiring.
- `app/src/main/java/com/example/MainActivity.kt` — `Screen.Exam` and remediation navigation.
- `Docs/prd/exam-mode.md` — requirements this specification implements.
- `Docs/tests/exam-mode.md` — test cases.
