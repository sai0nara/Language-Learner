package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.LessonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonDao {
    @Query("SELECT * FROM lessons ORDER BY orderIndex ASC")
    fun getAllLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE id = :id LIMIT 1")
    suspend fun getLessonById(id: String): LessonEntity?

    @Query("SELECT * FROM lessons WHERE orderIndex = :orderIndex LIMIT 1")
    suspend fun getLessonByOrder(orderIndex: Int): LessonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLesson(lesson: LessonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Update
    suspend fun updateLesson(lesson: LessonEntity)

    @Query("UPDATE lessons SET isCompleted = :completed, masteryScore = :score, correctAnswersInLast100 = :correct, totalAnswersInLast100 = :total WHERE id = :id")
    suspend fun updateGradeStats(id: String, completed: Boolean, score: Float, correct: Int, total: Int)

    @Query("UPDATE lessons SET isUnlocked = 1, status = CASE WHEN status = 'LOCKED' THEN 'AVAILABLE' ELSE status END WHERE orderIndex = :orderIndex")
    suspend fun unlockLessonByOrder(orderIndex: Int)

    @Query(
        "UPDATE lessons SET status = :status, isCompleted = :completed, isUnlocked = :unlocked, " +
            "vocabMastery = :vocabMastery, practiceScore = :practiceScore, unresolvedLapses = :unresolvedLapses, " +
            "medianAssemblyMs = :medianAssemblyMs, matrixStatsJson = :matrixStatsJson WHERE id = :id"
    )
    suspend fun updatePolyglotProgress(
        id: String,
        status: String,
        completed: Boolean,
        unlocked: Boolean,
        vocabMastery: Float,
        practiceScore: Float,
        unresolvedLapses: Int,
        medianAssemblyMs: Long,
        matrixStatsJson: String
    )

    @Query("UPDATE lessons SET vocabLearnedPercent = :percent, vocabMastery = :mastery WHERE id = :id")
    suspend fun updateVocabProgress(id: String, percent: Int, mastery: Float)

    @Query(
        "UPDATE lessons SET isCompleted = 0, masteryScore = 0.0, correctAnswersInLast100 = 0, " +
            "totalAnswersInLast100 = 0, practiceScore = 0.0, matrixStatsJson = '{}', " +
            "status = CASE WHEN isUnlocked = 1 THEN 'AVAILABLE' ELSE 'LOCKED' END WHERE id = :id"
    )
    suspend fun resetLessonProgress(id: String)

    @Query(
        "UPDATE lessons SET isCompleted = 0, masteryScore = 0.0, correctAnswersInLast100 = 0, " +
            "totalAnswersInLast100 = 0, practiceScore = 0.0, vocabLearnedPercent = 0, " +
            "vocabMastery = 0.0, unresolvedLapses = 0, medianAssemblyMs = 0, matrixStatsJson = '{}', " +
            "isUnlocked = CASE WHEN orderIndex = 1 THEN 1 ELSE 0 END, " +
            "status = CASE WHEN orderIndex = 1 THEN 'AVAILABLE' ELSE 'LOCKED' END"
    )
    suspend fun resetAllLearningProgress()

    @Query("DELETE FROM lessons WHERE id = :id")
    suspend fun deleteLesson(id: String)

    @Query("DELETE FROM lessons")
    suspend fun clearAll()
}
