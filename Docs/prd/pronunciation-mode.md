# Offline Pronunciation & Oral Practice ("Произношение") — Product Requirements

> Enables hands-free and spoken translation practice via on-device Android `SpeechRecognizer` with normalized Latin Serbian transcript grading and permission fallbacks.

Last updated: 2026-11-30

## Overview

Modeled on the `"Произношение"` / `"Говорим"` companion trainer in the Polyglot ecosystem, Oral Pronunciation Mode extends `app/src/main/java/com/example/audio/AudioController.kt`, `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt`, and `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` with offline Android `SpeechRecognizer` input. Learners listen to or read a Russian prompt, speak the Serbian translation aloud into the device microphone, and receive token-by-token transcript comparison alongside native/TTS reference playback.

## Goals / Non-goals

**Goals**

- Allow learners to answer Sentence Practice (`Docs/prd/sentence-practice.md`), Exam Mode (`Docs/prd/exam-mode.md`), and dedicated Pronunciation drills by speaking Serbian aloud using Android's on-device `SpeechRecognizer` (`RecognizerIntent.EXTRA_PREFER_OFFLINE = true`).
- Normalize spoken recognition transcripts (case-folding, Unicode punctuation stripping, numeral-to-word normalization, and Cyrillic-to-Latin Serbian transliteration when the OS recognizer emits Cyrillic `српски` text) before comparing against expected Latin tokens.
- Enforce Android platform guardrails: request `android.permission.RECORD_AUDIO` strictly at microphone activation time, stop active TTS/MediaPlayer playback prior to listening, and fall back to `TILES` / `KEYBOARD` input without blocking progress when microphone permission or offline voice packs are unavailable.

**Non-goals**

- Cloud-streamed phoneme acoustic scoring or server-side Whisper/LLM audio uploads.
- Blocking lesson unlocking (`4.5 / 5.0`) for learners in noisy environments or on devices lacking offline Serbian/Croatian STT models.

## User stories

- As a learner practicing spoken fluency, I want to switch Sentence Practice to `"Произношение"` (`SPEECH`) mode and speak `"Ja ću raditi sutra"` into my phone so that I automate real-time oral production without looking at word tiles.
- As a learner whose Android speech engine outputs Serbian in Cyrillic (`"Ја ћу радити сутра"`), I want the app to transliterate the recognized transcript to Latin (`"ja ću raditi sutra"`) automatically so valid spoken Serbian is never marked wrong due to script differences.
- As a learner on a subway or denying microphone permission, I want a one-tap `"Переключить на плитки"` fallback so my study session continues uninterrupted.

## Functional requirements

- **FR-1 (Entry Points & `SPEECH` Input Mode):**
  - Expose `"Произношение"` (`SPEECH`) as a selectable input mode in `SentencePracticeScreen` (`TILES | KEYBOARD | SPEECH`), `ExamScreen` (`Docs/prd/exam-mode.md`), and as an optional `"Произношение"` drill row on `LessonDetailScreen`.
  - Render a `64dp x 64dp` microphone button (`mic_record_button`) with visual states: `IDLE`, `LISTENING` (pulsing ring + live partial transcript preview), `PROCESSING`, and `UNAVAILABLE`.
- **FR-2 (Offline `SpeechRecognizer` Configuration & Audio Handoff):**
  - Before invoking `SpeechRecognizer.startListening(intent)`, call `AudioController.stop()` (`Docs/prd/dual-audio-playback.md`) so active TTS or `MediaPlayer` output never feeds into the microphone.
  - Configure `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` with `EXTRA_LANGUAGE_MODEL = LANGUAGE_MODEL_FREE_FORM`, `EXTRA_PREFER_OFFLINE = true`, `EXTRA_PARTIAL_RESULTS = true`, and `EXTRA_LANGUAGE = "sr-RS"` (falling back to `"hr-HR"` if `SpeechRecognizer` reports `ERROR_LANGUAGE_NOT_SUPPORTED` or `ERROR_LANGUAGE_UNAVAILABLE`).
  - Release `SpeechRecognizer.destroy()` in `onDispose` / `ViewModel.onCleared()` and when the app enters `Lifecycle.Event.ON_STOP` to prevent background microphone retention or battery drain.
- **FR-3 (Cyrillic-to-Latin Transliteration & Transcript Evaluation):**
  - Inspect up to the top `5` recognition hypotheses (`RESULTS_RECOGNITION` list):
    1. Transliterate any Serbian Cyrillic characters (`љ -> lj`, `њ -> nj`, `џ -> dž`, `ћ -> ć`, `ч -> č`, `ш -> š`, `ж -> ž`, `ђ -> đ`, standard Vukova Gajeva mapping) into Latin Serbian.
    2. Normalize both each hypothesis and `targetSentenceLatin` via `cleanToken` (lowercase + `[\p{P}\p{S}]` removal).
    3. Populate the editable recognized-transcript preview box with the best-matching hypothesis; if any of the top `5` hypotheses matches the expected token sequence (`100%` token match), pre-fill that exact normalized match.
  - Learner taps `Check Answer` (or `"Повторить запись"` to re-record before checking) to commit the attempt to `LessonAnswerDao` under the same `4.5 / 5.0` unassisted/assisted rules defined in `Docs/prd/sentence-practice.md`.
- **FR-4 (Permissions, Offline Pack & Error Guardrails):**
  - Request `android.permission.RECORD_AUDIO` via `ActivityResultContracts.RequestPermission` only when the user first selects `SPEECH` mode or taps `mic_record_button`.
  - **Permission Denied / `"Don't ask again"`:** Render an inline banner explaining microphone access is required for oral mode with two buttons: `"Открыть настройки"` (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`) and `"Режим плиток"` (switches back to `TILES`).
  - **Recognizer Unavailable / Offline Error (`!SpeechRecognizer.isRecognitionAvailable(context)`, `ERROR_NETWORK` when offline pack missing, `ERROR_NO_MATCH`, `ERROR_SPEECH_TIMEOUT`):**
    - `ERROR_NO_MATCH` / `ERROR_SPEECH_TIMEOUT`: reset state to `IDLE` with prompt `"Речь не распознана. Нажмите микрофон и повторите"` without recording a wrong answer in `lesson_answers`.
    - Missing offline voice pack / recognizer unavailable: transition microphone state to `UNAVAILABLE`, display instructions to install the offline Serbian/Croatian voice model in Android System Settings, and offer one-tap fallback to `TILES` or `KEYBOARD`.

## Non-functional requirements

- **Privacy & Battery:** Audio capture occurs strictly in foreground while `LISTENING` is active; `0` raw audio files are written to disk or transmitted over the network, and `SpeechRecognizer` is destroyed immediately on `ON_STOP`.
- **Ergonomics:** `mic_record_button` (`64dp x 64dp`) and fallback actions exceed the `48dp x 48dp` minimum touch target.

## Acceptance criteria

- **AC-1 (Cyrillic Recognizer Hypothesis Match):** Given target `"Ja ne znam gde je on."` and Android `SpeechRecognizer` returns `["Ја не знам где је он"]` in Cyrillic, when transliteration and `cleanToken` normalization run, then the transcript normalizes to `["ja", "ne", "znam", "gde", "je", "on"]` and evaluates as `isCorrect = true` upon `Check Answer`.
- **AC-2 (Silence / No-Match Non-Penalty):** Given the learner taps `mic_record_button` and stays silent until `ERROR_SPEECH_TIMEOUT` fires, when the recognizer callback completes, then `lesson_answers` receives `0` new rows and the learner can re-record or switch to `TILES`.
- **AC-3 (Permission Denial Recovery):** Given the learner denies `RECORD_AUDIO` with `"Don't ask again"`, when `SPEECH` mode renders, then `"Открыть настройки"` and `"Режим плиток"` buttons appear with `0` crashes.

## Out of scope

- Phoneme-level accent grading or cloud STT APIs.

## Cross-references

- `Docs/psd/pronunciation-mode.md` — technical design for offline speech recognition and `SPEECH` input mode.
- `Docs/tests/pronunciation-mode.md` — automated test cases covering pronunciation mode.
- `Docs/prd/dual-audio-playback.md` — `AudioController.stop()` coordination and reference TTS output.
- `Docs/prd/sentence-practice.md` — sentence trainer hosting `TILES | KEYBOARD | SPEECH` modes.
- `Docs/prd/exam-mode.md` — optional `SPEECH` input during multi-lesson exams.
- [[srs-and-audio]] — audio subsystem overview.

## Sources

- `app/src/main/java/com/example/audio/SpeechRecognitionHelper.kt` — Vukova-Gajeva Cyrillic-to-Latin transliteration, top-5 hypothesis selection, and `SpeechRecognizerController`.
- `app/src/main/java/com/example/audio/AudioController.kt` — playback controller coordinated before microphone capture.
- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — primary sentence practice host screen.
- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — ViewModel state and audio coordination.
- `Docs/psd/pronunciation-mode.md` — product specification.
- `Docs/tests/pronunciation-mode.md` — test cases.
