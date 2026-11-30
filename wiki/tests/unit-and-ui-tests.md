# Unit and UI Tests

> JVM, Robolectric, in-memory Room, Compose UI, and physical-device Android instrumented test suites under `app/src/test` and `app/src/androidTest`.

Last updated: 2026-11-30

## Test Stack

All automated unit, persistence, audio/speech, generator, and Robolectric Compose UI tests run offline on the JVM via `./gradlew --no-daemon testDebugUnitTest`, configured in `app/build.gradle.kts` with JDK 25 `--enable-native-access=ALL-UNNAMED`, elevated test heap, and `forkEvery = 1L` for deterministic Room/Compose process isolation across Robolectric SDK suites. End-to-end instrumented tests running against live `MainActivity`, Room, and `SharedPreferences` on Android hardware execute via `./gradlew --no-daemon connectedDebugAndroidTest`.

## Cross-references

- [[data-layer]] — tested via `RoomPersistenceAndRepositoryTest`, `CurriculumImporterTest`, `LessonParadigmGeneratorTest`, and `TrainerSettingsRepositoryTest`.
- [[srs-and-audio]] — tested via `SpacedRepetitionAlgorithmTest`, `DualAudioPlaybackTest`, and `SpeechRecognitionHelperTest`.
- [[ui-layer]] — tested via Compose UI suites (`CurriculumAndImportUiTest`, `SentencePracticeTest`, `VocabDrillTest`, `SpacedRepetitionTest`, `GrammarMatrixTest`, `ExamModeTest`, `CurriculumProgressionTest`, `PolyglotFsrsAndMatrixMasteryTest`, and `PolyglotInstrumentedUiTest`).

## Sources

- `app/build.gradle.kts` — test dependencies, JVM flags, heap limit, and `forkEvery` configuration.
- `app/src/androidTest/java/com/example/ExampleInstrumentedTest.kt` — Android instrumentation context smoke test.
- `app/src/androidTest/java/com/example/PolyglotInstrumentedUiTest.kt` — end-to-end on-device Compose UI suite exercising live `MainActivity` across all Polyglot screens.
- `app/src/test/java/com/example/srs/SpacedRepetitionAlgorithmTest.kt` — `0–5` point ladder, active batch selection, and `1d/2d/7d` verification unit tests.
- `app/src/test/java/com/example/data/settings/TrainerSettingsRepositoryTest.kt` — `SharedPreferences` trainer settings tests.
- `app/src/test/java/com/example/data/generator/LessonParadigmGeneratorTest.kt` — 16-lesson combinatorial sentence generation checks.
- `app/src/test/java/com/example/audio/SpeechRecognitionHelperTest.kt` — Vukova-Gajeva transliteration and `SPEECH` mode UI/unit tests.
- `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` — JSON, CSV, and XML importer tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — Room v6 DAO, progression isolation, and repository tests.
- `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` — Robolectric Compose UI tests for 4-tab `CurriculumScreen`, narrow-screen settings wrap, `LessonDetailScreen`, and `ImportExportScreen`.
- `app/src/test/java/com/example/qa/SentencePracticeTest.kt` — `SentencePracticeScreen` Compose QA suite.
- `app/src/test/java/com/example/qa/VocabDrillTest.kt` — `VocabDrillScreen` `0–5` point QA suite.
- `app/src/test/java/com/example/qa/SpacedRepetitionTest.kt` — `SpacedRepetitionScreen` `1d/2d/7d` verification QA suite.
- `app/src/test/java/com/example/qa/GrammarMatrixTest.kt` — `GrammarMatrixScreen` and `GrammarQuickHintSheet` QA suite.
- `app/src/test/java/com/example/qa/ExamModeTest.kt` — multi-lesson `ExamScreen` and `ExamTaskGenerator` QA suite.

Back to [[overview]]
