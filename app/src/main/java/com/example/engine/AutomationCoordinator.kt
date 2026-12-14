package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.example.data.local.ExplorationRepository
import com.example.data.local.PreferencesRepository
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.CalibrationProfile
import com.example.data.model.CalibrationTargetKey
import com.example.data.model.EnginePhase
import com.example.data.model.ExplorationMode
import com.example.data.model.LogSeverity
import com.example.data.model.NormalizedPoint
import com.example.data.model.PermissionStatus
import com.example.data.model.ScoutActionStep
import com.example.data.model.ScoutSlotState
import com.example.data.model.ScoutStatus
import com.example.data.model.ScreenAnalysisSnapshot
import com.example.service.FloatingOverlayService
import com.example.service.RoKAccessibilityService
import com.example.service.ScreenCaptureService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class AutomationCoordinator(
    private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val explorationRepository: ExplorationRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _runtimeState = MutableStateFlow(AutomationRuntimeState())
    val runtimeState: StateFlow<AutomationRuntimeState> = _runtimeState.asStateFlow()

    private var automationJob: Job? = null
    private var scoutTickerJob: Job? = null

    private val rokPackageCandidates = listOf(
        "com.lilithgame.roc.gp",
        "com.lilithgames.rok.offical.gp",
        "com.lilithgame.roc.vn",
        "com.gamota.roc.vn"
    )

    init {
        scope.launch {
            preferencesRepository.configFlow.collect { config ->
                syncScoutSlotsCount(config.scoutCount)
            }
        }
        refreshPermissions()
    }

    fun refreshPermissions() {
        val accessibility = isAccessibilityServiceEnabled()
        val overlay = Settings.canDrawOverlays(appContext)
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val mediaReady = ScreenCaptureService.isProjectionActive()
        val installedRok = findInstalledRokPackage()

        _runtimeState.update { state ->
            state.copy(
                permissions = PermissionStatus(
                    accessibilityEnabled = accessibility,
                    overlayEnabled = overlay,
                    mediaProjectionGranted = mediaReady,
                    notificationGranted = notification,
                    rokInstalledPackage = installedRok
                )
            )
        }
    }

    fun findInstalledRokPackage(): String? {
        val pm = appContext.packageManager
        return rokPackageCandidates.firstOrNull { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }
    }

    fun launchRiseOfKingdoms(): Boolean {
        val pkg = findInstalledRokPackage() ?: return false
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(launchIntent)
        return true
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = "${appContext.packageName}/${RoKAccessibilityService::class.java.name}"
        val enabledServices = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expectedComponent, ignoreCase = true)) {
                return true
            }
        }
        return RoKAccessibilityService.instance != null
    }

    fun setOverlayVisible(visible: Boolean) {
        _runtimeState.update { it.copy(overlayVisible = visible) }
    }

    fun startFloatingOverlay(): Boolean {
        refreshPermissions()
        if (!Settings.canDrawOverlays(appContext)) return false
        val intent = Intent(appContext, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_SHOW
        }
        ContextCompat.startForegroundService(appContext, intent)
        setOverlayVisible(true)
        return true
    }

    fun stopFloatingOverlay() {
        stopAutomation("Đã tắt bảng điều khiển nổi")
        val intent = Intent(appContext, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_STOP
        }
        appContext.startService(intent)
        setOverlayVisible(false)
    }

    fun togglePinScoutCampOverlay() {
        val next = !_runtimeState.value.pinScoutCampOverlayActive
        _runtimeState.update { it.copy(pinScoutCampOverlayActive = next) }
        if (next && !_runtimeState.value.overlayVisible) {
            startFloatingOverlay()
        }
    }

    fun saveScoutCampPosition(xRatio: Float, yRatio: Float) {
        val normalized = NormalizedPoint(
            xRatio = xRatio.coerceIn(0.04f, 0.96f),
            yRatio = yRatio.coerceIn(0.06f, 0.94f)
        )
        scope.launch {
            preferencesRepository.updateCalibrationPoint(CalibrationTargetKey.SCOUT_CAMP, normalized)
            _runtimeState.update {
                it.copy(
                    lastActionDescription = "Đã lưu vị trí Trại Trinh Sát (${(normalized.xRatio * 100).toInt()}%, ${(normalized.yRatio * 100).toInt()}%)"
                )
            }
            val sid = _runtimeState.value.activeSessionId ?: 0L
            explorationRepository.addLog(
                sessionId = sid,
                category = "Vị trí Trinh Sát",
                message = "Đã đặt vị trí Trại Trinh Sát tại (${(normalized.xRatio * 100).toInt()}%, ${(normalized.yRatio * 100).toInt()}%)",
                severity = LogSeverity.INFO
            )
        }
    }

    fun startAutomation() {
        refreshPermissions()
        val perms = _runtimeState.value.permissions
        if (!perms.accessibilityEnabled) {
            _runtimeState.update {
                it.copy(
                    phase = EnginePhase.ERROR,
                    lastActionDescription = "Thiếu quyền Trợ năng (AccessibilityService) để tự động bấm."
                )
            }
            return
        }
        if (!perms.mediaProjectionGranted) {
            _runtimeState.update {
                it.copy(
                    phase = EnginePhase.ERROR,
                    lastActionDescription = "Cần bật Quay chụp màn hình để tự động quét nút & sương trong game."
                )
            }
            return
        }
        if (_runtimeState.value.phase.isActive) return

        CaptchaAlertManager.stopAlertSound()
        automationJob?.cancel()
        scoutTickerJob?.cancel()

        automationJob = scope.launch {
            val config = preferencesRepository.configFlow.first()
            val sessionId = explorationRepository.startSession(
                scoutCount = config.scoutCount,
                modeLabel = "Tự quét 5 bước (${config.scoutCount} trinh sát)"
            )
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Phiên mới",
                message = "Bắt đầu chu trình 5 bước cho ${config.scoutCount} trinh sát (giãn cách ${config.stepIntervalMs}ms)",
                severity = LogSeverity.SUCCESS
            )

            _runtimeState.update {
                it.copy(
                    phase = EnginePhase.CHECKING_SCOUTS,
                    activeSessionId = sessionId,
                    sessionStartedAt = System.currentTimeMillis(),
                    sessionFogsExplored = 0,
                    sessionCavesCollected = 0,
                    sessionVillagesVisited = 0,
                    sessionCaptchaCount = 0,
                    lastActionDescription = "Khởi động chu trình quét màn hình trực tiếp..."
                )
            }

            startScoutCountdownTicker()
            var lastBreakAtMs = System.currentTimeMillis()

            while (isActive) {
                val liveConfig = preferencesRepository.configFlow.first()
                val liveProfile = preferencesRepository.calibrationFlow.first()

                if (!ScreenCaptureService.isProjectionActive()) {
                    stopAutomation("Mất quyền Quay chụp màn hình — đã dừng an toàn")
                    break
                }

                // Scheduled Anti-ban break
                if (liveConfig.autoBreakEnabled) {
                    val elapsedMinutes = (System.currentTimeMillis() - lastBreakAtMs) / 60_000L
                    if (elapsedMinutes >= liveConfig.runDurationMinutes) {
                        _runtimeState.update {
                            it.copy(
                                phase = EnginePhase.AUTO_BREAK,
                                lastActionDescription = "Nghỉ an toàn ${liveConfig.breakDurationMinutes} phút theo lịch"
                            )
                        }
                        delay(liveConfig.breakDurationMinutes * 60_000L)
                        lastBreakAtMs = System.currentTimeMillis()
                    }
                }

                if (checkLiveCaptcha(sessionId, liveConfig, liveProfile)) break

                // Execute 1 full 5-step action for each idle scout (1..scoutCount)
                val idleScouts = _runtimeState.value.scouts.filter {
                    it.slotNumber <= liveConfig.scoutCount && it.status == ScoutStatus.IDLE
                }

                if (idleScouts.isEmpty()) {
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.COOLDOWN_HUMANIZE,
                            activeScoutSlot = 0,
                            lastActionDescription = "Cả ${liveConfig.scoutCount} trinh sát đang thực hiện nhiệm vụ, chờ hồi..."
                        )
                    }
                    delay(liveConfig.cycleCooldownMs.toLong())
                    continue
                }

                for (scout in idleScouts) {
                    if (!isActive) break
                    if (checkLiveCaptcha(sessionId, liveConfig, liveProfile)) return@launch

                    val completed = runFiveStepScoutAction(
                        sessionId = sessionId,
                        scoutSlot = scout.slotNumber,
                        config = liveConfig,
                        profile = liveProfile
                    )

                    if (!completed && _runtimeState.value.phase == EnginePhase.CAPTCHA_PAUSED) {
                        return@launch
                    }

                    // Clear gap between scout #1, #2, #3 actions
                    val interScoutGap = liveConfig.cycleCooldownMs + Random.nextInt(150, 450)
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.COOLDOWN_HUMANIZE,
                            nextActionDelayMs = interScoutGap,
                            lastActionDescription = "Xong lượt Trinh sát #${scout.slotNumber} — nghỉ ${interScoutGap}ms trước lượt kế"
                        )
                    }
                    delay(interScoutGap.toLong())
                }
            }
        }
    }

    /**
     * Runs the exact 5-step cycle requested by the user:
     * 1. Mở trinh sát (Tap Scout Camp position)
     * 2. Kính lúp (Scan screen & tap Spyglass icon)
     * 3. Chọn sương (Scan live Kingdom map for Fog / Cave / Village & tap)
     * 4. Thăm dò (Scan screen & tap Explore/Thăm dò button, plus March confirm if shown)
     * 5. Về thành phố (Scan bottom-left Return-to-City button & tap)
     */
    private suspend fun runFiveStepScoutAction(
        sessionId: Long,
        scoutSlot: Int,
        config: AutomationConfig,
        profile: CalibrationProfile
    ): Boolean {
        val (screenW, screenH) = getScreenDimensions()

        // --- BƯỚC 1: MỞ TRINH SÁT ---
        setScoutStep(scoutSlot, ScoutStatus.RUNNING_ACTION, ScoutActionStep.OPEN_SCOUT, "Mở trại trinh sát")
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.CHECKING_SCOUTS,
                activeScoutSlot = scoutSlot,
                lastActionDescription = "TS #$scoutSlot (1/5): Mở Trại Trinh Sát"
            )
        }
        tapNormalizedPoint(profile.scoutCamp.xRatio, profile.scoutCamp.yRatio, config.jitterRadiusPx, screenW, screenH)
        delay(config.postTapSettleMs.toLong())

        if (checkLiveCaptcha(sessionId, config, profile)) return false

        // --- BƯỚC 2: KÍNH LÚP ---
        setScoutStep(scoutSlot, ScoutStatus.RUNNING_ACTION, ScoutActionStep.TAP_SPYGLASS, "Tìm Kính lúp")
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.WAITING_FOR_BUTTON,
                lastActionDescription = "TS #$scoutSlot (2/5): Quét tìm nút Kính lúp trên màn hình..."
            )
        }
        val spyglass = waitForVisionTarget(timeoutMs = 3600L) { bitmap ->
            RoKScreenVision.detectSpyglass(bitmap, profile.scoutCamp)
        }
        if (spyglass == null || !spyglass.found) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Hủy lượt TS #$scoutSlot",
                message = "Không thấy nút Kính lúp sau khi mở Trại Trinh Sát — bỏ qua lượt để tránh bấm nhầm",
                severity = LogSeverity.WARNING
            )
            setScoutStep(scoutSlot, ScoutStatus.IDLE, ScoutActionStep.NONE, "Chờ lượt")
            return false
        }

        _runtimeState.update {
            it.copy(lastActionDescription = "TS #$scoutSlot (2/5): Bấm Kính lúp (${(spyglass.confidence * 100).toInt()}%)")
        }
        tapNormalizedPoint(spyglass.xRatio, spyglass.yRatio, config.jitterRadiusPx, screenW, screenH)
        delay((config.postTapSettleMs + 500L))

        if (checkLiveCaptcha(sessionId, config, profile)) return false

        // --- BƯỚC 3: CHỌN SƯƠNG (QUÉT TRỰC TIẾP TRONG GAME) ---
        setScoutStep(scoutSlot, ScoutStatus.RUNNING_ACTION, ScoutActionStep.SELECT_FOG, "Quét sương bản đồ")
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.SCANNING_FOG,
                lastActionDescription = "TS #$scoutSlot (3/5): Quét trực tiếp vùng sương trên bản đồ game..."
            )
        }

        val mapBitmap = ScreenCaptureService.captureLatestBitmap()
        if (mapBitmap == null) {
            setScoutStep(scoutSlot, ScoutStatus.IDLE, ScoutActionStep.NONE, "Chờ khung hình")
            return false
        }
        val report = try {
            RoKScreenVision.inspectFullFrame(mapBitmap, profile.scoutCamp, config.captchaSensitivity)
        } finally {
            mapBitmap.recycle()
        }

        updateSnapshotFromReport(report)
        if (report.isCaptchaSuspected) {
            handleCaptchaDetected(sessionId, config)
            return false
        }

        val preferCaveOrVillage = config.explorationMode != ExplorationMode.FOG_ONLY &&
            (config.collectCaves || config.collectVillages) &&
            report.caveOrVillageTarget.found

        val chosenTarget = if (preferCaveOrVillage) report.caveOrVillageTarget else report.fogTarget
        val targetKind = if (preferCaveOrVillage) report.caveOrVillageTarget.label else "Sương mù"

        if (!chosenTarget.found && config.explorationMode == ExplorationMode.CAVES_AND_VILLAGES) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Quét bản đồ",
                message = "TS #$scoutSlot: Không thấy Hang/Làng trên khung hình — quay về thành phố",
                severity = LogSeverity.INFO
            )
            performReturnToCity(scoutSlot, config, screenW, screenH)
            setScoutStep(scoutSlot, ScoutStatus.IDLE, ScoutActionStep.NONE, "Rảnh")
            return false
        }

        _runtimeState.update {
            it.copy(lastActionDescription = "TS #$scoutSlot (3/5): Chọn $targetKind (${(chosenTarget.xRatio * 100).toInt()}%, ${(chosenTarget.yRatio * 100).toInt()}%)")
        }
        tapNormalizedPoint(chosenTarget.xRatio, chosenTarget.yRatio, config.jitterRadiusPx, screenW, screenH)
        delay(config.stepIntervalMs.toLong())

        if (checkLiveCaptcha(sessionId, config, profile)) return false

        // --- BƯỚC 4: THĂM DÒ ---
        setScoutStep(scoutSlot, ScoutStatus.RUNNING_ACTION, ScoutActionStep.TAP_EXPLORE, "Tìm nút Thăm dò")
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.DISPATCHING_SCOUT,
                lastActionDescription = "TS #$scoutSlot (4/5): Quét tìm nút Thăm dò..."
            )
        }

        val exploreBtn = waitForVisionTarget(timeoutMs = 3800L) { bitmap ->
            RoKScreenVision.detectExploreConfirmButton(bitmap)
        }
        if (exploreBtn == null || !exploreBtn.found) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Hủy lượt TS #$scoutSlot",
                message = "Không thấy nút Thăm dò sau khi chọn $targetKind — quay về thành phố",
                severity = LogSeverity.WARNING
            )
            performReturnToCity(scoutSlot, config, screenW, screenH)
            setScoutStep(scoutSlot, ScoutStatus.IDLE, ScoutActionStep.NONE, "Rảnh")
            return false
        }

        _runtimeState.update {
            it.copy(lastActionDescription = "TS #$scoutSlot (4/5): Bấm Thăm dò (${(exploreBtn.confidence * 100).toInt()}%)")
        }
        tapNormalizedPoint(exploreBtn.xRatio, exploreBtn.yRatio, config.jitterRadiusPx, screenW, screenH)
        delay(config.stepIntervalMs.toLong())

        // If a secondary "Hành quân / Gửi" confirmation button pops up, detect and tap it once
        val confirmFrame = ScreenCaptureService.captureLatestBitmap()
        if (confirmFrame != null) {
            val secondConfirm = try {
                RoKScreenVision.detectExploreConfirmButton(confirmFrame)
            } finally {
                confirmFrame.recycle()
            }
            if (secondConfirm.found && secondConfirm.confidence >= 0.48f) {
                tapNormalizedPoint(secondConfirm.xRatio, secondConfirm.yRatio, config.jitterRadiusPx, screenW, screenH)
                delay(config.stepIntervalMs.toLong())
            }
        }

        // --- BƯỚC 5: VỀ THÀNH PHỐ ---
        performReturnToCity(scoutSlot, config, screenW, screenH)

        // Update scout cooldown & counters
        val travelSeconds = Random.nextInt(14, 28)
        val sectorText = "$targetKind (${(chosenTarget.xRatio * 100).toInt()}%, ${(chosenTarget.yRatio * 100).toInt()}%)"
        when (targetKind) {
            "Hang động" -> {
                _runtimeState.update { it.copy(sessionCavesCollected = it.sessionCavesCollected + 1) }
                updateScoutDone(scoutSlot, ScoutStatus.COLLECTING, travelSeconds, sectorText)
            }
            "Làng bộ lạc" -> {
                _runtimeState.update { it.copy(sessionVillagesVisited = it.sessionVillagesVisited + 1) }
                updateScoutDone(scoutSlot, ScoutStatus.COLLECTING, travelSeconds, sectorText)
            }
            else -> {
                _runtimeState.update { it.copy(sessionFogsExplored = it.sessionFogsExplored + 1) }
                updateScoutDone(scoutSlot, ScoutStatus.EXPLORING, travelSeconds, sectorText)
            }
        }

        syncSessionRecord(sessionId, "Đang chạy")
        explorationRepository.addLog(
            sessionId = sessionId,
            category = "Hoàn tất TS #$scoutSlot",
            message = "Xong 5 bước ($targetKind) và đã về thành phố",
            severity = LogSeverity.SUCCESS,
            detailMeta = "Hồi sau ${travelSeconds}s"
        )
        return true
    }

    private suspend fun performReturnToCity(
        scoutSlot: Int,
        config: AutomationConfig,
        screenW: Int,
        screenH: Int
    ) {
        setScoutStep(scoutSlot, ScoutStatus.RUNNING_ACTION, ScoutActionStep.RETURN_CITY, "Về thành phố")
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.RETURNING_CITY,
                lastActionDescription = "TS #$scoutSlot (5/5): Bấm Về thành phố"
            )
        }
        val frame = ScreenCaptureService.captureLatestBitmap()
        val returnBtn = if (frame != null) {
            try {
                RoKScreenVision.detectReturnCityButton(frame)
            } finally {
                frame.recycle()
            }
        } else {
            VisionTarget(true, 0.068f, 0.87f, 0.5f, "Về thành phố")
        }

        tapNormalizedPoint(returnBtn.xRatio, returnBtn.yRatio, config.jitterRadiusPx, screenW, screenH)
        delay((config.postTapSettleMs + 450L))
    }

    private suspend fun waitForVisionTarget(
        timeoutMs: Long,
        detector: (android.graphics.Bitmap) -> VisionTarget
    ): VisionTarget? {
        val deadline = System.currentTimeMillis() + timeoutMs
        var best: VisionTarget? = null
        while (System.currentTimeMillis() <= deadline) {
            val bitmap = ScreenCaptureService.captureLatestBitmap()
            if (bitmap != null) {
                val res = try {
                    detector(bitmap)
                } finally {
                    bitmap.recycle()
                }
                if (best == null || res.confidence > best.confidence) {
                    best = res
                }
                if (res.found) return res
            }
            delay(480L)
        }
        return best
    }

    private suspend fun checkLiveCaptcha(
        sessionId: Long,
        config: AutomationConfig,
        profile: CalibrationProfile
    ): Boolean {
        val frame = ScreenCaptureService.captureLatestBitmap() ?: return false
        val report = try {
            RoKScreenVision.inspectFullFrame(frame, profile.scoutCamp, config.captchaSensitivity)
        } finally {
            frame.recycle()
        }
        updateSnapshotFromReport(report)
        if (report.isCaptchaSuspected) {
            handleCaptchaDetected(sessionId, config)
            return true
        }
        return false
    }

    private fun updateSnapshotFromReport(report: LiveGameVisionReport) {
        val summaryParts = buildList {
            if (report.spyglassButton.found) add("Kính lúp ${(report.spyglassButton.confidence * 100).toInt()}%")
            if (report.fogTarget.found) add("Sương ${report.fogPercent}%")
            if (report.exploreConfirmButton.found) add("Thăm dò ${(report.exploreConfirmButton.confidence * 100).toInt()}%")
            if (report.returnCityButton.found) add("Về TP")
            if (report.caveOrVillageTarget.found) add(report.caveOrVillageTarget.label)
        }
        _runtimeState.update {
            it.copy(
                screenSnapshot = ScreenAnalysisSnapshot(
                    fogRatioPercent = report.fogPercent,
                    spyglassDetected = report.spyglassButton.found,
                    spyglassConfidence = report.spyglassButton.confidence,
                    exploreBtnDetected = report.exploreConfirmButton.found,
                    exploreConfidence = report.exploreConfirmButton.confidence,
                    returnCityDetected = report.returnCityButton.found,
                    caveOrVillageDetected = report.caveOrVillageTarget.found,
                    captchaRiskScore = report.captchaRiskScore,
                    lastAnalyzedAt = System.currentTimeMillis(),
                    frameWidth = report.frameWidth,
                    frameHeight = report.frameHeight,
                    analysisSource = "Game Live (${report.frameWidth}×${report.frameHeight})",
                    matchedSummary = summaryParts.joinToString(" • ").ifBlank { "Đang chờ giao diện game" }
                )
            )
        }
    }

    private suspend fun handleCaptchaDetected(sessionId: Long, config: AutomationConfig) {
        val newCaptchaCount = _runtimeState.value.sessionCaptchaCount + 1
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.CAPTCHA_PAUSED,
                sessionCaptchaCount = newCaptchaCount,
                lastActionDescription = "CẢNH BÁO CAPTCHA! Đã tự động dừng toàn bộ thao tác."
            )
        }
        syncSessionRecord(sessionId, "Tạm dừng (Captcha)", endedAt = System.currentTimeMillis())
        explorationRepository.addLog(
            sessionId = sessionId,
            category = "CAPTCHA",
            message = "Phát hiện nghi vấn xác minh Captcha — Đã ngắt chu trình khẩn cấp",
            severity = LogSeverity.CAPTCHA
        )
        CaptchaAlertManager.triggerAlert(
            context = appContext,
            playSound = config.captchaAlertSound,
            vibrate = config.captchaAlertVibration
        )
    }

    fun triggerDiagnosticScanAndCaptchaTest(simulateCaptcha: Boolean) {
        scope.launch {
            val config = preferencesRepository.configFlow.first()
            val profile = preferencesRepository.calibrationFlow.first()
            val sid = _runtimeState.value.activeSessionId
                ?: explorationRepository.startSession(config.scoutCount, "Quét màn hình trực tiếp")

            if (simulateCaptcha) {
                handleCaptchaDetected(sid, config)
            } else {
                val bitmap = ScreenCaptureService.captureLatestBitmap()
                if (bitmap != null) {
                    val report = try {
                        RoKScreenVision.inspectFullFrame(bitmap, profile.scoutCamp, config.captchaSensitivity)
                    } finally {
                        bitmap.recycle()
                    }
                    updateSnapshotFromReport(report)
                    val summary = _runtimeState.value.screenSnapshot.matchedSummary
                    _runtimeState.update {
                        it.copy(lastActionDescription = "Quét game: $summary")
                    }
                    explorationRepository.addLog(
                        sessionId = sid,
                        category = "Quét trực tiếp",
                        message = "Phát hiện trên màn hình game: $summary",
                        severity = LogSeverity.INFO
                    )
                } else {
                    _runtimeState.update {
                        it.copy(lastActionDescription = "Chưa bật Quay chụp màn hình để quét dữ liệu trực tiếp trong game.")
                    }
                }
            }
        }
    }

    fun stopAutomation(reason: String = "Người dùng đã dừng phiên") {
        automationJob?.cancel()
        automationJob = null
        scoutTickerJob?.cancel()
        scoutTickerJob = null
        CaptchaAlertManager.stopAlertSound()

        val activeId = _runtimeState.value.activeSessionId
        if (activeId != null) {
            scope.launch {
                syncSessionRecord(activeId, "Hoàn tất", endedAt = System.currentTimeMillis())
                explorationRepository.addLog(
                    sessionId = activeId,
                    category = "Kết thúc",
                    message = reason,
                    severity = LogSeverity.INFO
                )
            }
        }

        _runtimeState.update { state ->
            state.copy(
                phase = EnginePhase.IDLE,
                activeSessionId = null,
                activeScoutSlot = 0,
                lastActionDescription = reason,
                scouts = state.scouts.map { slot ->
                    if (slot.status == ScoutStatus.DISABLED) slot
                    else slot.copy(
                        status = ScoutStatus.IDLE,
                        currentStep = ScoutActionStep.NONE,
                        remainingSeconds = 0,
                        currentSector = "—"
                    )
                }
            )
        }
    }

    private fun startScoutCountdownTicker() {
        scoutTickerJob?.cancel()
        scoutTickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _runtimeState.update { state ->
                    val updated = state.scouts.map { slot ->
                        if (slot.remainingSeconds > 1) {
                            slot.copy(remainingSeconds = slot.remainingSeconds - 1)
                        } else if (slot.remainingSeconds == 1) {
                            slot.copy(
                                status = ScoutStatus.IDLE,
                                currentStep = ScoutActionStep.NONE,
                                remainingSeconds = 0,
                                currentSector = "Rảnh"
                            )
                        } else {
                            slot
                        }
                    }
                    state.copy(scouts = updated)
                }
            }
        }
    }

    private fun setScoutStep(
        slotNumber: Int,
        status: ScoutStatus,
        step: ScoutActionStep,
        sector: String
    ) {
        _runtimeState.update { state ->
            state.copy(
                scouts = state.scouts.map { slot ->
                    if (slot.slotNumber == slotNumber) {
                        slot.copy(status = status, currentStep = step, currentSector = sector)
                    } else slot
                }
            )
        }
    }

    private fun updateScoutDone(
        slotNumber: Int,
        status: ScoutStatus,
        remainingSeconds: Int,
        sector: String
    ) {
        _runtimeState.update { state ->
            state.copy(
                scouts = state.scouts.map { slot ->
                    if (slot.slotNumber == slotNumber) {
                        slot.copy(
                            status = status,
                            currentStep = ScoutActionStep.NONE,
                            remainingSeconds = remainingSeconds,
                            totalDispatches = slot.totalDispatches + 1,
                            currentSector = sector
                        )
                    } else slot
                }
            )
        }
    }

    private suspend fun syncSessionRecord(sessionId: Long, status: String, endedAt: Long? = null) {
        val s = _runtimeState.value
        explorationRepository.updateSessionCounters(
            sessionId = sessionId,
            fogs = s.sessionFogsExplored,
            caves = s.sessionCavesCollected,
            villages = s.sessionVillagesVisited,
            captchas = s.sessionCaptchaCount,
            status = status,
            endedAt = endedAt
        )
    }

    private fun syncScoutSlotsCount(scoutCount: Int) {
        _runtimeState.update { state ->
            val updated = (1..3).map { index ->
                val existing = state.scouts.firstOrNull { it.slotNumber == index }
                    ?: ScoutSlotState(index, ScoutStatus.IDLE)
                if (index <= scoutCount) {
                    if (existing.status == ScoutStatus.DISABLED) existing.copy(status = ScoutStatus.IDLE)
                    else existing
                } else {
                    existing.copy(
                        status = ScoutStatus.DISABLED,
                        currentStep = ScoutActionStep.NONE,
                        remainingSeconds = 0,
                        currentSector = "—"
                    )
                }
            }
            state.copy(scouts = updated)
        }
    }

    private fun tapNormalizedPoint(
        xRatio: Float,
        yRatio: Float,
        jitterPx: Int,
        screenW: Int,
        screenH: Int
    ) {
        val rawX = (xRatio.coerceIn(0.02f, 0.98f)) * screenW
        val rawY = (yRatio.coerceIn(0.02f, 0.98f)) * screenH
        val target = Humanizer.jitteredPoint(rawX, rawY, jitterPx, screenW, screenH)
        RoKAccessibilityService.instance?.dispatchTap(
            x = target.x,
            y = target.y,
            durationMs = Humanizer.nextTapDurationMs()
        )
    }

    fun getScreenDimensions(): Pair<Int, Int> {
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(720) to bounds.height().coerceAtLeast(480)
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels.coerceAtLeast(720) to metrics.heightPixels.coerceAtLeast(480)
        }
    }
}
