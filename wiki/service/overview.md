# Architecture Overview

> What Language Learner is and how study, exam, pronunciation, import, and review flows move through MVVM.

Last updated: 2026-11-30

## System Purpose

Language Learner is an offline-first Android application for self-directed Serbian language study built around the Polyglot (`com.axidep`) pedagogical loop. Learners study the built-in 16-lesson B1 curriculum or import custom curricula (JSON, CSV, XML) across strict rolling-100 sentence progression, endless combinatorial paradigm sentence construction (`TILES`, `KEYBOARD`, and offline `SPEECH`), `0–5` point vocabulary drills (`Тренировка`/`Словарь`), `1d -> 2d -> 7d` spaced verification, 3x3 grammar matrices with in-exercise modal quick hints, and multi-lesson diagnostic exams (`Экзамен`).

## Data Flow

`MainActivity` wires `AppDatabase`, `CurriculumRepository`, `TrainerSettingsRepository`, `AudioController`, and `LanguageLearnerViewModel`. Compose screens observe `StateFlow` streams exposed by the ViewModel and dispatch study answers, exam diagnostics, audio/speech triggers, preference toggles, and reset commands cleanly through repository and DAO layers.

## Cross-references

- [[data-layer]] — local Room persistence, generators, trainer settings, importer, and repository.
- [[srs-and-audio]] — Polyglot `0–5` + `1d/2d/7d` SRS state machine, dual-audio playback, and offline speech recognition.
- [[ui-layer]] — Compose screens, navigation, settings sheet, and Material 3 themes.
- [[unit-and-ui-tests]] — automated unit, Room, and Compose UI test suites.

## Sources

- `app/src/main/java/com/example/MainActivity.kt` — application entry point, theme wiring, and top-level `AppNavigation` back stack.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — central UI state holder and exam/drill orchestrator.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — repository coordinating Room DAOs, progression isolation, and SRS updates.
- `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` — `SharedPreferences`-backed reactive trainer preferences store.

Back to [[overview]]
