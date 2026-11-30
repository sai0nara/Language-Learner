# Sentence Construction Practice — Product Requirements

> Endless dictionary-driven Polyglot (`com.axidep`) sentence trainer across Affirmative, Negative, and Interrogative forms with per-word audio, `"Ой, ошибся"` undo, configurable auto-check / auto-advance, context-synced 3x3 hints, and keyboard/voice modes.

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` implements the core sentence-building loop modeled on AxiomRun / Axidep's Polyglot trainer (`com.axidep.polyglotgerman.lite`). Rather than presenting a finite `9`-sentence quiz that stops at a completion wall, the trainer runs as a **self-paced endless generative loop**: it continuously synthesizes fresh Russian prompts in **Affirmative (`+`)**, **Negative (`-`)**, and **Interrogative (`?`)** modalities from the lesson's vocabulary dictionary and `3x3` grammatical paradigm until the learner chooses to exit (or advances to Lesson `N+1` after reaching `4.5 / 5.0` across the rolling-100 window).

## Goals / Non-goals

**Goals**

- Continuously generate randomized sentences across `Affirmative`, `Negative`, and `Interrogative` modalities by combining the lesson's dictionary (`Subject Pronouns × Auxiliaries/Clitics × Verb Inflections × Objects/Time-Place Modifiers`) with curated `SentenceEntity` items (`>= 50` distinct permutations per lesson) in an endless loop with no forced mid-practice summary screen.
- Voice every tapped word aloud during construction (when `speakSelectedWordsEnabled == true`) and voice the complete correct target sentence upon evaluation (when `speakFullSentenceEnabled == true`).
- Provide an explicit **`"Ой, ошибся"` (`"Назад"` / Undo Last Word)** control alongside tap-to-remove on placed chips so mis-taps are reversed in `1` tap.
- Support Axidep's two core pacing toggles in Settings: **Automatic Result Checking** (`autoCheckEnabled`, default `true`) and **Automatic Transition to Next Prompt** (`autoAdvanceEnabled`, default `true`), plus **Advanced Keyboard Mode** (`KEYBOARD`) and **Oral Speech Mode** (`SPEECH`, `Docs/prd/pronunciation-mode.md`).
- Provide a context-synchronized `?` Quick Hint bottom sheet pre-focused on the active sentence's `(matrixTense × matrixForm)` `3x3` cell, recording assisted attempts as `isCorrect = false` (`0` credit toward `4.5`).

**Non-goals**

- Energy bars, heart limits, pop-up ads, or artificial session-length caps.
- Awarding rolling-100 progression points when `?` Quick Hint was opened prior to validation.

## User stories

- As a learner practicing for `5–10` minutes on a commute, I want an endless stream of dynamically generated Affirmative, Negative, and Interrogative sentences drawn from the lesson's dictionary so I never run out of fresh combinations before reaching `4.5 / 5.0`.
- As a learner, when I accidentally tap the wrong word tile, I want to tap `"Ой, ошибся"` to pop the last word back to the pool without restarting the whole sentence.
- As a learner who prefers fast reflex drilling, I want the app to check my sentence automatically as soon as I place the last word and auto-advance to the next prompt—while allowing me to disable **Auto-Check** or **Auto-Advance** in Settings when I want time to inspect my answer before moving on.
- As an advanced learner, I want to switch from word tiles (`TILES`) to manual keyboard entry (`KEYBOARD`) or voice input (`SPEECH`) to practice without on-screen word prompts.

## Functional requirements

- **FR-1 (Endless Dictionary-Backed Generative Loop & Morphological Distractors):**
  - Synthesize prompts continuously by combining the lesson's vocabulary dictionary and paradigm templates across `personGroup` (`1SG`, `2SG`, `3SG`, `1PL`, `2PL`, `3PL`), `matrixTense` (`PAST`, `PRESENT`, `FUTURE`), and `matrixForm` (`AFFIRMATIVE`, `NEGATIVE`, `INTERROGATIVE`), interleaved with stored `SentenceEntity` rows.
  - Consecutive prompts never repeat the identical `sourceSentence` (unless `1` item exists in a custom imported lesson with `0` paradigm templates).
  - The session has no finite "deck exhausted" termination screen: prompts generate continuously until the learner taps the top-left Back arrow (`back_from_sentence_practice`). When `masteryScore` crosses `>= 4.5` for the first time, display a non-blocking celebration banner with an optional `"Перейти к Уроку <N+1>"` action chip while allowing continued practice.
  - Normalize all `tile_pool` and `assembly_bay` tokens via `cleanToken` (lowercase + Unicode punctuation/symbol stripping `[\p{P}\p{S}]`). Include `2`–`4` morphological distractors (competing person endings, auxiliaries/clitics `sam/si/je/smo/ste/su`, `ću/ćeš/će`, `bih/bi/bismo`, or negative markers) strictly disjoint from single-occurrence target tokens.
- **FR-2 (Word Selection, Per-Word Audio & `"Ой, ошибся"` Undo Control):**
  - Tapping a chip in `tile_pool` moves it to the end of `assembly_bay` and, when `speakSelectedWordsEnabled == true`, invokes `viewModel.playAudio(token, isTargetLanguage = true)` (`QUEUE_FLUSH`).
  - Render an explicit **`"Ой, ошибся"` (`undo_last_word_button`)** button enabled whenever `placedTokens.isNotEmpty() && validationResult == null`: tapping `"Ой, ошибся"` removes `placedTokens.last()` and returns it to `tile_pool`. Tapping any placed chip in `assembly_bay` also removes that specific chip.
  - System Back navigation while `placedTokens.isNotEmpty() && validationResult == null` either pops the last placed token or exits cleanly per toolbar Back behavior without recording a wrong answer.
- **FR-3 (Configurable Auto-Check & Explicit `"Проверить"` Validation):**
  - **When `autoCheckEnabled == true` (default) in `TILES` mode:** As soon as `placedTokens.size == expectedTokens.size`, lock the attempt and trigger answer validation on the same UI state update without requiring a separate button tap (leaving `"Ой, ошибся"` available on all preceding `1 .. expectedTokens.size - 1` steps).
  - **When `autoCheckEnabled == false` in `TILES` mode, or whenever `KEYBOARD` mode is active:** Require an explicit tap on `"Проверить ответ"` (`check_answer_button`, or `IME_ACTION_DONE` on the keyboard) to trigger validation, allowing the learner to review or undo even the final word before submitting.
- **FR-4 (Feedback, Full-Sentence Audio & Configurable Auto-Advance / `"Дальше"`):**
  - **Unassisted Correct Answer:** Highlights `assembly_bay` in Success Emerald (`#10B981`), triggers a `50ms` haptic pulse, speaks full `targetSentenceLatin` (when `speakFullSentenceEnabled == true`), and records `isCorrect = true` in `LessonAnswerDao` + `recordMatrixCellAttempt(isCorrect = true)`.
  - **Incorrect Answer:** Highlights `assembly_bay` in Error Coral (`#EF4444`), outlines misplaced tokens in `#EF4444`, reveals `"Правильный ответ: <targetSentenceLatin>"` with a `"Правило"` button opening the synchronized `3x3` matrix cell, speaks the correct `targetSentenceLatin` (when `speakFullSentenceEnabled == true`), triggers a `120ms` vibration, records `isCorrect = false` in `LessonAnswerDao` + `recordMatrixCellAttempt(isCorrect = false)`, and biases the generator toward re-testing that `(matrixTense, matrixForm)` coordinate within the next `3`–`5` prompts.
  - **When `autoAdvanceEnabled == true` (default):** Automatically transitions to the next generated prompt after `1200ms` (on correct) or `2000ms` (on incorrect reveal; tapping `"Правило"` pauses the auto-advance timer until the hint sheet closes).
  - **When `autoAdvanceEnabled == false`:** Holds the evaluated state indefinitely and transforms the primary action button into **`"Дальше"` (`next_sentence_button`)** so the learner advances strictly at their own pace.
- **FR-5 (Advanced Keyboard Mode & Context-Synced `?` Quick Hint):**
  - Switching `inputDifficultyMode` to `KEYBOARD` hides `tile_pool` and `"Ой, ошибся"`, displaying `keyboard_answer_input` (`OutlinedTextField`) validated via whitespace splitting + `cleanToken` normalization.
  - Tapping `?` (`sentence_hint_button`) before validation opens the lesson's `3x3` Verb Matrix bottom sheet pre-selected on `(matrixTense, matrixForm)` (`Docs/prd/grammar-matrices.md`) and sets `isAssistedAttempt = true`; assisted submissions validate and play audio normally while recording `isCorrect = false` in `LessonAnswerDao` (`"Верно (с подсказкой — 0 баллов)"`).
- **FR-6 (Empty & Weak-Cell Remediation States):**
  - If an imported lesson contains `0` sentences and `0` paradigm templates, display an Empty state with a `"Вернуться к уроку"` button.
  - When launched via `"Тренировать слабые ячейки"`, restrict prompt generation strictly to the passed `WEAK` `matrixCoordinate` keys.

## Non-functional requirements

- **Offline-first & Ad-free:** All sentence synthesis, token validation, audio triggers, and rolling-100 updates operate 100% offline with `0` third-party SDKs or network calls.
- **Ergonomics:** Word tiles, `"Ой, ошибся"`, `"Проверить ответ"` / `"Дальше"`, and header icons maintain `>= 48dp x 48dp` touch targets.

## Acceptance criteria

- **AC-1 (Auto-Check Default ON vs OFF):** Given a `4`-word target sentence in `TILES` mode, when `autoCheckEnabled == true` and the learner taps the `4th` word chip, then validation executes immediately without pressing `"Проверить ответ"`; when `autoCheckEnabled == false`, placing the `4th` chip leaves `validationResult == null` until `"Проверить ответ"` is tapped.
- **AC-2 (Auto-Advance Default ON vs OFF):** Given `autoAdvanceEnabled == false`, when an attempt is evaluated (correct or wrong), then the screen remains on the current sentence after `5000ms` and advances only when `"Дальше"` (`next_sentence_button`) is tapped.
- **AC-3 (`"Ой, ошибся"` Last-Token Undo):** Given `placedTokens == ["ja", "ne", "radim"]` with `validationResult == null`, when the learner taps `"Ой, ошибся"`, then `"radim"` returns to `tile_pool` and `placedTokens` becomes `["ja", "ne"]`.
- **AC-4 (Endless Loop Continuity):** Given a lesson with `9` seeded sentences and paradigm templates, when the learner completes `25` consecutive sentences, then prompt `#26` appears seamlessly without a forced session-end screen.
- **AC-5 (Hint Forfeits Rolling-100 Credit):** Given the learner taps `?` before validation and then submits the exact target sequence, then `LessonAnswerDao` records `isCorrect = false` so `masteryScore` cannot be farmed with hints.

Further specification and verification scenarios live in `Docs/psd/sentence-practice.md` and `Docs/tests/sentence-practice.md`.

## Out of scope

- Cloud LLM paraphrase grading (oral microphone input is specified in `Docs/prd/pronunciation-mode.md`).

## Cross-references

- `Docs/psd/sentence-practice.md` — the specification that implements these requirements.
- `Docs/tests/sentence-practice.md` — the test cases that verify them.
- `Docs/prd/curriculum-progression.md` — rolling-100 (`4.5 / 5.0`) progression and trainer settings (`autoCheckEnabled`, `autoAdvanceEnabled`).
- `Docs/prd/grammar-matrices.md` — context-synchronized `3x3` matrix Quick Hint sheet.
- `Docs/prd/dual-audio-playback.md` — per-word and full-sentence audio toggles.
- `Docs/prd/pronunciation-mode.md` — offline Speech-to-Text oral sentence mode (planned).
- [[ui-layer]] — Compose screens overview.

## Sources

- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — sentence assembly UI, token normalization, and evaluation flow.
- `app/src/main/java/com/example/data/local/SentenceDao.kt` — Room DAO for lesson sentences.
- `app/src/main/java/com/example/data/model/Entities.kt` — `SentenceEntity` schema and `matrixCoordinateKey()`.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — answer recording, settings state, and audio dispatch.
- `Docs/psd/sentence-practice.md` — product specification.
- `Docs/tests/sentence-practice.md` — test cases.
