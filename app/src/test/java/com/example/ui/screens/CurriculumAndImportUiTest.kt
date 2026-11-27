package com.example.ui.screens

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.SrsReviewEntity
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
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
}
