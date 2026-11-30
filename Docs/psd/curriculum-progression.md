# Curriculum Progression & Mastery Unlocking — Product Specification

> Reactive Room `Flow` streams in `CurriculumRepository` and `SharedPreferences`-backed preferences in `TrainerSettingsRepository` drive the 4-tab `CurriculumScreen`, `TrainerSettingsSheet`, and `LessonDetailScreen`, with strict rolling-100 sentence progression in `LessonAnswerDao`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/curriculum-progression.md` using a reactive MVVM architecture (`AppDatabase` schema v6, `CurriculumRepository`, `TrainerSettingsRepository`, and `LanguageLearnerViewModel`). Sentence practice alone feeds the rolling-100 lesson mastery window; vocabulary drills maintain an isolated `0–5` point mastery meter (`vocabLearnedPercent`) and do not unlock or mutate lesson grades.

## Architecture

- **Navigation:** `AppNavigation` in `MainActivity.kt` maintains a Compose `mutableStateListOf<Screen>` back stack across `Curriculum`, `LessonDetail`, `VocabDrill`, `GrammarMatrix`, `SentencePractice`, `SpacedRepetition`, `Exam`, and `ImportExport`.
- **Settings Persistence:** `TrainerSettingsRepository` persists trainer preferences (`autoCheckEnabled`, `autoAdvanceEnabled`, `inputDifficultyMode`, `speakSelectedWordsEnabled`, `speakFullSentenceEnabled`, `isDarkTheme`, `accentPalette`) in `SharedPreferences` and exposes a `StateFlow<TrainerSettings>`.
- **Progression Persistence:** `AppDatabase` (v6) houses `LessonDao` and `LessonAnswerDao` to compute rolling-100 sentence grades (`score = (correctCount / 100f) * 5.0f`) and unlock `orderIndex + 1` once `score >= 4.5f`.

## Data flow

1. On `LanguageLearnerViewModel` initialization, `CurriculumRepository.ensureInitialDataLoaded()` seeds the built-in 16-lesson curriculum from `InitialCurriculumData` when empty (Lesson 1 `isUnlocked = true`, Lessons 2–16 `isUnlocked = false`).
2. `CurriculumScreen` renders the 4-tab `TabRow` (`Уроки`, `Повторение`, `Экзамен`, `Импорт`), theme/palette wiring via `LanguageLearnerTheme`, and `TrainerSettingsSheet` (wrapping `FlowRow` input mode and accent palette chips).
3. `LessonDetailScreen` displays `"Урок ${lesson.orderIndex}"`, rolling mastery score, `vocab_learned_badge` (`vocabLearnedPercent%`), module launch rows (`SentencePractice`, `VocabDrill`, `GrammarMatrix`, and `Произношение`), and per-lesson reset (`resetLessonProgress`).
4. On sentence completion, `CurriculumRepository.recordSentenceAnswer` inserts into `lesson_answers`, prunes via `LessonAnswerDao.pruneOldAnswers` (top 100 by timestamp), updates `LessonEntity`, and unlocks `orderIndex + 1` when `score >= 4.5f`. Vocabulary drills skip `lesson_answers` and update `vocabLearnedPercent` independently via `recalculateVocabLearnedPercent`.
5. Global reset (`resetAllLearningProgress`) and single-lesson reset (`resetLessonProgress`) clear progress and SRS counters without deleting curriculum content.

## Components

| Component | File | Responsibility |
|---|---|---|
| `MainActivity` / `AppNavigation` | `app/src/main/java/com/example/MainActivity.kt` | Hosts theme/palette state and the Compose screen back stack (`Screen.*`). |
| `LanguageLearnerViewModel` | `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` | Exposes `allLessons`, `trainerSettings`, `isDarkTheme`, reset actions, and lesson observer management. |
| `TrainerSettingsRepository` | `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` | Persists trainer toggles, `InputDifficultyMode`, `AccentPalette`, and dark theme in `SharedPreferences`. |
| `CurriculumScreen` | `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` | Renders the 4-tab dashboard, lesson stream, resume FAB, and `TrainerSettingsSheet` modal sheet. |
| `LessonDetailScreen` | `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` | Renders lesson mastery card, `vocabLearnedPercent%` badge, matrix heatmap, module rows, and per-lesson reset dialog. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Enforces sentence-only rolling-100 progression, vocab isolation, unlocking, and reset operations. |
| `LessonDao` / `LessonAnswerDao` | `app/src/main/java/com/example/data/local/LessonDao.kt` | Queries/updates lessons, prunes 100-answer history, and resets lesson/global progress. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Vocabulary drills answered correctly/incorrectly | `vocabLearnedPercent` updates, but `lesson_answers` and rolling sentence `masteryScore` are never modified. |
| Locked lesson card tapped | Navigation is blocked and an explanatory `Toast` instructs the learner to score `4.5` in the prior lesson. |
| Narrow screen width (`<= 320dp`) in `TrainerSettingsSheet` | Input mode and `AccentPalette` `FilterChip` groups wrap across rows via `FlowRow` without clipping chip labels. |
| Reset lesson or global progress confirmed | Progress counters, rolling windows, and SRS states reset to defaults while curriculum rows remain intact (`Lesson 1` unlocked, `2..N` locked on global reset). |

## Dependencies

- Jetpack Compose Material 3 (`ModalBottomSheet`, `FlowRow`, `TabRow`).
- Room (`AppDatabase` v6) and Android `SharedPreferences`.

## Cross-references

- `Docs/prd/curriculum-progression.md` — the requirements this specification implements.
- `Docs/tests/curriculum-progression.md` — the test cases that verify this design.
- `Docs/psd/curriculum-import.md` — imported lesson initialization.
- [[overview]] — high-level MVVM architecture.

## Sources

- `app/src/main/java/com/example/MainActivity.kt` — `Screen` sealed interface and `AppNavigation`.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — ViewModel state flows, settings mutations, and reset actions.
- `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` — `SharedPreferences`-backed settings store.
- `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` — 4-tab dashboard and `TrainerSettingsSheet`.
- `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` — lesson detail screen with `vocabLearnedPercent` badge, pronunciation shortcut, and lesson reset.
- `app/src/main/java/com/example/data/local/AppDatabase.kt` — Room v6 schema definition.
- `app/src/main/java/com/example/data/local/LessonDao.kt` — lesson queries, grade updates, and resets.
- `app/src/main/java/com/example/data/local/LessonAnswerDao.kt` — rolling 100-answer pruning.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — `ensureInitialDataLoaded`, progression gates, and reset transactions.
- `app/src/main/java/com/example/data/initial/InitialCurriculumData.kt` — 16-lesson curriculum seed data.
- `Docs/prd/curriculum-progression.md` — requirements this specification implements.
- `Docs/tests/curriculum-progression.md` — test cases.
