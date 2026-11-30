# Curriculum Progression, Lesson Hub & Trainer Settings — Product Requirements

> Polyglot (`com.axidep`) 16-lesson sequential course with strict rolling-100 sentence grading (`4.5 / 5.0` unlock threshold), decoupled vocabulary progress, configurable auto-check/auto-advance settings, and per-lesson progress reset.

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/ui/screens/CurriculumScreen.kt`, `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt`, `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt`, and `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` deliver an ad-free, 100% offline 16-lesson grammar and conversation trainer modeled on AxiomRun / Axidep's Polyglot series (`com.axidep.polyglotgerman.lite` and Polyglot 16). Learners advance from Lesson 1 through Lesson 16 strictly by reaching `>= 4.5 / 5.0` (`>= 90` unassisted correct answers across the rolling window of the last `100` sentence attempts), while tailoring practice pace through configurable auto-check, auto-advance, input-difficulty, audio, and theme settings.

## Goals / Non-goals

**Goals**

- Present a numbered 16-lesson curriculum (`orderIndex` `1..16`) where Lesson 1 starts unlocked (`isUnlocked = true`) and Lesson `N+1` unlocks strictly when Lesson `N` reaches `masteryScore >= 4.5` (`>= 90/100` unassisted sentence answers).
- Isolate lesson sentence grading (`masteryScore` `0.0–5.0`) from vocabulary trainer progress (`vocabLearnedPercent` `0%–100%`) so lexical drills never pollute grammar automation scores.
- Provide the Polyglot Lesson Hub (`"Продолжить урок"`, `"Новые слова"`, `"Описание урока"`, plus reference `"Словарь урока"` access and `"Сбросить прогресс урока"`) alongside a non-gating `3x3` matrix diagnostic heatmap.
- Persist Axidep-style Trainer Settings locally: `autoCheckEnabled` (default `true`), `autoAdvanceEnabled` (default `true`), `inputDifficultyMode` (`TILES | KEYBOARD | SPEECH`), `speakSelectedWordsEnabled` (default `true`), `speakFullSentenceEnabled` (default `true`), and color theme (`Dark / Light` + accent palette).

**Non-goals**

- Multi-condition FSRS mastery gates (`vocabMastery >= 0.85`, `medianAssemblyMs <= 12000`) or `>= 70%` / 5-item early-unlock shortcuts.
- Cyrillic/Latin script toggle switches, daily streak pressures, energy/heart limits, advertisements, or paywall locks on Lessons 2–16.

## User stories

- As a learner, I want Lesson `N+1` to unlock only when I achieve `4.5 / 5.0` (`90` correct answers out of my last `100` unassisted sentence attempts) in Lesson `N` so that I automate the current grammatical structure before adding new rules.
- As a learner, I want Settings switches to toggle **Auto-Check**, **Auto-Advance**, **Input Mode** (`Tiles / Keyboard / Speech`), **Word/Sentence Audio**, and **Color Theme**, and an option to reset progress on an individual lesson without wiping my imported decks.
- As a learner, I want the Lesson Detail screen to display my `0.0–5.0` sentence grade on `"Продолжить урок"` separately from my `0%–100%` learned-words badge on `"Новые слова"`.

## Functional requirements

- **FR-1 (Curriculum Stream & Lesson Card Metadata):**
  - Render lessons ordered by ascending `orderIndex` (`1..16` for the built-in course).
  - Each lesson card displays `orderIndex`, `title`, grammatical focus pill (`grammarFocus`), lock/completion indicator (`LOCKED` when `!isUnlocked`, numeric grade `0.0–4.4` when unlocked and `< 4.5`, checkmark badge when `isCompleted` at `>= 4.5`), and `<correctAnswersInLast100>/100` counter.
  - Tapping a `LOCKED` lesson card blocks navigation and displays a `Toast.LENGTH_SHORT` message: `"Урок заблокирован. Наберите оценку 4.5 (90/100) в Уроке <N-1>"`.
  - Render a persistent bottom `"Продолжить: <Active Lesson Title>"` bar jumping to the lowest-`orderIndex` lesson where `isUnlocked == true && !isCompleted` (falling back to the highest unlocked lesson when all unlocked lessons have `isCompleted == true`).
- **FR-2 (Classic Polyglot Rolling-100 Sentence Grade & Unlock Gate):**
  - `LessonAnswerDao` stores only Sentence Practice submissions (`LessonAnswerEntity`) and prunes history per `lessonId` to the `100` newest rows (`ORDER BY timestamp DESC, id DESC LIMIT 100`). Vocabulary drills (`Docs/prd/vocab-drills.md`) and Exam Mode (`Docs/prd/exam-mode.md`) never write rows to `lesson_answers`.
  - Formula: `masteryScore = (correctCountInLast100 / 100.0f) * 5.0f`, clamped to `[0.0f, 5.0f]` and formatted to `1` decimal place (`0.0` through `5.0`). Assisted sentence attempts (`?` Quick Hint opened pre-check) record `isCorrect = false`.
  - **Completion & Unlock Transition:** When `masteryScore >= 4.5f` (`correctCountInLast100 >= 90`), `isCompleted` becomes `true` for Lesson `N` and Lesson `N+1` (`orderIndex == N + 1`) transitions permanently to `isUnlocked = true`.
  - **Sliding-Window Decay & Monotonic Unlock:** If subsequent errors in Lesson `N` reduce `masteryScore` below `4.5f`, Lesson `N` updates `isCompleted = false`, while Lesson `N+1` retains `isUnlocked = true`.
- **FR-3 (Polyglot Lesson Detail Hub & Per-Lesson Reset):**
  - `"Продолжить урок"` row: displays `masteryScore` (`0.0–4.4`) or completion checkmark (`>= 4.5`) and subtitle `"Тренировка предложений (<correctInLast100>/100 верно • Цель: 4.5)"`; opens `SentencePracticeScreen` in endless generative mode.
  - `"Новые слова"` row: displays `vocabLearnedPercent` (`0%–100%`, calculated as `round((sum(wordPoints) / (lessonVocabCount * 5.0)) * 100)` or `0%` when `lessonVocabCount == 0`); opens `VocabDrillScreen` (with tab/toggle to browse the full `"Словарь урока"` reference list).
  - `"Описание урока"` row: opens `GrammarMatrixScreen` for the lesson's grammar notes and `3x3` verb matrix.
  - `"Сбросить прогресс урока"` action (with confirmation `AlertDialog`): clears `lesson_answers` and `matrixStatsJson` for that `lessonId` (`masteryScore = 0.0`, `isCompleted = false`) without deleting lesson content or locking already-unlocked subsequent lessons.
- **FR-4 (Non-Gating 3x3 Matrix Heatmap & Weak-Cell Remediation):**
  - Track per-coordinate sentence accuracy across all `9` `(Tense × Form)` keys: `UNTESTED` (`attempts < 3`, `#64748B`), `WEAK` (`attempts >= 3 && accuracy < 0.70`, `#EF4444`), `PROFICIENT` (`attempts >= 3 && accuracy in 0.70..0.84`, `#6366F1`), `MASTERED` (`attempts >= 3 && accuracy >= 0.85`, `#10B981`).
  - Heatmap states are strictly diagnostic; when `>= 1` coordinate is `WEAK`, render a `"Тренировать слабые ячейки"` button launching a weak-coordinate sentence session.
- **FR-5 (Top-Level Navigation & Axidep Trainer Settings):**
  - Provide top-level navigation on `CurriculumScreen` for `Уроки` (Lessons), `Повторение` (Words Verification Queue with due count badge), `Экзамен` (Exam Mode, `Docs/prd/exam-mode.md`), `Импорт` (Curriculum Import), and a Settings sheet/dialog (`settings_button`) persisting:
    1. `autoCheckEnabled: Boolean = true` (`"Автоматическая проверка ответов"`).
    2. `autoAdvanceEnabled: Boolean = true` (`"Автоматический переход к следующему заданию"`).
    3. `inputDifficultyMode: InputMode = TILES` (`TILES | KEYBOARD | SPEECH`).
    4. `speakSelectedWordsEnabled: Boolean = true` and `speakFullSentenceEnabled: Boolean = true`.
    5. `isDarkTheme: Boolean = true` + selectable accent color theme (`Slate Indigo`, `Ocean Blue`, `Emerald`, `Amber`), plus `"Сбросить весь прогресс обучения"` (clears all `lesson_answers`, `matrixStatsJson`, and resets word points to `0` while keeping Lessons 2–16 locked and Lesson 1 unlocked).

## Non-functional requirements

- **Offline-first persistence:** All `16` lessons, rolling-100 answer histories, matrix diagnostics, and trainer settings persist locally on-device (Room / `SharedPreferences` or Jetpack `DataStore`) across process restarts with `0` network dependencies.
- **Touch targets & performance:** All interactive rows, tabs, toggles, and buttons enforce a minimum `48dp x 48dp` touch target; `CurriculumScreen` renders `16` lesson cards within `<= 100ms` after Room query emission on API 26+ devices.

## Acceptance criteria

- **AC-1 (Initial Seed State):** Given a fresh install with an empty database, when `CurriculumScreen` loads, then Lesson 1 is `isUnlocked = true` with `masteryScore = 0.0`, Lessons 2–16 are `isUnlocked = false`, and `autoCheckEnabled` / `autoAdvanceEnabled` default to `true`.
- **AC-2 (4.5 Unlock Threshold Without Early Shortcut):** Given Lesson 1 has `20` consecutive unassisted correct sentence answers (`20/100`), then `masteryScore` equals `1.0` and Lesson 2 remains `isUnlocked = false`; when Lesson 1 reaches `90/100`, `masteryScore` equals `4.5`, Lesson 1 sets `isCompleted = true`, and Lesson 2 sets `isUnlocked = true`.
- **AC-3 (Vocab Isolation):** Given Lesson 1 has `masteryScore = 0.0`, when the learner completes `50` correct answers in `VocabDrillScreen`, then `vocabLearnedPercent` increases while Lesson 1's `masteryScore` remains `0.0`.
- **AC-4 (Per-Lesson Progress Reset):** Given Lesson 1 has `masteryScore = 4.6` (`92/100`) and Lesson 2 is `isUnlocked = true`, when the learner confirms `"Сбросить прогресс урока"` on Lesson 1, then Lesson 1 resets to `masteryScore = 0.0` (`0/100`, `isCompleted = false`) while Lesson 2 remains `isUnlocked = true` and custom imported lessons remain intact.
- **AC-5 (Settings Persistence):** Given the learner toggles `autoCheckEnabled = false` and `isDarkTheme = false` in Settings, when the app process restarts, then both settings remain `false`.

Further specification and verification scenarios live in `Docs/psd/curriculum-progression.md` and `Docs/tests/curriculum-progression.md`.

## Out of scope

- Cloud accounts, server leaderboards, or in-app purchase paywalls.

## Cross-references

- `Docs/psd/curriculum-progression.md` — the specification that implements these requirements.
- `Docs/tests/curriculum-progression.md` — the test cases that verify them.
- `Docs/prd/sentence-practice.md` — endless generative sentence loop governed by `autoCheckEnabled` and `autoAdvanceEnabled`.
- `Docs/prd/vocab-drills.md` — `0–5` word points and lesson dictionary driving `"Новые слова"`.
- `Docs/prd/exam-mode.md` — multi-lesson retention exam across unlocked lessons.
- [[ui-layer]] — UI layer overview.

## Sources

- `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` — main curriculum dashboard, tabs, and settings entry.
- `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` — per-lesson Polyglot hub and 3x3 diagnostic heatmap.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — ViewModel state, settings, and progression dispatch.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — rolling-100 grade calculation, reset actions, and lesson unlocking.
- `app/src/main/java/com/example/data/local/LessonDao.kt` — Room DAO for lesson entities.
- `app/src/main/java/com/example/data/local/LessonAnswerDao.kt` — Room DAO for rolling 100 sentence answers.
- `app/src/main/java/com/example/data/initial/InitialCurriculumData.kt` — 16-lesson offline seed curriculum.
- `Docs/psd/curriculum-progression.md` — product specification.
- `Docs/tests/curriculum-progression.md` — test cases.
