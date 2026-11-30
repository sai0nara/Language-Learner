# Dual-Audio & TTS Pronunciation Playback — Test Cases

> Verifies `audioUri` persistence across imports, `MediaPlayer`-first with locale fallback TTS (`sr_RS -> hr_HR -> default`), speech preference gating (`speakSelectedWordsEnabled`, `speakFullSentenceEnabled`), and pre-listen `AudioController.stop()` mic handoff.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| Robolectric unit | `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` | Preservation of `audioUri` fields when importing JSON, CSV, and XML curricula. |
| Robolectric QA | `app/src/test/java/com/example/qa/DualAudioPlaybackTest.kt` | `AudioController` custom URI `MediaPlayer` vs TTS fallback, locale fallback (`sr_RS -> hr_HR`), queue flush, `stop()`, and idempotent `release()`. |
| Robolectric Unit | `app/src/test/java/com/example/audio/SpeechRecognitionHelperTest.kt` | Verifies `SpeechRecognizerController.startListening` invokes `onStopAudio()` (`AudioController.stop()`) before recognizer startup. |
| Robolectric Compose UI | `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` | `LanguageLearnerViewModel` + `AudioController` initialization and settings toggles (`setting_speak_words_switch`, `setting_speak_sentence_switch`). |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | `audioUri` parsing in importers | JSON/CSV/XML payloads with `audioUri` / `audio` attributes | Parse via `CurriculumImporter` | `VocabItemEntity.audioUri` and `SentenceEntity.audioUri` are populated. |
| T-2 | Custom `audioUri` vs TTS fallback | `AudioController` initialized | Invoke `speak` with valid file, missing file, and blank URI | Valid file plays via `MediaPlayer`; missing/blank URIs fall back to `TextToSpeech`. |
| T-3 | Pre-listen `AudioController.stop()` handoff | `SPEECH` mode active during TTS playback | Tap `mic_record_button` (`startListening`) | Invokes `AudioController.stop()` synchronously before `SpeechRecognizer.startListening`. |

## Manual checks

- Device playback of Serbian (`sr_RS`) and Russian (`ru_RU`) TTS utterances and custom local `.mp3`/`.wav` `audioUri` files.

## Cross-references

- `Docs/prd/dual-audio-playback.md` — the requirements under test.
- `Docs/psd/dual-audio-playback.md` — the design the cases verify.
- `Docs/tests/pronunciation-mode.md` — `SPEECH` mic-capture integration checks.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/data/importer/CurriculumImporterTest.kt` — importer `audioUri` tests.
- `app/src/test/java/com/example/qa/DualAudioPlaybackTest.kt` — `AudioController` dual-path unit/shadow QA suite.
- `app/src/test/java/com/example/audio/SpeechRecognitionHelperTest.kt` — pre-listen `onStopAudio()` handoff tests.
- `app/src/test/java/com/example/ui/screens/CurriculumAndImportUiTest.kt` — ViewModel speech toggle and Robolectric Compose UI checks.
- `Docs/prd/dual-audio-playback.md` — requirements under test.
- `Docs/psd/dual-audio-playback.md` — design the cases verify.
