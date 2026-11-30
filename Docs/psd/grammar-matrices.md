# 3x3 Grammar Matrices & Guides — Product Specification

> Moshi-serialized `ConjugationMatrixData` rendered across full-screen `GrammarMatrixScreen`, Lesson Detail `MatrixHeatmapSection`, and the reusable in-exercise `GrammarQuickHintSheet` modal overlay.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/grammar-matrices.md` by storing a 9-cell `(PAST | PRESENT | FUTURE) × (AFFIRMATIVE | NEGATIVE | INTERROGATIVE)` `ConjugationMatrixData` structure inside `GrammarGuideEntity.matrixJson`, surfacing mastery heatmaps in `LessonDetailScreen`, and embedding `GrammarQuickHintSheet` inside `SentencePracticeScreen`.

## Architecture

- **Model:** `ConjugationMatrixData` and `ConjugationCell` in `GrammarMatrix.kt`, plus per-cell `MatrixCellStat` telemetry stored in `LessonEntity.matrixStatsJson`.
- **Reusable Matrix UI:** `GrammarMatrixScreen.kt` exposes both full-screen `GrammarMatrixScreen` and modal `GrammarQuickHintSheet` with automatic pre-selection of the `(initialTense, initialForm)` coordinate.
- **Remediation Loop:** `LessonDetailScreen` renders `MatrixHeatmapSection` (`MASTERED`, `WEAK`, `UNSEEN` cells) and triggers weak-cell filtered sentence practice (`setWeakCellFilter`).

## Data flow

1. Selecting a lesson loads `activeGrammar` (`GrammarDao.getGrammarGuideForLesson`) and `activeLesson` matrix telemetry (`LessonEntity.matrixStatsJson`).
2. `GrammarMatrixScreen` parses `matrixJson` via Moshi and displays the interactive 3x3 grid and tapped cell detail card with TTS audio playback.
3. During `SentencePracticeScreen`, tapping `?` (`sentence_hint_button`) or `"Правило"` opens `GrammarQuickHintSheet` pre-selected to the current prompt's `(matrixTense, matrixForm)` cell without navigating away or resetting sentence state.
4. On returning to `LessonDetailScreen`, tapping `"Drill Weak Cells"` launches `SentencePracticeScreen` filtered to weak coordinates (`weakFilterCoords`).

## Components

| Component | File | Responsibility |
|---|---|---|
| `GrammarMatrixScreen` & `GrammarQuickHintSheet` | `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` | Renders standalone 3x3 matrix guide and reusable modal quick-hint sheet with pre-selected cell focus. |
| `LessonDetailScreen` | `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` | Renders `MatrixHeatmapSection` and `"Drill Weak Cells"` trigger. |
| `ConjugationMatrixData` / `ConjugationCell` | `app/src/main/java/com/example/data/model/GrammarMatrix.kt` | Serializable 3x3 conjugation matrix models. |
| `GrammarDao` | `app/src/main/java/com/example/data/local/GrammarDao.kt` | Queries and inserts `GrammarGuideEntity` rows per lesson. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| `matrixJson` empty or malformed | Moshi catch falls back safely without crashing; explanation text still renders. |
| `(initialTense, initialForm)` cell absent in custom curriculum | `GrammarQuickHintSheet` falls back cleanly to the first available cell without throwing. |
| `exampleSerbianLatin` blank | Displays `exampleSerbian` transparently. |

## Dependencies

- Moshi Kotlin codegen (`ksp`) and Jetpack Compose Material 3 (`ModalBottomSheet`).

## Cross-references

- `Docs/prd/grammar-matrices.md` — the requirements this specification implements.
- `Docs/tests/grammar-matrices.md` — the test cases that verify this design.
- `Docs/psd/sentence-practice.md` — consumes `GrammarQuickHintSheet` inline.
- [[data-layer]] — data layer overview.

## Sources

- `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` — standalone matrix screen and `GrammarQuickHintSheet`.
- `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` — `MatrixHeatmapSection` and weak-cell drill trigger.
- `app/src/main/java/com/example/data/model/GrammarMatrix.kt` — matrix data models.
- `app/src/main/java/com/example/data/local/GrammarDao.kt` — Room DAO for grammar guides.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — matrix attempt stats aggregation.
- `Docs/prd/grammar-matrices.md` — requirements this specification implements.
- `Docs/tests/grammar-matrices.md` — test cases.
