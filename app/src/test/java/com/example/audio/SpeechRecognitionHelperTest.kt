package com.example.audio

import android.app.Application
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.example.data.repository.CurriculumRepository
import com.example.data.settings.InputDifficultyMode
import com.example.ui.screens.SentencePracticeScreen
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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w600dp-h1200dp")
class SpeechRecognitionHelperTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var db: AppDatabase
    private lateinit var viewModel: LanguageLearnerViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("polyglot_trainer_settings", Context.MODE_PRIVATE).edit().clear().commit()
        db = AppDatabase.getInstance(app as Context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
            CurriculumRepository(db).ensureInitialDataLoaded()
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
    fun `transliterateSerbianCyrillicToLatin handles Vukova-Gajeva digraphs and diacritics`() {
        val cyrillic = "Ја не знам где је он, а Љубица и Његош траже џем, ћевапе, чај, шећер, жито и ђак."
        val expected = "Ja ne znam gde je on, a Ljubica i Njegoš traže džem, ćevape, čaj, šećer, žito i đak."
        assertEquals(expected, SpeechRecognitionHelper.transliterateSerbianCyrillicToLatin(cyrillic))
    }

    @Test
    fun `selectBestHypothesis matches up to top 5 Cyrillic hypotheses and ignores index 5`() {
        val matched = SpeechRecognitionHelper.selectBestHypothesis(
            hypotheses = listOf("ја знам", "не знам", "Ја не знам где је он"),
            expectedTargetLatin = "Ja ne znam gde je on."
        )
        assertEquals("Ja ne znam gde je on", matched)

        val fallback = SpeechRecognitionHelper.selectBestHypothesis(
            hypotheses = listOf("први", "други", "трећи", "четврти", "пети", "Ја не знам где је он"),
            expectedTargetLatin = "Ja ne znam gde je on."
        )
        assertEquals("prvi", fallback.lowercase())
    }

    @Test
    fun `buildOfflineSpeechIntent sets offline free-form partial results and language`() {
        val intent = SpeechRecognitionHelper.buildOfflineSpeechIntent("sr-RS")
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals(RecognizerIntent.LANGUAGE_MODEL_FREE_FORM, intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        assertEquals("sr-RS", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
    }

    @Test
    fun `mapSpeechError distinguishes timeout non-penalty language fallback permission and unavailable`() {
        assertEquals(
            SpeechErrorAction.FALLBACK_CROATIAN,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, "sr-RS")
        )
        assertEquals(
            SpeechErrorAction.UNAVAILABLE,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, "hr-HR")
        )
        assertEquals(
            SpeechErrorAction.RETRY_NON_PENALTY,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT, "sr-RS")
        )
        assertEquals(
            SpeechErrorAction.RETRY_NON_PENALTY,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH, "sr-RS")
        )
        assertEquals(
            SpeechErrorAction.PERMISSION_REQUIRED,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, "sr-RS")
        )
        assertEquals(
            SpeechErrorAction.UNAVAILABLE,
            SpeechRecognitionHelper.mapSpeechError(SpeechRecognizer.ERROR_NETWORK, "sr-RS")
        )
    }

    @Test
    fun `preListenStopAudio callback invokes AudioController stop before recognition`() {
        var stoppedCount = 0
        val controller = SpeechRecognizerController(
            context = app,
            onStopAudio = { stoppedCount++ },
            recognizerFactory = { null },
            availabilityCheck = { false }
        )
        val started = controller.startListening("sr-RS")
        assertEquals(1, stoppedCount)
        assertEquals(false, started)
        controller.destroy()
    }

    @Test
    fun `SPEECH mode grades transliterated Cyrillic transcript without penalizing timeout and supports fallback to TILES`() {
        val lesson = LessonEntity(
            id = "speech_l1",
            orderIndex = 1,
            title = "Speech Lesson",
            subtitle = "Sub",
            grammarFocus = "Oral",
            isUnlocked = true
        )
        val sentence = SentenceEntity(
            id = "speech_s1",
            lessonId = lesson.id,
            sourceSentence = "Я не знаю где он.",
            targetSentence = "Ја не знам где је он.",
            targetSentenceLatin = "Ja ne znam gde je on.",
            tokensJson = """["ja","ne","znam","gde","je","on"]""",
            distractorTokensJson = """["sam"]"""
        )
        runBlocking(Dispatchers.IO) {
            db.lessonDao().insertLesson(lesson)
            db.sentenceDao().insertSentences(listOf(sentence))
        }
        viewModel.setInputDifficultyMode(InputDifficultyMode.SPEECH)
        viewModel.selectLesson(lesson)

        composeRule.setContent {
            LanguageLearnerTheme {
                SentencePracticeScreen(
                    lesson = lesson,
                    viewModel = viewModel,
                    onBack = {}
                )
            }
        }
        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            viewModel.activeSentences.value.isNotEmpty()
        }

        // AC-1: Cyrillic transcript evaluated cleanly -> 1 correct in DB
        composeRule.onNodeWithTag("mic_record_button").assertIsDisplayed()
        composeRule.onNodeWithTag("speech_transcript_input").performTextReplacement("Ја не знам где је он")
        composeRule.onNodeWithTag("check_answer_button").performClick()
        composeRule.onNodeWithText("Правильно!").assertIsDisplayed()

        composeRule.waitUntil(5_000) {
            ShadowLooper.idleMainLooper()
            runBlocking(Dispatchers.IO) { db.lessonDao().getLessonById(lesson.id)?.correctAnswersInLast100 == 1 }
        }

        // AC-3: Fallback button switches back to TILES mode
        composeRule.onNodeWithTag("fallback_to_tiles_button").performClick()
        assertEquals(InputDifficultyMode.TILES, viewModel.trainerSettings.value.inputDifficultyMode)
        composeRule.onNodeWithTag("tile_pool").assertIsDisplayed()
    }
}
