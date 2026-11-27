package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioController
import com.example.data.importer.CurriculumImporter
import com.example.data.importer.ImportResult
import com.example.data.local.AppDatabase
import com.example.data.model.GrammarGuideEntity
import com.example.data.model.LessonEntity
import com.example.data.model.MatrixCellStat
import com.example.data.model.SentenceEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.data.repository.CurriculumRepository
import com.example.data.settings.AccentPalette
import com.example.data.settings.InputDifficultyMode
import com.example.data.settings.TrainerSettings
import com.example.data.settings.TrainerSettingsRepository
import com.example.srs.ReviewGrade
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class LanguageLearnerViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repository = CurriculumRepository(db)
    val settingsRepository = TrainerSettingsRepository(application)
    val audioController = AudioController(application)

    val trainerSettings: StateFlow<TrainerSettings> = settingsRepository.settings

    val allLessons: StateFlow<List<LessonEntity>> = repository.allLessons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueSrsItems: StateFlow<List<SrsReviewEntity>> = repository.getDueSrsItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueSrsCount: StateFlow<Int> = repository.getDueSrsCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dueVerifyingItems: StateFlow<List<SrsReviewEntity>> = repository.getDueVerifyingItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueVerifyingCount: StateFlow<Int> = repository.getDueVerifyingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allSrsItems: StateFlow<List<SrsReviewEntity>> = repository.getAllSrsItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVocab: StateFlow<List<VocabItemEntity>> = repository.getAllVocab()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeLessonSrs = MutableStateFlow<List<SrsReviewEntity>>(emptyList())
    val activeLessonSrs: StateFlow<List<SrsReviewEntity>> = _activeLessonSrs.asStateFlow()

    private val _activeLesson = MutableStateFlow<LessonEntity?>(null)
    val activeLesson: StateFlow<LessonEntity?> = _activeLesson.asStateFlow()

    private val _activeVocab = MutableStateFlow<List<VocabItemEntity>>(emptyList())
    val activeVocab: StateFlow<List<VocabItemEntity>> = _activeVocab.asStateFlow()

    private val _activeGrammar = MutableStateFlow<GrammarGuideEntity?>(null)
    val activeGrammar: StateFlow<GrammarGuideEntity?> = _activeGrammar.asStateFlow()

    private val _activeSentences = MutableStateFlow<List<SentenceEntity>>(emptyList())
    val activeSentences: StateFlow<List<SentenceEntity>> = _activeSentences.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(settingsRepository.settings.value.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _dailyBlendedQueue = MutableStateFlow<List<SrsReviewEntity>>(emptyList())
    val dailyBlendedQueue: StateFlow<List<SrsReviewEntity>> = _dailyBlendedQueue.asStateFlow()

    private val _weakFilterCoords = MutableStateFlow<Set<String>>(emptySet())
    val weakFilterCoords: StateFlow<Set<String>> = _weakFilterCoords.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialDataLoaded()
        }
    }

    fun selectLesson(lesson: LessonEntity) {
        _activeLesson.value = lesson
        viewModelScope.launch {
            repository.getVocabForLesson(lesson.id).collect {
                _activeVocab.value = it
            }
        }
        viewModelScope.launch {
            repository.getGrammarGuideForLesson(lesson.id).collect {
                _activeGrammar.value = it
            }
        }
        viewModelScope.launch {
            repository.getSentencesForLesson(lesson.id).collect {
                _activeSentences.value = it
            }
        }
        viewModelScope.launch {
            repository.observeSrsForLesson(lesson.id).collect {
                _activeLessonSrs.value = it
            }
        }
        // Keep activeLesson updated with live changes from database
        viewModelScope.launch {
            repository.allLessons.collect { lessonsList ->
                val updated = lessonsList.firstOrNull { it.id == lesson.id }
                if (updated != null) {
                    _activeLesson.value = updated
                }
            }
        }
    }

    fun toggleDarkTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        settingsRepository.setDarkTheme(next)
    }

    fun setDarkTheme(enabled: Boolean) {
        _isDarkTheme.value = enabled
        settingsRepository.setDarkTheme(enabled)
    }

    fun setAutoCheckEnabled(enabled: Boolean) = settingsRepository.setAutoCheckEnabled(enabled)
    fun setAutoAdvanceEnabled(enabled: Boolean) = settingsRepository.setAutoAdvanceEnabled(enabled)
    fun setInputDifficultyMode(mode: InputDifficultyMode) = settingsRepository.setInputDifficultyMode(mode)
    fun setSpeakSelectedWordsEnabled(enabled: Boolean) = settingsRepository.setSpeakSelectedWordsEnabled(enabled)
    fun setSpeakFullSentenceEnabled(enabled: Boolean) = settingsRepository.setSpeakFullSentenceEnabled(enabled)
    fun setAccentPalette(palette: AccentPalette) = settingsRepository.setAccentPalette(palette)

    fun playAudio(text: String, audioUri: String? = null, isTargetLanguage: Boolean = true) {
        val locale = if (isTargetLanguage) Locale("sr", "RS") else Locale("ru", "RU")
        audioController.speak(text, audioUri, locale)
    }

    fun markWordIntroduced(vocab: VocabItemEntity) {
        viewModelScope.launch {
            repository.markWordIntroduced(vocab)
        }
    }

    fun recordWordAttempt(vocab: VocabItemEntity, isCorrect: Boolean, wordCardOpened: Boolean = false) {
        viewModelScope.launch {
            repository.recordWordAttempt(vocab, isCorrect = isCorrect, wordCardOpened = wordCardOpened)
        }
    }

    fun recordVerificationAttempt(item: SrsReviewEntity, isCorrect: Boolean, wordCardOpened: Boolean = false) {
        viewModelScope.launch {
            repository.recordWordAttemptById(item, isCorrect = isCorrect, wordCardOpened = wordCardOpened)
        }
    }

    fun recordReview(item: SrsReviewEntity, grade: ReviewGrade) {
        viewModelScope.launch {
            repository.recordSrsResult(item, grade)
            _dailyBlendedQueue.value = _dailyBlendedQueue.value.filterNot { it.id == item.id }
        }
    }

    /**
     * Records answer for lesson (from Sentence Practice or Vocab Drill).
     * Recalculates grade = (correct / 100) * 5.0 in the rolling 100 window.
     */
    fun recordAnswer(lessonId: String, isCorrect: Boolean) {
        viewModelScope.launch {
            repository.recordAnswer(lessonId, isCorrect)
            repository.evaluateTwoTierGates(lessonId)
        }
    }

    fun recordImplicitVocabAttempt(
        vocab: VocabItemEntity,
        isCorrect: Boolean,
        latencyMs: Long,
        isFirstAttemptInSession: Boolean
    ) {
        viewModelScope.launch {
            val rating = SpacedRepetitionAlgorithm.deriveVocabRating(isCorrect, latencyMs)
            repository.recordImplicitSrsAttempt(
                itemId = vocab.id,
                itemType = "VOCAB",
                lessonId = vocab.lessonId,
                prompt = vocab.targetWord,
                answer = vocab.sourceTranslation,
                secondaryText = vocab.targetWordLatin,
                rating = rating,
                isFirstAttemptInSession = isFirstAttemptInSession
            )
            if (isFirstAttemptInSession) {
                repository.refreshLessonVocabProgress(vocab.lessonId)
            }
        }
    }

    fun recordImplicitSentenceAttempt(
        sentence: SentenceEntity,
        isCorrect: Boolean,
        latencyMs: Long,
        tileReturns: Int,
        grammarOpenedMidAttempt: Boolean,
        isFirstAttemptInSession: Boolean
    ) {
        viewModelScope.launch {
            val rating = SpacedRepetitionAlgorithm.deriveSentenceRating(
                isCorrect = isCorrect,
                latencyMs = latencyMs,
                tileReturns = tileReturns,
                grammarOpenedMidAttempt = grammarOpenedMidAttempt
            )
            repository.recordImplicitSrsAttempt(
                itemId = sentence.id,
                itemType = "SENTENCE",
                lessonId = sentence.lessonId,
                prompt = sentence.sourceSentence,
                answer = sentence.targetSentence,
                secondaryText = sentence.targetSentenceLatin,
                rating = rating,
                isFirstAttemptInSession = isFirstAttemptInSession
            )
            if (isFirstAttemptInSession) {
                repository.recordSentenceAnswer(sentence.lessonId, isCorrect, isAssisted = grammarOpenedMidAttempt)
                repository.recordMatrixCellAttempt(
                    lessonId = sentence.lessonId,
                    coordinateKey = sentence.matrixCoordinateKey(),
                    isCorrect = isCorrect && !grammarOpenedMidAttempt,
                    latencyMs = latencyMs
                )
            }
        }
    }

    fun refreshDailyBlendedQueue() {
        viewModelScope.launch {
            _dailyBlendedQueue.value = repository.buildDailyBlendedReviewQueue()
        }
    }

    fun setWeakCellFilter(coords: Set<String>) {
        _weakFilterCoords.value = coords
    }

    fun clearWeakCellFilter() {
        _weakFilterCoords.value = emptySet()
    }

    fun parseMatrixStats(json: String): Map<String, MatrixCellStat> =
        repository.parseMatrixStats(json)

    suspend fun importData(content: String, format: String): ImportResult {
        val result = when (format.uppercase()) {
            "JSON" -> CurriculumImporter.parseJson(content)
            "CSV" -> CurriculumImporter.parseCsv(content)
            "XML" -> CurriculumImporter.parseXml(content)
            else -> ImportResult(message = "Unsupported format: $format")
        }

        if (result.lessons.isNotEmpty() || result.vocabItems.isNotEmpty()) {
            repository.importCurriculum(result)
        }
        return result
    }

    fun resetLessonProgress(lessonId: String) {
        viewModelScope.launch {
            repository.resetLessonProgress(lessonId)
        }
    }

    fun resetAllLearningProgress() {
        viewModelScope.launch {
            repository.resetAllLearningProgress()
        }
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            repository.clearAndResetToDefaults()
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioController.release()
    }
}
