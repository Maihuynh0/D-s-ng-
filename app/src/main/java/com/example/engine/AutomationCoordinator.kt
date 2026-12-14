package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PointF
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
import com.example.data.model.ScoutSlotState
import com.example.data.model.ScoutStatus
import com.example.data.model.SweepPattern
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
import kotlin.math.cos
import kotlin.math.sin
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
    private var spiralStepIndex = 0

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
        if (!Settings.canDrawOverlays(appContext)) {
            return false
        }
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

    fun toggleCalibrationOverlay(targetKey: CalibrationTargetKey? = null) {
        val currentlyActive = _runtimeState.value.calibrationOverlayActive
        val nextActive = if (targetKey != null) true else !currentlyActive
        val nextKey = targetKey ?: _runtimeState.value.activeCalibrationKey
        _runtimeState.update {
            it.copy(
                calibrationOverlayActive = nextActive,
                activeCalibrationKey = nextKey
            )
        }
        if (nextActive && !_runtimeState.value.overlayVisible) {
            startFloatingOverlay()
        }
    }

    fun selectCalibrationKey(key: CalibrationTargetKey) {
        _runtimeState.update { it.copy(activeCalibrationKey = key) }
    }

    fun saveCalibrationPoint(key: CalibrationTargetKey, xRatio: Float, yRatio: Float) {
        scope.launch {
            preferencesRepository.updateCalibrationPoint(
                key,
                NormalizedPoint(xRatio.coerceIn(0.02f, 0.98f), yRatio.coerceIn(0.02f, 0.98f))
            )
            val sid = _runtimeState.value.activeSessionId ?: 0L
            explorationRepository.addLog(
                sessionId = sid,
                category = "Hiệu chuẩn",
                message = "Đã lưu tọa độ ${key.titleVi}",
                severity = LogSeverity.INFO,
                detailMeta = String.format("X=%.3f, Y=%.3f", xRatio, yRatio)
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
                    lastActionDescription = "Thiếu quyền Trợ năng (AccessibilityService) để tự động chạm."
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
                modeLabel = config.explorationMode.labelVi
            )
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Phiên mới",
                message = "Bắt đầu tự động (${config.scoutCount} trinh sát • ${config.explorationMode.labelVi})",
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
                    lastActionDescription = "Khởi động chu trình dò sương..."
                )
            }

            startScoutCountdownTicker()

            val runStartMs = System.currentTimeMillis()
            var lastBreakAtMs = runStartMs

            while (isActive) {
                val liveConfig = preferencesRepository.configFlow.first()
                val liveProfile = preferencesRepository.calibrationFlow.first()

                // Check scheduled Anti-ban break
                if (liveConfig.autoBreakEnabled) {
                    val elapsedMinutes = (System.currentTimeMillis() - lastBreakAtMs) / 60_000L
                    if (elapsedMinutes >= liveConfig.runDurationMinutes) {
                        _runtimeState.update {
                            it.copy(
                                phase = EnginePhase.AUTO_BREAK,
                                lastActionDescription = "Nghỉ an toàn ${liveConfig.breakDurationMinutes} phút chống khóa tài khoản"
                            )
                        }
                        explorationRepository.addLog(
                            sessionId = sessionId,
                            category = "Anti-ban",
                            message = "Tạm nghỉ an toàn ${liveConfig.breakDurationMinutes} phút theo lịch trình",
                            severity = LogSeverity.INFO
                        )
                        delay(liveConfig.breakDurationMinutes * 60_000L)
                        lastBreakAtMs = System.currentTimeMillis()
                    }
                }

                // Step 1: Analyze screen via MediaProjection if available
                val capturedBitmap = ScreenCaptureService.captureLatestBitmap()
                val analysis = if (capturedBitmap != null) {
                    try {
                        FrameAnalyzer.analyze(capturedBitmap, liveProfile, liveConfig.captchaSensitivity)
                    } finally {
                        capturedBitmap.recycle()
                    }
                } else {
                    null
                }

                if (analysis != null) {
                    _runtimeState.update { it.copy(screenSnapshot = analysis.snapshot) }
                    if (analysis.isCaptchaSuspected) {
                        handleCaptchaDetected(sessionId, liveConfig)
                        break
                    }
                }

                // Step 2: Check idle scouts
                val idleScout = _runtimeState.value.scouts.firstOrNull {
                    it.slotNumber <= liveConfig.scoutCount && it.status == ScoutStatus.IDLE
                }

                if (idleScout == null) {
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.COOLDOWN_HUMANIZE,
                            lastActionDescription = "Cả ${liveConfig.scoutCount} trinh sát đang thực hiện nhiệm vụ, chờ hồi..."
                        )
                    }
                    val waitMs = Humanizer.nextDelayMs(liveConfig.minDelayMs, liveConfig.maxDelayMs)
                    _runtimeState.update { it.copy(nextActionDelayMs = waitMs) }
                    delay(waitMs.toLong())
                    continue
                }

                // Step 3: Execute Cave / Village collection or Fog exploration
                val shouldCollectMarker = liveConfig.explorationMode != ExplorationMode.FOG_ONLY &&
                    (liveConfig.collectCaves || liveConfig.collectVillages) &&
                    (analysis?.bestCaveOrVillagePoint != null || liveConfig.explorationMode == ExplorationMode.CAVES_AND_VILLAGES)

                if (shouldCollectMarker) {
                    executeCaveOrVillageCycle(
                        sessionId = sessionId,
                        scoutSlot = idleScout.slotNumber,
                        config = liveConfig,
                        profile = liveProfile,
                        detectedPoint = analysis?.bestCaveOrVillagePoint
                    )
                } else {
                    executeFogCycle(
                        sessionId = sessionId,
                        scoutSlot = idleScout.slotNumber,
                        config = liveConfig,
                        profile = liveProfile,
                        detectedFogPoint = analysis?.bestFogPoint
                    )
                }

                // Step 4: Humanizer cooldown between dispatches
                val cooldown = Humanizer.nextDelayMs(liveConfig.minDelayMs, liveConfig.maxDelayMs)
                _runtimeState.update {
                    it.copy(
                        phase = EnginePhase.COOLDOWN_HUMANIZE,
                        nextActionDelayMs = cooldown,
                        lastActionDescription = "Nghỉ nhịp tự nhiên ${cooldown}ms trước lượt kế tiếp"
                    )
                }
                delay(cooldown.toLong())
            }
        }
    }

    private suspend fun executeFogCycle(
        sessionId: Long,
        scoutSlot: Int,
        config: AutomationConfig,
        profile: CalibrationProfile,
        detectedFogPoint: PointF?
    ) {
        val (screenW, screenH) = getScreenDimensions()

        _runtimeState.update {
            it.copy(
                phase = EnginePhase.SCANNING_FOG,
                lastActionDescription = "Trinh sát #$scoutSlot: Mở trại và chọn vùng sương"
            )
        }

        // Tap Scout Camp / Idle icon
        performHumanizedTap(
            x = profile.scoutCamp.toPixelX(screenW),
            y = profile.scoutCamp.toPixelY(screenH),
            jitterPx = config.jitterRadiusPx,
            screenW = screenW,
            screenH = screenH
        )
        delay(Humanizer.nextDelayMs(config.minDelayMs, config.maxDelayMs).toLong())

        // Tap Explore button
        performHumanizedTap(
            x = profile.exploreButton.toPixelX(screenW),
            y = profile.exploreButton.toPixelY(screenH),
            jitterPx = config.jitterRadiusPx,
            screenW = screenW,
            screenH = screenH
        )
        delay(Humanizer.nextDelayMs(config.minDelayMs, config.maxDelayMs).toLong())

        // Determine fog target point (either detected from screen or calculated by sweep pattern)
        val targetPt = detectedFogPoint ?: computeSweepTarget(config.sweepPattern, profile, screenW, screenH)

        _runtimeState.update {
            it.copy(
                phase = EnginePhase.DISPATCHING_SCOUT,
                lastActionDescription = "Trinh sát #$scoutSlot: Gửi tới vùng sương (${targetPt.x.toInt()}, ${targetPt.y.toInt()})"
            )
        }

        // Tap fog target on map
        performHumanizedTap(
            x = targetPt.x,
            y = targetPt.y,
            jitterPx = config.jitterRadiusPx,
            screenW = screenW,
            screenH = screenH
        )
        delay(Humanizer.nextDelayMs(600, 1100).toLong())

        // Tap Send Scout & March Confirm
        performHumanizedTap(
            x = profile.sendScout.toPixelX(screenW),
            y = profile.sendScout.toPixelY(screenH),
            jitterPx = config.jitterRadiusPx,
            screenW = screenW,
            screenH = screenH
        )
        delay(Humanizer.nextDelayMs(550, 950).toLong())

        performHumanizedTap(
            x = profile.marchConfirm.toPixelX(screenW),
            y = profile.marchConfirm.toPixelY(screenH),
            jitterPx = config.jitterRadiusPx,
            screenW = screenW,
            screenH = screenH
        )

        val sectorLabel = "Khu (${(targetPt.x / screenW * 1200).toInt()}, ${(targetPt.y / screenH * 1200).toInt()})"
        val travelSeconds = Random.nextInt(12, 26)
        updateScoutSlot(scoutSlot, ScoutStatus.EXPLORING, travelSeconds, sectorLabel)

        val newFogs = _runtimeState.value.sessionFogsExplored + 1
        _runtimeState.update { it.copy(sessionFogsExplored = newFogs) }

        syncSessionRecord(sessionId, "Đang chạy")
        explorationRepository.addLog(
            sessionId = sessionId,
            category = "Dò sương",
            message = "Trinh sát #$scoutSlot đã xuất phát dò $sectorLabel",
            severity = LogSeverity.SUCCESS,
            detailMeta = "Thời gian dự kiến ${travelSeconds}s"
        )
    }

    private suspend fun executeCaveOrVillageCycle(
        sessionId: Long,
        scoutSlot: Int,
        config: AutomationConfig,
        profile: CalibrationProfile,
        detectedPoint: PointF?
    ) {
        val (screenW, screenH) = getScreenDimensions()
        val targetX = detectedPoint?.x ?: profile.caveVillageScan.toPixelX(screenW)
        val targetY = detectedPoint?.y ?: profile.caveVillageScan.toPixelY(screenH)

        _runtimeState.update {
            it.copy(
                phase = EnginePhase.COLLECTING_CAVE_VILLAGE,
                lastActionDescription = "Trinh sát #$scoutSlot: Thu thập Hang động / Làng bộ lạc"
            )
        }

        performHumanizedTap(targetX, targetY, config.jitterRadiusPx, screenW, screenH)
        delay(Humanizer.nextDelayMs(650, 1150).toLong())

        performHumanizedTap(
            profile.sendScout.toPixelX(screenW),
            profile.sendScout.toPixelY(screenH),
            config.jitterRadiusPx,
            screenW,
            screenH
        )
        delay(Humanizer.nextDelayMs(550, 950).toLong())

        performHumanizedTap(
            profile.marchConfirm.toPixelX(screenW),
            profile.marchConfirm.toPixelY(screenH),
            config.jitterRadiusPx,
            screenW,
            screenH
        )

        val isCave = if (config.collectCaves && config.collectVillages) {
            Random.nextBoolean()
        } else {
            config.collectCaves
        }

        val caves = _runtimeState.value.sessionCavesCollected + if (isCave) 1 else 0
        val villages = _runtimeState.value.sessionVillagesVisited + if (!isCave) 1 else 0
        _runtimeState.update {
            it.copy(
                sessionCavesCollected = caves,
                sessionVillagesVisited = villages
            )
        }

        val travelSeconds = Random.nextInt(10, 20)
        val kindLabel = if (isCave) "Hang động" else "Làng bộ lạc"
        updateScoutSlot(scoutSlot, ScoutStatus.COLLECTING, travelSeconds, kindLabel)

        syncSessionRecord(sessionId, "Đang chạy")
        explorationRepository.addLog(
            sessionId = sessionId,
            category = kindLabel,
            message = "Trinh sát #$scoutSlot đang tiến tới thu thập $kindLabel",
            severity = LogSeverity.SUCCESS
        )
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
                ?: explorationRepository.startSession(config.scoutCount, "Kiểm thử hệ thống")

            if (simulateCaptcha) {
                handleCaptchaDetected(sid, config)
            } else {
                val bitmap = ScreenCaptureService.captureLatestBitmap()
                if (bitmap != null) {
                    val result = try {
                        FrameAnalyzer.analyze(bitmap, profile, config.captchaSensitivity)
                    } finally {
                        bitmap.recycle()
                    }
                    _runtimeState.update {
                        it.copy(
                            screenSnapshot = result.snapshot,
                            lastActionDescription = "Quét thử xong: Sương ${result.snapshot.fogRatioPercent}%, Hang/Làng ${result.snapshot.caveOrVillageCandidates}"
                        )
                    }
                    explorationRepository.addLog(
                        sessionId = sid,
                        category = "Quét thử",
                        message = "Phân tích khung hình thành công: Sương ${result.snapshot.fogRatioPercent}%, Điểm nghi vấn ${result.snapshot.caveOrVillageCandidates}",
                        severity = LogSeverity.INFO
                    )
                } else {
                    _runtimeState.update {
                        it.copy(lastActionDescription = "Chưa bật quyền Quay chụp màn hình (MediaProjection) để quét khung hình thật.")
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
                lastActionDescription = reason,
                scouts = state.scouts.map { slot ->
                    if (slot.status == ScoutStatus.DISABLED) slot
                    else slot.copy(status = ScoutStatus.IDLE, remainingSeconds = 0, currentSector = "—")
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
                            slot.copy(status = ScoutStatus.IDLE, remainingSeconds = 0, currentSector = "Sẵn sàng")
                        } else {
                            slot
                        }
                    }
                    state.copy(scouts = updated)
                }
            }
        }
    }

    private fun updateScoutSlot(slotNumber: Int, status: ScoutStatus, remainingSeconds: Int, sector: String) {
        _runtimeState.update { state ->
            state.copy(
                scouts = state.scouts.map { slot ->
                    if (slot.slotNumber == slotNumber) {
                        slot.copy(
                            status = status,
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
                    existing.copy(status = ScoutStatus.DISABLED, remainingSeconds = 0, currentSector = "—")
                }
            }
            state.copy(scouts = updated)
        }
    }

    private fun computeSweepTarget(
        pattern: SweepPattern,
        profile: CalibrationProfile,
        screenW: Int,
        screenH: Int
    ): PointF {
        spiralStepIndex = (spiralStepIndex + 1) % 12
        val baseX = profile.fogTarget.toPixelX(screenW)
        val baseY = profile.fogTarget.toPixelY(screenH)
        return when (pattern) {
            SweepPattern.SPIRAL_OUTWARD -> {
                val angle = spiralStepIndex * (Math.PI / 3.0)
                val radius = (screenH * 0.10f) + (spiralStepIndex * 8f)
                PointF(
                    (baseX + cos(angle).toFloat() * radius).coerceIn(screenW * 0.16f, screenW * 0.84f),
                    (baseY + sin(angle).toFloat() * radius).coerceIn(screenH * 0.18f, screenH * 0.80f)
                )
            }
            SweepPattern.GRID_SCAN -> {
                val col = spiralStepIndex % 4
                val row = spiralStepIndex / 4
                PointF(
                    screenW * (0.24f + col * 0.17f),
                    screenH * (0.25f + row * 0.22f)
                )
            }
            SweepPattern.EDGE_FIRST -> {
                val edgeOffsets = listOf(
                    0.22f to 0.22f, 0.78f to 0.22f, 0.78f to 0.74f, 0.22f to 0.74f,
                    0.50f to 0.20f, 0.82f to 0.48f, 0.50f to 0.76f, 0.18f to 0.48f
                )
                val pair = edgeOffsets[spiralStepIndex % edgeOffsets.size]
                PointF(screenW * pair.first, screenH * pair.second)
            }
        }
    }

    private fun performHumanizedTap(
        x: Float,
        y: Float,
        jitterPx: Int,
        screenW: Int,
        screenH: Int
    ) {
        val target = Humanizer.jitteredPoint(x, y, jitterPx, screenW, screenH)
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
