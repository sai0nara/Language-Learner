# Multi-Lesson Exam Mode ("Экзамен") — Product Requirements

> Consolidates and audits grammar retention across unlocked Polyglot (`com.axidep`) lessons via shuffled `10`-question-per-lesson exams with hint-free grading, `"Ой, ошибся"` undo, configurable auto-check/auto-advance, and per-lesson `0.0–5.0` scorecards.

Last updated: 2026-11-30

## Overview

Modeled on the `"Экзамен"` module across the Axidep / AxiomRun Polyglot series (`com.axidep.polyglotgerman.lite` and Polyglot 16), Exam Mode (`CurriculumScreen` `"Экзамен"` tab, orchestrated via `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` and `app/src/main/java/com/example/data/repository/CurriculumRepository.kt`) tests whether learners can build Affirmative, Negative, and Interrogative sentences across multiple completed/unlocked lessons without lesson-title context or grammar hints. Selecting `K` unlocked lessons generates `10 * K` randomized sentence tasks, shuffles them into one interleaved queue, honors the user's `autoCheckEnabled`, `autoAdvanceEnabled`, and `TILES | KEYBOARD | SPEECH` preferences, and produces both an overall `0.0–5.0` Exam Grade and individual `0.0–5.0` grades per tested lesson.

## Goals / Non-goals

**Goals**

- Allow learners to select `1..K` unlocked lessons (`isUnlocked == true`, with `"Все пройденные"` and `"Все открытые"` shortcuts) and launch a unified retention exam.
- Generate `10` randomized sentence translation tasks for each selected lesson (`10 * K` total tasks) across Affirmative, Negative, and Interrogative forms, shuffled uniformly across all selected lessons.
- Enforce strict exam conditions: `?` Quick Grammar/Matrix Hints are hidden, `"Ой, ошибся"` undo remains available prior to validation, each item is evaluated once without same-session re-queuing, and `autoCheckEnabled` / `autoAdvanceEnabled` settings from `Docs/prd/curriculum-progression.md` are respected.
- Render an Exam Results Breakdown displaying overall score (`0.0–5.0`), per-lesson scores (`(lessonCorrect / 10.0) * 5.0`), and a direct `"Повторить урок"` shortcut for any lesson scoring `< 4.5` (`< 9/10`).

**Non-goals**

- Overwriting or mutating a lesson's training rolling-100 `lesson_answers` window during an exam.
- Allowing selection of `LOCKED` (`!isUnlocked`) lessons.

## User stories

- As a learner who has unlocked Lessons 1–5, I want to launch a `50`-question Exam (`10` tasks per lesson, shuffled together) without grammar hints so that I verify reflex recall across all studied verb and enclitic patterns.
- As a learner finishing an exam, I want to see my `0.0–5.0` grade for each tested lesson individually so that if Lesson 3 scores `3.5 / 5.0` (`7/10`), I can tap `"Повторить урок 3"` to jump straight into that lesson's endless trainer.

## Functional requirements

- **FR-1 (Exam Setup & Lesson Multi-Selector):**
  - Accessible from the `"Экзамен"` tab on `CurriculumScreen`.
  - Render all `16` lessons (or imported lessons) with checkboxes enabled iff `lesson.isUnlocked == true`; `LOCKED` lessons render disabled with a lock icon.
  - Default selection on tab open: all lessons with `isCompleted == true` (`masteryScore >= 4.5`), falling back to Lesson 1 when `0` lessons have `isCompleted == true`.
  - Provide quick-toggle chips `"Все открытые"` and `"Сбросить выбор"`, an input-mode selector (`TILES`, `KEYBOARD`, `SPEECH`), and a `"Начать экзамен (<10 * K> заданий)"` button enabled iff `K >= 1`.
- **FR-2 (`10`-per-Lesson Task Generation & Interleaved Shuffling):**
  - For each of the `K` selected lessons, sample `10` distinct sentence tasks covering all `9` `(Tense × Form)` coordinates (`1` per coordinate + `1` additional randomized coordinate) using the lesson's dictionary/paradigm generator and `SentenceEntity` pool (`Docs/prd/sentence-practice.md`).
  - If a custom imported lesson has `M` sentences (`1 <= M < 10`) and `0` paradigm templates, sample `10` items by cycling its shuffled sentence list; if `M == 0`, exclude that lesson and display an inline notice before exam start.
  - Concatenate all `10 * K` tasks and shuffle them uniformly so lesson boundaries are hidden (`"Экзамен • Вопрос <i+1> из <10*K>"`).
- **FR-3 (Strict Hint-Free Exam Execution, `"Ой, ошибся"` & Pacing Settings):**
  - Hide the `?` Quick Hint button throughout the exam while keeping `"Ой, ошибся"` (`undo_last_word_button`) active prior to validation in `TILES` mode.
  - Respect `autoCheckEnabled` (validating automatically upon placing the final word tile when `true`, or requiring `"Проверить ответ"` when `false`) and `autoAdvanceEnabled` (advancing automatically after `900ms` on correct / `1800ms` on error reveal when `true`, or waiting for `"Дальше"` when `false`).
  - Record each item once (`0` re-insertions into the exam queue on mistake).
- **FR-4 (Exam Grading, Persistence & Remediation Actions):**
  - Upon completing item `10 * K`, compute `overallGrade = (totalCorrect.toFloat() / totalQuestions.toFloat()) * 5.0f` and per-lesson `lessonGrade = (lessonCorrect.toFloat() / lessonTotal.toFloat()) * 5.0f` (`0.0–5.0`, `1` decimal place).
  - Persist `ExamSessionEntity` (`id`, `completedAt`, `totalQuestions`, `totalCorrect`, `overallGrade`, `perLessonGradesJson`) locally in Room to display last exam results on the setup screen.
  - Badge lessons with `lessonGrade >= 4.5f` in Success Emerald (`#10B981`, `"Зачет"`) and lessons with `lessonGrade < 4.5f` in Error Coral (`#EF4444`, `"Требует повторения"`) alongside a `"Повторить урок <orderIndex>"` button opening `SentencePracticeScreen`.
- **FR-5 (Lifecycle & Interrupted Exam Confirmation):**
  - Hold active exam queue, current index, and per-lesson tallies in `LanguageLearnerViewModel` across configuration changes.
  - Tapping Back while `currentIndex < totalQuestions` opens a confirmation `AlertDialog` (`"Прервать экзамен?"` / `"Текущий результат не будет сохранен."`).

## Non-functional requirements

- **Offline-first:** Exam task generation, shuffling, grading, and `ExamSessionEntity` persistence operate 100% locally in Room.
- **Performance & Ergonomics:** Generating and shuffling a `160`-question full-course exam (`16` lessons × `10` tasks) completes in `<= 50ms`; all controls enforce `>= 48dp x 48dp` touch targets.

## Acceptance criteria

- **AC-1 (Queue Size & Hint Removal):** Given `K = 3` unlocked lessons selected, tapping `"Начать экзамен (30 заданий)"` creates an interleaved `30`-item queue (`10` per lesson) with `?` absent and `"Ой, ошибся"` enabled prior to check.
- **AC-2 (Isolated Diagnostic Grading):** Given Lesson 1 has training `masteryScore = 4.8`, missing `3/10` Lesson 1 items in Exam Mode finishes after `10 * K` total prompts without re-queuing, reports `3.5 / 5.0` (`"Требует повторения"`) for Lesson 1, and leaves Lesson 1's training `masteryScore` at `4.8`.
- **AC-3 (Locked Lessons Disabled):** Checkboxes for `!isUnlocked` lessons are disabled and excluded from `"Все открытые"`.

## Out of scope

- Timed per-question countdowns or cloud proctoring.

## Cross-references

- `Docs/psd/exam-mode.md` — technical design and architecture for Multi-Lesson Exam Mode.
- `Docs/tests/exam-mode.md` — automated test cases covering Multi-Lesson Exam Mode.
- `Docs/prd/curriculum-progression.md` — `isUnlocked`, `4.5 / 5.0` lesson thresholds, and `autoCheckEnabled` / `autoAdvanceEnabled` settings.
- `Docs/prd/sentence-practice.md` — dictionary/paradigm sentence generation, `"Ой, ошибся"`, and validation rules.
- `Docs/prd/pronunciation-mode.md` — optional offline `SPEECH` input mode during exams.
- [[ui-layer]] — Compose screens and ViewModel orchestration.

## Sources

- `app/src/main/java/com/example/ui/screens/ExamScreen.kt` — Exam setup tab (`ExamSetupTab`), active hint-free exam runner, and results breakdown (`ExamScreen`).
- `app/src/main/java/com/example/data/generator/ExamTaskGenerator.kt` — `10 * K` interleaved task generator across all 9 matrix coordinates.
- `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` — host screen for the `"Экзамен"` navigation tab.
- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — sentence assembly and answer validation mechanics shared with Exam Mode.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — ViewModel state holder for active study and exam queues.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — lesson query and exam session persistence orchestration.
- `Docs/psd/exam-mode.md` — product specification.
- `Docs/tests/exam-mode.md` — test cases.
