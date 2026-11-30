# Curriculum Import & Export — Product Requirements

> Enables self-directed learners to import custom JSON, CSV, and XML curricula offline (including 3x3 matrices and optional combinatorial sentence paradigms) and export sample templates.

Last updated: 2026-11-30

## Overview

Self-directed learners need full control over their study materials without relying on cloud servers. `app/src/main/java/com/example/ui/screens/ImportExportScreen.kt`, `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt`, `app/src/main/java/com/example/data/importer/CurriculumImporter.kt`, and `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` parse custom lessons, Latin-rendered target vocabulary, `3x3` grammar matrices, static sentences, and optional combinatorial paradigm templates from local files or pasted text, seeding imported lessons and words directly into the Polyglot `4.5 / 5.0` lesson gate and `0–5` word point system.

## Goals / Non-goals

**Goals**

- Parse custom curricula in JSON, CSV, and XML formats completely offline while maintaining backward compatibility with existing deck files.
- Provide one-tap sample templates (`JSON`, `CSV`, `XML`) using Latin Serbian target examples and Russian translation distractors.
- Upsert imported lessons (`masteryScore = 0.0f`, first batch lesson `isUnlocked = true`), grammar guides, sentences, optional paradigm slot tables, and vocabulary (`points = 0`, `state = "UNSEEN"`) into Room.
- Allow resetting the local database back to the built-in `16`-lesson Polyglot curriculum.

**Non-goals**

- Cloud-hosted deck marketplaces or mandatory account synchronization.
- Arbitrary file-size or item-count caps below platform memory limits.

## User stories

- As a self-directed learner, I want to import a JSON, CSV, or XML file from device storage or clipboard text so that I can drill custom vocabulary (`15`-word batches, `0–5` points) and sentences (`4.5 / 5.0` progression) offline.
- As a curriculum author, I want JSON lessons to accept both explicit `sentences` arrays and optional `paradigm` verb/pronoun tables so custom lessons can generate `50+` combinatorial Polyglot sentences without listing each permutation by hand.
- As a learner, I want to reset the database back to the built-in `16`-lesson Serbian B1 curriculum in one tap.

## Functional requirements

- **FR-1 (JSON Import Modes & Optional Paradigm Schema):** Support importing JSON root objects (`Map<String, Any>`) in two modes:
  1. **Full `lessons` array mode:** When root key `lessons` is present, parse each lesson object (`id` defaulting to `"lesson_<timestamp>_<index>"`, `title` defaulting to `"Custom Lesson <index+1>"`, `subtitle` defaulting to `""`, `grammarFocus` defaulting to `"General"`, `level` defaulting to `"B1"`, sequential `orderIndex = index + 1`) along with:
     - Nested `vocab`: `targetWord`, `targetWordLatin` (defaulting to `targetWord` when omitted), `sourceTranslation`, `partOfSpeech` defaulting to `"Word"`, `exampleSentence` defaulting to `""`, `distractors` string list (Russian translation distractors), `audioUri`; `id = "vocab_<lessonId>_<vIdx>"`.
     - Optional nested `grammar`: `title` defaulting to lesson `title`, `explanation`, and `matrix` object serialized as `matrixJson` (`"{}"` if absent); `id = "grammar_<lessonId>"`, `summary = subtitle`.
     - Nested `sentences`: `sourceSentence`, `targetSentence`, `targetSentenceLatin` (defaulting to `targetSentence`), `matrixTense` defaulting to `"PRESENT"`, `matrixForm` defaulting to `"AFFIRMATIVE"`, `personGroup` defaulting to `"1SG"`, `tokens` defaulting to space-split `targetSentenceLatin`, `distractors` (disjoint Latin morphological distractors), `hint`, `audioUri`; `id = "sent_<lessonId>_<sIdx>"`.
     - Optional nested `paradigm`: combinatorial slot definitions (`pronouns`, `verbs`, `objects`, `timeMarkers`) persisted on the lesson/grammar entity so `SentencePracticeScreen` (`Docs/prd/sentence-practice.md`) can synthesize paradigm permutations for imported lessons.
     - Return `"Imported <L> lessons, <V> vocab words, and <S> sentences."`.
  2. **Standalone `vocab` array mode:** When `lessons` is absent and root key `vocab` is present, wrap parsed items (`id = "vocab_<defaultLessonId>_<idx>"`) in a synthetic `LessonEntity` (`id = "imported_vocab_<timestamp>"`, `orderIndex = 99`, `title = "Imported Vocabulary"`, `subtitle = "Imported via JSON"`, `grammarFocus = "Vocabulary"`, `level = "Custom"`, `vocabCount = <V>`, `sentenceCount = 0`) and return `"Imported <V> vocabulary items successfully"`.
  3. **Empty / missing keys:** A valid JSON object lacking both `lessons` and `vocab` (`{}`) or having `"lessons": []` returns `"Imported 0 lessons, 0 vocab words, and 0 sentences."` with `0` database writes; a JSON `null` literal returns `"Invalid JSON structure"`.
- **FR-2 (CSV Import & Tokenization):**
  - Filter blank/whitespace-only lines; if `0` lines remain, return `"CSV file is empty"` without modifying Room.
  - Detect delimiter from the first non-blank line (`";"` if present, else `","`) and skip that line as a header iff its lowercased text contains `"target"` or `"serbian"`.
  - Tokenize each row with `"` quote-toggling and trim each column (`0: targetWord`, `1: targetWordLatin`, `2: sourceTranslation`, `3: partOfSpeech = "Word"`, `4: exampleSentence = ""`, `5: audioUri = ""`), skipping rows where `targetWord` is blank.
  - Wrap parsed items (`id = "csv_vocab_<idx>"`) in a synthetic `LessonEntity` (`id = "csv_lesson_<timestamp>"`, `orderIndex = 100`, `title = "Imported CSV Deck"`) and return `"Imported CSV deck with <V> words."`.
- **FR-3 (XML Import):**
  - Parse `<lesson>`, nested `<vocab>` (`target`, `latin`, `translation`, `pos`, `audio`), and nested `<sentence>` (`source`, `target`, `latin`, `tokens`, `distractors`, `hint`, `audio`) elements via `XmlPullParser`, ignoring orphan `<vocab>`/`<sentence>` tags outside `<lesson>` and returning `"Imported XML with <L> lessons, <V> words, <S> sentences."`.
- **FR-4 (Room Upsert, Lesson Unlocking & Polyglot `0–5` Word Point Seeding):**
  - Persist non-empty `ImportResult` entities on `Dispatchers.IO` via `OnConflictStrategy.REPLACE`.
  - Force the first lesson in the imported batch (`idx == 0`) to `isUnlocked = true`, set `idx > 0` lessons to `isUnlocked = false`, and initialize `masteryScore = 0f`, `correctAnswersInLast100 = 0`, `totalAnswersInLast100 = 0`, and `isCompleted = false`.
  - Seed every imported `VocabItemEntity` into `srs_reviews` (`id = v.id`, `lessonId = v.lessonId`, `points = 0`, `exposures = 0`, `verificationStage = 0`, `state = "UNSEEN"`, `dueAt = now`) via `OnConflictStrategy.REPLACE` without duplicate rows.
- **FR-5 (Error Handling, SAF File Picker, Templates & Reset):**
  - Catch malformed JSON/CSV/XML inputs without crashing, returning `"JSON parse error: <localizedMessage>"`, `"CSV parse error: <localizedMessage>"`, or `"XML parse error: <localizedMessage>"` with `0` Room mutations.
  - Auto-detect SAF file format from leading trimmed character (`"<"` -> `"XML"`, `"{"` or `"["` -> `"JSON"`, else `"CSV"`), surface I/O errors in `statusMessage`, copy `JSON`/`CSV`/`XML` templates to clipboard with `Toast.LENGTH_SHORT`, and reset to the built-in `16`-lesson seed dataset when `reset_defaults_button` is tapped.

## Non-functional requirements

- **Offline-first:** All file reading, parsing, and Room transactions execute locally with `0` network calls.
- **Resilience:** Malformed or truncated files never throw unhandled exceptions on the main thread.

## Acceptance criteria

- **AC-1 (Imported Lesson & Word Point Initialization):** Given a valid JSON deck with `2` lessons and `12` vocabulary items, when imported, then Lesson 1 has `isUnlocked = true` and `masteryScore = 0.0f`, Lesson 2 has `isUnlocked = false`, and all `12` `srs_reviews` rows initialize at `points = 0` and `state = "UNSEEN"`.
- **AC-2 (Malformed Input Isolation):** Given existing progress in Room, when the user submits malformed XML or JSON, then an error message is returned and existing lessons, Rolling-100 answers, and word points remain unchanged.

Further specification and verification scenarios live in `Docs/psd/curriculum-import.md` and `Docs/tests/curriculum-import.md`.

## Out of scope

- Remote URL deck downloads or XML/CSV authoring of `3x3` grammar matrices (supported in JSON).

## Cross-references

- `Docs/psd/curriculum-import.md` — the specification that implements these requirements.
- `Docs/tests/curriculum-import.md` — the test cases that verify them.
- `Docs/prd/vocab-drills.md` — `0–5` point ladder consuming seeded `UNSEEN` vocabulary.
- `Docs/prd/sentence-practice.md` — combinatorial paradigm and sentence consumption.
- [[data-layer]] — importer and repository persistence overview.

## Sources

- `app/src/main/java/com/example/data/importer/CurriculumImporter.kt` — JSON, CSV, and XML parsers and sample templates.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — persistence of imported curricula, reset to defaults, and word-point seeding.
- `app/src/main/java/com/example/ui/screens/ImportExportScreen.kt` — import/export UI screen, template actions, reset button, and SAF file picker.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `importData` format routing and `resetToDefaults` orchestration.
- `Docs/psd/curriculum-import.md` — product specification.
- `Docs/tests/curriculum-import.md` — test cases.
