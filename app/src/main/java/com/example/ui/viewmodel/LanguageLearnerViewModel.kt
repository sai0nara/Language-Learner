package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioController
import com.example.data.generator.ExamTask
import com.example.data.generator.ExamTaskGenerator
import com.example.data.importer.CurriculumImporter
import com.example.data.importer.ImportResult
import com.example.data.local.AppDatabase
import com.example.data.model.ExamSessionEntity
import com.example.data.model.GrammarGuideEntity
import com.example.data.model.LessonEntity
import com.example.data.model.MatrixCellStat
import com.example.data.model.SentenceEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.data.repository.CurriculumRepository
import com.example.data.settings.AccentPalette
import com.example.data.settings.InputDifficultyMode
import com.example.data.settings.TrainerSettings
import com.example.data.settings.TrainerSettingsRepository
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

@JsonClass(generateAdapter = true)
data class LessonExamResult(
    val lessonId: String,
    val orderIndex: Int,
    val lessonTitle: String,
    val correct: Int,
    val total: Int,
    val grade: Float
)

data class ExamUiState(
    val isActive: Boolean = false,
    val isFinished: Boolean = false,
    val tasks: List<ExamTask> = emptyList(),
    val currentIndex: Int = 0,
    val perLessonCorrect: Map<String, Int> = emptyMap(),
    val perLessonTotal: Map<String, Int> = emptyMap(),
    val results: List<LessonExamResult> = emptyList(),
    val totalCorrect: Int = 0,
    val totalQuestions: Int = 0,
    val overallGrade: Float = 0f,
    val excludedEmptyLessonTitles: List<String> = emptyList()
)

class LanguageLearnerViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val repository = CurriculumRepository(db)
    val settingsRepository = TrainerSettingsRepository(application)
    val audioController = AudioController(application)

    val trainerSettings: StateFlow<TrainerSettings> = settingsRepository.settings

    val allLessons: StateFlow<List<LessonEntity>> = repository.allLessons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private val _weakFilterCoords = MutableStateFlow<Set<String>>(emptySet())
    val weakFilterCoords: StateFlow<Set<String>> = _weakFilterCoords.asStateFlow()

    val recentExams: StateFlow<List<ExamSessionEntity>> = repository.getAllExamSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _examState = MutableStateFlow(ExamUiState())
    val examState: StateFlow<ExamUiState> = _examState.asStateFlow()

    private val moshi = Moshi.Builder().build()
    private val lessonExamResultListType = Types.newParameterizedType(List::class.java, LessonExamResult::class.java)
    private val lessonExamResultAdapter = moshi.adapter<List<LessonExamResult>>(lessonExamResultListType)

    private val lessonObserverJobs = mutableListOf<Job>()

    init {
        viewModelScope.launch {
            repository.ensureInitialDataLoaded()
        }
    }

    fun selectLesson(lesson: LessonEntity) {
        lessonObserverJobs.forEach { it.cancel() }
        lessonObserverJobs.clear()

        _activeLesson.value = lesson
        lessonObserverJobs += viewModelScope.launch {
            repository.getVocabForLesson(lesson.id).collect {
                _activeVocab.value = it
            }
        }
        lessonObserverJobs += viewModelScope.launch {
            repository.getGrammarGuideForLesson(lesson.id).collect {
                _activeGrammar.value = it
            }
        }
        lessonObserverJobs += viewModelScope.launch {
            repository.getSentencesForLesson(lesson.id).collect {
                _activeSentences.value = it
            }
        }
        lessonObserverJobs += viewModelScope.launch {
            repository.observeSrsForLesson(lesson.id).collect {
                _activeLessonSrs.value = it
            }
        }
        // Keep activeLesson updated with live changes from database
        lessonObserverJobs += viewModelScope.launch {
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
        val locale = if (isTargetLanguage) Locale.forLanguageTag("sr-RS") else Locale.forLanguageTag("ru-RU")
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

    fun recordImplicitSentenceAttempt(
        sentence: SentenceEntity,
        isCorrect: Boolean,
        latencyMs: Long,
        tileReturns: Int,
        grammarOpenedMidAttempt: Boolean,
        isFirstAttemptInSession: Boolean
    ) {
        viewModelScope.launch {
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

    fun parsePerLessonGrades(json: String): List<LessonExamResult> {
        if (json.isBlank()) return emptyList()
        return try {
            lessonExamResultAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializePerLessonGrades(results: List<LessonExamResult>): String =
        lessonExamResultAdapter.toJson(results)

    fun startExam(selectedLessonIds: Set<String>, onStarted: () -> Unit = {}) {
        viewModelScope.launch {
            val allUnlocked = repository.allLessons.first()
                .filter { it.isUnlocked && it.id in selectedLessonIds }
                .sortedBy { it.orderIndex }

            val sentencesByLesson = withContext(Dispatchers.IO) {
                allUnlocked.associate { lesson ->
                    lesson.id to repository.getSentencesForLessonSync(lesson.id)
                }
            }
            val generated = ExamTaskGenerator.generateExamTasks(
                selectedLessons = allUnlocked,
                sentencesByLesson = sentencesByLesson,
                tasksPerLesson = 10
            )
            if (generated.tasks.isEmpty()) {
                _examState.value = ExamUiState(
                    isActive = false,
                    excludedEmptyLessonTitles = generated.excludedEmptyLessons.map { it.title }
                )
                return@launch
            }
            _examState.value = ExamUiState(
                isActive = true,
                isFinished = false,
                tasks = generated.tasks,
                currentIndex = 0,
                totalQuestions = generated.tasks.size,
                excludedEmptyLessonTitles = generated.excludedEmptyLessons.map { it.title }
            )
            onStarted()
        }
    }

    fun recordExamAnswer(lessonId: String, isCorrect: Boolean) {
        val current = _examState.value
        val updatedTotal = current.perLessonTotal.toMutableMap().apply {
            this[lessonId] = (this[lessonId] ?: 0) + 1
        }
        val updatedCorrect = current.perLessonCorrect.toMutableMap().apply {
            if (isCorrect) {
                this[lessonId] = (this[lessonId] ?: 0) + 1
            } else {
                putIfAbsent(lessonId, this[lessonId] ?: 0)
            }
        }
        val totalCorrect = current.totalCorrect + if (isCorrect) 1 else 0
        _examState.value = current.copy(
            perLessonCorrect = updatedCorrect,
            perLessonTotal = updatedTotal,
            totalCorrect = totalCorrect
        )
    }

    fun advanceExamQuestion() {
        val current = _examState.value
        if (!current.isActive || current.isFinished) return
        val nextIndex = current.currentIndex + 1
        if (nextIndex < current.tasks.size) {
            _examState.value = current.copy(currentIndex = nextIndex)
            return
        }

        val totalQ = current.tasks.size
        val totalCorrect = current.totalCorrect
        val overallGrade = if (totalQ > 0) (totalCorrect.toFloat() / totalQ.toFloat()) * 5.0f else 0f

        val lessonMetaById = current.tasks.associateBy { it.lessonId }
        val results = lessonMetaById.keys
            .map { lessonId ->
                val meta = lessonMetaById.getValue(lessonId)
                val lTotal = current.perLessonTotal[lessonId] ?: current.tasks.count { it.lessonId == lessonId }
                val lCorrect = current.perLessonCorrect[lessonId] ?: 0
                val lGrade = if (lTotal > 0) (lCorrect.toFloat() / lTotal.toFloat()) * 5.0f else 0f
                LessonExamResult(
                    lessonId = lessonId,
                    orderIndex = meta.lessonOrderIndex,
                    lessonTitle = meta.lessonTitle,
                    correct = lCorrect,
                    total = lTotal,
                    grade = lGrade
                )
            }
            .sortedBy { it.orderIndex }

        _examState.value = current.copy(
            isFinished = true,
            results = results,
            overallGrade = overallGrade
        )

        val session = ExamSessionEntity(
            id = UUID.randomUUID().toString(),
            completedAt = System.currentTimeMillis(),
            totalQuestions = totalQ,
            totalCorrect = totalCorrect,
            overallGrade = overallGrade,
            perLessonGradesJson = serializePerLessonGrades(results)
        )
        viewModelScope.launch {
            repository.saveExamSession(session)
        }
    }

    fun abortExam() {
        _examState.value = ExamUiState()
    }

    internal fun clearForTesting() {
        lessonObserverJobs.forEach { it.cancel() }
        lessonObserverJobs.clear()
        viewModelScope.coroutineContext[Job]?.cancel()
        audioController.release()
    }

    override fun onCleared() {
        super.onCleared()
        lessonObserverJobs.forEach { it.cancel() }
        lessonObserverJobs.clear()
        audioController.release()
    }
}
