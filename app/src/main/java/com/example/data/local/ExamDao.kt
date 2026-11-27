package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ExamSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ExamSessionEntity)

    @Query("SELECT * FROM exam_sessions ORDER BY completedAt DESC")
    fun getAllSessions(): Flow<List<ExamSessionEntity>>

    @Query("SELECT * FROM exam_sessions ORDER BY completedAt DESC LIMIT 1")
    suspend fun getLatestSession(): ExamSessionEntity?

    @Query("DELETE FROM exam_sessions")
    suspend fun clearAll()
}
