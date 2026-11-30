# Code Review Register

## RV-4 — Track `polyglot_axidep_rework_20261127` (2026-11-30)

- **Scope:** Implement Redeveloped Polyglot (`com.axidep`) PRD Logic — commits `037ce55..cd1d234` (83 files, +9731/−3497).
- **Plan:** `conductor/tracks/polyglot_axidep_rework_20261127/plan.md` · **Spec:** `conductor/tracks/polyglot_axidep_rework_20261127/spec.md`
- **Verdict:** Resolved (`RV-4.1` through `RV-4.4` fixed and verified; `RV-3` register preserved).

### Verification

| Check | Result |
|---|---|
| Plan compliance | Partial — All Phase 1–5 implementation tasks are delivered (`037ce55..cd1d234`), with Phase 5 final user checkpoint pending and minor doc-to-code symbol mismatches noted below |
| Style compliance | Pass — Material 3 Compose components, clear repository/ViewModel separation, and concise generator/helper modules |
| New tests | Yes — `TrainerSettingsRepositoryTest`, `LessonParadigmGeneratorTest`, `SpeechRecognitionHelperTest`, `ExamModeTest`, `PolyglotInstrumentedUiTest`, plus expanded `SentencePracticeTest`, `VocabDrillTest`, `SpacedRepetitionTest`, `GrammarMatrixTest`, and `CurriculumAndImportUiTest` |
| Test coverage | Yes — Unit, Room DAO/repository, Robolectric Compose UI, and physical-device instrumented Compose UI suites cover all 9 features, excluding the cross-lesson Exam remediation sequence (`RV-4.1`) |
| Test results | `./gradlew --no-daemon testDebugUnitTest`: 19 suites, 209 tests, 0 failures. `./gradlew --no-daemon connectedDebugAndroidTest` (`SM-F936B`): 2 suites, 8 tests, 0 failures. `python3 wiki/lint.py`: exit 0. `python3 wiki/test_lint.py`: 22/22 passed |

### Findings

| ID | Severity | Status | Finding |
|---|---|---|---|
| RV-4.1 | High | Fixed | Exam remediation (`"Повторить урок N"`) opens stale lesson state when another lesson was previously selected |
| RV-4.2 | Medium | Fixed | Unsynchronized read-modify-write in `CurriculumRepository.recordAnswer` can clobber `matrixStatsJson` |
| RV-4.3 | Medium | Fixed | Documentation drift on SRS function names, `-2` point penalty, and sentence auto-advance delays |
| RV-4.4 | Low | Fixed | Non-wrapping `Row` of `OutlinedButton`s in `ExamSetupTab` truncates `"Клавиатура"` on narrow `320dp` screens |

#### RV-4.1 — High — Exam remediation (`"Повторить урок N"`) opens stale lesson state when another lesson was previously selected
- **File:** `app/src/main/java/com/example/MainActivity.kt` (Lines L174–L184) and `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` (Lines L114–L119)
- **Context:** `MainActivity` navigates to `Screen.SentencePractice(lesson)` from `ExamScreen.onRemediateLesson` without calling `viewModel.selectLesson(lesson)`, while `SentencePracticeScreen` resolves `val currentLessonData = activeLessonState ?: lesson`. If a learner previously opened Lesson 1 (`activeLessonState == Lesson 1`) and then taps `"Повторить урок 3"` from Exam Results, `SentencePracticeScreen` renders Lesson 1's header, `activeSentences`, and `activeGrammar` instead of Lesson 3 (and on cold start without prior selection, `activeSentences` and `activeGrammar` remain empty/null).
- **Suggestion:**
```diff
--- a/app/src/main/java/com/example/MainActivity.kt
+++ b/app/src/main/java/com/example/MainActivity.kt
@@ -176,6 +176,7 @@ fun AppNavigation(viewModel: LanguageLearnerViewModel) {
                 viewModel = viewModel,
                 onBack = { navigateBack() },
                 onRemediateLesson = { lesson ->
+                    viewModel.selectLesson(lesson)
                     viewModel.clearWeakCellFilter()
                     navigateBack()
                     navigateTo(Screen.SentencePractice(lesson))
--- a/app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt
+++ b/app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt
@@ -115,7 +115,7 @@ fun SentencePracticeScreen(
     val grammarGuide by viewModel.activeGrammar.collectAsStateWithLifecycle()
     val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()
 
-    val currentLessonData = activeLessonState ?: lesson
+    val currentLessonData = activeLessonState?.takeIf { it.id == lesson.id } ?: lesson
```

#### RV-4.2 — Medium — Unsynchronized read-modify-write in `CurriculumRepository.recordAnswer` can clobber `matrixStatsJson`
- **File:** `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` (Lines L115–L166)
- **Context:** `LanguageLearnerViewModel.recordImplicitSentenceAttempt` calls `recordSentenceAnswer` (`-> recordAnswer`) followed by `recordMatrixCellAttempt` (which acquires `matrixMutex`). Because `recordAnswer` reads `val current = db.lessonDao().getLessonById(lessonId)` outside `matrixMutex` and writes `updatePolyglotProgress(..., matrixStatsJson = current.matrixStatsJson, vocabMastery = current.vocabMastery)`, overlapping coroutines can overwrite fresh matrix stats or `vocabMastery` with a stale snapshot.
- **Suggestion:**
```diff
--- a/app/src/main/java/com/example/data/repository/CurriculumRepository.kt
+++ b/app/src/main/java/com/example/data/repository/CurriculumRepository.kt
@@ -115,7 +115,8 @@ class CurriculumRepository(private val db: AppDatabase) {
-    suspend fun recordAnswer(lessonId: String, isCorrect: Boolean): Float = withContext(Dispatchers.IO) {
+    suspend fun recordAnswer(lessonId: String, isCorrect: Boolean): Float = withContext(Dispatchers.IO) {
+        matrixMutex.withLock {
             val current = db.lessonDao().getLessonById(lessonId) ?: return@withContext 0f
             ...
+        }
     }
```

#### RV-4.3 — Medium — Documentation drift on SRS function names, `-2` point penalty, and sentence auto-advance delays
- **File:** `Docs/psd/vocab-drills.md` (Lines L1–L55), `Docs/tests/vocab-drills.md` (Lines L1–L35), `Docs/psd/spaced-repetition.md` (Lines L1–L55), `Docs/tests/spaced-repetition.md` (Lines L1–L35), `Docs/psd/pronunciation-mode.md` (Lines L15–L45), `Docs/tests/pronunciation-mode.md` (Lines L15–L30), `Docs/psd/sentence-practice.md` (Lines L20–L30), and `wiki/modules/srs-and-audio.md` (Lines L7–L12)
- **Context:** `app/src/main/java/com/example/srs/SpacedRepetitionAlgorithm.kt` (Lines L53–L155) implements `applyWordAnswer` (`0..3 -> 4 (VERIFYING_1D, +24h) -> 4 (VERIFYING_2D, +48h) -> 4 (VERIFYING_7D, +168h) -> 5 (LEARNED)`, with `-2` penalty clamped `0..4` back to `LEARNING`) and `selectActiveVocabBatch`, and `app/src/main/java/com/example/data/repository/CurriculumRepository.kt` (Lines L194–L352) implements `recordWordAttempt`, `recordWordAttemptById`, and `refreshLessonVocabProgress`. The PSD/test/wiki docs currently reference non-existent identifiers (`processVocabAnswer`, `processVerificationAnswer`, `recalculateVocabLearnedPercent`, `mapErrorCode` instead of `mapSpeechError`), state `-1` / `5`-point graduation to `VERIFYING_1D`, and list `900ms`/`1800ms` instead of `1200ms`/`2000ms` in `Docs/psd/sentence-practice.md`.
- **Suggestion:** Update those PSD, test, and wiki pages to match `applyWordAnswer`, `selectActiveVocabBatch`, `recordWordAttempt`, `recordWordAttemptById`, `refreshLessonVocabProgress`, `mapSpeechError`, the `+1 / -2` point transitions (`4 -> VERIFYING_1D`, `5 -> LEARNED`), and the `1200ms`/`2000ms` auto-advance delays in `SentencePracticeScreen.kt`.

#### RV-4.4 — Low — Non-wrapping `Row` of `OutlinedButton`s in `ExamSetupTab` truncates `"Клавиатура"` on narrow `320dp` screens
- **File:** `app/src/main/java/com/example/ui/screens/ExamScreen.kt` (Lines L227–L258)
- **Context:** Three `Modifier.weight(1f)` `OutlinedButton`s inside a single `Row` leave ~42dp of inner label space per button on `320dp` screens after default `24dp` horizontal `OutlinedButton` padding, truncating `"Клавиатура"`. Wrapping `FilterChip`s inside a `FlowRow` (matching `TrainerSettingsSheet` in `af68385`) prevents clipping across all screen widths.
- **Suggestion:**
```diff
-        Row(
+        FlowRow(
             modifier = Modifier.fillMaxWidth(),
-            horizontalArrangement = Arrangement.spacedBy(8.dp)
+            horizontalArrangement = Arrangement.spacedBy(8.dp),
+            verticalArrangement = Arrangement.spacedBy(8.dp)
         ) {
             ...
-                OutlinedButton(...) { Text(text = label, maxLines = 1, ...) }
+                FilterChip(
+                    selected = settings.inputDifficultyMode == mode,
+                    onClick = { viewModel.setInputDifficultyMode(mode) },
+                    label = { Text(label, maxLines = 1) }
+                )
```

---

## RV-3 — Track `revise_lessons_content_20261117` (2026-11-17)

- **Scope:** Revise Lessons Content to Suit Requirements — commits `9fa6c52..59c934e` (7 files, +977/−480).
- **Plan:** `conductor/tracks/revise_lessons_content_20261117/plan.md` · **Spec:** `conductor/tracks/revise_lessons_content_20261117/spec.md`
- **Verdict:** Resolved (`RV-3.1` and `RV-3.2` fixed and verified).

### Verification

| Check | Result |
|---|---|
| Plan compliance | Partial — Phase 1 & Phase 2 curriculum content (`app/src/main/java/com/example/data/initial/InitialCurriculumData.kt`, `app/src/main/java/com/example/data/importer/CurriculumImporter.kt`, `app/src/main/java/com/example/data/local/AppDatabase.kt`, `app/src/test/java/com/example/ExampleUnitTest.kt`) and `Docs/Defects.md` are implemented; the Phase 3 sub-task to update `Docs/psd/` and `Docs/tests/` was marked done without modifying those files |
| Style compliance | Pass — compact helper builders (`v()`, `cell()`, `grammarGuide()`, `s()`) keep the 16-lesson seed dataset readable and maintainable |
| New tests | Yes — 3 curriculum validation tests in `app/src/test/java/com/example/ExampleUnitTest.kt` |
| Test coverage | Partial — tests verify volume, Russian distractors, 9-cell matrices, and 9-coordinate sentence coverage, but do not assert that sentence `distractorTokensJson` tokens are disjoint from `tokensJson` |
| Test results | `./gradlew testDebugUnitTest`: 214 tests, 0 failures. `python3 wiki/lint.py`: exit 0 |

### Findings

| ID | Severity | Status | Finding |
|---|---|---|---|
| RV-3.1 | Low | Fixed | Four sentences include a distractor token that duplicates a token already in the target sentence |
| RV-3.2 | Low | Fixed | Phase 3 documentation & wiki freshness dates were not updated for touched source files |

#### RV-3.1 — Low — Four sentences include a distractor token that duplicates a token already in the target sentence
- **File:** `app/src/main/java/com/example/data/initial/InitialCurriculumData.kt` (Lines L883, L938, L945, L1025)
- **Context:** In 4 of the 144 sentences, one of the distractors in `distractorTokensJson` is identical to a word already present in `targetSentenceLatin` (`smete`, `bih`, `smo`, `bih`). In `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt`, `poolTokens` combines `correctTokens + distractors`, so the learner sees two identical tiles in the word bank where only one is needed, instead of two distinct morphological distractors.
- **Suggestion:**
```diff
-        s(3, "PRESENT", "NEGATIVE", "1SG", "Здесь вы не смеете парковать машину.", "Ovde ne smete da parkirate auto.", listOf("smete", "parkirati"), "Prezent (-): ne smete da..."),
+        s(3, "PRESENT", "NEGATIVE", "1SG", "Здесь вы не смеете парковать машину.", "Ovde ne smete da parkirate auto.", listOf("smemo", "parkirati"), "Prezent (-): ne smete da..."),
...
-        s(8, "PRESENT", "NEGATIVE", "1SG", "Я не стал бы предлагать это решение.", "Ne bih predložio to rešenje.", listOf("bih", "nisam"), "Potencijal (-): ne bih predložio"),
+        s(8, "PRESENT", "NEGATIVE", "1SG", "Я не стал бы предлагать это решение.", "Ne bih predložio to rešenje.", listOf("bismo", "nisam"), "Potencijal (-): ne bih predložio"),
...
-        s(9, "PAST", "AFFIRMATIVE", "1SG", "Мы вышли из здания на свежий воздух.", "Izašli smo iz zgrade na svež vazduh.", listOf("ušli", "smo"), "Perfekat: izašli smo iz..."),
+        s(9, "PAST", "AFFIRMATIVE", "1SG", "Мы вышли из здания на свежий воздух.", "Izašli smo iz zgrade na svež vazduh.", listOf("ušli", "ste"), "Perfekat: izašli smo iz..."),
...
-        s(16, "PRESENT", "AFFIRMATIVE", "1SG", "Я тренируюсь каждый день, чтобы говорить свободно.", "Vežbam svaki dan da bih govorio tečno.", listOf("bih", "govorim"), "Синтез (наст.): vežbam da bih govorio"),
+        s(16, "PRESENT", "AFFIRMATIVE", "1SG", "Я тренируюсь каждый день, чтобы говорить свободно.", "Vežbam svaki dan da bih govorio tečno.", listOf("bismo", "govorim"), "Синтез (наст.): vežbam da bih govorio"),
```
  Also add an assertion in `testInitialSentencesCoverAll9CoordinatesPerLessonWithLessonSpecificContent` in `app/src/test/java/com/example/ExampleUnitTest.kt` verifying `(tokens.toSet() intersect distractors.toSet()).isEmpty()`.

#### RV-3.2 — Low — Phase 3 documentation & wiki freshness dates were not updated for touched source files
- **File:** `conductor/tracks/revise_lessons_content_20261117/plan.md` (Lines L25–L29)
- **Context:** Commit `51ebfd9` marked Phase 3 (`Update Docs/Defects.md, Docs/psd/, and Docs/tests/ for revised 16-lesson curriculum counts and Russian vocab distractors`) complete, but only `Docs/Defects.md` was modified. Touching `app/src/main/java/com/example/data/initial/InitialCurriculumData.kt`, `app/src/main/java/com/example/data/importer/CurriculumImporter.kt`, and `app/src/main/java/com/example/data/local/AppDatabase.kt` leaves `REVIEW` staleness warnings in `python3 wiki/lint.py` for `wiki/modules/data-layer.md`, `Docs/prd/curriculum-progression.md`, `Docs/prd/curriculum-import.md`, and `Docs/psd/curriculum-import.md`.
- **Suggestion:** Refresh the relevant `Docs/` and `wiki/modules/data-layer.md` descriptions/dates so the vault stays in sync with the 16-lesson (10 vocab + 9 sentences per lesson) seed dataset.
