package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.RoKScoutApplication
import com.example.data.local.ExplorationRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TemplateStorage
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.ButtonTemplateInfo
import com.example.data.model.ButtonTemplateKey
import com.example.data.model.CalibrationPresets
import com.example.data.model.CalibrationProfile
import com.example.data.model.ExplorationLogEntity
import com.example.data.model.ExplorationMode
import com.example.data.model.ExplorationSessionEntity
import com.example.data.model.SweepPattern
import com.example.engine.AutomationCoordinator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TotalsSummary(
    val totalFogs: Int = 0,
    val totalCaves: Int = 0,
    val totalVillages: Int = 0,
    val totalCaptchas: Int = 0
)

class MainViewModel(
    private val preferencesRepository: PreferencesRepository = RoKScoutApplication.instance.preferencesRepository,
    private val explorationRepository: ExplorationRepository = RoKScoutApplication.instance.explorationRepository,
    private val templateStorage: TemplateStorage = RoKScoutApplication.instance.templateStorage,
    private val coordinator: AutomationCoordinator = RoKScoutApplication.instance.coordinator
) : ViewModel() {

    val runtimeState: StateFlow<AutomationRuntimeState> = coordinator.runtimeState

    val templates: StateFlow<Map<ButtonTemplateKey, ButtonTemplateInfo>> = templateStorage.templatesFlow

    val config: StateFlow<AutomationConfig> = preferencesRepository.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutomationConfig())

    val calibration: StateFlow<CalibrationProfile> = preferencesRepository.calibrationFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalibrationPresets.PRESET_16_9)

    val sessions: StateFlow<List<ExplorationSessionEntity>> = explorationRepository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<ExplorationLogEntity>> = explorationRepository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totals: StateFlow<TotalsSummary> = combine(
        explorationRepository.totalFogs,
        explorationRepository.totalCaves,
        explorationRepository.totalVillages,
        explorationRepository.totalCaptchas
    ) { fogs, caves, villages, captchas ->
        TotalsSummary(fogs, caves, villages, captchas)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TotalsSummary())

    fun refreshPermissions() = coordinator.refreshPermissions()

    fun startFloatingOverlay(): Boolean = coordinator.startFloatingOverlay()

    fun stopFloatingOverlay() = coordinator.stopFloatingOverlay()

    fun toggleAutomation() {
        if (runtimeState.value.phase.isActive) {
            coordinator.stopAutomation("Người dùng tạm dừng từ bảng điều khiển")
        } else {
            coordinator.startAutomation()
        }
    }

    fun launchRiseOfKingdoms(): Boolean = coordinator.launchRiseOfKingdoms()

    fun testScreenScan() = coordinator.triggerDiagnosticScanAndCaptchaTest(simulateCaptcha = false)

    fun testCaptchaAlert() = coordinator.triggerDiagnosticScanAndCaptchaTest(simulateCaptcha = true)

    fun setScoutCount(count: Int) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(scoutCount = count.coerceIn(1, 3)) }
        }
    }

    fun setExplorationMode(mode: ExplorationMode) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(explorationMode = mode) }
        }
    }

    fun setSweepPattern(pattern: SweepPattern) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(sweepPattern = pattern) }
        }
    }

    fun setCollectCaves(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(collectCaves = enabled) }
        }
    }

    fun setCollectVillages(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(collectVillages = enabled) }
        }
    }

    fun setStepTiming(stepIntervalMs: Int, postTapSettleMs: Int, cycleCooldownMs: Int) {
        viewModelScope.launch {
            preferencesRepository.updateConfig {
                it.copy(
                    stepIntervalMs = stepIntervalMs.coerceIn(800, 4000),
                    postTapSettleMs = postTapSettleMs.coerceIn(600, 3500),
                    cycleCooldownMs = cycleCooldownMs.coerceIn(1200, 6000)
                )
            }
        }
    }

    fun setTemplateMatchSettings(threshold: Float, strictOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateConfig {
                it.copy(
                    matchThreshold = threshold.coerceIn(0.60f, 0.92f),
                    strictTemplateOnly = strictOnly
                )
            }
        }
    }

    fun setJitterRadius(radiusPx: Int) {
        viewModelScope.launch {
            preferencesRepository.updateConfig { it.copy(jitterRadiusPx = radiusPx.coerceIn(0, 24)) }
        }
    }

    fun setAutoBreak(enabled: Boolean, runMinutes: Int, breakMinutes: Int) {
        viewModelScope.launch {
            preferencesRepository.updateConfig {
                it.copy(
                    autoBreakEnabled = enabled,
                    runDurationMinutes = runMinutes.coerceIn(10, 180),
                    breakDurationMinutes = breakMinutes.coerceIn(2, 60)
                )
            }
        }
    }

    fun setCaptchaSettings(sound: Boolean, vibration: Boolean, sensitivity: Float) {
        viewModelScope.launch {
            preferencesRepository.updateConfig {
                it.copy(
                    captchaAlertSound = sound,
                    captchaAlertVibration = vibration,
                    captchaSensitivity = sensitivity.coerceIn(0.45f, 0.95f)
                )
            }
        }
    }

    fun selectTemplateKey(key: ButtonTemplateKey) = coordinator.selectTemplateKey(key)

    fun toggleCaptureOverlay(key: ButtonTemplateKey? = null) = coordinator.toggleCaptureOverlay(key)

    fun deleteTemplate(key: ButtonTemplateKey) = coordinator.deleteTemplate(key)

    fun clearHistory() {
        viewModelScope.launch {
            explorationRepository.clearHistory()
        }
    }
}
