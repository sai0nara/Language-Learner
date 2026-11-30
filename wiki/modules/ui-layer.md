# UI Layer

> Jetpack Compose screens, Material 3 accent palettes/theme, and `LanguageLearnerViewModel`.

Last updated: 2026-11-30

## Screens & Theme

The UI is built with Jetpack Compose and Material 3 (`Theme.kt` supporting dark/light mode and `AccentPalette` themes) across dedicated composables managed by `LanguageLearnerViewModel`:
- `CurriculumScreen` — 4-tab dashboard (`Уроки`, `Повторение`, `Экзамен`, `Импорт`), resume banner, and `TrainerSettingsSheet` (using wrapping `FlowRow` chips for input modes and accent palettes).
- `LessonDetailScreen` — rolling mastery gauge, `vocabLearnedPercent%` badge, 3x3 `MatrixHeatmapSection`, `"Drill Weak Cells"`, pronunciation shortcut, and per-lesson progress reset.
- `VocabDrillScreen` — `Тренировка` (`15`-word batch `2x2` drills + `VocabWordCard`) and `Словарь` tab.
- `GrammarMatrixScreen` — standalone 3x3 grid and reusable `GrammarQuickHintSheet` modal overlay with coordinate pre-selection.
- `SentencePracticeScreen` — endless trainer supporting `TILES`, `KEYBOARD`, and `SPEECH` modes, `"Ой, ошибся"` undo, `autoCheckEnabled`/`autoAdvanceEnabled` (`"Дальше"`), and inline `?` grammar hints.
- `SpacedRepetitionScreen` — fixed-interval `1d -> 2d -> 7d` contextual `2x2` + `VocabWordCard` verification queue.
- `ExamScreen` — `ExamSetupTab` multi-lesson selector and hint-free `10 * K` exam runner with abort confirmation and per-lesson `0.0–5.0` scorecard + remediation buttons.
- `ImportExportScreen` — JSON/CSV/XML import, sample templates, and B1 curriculum reset.

## Cross-references

- [[overview]] — how screens connect to `LanguageLearnerViewModel`.
- [[srs-and-audio]] — SRS transitions, dual-audio playback, and offline speech capture integrations.
- [[unit-and-ui-tests]] — Robolectric Compose UI tests verifying screen rendering, narrow screens, and interactions.

## Sources

- `app/src/main/java/com/example/ui/viewmodel/LanguageLearnerViewModel.kt` — screen state, exam state, settings, and user-action handlers.
- `app/src/main/java/com/example/ui/screens/CurriculumScreen.kt` — 4-tab curriculum dashboard and `TrainerSettingsSheet`.
- `app/src/main/java/com/example/ui/screens/LessonDetailScreen.kt` — lesson detail overview, matrix heatmap, and lesson reset.
- `app/src/main/java/com/example/ui/screens/VocabDrillScreen.kt` — `0–5` point vocab drill and dictionary tabs.
- `app/src/main/java/com/example/ui/screens/GrammarMatrixScreen.kt` — 3x3 grammar matrix screen and `GrammarQuickHintSheet`.
- `app/src/main/java/com/example/ui/screens/SentencePracticeScreen.kt` — endless multi-mode sentence practice screen.
- `app/src/main/java/com/example/ui/screens/SpacedRepetitionScreen.kt` — `1d -> 2d -> 7d` verification screen.
- `app/src/main/java/com/example/ui/screens/ExamScreen.kt` — `ExamSetupTab` and multi-lesson `ExamScreen`.
- `app/src/main/java/com/example/ui/screens/ImportExportScreen.kt` — JSON/CSV/XML import and template export screen.
- `app/src/main/java/com/example/ui/theme/Theme.kt` — Material 3 color palettes and typography wiring.

Back to [[overview]]
