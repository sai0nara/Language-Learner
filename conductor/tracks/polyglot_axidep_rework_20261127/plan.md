# Implementation Plan: Implement Redeveloped Polyglot (`com.axidep`) PRD Logic

## Phase 1: Schema Evolution, Trainer Settings & Classic Polyglot Progression [checkpoint: 417723a]
- [x] Task: Evolve Room schema (`AppDatabase` v6), entities, DAOs, and importer seeding (037ce55)
    - [x] Write failing unit and Room persistence tests for `SrsReviewEntity` (`0–5` point fields, `UNSEEN` default), `LessonEntity` (`paradigmJson`), `ExamSessionEntity` / `ExamDao`, and `CurriculumImporter` / `importCurriculum` seeding
    - [x] Implement schema updates in `Entities.kt`, `ExamDao.kt`, `SrsDao.kt`, `LessonDao.kt`, `AppDatabase.kt` (`version = 6`, `fallbackToDestructiveMigration()`), and `CurriculumImporter.kt`
    - [x] Run unit tests and refactor for clarity and >80% coverage
- [x] Task: Implement `TrainerSettingsRepository` and selectable theme accent palettes (f67e080)
    - [x] Write failing unit tests for `TrainerSettingsRepository` (`SharedPreferences` persistence across restarts for `autoCheckEnabled`, `autoAdvanceEnabled`, `inputDifficultyMode`, `speakSelectedWordsEnabled`, `speakFullSentenceEnabled`, `isDarkTheme`, `accentPalette`)
    - [x] Implement `TrainerSettingsRepository` and wire `accentPalette` + `isDarkTheme` into `LanguageLearnerViewModel`, `Theme.kt`, and `MainActivity.kt`
    - [x] Run unit tests and verify >80% coverage
- [x] Task: Enforce strict `4.5 / 5.0` rolling-100 sentence gate, vocab score isolation, and progress reset (3bb83ba)
    - [x] Write failing unit tests in `CurriculumProgressionTest` verifying `90/100` (`4.5`) unlock threshold without `70%` early-unlock shortcuts, assisted-attempt `isCorrect = false` recording, vocab isolation from `lesson_answers`, `vocabLearnedPercent` calculation, and per-lesson / full-course progress reset
    - [x] Implement updated progression, `vocabLearnedPercent`, `resetLessonProgress(lessonId)`, and `resetAllLearningProgress()` in `CurriculumRepository.kt` and `LanguageLearnerViewModel.kt`
    - [x] Run unit tests and refactor
- [x] Task: Conductor - User Manual Verification 'Phase 1: Schema Evolution, Trainer Settings & Classic Polyglot Progression' (Protocol in workflow.md)

## Phase 2: Polyglot Words `0–5` Point Ladder, Browsable `Словарь` & `1d -> 2d -> 7d` Verification [checkpoint: e422e88]
- [x] Task: Replace FSRS v5 in `SpacedRepetitionAlgorithm` with deterministic Polyglot Words state machine (e12716a)
    - [x] Write failing unit tests in `SpacedRepetitionTest` for `UNSEEN -> LEARNING (0..3) -> VERIFYING_1D (4, +24h) -> VERIFYING_2D (4, +48h) -> VERIFYING_7D (4, +168h) -> LEARNED (5)`, `-2` mistake/peek rollback (`4 -> 2`, clamped at `0`), and `<= 15`-word active batch replenishment
    - [x] Implement Polyglot Words state transitions, batch selection, and due-queue ordering in `SpacedRepetitionAlgorithm.kt` and `CurriculumRepository.kt`
    - [x] Run unit tests and verify >80% coverage
- [x] Task: Rebuild `VocabDrillScreen` with `Тренировка` / `Словарь` tabs, Word Cards, and `+1 / -2` scoring (f804567)
    - [x] Write failing Robolectric Compose UI tests in `VocabDrillTest` for non-penalized `Словарь` browsing, `15`-word batch cap, `exposures == 0` Word Card introduction, mid-prompt `"Карточка слова"` `-2` penalty, wrong-answer Word Card reveal, and `autoAdvanceEnabled` (`"Дальше"`) behavior
    - [x] Implement segmented `Тренировка` / `Словарь` UI, Word Card component, `<points>/5` badge, and isolated `recordVocabAttempt` wiring in `VocabDrillScreen.kt`
    - [x] Run Compose UI tests and refactor
- [x] Task: Update `SpacedRepetitionScreen` (`Повторение`) to contextual `2x2` + Word Card verification (c7de029)
    - [x] Write failing Robolectric Compose UI tests verifying due unlocked-lesson `VERIFYING_*` queue ordering, `2x2` verification quiz without manual 4-grade buttons, `-2` rollback on error, and clean-queue summary
    - [x] Implement updated verification quiz flow in `SpacedRepetitionScreen.kt`
    - [x] Run Compose UI tests and refactor
- [x] Task: Conductor - User Manual Verification 'Phase 2: Polyglot Words 0–5 Point Ladder, Browsable Словарь & 1d -> 2d -> 7d Verification' (Protocol in workflow.md)

## Phase 3: Endless Sentence Trainer, `"Ой, ошибся"` Undo, Auto-Check/Advance & Context-Synced `3x3` Hints [checkpoint: 3cb96cc]
- [x] Task: Build `LessonParadigmGenerator` for `50+` combinatorial permutations per lesson (8e0dcb6)
    - [x] Write failing unit tests verifying `>= 50` distinct Affirmative / Negative / Interrogative permutations per lesson across all 16 lessons (and custom `paradigmJson`), non-repeating consecutive prompts, and disjoint morphological distractors
    - [x] Implement `LessonParadigmGenerator.kt` and paradigm definitions in `InitialCurriculumData.kt`
    - [x] Run unit tests and verify >80% coverage
- [x] Task: Extract context-synchronized `GrammarQuickHintSheet` in `GrammarMatrixScreen` (f9312e1)
    - [x] Write failing Robolectric Compose UI tests in `GrammarMatrixTest` verifying `(matrixTense, matrixForm)` cell pre-selection and fallback table safety
    - [x] Implement reusable `GrammarQuickHintSheet` in `GrammarMatrixScreen.kt`
    - [x] Run Compose UI tests and refactor
- [x] Task: Upgrade `SentencePracticeScreen` for endless loop, `"Ой, ошибся"`, auto-check/advance, per-word audio, and `KEYBOARD` mode (c38db8d)
    - [x] Write failing Robolectric Compose UI tests in `SentencePracticeTest` for endless prompt generation, `"Ой, ошибся"` (`undo_last_word_button`), `autoCheckEnabled` (`true` vs `false`), `autoAdvanceEnabled` (`true` vs `"Дальше"`), `speakSelectedWordsEnabled` / `speakFullSentenceEnabled` gating, `?` assisted `0`-credit rule, and `KEYBOARD` input mode
    - [x] Implement upgraded trainer mechanics in `SentencePracticeScreen.kt` and `LanguageLearnerViewModel.kt`
    - [x] Run Compose UI tests and refactor
- [x] Task: Conductor - User Manual Verification 'Phase 3: Endless Sentence Trainer, `"Ой, ошибся"` Undo, Auto-Check/Advance & Context-Synced `3x3` Hints' (Protocol in workflow.md)

## Phase 4: Multi-Lesson Exam Mode (`Экзамен`), Offline Pronunciation Mode (`Произношение`) & Dashboard UI
- [x] Task: Implement `SpeechRecognitionHelper` and `SPEECH` oral input mode (4039df5)
    - [x] Write failing unit and UI tests for Serbian Cyrillic-to-Latin Vukova-Gajeva transliteration, top-5 hypothesis matching, `AudioController.stop()` pre-listen handoff, `ERROR_SPEECH_TIMEOUT` non-penalty, and permission/unavailable fallback to `TILES`
    - [x] Declare `android.permission.RECORD_AUDIO` in `AndroidManifest.xml`, implement `SpeechRecognitionHelper.kt`, and integrate `SPEECH` mode into `SentencePracticeScreen.kt`
    - [x] Run unit and Compose UI tests and verify >80% coverage
- [x] Task: Implement `ExamScreen` (`Экзамен`) and exam history persistence (4bff145)
    - [x] Write failing unit and Robolectric Compose UI tests (`ExamModeTest`) for unlocked-only lesson multi-selection, `10 * K` interleaved task generation, hidden `?` hints, `"Ой, ошибся"` + `autoCheckEnabled`/`autoAdvanceEnabled` support, isolated `ExamSessionEntity` grading, and `"Повторить урок N"` navigation
    - [x] Implement `ExamScreen.kt` and exam session state in `LanguageLearnerViewModel.kt` and `CurriculumRepository.kt`
    - [x] Run unit and Compose UI tests and refactor
- [x] Task: Update `CurriculumScreen` (4 tabs + Trainer Settings sheet) and `LessonDetailScreen` (5f5f395)
    - [x] Write failing Robolectric Compose UI tests in `CurriculumAndImportUiTest` for the 4-tab `TabRow` (`Уроки`, `Повторение`, `Экзамен`, `Импорт`), `settings_button` sheet toggles, `vocabLearnedPercent%` badge, and `"Сбросить прогресс урока"` confirmation dialog
    - [x] Implement UI updates in `CurriculumScreen.kt`, `LessonDetailScreen.kt`, and `MainActivity.kt`
    - [x] Run full `testDebugUnitTest` suite and refactor
- [x] Task: Conductor - User Manual Verification 'Phase 4: Multi-Lesson Exam Mode (`Экзамен`), Offline Pronunciation Mode (`Произношение`) & Dashboard UI' (Protocol in workflow.md)

## Phase 5: Product Documentation (`Docs/psd/`, `Docs/tests/`, `Docs/index.md`) & LLM Wiki Synchronization
- [x] Task: Update `Docs/psd/`, `Docs/tests/`, and `Docs/index.md` for all 9 Polyglot features (f86a579)
    - [x] Update all 7 existing `Docs/psd/*.md` and `Docs/tests/*.md` to match the implemented Polyglot architecture and test suites
    - [x] Create `Docs/psd/exam-mode.md`, `Docs/tests/exam-mode.md`, `Docs/psd/pronunciation-mode.md`, and `Docs/tests/pronunciation-mode.md`, and promote both features in `Docs/index.md`
- [x] Task: Synchronize `wiki/` vault pages and run full verification gates (ee5f383)
    - [x] Update `wiki/service/overview.md`, `wiki/modules/data-layer.md`, `wiki/modules/srs-and-audio.md`, `wiki/modules/ui-layer.md`, and `wiki/tests/unit-and-ui-tests.md` with current citations and dates
    - [x] Execute `./gradlew --no-daemon testDebugUnitTest`, `./gradlew --no-daemon assembleDebug`, `python3 wiki/lint.py`, and `python3 wiki/test_lint.py` confirming zero errors
- [x] Task: Conductor - User Manual Verification 'Phase 5: Product Documentation (`Docs/psd/`, `Docs/tests/`, `Docs/index.md`) & LLM Wiki Synchronization' (Protocol in workflow.md)

## Phase: Review Fixes
- [x] Task: Apply review suggestions b158565
