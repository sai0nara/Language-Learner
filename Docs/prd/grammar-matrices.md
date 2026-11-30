# 3x3 Grammar Matrices & Contextual Hints — Product Requirements

> Interactive Dmitry Petrov 3x3 verb conjugation matrix (`Interrogative (?)`, `Affirmative (+)`, `Negative (-)` × `Past`, `Present`, `Future`) in Latin Serbian with context-synchronized Quick Hint sheets.

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` and `app/src/main/java/com/example/data/model/GrammarMatrix.kt` provide the structural grammar reference (`"Описание урока"`) for each of the `16` Polyglot lessons and power the context-synchronized Quick Hint sheet inside `SentencePracticeScreen`. Every lesson condenses its core verb/enclitic mechanics into a `3x3` table crossing `Interrogative (?)`, `Affirmative (+)`, and `Negative (-)` columns with `Past`, `Present`, and `Future` rows.

## Goals / Non-goals

**Goals**

- Render concise Russian grammatical rules (`GrammarGuideEntity.explanationMarkdown`) paired with an interactive `3x3` verb conjugation table (`ConjugationMatrixData`) using Latin Serbian forms exclusively.
- Pre-select and highlight the exact `(matrixTense × matrixForm)` cell when invoked from an active sentence prompt (`?` Quick Hint button or post-error `"Правило"` action).
- Display pronoun/clitic agreement breakdowns (`ja/ti/on/mi/vi/oni`), structural `formula`, bilingual example pairs, usage `notes`, and one-tap TTS/custom audio playback on cell selection.

**Non-goals**

- In-app WYSIWYG editing of grammar markdown or `3x3` tables (custom grammar guides are authored via JSON import).
- Cyrillic Serbian rendering inside formulas, cells, or examples.

## User stories

- As a learner starting a new lesson, I want to open `"Описание урока"` and inspect all `9` `(Tense × Form)` verb combinations on a single screen before starting sentence drills.
- As a learner who taps `?` or `"Правило"` during Sentence Practice, I want the `3x3` matrix to open with the exact cell required by the current sentence (`e.g., Past × Negative (-)`) already selected and scrolled into view so I can verify the auxiliary/enclitic formula without hunting through text.

## Functional requirements

- **FR-1 (Grammar Guide & Pronoun Reference):**
  - Display lesson `title`, `subtitle`, and `explanationMarkdown` covering the lesson's auxiliary/enclitic placement rule (Serbian Wackernagel second-position enclitics `sam/si/je/smo/ste/su`, `ću/ćeš/će/ćemo/ćete`, `bih/bi/bismo/biste`, negative fused forms `nisam/neću`, and `da + Prezent` constructions).
  - When a lesson has no custom `GrammarGuideEntity` (e.g., CSV/XML imported deck), render a fallback Polyglot `3x3` core Serbian verb table without crashing.
- **FR-2 (3x3 Verb Conjugation Grid):**
  - Deserialize `matrixJson` into `ConjugationMatrixData` (`9` `ConjugationCell` entries) arranged across `3` columns (`Interrogative (?)`, `Affirmative (+)`, `Negative (-)`) and `3` rows (`Past`, `Present`, `Future`).
  - Render all Serbian formulas and cell previews strictly in the Latin alphabet (`exampleSerbianLatin`, falling back to `exampleSerbian` only if `exampleSerbianLatin` is blank).
- **FR-3 (Cell Detail Card & Audio Synthesis):**
  - Tapping any of the `9` cells highlights that cell border and displays `selected_matrix_cell_card` containing `formType • tense`, `formula`, `exampleSerbianLatin`, Russian translation (`exampleRussian`), grammatical `notes`, and a `VolumeUp` icon button invoking `viewModel.playAudio(exampleSerbianLatin, isTargetLanguage = true)`.
- **FR-4 (Context-Synchronized Quick Hint Sheet):**
  - Expose a reusable `GrammarQuickHintSheet(grammarGuide, highlightTense, highlightForm)` modal bottom sheet invoked from `SentencePracticeScreen` (`?` icon pre-check or `"Правило"` button post-error).
  - When `highlightTense` and `highlightForm` are supplied, pre-select the matching `ConjugationCell` on initial render, badge that cell in the `3x3` grid, and display the active sentence's `grammarHint` banner above the cell detail card.
- **FR-5 (Non-Gating Heatmap Color Overlay):**
  - Optionally tint cell corner indicators with the lesson's diagnostic `MatrixCellStatus` (`UNTESTED` `#64748B`, `WEAK` `#EF4444`, `PROFICIENT` `#6366F1`, `MASTERED` `#10B981`) so learners see which structural patterns need extra practice.

## Non-functional requirements

- **Offline-first storage:** All `16` grammar guides and `3x3` JSON matrices reside locally in Room (`grammar_guides` table).
- **Ergonomics:** Each of the `9` matrix cells and audio buttons enforces a minimum `48dp x 48dp` touch target, with horizontal scroll protection on narrow (`<= 360dp`) screens.

## Acceptance criteria

- **AC-1 (9-Cell Latin Rendering):** Given Lesson `1..16` is opened in `GrammarMatrixScreen`, when the `3x3` grid renders, then all `9` `(Tense × Form)` cells display non-blank Latin Serbian formulas/examples with `0` Cyrillic Serbian characters.
- **AC-2 (Context-Synced Pre-Selection):** Given an active sentence with `matrixTense = "FUTURE"` and `matrixForm = "INTERROGATIVE"`, when the learner taps `?` or `"Правило"`, then the Quick Hint sheet opens with the `Future • Interrogative (?)` cell pre-selected and its `formula` and example visible in `selected_matrix_cell_card`.
- **AC-3 (Missing Guide Fallback):** Given an imported XML lesson lacking a `GrammarGuideEntity`, when the learner opens `"Описание урока"`, then `FallbackMatrixTable` renders safely with `0` exceptions.

Further specification and verification scenarios live in `Docs/psd/grammar-matrices.md` and `Docs/tests/grammar-matrices.md`.

## Out of scope

- WebView or network-fetched grammar documentation.

## Cross-references

- `Docs/psd/grammar-matrices.md` — the specification that implements these requirements.
- `Docs/tests/grammar-matrices.md` — the test cases that verify them.
- `Docs/prd/sentence-practice.md` — `?` assisted-attempt rule and `"Правило"` error link.
- `Docs/prd/curriculum-progression.md` — `"Описание урока"` hub entry and diagnostic heatmap.
- [[ui-layer]] — UI layer overview.

## Sources

- `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` — 3x3 matrix UI, fallback table, and cell detail card.
- `app/src/main/java/com/example/data/model/GrammarMatrix.kt` — `ConjugationMatrixData` and `ConjugationCell` models.
- `app/src/main/java/com/example/data/local/GrammarDao.kt` — Room DAO for grammar guides.
- `Docs/psd/grammar-matrices.md` — product specification.
- `Docs/tests/grammar-matrices.md` — test cases.
