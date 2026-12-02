# Dual-Audio & TTS Pronunciation Playback — Product Specification

> Dual-path audio engine in `AudioController` combining Android `MediaPlayer` for custom URIs with locale-aware `TextToSpeech` fallback, preference-gated auto-speech (`speakSelectedWordsEnabled`, `speakFullSentenceEnabled`), and pre-listen `stop()` coordination with `SpeechRecognizerController`.

Last updated: 2026-12-01

## Overview

Implements `Docs/prd/dual-audio-playback.md` via `AudioController`, owned by `LanguageLearnerViewModel`, governed by user toggles in `TrainerSettingsRepository`, and stopped cleanly prior to microphone capture in `SpeechRecognizerController` (`SpeechRecognitionHelper.kt`).

## Architecture

- **Playback Engine:** `AudioController` implements `TextToSpeech.OnInitListener`, manages a single `MediaPlayer?` and `TextToSpeech?`, and falls back `sr_RS -> hr_HR -> default` when Serbian voice data is unavailable.
- **Settings Gating:** Compose screens read `trainerSettings` (`speakSelectedWordsEnabled`, `speakFullSentenceEnabled`) from `LanguageLearnerViewModel` before triggering tile or sentence-validation audio.
- **Mic Handoff:** `SpeechRecognizerController.startListening` invokes `onStopAudio()` -> `viewModel.audioController.stop()` synchronously before starting `SpeechRecognizer` capture.

## Data flow

1. Screens call `viewModel.playAudio(text, audioUri, isTargetLanguage)` when manual speaker icons are tapped, when word tiles are selected (if `speakSelectedWordsEnabled`), or on check feedback (if `speakFullSentenceEnabled`).
2. `AudioController.speak` prioritizes valid `audioUri` playback via `MediaPlayer` before falling back to `TextToSpeech.speak(..., QUEUE_FLUSH, ...)`.
3. In `SPEECH` mode (`SentencePracticeScreen`, `ExamScreen`), tapping the mic calls `SpeechRecognizerController.startListening`, which executes `audioController.stop()` first to prevent TTS echo capture.

## Components

| Component | File | Responsibility |
|---|---|---|
| `AudioController` | `app/src/main/java/com/example/audio/AudioController.kt` | Initializes TTS (`onInit`), plays custom audio URIs via `MediaPlayer`, applies locale fallbacks, and supports `stop()` / `release()`. |
| `SpeechRecognizerController` | `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` | Invokes `onStopAudio()` (`AudioController.stop()`) before activating microphone listening. |
| `TrainerSettingsRepository` | `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` | Stores `speakSelectedWordsEnabled` and `speakFullSentenceEnabled` toggles. |
| `LanguageLearnerViewModel` | `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` | Exposes `playAudio`, `audioController`, and `trainerSettings`. |

## Edge cases & failure handling

| Failure mode | Expected behaviour |
|---|---|
| `audioUri` missing, blank, or invalid | Falls back transparently to locale-aware `TextToSpeech`. |
| User disables word or full-sentence speech in Settings | Auto-playback skips during tile taps or checks while manual speaker icons remain functional. |
| TTS speaking when learner taps Microphone (`SPEECH` mode) | `AudioController.stop()` halts active `MediaPlayer` and `TextToSpeech` before capture begins. |

## Dependencies

- Android `android.speech.tts.TextToSpeech` and `android.media.MediaPlayer`.

## Cross-references

- `Docs/prd/dual-audio-playback.md` — the requirements this specification implements.
- `Docs/tests/dual-audio-playback.md` — the test cases that verify this design.
- `Docs/psd/pronunciation-mode.md` — offline speech recognition and mic handoff details.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/audio/AudioController.kt` — dual-audio and TTS implementation.
- `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` — `onStopAudio` coordination hook.
- `app/src/main/java/com/example/data/settings/TrainerSettingsRepository.kt` — speech preference flags.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `playAudio` and lifecycle release.
- `Docs/prd/dual-audio-playback.md` — requirements this specification implements.
- `Docs/tests/dual-audio-playback.md` — test cases.
