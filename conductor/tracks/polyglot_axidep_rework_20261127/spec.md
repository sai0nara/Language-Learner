# Track Specification: Implement Redeveloped Polyglot (`com.axidep`) PRD Logic

## Overview
Implement the redeveloped Polyglot (`com.axidep` / Dmitry Petrov method) product requirements across `Docs/prd/*.md`: strict `4.5 / 5.0` rolling-100 sentence progression with decoupled vocabulary progress, persistent Axidep trainer settings, endless dictionary-backed sentence synthesis with `"Ой, ошибся"` undo and configurable auto-check / auto-advance, context-synchronized `3x3` grammar matrix Quick Hint sheets, pure Polyglot Words `0–5` point vocabulary batches (`15` active words, `+1 / -2` points, Word Card error reveal, browsable `Словарь`, and `1d -> 2d -> 7d` delayed verification replacing FSRS v5), multi-lesson `Экзамен` (`ExamScreen`), and offline `Произношение` (`SpeechRecognizer` oral mode).

## Functional Requirements
1. **Room Schema, Settings Persistence & Importer (`AppDatabase`, `Entities.kt`, `TrainerSettingsRepository`, `CurriculumImporter`):**
   - Bump `AppDatabase` version with `fallbackToDestructiveMigration()`.
   - Evolve `LessonEntity` (`vocabLearnedPercent` / `paradigmJson`), evolve `SrsReviewEntity` to the Polyglot Words `0–5` point schema (`points: Int` `0..5`, `exposures: Int`, `verificationStage: Int` `0..4`, `state`: `UNSEEN | LEARNING | VERIFYING_1D | VERIFYING_2D | VERIFYING_7D | LEARNED`, `dueAt: Long`, `lastReviewedAt: Long?`), and add `ExamSessionEntity` + `ExamDao` (`exam_sessions`).
   - Create `TrainerSettingsRepository` backed by Android `SharedPreferences` exposing `StateFlow<TrainerSettings>` (`autoCheckEnabled = true`, `autoAdvanceEnabled = true`, `inputDifficultyMode = TILES | KEYBOARD | SPEECH`, `speakSelectedWordsEnabled = true`, `speakFullSentenceEnabled = true`, `isDarkTheme = true`, `accentPalette = SLATE_INDIGO | OCEAN_BLUE | EMERALD | AMBER`).
   - Update `CurriculumImporter` and `CurriculumRepository.importCurriculum` to seed imported vocabulary at `points = 0`, `state = "UNSEEN"`, initialize imported lessons at `masteryScore = 0f` (`idx == 0` unlocked), and parse optional JSON `paradigm` slot tables.
2. **Classic Polyglot `4.5 / 5.0` Progression, Hub & Reset (`CurriculumRepository`, `CurriculumScreen`, `LessonDetailScreen`):**
   - Enforce `masteryScore = (correctCountInLast100 / 100f) * 5.0f` strictly on unassisted Sentence Practice submissions (`LessonAnswerDao`), unlocking Lesson `N+1` permanently and setting `isCompleted = true` iff `masteryScore >= 4.5f` (`>= 90/100`). Remove the `>= 70%` / 5-sample unlock shortcut and 4-condition FSRS `MASTERED` gate.
   - Isolate vocabulary drills and Exam Mode from `lesson_answers`; compute `vocabLearnedPercent = round((sum(points) / (lessonVocabCount * 5.0)) * 100)` for the `"Новые слова"` badge on `LessonDetailScreen`.
   - Expand `CurriculumScreen` `TabRow` to 4 tabs (`Уроки`, `Повторение`, `Экзамен`, `Импорт`) plus a Top-Bar `settings_button` opening the Trainer Settings sheet (including `"Сбросить весь прогресс обучения"`), and add `"Сбросить прогресс урока"` (with confirmation dialog) to `LessonDetailScreen`.
3. **Endless Sentence Trainer, `"Ой, ошибся"` Undo, Auto-Check/Advance & Context-Synced `3x3` Hints (`SentencePracticeScreen`, `LessonParadigmGenerator`, `GrammarMatrixScreen`):**
   - Implement `LessonParadigmGenerator` across all 16 lessons (`InitialCurriculumData` + custom `paradigmJson`) generating `>= 50` distinct Affirmative, Negative, and Interrogative permutations per lesson with `2–4` disjoint morphological distractors in a continuous endless loop (no 9-sentence stop wall; non-blocking celebration chip when `masteryScore >= 4.5f`).
   - Speak each tapped pool token (`QUEUE_FLUSH`) when `speakSelectedWordsEnabled == true`, speak the full target sentence post-check when `speakFullSentenceEnabled == true`, and add the `"Ой, ошибся"` (`undo_last_word_button`) last-token undo action.
   - Support `autoCheckEnabled` (auto-validates when `placedTokens.size == expectedTokens.size` in `TILES` mode when `true`; requires `"Проверить ответ"` when `false` or in `KEYBOARD` mode) and `autoAdvanceEnabled` (auto-transitions after `1200ms`/`2000ms` when `true`; holds until `"Дальше"` is tapped when `false`).
   - Add `KEYBOARD` mode (`keyboard_answer_input`) and reusable `GrammarQuickHintSheet` pre-selected on `(matrixTense, matrixForm)` when `?` or `"Правило"` is tapped; opening `?` pre-check marks the attempt assisted (`isCorrect = false` in `lesson_answers`).
4. **Polyglot Words `0–5` Point Trainer, Browsable `Словарь` & `1d -> 2d -> 7d` Verification (`SpacedRepetitionAlgorithm`, `VocabDrillScreen`, `SpacedRepetitionScreen`):**
   - Replace FSRS v5 and manual `Again/Hard/Good/Easy` buttons with the deterministic Polyglot Words state machine: `UNSEEN (0) -> LEARNING (0..3) -> VERIFYING_1D (4, +24h) -> VERIFYING_2D (4, +48h) -> VERIFYING_7D (4, +168h) -> LEARNED (5)`.
   - Add segmented `Тренировка` / `Словарь` views in `VocabDrillScreen`: `Словарь` lists all lesson words (`<points>/5`, POS, translation, example, audio) without point penalties; `Тренировка` runs a `<= 15`-word active batch with initial `exposures == 0` Word Card introduction, `+1` unassisted correct gain, and `-2` mistake / Word Card peek penalty (clamped at `0`, demoting `VERIFYING_* -> LEARNING` at `2` points).
   - Update `SpacedRepetitionScreen` (`Повторение`) to run the same contextual `2x2` + Word Card quiz over due `VERIFYING_*` items from unlocked lessons (`dueAt <= now`, oldest first).
5. **Multi-Lesson Exam Mode & Offline Pronunciation Mode (`ExamScreen`, `SpeechRecognitionHelper`, `AudioController`):**
   - Build `ExamScreen` under the `Экзамен` tab: multi-lesson selector for `isUnlocked` lessons, `10 * K` interleaved tasks across all 9 coordinates, `?` hints hidden, `"Ой, ошибся"` + `autoCheckEnabled`/`autoAdvanceEnabled` respected, `0` re-queueing, `ExamSessionEntity` history persistence, and overall + per-lesson `0.0–5.0` breakdown with `"Повторить урок N"` shortcuts for `< 4.5` lessons.
   - Add `AndroidManifest.xml` `RECORD_AUDIO` permission and `SpeechRecognitionHelper` (`SpeechRecognizer`, `EXTRA_PREFER_OFFLINE = true`, `sr-RS` -> `hr-HR` fallback, `AudioController.stop()` handoff, Serbian Cyrillic-to-Latin transliteration + `cleanToken` matching, runtime permission/unavailable fallbacks to `TILES`/`KEYBOARD`, and `ON_STOP` cleanup) integrated as `SPEECH` mode in `SentencePracticeScreen` and `ExamScreen`.
6. **Documentation & Vault Synchronization (`Docs/`, `wiki/`):**
   - Update all 7 existing `Docs/psd/*.md` and `Docs/tests/*.md`, create `Docs/psd/` and `Docs/tests/` for `exam-mode` and `pronunciation-mode`, promote both in `Docs/index.md` (removing `(planned)`), and update `wiki/` pages so `python3 wiki/lint.py` exits `0`.

## Non-Functional Requirements
- Strictly 100% offline execution (`0` network calls, `0` new external Gradle dependencies beyond existing `:app` catalog); `>= 48dp x 48dp` minimum touch targets; `>80%` unit + Robolectric Compose UI test coverage across new and modified modules.

## Acceptance Criteria
- All functional requirements in `Docs/prd/{curriculum-progression,sentence-practice,grammar-matrices,vocab-drills,spaced-repetition,dual-audio-playback,curriculum-import,exam-mode,pronunciation-mode}.md` are implemented and covered by unit, Room DAO/repository, and Robolectric Compose UI tests.
- `./gradlew --no-daemon testDebugUnitTest`, `./gradlew --no-daemon assembleDebug`, and `python3 wiki/lint.py` exit `0` with zero failures.

## Out of Scope
- Cloud account sync, server-side STT/LLM grading, or paid lesson paywalls.
