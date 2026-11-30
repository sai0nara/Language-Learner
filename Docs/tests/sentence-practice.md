# Endless Sentence Construction Practice — Test Cases

> Verifies combinatorial `LessonParadigmGenerator` (`>= 50` prompts per lesson across 16 lessons), token cleaning, `"Ой, ошибся"` pre-check undo, `autoCheckEnabled`/`autoAdvanceEnabled` (`"Дальше"`), `KEYBOARD` input, contextual `?` `GrammarQuickHintSheet`, and audio toggles.

Last updated: 2026-11-30

## Automated coverage

| Stack | Test file | Scope |
|---|---|---|
| JVM unit | `app/src/test/java/com/example/ExampleUnitTest.kt` | Unicode punctuation stripping and lowercase normalization (`cleanToken`). |
| JVM unit | `app/src/test/java/com/example/data/generator/LessonParadigmGeneratorTest.kt` | Combinatorial `>= 50` prompt generation per lesson across all 16 lessons, matrix coordinate coverage, and non-repeating `nextPrompt` sequencing. |
| Robolectric Room | `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` | `SentenceDao` CRUD, cascade deletion, and sentence mastery recording. |
| Robolectric Compose QA | `app/src/test/java/com/example/qa/SentencePracticeTest.kt` | Token placement, `"Ой, ошибся"` undo, `autoCheckEnabled`/`autoAdvanceEnabled`, `"Дальше"`, `KEYBOARD` mode, `?` `GrammarQuickHintSheet`, and error feedback. |

## Test cases

| ID | Scenario | Preconditions | Steps | Expected |
|---|---|---|---|---|
| T-1 | Combinatorial paradigm pool generation | Built-in `InitialCurriculumData` 16 lessons | Run `LessonParadigmGenerator.generateDistinctSentences` per lesson | Generates `>= 50` distinct Affirmative, Negative, and Interrogative prompts per lesson without consecutive repeats. |
| T-2 | Pre-validation `"Ой, ошибся"` undo | `TILES` mode with tokens placed, `validationResult == null` | Tap `undo_last_word_button` | Returns last placed token to pool without triggering penalties or `lesson_answers` writes. |
| T-3 | Manual check & manual `"Дальше"` pacing | `autoCheckEnabled = false`, `autoAdvanceEnabled = false` | Assemble target sentence, tap Check, then tap `"Дальше"` | Delays evaluation until Check, displays feedback, and advances only on `"Дальше"`. |
| T-4 | Inline `?` `GrammarQuickHintSheet` & `KEYBOARD` mode | Active prompt with `(matrixTense, matrixForm)` | Tap `sentence_hint_button` (`?`), inspect sheet, or type target in `KEYBOARD` mode | Opens modal 3x3 sheet pre-selected to prompt coordinate without losing prompt progress; `KEYBOARD` mode grades normalized Serbian input. |

## Manual checks

- Haptic vibration on incorrect sentence check and endless trainer flow across real device locales.

## Cross-references

- `Docs/prd/sentence-practice.md` — the requirements under test.
- `Docs/psd/sentence-practice.md` — the design the cases verify.
- `Docs/tests/pronunciation-mode.md` — oral `SPEECH` mode checks hosted inside `SentencePracticeScreen`.
- [[unit-and-ui-tests]] — test suite overview.

## Sources

- `app/src/test/java/com/example/ExampleUnitTest.kt` — token normalization unit test.
- `app/src/test/java/com/example/data/generator/LessonParadigmGeneratorTest.kt` — 16-lesson combinatorial generator tests.
- `app/src/test/java/com/example/data/local/RoomPersistenceAndRepositoryTest.kt` — `SentenceDao` and `recordSentenceAnswer` tests.
- `app/src/test/java/com/example/qa/SentencePracticeTest.kt` — end-to-end Robolectric Compose QA suite (`SentencePracticeScreen`).
- `Docs/prd/sentence-practice.md` — requirements under test.
- `Docs/psd/sentence-practice.md` — design the cases verify.
