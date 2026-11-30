package com.example.qa

import android.app.Application
import android.content.Context
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.LessonEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.data.repository.CurriculumRepository
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.screens.VocabDrillProgressBar
import com.example.ui.screens.VocabDrillScreen
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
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
 * Automated UI & behavioral suite for Polyglot Words ("Новые слова" / "Словарь")
 * verifying 15-word batches, Word Card intro/error reveal, +1/-2 points, and Словарь browsing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h1200dp")
class VocabDrillTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var repository: CurriculumRepository
    private lateinit var viewModel: LanguageLearnerViewModel
    private val activeTestLesson = mutableStateOf<LessonEntity?>(null)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(com.example.data.settings.TrainerSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        db = AppDatabase.getInstance(app as Context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        repository = CurriculumRepository(db)
        viewModel = LanguageLearnerViewModel(app)
        ShadowTextToSpeech.getLastTextToSpeechInstance()?.let { tts ->
            Shadows.shadowOf(tts).onInitListener?.onInit(TextToSpeech.SUCCESS)
        }
    }

    @After
    fun tearDown() {
        composeRule.mainClock.autoAdvance = true
        viewModel.viewModelScope.cancel()
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    private fun buildLesson(
        id: String = "qa_vd_lesson_1",
        orderIndex: Int = 100
    ) = LessonEntity(
        id = id,
        orderIndex = orderIndex,
        title = "QA Vocab Lesson $orderIndex",
        subtitle = "QA Subtitle",
        grammarFocus = "QA Grammar",
        isUnlocked = true
    )

    private fun buildVocabItem(
        id: String = "qa_vd_item_1",
        lessonId: String = "qa_vd_lesson_1",
        targetWord: String = "здраво",
        targetWordLatin: String = "zdravo",
        sourceTranslation: String = "привет",
        partOfSpeech: String = "Междометие",
        exampleSentence: String = "Zdravo, prijatelju!",
        distractorsJson: String = """["пока","да","нет"]"""
    ) = VocabItemEntity(
        id = id,
        lessonId = lessonId,
        targetWord = targetWord,
        targetWordLatin = targetWordLatin,
        sourceTranslation = sourceTranslation,
        partOfSpeech = partOfSpeech,
        exampleSentence = exampleSentence,
        distractorsJson = distractorsJson
    )

    private fun launchVocabDrill(
        lesson: LessonEntity,
        items: List<VocabItemEntity>,
        srsItems: List<SrsReviewEntity> = items.map {
            SrsReviewEntity(
                id = it.id,
                itemType = "VOCAB",
                lessonId = lesson.id,
                prompt = it.targetWord,
                answer = it.sourceTranslation,
                secondaryText = it.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_UNSEEN,
                points = 0,
                exposures = 0,
                verificationStage = 0,
                dueAt = 1_000L
            )
        },
        onBack: () -> Unit = {}
    ): VocabDrillPage {
        composeRule.mainClock.autoAdvance = true
        if (activeTestLesson.value != null) {
            viewModel.viewModelScope.cancel()
            viewModel = LanguageLearnerViewModel(app)
        }
        runBlocking(Dispatchers.IO) {
            db.lessonDao().insertLesson(lesson)
            if (items.isNotEmpty()) db.vocabDao().insertVocabItems(items)
            if (srsItems.isNotEmpty()) db.srsDao().insertAll(srsItems)
        }
        viewModel.selectLesson(lesson)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            viewModel.activeVocab.value.map { it.id }.toSet() == items.map { it.id }.toSet() &&
                viewModel.activeLessonSrs.value.map { it.id }.toSet() == srsItems.map { it.id }.toSet()
        }
        val firstMount = activeTestLesson.value == null
        activeTestLesson.value = lesson
        if (firstMount) {
            composeRule.setContent {
                val currentLesson = activeTestLesson.value
                if (currentLesson != null) {
                    key(currentLesson.id) {
                        LanguageLearnerTheme {
                            VocabDrillScreen(
                                lesson = currentLesson,
                                viewModel = viewModel,
                                onBack = onBack
                            )
                        }
                    }
                }
            }
        }
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        return VocabDrillPage(composeRule)
    }

    @Test
    fun `empty lesson renders explicit empty state without crashing`() {
        val lesson = buildLesson(id = "qa_vd_empty")
        val page = launchVocabDrill(lesson, emptyList(), emptyList())
        page.assertEmptyStateDisplayed()
    }

    @Test
    fun `unseen word introduces Word Card first without penalty then transitions to 2x2 quiz`() {
        val lesson = buildLesson()
        val item = buildVocabItem()
        val page = launchVocabDrill(lesson, listOf(item))

        // Unseen word opens Word Card first
        page.assertWordCardDisplayed("zdravo")
            .assertTextDisplayed("привет")
            .assertTextDisplayed("Zdravo, prijatelju!", substring = true)
            .tapWordCardContinue()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)?.exposures == 1 }
        }
        val afterIntro = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)!! }
        assertEquals(0, afterIntro.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, afterIntro.state)

        page.assertWordCardAbsent()
            .assertTargetWordDisplayed("zdravo")
            .assertWordPointsBadge(0)
            .assertOptionCount(4)
    }

    @Test
    fun `4 unassisted correct answers graduate word to VERIFYING_1D and isolate lesson_answers`() {
        val lesson = buildLesson()
        val item = buildVocabItem()
        val learningSrs = SrsReviewEntity(
            id = item.id,
            itemType = "VOCAB",
            lessonId = lesson.id,
            prompt = item.targetWord,
            answer = item.sourceTranslation,
            secondaryText = item.targetWordLatin,
            state = SpacedRepetitionAlgorithm.STATE_LEARNING,
            points = 0,
            exposures = 1
        )
        val page = launchVocabDrill(lesson, listOf(item), listOf(learningSrs))
        val vibratorShadow = Shadows.shadowOf(app.getSystemService(Vibrator::class.java))

        composeRule.mainClock.autoAdvance = false
        for (expectedPoints in 1..4) {
            page.tapOption("привет")
                .advanceFrame()
            assertEquals(40L, vibratorShadow.milliseconds)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                ShadowLooper.idleMainLooper()
                runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)?.points == expectedPoints }
            }
            page.advanceDelay(550L)
        }

        val graduated = runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)!! }
        assertEquals(4, graduated.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, graduated.state)
        assertEquals(1, graduated.verificationStage)
        assertEquals(0, runBlocking(Dispatchers.IO) { db.lessonDao().getLessonById(lesson.id)!!.totalAnswersInLast100 })
        assertEquals(80, runBlocking(Dispatchers.IO) { db.lessonDao().getLessonById(lesson.id)!!.vocabLearnedPercent })

        composeRule.mainClock.autoAdvance = true
        page.advanceFrame()
            .assertBatchCompleteDisplayed()
    }

    @Test
    fun `wrong option and mid-prompt Word Card peek deduct 2 points clamped at 0 and open Word Card`() {
        val lesson = buildLesson()
        val item = buildVocabItem()
        val srs = SrsReviewEntity(
            id = item.id,
            itemType = "VOCAB",
            lessonId = lesson.id,
            prompt = item.targetWord,
            answer = item.sourceTranslation,
            secondaryText = item.targetWordLatin,
            state = SpacedRepetitionAlgorithm.STATE_LEARNING,
            points = 3,
            exposures = 3
        )
        val page = launchVocabDrill(lesson, listOf(item), listOf(srs))
        val vibratorShadow = Shadows.shadowOf(app.getSystemService(Vibrator::class.java))

        composeRule.mainClock.autoAdvance = false
        page.assertWordPointsBadge(3)
            .tapOption("пока")
            .advanceFrame()
        assertEquals(120L, vibratorShadow.milliseconds)

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)?.points == 1 }
        }
        page.advanceDelay(850L)
            .assertWordCardDisplayed("zdravo")
            .tapWordCardContinue()
            .assertWordPointsBadge(1)

        // Mid-prompt Word Card peek drops 1 -> 0 (clamped)
        page.tapPeekCardButton()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(item.id)?.points == 0 }
        }
        page.assertWordCardDisplayed("zdravo")
            .tapWordCardContinue()
            .assertWordPointsBadge(0)
    }

    @Test
    fun `browsing Словарь tab displays all words and never penalizes points`() {
        val lesson = buildLesson()
        val items = (1..22).map { idx ->
            buildVocabItem(
                id = "w_$idx",
                targetWord = "слово_$idx",
                targetWordLatin = "slovo_$idx",
                sourceTranslation = "перевод_$idx"
            )
        }
        val srs = items.mapIndexed { idx, it ->
            SrsReviewEntity(
                id = it.id,
                itemType = "VOCAB",
                lessonId = lesson.id,
                prompt = it.targetWord,
                answer = it.sourceTranslation,
                secondaryText = it.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_LEARNING,
                points = if (idx == 0) 3 else 0,
                exposures = 1
            )
        }
        val page = launchVocabDrill(lesson, items, srs)
        val ttsShadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())

        page.tapDictionaryTab()
            .assertDictionaryRowDisplayed("w_1", expectedPoints = 3)

        composeRule.onNodeWithTag("dict_audio_w_1").performClick()
        assertEquals("slovo_1", ttsShadow.lastSpokenText)
        assertEquals(3, runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById("w_1")!!.points })

        page.enterDictionarySearch("slovo_21")
            .assertDictionaryRowDisplayed("w_21", expectedPoints = 0)
            .assertTextDisplayed("перевод_21")
    }

    @Test
    fun `20 unseen words cap active batch at 15 and replenish with 16th when one reaches 4 points`() {
        val lesson = buildLesson()
        val items = (1..20).map { idx ->
            buildVocabItem(
                id = "b_$idx",
                targetWord = "реч_$idx",
                targetWordLatin = "rec_${idx.toString().padStart(2, '0')}",
                sourceTranslation = "слово_$idx"
            )
        }
        val srs = items.map {
            SrsReviewEntity(
                id = it.id,
                itemType = "VOCAB",
                lessonId = lesson.id,
                prompt = it.targetWord,
                answer = it.sourceTranslation,
                secondaryText = it.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_LEARNING,
                points = 3,
                exposures = 3
            )
        }
        val page = launchVocabDrill(lesson, items, srs)

        val firstWord = page.currentTargetWord()
        val firstItem = items.first { it.targetWordLatin == firstWord }
        page.tapOption(firstItem.sourceTranslation)

        composeRule.waitUntil(timeoutMillis = 5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) { db.srsDao().getSrsItemById(firstItem.id)?.points == 4 }
        }
        val remainingActive = runBlocking(Dispatchers.IO) {
            SpacedRepetitionAlgorithm.selectActiveVocabBatch(db.srsDao().getSrsItemsByLessonSync(lesson.id))
        }
        assertEquals(15, remainingActive.size)
        assertTrue(remainingActive.none { it.id == firstItem.id })
    }

    @Test
    fun `autoAdvanceEnabled false holds evaluated state until Next button is tapped`() {
        viewModel.setAutoAdvanceEnabled(false)
        val lesson = buildLesson()
        val item1 = buildVocabItem(id = "a1", targetWord = "данас", targetWordLatin = "danas", sourceTranslation = "сегодня")
        val item2 = buildVocabItem(id = "a2", targetWord = "сутра", targetWordLatin = "sutra", sourceTranslation = "завтра")
        val srs = listOf(item1, item2).map {
            SrsReviewEntity(
                id = it.id,
                itemType = "VOCAB",
                lessonId = lesson.id,
                prompt = it.targetWord,
                answer = it.sourceTranslation,
                secondaryText = it.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_LEARNING,
                points = 0,
                exposures = 1
            )
        }
        val page = launchVocabDrill(lesson, listOf(item1, item2), srs)

        val currentWord = page.currentTargetWord()
        val answer = if (currentWord == "danas") "сегодня" else "завтра"
        composeRule.mainClock.autoAdvance = false
        page.tapOption(answer)
            .advanceDelay(2_000L)

        // Still on same word waiting for explicit Next tap
        page.assertTargetWordDisplayed(currentWord)
            .assertNextButtonDisplayed()
            .tapNextButton()

        assertTrue(page.currentTargetWord() != currentWord)
    }

    @Test
    fun `progress bar clamps at 100 percent`() {
        composeRule.setContent {
            LanguageLearnerTheme {
                VocabDrillProgressBar(vocabLearnedPercent = 100, learnedOrVerifyingCount = 12, totalWords = 10)
            }
        }
        composeRule.waitForIdle()
        VocabDrillPage(composeRule).assertProgressDisplayed("100%")
    }
}
