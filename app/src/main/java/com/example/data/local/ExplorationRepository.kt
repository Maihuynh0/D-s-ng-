package com.example.data.local

import com.example.data.model.ExplorationLogEntity
import com.example.data.model.ExplorationSessionEntity
import com.example.data.model.LogSeverity
import kotlinx.coroutines.flow.Flow

class ExplorationRepository(private val dao: ExplorationDao) {

    val sessions: Flow<List<ExplorationSessionEntity>> = dao.observeSessions()
    val recentLogs: Flow<List<ExplorationLogEntity>> = dao.observeRecentLogs()
    val totalFogs: Flow<Int> = dao.observeTotalFogs()
    val totalCaves: Flow<Int> = dao.observeTotalCaves()
    val totalVillages: Flow<Int> = dao.observeTotalVillages()
    val totalCaptchas: Flow<Int> = dao.observeTotalCaptchas()

    suspend fun startSession(scoutCount: Int, modeLabel: String): Long {
        return dao.insertSession(
            ExplorationSessionEntity(
                startedAt = System.currentTimeMillis(),
                scoutCount = scoutCount,
                modeLabel = modeLabel,
                status = "Đang chạy"
            )
        )
    }

    suspend fun updateSessionCounters(
        sessionId: Long,
        fogs: Int,
        caves: Int,
        villages: Int,
        captchas: Int,
        status: String,
        endedAt: Long? = null
    ) {
        val existing = dao.getSessionById(sessionId) ?: return
        dao.updateSession(
            existing.copy(
                fogsExplored = fogs,
                cavesCollected = caves,
                villagesVisited = villages,
                captchaAlerts = captchas,
                status = status,
                endedAt = endedAt ?: existing.endedAt
            )
        )
    }

    suspend fun addLog(
        sessionId: Long,
        category: String,
        message: String,
        severity: LogSeverity = LogSeverity.INFO,
        detailMeta: String = ""
    ) {
        dao.insertLog(
            ExplorationLogEntity(
                sessionId = sessionId,
                timestamp = System.currentTimeMillis(),
                category = category,
                message = message,
                severity = severity.name,
                detailMeta = detailMeta
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearAllLogs()
        dao.clearAllSessions()
    }
}
