# SRS and Audio

> Polyglot `0–5` point vocabulary progression and `1d -> 2d -> 7d` verification scheduling, dual-audio pronunciation playback, and offline Serbian speech recognition.

Last updated: 2026-11-30

## Spaced Repetition (`srs/`)

`SpacedRepetitionAlgorithm` implements the two-stage Polyglot Words state machine via `markWordIntroduced`, `applyWordAnswer`, `selectActiveVocabBatch`, and `buildVerificationQueue`: contextual recognition training advances `points` `+1` up to `4` before entering `VERIFYING_1D`, then delayed verification steps through `VERIFYING_1D`, `VERIFYING_2D`, `VERIFYING_7D`, and `LEARNED` (`5` points). Mistakes or Word Card peeks apply a `-2` point rollback (clamped `0..4`) back to `LEARNING`.

## Dual Audio & Speech Recognition (`audio/`)

`AudioController` coordinates custom URI `MediaPlayer` playback with locale-aware `TextToSpeech` fallback (`sr_RS`, `hr_HR`, default) and exposes `stop()` for microphone handoff. `SpeechRecognitionHelper` and `SpeechRecognizerController` provide offline Serbian speech recognition (`RECORD_AUDIO` declared in `AndroidManifest.xml`), Vukova-Gajeva Cyrillic-to-Latin transliteration, top-5 hypothesis matching, non-penalty timeout handling, and Croatian fallback.

## Cross-references

- [[data-layer]] — persists `SrsReviewEntity` records via `SrsDao`.
- [[ui-layer]] — `VocabDrillScreen`, `SpacedRepetitionScreen`, `SentencePracticeScreen`, and `ExamScreen` invoke SRS updates and audio/speech controls.
- [[unit-and-ui-tests]] — `SpacedRepetitionAlgorithmTest`, `DualAudioPlaybackTest`, and `SpeechRecognitionHelperTest` coverage.

## Sources

- `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` — Polyglot `0–5` point ladder, `1d/2d/7d` verification transitions, and legacy SM-2 helper.
- `app/src/main/java/com/example/audio/AudioController.kt` — TTS and custom URI audio playback controller.
- `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` — Serbian Cyrillic-to-Latin transliteration and `SpeechRecognizer` lifecycle helper.
- `app/src/main/AndroidManifest.xml` — declares `RECORD_AUDIO` permission for offline speech input.

Back to [[overview]]
