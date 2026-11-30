# Data Layer

> Room database, entities, DAOs, combinatorial generators, trainer settings store, initial curriculum seed, XML/CSV/JSON importer, and repository.

Last updated: 2026-11-30

## Persistence & Repository

`AppDatabase` hosts the Room schema (`LessonEntity`, `LessonAnswerEntity`, `VocabItemEntity`, `GrammarGuideEntity`, `SentenceEntity`, `SrsReviewEntity`, and `ExamSessionEntity`) with cascading foreign keys from lessons to child items. `CurriculumRepository` seeds the built-in 16-lesson dataset (`InitialCurriculumData`), enforces strict sentence-only rolling-100 progression (`LessonAnswerDao`), isolates vocabulary drill mastery (`0–5` points and `vocabLearnedPercent`) from lesson unlocking, aggregates 3x3 matrix attempt telemetry under a `Mutex`, exposes single-lesson and global progress reset transactions, and persists multi-lesson exam records via `ExamDao`.

## Generators, Settings & Import

`LessonParadigmGenerator` synthesizes multi-tense, multi-form sentence pools per lesson from `LessonEntity.paradigmJson`, `ExamTaskGenerator` builds `10 * K` interleaved multi-lesson exam queues across all nine `(Tense × Form)` coordinates, `TrainerSettingsRepository` persists user preferences in `SharedPreferences`, and `CurriculumImporter` parses JSON, CSV, and XML payloads cleanly.

## Cross-references

- [[overview]] — high-level MVVM data flow.
- [[srs-and-audio]] — `0–5` point and `1d/2d/7d` verification updates driven by `SpacedRepetitionAlgorithm`.
- [[ui-layer]] — screens consuming repository streams, settings, and generators.
- [[unit-and-ui-tests]] — in-memory Room, generator, settings, and `CurriculumImporter` test coverage.

## Sources

- `app/src/main/java/com/example/data/local/AppDatabase.kt` — Room database definition, schema version, and singleton provider.
- `app/src/main/java/com/example/data/model/Entities.kt` — Room entity schemas and foreign-key relationships.
- `app/src/main/java/com/example/data/local/ExamDao.kt` — DAO queries and inserts for `exam_sessions`.
- `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` — repository operations, progression isolation, and resets.
- `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` — `SharedPreferences` trainer preferences repository.
- `app/src/main/java/com/example/data/generator/LessonParadigmGenerator.kt` — combinatorial sentence synthesizer and token cleaner.
- `app/src/main/java/com/example/data/generator/ExamTaskGenerator.kt` — `10 * K` multi-lesson exam queue generator.
- `app/src/main/java/com/example/data/initial/InitialCurriculumData.kt` — 16-lesson offline seed dataset and paradigm links.
- `app/src/main/java/com/example/data/importer/CurriculumImporter.kt` — JSON, CSV, and XML curriculum parsers.

Back to [[overview]]
