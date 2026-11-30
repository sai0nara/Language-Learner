package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.local.AppDatabase
import com.example.data.model.SrsReviewEntity
import com.example.data.repository.CurriculumRepository
import com.example.data.settings.AccentPalette
import com.example.data.settings.InputDifficultyMode
import com.example.data.settings.TrainerSettingsRepository
import com.example.srs.SpacedRepetitionAlgorithm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PolyglotInstrumentedUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: CurriculumRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("polyglot_trainer_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        db = AppDatabase.getInstance(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            repository = CurriculumRepository(db)
            repository.ensureInitialDataLoaded()
        }
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 10_000) {
        composeRule.waitUntil(timeoutMs) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun dashboard_fourTabs_andSettingsPaletteWrapOnDevice() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("lesson_card_lesson_1")

            composeRule.onNodeWithText("Полиглот").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_lessons").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_srs").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_exam").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_import").assertIsDisplayed()

            composeRule.onNodeWithTag("settings_button").performClick()
            waitForTag("trainer_settings_sheet")

            AccentPalette.entries.forEach { palette ->
                composeRule.onNodeWithTag("setting_palette_${palette.name}")
                    .performScrollTo()
                    .assertIsDisplayed()
                val labelNode = composeRule.onNodeWithText(palette.displayName)
                labelNode.assertIsDisplayed()
                assertTrue(
                    "Palette label '${palette.displayName}' clipped",
                    labelNode.getUnclippedBoundsInRoot().width > 20.dp
                )
            }

            composeRule.onNodeWithTag("setting_palette_AMBER").performScrollTo().performClick()
            composeRule.onNodeWithTag("setting_auto_check_switch").performScrollTo().performClick()
            composeRule.waitForIdle()

            val updated = TrainerSettingsRepository(context).settings.value
            assertEquals(AccentPalette.AMBER, updated.accentPalette)
            assertEquals(false, updated.autoCheckEnabled)

            composeRule.onNodeWithTag("close_settings_sheet_button").performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun lessonDetail_andGrammarMatrix_interactiveCells() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("lesson_card_lesson_1")
            composeRule.onNodeWithTag("lesson_card_lesson_1").performClick()

            waitForTag("action_continue_lesson")
            composeRule.onNodeWithTag("action_vocab_drill").performScrollTo()
            composeRule.onNodeWithTag("vocab_learned_badge", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("matrix_heatmap_section").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("action_grammar_matrix").performScrollTo().performClick()
            waitForTag("matrix_cell_PAST_NEGATIVE")

            composeRule.onNodeWithTag("matrix_cell_PAST_NEGATIVE").performScrollTo().performClick()
            composeRule.onNodeWithTag("selected_matrix_cell_card").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag("matrix_cell_FUTURE_INTERROGATIVE").performScrollTo().performClick()
            composeRule.onNodeWithTag("back_from_grammar").performClick()
            waitForTag("action_continue_lesson")
        }
    }

    @Test
    fun sentencePractice_quickHintSheet_undo_andWordPool() {
        val settingsRepo = TrainerSettingsRepository(context)
        settingsRepo.setAutoCheckEnabled(false)
        settingsRepo.setAutoAdvanceEnabled(false)

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("lesson_card_lesson_1")
            composeRule.onNodeWithTag("lesson_card_lesson_1").performClick()

            waitForTag("action_continue_lesson")
            composeRule.onNodeWithTag("action_continue_lesson").performClick()

            waitForTag("sentence_hint_button")
            waitForTag("tile_pool")

            // Open contextual 3x3 Quick Hint modal and dismiss
            composeRule.onNodeWithTag("sentence_hint_button").performClick()
            waitForTag("grammar_quick_hint_sheet")
            composeRule.onNodeWithTag("quick_hint_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("dismiss_quick_hint_button").performClick()

            // Place a tile from pool then undo via "Ой, ошибся"
            composeRule.waitUntil(5_000) {
                composeRule.onNodeWithTag("tile_pool").onChildren().fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("tile_pool").onChildren().onFirst().performClick()
            composeRule.onNodeWithTag("undo_last_word_button").assertIsEnabled().performClick()
            composeRule.onNodeWithTag("undo_last_word_button").assertIsNotEnabled()
        }
    }

    @Test
    fun vocabDrill_trainingAndDictionaryTabs() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("lesson_card_lesson_1")
            composeRule.onNodeWithTag("lesson_card_lesson_1").performClick()

            waitForTag("action_vocab_drill")
            composeRule.onNodeWithTag("action_vocab_drill").performScrollTo().performClick()

            waitForTag("tab_vocab_train")
            composeRule.onNodeWithTag("tab_vocab_dictionary").assertIsDisplayed().performClick()
            waitForTag("dictionary_list")
            composeRule.onNodeWithTag("dictionary_list").assertIsDisplayed()

            composeRule.onNodeWithTag("tab_vocab_train").performClick()
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("word_card_continue_button").fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag("word_card_continue_button").performClick()
            }
            waitForTag("target_word_prompt")
            composeRule.onNodeWithTag("target_word_prompt").assertIsDisplayed()
        }
    }

    @Test
    fun spacedRepetition_dueVerifyingItem_contextualQuiz() {
        runBlocking(Dispatchers.IO) {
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
                    points = 5,
                    exposures = 5,
                    verificationStage = 1,
                    dueAt = System.currentTimeMillis() - 10_000L
                )
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("tab_srs")
            composeRule.onNodeWithTag("tab_srs").performClick()
            waitForTag("start_srs_review_button")

            composeRule.waitUntil(10_000) {
                try {
                    composeRule.onNodeWithTag("start_srs_review_button").assertIsEnabled()
                    true
                } catch (_: AssertionError) {
                    false
                }
            }
            composeRule.onNodeWithTag("start_srs_review_button").performClick()

            waitForTag("srs_word_prompt")
            composeRule.onNodeWithTag("srs_stage_badge").assertIsDisplayed()
            composeRule.onNodeWithTag("srs_points_badge").assertIsDisplayed()

            composeRule.onNodeWithTag("back_from_srs").performClick()
            waitForTag("tab_lessons")
        }
    }

    @Test
    fun examMode_setupSelection_hintFreeRunner_andAbortDialog() {
        runBlocking(Dispatchers.IO) {
            val l2 = db.lessonDao().getLessonById("lesson_2")!!.copy(isUnlocked = true)
            db.lessonDao().insertLesson(l2)
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("tab_exam")
            composeRule.onNodeWithTag("tab_exam").performClick()
            waitForTag("exam_lesson_checkbox_lesson_1")

            composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_1").assertIsEnabled()
            composeRule.onNodeWithTag("exam_lessons_list")
                .performScrollToNode(hasTestTag("exam_lesson_checkbox_lesson_3"))
            composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_3").assertIsNotEnabled()

            composeRule.onNodeWithTag("exam_select_all_unlocked").performClick()
            composeRule.onNodeWithTag("start_exam_button")
                .assertIsEnabled()
                .assertTextContains("Начать экзамен (20 заданий)")
            composeRule.onNodeWithTag("start_exam_button").performClick()

            waitForTag("exam_progress_header")
            composeRule.onNodeWithTag("exam_progress_header")
                .assertTextContains("Экзамен • Вопрос 1 из 20")
            composeRule.onNodeWithTag("sentence_hint_button").assertDoesNotExist()

            composeRule.onNodeWithTag("exam_back_button").performClick()
            composeRule.onNodeWithText("Прервать экзамен?").assertIsDisplayed()
            composeRule.onNodeWithTag("confirm_abort_exam_button").performClick()

            waitForTag("tab_exam")
            val saved = runBlocking(Dispatchers.IO) { db.examDao().getLatestSession() }
            assertNull(saved)
        }
    }

    @Test
    fun pronunciationMode_andImportExportNavigation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForTag("lesson_card_lesson_1")
            composeRule.onNodeWithTag("lesson_card_lesson_1").performClick()

            waitForTag("action_pronunciation_drill")
            composeRule.onNodeWithTag("action_pronunciation_drill").performScrollTo().performClick()

            waitForTag("mic_record_button")
            composeRule.onNodeWithTag("speech_transcript_input").assertIsDisplayed()
            assertEquals(
                InputDifficultyMode.SPEECH,
                TrainerSettingsRepository(context).settings.value.inputDifficultyMode
            )

            composeRule.onNodeWithTag("back_from_sentence_practice").performClick()
            waitForTag("back_from_lesson_detail")
            composeRule.onNodeWithTag("back_from_lesson_detail").performClick()

            waitForTag("tab_import")
            composeRule.onNodeWithTag("tab_import").performClick()
            waitForTag("open_importer_button")
            composeRule.onNodeWithTag("open_importer_button").performClick()

            waitForTag("select_file_button")
            composeRule.onNodeWithTag("select_file_button").assertIsDisplayed()
            composeRule.onNodeWithTag("import_text_input").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("back_from_importer").performClick()
            waitForTag("tab_lessons")
        }
    }
}
