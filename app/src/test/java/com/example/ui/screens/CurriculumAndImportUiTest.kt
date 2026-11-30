package com.example.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.LessonEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.settings.AccentPalette
import com.example.data.settings.InputDifficultyMode
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CurriculumAndImportUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: LanguageLearnerViewModel
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("polyglot_trainer_settings", Context.MODE_PRIVATE).edit().clear().commit()
        db = AppDatabase.getInstance(app)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            val repo = com.example.data.repository.CurriculumRepository(db)
            repo.ensureInitialDataLoaded()
            val firstVocab = db.vocabDao().getVocabForLessonSync("lesson_1").first()
            db.srsDao().insertOrUpdate(
                SrsReviewEntity(
                    id = firstVocab.id,
                    itemType = "VOCAB",
                    lessonId = "lesson_1",
                    prompt = firstVocab.targetWord,
                    answer = firstVocab.sourceTranslation,
                    secondaryText = firstVocab.targetWordLatin,
                    state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                    points = 4,
                    exposures = 4,
                    verificationStage = 1,
                    dueAt = System.currentTimeMillis() - 10_000L
                )
            )
        }
        viewModel = LanguageLearnerViewModel(app)
    }

    @After
    fun tearDown() {
        viewModel.clearForTesting()
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    @Test
    fun `curriculumScreen displays tabs and navigates to SRS and Importer`() {
        var openedSrs = false
        var openedImporter = false

        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = viewModel,
                    onOpenLesson = {},
                    onOpenSrsReview = { openedSrs = true },
                    onOpenImportExport = { openedImporter = true }
                )
            }
        }

        composeRule.onNodeWithText("Полиглот").assertIsDisplayed()
        composeRule.onNodeWithText("Srpski jezik (B1)").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_script_button").assertDoesNotExist()
        assertTrue(
            LanguageLearnerViewModel::class.java.declaredMethods.none {
                it.name == "toggleScript" || it.name == "getIsLatinScript"
            }
        )
        composeRule.onNodeWithTag("tab_lessons").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_exam").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_srs").performClick()
        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithText("Начать повторение (", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty() && viewModel.dueVerifyingCount.value > 0
        }
        composeRule.onNodeWithTag("start_srs_review_button").performClick()
        assertTrue(openedSrs)

        composeRule.onNodeWithTag("tab_import").performClick()
        composeRule.onNodeWithTag("open_importer_button").performClick()
        assertTrue(openedImporter)
    }

    @Test
    fun `importExportScreen displays controls and invokes onBack`() {
        var navigatedBack = false

        composeRule.setContent {
            LanguageLearnerTheme {
                ImportExportScreen(
                    viewModel = viewModel,
                    onBack = { navigatedBack = true }
                )
            }
        }

        composeRule.onNodeWithTag("select_file_button").assertIsDisplayed()
        composeRule.onNodeWithTag("import_text_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("submit_import_text_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("back_from_importer").performClick()
        assertTrue(navigatedBack)
    }

    @Test
    fun `curriculumScreen settings sheet toggles trainer settings palettes and resets all progress`() {
        runBlocking(Dispatchers.IO) {
            val l1 = db.lessonDao().getLessonById("lesson_1")!!.copy(masteryScore = 4.6f, isCompleted = true, correctAnswersInLast100 = 92, totalAnswersInLast100 = 100)
            val l2 = db.lessonDao().getLessonById("lesson_2")!!.copy(isUnlocked = true)
            db.lessonDao().insertLessons(listOf(l1, l2))
        }

        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = viewModel,
                    onOpenLesson = {},
                    onOpenSrsReview = {},
                    onOpenImportExport = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.onNodeWithTag("trainer_settings_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("setting_auto_check_switch").performScrollTo().performClick()
        assertFalse(viewModel.trainerSettings.value.autoCheckEnabled)

        composeRule.onNodeWithTag("setting_auto_advance_switch").performScrollTo().performClick()
        assertFalse(viewModel.trainerSettings.value.autoAdvanceEnabled)

        composeRule.onNodeWithTag("setting_speak_words_switch").performScrollTo().performClick()
        assertFalse(viewModel.trainerSettings.value.speakSelectedWordsEnabled)

        composeRule.onNodeWithTag("setting_speak_sentence_switch").performScrollTo().performClick()
        assertFalse(viewModel.trainerSettings.value.speakFullSentenceEnabled)

        composeRule.onNodeWithTag("setting_mode_KEYBOARD").performScrollTo().performClick()
        assertEquals(InputDifficultyMode.KEYBOARD, viewModel.trainerSettings.value.inputDifficultyMode)

        composeRule.onNodeWithTag("setting_mode_SPEECH").performScrollTo().performClick()
        assertEquals(InputDifficultyMode.SPEECH, viewModel.trainerSettings.value.inputDifficultyMode)

        composeRule.onNodeWithTag("setting_palette_EMERALD").performScrollTo().performClick()
        assertEquals(AccentPalette.EMERALD, viewModel.trainerSettings.value.accentPalette)

        composeRule.onNodeWithTag("setting_reset_all_progress_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("confirm_reset_all_progress_button").performClick()

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) {
                db.lessonDao().getLessonById("lesson_2")?.isUnlocked == false
            }
        }
        val resetL1 = runBlocking(Dispatchers.IO) { db.lessonDao().getLessonById("lesson_1")!! }
        assertEquals(0f, resetL1.masteryScore, 0.001f)
        assertEquals(0, resetL1.vocabLearnedPercent)
    }

    @Test
    fun `lessonDetailScreen displays vocabLearnedPercent badge pronunciation row and reset dialog`() {
        var pronunciationOpened = false
        var lessonResetTriggered = false
        val lesson = LessonEntity(
            id = "lesson_detail_test",
            orderIndex = 1,
            title = "Урок 1: Презент",
            subtitle = "Базовая матрица",
            grammarFocus = "3x3",
            isUnlocked = true,
            correctAnswersInLast100 = 12,
            totalAnswersInLast100 = 20,
            masteryScore = 0.6f,
            vocabLearnedPercent = 75
        )

        composeRule.setContent {
            LanguageLearnerTheme {
                LessonDetailScreen(
                    lesson = lesson,
                    onBack = {},
                    onOpenSentencePractice = {},
                    onOpenVocabDrill = {},
                    onOpenGrammarMatrix = {},
                    onOpenPronunciation = { pronunciationOpened = true },
                    onResetLessonProgress = { lessonResetTriggered = true }
                )
            }
        }

        composeRule.onNodeWithTag("action_vocab_drill").performScrollTo()
        composeRule.onNodeWithTag("vocab_learned_badge", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("75%")
        composeRule.onNodeWithTag("action_pronunciation_drill").performScrollTo().performClick()
        assertTrue(pronunciationOpened)

        composeRule.onNodeWithTag("reset_lesson_progress_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("confirm_reset_lesson_progress_button").performClick()
        assertTrue(lessonResetTriggered)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun `trainerSettingsSheet palette chips wrap and render full text on narrow screen`() {
        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = viewModel,
                    onOpenLesson = {},
                    onOpenSrsReview = {},
                    onOpenImportExport = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.onNodeWithTag("trainer_settings_sheet").assertIsDisplayed()

        AccentPalette.entries.forEach { palette ->
            composeRule.onNodeWithTag("setting_palette_${palette.name}")
                .performScrollTo()
                .assertIsDisplayed()
            val labelNode = composeRule.onNodeWithText(palette.displayName)
            labelNode.assertIsDisplayed()
            assertTrue(
                "Palette label '${palette.displayName}' clipped on narrow screen",
                labelNode.getUnclippedBoundsInRoot().width > 20.dp
            )
        }

        composeRule.onNodeWithTag("setting_palette_AMBER").performScrollTo().performClick()
        assertEquals(AccentPalette.AMBER, viewModel.trainerSettings.value.accentPalette)
    }
}
