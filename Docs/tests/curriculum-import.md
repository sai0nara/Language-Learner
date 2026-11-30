# Curriculum Import & Export — Test Cases

> Verifies JSON, CSV, and XML curriculum parsing, template generation, error recovery, Room v6 `UNSEEN` `0`-point SRS initialization on import, and `"Сбросить к стандарту B1"` reset behavior.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| Robolectric unit | `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` | JSON, CSV, and XML parsing, templates, quoted CSV fields, orphan XML tags, malformed inputs, and `readStream`. |
| Robolectric QA | `app/src/test/java/com/example/qa/CurriculumImportP0Test.kt` | P0 import persistence, initial `UNSEEN` `0`-point SRS state, first-lesson unlocking, and UI import submission paths. |
| Robolectric QA | `app/src/test/java/com/example/qa/CurriculumImportP1P2Test.kt` | P1/P2 delimiter edge cases, XML edge cases, malformed payloads, and reset-to-defaults flows. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `CurriculumRepository.importCurriculum` unlocking the first lesson and initializing Polyglot SRS rows. |
| Robolectric Compose UI | `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` | `ImportExportScreen` controls display and back navigation. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Full JSON curriculum import | Sample JSON template | Call `CurriculumImporter.parseJson` | Returns lessons, vocab, grammar guides, and sentences. |
| T-2 | Standalone JSON vocab import | JSON with top-level `vocab` array | Call `CurriculumImporter.parseJson` | Wraps vocab items in an `"Imported Vocabulary"` lesson. |
| T-3 | Malformed JSON fallback | Invalid JSON string | Call `CurriculumImporter.parseJson` | Returns empty lists and `JSON parse error:` message. |
| T-4 | Quoted & semicolon CSV import | CSV with quoted commas or `;` delimiter | Call `CurriculumImporter.parseCsv` | Preserves commas inside quotes and splits fields accurately. |
| T-5 | Repository Polyglot v6 import initialization | `ImportResult` with 2 lessons and 1 vocab | Call `repository.importCurriculum` | Lesson 1 unlocked (`vocabLearnedPercent = 0`), Lesson 2 locked, and SRS card initialized to `UNSEEN` (`points = 0`). |

## Manual checks

- Picking a `.json`, `.csv`, or `.xml` file via the system SAF picker on an Android device.

## Cross-references

- `Docs/prd/curriculum-import.md` — the requirements under test.
- `Docs/psd/curriculum-import.md` — the design the cases verify.
- [[unit-and-ui-tests]] — where the test suite is explained.

## Sources

- `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` — importer unit coverage.
- `app/src/test/java/com/example/qa/CurriculumImportP0Test.kt` — P0 import workflow QA tests.
- `app/src/test/java/com/example/qa/CurriculumImportP1P2Test.kt` — P1/P2 edge-case QA tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — repository import coverage.
- `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` — UI coverage for `ImportExportScreen`.
- `Docs/prd/curriculum-import.md` — requirements under test.
- `Docs/psd/curriculum-import.md` — design the cases verify.
