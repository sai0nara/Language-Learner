package com.example.data.repository

import com.example.data.importer.ImportResult
import com.example.data.local.AppDatabase
import com.example.data.model.GrammarGuideEntity
import com.example.data.model.LessonAnswerEntity
import com.example.data.model.LessonEntity
import com.example.data.model.LessonStatus
import com.example.data.model.MatrixCellStat
import com.example.data.model.MatrixCellStatus
import com.example.data.model.SentenceEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.data.initial.InitialCurriculumData
import com.example.srs.ReviewGrade
import com.example.srs.SpacedRepetitionAlgorithm
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

class CurriculumRepository(private val db: AppDatabase) {
    val allLessons: Flow<List<LessonEntity>> = db.lessonDao().getAllLessons()

    fun getVocabForLesson(lessonId: String): Flow<List<VocabItemEntity>> =
        db.vocabDao().getVocabForLesson(lessonId)

    suspend fun getVocabForLessonSync(lessonId: String): List<VocabItemEntity> =
        db.vocabDao().getVocabForLessonSync(lessonId)

    fun getGrammarGuideForLesson(lessonId: String): Flow<GrammarGuideEntity?> =
        db.grammarDao().getGrammarGuideForLesson(lessonId)

    fun getSentencesForLesson(lessonId: String): Flow<List<SentenceEntity>> =
        db.sentenceDao().getSentencesForLesson(lessonId)

    fun getDueSrsItems(currentTimestamp: Long = System.currentTimeMillis()): Flow<List<SrsReviewEntity>> =
        db.srsDao().getDueItems(currentTimestamp)

    fun getDueSrsCount(currentTimestamp: Long = System.currentTimeMillis()): Flow<Int> =
        db.srsDao().getDueCount(currentTimestamp)

    fun getDueVerifyingItems(currentTimestamp: Long = System.currentTimeMillis()): Flow<List<SrsReviewEntity>> =
        db.srsDao().getDueVerifyingItems(currentTimestamp)

    fun getDueVerifyingCount(currentTimestamp: Long = System.currentTimeMillis()): Flow<Int> =
        db.srsDao().getDueVerifyingCount(currentTimestamp)

    fun observeSrsForLesson(lessonId: String): Flow<List<SrsReviewEntity>> =
        db.srsDao().observeSrsItemsByLesson(lessonId)

    fun getAllSrsItems(): Flow<List<SrsReviewEntity>> =
        db.srsDao().getAllSrsItems()

    fun getAllVocab(): Flow<List<VocabItemEntity>> =
        db.vocabDao().getAllVocab()

    suspend fun ensureInitialDataLoaded() = withContext(Dispatchers.IO) {
        val existing = db.lessonDao().getAllLessons().first()
        if (existing.isEmpty()) {
            val lessons = InitialCurriculumData.getInitialLessons()
            val vocab = InitialCurriculumData.getInitialVocab()
            val guides = InitialCurriculumData.getInitialGrammarGuides()
            val sentences = InitialCurriculumData.getInitialSentences()

            db.lessonDao().insertLessons(lessons)
            db.vocabDao().insertVocabItems(vocab)
            db.grammarDao().insertGrammarGuides(guides)
            db.sentenceDao().insertSentences(sentences)

            // Seed initial SRS cards from vocab (0-5 Polyglot Words state: UNSEEN)
            val nowMs = System.currentTimeMillis()
            val srsItems = vocab.mapIndexed { idx, v ->
                val ts = nowMs - (idx * 60_000L)
                SrsReviewEntity(
                    id = v.id,
                    itemType = "VOCAB",
                    lessonId = v.lessonId,
                    prompt = v.targetWord,
                    answer = v.sourceTranslation,
                    secondaryText = v.targetWordLatin,
                    repetition = 0,
                    intervalDays = 1,
                    easeFactor = 2.5f,
                    nextReviewTimestamp = ts,
                    state = "UNSEEN",
                    points = 0,
                    exposures = 0,
                    verificationStage = 0,
                    dueAt = ts
                )
            }
            db.srsDao().insertAll(srsItems)
        }
    }

    /**
     * Records a Sentence Practice attempt (assisted attempts grant 0 credit toward 4.5 / 5.0).
     */
    suspend fun recordSentenceAnswer(
        lessonId: String,
        isCorrect: Boolean,
        isAssisted: Boolean = false
    ): Float = recordAnswer(lessonId, isCorrect && !isAssisted)

    /**
     * Records an unassisted sentence answer (right or wrong) for the given lesson.
     * Keeps the last 100 answers, calculates score = (correctCount / 100) * 5.0.
     * When score >= 4.5 (90+ correct out of 100), unlocks the next lesson permanently.
     */
    suspend fun recordAnswer(lessonId: String, isCorrect: Boolean): Float = withContext(Dispatchers.IO) {
        val current = db.lessonDao().getLessonById(lessonId) ?: return@withContext 0f
        // 1. Record answer in history
        db.lessonAnswerDao().insertAnswer(
            LessonAnswerEntity(lessonId = lessonId, isCorrect = isCorrect)
        )

        // 2. Prune answers older than 100
        db.lessonAnswerDao().pruneOldAnswers(lessonId)

        // 3. Calculate score based on last 100
        val recentAnswers = db.lessonAnswerDao().getRecentAnswers(lessonId, limit = 100)
        val correctCount = recentAnswers.count { it.isCorrect }
        val totalCount = recentAnswers.size

        // Total count of right answers divided by 100 and multiplied by 5
        val score = ((correctCount.toFloat() / 100f) * 5.0f).coerceIn(0f, 5.0f)
        val isCompleted = score >= 4.5f

        db.lessonDao().updateGradeStats(
            id = lessonId,
            completed = isCompleted,
            score = score,
            correct = correctCount,
            total = totalCount
        )

        val updatedStatus = when {
            isCompleted -> LessonStatus.MASTERED.name
            !current.isUnlocked -> LessonStatus.LOCKED.name
            totalCount > 0 -> LessonStatus.IN_PROGRESS.name
            else -> LessonStatus.AVAILABLE.name
        }
        db.lessonDao().updatePolyglotProgress(
            id = lessonId,
            status = updatedStatus,
            completed = isCompleted,
            unlocked = current.isUnlocked,
            vocabMastery = current.vocabMastery,
            practiceScore = if (totalCount > 0) correctCount.toFloat() / totalCount.toFloat() else 0f,
            unresolvedLapses = current.unresolvedLapses,
            medianAssemblyMs = current.medianAssemblyMs,
            matrixStatsJson = current.matrixStatsJson
        )

        // If grade is 4.5 or higher, permanently unlock the next lesson
        if (isCompleted) {
            db.lessonDao().unlockLessonByOrder(current.orderIndex + 1)
        }

        score
    }

    suspend fun markWordIntroduced(
        vocab: VocabItemEntity,
        nowMs: Long = System.currentTimeMillis()
    ): SrsReviewEntity = withContext(Dispatchers.IO) {
        val existing = db.srsDao().getSrsItemById(vocab.id) ?: SrsReviewEntity(
            id = vocab.id,
            itemType = "VOCAB",
            lessonId = vocab.lessonId,
            prompt = vocab.targetWord,
            answer = vocab.sourceTranslation,
            secondaryText = vocab.targetWordLatin,
            nextReviewTimestamp = nowMs,
            state = SpacedRepetitionAlgorithm.STATE_UNSEEN,
            points = 0,
            exposures = 0,
            verificationStage = 0,
            dueAt = nowMs
        )
        val updated = SpacedRepetitionAlgorithm.markWordIntroduced(existing, nowMs)
        db.srsDao().insertOrUpdate(updated)
        updated
    }

    /**
     * Records a Polyglot Words 0-5 point attempt (isolated from lesson_answers).
     */
    suspend fun recordWordAttempt(
        vocab: VocabItemEntity,
        isCorrect: Boolean,
        wordCardOpened: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): SrsReviewEntity = withContext(Dispatchers.IO) {
        val existing = db.srsDao().getSrsItemById(vocab.id) ?: SrsReviewEntity(
            id = vocab.id,
            itemType = "VOCAB",
            lessonId = vocab.lessonId,
            prompt = vocab.targetWord,
            answer = vocab.sourceTranslation,
            secondaryText = vocab.targetWordLatin,
            nextReviewTimestamp = nowMs,
            state = SpacedRepetitionAlgorithm.STATE_UNSEEN,
            points = 0,
            exposures = 0,
            verificationStage = 0,
            dueAt = nowMs
        )
        val updated = SpacedRepetitionAlgorithm.applyWordAnswer(
            current = existing,
            isCorrect = isCorrect,
            wordCardOpened = wordCardOpened,
            nowMs = nowMs
        )
        db.srsDao().insertOrUpdate(updated)
        refreshLessonVocabProgress(vocab.lessonId)
        updated
    }

    suspend fun recordWordAttemptById(
        item: SrsReviewEntity,
        isCorrect: Boolean,
        wordCardOpened: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): SrsReviewEntity = withContext(Dispatchers.IO) {
        val latest = db.srsDao().getSrsItemById(item.id) ?: item
        val updated = SpacedRepetitionAlgorithm.applyWordAnswer(
            current = latest,
            isCorrect = isCorrect,
            wordCardOpened = wordCardOpened,
            nowMs = nowMs
        )
        db.srsDao().insertOrUpdate(updated)
        refreshLessonVocabProgress(updated.lessonId)
        updated
    }

    suspend fun recordSrsResult(item: SrsReviewEntity, grade: ReviewGrade) = withContext(Dispatchers.IO) {
        val updated = SpacedRepetitionAlgorithm.calculateFsrsNextReview(item, grade)
        db.srsDao().insertOrUpdate(updated)
    }

    /**
     * First-Attempt Scoring Guard:
     * Re-tests of AGAIN items within the same session do not inflate FSRS stability/intervals.
     */
    suspend fun recordImplicitSrsAttempt(
        itemId: String,
        itemType: String,
        lessonId: String,
        prompt: String,
        answer: String,
        secondaryText: String = "",
        rating: ReviewGrade,
        isFirstAttemptInSession: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (!isFirstAttemptInSession) return@withContext
        val existing = db.srsDao().getSrsItemById(itemId) ?: SrsReviewEntity(
            id = itemId,
            itemType = itemType,
            lessonId = lessonId,
            prompt = prompt,
            answer = answer,
            secondaryText = secondaryText,
            nextReviewTimestamp = nowMs
        )
        val updated = SpacedRepetitionAlgorithm.calculateFsrsNextReview(existing, rating, nowMs)
        db.srsDao().insertOrUpdate(updated)
    }

    suspend fun buildDailyBlendedReviewQueue(
        nowMs: Long = System.currentTimeMillis()
    ): List<SrsReviewEntity> = withContext(Dispatchers.IO) {
        val lessons = db.lessonDao().getAllLessons().first()
        val unlockedIds = lessons.filter { it.isUnlocked }.map { it.id }.toSet()
        val activeLesson = lessons.firstOrNull { it.isUnlocked && !it.isCompleted }
            ?: lessons.firstOrNull { it.isUnlocked }

        val allItems = db.srsDao().getAllSrsItemsSync()
        val overdue = allItems.filter { it.lessonId in unlockedIds && it.nextReviewTimestamp <= nowMs }
        val activeItems = if (activeLesson != null) {
            allItems.filter { it.lessonId == activeLesson.id }
        } else {
            emptyList()
        }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val reviewedToday = db.srsDao().countReviewedSince(cal.timeInMillis)
        SpacedRepetitionAlgorithm.buildDailyBlendedQueue(
            overdueItems = overdue,
            activeLessonItems = activeItems,
            reviewedTodayCount = reviewedToday,
            nowMs = nowMs
        )
    }

    private val matrixMutex = Mutex()

    fun parseMatrixStats(json: String): Map<String, MatrixCellStat> = parseMatrixStatsJson(json)

    suspend fun recordMatrixCellAttempt(
        lessonId: String,
        coordinateKey: String,
        isCorrect: Boolean,
        latencyMs: Long
    ) = withContext(Dispatchers.IO) {
        matrixMutex.withLock {
            val lesson = db.lessonDao().getLessonById(lessonId) ?: return@withContext
            val currentMap = parseMatrixStatsJson(lesson.matrixStatsJson).toMutableMap()
            val prev = currentMap[coordinateKey] ?: MatrixCellStat()
            val newAttempts = prev.attempts + 1
            val newCorrect = prev.correct + if (isCorrect) 1 else 0
            val newAccuracy = newCorrect.toFloat() / newAttempts.toFloat()
            val newAvgLatency = ((prev.avgLatencyMs * prev.attempts) + latencyMs) / newAttempts
            val cellStatus = computeCellStatus(newAttempts, newAccuracy, newAvgLatency)
            currentMap[coordinateKey] = MatrixCellStat(
                attempts = newAttempts,
                correct = newCorrect,
                accuracy = newAccuracy,
                avgLatencyMs = newAvgLatency,
                cellStatus = cellStatus
            )
            evaluateTwoTierGatesInternal(lesson.copy(matrixStatsJson = matrixStatsAdapter.toJson(currentMap)))
        }
    }

    suspend fun evaluateTwoTierGates(lessonId: String) = withContext(Dispatchers.IO) {
        matrixMutex.withLock {
            val lesson = db.lessonDao().getLessonById(lessonId) ?: return@withContext
            evaluateTwoTierGatesInternal(lesson)
        }
    }

    private suspend fun evaluateTwoTierGatesInternal(lesson: LessonEntity) {
        val vocabItems = db.vocabDao().getVocabForLessonSync(lesson.id)
        val srsItems = db.srsDao().getSrsItemsByLessonSync(lesson.id).filter { it.itemType == "VOCAB" }
        val totalPoints = srsItems.sumOf { it.points.coerceIn(0, 5) }
        val vocabLearnedPercent = if (vocabItems.isEmpty()) {
            0
        } else {
            kotlin.math.round((totalPoints.toDouble() / (vocabItems.size * 5.0)) * 100.0)
                .toInt()
                .coerceIn(0, 100)
        }
        val vocabMastery = vocabLearnedPercent / 100f

        val recent = db.lessonAnswerDao().getRecentAnswers(lesson.id, limit = 100)
        val practiceScore = if (recent.isEmpty()) {
            lesson.practiceScore
        } else {
            recent.count { it.isCorrect }.toFloat() / recent.size.toFloat()
        }
        val rollingScore = if (recent.isEmpty()) {
            lesson.masteryScore
        } else {
            (recent.count { it.isCorrect }.toFloat() / 100f) * 5.0f
        }
        val isCompleted = rollingScore >= 4.5f

        val matrixMap = parseMatrixStats(lesson.matrixStatsJson)
        val medianLatency = if (matrixMap.isEmpty()) {
            lesson.medianAssemblyMs
        } else {
            val sorted = matrixMap.values.filter { it.attempts > 0 }.map { it.avgLatencyMs }.sorted()
            if (sorted.isEmpty()) 0L else sorted[sorted.size / 2]
        }

        if (isCompleted) {
            db.lessonDao().unlockLessonByOrder(lesson.orderIndex + 1)
        }

        val newStatus = when {
            !lesson.isUnlocked -> LessonStatus.LOCKED.name
            isCompleted -> LessonStatus.MASTERED.name
            recent.isNotEmpty() || matrixMap.isNotEmpty() -> LessonStatus.IN_PROGRESS.name
            else -> LessonStatus.AVAILABLE.name
        }

        db.lessonDao().updatePolyglotProgress(
            id = lesson.id,
            status = newStatus,
            completed = isCompleted,
            unlocked = lesson.isUnlocked,
            vocabMastery = vocabMastery,
            practiceScore = practiceScore,
            unresolvedLapses = 0,
            medianAssemblyMs = medianLatency,
            matrixStatsJson = lesson.matrixStatsJson
        )
        db.lessonDao().updateVocabProgress(lesson.id, vocabLearnedPercent, vocabMastery)
    }

    suspend fun refreshLessonVocabProgress(lessonId: String): Int = withContext(Dispatchers.IO) {
        val vocabItems = db.vocabDao().getVocabForLessonSync(lessonId)
        val srsItems = db.srsDao().getSrsItemsByLessonSync(lessonId).filter { it.itemType == "VOCAB" }
        val totalPoints = srsItems.sumOf { it.points.coerceIn(0, 5) }
        val percent = if (vocabItems.isEmpty()) {
            0
        } else {
            kotlin.math.round((totalPoints.toDouble() / (vocabItems.size * 5.0)) * 100.0)
                .toInt()
                .coerceIn(0, 100)
        }
        db.lessonDao().updateVocabProgress(lessonId, percent, percent / 100f)
        percent
    }

    suspend fun resetLessonProgress(lessonId: String) = withContext(Dispatchers.IO) {
        db.lessonAnswerDao().clearAnswersForLesson(lessonId)
        db.lessonDao().resetLessonProgress(lessonId)
    }

    suspend fun resetAllLearningProgress(nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        db.lessonAnswerDao().clearAllAnswers()
        db.lessonDao().resetAllLearningProgress()
        db.srsDao().resetAllWordProgress(nowMs)
    }

    fun getWeakMatrixCoordinates(lesson: LessonEntity): Set<String> =
        parseMatrixStats(lesson.matrixStatsJson)
            .filterValues { it.cellStatus == MatrixCellStatus.WEAK }
            .keys

    fun filterWeakSentences(
        sentences: List<SentenceEntity>,
        weakCoords: Set<String>,
        limit: Int = 8
    ): List<SentenceEntity> =
        sentences.filter { it.matrixCoordinateKey() in weakCoords }.take(limit)

    companion object {
        const val MIN_PRACTICE_SAMPLE = 5

        private val sharedMoshi = Moshi.Builder().build()
        private val matrixStatsMapType = Types.newParameterizedType(
            Map::class.java,
            String::class.java,
            MatrixCellStat::class.java
        )
        val matrixStatsAdapter = sharedMoshi.adapter<Map<String, MatrixCellStat>>(matrixStatsMapType)

        fun parseMatrixStatsJson(json: String): Map<String, MatrixCellStat> {
            if (json.isBlank() || json == "{}") return emptyMap()
            return try {
                matrixStatsAdapter.fromJson(json) ?: emptyMap()
            } catch (_: Exception) {
                emptyMap()
            }
        }

        val ALL_MATRIX_COORDS = listOf(
            "PAST_AFFIRMATIVE", "PAST_NEGATIVE", "PAST_INTERROGATIVE",
            "PRESENT_AFFIRMATIVE", "PRESENT_NEGATIVE", "PRESENT_INTERROGATIVE",
            "FUTURE_AFFIRMATIVE", "FUTURE_NEGATIVE", "FUTURE_INTERROGATIVE"
        )

        fun computeCellStatus(attempts: Int, accuracy: Float, avgLatencyMs: Long): MatrixCellStatus = when {
            attempts < 3 -> MatrixCellStatus.UNTESTED
            accuracy < 0.70f -> MatrixCellStatus.WEAK
            accuracy >= 0.85f && avgLatencyMs <= 12_000L -> MatrixCellStatus.MASTERED
            else -> MatrixCellStatus.PROFICIENT
        }
    }

    suspend fun enrollInSrs(vocab: VocabItemEntity) = withContext(Dispatchers.IO) {
        val existing = db.srsDao().getSrsItemById(vocab.id)
        if (existing == null) {
            val nowMs = System.currentTimeMillis()
            val newItem = SrsReviewEntity(
                id = vocab.id,
                itemType = "VOCAB",
                lessonId = vocab.lessonId,
                prompt = vocab.targetWord,
                answer = vocab.sourceTranslation,
                secondaryText = vocab.targetWordLatin,
                repetition = 0,
                intervalDays = 1,
                easeFactor = 2.5f,
                nextReviewTimestamp = nowMs,
                state = "UNSEEN",
                points = 0,
                exposures = 0,
                verificationStage = 0,
                dueAt = nowMs
            )
            db.srsDao().insertOrUpdate(newItem)
        }
    }

    suspend fun importCurriculum(result: ImportResult) = withContext(Dispatchers.IO) {
        if (result.lessons.isNotEmpty()) {
            // Ensure first imported lesson is unlocked by default, subsequent lessons locked, and stats reset
            val adjusted = result.lessons.mapIndexed { idx, lesson ->
                val unlocked = idx == 0
                lesson.copy(
                    isUnlocked = unlocked,
                    isCompleted = false,
                    masteryScore = 0f,
                    correctAnswersInLast100 = 0,
                    totalAnswersInLast100 = 0,
                    vocabLearnedPercent = 0,
                    vocabMastery = 0f,
                    practiceScore = 0f,
                    status = if (unlocked) LessonStatus.AVAILABLE.name else LessonStatus.LOCKED.name
                )
            }
            db.lessonDao().insertLessons(adjusted)
        }
        if (result.vocabItems.isNotEmpty()) {
            db.vocabDao().insertVocabItems(result.vocabItems)
            val nowMs = System.currentTimeMillis()
            val srsItems = result.vocabItems.map { v ->
                SrsReviewEntity(
                    id = v.id,
                    itemType = "VOCAB",
                    lessonId = v.lessonId,
                    prompt = v.targetWord,
                    answer = v.sourceTranslation,
                    secondaryText = v.targetWordLatin,
                    repetition = 0,
                    intervalDays = 1,
                    easeFactor = 2.5f,
                    nextReviewTimestamp = nowMs,
                    state = "UNSEEN",
                    points = 0,
                    exposures = 0,
                    verificationStage = 0,
                    dueAt = nowMs
                )
            }
            db.srsDao().insertAll(srsItems)
        }
        if (result.grammarGuides.isNotEmpty()) {
            db.grammarDao().insertGrammarGuides(result.grammarGuides)
        }
        if (result.sentences.isNotEmpty()) {
            db.sentenceDao().insertSentences(result.sentences)
        }
    }

    suspend fun clearAndResetToDefaults() = withContext(Dispatchers.IO) {
        db.lessonDao().clearAll()
        ensureInitialDataLoaded()
    }
}
