# Offline Pronunciation Mode ("Произношение") — Test Cases

> Verifies Vukova-Gajeva Serbian Cyrillic-to-Latin transliteration, top-5 recognition hypothesis matching, pre-listen `AudioController.stop()` handoff, `ERROR_SPEECH_TIMEOUT` / `ERROR_NO_MATCH` non-penalty error handling, `RECORD_AUDIO` denial UI, and fallback to `TILES`.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| Robolectric Unit & Compose UI | `app/src/test/java/com/example/audio/SpeechRecognitionHelperTest.kt` | Vukova-Gajeva transliteration (including `Љ`, `Њ`, `Џ`, `Ђ`, `Ћ`, `Ж`, `Ч`, `Ш`), top-5 hypothesis ranking, `ERROR_SPEECH_TIMEOUT` / language fallback mapping, pre-listen `onStopAudio()` call, `destroy()`, `SPEECH` mode rendering in `SentencePracticeScreen`, and fallback to `TILES`. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/SentencePracticeTest.kt` | Ensures `SPEECH` integration inside `SentencePracticeScreen` leaves `TILES` and `KEYBOARD` workflows intact without regressions. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Cyrillic hypothesis transliteration & top-5 match (AC-1) | Expected `"Ja ne znam gde je on."`; candidates include Cyrillic `"Ја не знам где је он"` | Run `selectBestHypothesis` and `normalizeTokens` | Transliterates Cyrillic and normalizes tokens to `["ja", "ne", "znam", "gde", "je", "on"]` (`isCorrect = true`). |
| T-2 | Timeout / No-match non-penalty (AC-2) | `SPEECH` controller active | Map `ERROR_SPEECH_TIMEOUT` and `ERROR_NO_MATCH` via `mapSpeechError` | Classifies as `RETRY_NON_PENALTY`, leaving `lesson_answers` untouched. |
| T-3 | Language fallback `sr-RS` -> `hr-HR` | Recognizer returns `ERROR_LANGUAGE_NOT_SUPPORTED` for `sr-RS` | Inspect `mapSpeechError` fallback behavior | Classifies first language-error failure as `FALLBACK_CROATIAN` before `UNAVAILABLE`. |
| T-4 | Pre-listen `AudioController.stop()` & `TILES` recovery (AC-3) | `SentencePracticeScreen` in `InputDifficultyMode.SPEECH` | Tap `mic_record_button`, or tap `fallback_to_tiles_button` on denied permission | Calls `AudioController.stop()` before listening; `fallback_to_tiles_button` switches cleanly to `InputDifficultyMode.TILES`. |

## Manual checks

- End-to-end spoken Serbian recognition accuracy in offline airplane mode using Android Google Speech Services on physical hardware.

## Cross-references

- `Docs/prd/pronunciation-mode.md` — the requirements under test.
- `Docs/psd/pronunciation-mode.md` — the design the cases verify.
- `Docs/tests/sentence-practice.md` — shared `SentencePracticeScreen` test suite.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/audio/SpeechRecognitionHelperTest.kt` — unit and Compose UI tests for `SpeechRecognitionHelper` and `SPEECH` mode.
- `app/src/test/java/com/example/qa/SentencePracticeTest.kt` — host screen integration verification.
- `Docs/prd/pronunciation-mode.md` — requirements under test.
- `Docs/psd/pronunciation-mode.md` — design the cases verify.
