# Curriculum Import & Export — Product Specification

> Stateless Moshi/CSV/XmlPullParser parsing in `CurriculumImporter` paired with Room v6 Polyglot initialization (`UNSEEN`, `0` points, `vocabLearnedPercent = 0`) in `CurriculumRepository` and a Compose UI in `ImportExportScreen`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/curriculum-import.md` by separating JSON/CSV/XML parsing (`CurriculumImporter`) from Room v6 persistence (`CurriculumRepository.importCurriculum`, `clearAndResetToDefaults`) and UI workflows (`ImportExportScreen` + `LanguageLearnerViewModel`).

## Architecture

- **Presentation:** `ImportExportScreen` (`Composable`) connected to `LanguageLearnerViewModel.importData` and `resetToDefaults`.
- **Parser:** `CurriculumImporter` parses JSON, CSV (`;` or `,`), and XML into `ImportResult` and supplies copyable sample templates.
- **Persistence:** `CurriculumRepository` writes lessons, vocab items, grammar guides, sentences, and Polyglot SRS seed entries into `AppDatabase` (v6) inside IO context using `OnConflictStrategy.REPLACE`.

## Data flow

1. User chooses a file via SAF (`GetContent`) or pastes JSON/CSV/XML text in `ImportExportScreen` and submits to `LanguageLearnerViewModel.importData`.
2. `CurriculumImporter` parses entities cleanly (skipping malformed lines safely or returning typed error messages).
3. `CurriculumRepository.importCurriculum` sets `idx == 0` in the imported batch to `isUnlocked = true` (subsequent imported lessons locked), resets rolling-100 & vocab mastery fields (`vocabLearnedPercent = 0`, `masteryScore = 0f`), and initializes each `SrsReviewEntity` at `state = "UNSEEN"`, `points = 0`, `exposures = 0`, `verificationStage = 0`, and `dueAt = nowMs`.
4. `"Сбросить к стандарту B1"` invokes `clearAndResetToDefaults()` restoring the 16-lesson `InitialCurriculumData` dataset with `paradigmJson` specs intact.

## Components

| Component | File | Responsibility |
|---|---|---|
| `ImportExportScreen` | `app/src/main/java/com/example/ui/screens/ImportExportScreen.kt` | Format picker, SAF file loader, sample templates, paste input, and reset-to-defaults trigger. |
| `CurriculumImporter` | `app/src/main/java/com/example/data/importer/CurriculumImporter.kt` | Parses JSON, CSV, and XML payloads into `ImportResult` and generates sample templates. |
| `CurriculumRepository` | `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` | Persists imported curriculum and seeds `UNSEEN` `0`-point SRS rows in Room v6. |
| `LanguageLearnerViewModel` | `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` | Dispatches import format routing and resets. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Malformed JSON, CSV, or XML syntax | Returns `ImportResult` with diagnostic error message without modifying Room. |
| Empty or whitespace-only payload | Returns empty count / CSV-empty message and skips Room persistence. |
| Re-importing existing IDs | `OnConflictStrategy.REPLACE` updates rows and resets matching SRS entries to clean `UNSEEN` state without duplicates. |

## Dependencies

- Moshi (`com.squareup.moshi`), Android `XmlPullParser`, and Room (`AppDatabase` v6).

## Cross-references

- `Docs/prd/curriculum-import.md` — the requirements this specification implements.
- `Docs/tests/curriculum-import.md` — the test cases that verify this design.
- [[data-layer]] — data and importer overview.

## Sources

- `app/src/main/java/com/example/data/importer/CurriculumImporter.kt` — parser implementation and sample templates.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — `importCurriculum` and `clearAndResetToDefaults`.
- `app/src/main/java/com/example/ui/screens/ImportExportScreen.kt` — Compose UI for import/export.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `importData` and `resetToDefaults`.
- `app/src/main/java/com/example/data/local/AppDatabase.kt` — Room v6 schema definition.
- `Docs/prd/curriculum-import.md` — requirements this specification implements.
- `Docs/tests/curriculum-import.md` — test cases.
