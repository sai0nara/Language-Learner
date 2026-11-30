package com.example.qa

import android.app.Application
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.data.generator.ExamTaskGenerator
import com.example.data.generator.LessonParadigmGenerator
import com.example.data.local.AppDatabase
import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.example.data.repository.CurriculumRepository
import com.example.data.settings.InputDifficultyMode
import com.example.ui.screens.CurriculumScreen
import com.example.ui.screens.ExamScreen
import com.example.ui.screens.SentencePracticeScreen
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowTextToSpeech
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h1200dp")
class ExamModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: CurriculumRepository
    private lateinit var viewModel: LanguageLearnerViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("polyglot_trainer_settings", Context.MODE_PRIVATE).edit().clear().commit()
        db = AppDatabase.getInstance(app)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        repository = CurriculumRepository(db)
        runBlocking(Dispatchers.IO) {
            repository.ensureInitialDataLoaded()
        }
        viewModel = LanguageLearnerViewModel(app)
        ShadowTextToSpeech.getLastTextToSpeechInstance()?.let { tts ->
            Shadows.shadowOf(tts).onInitListener?.onInit(TextToSpeech.SUCCESS)
        }
    }

    @After
    fun tearDown() {
        viewModel.clearForTesting()
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    @Test
    fun examGenerator_produces10PerLessonCoveringAll9CoordinatesAndCompletesUnder50ms() {
        val (lessons, sentencesByLesson) = runBlocking(Dispatchers.IO) {
            val all = db.lessonDao().getAllLessons().first()
            val byLesson = all.associate { l ->
                l.id to db.sentenceDao().getSentencesForLessonSync(l.id)
            }
            all to byLesson
        }
        assertEquals(16, lessons.size)

        // Warm-up call to avoid JVM / Moshi first-parse skew
        ExamTaskGenerator.generateExamTasks(lessons, sentencesByLesson, tasksPerLesson = 10, random = Random(1))

        val startNs = System.nanoTime()
        val result = ExamTaskGenerator.generateExamTasks(lessons, sentencesByLesson, tasksPerLesson = 10, random = Random(42))
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        assertEquals(160, result.tasks.size)
        assertTrue(result.excludedEmptyLessons.isEmpty())
        assertTrue("Expected <= 50ms but took ${elapsedMs}ms", elapsedMs <= 50.0)

        val expectedCoords = listOf("PAST", "PRESENT", "FUTURE").flatMap { t ->
            listOf("AFFIRMATIVE", "NEGATIVE", "INTERROGATIVE").map { f -> "${t}_${f}" }
        }.toSet()

        lessons.forEach { lesson ->
            val tasksForLesson = result.tasks.filter { it.lessonId == lesson.id }
            assertEquals("Lesson ${lesson.id} task count", 10, tasksForLesson.size)
            val covered = tasksForLesson.map { it.sentence.matrixCoordinateKey() }.toSet()
            assertTrue("Lesson ${lesson.id} missing coords: ${expectedCoords - covered}", covered.containsAll(expectedCoords))
        }

        // Custom lesson fallback: M = 3 cycles to 10; M = 0 is excluded
        val customSmall = LessonEntity(
            id = "custom_small",
            orderIndex = 17,
            title = "Custom Small",
            subtitle = "Short",
            grammarFocus = "None",
            isUnlocked = true
        )
        val customEmpty = LessonEntity(
            id = "custom_empty",
            orderIndex = 18,
            title = "Custom Empty",
            subtitle = "Empty",
            grammarFocus = "None",
            isUnlocked = true
        )
        val customSentences = (1..3).map { i ->
            SentenceEntity(
                id = "cs_$i",
                lessonId = "custom_small",
                sourceSentence = "Фраза $i",
                targetSentence = "Fraza $i",
                targetSentenceLatin = "Fraza $i",
                tokensJson = "[\"Fraza\",\"$i\"]",
                distractorTokensJson = "[\"ne\"]"
            )
        }
        val customResult = ExamTaskGenerator.generateExamTasks(
            selectedLessons = listOf(customSmall, customEmpty),
            sentencesByLesson = mapOf("custom_small" to customSentences, "custom_empty" to emptyList()),
            tasksPerLesson = 10,
            random = Random(7)
        )
        assertEquals(10, customResult.tasks.size)
        assertEquals(listOf("custom_empty"), customResult.excludedEmptyLessons.map { it.id })
    }

    @Test
    fun examSetupTab_lockedLessonsDisabled_andSelectAllUnlockedOnlySelectsUnlocked() {
        runBlocking(Dispatchers.IO) {
            val l1 = db.lessonDao().getLessonById("lesson_1")!!.copy(
                isUnlocked = true,
                isCompleted = true,
                masteryScore = 4.7f
            )
            val l2 = db.lessonDao().getLessonById("lesson_2")!!.copy(isUnlocked = true)
            val l3 = db.lessonDao().getLessonById("lesson_3")!!.copy(isUnlocked = true)
            db.lessonDao().insertLessons(listOf(l1, l2, l3))
        }

        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = viewModel,
                    onOpenLesson = {},
                    onOpenSrsReview = {},
                    onOpenImportExport = {},
                    onOpenExam = {}
                )
            }
        }

        composeRule.onNodeWithTag("tab_exam").performClick()
        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("exam_lesson_checkbox_lesson_1")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Default selects completed lessons (Lesson 1) while Lesson 4 (locked) is disabled
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_1").assertIsEnabled().assertIsOn()
        composeRule.onNodeWithTag("exam_lessons_list")
            .performScrollToNode(hasTestTag("exam_lesson_checkbox_lesson_4"))
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_4").assertIsNotEnabled().assertIsOff()

        composeRule.onNodeWithTag("exam_select_all_unlocked").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("exam_lessons_list")
            .performScrollToNode(hasTestTag("exam_lesson_checkbox_lesson_1"))
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_1").assertIsOn()
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_2").assertIsOn()
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_3").assertIsOn()
        composeRule.onNodeWithTag("exam_lessons_list")
            .performScrollToNode(hasTestTag("exam_lesson_checkbox_lesson_4"))
        composeRule.onNodeWithTag("exam_lesson_checkbox_lesson_4").assertIsOff()
        composeRule.onNodeWithTag("start_exam_button")
            .assertIsEnabled()
            .assertTextContains("Начать экзамен (30 заданий)")

        composeRule.onNodeWithTag("exam_clear_selection").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_exam_button").assertIsNotEnabled()
    }

    @Test
    fun examExecution_hidesHint_keepsUndo_andHonorsAutoCheckAndAutoAdvance() {
        viewModel.setAutoCheckEnabled(false)
        viewModel.setAutoAdvanceEnabled(false)
        viewModel.setInputDifficultyMode(InputDifficultyMode.TILES)

        runBlocking(Dispatchers.IO) {
            val l2 = db.lessonDao().getLessonById("lesson_2")!!.copy(isUnlocked = true)
            val l3 = db.lessonDao().getLessonById("lesson_3")!!.copy(isUnlocked = true)
            db.lessonDao().insertLessons(listOf(l2, l3))
        }

        var started = false
        viewModel.startExam(setOf("lesson_1", "lesson_2", "lesson_3")) {
            started = true
        }

        composeRule.setContent {
            LanguageLearnerTheme {
                ExamScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onRemediateLesson = {}
                )
            }
        }

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            started && viewModel.examState.value.tasks.size == 30
        }

        composeRule.onNodeWithTag("exam_progress_header").assertTextContains("Экзамен • Вопрос 1 из 30")
        composeRule.onNodeWithTag("sentence_hint_button").assertDoesNotExist()

        val firstTask = viewModel.examState.value.tasks.first()
        val expectedTokens = firstTask.sentence.targetSentenceLatin
            .ifBlank { firstTask.sentence.targetSentence }
            .trim()
            .split(Regex("\\s+"))
            .map { LessonParadigmGenerator.cleanToken(it) }
            .filter { it.isNotBlank() }

        // Tap first expected token then undo with "Ой, ошибся"
        val firstToken = expectedTokens.first()
        composeRule.onAllNodesWithTag("pool_chip_$firstToken").onFirst().performClick()
        composeRule.onNodeWithTag("undo_last_word_button").assertIsEnabled().performClick()

        // Complete sentence properly and check manually (autoCheck = false)
        expectedTokens.forEach { tok ->
            composeRule.onAllNodesWithTag("pool_chip_$tok").onFirst().performClick()
        }
        composeRule.onNodeWithTag("exam_check_button").performClick()

        // Since autoAdvance = false, must tap "Дальше"
        composeRule.onNodeWithTag("exam_next_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("exam_progress_header").assertTextContains("Экзамен • Вопрос 2 из 30")
    }

    @Test
    fun examCompletion_isolatedGrading_persistsExamSession_andNavigatesRemediation() {
        viewModel.setAutoCheckEnabled(false)
        viewModel.setAutoAdvanceEnabled(false)

        runBlocking(Dispatchers.IO) {
            val l1 = db.lessonDao().getLessonById("lesson_1")!!.copy(
                isUnlocked = true,
                isCompleted = true,
                masteryScore = 4.8f,
                correctAnswersInLast100 = 96,
                totalAnswersInLast100 = 100
            )
            db.lessonDao().insertLesson(l1)
        }

        var started = false
        viewModel.startExam(setOf("lesson_1")) {
            started = true
        }

        var remediatedLesson: LessonEntity? = null
        composeRule.setContent {
            LanguageLearnerTheme {
                ExamScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onRemediateLesson = { remediatedLesson = it }
                )
            }
        }

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            started && viewModel.examState.value.tasks.size == 10
        }

        // Answer 7 correct and 3 incorrect via ViewModel exam state
        repeat(10) { idx ->
            val task = viewModel.examState.value.tasks[idx]
            viewModel.recordExamAnswer(task.lessonId, isCorrect = idx < 7)
            viewModel.advanceExamQuestion()
        }

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("exam_overall_grade").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("exam_overall_grade").assertTextContains("3.5 / 5.0")
        composeRule.onNodeWithText("Требует повторения").assertIsDisplayed()
        composeRule.onNodeWithTag("exam_remediate_lesson_1").assertIsDisplayed().performClick()
        assertEquals("lesson_1", remediatedLesson?.id)

        val (savedSession, liveLesson1) = runBlocking(Dispatchers.IO) {
            db.examDao().getLatestSession() to db.lessonDao().getLessonById("lesson_1")!!
        }
        assertNotNull(savedSession)
        assertEquals(10, savedSession!!.totalQuestions)
        assertEquals(7, savedSession.totalCorrect)
        assertEquals(3.5f, savedSession.overallGrade, 0.01f)
        // Training mastery MUST remain isolated at 4.8f
        assertEquals(4.8f, liveLesson1.masteryScore, 0.01f)
        assertEquals(96, liveLesson1.correctAnswersInLast100)
        assertEquals(100, liveLesson1.totalAnswersInLast100)
    }

    @Test
    fun examBackNavigation_midExam_showsAbortDialog_andDoesNotPersist() {
        var started = false
        viewModel.startExam(setOf("lesson_1")) {
            started = true
        }

        var backCalled = false
        composeRule.setContent {
            LanguageLearnerTheme {
                ExamScreen(
                    viewModel = viewModel,
                    onBack = { backCalled = true },
                    onRemediateLesson = {}
                )
            }
        }

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            started && viewModel.examState.value.tasks.size == 10
        }

        composeRule.onNodeWithTag("exam_back_button").performClick()
        composeRule.onNodeWithText("Прервать экзамен?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_abort_exam_button").performClick()

        assertTrue(backCalled)
        val savedSession = runBlocking(Dispatchers.IO) {
            db.examDao().getLatestSession()
        }
        assertNull(savedSession)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp")
    fun examSetupTab_inputModeChipsWrapWithoutClippingOnNarrowScreen() {
        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = viewModel,
                    onOpenLesson = {},
                    onOpenSrsReview = {},
                    onOpenImportExport = {},
                    onOpenExam = {}
                )
            }
        }

        composeRule.onNodeWithTag("tab_exam").performClick()
        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("exam_mode_KEYBOARD").fetchSemanticsNodes().isNotEmpty()
        }

        listOf(
            InputDifficultyMode.TILES to "Плитки",
            InputDifficultyMode.KEYBOARD to "Клавиатура",
            InputDifficultyMode.SPEECH to "Речь"
        ).forEach { (mode, label) ->
            composeRule.onNodeWithTag("exam_mode_${mode.name}").assertIsDisplayed()
            val labelNode = composeRule.onNodeWithText(label)
            labelNode.assertIsDisplayed()
            assertTrue(
                "Exam mode chip '$label' clipped on narrow screen",
                labelNode.getUnclippedBoundsInRoot().width > 20.dp
            )
        }

        composeRule.onNodeWithTag("exam_mode_KEYBOARD").performClick()
        assertEquals(InputDifficultyMode.KEYBOARD, viewModel.trainerSettings.value.inputDifficultyMode)
    }

    @Test
    fun sentencePracticeScreen_ignoresStaleActiveLesson_whenLaunchedForDifferentLesson() {
        val (lesson1, lesson2) = runBlocking(Dispatchers.IO) {
            val l1 = db.lessonDao().getLessonById("lesson_1")!!
            val l2 = db.lessonDao().getLessonById("lesson_2")!!.copy(isUnlocked = true)
            db.lessonDao().insertLesson(l2)
            l1 to l2
        }

        // Simulate prior session state where Lesson 1 was left as activeLesson
        viewModel.selectLesson(lesson1)
        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            viewModel.activeLesson.value?.id == "lesson_1"
        }

        composeRule.setContent {
            LanguageLearnerTheme {
                SentencePracticeScreen(
                    lesson = lesson2,
                    viewModel = viewModel,
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Lesson 2").assertIsDisplayed()
        composeRule.onNodeWithText("Lesson 1").assertDoesNotExist()
    }
}
