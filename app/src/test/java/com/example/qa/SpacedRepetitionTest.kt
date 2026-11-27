package com.example.qa

import android.app.Application
import android.content.Context
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.data.repository.CurriculumRepository
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.screens.CurriculumScreen
import com.example.ui.screens.SpacedRepetitionScreen
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

/**
 * UI & integration suite for Polyglot Words 1d -> 2d -> 7d delayed verification
 * on [SpacedRepetitionScreen] and [CurriculumScreen].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h1200dp")
class SpacedRepetitionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: CurriculumRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("polyglot_trainer_settings", Context.MODE_PRIVATE).edit().clear().commit()
        db = AppDatabase.getInstance(app as Context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        repository = CurriculumRepository(db)
        runBlocking(Dispatchers.IO) {
            repository.ensureInitialDataLoaded()
        }
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    private fun seedSrsItems(vararg items: SrsReviewEntity) {
        runBlocking(Dispatchers.IO) {
            db.openHelper.writableDatabase.execSQL("DELETE FROM srs_reviews")
            if (items.isNotEmpty()) {
                db.srsDao().insertAll(items.toList())
            }
        }
    }

    private fun createViewModel(): LanguageLearnerViewModel {
        val vm = LanguageLearnerViewModel(app)
        ShadowTextToSpeech.getLastTextToSpeechInstance()?.let { tts ->
            Shadows.shadowOf(tts).onInitListener?.onInit(TextToSpeech.SUCCESS)
        }
        return vm
    }

    @Test
    fun `curriculum launcher counts only due VERIFYING items from unlocked lessons`() {
        val now = System.currentTimeMillis()
        val l1Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_1") }
        val l2Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_2") }
        val dueItem = l1Vocab[0]
        val futureItem = l1Vocab[1]
        val learningItem = l1Vocab[2]
        val learnedItem = l1Vocab[3]
        val lockedDueItem = l2Vocab[0]

        seedSrsItems(
            SrsReviewEntity(
                id = dueItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = dueItem.targetWord,
                answer = dueItem.sourceTranslation,
                secondaryText = dueItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 5_000L
            ),
            SrsReviewEntity(
                id = futureItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = futureItem.targetWord,
                answer = futureItem.sourceTranslation,
                secondaryText = futureItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_2D,
                points = 4,
                exposures = 5,
                verificationStage = 2,
                dueAt = now + 100_000_000L
            ),
            SrsReviewEntity(
                id = learningItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = learningItem.targetWord,
                answer = learningItem.sourceTranslation,
                secondaryText = learningItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_LEARNING,
                points = 3,
                exposures = 3
            ),
            SrsReviewEntity(
                id = learnedItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = learnedItem.targetWord,
                answer = learnedItem.sourceTranslation,
                secondaryText = learnedItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_LEARNED,
                points = 5,
                exposures = 7,
                verificationStage = 4
            ),
            SrsReviewEntity(
                id = lockedDueItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_2",
                prompt = lockedDueItem.targetWord,
                answer = lockedDueItem.sourceTranslation,
                secondaryText = lockedDueItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 5_000L
            )
        )

        val vm = createViewModel()
        val page = SpacedRepetitionPage(composeRule)

        composeRule.setContent {
            LanguageLearnerTheme {
                CurriculumScreen(
                    viewModel = vm,
                    onOpenLesson = {},
                    onOpenSrsReview = {},
                    onOpenImportExport = {}
                )
            }
        }

        page.tapSrsTab()
            .assertTextDisplayed("Повторение слов (1д • 2д • 7д)")
            .assertTextDisplayed("Начать повторение (1)")
            .assertStartReviewEnabled()
    }

    @Test
    fun `empty verification queue disables launcher button and renders Очередь чиста!`() {
        seedSrsItems()
        val vm = createViewModel()
        val page = SpacedRepetitionPage(composeRule)
        var navigatedBack = false
        var showLauncher by mutableStateOf(false)

        composeRule.setContent {
            LanguageLearnerTheme {
                if (showLauncher) {
                    CurriculumScreen(
                        viewModel = vm,
                        onOpenLesson = {},
                        onOpenSrsReview = {},
                        onOpenImportExport = {}
                    )
                } else {
                    SpacedRepetitionScreen(
                        viewModel = vm,
                        onBack = { navigatedBack = true }
                    )
                }
            }
        }

        page.assertEmptyQueueDisplayed()
            .assertLegacyControlsAbsent()
            .tapDoneBackButton()
        assertTrue(navigatedBack)

        showLauncher = true
        page.tapSrsTab()
            .assertStartReviewDisabled()
    }

    @Test
    fun `correct 2x2 verification advances 1d to 2d and 7d to LEARNED without manual grade buttons`() {
        val now = System.currentTimeMillis()
        val l1Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_1") }
        val v1d = l1Vocab[0]
        val v7d = l1Vocab[1]

        seedSrsItems(
            SrsReviewEntity(
                id = v1d.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = v1d.targetWord,
                answer = v1d.sourceTranslation,
                secondaryText = v1d.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 20_000L // earlier -> appears first
            ),
            SrsReviewEntity(
                id = v7d.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = v7d.targetWord,
                answer = v7d.sourceTranslation,
                secondaryText = v7d.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_7D,
                points = 4,
                exposures = 6,
                verificationStage = 3,
                dueAt = now - 10_000L // later -> appears second
            )
        )

        val vm = createViewModel()
        val page = SpacedRepetitionPage(composeRule)

        composeRule.setContent {
            LanguageLearnerTheme {
                SpacedRepetitionScreen(viewModel = vm, onBack = {})
            }
        }

        // Item 1: 1d verification
        page.assertStageBadge("1д")
            .assertPointsBadge(4)
            .assertPromptText(v1d.targetWordLatin.ifBlank { v1d.targetWord })
            .assertOptionCount(4)
            .assertLegacyControlsAbsent()

        composeRule.mainClock.autoAdvance = false
        page.tapOption(v1d.sourceTranslation)
            .advanceFrame()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) {
                db.srsDao().getSrsItemById(v1d.id)?.state == SpacedRepetitionAlgorithm.STATE_VERIFYING_2D
            }
        }
        val updated1d = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(v1d.id)!! }
        assertEquals(4, updated1d.points)
        assertEquals(2, updated1d.verificationStage)
        assertTrue(updated1d.dueAt > now + SpacedRepetitionAlgorithm.ONE_DAY_MS)

        page.advanceDelay(550L)

        // Item 2: 7d verification -> LEARNED (5 points)
        page.assertStageBadge("7д")
            .assertPointsBadge(4)
            .assertPromptText(v7d.targetWordLatin.ifBlank { v7d.targetWord })
            .tapOption(v7d.sourceTranslation)
            .advanceFrame()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) {
                db.srsDao().getSrsItemById(v7d.id)?.state == SpacedRepetitionAlgorithm.STATE_LEARNED
            }
        }
        val updated7d = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(v7d.id)!! }
        assertEquals(5, updated7d.points)
        assertEquals(Long.MAX_VALUE, updated7d.dueAt)

        composeRule.mainClock.autoAdvance = true
        page.advanceFrame()
            .assertEmptyQueueDisplayed()
    }

    @Test
    fun `wrong option and srs_peek_card_button deduct 2 points, demote to LEARNING, and open VocabWordCard`() {
        val now = System.currentTimeMillis()
        val l1Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_1") }
        val wrongItem = l1Vocab[0]
        val peekItem = l1Vocab[1]

        seedSrsItems(
            SrsReviewEntity(
                id = wrongItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = wrongItem.targetWord,
                answer = wrongItem.sourceTranslation,
                secondaryText = wrongItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_2D,
                points = 4,
                exposures = 5,
                verificationStage = 2,
                dueAt = now - 20_000L
            ),
            SrsReviewEntity(
                id = peekItem.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = peekItem.targetWord,
                answer = peekItem.sourceTranslation,
                secondaryText = peekItem.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 10_000L
            )
        )

        val vm = createViewModel()
        val page = SpacedRepetitionPage(composeRule)
        val vibratorShadow = Shadows.shadowOf(app.getSystemService(Vibrator::class.java))

        composeRule.setContent {
            LanguageLearnerTheme {
                SpacedRepetitionScreen(viewModel = vm, onBack = {})
            }
        }

        // First item: pick wrong distractor -> -2 points (4 -> 2), demote to LEARNING, reveal Word Card
        page.assertPromptText(wrongItem.targetWordLatin.ifBlank { wrongItem.targetWord })
        composeRule.mainClock.autoAdvance = false
        page.tapFirstWrongOption(wrongItem.sourceTranslation)
            .advanceFrame()
        assertEquals(120L, vibratorShadow.milliseconds)

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) {
                db.srsDao().getSrsItemById(wrongItem.id)?.points == 2
            }
        }
        val demotedWrong = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(wrongItem.id)!! }
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, demotedWrong.state)
        assertEquals(0, demotedWrong.verificationStage)
        assertTrue(demotedWrong.dueAt > 0L)

        page.advanceDelay(850L)
            .assertWordCardDisplayed(wrongItem.targetWordLatin.ifBlank { wrongItem.targetWord })
            .tapWordCardContinue()

        // Second item: peek Word Card mid-prompt -> -2 points (4 -> 2), demote to LEARNING
        page.assertPromptText(peekItem.targetWordLatin.ifBlank { peekItem.targetWord })
            .tapPeekCard()
            .assertWordCardDisplayed(peekItem.targetWordLatin.ifBlank { peekItem.targetWord })

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) {
                db.srsDao().getSrsItemById(peekItem.id)?.points == 2
            }
        }
        val demotedPeek = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(peekItem.id)!! }
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, demotedPeek.state)

        composeRule.mainClock.autoAdvance = true
        page.tapWordCardContinue()
            .assertEmptyQueueDisplayed()
    }

    @Test
    fun `autoAdvance false holds verification screen with srs_next_button and audio button plays TTS`() {
        val now = System.currentTimeMillis()
        val l1Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_1") }
        val v1 = l1Vocab[0]
        val v2 = l1Vocab[1]

        seedSrsItems(
            SrsReviewEntity(
                id = v1.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = v1.targetWord,
                answer = v1.sourceTranslation,
                secondaryText = v1.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 20_000L
            ),
            SrsReviewEntity(
                id = v2.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = v2.targetWord,
                answer = v2.sourceTranslation,
                secondaryText = v2.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 10_000L
            )
        )

        val vm = createViewModel()
        vm.setAutoAdvanceEnabled(false)
        val ttsShadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        val page = SpacedRepetitionPage(composeRule)

        composeRule.setContent {
            LanguageLearnerTheme {
                SpacedRepetitionScreen(viewModel = vm, onBack = {})
            }
        }

        val firstDisplay = v1.targetWordLatin.ifBlank { v1.targetWord }
        val secondDisplay = v2.targetWordLatin.ifBlank { v2.targetWord }

        page.assertPromptText(firstDisplay)
        composeRule.mainClock.autoAdvance = false
        page.tapSpeakerButton()
        assertEquals(firstDisplay, ttsShadow.lastSpokenText)

        page.tapOption(v1.sourceTranslation)
            .advanceDelay(2_000L)

        // Still on first word waiting for explicit Дальше
        page.assertPromptText(firstDisplay)
            .assertNextButtonDisplayed()
            .tapNextButton()
            .assertPromptText(secondDisplay)
    }

    @Test
    fun `round trip between CurriculumScreen launcher and SpacedRepetitionScreen updates remaining queue`() {
        val now = System.currentTimeMillis()
        val l1Vocab = runBlocking(Dispatchers.IO) { db.vocabDao().getVocabForLessonSync("lesson_1") }
        val v1 = l1Vocab[0]
        seedSrsItems(
            SrsReviewEntity(
                id = v1.id,
                itemType = "VOCAB",
                lessonId = "lesson_1",
                prompt = v1.targetWord,
                answer = v1.sourceTranslation,
                secondaryText = v1.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
                points = 4,
                exposures = 4,
                verificationStage = 1,
                dueAt = now - 5_000L
            )
        )

        val vm = createViewModel()
        val page = SpacedRepetitionPage(composeRule)
        var inReview by mutableStateOf(false)

        composeRule.setContent {
            LanguageLearnerTheme {
                if (inReview) {
                    SpacedRepetitionScreen(viewModel = vm, onBack = { inReview = false })
                } else {
                    CurriculumScreen(
                        viewModel = vm,
                        onOpenLesson = {},
                        onOpenSrsReview = { inReview = true },
                        onOpenImportExport = {}
                    )
                }
            }
        }

        page.tapSrsTab()
            .assertStartReviewEnabled()
            .tapStartReview()
            .assertPromptText(v1.targetWordLatin.ifBlank { v1.targetWord })
            .tapBackFromSrs()
            .tapSrsTab()
            .assertStartReviewEnabled()
    }
}
