# Endless Sentence Construction Practice — Product Specification

> Combinatorial `LessonParadigmGenerator` synthesis paired with a stateful endless trainer in `SentencePracticeScreen` supporting `"Ой, ошибся"` undo, `autoCheckEnabled`/`autoAdvanceEnabled`, `TILES | KEYBOARD | SPEECH` modes, and contextual `GrammarQuickHintSheet`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/sentence-practice.md` by combining stored `SentenceEntity` examples with dynamic paradigm synthesis (`LessonParadigmGenerator`), exposing unified multi-mode sentence practice (`TILES`, `KEYBOARD`, `SPEECH`), and persisting first-attempt rolling-100 mastery and 3x3 matrix heatmap telemetry.

## Architecture

- **Generator:** `LessonParadigmGenerator` parses `LessonEntity.paradigmJson` (`LessonParadigmSpec`) and synthesizes distinct Affirmative, Negative, and Interrogative prompts across `PAST`, `PRESENT`, and `FUTURE` forms with distractor pools and no adjacent duplicate prompts (`nextPrompt`).
- **Presentation:** `SentencePracticeScreen` observes `activeSentences`, `activeLesson`, `activeGrammar`, `weakFilterCoords`, and `trainerSettings` from `LanguageLearnerViewModel`.
- **Hint Overlay:** `GrammarQuickHintSheet` (defined in `GrammarMatrixScreen.kt`) renders an in-place 3x3 modal sheet pre-selected to the active sentence's `(matrixTense, matrixForm)`.

## Data flow

1. Upon entering `SentencePracticeScreen`, `LessonParadigmGenerator.generateDistinctSentences` merges `SentenceDao` rows with combinatorial paradigm permutations, optionally filtered by `weakFilterCoords`.
2. In `TILES` mode, tokens are cleaned (`cleanToken`), shuffled with distractors, and placed into the assembly bay. Tapping `"Ой, ошибся"` (`undo_last_word_button`) prior to evaluation pops the last placed token back into the pool cleanly.
3. Validation runs automatically on final token placement when `autoCheckEnabled == true` (or via `"Проверить ответ"` when `false`). Incorrect attempts mark `grammarOpenedMidAttempt`/mistake bias without re-inserting duplicates; first-attempt evaluation invokes `viewModel.recordImplicitSentenceAttempt` and `viewModel.recordAnswer`.
4. After validation, when `autoAdvanceEnabled == true` the trainer advances automatically after a brief feedback delay (`1200ms` on success / `2000ms` on error reveal); when `false`, `"Дальше"` triggers manual progression.
5. In `KEYBOARD` or `SPEECH` modes, `SpeechRecognitionHelper.normalizeTokens` compares transliterated Latin tokens against the target sequence.

## Components

| Component | File | Responsibility |
|---|---|---|
| `LessonParadigmGenerator` | `app/src/main/java/com/example/data/generator/LessonParadigmGenerator.kt` | Parses `paradigmJson` specs and generates distinct multi-tense prompts with distractors and prompt sequencing. |
| `SentencePracticeScreen` | `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` | Renders prompt, tile/keyboard/speech inputs, `"Ой, ошибся"`, `"Дальше"`, audio toggles, and inline `?` grammar hint sheet. |
| `GrammarQuickHintSheet` | `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` | Modal 3x3 matrix reference sheet pre-focused on the active coordinate without leaving the exercise. |
| `SentenceDao` | `app/src/main/java/com/example/data/local/SentenceDao.kt` | Queries and stores `SentenceEntity` rows per lesson. |
| `LanguageLearnerViewModel` | `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` | Manages lesson observers (`lessonObserverJobs`), `trainerSettings`, and recording of sentence attempts. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| `paradigmJson` missing or malformed | Falls back to stored `SentenceDao` rows safely without crashing. |
| User taps `"Ой, ошибся"` after evaluation or on empty tray | Button is disabled once evaluated or when tray is empty; pre-check undo leaves scoring unaffected. |
| `weakFilterCoords` yields empty pool | Clearable weak-cell filter state returns cleanly or shows empty-state back navigation. |
| Unicode Cyrillic/punctuation variation in tokens | `cleanToken` and `SpeechRecognitionHelper.normalizeTokens` strip punctuation and transliterate Cyrillic to Vukova-Gajeva Latin. |

## Dependencies

- Jetpack Compose Material 3 (`FlowRow`, `ModalBottomSheet`).
- Moshi Kotlin codegen for `LessonParadigmSpec` and token arrays.

## Cross-references

- `Docs/prd/sentence-practice.md` — the requirements this specification implements.
- `Docs/tests/sentence-practice.md` — the test cases that verify this design.
- `Docs/psd/pronunciation-mode.md` — `SPEECH` oral input pipeline integrated into this screen.
- [[ui-layer]] — UI layer overview.

## Sources

- `app/src/main/java/com/example/data/generator/LessonParadigmGenerator.kt` — combinatorial sentence generation and token normalization.
- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — endless multi-mode sentence trainer screen.
- `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` — `GrammarQuickHintSheet` modal overlay.
- `app/src/main/java/com/example/data/local/SentenceDao.kt` — sentence persistence queries.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `activeSentences`, settings, and attempt recording.
- `Docs/prd/sentence-practice.md` — requirements this specification implements.
- `Docs/tests/sentence-practice.md` — test cases.
