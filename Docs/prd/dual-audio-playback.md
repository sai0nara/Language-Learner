# Dual-Audio & TTS Pronunciation Playback — Product Requirements

> Provides custom audio file/URI playback with automatic offline Android Text-to-Speech (TTS) fallback and independent per-word / full-sentence voice settings across all Polyglot trainers.

Last updated: 2026-11-30

## Overview

`app/src/main/java/com/example/audio/AudioController.kt` and `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` power fire-and-forget pronunciation synthesis modeled on Axidep's Polyglot series (`com.axidep.polyglotgerman.lite`). During sentence construction, each tapped word tile is spoken aloud upon selection and the full correct target sentence is read aloud upon completion; learners can toggle automatic per-word reading (`speakSelectedWordsEnabled`) and automatic full-sentence reading (`speakFullSentenceEnabled`) independently in Settings while keeping manual speaker-icon (`VolumeUp`) playback active at all times.

## Goals / Non-goals

**Goals**

- Play custom local audio files (`file://` or raw paths) and Android content/resource URIs (`content://`, `android.resource://`) when attached to a vocabulary or sentence item.
- Automatically fall back to offline Android `TextToSpeech` whenever `audioUri` is `null`, blank, points to a nonexistent file, or throws during `MediaPlayer` setup.
- Voice each tapped word chip in `SentencePracticeScreen` (`QUEUE_FLUSH`) when `speakSelectedWordsEnabled == true`, and voice the complete sentence upon evaluation when `speakFullSentenceEnabled == true`.
- Coordinate `AudioController.stop()` cleanly before microphone capture begins in Oral Pronunciation Mode (`Docs/prd/pronunciation-mode.md`).

**Non-goals**

- Cloud-only neural TTS requiring internet connectivity.
- Audio scrubbing sliders or waveform visualizers on study screens.

## User stories

- As a learner assembling a Serbian sentence tile by tile, I want each tapped word pronounced aloud as I select it and the complete sentence pronounced when validated, matching `com.axidep` Polyglot trainers.
- As a learner studying in a quiet public space without headphones, I want to disable automatic per-word and/or full-sentence voice playback in Settings while still being able to tap the `VolumeUp` icon on a specific word or matrix cell when needed.

## Functional requirements

- **FR-1 (Custom `audioUri` Playback & URI Scheme Handling):**
  - `LanguageLearnerViewModel.playAudio(text: String, audioUri: String? = null, isTargetLanguage: Boolean = true)` delegates to `AudioController.speak(text, audioUri, locale)`.
  - When `!audioUri.isNullOrBlank()`, `AudioController.speak` invokes `playCustomAudio(audioUri)`, which calls `mediaPlayer?.release()` on any active `MediaPlayer`, configures `AudioAttributes` (`CONTENT_TYPE_SPEECH`, `USAGE_MEDIA`), parses `Uri.parse(audioUri)`, and:
    1. When `uri.scheme == null || uri.scheme == "file"`, checks `File(uri.path ?: audioUri).exists()`; if `true`, calls `setDataSource(file.absolutePath)`, `prepare()`, and `start()`, returning `true`; if `false`, returns `false`.
    2. For any other non-null scheme (`content://`, `android.resource://`), calls `setDataSource(context, uri)`, `prepare()`, and `start()`, returning `true`.
  - When `playCustomAudio` returns `true`, `speak` completes without invoking TTS.
- **FR-2 (Offline TTS Fallback & Queue Flushing):**
  - When `audioUri.isNullOrBlank()`, the local file is missing, or `playCustomAudio` catches an `Exception` during `setDataSource`/`prepare`/`start`, `AudioController.speak` falls back to `TextToSpeech`.
  - When `!isTtsReady || tts == null`, `speak` logs `"TTS not ready yet"` and returns as a safe no-op.
  - When TTS is initialized (`onInit(TextToSpeech.SUCCESS)`), `speak` flushes any active utterance via `TextToSpeech.QUEUE_FLUSH` with utterance ID `"Utterance_<timestamp>"` so consecutive tile taps in `SentencePracticeScreen` never stack into a delayed speech backlog.
- **FR-3 (Locale Selection & Fallback Chain):**
  - On `onInit(TextToSpeech.SUCCESS)`, `AudioController.setLanguage` configures `Locale("sr", "RS")`; if `tts.setLanguage` returns `LANG_MISSING_DATA` or `LANG_NOT_SUPPORTED`, it attempts `Locale("hr", "HR")`, and if that also returns `LANG_NOT_SUPPORTED`, falls back to `Locale.getDefault()`.
  - Each `viewModel.playAudio` call maps `isTargetLanguage == true` to `Locale("sr", "RS")` (with the `hr_HR` fallback when `sr_RS` is unsupported) and `isTargetLanguage == false` to `Locale("ru", "RU")`.
- **FR-4 (Automatic vs Manual Trigger Points & Audio Settings):**
  - Automatic per-word tap trigger (`SentencePracticeScreen` pool-chip tap): fires iff `speakSelectedWordsEnabled == true` (default `true`).
  - Automatic full-sentence / card-display trigger (`SentencePracticeScreen` post-evaluation, `VocabDrillScreen` / `SpacedRepetitionScreen` card display): fires iff `speakFullSentenceEnabled == true` (default `true`).
  - Manual `VolumeUp` icon taps across `SentencePracticeScreen`, `VocabDrillScreen`, Word Cards, and `GrammarMatrixScreen` always invoke `playAudio` regardless of the two automatic speech toggles.
- **FR-5 (Lifecycle & Microphone Handoff):**
  - `AudioController.stop()` stops TTS (`tts?.stop()`) and releases any active `MediaPlayer` before `SpeechRecognizer.startListening(...)` begins (`Docs/prd/pronunciation-mode.md`), preventing TTS output from bleeding into speech recognition.
  - `LanguageLearnerViewModel.onCleared()` calls `audioController.release()`, which invokes `stop()`, shuts down `tts`, and sets `tts = null` and `isTtsReady = false` idempotently.

## Non-functional requirements

- **Resilient fire-and-forget execution:** Missing files, uninitialized TTS engines, or missing OS voice packs never throw uncaught exceptions or block drill progression.

## Acceptance criteria

- **AC-1 (Per-Tile Flush & Toggle):** Given `speakSelectedWordsEnabled == true` and TTS is speaking `"ja"`, when the learner taps `"radim"` `200ms` later, then `AudioController.speak` flushes `"ja"` via `QUEUE_FLUSH` and speaks `"radim"`; when `speakSelectedWordsEnabled == false`, tapping `"radim"` places the chip silently.
- **AC-2 (Manual Override When Auto-Speech Disabled):** Given `speakFullSentenceEnabled == false`, when the learner taps the explicit `VolumeUp` button on a vocabulary card or `3x3` matrix cell, then `AudioController.speak` plays audio normally.
- **AC-3 (Missing File Fallback & Post-Release Safety):** Given `audioUri = "file:///nonexistent/clip.mp3"`, `playAudio` falls back to `TextToSpeech` without crashing; after `release()`, `playAudio("radim", null)` logs `"TTS not ready yet"` and exits safely.

Further specification and verification scenarios live in `Docs/psd/dual-audio-playback.md` and `Docs/tests/dual-audio-playback.md`.

## Out of scope

- Asynchronous post-`start()` `MediaPlayer.OnErrorListener` recovery (oral microphone recognition is specified in `Docs/prd/pronunciation-mode.md`).

## Cross-references

- `Docs/psd/dual-audio-playback.md` — the specification that implements these requirements.
- `Docs/tests/dual-audio-playback.md` — the test cases that verify them.
- `Docs/prd/curriculum-progression.md` — persistence of `speakSelectedWordsEnabled` and `speakFullSentenceEnabled`.
- `Docs/prd/sentence-practice.md` — per-tile and full-sentence pronunciation triggers.
- `Docs/prd/pronunciation-mode.md` — offline Speech-to-Text oral mode coordinating with `AudioController.stop()`.
- [[srs-and-audio]] — SRS and audio module overview.

## Sources

- `app/src/main/java/com/example/audio/AudioController.kt` — `MediaPlayer` and `TextToSpeech` controller.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — `playAudio` locale routing, audio toggles, and lifecycle cleanup.
- `Docs/psd/dual-audio-playback.md` — product specification.
- `Docs/tests/dual-audio-playback.md` — test cases.
