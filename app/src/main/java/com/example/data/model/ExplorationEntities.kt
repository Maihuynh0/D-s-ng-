package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exploration_sessions")
data class ExplorationSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long? = null,
    val scoutCount: Int,
    val modeLabel: String,
    val fogsExplored: Int = 0,
    val cavesCollected: Int = 0,
    val villagesVisited: Int = 0,
    val captchaAlerts: Int = 0,
    val status: String = "Đang chạy"
)

enum class LogSeverity {
    INFO,
    SUCCESS,
    WARNING,
    CAPTCHA
}

@Entity(tableName = "exploration_logs")
data class ExplorationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String,
    val message: String,
    val severity: String = LogSeverity.INFO.name,
    val detailMeta: String = ""
)
