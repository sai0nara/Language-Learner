# Vocabulary Trainer & Lesson Dictionary ("Новые слова" / "Словарь") — Product Requirements

> Polyglot (`com.axidep`) lexical trainer and browsable lesson dictionary with `15`-word active batches, contextual phrase prompts, Word Card error review, and a `0–5` per-word point ladder (`+1` correct, `-2` mistake/peek penalty).

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` implements both the interactive `"Новые слова"` trainer and the browsable `"Словарь урока"` reference dictionary modeled on AxiomRun / Axidep's Polyglot apps (`com.axidep.polyglotgerman.lite` and `com.axidep.wordbook`). Each lesson bundles the exact thematic and grammatical vocabulary (pronouns, verbs and irregular stems, modal verbs, prepositions, nouns, time/place parameters) used by its endless sentence generator (`Docs/prd/sentence-practice.md`). Learners can inspect the full lesson dictionary at any time or drill active `15`-word batches in sentence context using the `0–5` point ladder (`+1` correct up to `4` in primary study, `-2` mistake or Word Card peek penalty, and `5th` point awarded via `1d -> 2d -> 7d` verification in `Docs/prd/spaced-repetition.md`).

## Goals / Non-goals

**Goals**

- Provide two segmented views inside `"Новые слова"`: **`Тренировка` (Active Batch Trainer)** and **`Словарь` (Browsable Lesson Dictionary)** displaying every word in the lesson with its `0–5` point indicator, part of speech, translation, Latin example sentence, and one-tap audio button.
- Maintain a rolling active batch of at most `15` unlearned words (`points < 4` or due verification items) per training session, pulling the next `UNSEEN` word (`points == 0`) whenever an active word reaches `4` points.
- Score each lexical entry (`VocabItemEntity`) on the `0–5` Polyglot point scale (`+1` correct, `-2` wrong or Word Card peek, clamped to `[0, 4]` during initial study).
- Present an explicit **Word Card** on first exposure (`exposures == 0`) and whenever a learner makes a mistake or taps `"Карточка слова"`, while tracking distinct inflected word forms independently.

**Non-goals**

- Feeding vocabulary drill answers into `LessonAnswerDao` or the lesson's `4.5 / 5.0` sentence unlock score.
- Latency-based FSRS v5 implicit timers or manual `Again / Hard / Good / Easy` self-grading buttons.

## User stories

- As a learner starting a lesson, I want to switch between browsing the complete `"Словарь урока"` list (with audio and `0–5` mastery badges per word) and running the `"Тренировка"` quiz so I can preview unfamiliar verbs and pronouns that will appear in sentence building.
- As a learner in `"Тренировка"`, I want manageable `15`-word batches in sentence context where each right answer adds `+1` point and each mistake deducts `-2` points and opens the Word Card so guessing cannot mark a word as learned.
- As a learner, I want the Lesson Detail `"Новые слова"` badge to reflect my actual `0%–100%` vocabulary progress for that lesson.

## Functional requirements

- **FR-1 (Segmented `Тренировка` / `Словарь` Views):**
  - Top bar displays Back button, `"Lesson <orderIndex> • Новые слова"`, and a two-tab selector: `Тренировка` (default) and `Словарь`.
  - **`Словарь` View:** Renders a scrollable list of all `VocabItemEntity` rows in the lesson (`targetWordLatin`, `partOfSpeech`, `sourceTranslation`, `exampleSentence`, `<points>/5` status pill, and `VolumeUp` audio button) with an optional search/filter bar when a custom deck exceeds `20` words. Browsing `Словарь` outside an active quiz prompt does not deduct points.
- **FR-2 (15-Word Active Batch & Queue Replenishment in `Тренировка`):**
  - Construct the active `drillQueue` with a maximum batch size of `15` items: prioritize due verification words (`state in {VERIFYING_1D, VERIFYING_2D, VERIFYING_7D} && dueAt <= now`), then `LEARNING` words (`points in 1..3`), then `UNSEEN` words (`points == 0`).
  - Whenever an item reaches `points == 4` (`VERIFYING_1D`), remove it from the immediate session batch and pull the next `UNSEEN` word from the lesson so active batch size stays `<= 15`.
  - Never present the identical `VocabItemEntity` twice consecutively unless `1` item remains in the active batch.
- **FR-3 (Contextual Prompt Layout & Word Card Introduction/Peek):**
  - Quiz card displays current word's point badge (`<points> / 5`), `"Карточка слова"` peek icon, `VolumeUp` button, prominent `targetWordLatin` (falling back to `targetWord`), `partOfSpeech`, contextual Latin Serbian `exampleSentence`, and a `2x2` grid of `4` distinct Russian translation options (`sourceTranslation` + `3` same-POS Russian distractors from `distractorsJson`).
  - When a word with `exposures == 0` enters the quiz for the first time, present its **Word Card** (`targetWordLatin`, `partOfSpeech`, `sourceTranslation`, `exampleSentence`, audio playback, and `"Дальше"` button) before queuing its first multiple-choice question (`exposures = 1`, `points = 0`).
  - Tapping `"Карточка слова"` mid-prompt opens the Word Card and applies the **`-2` point penalty** (`points = max(0, points - 2)`), resetting any `VERIFYING_*` state back to `LEARNING`.
- **FR-4 (`+1` / `-2` Point Ladder & Configurable Auto-Advance):**
  - **Correct Option Tapped (unassisted):** Highlights card in Success Emerald (`#10B981`) with `40ms` haptic pulse; updates `points = min(4, points + 1)` in primary study (transitioning `3 -> 4` to `VERIFYING_1D` with `dueAt = now + 24h`) or advances verification stage (`Docs/prd/spaced-repetition.md`); transitions after `500ms` when `autoAdvanceEnabled == true` (or waits for `"Дальше"` when `autoAdvanceEnabled == false`).
  - **Incorrect Option Tapped:** Highlights selected option in Error Coral (`#EF4444`) with lateral shake and correct option in Success Emerald (`#10B981`) with `120ms` vibration; applies **`-2` point penalty** (`points = max(0, points - 2)`), resets `state = LEARNING` and `verificationStage = 0`, opens the **Word Card** with correct sentence/word audio, and re-queues the word `3`–`5` slots later in the active batch.
- **FR-5 (Lesson Vocabulary Percentage & States):**
  - Track each `VocabItemEntity` (including distinct inflected forms) as an independent `0–5` point unit.
  - Compute `vocabLearnedPercent = round((sum(points for word in lesson) / (lessonVocabCount * 5.0)) * 100)` (`0%` when `lessonVocabCount == 0`, `80%` when all words reach `4/5` and await verification, `100%` when all words reach `5/5`).
  - Render explicit Empty state (`0` words in custom lesson) and Batch Complete state (when all lesson words have `points >= 4` and `0` items are due, offering `"Открыть словарь"` or `"Свободное повторение"`).

## Non-functional requirements

- **Offline-first persistence:** All `VocabItemEntity` rows, `0–5` word points, exposure counts, and verification timestamps persist locally in Room (`vocab_items` and `srs_reviews` tables).
- **Ergonomics:** All `4` option cards (`height >= 64dp`), `Тренировка` / `Словарь` tabs, and Word Card controls enforce `>= 48dp x 48dp` touch targets.

## Acceptance criteria

- **AC-1 (`Словарь` Non-Penalized Browsing vs Mid-Quiz Peek):** Given a word has `points = 3`, when the learner switches to the `Словарь` tab and plays its audio, `points` remains `3`; when the learner is on an active quiz prompt in `Тренировка` and taps `"Карточка слова"`, `points` becomes `1` (`3 - 2`).
- **AC-2 (15-Word Batch Cap):** Given a lesson with `30` `UNSEEN` words, when `Тренировка` starts, `drillQueue` loads `15` words and pulls word `#16` only when one of the initial `15` reaches `4` points.
- **AC-3 (`+1` / `-2` Point Bounds):** Unassisted correct answers advance `0 -> 1 -> 2 -> 3 -> 4` (`VERIFYING_1D`); mistakes deduct `-2` clamped at `0` (`1 -> 0`, `3 -> 1`) and open the Word Card.

Further specification and verification scenarios live in `Docs/psd/vocab-drills.md` and `Docs/tests/vocab-drills.md`.

## Out of scope

- Image flashcards or network dictionary APIs.

## Cross-references

- `Docs/psd/vocab-drills.md` — the specification that implements these requirements.
- `Docs/tests/vocab-drills.md` — the test cases that verify them.
- `Docs/prd/spaced-repetition.md` — `1d -> 2d -> 7d` verification schedule awarding the `5th` point.
- `Docs/prd/curriculum-progression.md` — `"Новые слова"` percentage badge and `autoAdvanceEnabled` setting.
- [[ui-layer]] — UI layer overview.

## Sources

- `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` — vocabulary trainer UI, dictionary view, and queue management.
- `app/src/main/java/com/example/data/local/VocabDao.kt` — Room DAO for vocabulary items.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — vocabulary progress and verification persistence.
- `Docs/psd/vocab-drills.md` — product specification.
- `Docs/tests/vocab-drills.md` — test cases.
