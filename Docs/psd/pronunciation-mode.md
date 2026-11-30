# Offline Pronunciation Mode ("Произношение") — Product Specification

> Android `SpeechRecognizer` lifecycle controller (`SpeechRecognizerController`) and Serbian Vukova-Gajeva Cyrillic-to-Latin hypothesis selector (`SpeechRecognitionHelper`) integrated into `SentencePracticeScreen` and `ExamScreen`.

Last updated: 2026-11-30

## Overview

Implements `Docs/prd/pronunciation-mode.md` using on-device Android `SpeechRecognizer` capture (`InputDifficultyMode.SPEECH`), `RECORD_AUDIO` runtime permission orchestration, pre-listen `AudioController.stop()` handoff, Serbian Cyrillic-to-Latin transliteration across up to `5` recognition hypotheses, and one-tap recovery to `TILES`.

## Architecture

- **Helper & Controller:** `SpeechRecognitionHelper` handles pure Cyrillic-to-Latin mapping (`transliterateSerbianCyrillicToLatin`, `normalizeTokens`, `selectBestHypothesis`, and `mapSpeechError`), while `SpeechRecognizerController` encapsulates `SpeechRecognizer` creation, `RecognizerIntent` (`sr-RS` with offline extra + `hr-HR` fallback on language errors), and lifecycle cleanup.
- **UI Integration:** Both `SentencePracticeScreen` and `ExamScreen` host `mic_record_button`, editable `speech_transcript_input`, permission launcher (`RECORD_AUDIO`), `"Открыть настройки"`, and `"Переключиться на плитки"` (`fallback_to_tiles_button`).
- **Lifecycle Safety:** `DisposableEffect` observes `Lifecycle.Event.ON_STOP` and `onDispose` to call `speechController.destroy()`, releasing the microphone cleanly on backgrounding or navigation.

## Data flow

1. Learner enables `SPEECH` in Settings (`TrainerSettingsRepository`), Exam setup, or via `"Произношение (Речь)"` on `LessonDetailScreen`.
2. Tapping `mic_record_button` checks `Manifest.permission.RECORD_AUDIO`; once granted, `SpeechRecognizerController.startListening` invokes `onStopAudio()` (`viewModel.audioController.stop()`) before creating and starting `SpeechRecognizer`.
3. `onResults` receives `RESULTS_RECOGNITION`; `SpeechRecognitionHelper.selectBestHypothesis` transliterates Serbian Cyrillic (`Љ/љ`, `Њ/њ`, `Џ/џ`, `Ђ/ђ`, `Ћ/ћ`, `Ж/ж`, `Ч/ч`, `Ш/ш`, `Ј/ј`, etc.) to Gajica Latin, inspects the top `5` candidates against `expectedTarget`, and emits the best transcript.
4. `SentencePracticeScreen` and `ExamScreen` evaluate normalized tokens without penalizing non-scoring recognizer timeouts (`ERROR_SPEECH_TIMEOUT` / `ERROR_NO_MATCH` map to `RETRY_NON_PENALTY`).

## Components

| Component | File | Responsibility |
|---|---|---|
| `SpeechRecognitionHelper` & `SpeechRecognizerController` | `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` | Vukova-Gajeva transliteration, top-5 candidate selection, error classification, and recognizer lifecycle management. |
| `SentencePracticeScreen` | `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` | Primary host for `SPEECH` mic controls, permission request, and `TILES` fallback. |
| `ExamScreen` | `app/src/main/java/com/example/ui/screens/ExamScreen.kt` | Supports optional `SPEECH` mode input during multi-lesson exams. |
| `AudioController` | `app/src/main/java/com/example/audio/AudioController.kt` | Stopped via `onStopAudio()` prior to speech capture. |
| `AndroidManifest.xml` | `app/src/main/AndroidManifest.xml` | Declares `<uses-permission android:name="android.permission.RECORD_AUDIO" />`. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| Recognizer returns Serbian Cyrillic hypotheses | `transliterateSerbianCyrillicToLatin` converts output to Latin and `selectBestHypothesis` matches against expected Latin tokens. |
| `ERROR_SPEECH_TIMEOUT` or `ERROR_NO_MATCH` | Classified as `RETRY_NON_PENALTY`; returns UI to `IDLE` with retry hint and writes `0` rows to `lesson_answers`. |
| `ERROR_LANGUAGE_NOT_SUPPORTED` / `UNAVAILABLE` for `sr-RS` once | `SpeechRecognizerController` automatically retries listening with `hr-HR` before reporting `UNAVAILABLE`. |
| `RECORD_AUDIO` denied or device has no `SpeechRecognizer` | Shows `"Открыть настройки"` (when denied) and `fallback_to_tiles_button` switching cleanly to `InputDifficultyMode.TILES`. |
| App backgrounded while listening (`ON_STOP`) | `LifecycleEventObserver` destroys the active `SpeechRecognizer` instance immediately. |

## Dependencies

- Android `android.speech.SpeechRecognizer` / `RecognizerIntent` and `ActivityResultContracts.RequestPermission`.

## Cross-references

- `Docs/prd/pronunciation-mode.md` — the requirements this specification implements.
- `Docs/tests/pronunciation-mode.md` — the test cases that verify this design.
- `Docs/psd/sentence-practice.md` — shared sentence evaluation pipeline.
- `Docs/psd/dual-audio-playback.md` — `AudioController` reference playback and mic handoff.
- [[srs-and-audio]] — audio subsystem overview.

## Sources

- `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` — transliteration, hypothesis selection, error mapping, and recognizer controller.
- `app/src/main/AndroidManifest.xml` — `RECORD_AUDIO` permission declaration.
- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — `SPEECH` UI, permission launcher, and `ON_STOP` lifecycle cleanup.
- `app/src/main/java/com/example/ui/screens/ExamScreen.kt` — `SPEECH` input integration in Exam Mode.
- `app/src/main/java/com/example/audio/AudioController.kt` — playback controller stopped prior to listening.
- `Docs/prd/pronunciation-mode.md` — requirements this specification implements.
- `Docs/tests/pronunciation-mode.md` — test cases.
