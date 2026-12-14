package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ExplorationLogEntity
import com.example.data.model.ExplorationSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExplorationDao {
    @Query("SELECT * FROM exploration_sessions ORDER BY startedAt DESC LIMIT 50")
    fun observeSessions(): Flow<List<ExplorationSessionEntity>>

    @Query("SELECT * FROM exploration_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<ExplorationLogEntity>>

    @Query("SELECT COALESCE(SUM(fogsExplored), 0) FROM exploration_sessions")
    fun observeTotalFogs(): Flow<Int>

    @Query("SELECT COALESCE(SUM(cavesCollected), 0) FROM exploration_sessions")
    fun observeTotalCaves(): Flow<Int>

    @Query("SELECT COALESCE(SUM(villagesVisited), 0) FROM exploration_sessions")
    fun observeTotalVillages(): Flow<Int>

    @Query("SELECT COALESCE(SUM(captchaAlerts), 0) FROM exploration_sessions")
    fun observeTotalCaptchas(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ExplorationSessionEntity): Long

    @Update
    suspend fun updateSession(session: ExplorationSessionEntity)

    @Query("SELECT * FROM exploration_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ExplorationSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ExplorationLogEntity)

    @Query("DELETE FROM exploration_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM exploration_sessions")
    suspend fun clearAllSessions()
}
