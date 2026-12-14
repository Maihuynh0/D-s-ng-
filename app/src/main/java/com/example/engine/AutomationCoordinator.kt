package com.example.engine

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.PointF
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.example.data.local.ExplorationRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TemplateStorage
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.ButtonTemplateKey
import com.example.data.model.CalibrationProfile
import com.example.data.model.EnginePhase
import com.example.data.model.ExplorationMode
import com.example.data.model.LogSeverity
import com.example.data.model.NormalizedPoint
import com.example.data.model.PermissionStatus
import com.example.data.model.ScoutSlotState
import com.example.data.model.ScoutStatus
import com.example.data.model.SweepPattern
import com.example.data.model.TemplateMatchResult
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
    private val explorationRepository: ExplorationRepository,
    private val templateStorage: TemplateStorage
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

    fun toggleCaptureOverlay(targetKey: ButtonTemplateKey? = null) {
        val nextActive = if (targetKey != null) true else !_runtimeState.value.captureOverlayActive
        val nextKey = targetKey ?: _runtimeState.value.activeTemplateKey
        _runtimeState.update {
            it.copy(
                captureOverlayActive = nextActive,
                activeTemplateKey = nextKey
            )
        }
        if (nextActive && !_runtimeState.value.overlayVisible) {
            startFloatingOverlay()
        }
    }

    fun selectTemplateKey(key: ButtonTemplateKey) {
        _runtimeState.update { it.copy(activeTemplateKey = key) }
    }

    fun cycleCaptureBoxSize() {
        _runtimeState.update { state ->
            state.copy(captureBoxSizeLevel = (state.captureBoxSizeLevel + 1) % 3)
        }
    }

    fun captureButtonFromGameScreen(
        key: ButtonTemplateKey,
        leftRatio: Float,
        topRatio: Float,
        rightRatio: Float,
        bottomRatio: Float
    ): Boolean {
        val frame = ScreenCaptureService.captureLatestBitmap() ?: return false
        return try {
            val fw = frame.width
            val fh = frame.height
            val x0 = (leftRatio * fw).toInt().coerceIn(0, fw - 12)
            val y0 = (topRatio * fh).toInt().coerceIn(0, fh - 12)
            val x1 = (rightRatio * fw).toInt().coerceIn(x0 + 10, fw)
            val y1 = (bottomRatio * fh).toInt().coerceIn(y0 + 10, fh)
            val cropped = Bitmap.createBitmap(frame, x0, y0, x1 - x0, y1 - y0)
            try {
                val centerX = ((x0 + x1) / 2f) / fw.toFloat()
                val centerY = ((y0 + y1) / 2f) / fh.toFloat()
                val widthR = (x1 - x0).toFloat() / fw.toFloat()
                val heightR = (y1 - y0).toFloat() / fh.toFloat()
                templateStorage.saveTemplate(
                    key = key,
                    croppedBitmap = cropped,
                    anchorXRatio = centerX,
                    anchorYRatio = centerY,
                    widthRatio = widthR,
                    heightRatio = heightR,
                    sourceFrameWidth = fw,
                    sourceFrameHeight = fh
                )
                _runtimeState.update {
                    it.copy(lastActionDescription = "Đã chụp mẫu ${key.titleVi} (${x1 - x0}×${y1 - y0}px)")
                }
                scope.launch {
                    val sid = _runtimeState.value.activeSessionId ?: 0L
                    explorationRepository.addLog(
                        sessionId = sid,
                        category = "Chụp mẫu nút",
                        message = "Đã lưu ảnh nút ${key.titleVi} trực tiếp từ game",
                        severity = LogSeverity.SUCCESS,
                        detailMeta = "${x1 - x0}×${y1 - y0}px tại (${(centerX * 100).toInt()}%, ${(centerY * 100).toInt()}%)"
                    )
                }
                true
            } finally {
                cropped.recycle()
            }
        } catch (_: Throwable) {
            false
        } finally {
            frame.recycle()
        }
    }

    fun deleteTemplate(key: ButtonTemplateKey) {
        templateStorage.deleteTemplate(key)
    }

    fun startAutomation() {
        refreshPermissions()
        val perms = _runtimeState.value.permissions
        if (!perms.accessibilityEnabled) {
            _runtimeState.update {
                it.copy(
                    phase = EnginePhase.ERROR,
                    lastActionDescription = "Thiếu quyền Trợ năng (AccessibilityService) để thao tác."
                )
            }
            return
        }
        if (!perms.mediaProjectionGranted) {
            _runtimeState.update {
                it.copy(
                    phase = EnginePhase.ERROR,
                    lastActionDescription = "Cần bật quyền Quay chụp màn hình để quét dữ liệu trực tiếp trong game."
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
            if (config.strictTemplateOnly) {
                val missing = templateStorage.missingRequiredTemplates()
                if (missing.isNotEmpty()) {
                    val names = missing.joinToString(", ") { it.titleVi }
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.ERROR,
                            lastActionDescription = "Chưa chụp đủ ảnh mẫu nút: $names"
                        )
                    }
                    return@launch
                }
            }

            val sessionId = explorationRepository.startSession(
                scoutCount = config.scoutCount,
                modeLabel = config.explorationMode.labelVi
            )
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Phiên mới",
                message = "Bắt đầu quét game trực tiếp (${config.scoutCount} trinh sát • Giãn cách ${config.stepIntervalMs}ms)",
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
                    lastActionDescription = "Đang quét màn hình game để tìm trinh sát rảnh..."
                )
            }

            startScoutCountdownTicker()

            var lastBreakAtMs = System.currentTimeMillis()

            while (isActive) {
                val liveConfig = preferencesRepository.configFlow.first()
                val liveProfile = preferencesRepository.calibrationFlow.first()

                if (!ScreenCaptureService.isProjectionActive()) {
                    stopAutomation("Mất kết nối Quay chụp màn hình — đã dừng để tránh bấm nhầm")
                    break
                }

                // Scheduled Anti-ban break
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
                            message = "Tạm nghỉ ${liveConfig.breakDurationMinutes} phút theo lịch trình",
                            severity = LogSeverity.INFO
                        )
                        delay(liveConfig.breakDurationMinutes * 60_000L)
                        lastBreakAtMs = System.currentTimeMillis()
                    }
                }

                // Step 0: Check Captcha on live screen
                if (checkLiveCaptcha(sessionId, liveConfig, liveProfile)) {
                    break
                }

                val idleScout = _runtimeState.value.scouts.firstOrNull {
                    it.slotNumber <= liveConfig.scoutCount && it.status == ScoutStatus.IDLE
                }

                if (idleScout == null) {
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.COOLDOWN_HUMANIZE,
                            lastActionDescription = "Cả ${liveConfig.scoutCount} trinh sát đang bận, chờ hồi..."
                        )
                    }
                    delay(liveConfig.cycleCooldownMs.toLong())
                    continue
                }

                // Step 1: Verify SCOUT_ICON actually appears on screen BEFORE tapping
                _runtimeState.update {
                    it.copy(
                        phase = EnginePhase.CHECKING_SCOUTS,
                        lastActionDescription = "Tìm nút Trinh sát rảnh trên màn hình game..."
                    )
                }

                val scoutMatch = waitAndMatchButton(
                    key = ButtonTemplateKey.SCOUT_ICON,
                    config = liveConfig,
                    profile = liveProfile,
                    sessionId = sessionId,
                    timeoutMs = 2000L
                )

                if (scoutMatch == null) {
                    _runtimeState.update {
                        it.copy(
                            phase = EnginePhase.COOLDOWN_HUMANIZE,
                            lastActionDescription = "Không thấy nút Trinh sát rảnh — chờ ${liveConfig.cycleCooldownMs}ms rồi quét lại"
                        )
                    }
                    delay(liveConfig.cycleCooldownMs.toLong())
                    continue
                }

                // Execute verified multi-step sequence with clear spacing
                executeVerifiedCycle(
                    sessionId = sessionId,
                    scoutSlot = idleScout.slotNumber,
                    scoutMatch = scoutMatch,
                    config = liveConfig,
                    profile = liveProfile
                )

                // Clear cooldown between cycles
                val cooldown = liveConfig.cycleCooldownMs + Random.nextInt(150, 550)
                _runtimeState.update {
                    it.copy(
                        phase = EnginePhase.COOLDOWN_HUMANIZE,
                        nextActionDelayMs = cooldown,
                        lastActionDescription = "Nghỉ rõ nhịp ${cooldown}ms trước lượt quét tiếp theo"
                    )
                }
                delay(cooldown.toLong())
            }
        }
    }

    private suspend fun executeVerifiedCycle(
        sessionId: Long,
        scoutSlot: Int,
        scoutMatch: TemplateMatchResult,
        config: AutomationConfig,
        profile: CalibrationProfile
    ) {
        val (screenW, screenH) = getScreenDimensions()

        // Tap verified Scout icon
        _runtimeState.update {
            it.copy(lastActionDescription = "Trinh sát #$scoutSlot: Bấm nút Trinh sát (${(scoutMatch.confidence * 100).toInt()}%)")
        }
        tapNormalizedPoint(scoutMatch.centerXRatio, scoutMatch.centerYRatio, config.jitterRadiusPx, screenW, screenH)
        delay(config.postTapSettleMs.toLong())

        if (checkLiveCaptcha(sessionId, config, profile)) return

        // Step 2: Wait & Verify EXPLORE_BTN appears
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.WAITING_FOR_BUTTON,
                lastActionDescription = "Trinh sát #$scoutSlot: Chờ nút Dò Sương xuất hiện..."
            )
        }
        val exploreMatch = waitAndMatchButton(
            key = ButtonTemplateKey.EXPLORE_BTN,
            config = config,
            profile = profile,
            sessionId = sessionId,
            timeoutMs = 4200L
        )
        if (exploreMatch == null) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Hủy lượt an toàn",
                message = "Không thấy Nút Dò Sương — hủy lượt để tránh bấm nhầm",
                severity = LogSeverity.WARNING
            )
            _runtimeState.update {
                it.copy(lastActionDescription = "Không thấy Nút Dò Sương — đã hủy lượt an toàn")
            }
            return
        }

        tapNormalizedPoint(exploreMatch.centerXRatio, exploreMatch.centerYRatio, config.jitterRadiusPx, screenW, screenH)
        // Extra settle time so Kingdom map finishes zooming/panning to target
        delay((config.postTapSettleMs + 450L))

        if (checkLiveCaptcha(sessionId, config, profile)) return

        // Step 3: Scan live game map directly (Cave / Village / Fog)
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.SCANNING_FOG,
                lastActionDescription = "Quét dữ liệu trực tiếp trên bản đồ game..."
            )
        }

        val liveFrame = ScreenCaptureService.captureLatestBitmap()
        if (liveFrame == null) {
            _runtimeState.update { it.copy(lastActionDescription = "Không lấy được khung hình bản đồ game") }
            return
        }

        val analysis = try {
            FrameAnalyzer.analyzeFullFrame(
                bitmap = liveFrame,
                profile = profile,
                templateStorage = templateStorage,
                matchThreshold = config.matchThreshold,
                captchaSensitivity = config.captchaSensitivity
            )
        } finally {
            liveFrame.recycle()
        }

        _runtimeState.update {
            it.copy(
                screenSnapshot = analysis.snapshot,
                lastMatchResults = analysis.allMatches
            )
        }

        if (analysis.isCaptchaSuspected) {
            handleCaptchaDetected(sessionId, config)
            return
        }

        // Decide target: Cave / Village first if enabled & matched, else Fog cell
        var selectedKind = "Sương mù"
        var targetNorm: PointF? = null

        if (config.explorationMode != ExplorationMode.FOG_ONLY) {
            val cave = analysis.caveMatch
            val village = analysis.villageMatch
            if (config.collectCaves && cave != null && cave.found) {
                selectedKind = "Hang động"
                targetNorm = PointF(cave.centerXRatio, cave.centerYRatio)
            } else if (config.collectVillages && village != null && village.found) {
                selectedKind = "Làng bộ lạc"
                targetNorm = PointF(village.centerXRatio, village.centerYRatio)
            }
        }

        if (targetNorm == null && config.explorationMode != ExplorationMode.CAVES_AND_VILLAGES) {
            targetNorm = analysis.bestFogPointNormalized ?: computeSafeMapSweepNormalized(config.sweepPattern)
            selectedKind = "Sương mù"
        }

        if (targetNorm == null) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Quét bản đồ",
                message = "Không thấy Hang/Làng khớp mẫu trên khung hình hiện tại",
                severity = LogSeverity.INFO
            )
            return
        }

        tapNormalizedPoint(targetNorm.x, targetNorm.y, config.jitterRadiusPx, screenW, screenH)
        delay(config.stepIntervalMs.toLong())

        if (checkLiveCaptcha(sessionId, config, profile)) return

        // Step 4: Wait & Verify SEND_BTN appears
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.WAITING_FOR_BUTTON,
                lastActionDescription = "Chờ nút Gửi Trinh Sát xuất hiện..."
            )
        }
        val sendMatch = waitAndMatchButton(
            key = ButtonTemplateKey.SEND_BTN,
            config = config,
            profile = profile,
            sessionId = sessionId,
            timeoutMs = 4200L
        )
        if (sendMatch == null) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Hủy lượt an toàn",
                message = "Không thấy Nút Gửi Trinh Sát sau khi chạm $selectedKind — bỏ qua",
                severity = LogSeverity.WARNING
            )
            _runtimeState.update {
                it.copy(lastActionDescription = "Không thấy Nút Gửi — bỏ qua để tránh bấm loạn")
            }
            return
        }

        tapNormalizedPoint(sendMatch.centerXRatio, sendMatch.centerYRatio, config.jitterRadiusPx, screenW, screenH)
        delay(config.stepIntervalMs.toLong())

        if (checkLiveCaptcha(sessionId, config, profile)) return

        // Step 5: Wait & Verify MARCH_BTN appears
        _runtimeState.update {
            it.copy(
                phase = EnginePhase.DISPATCHING_SCOUT,
                lastActionDescription = "Chờ nút Hành Quân xác nhận..."
            )
        }
        val marchMatch = waitAndMatchButton(
            key = ButtonTemplateKey.MARCH_BTN,
            config = config,
            profile = profile,
            sessionId = sessionId,
            timeoutMs = 4200L
        )
        if (marchMatch == null) {
            explorationRepository.addLog(
                sessionId = sessionId,
                category = "Hủy lượt an toàn",
                message = "Không thấy Nút Hành Quân — bỏ qua",
                severity = LogSeverity.WARNING
            )
            return
        }

        tapNormalizedPoint(marchMatch.centerXRatio, marchMatch.centerYRatio, config.jitterRadiusPx, screenW, screenH)

        val travelSeconds = Random.nextInt(14, 28)
        val coordMeta = "(${(targetNorm.x * 100).toInt()}%, ${(targetNorm.y * 100).toInt()}%)"

        when (selectedKind) {
            "Hang động" -> {
                updateScoutSlot(scoutSlot, ScoutStatus.COLLECTING, travelSeconds, "Hang động $coordMeta")
                _runtimeState.update { it.copy(sessionCavesCollected = it.sessionCavesCollected + 1) }
            }
            "Làng bộ lạc" -> {
                updateScoutSlot(scoutSlot, ScoutStatus.COLLECTING, travelSeconds, "Làng $coordMeta")
                _runtimeState.update { it.copy(sessionVillagesVisited = it.sessionVillagesVisited + 1) }
            }
            else -> {
                updateScoutSlot(scoutSlot, ScoutStatus.EXPLORING, travelSeconds, "Sương $coordMeta")
                _runtimeState.update { it.copy(sessionFogsExplored = it.sessionFogsExplored + 1) }
            }
        }

        syncSessionRecord(sessionId, "Đang chạy")
        explorationRepository.addLog(
            sessionId = sessionId,
            category = selectedKind,
            message = "Trinh sát #$scoutSlot xuất phát: $selectedKind $coordMeta",
            severity = LogSeverity.SUCCESS,
            detailMeta = "Khớp nút ${(marchMatch.confidence * 100).toInt()}% • Nghỉ ${travelSeconds}s"
        )
    }

    private suspend fun waitAndMatchButton(
        key: ButtonTemplateKey,
        config: AutomationConfig,
        profile: CalibrationProfile,
        sessionId: Long,
        timeoutMs: Long
    ): TemplateMatchResult? {
        val info = templateStorage.templatesFlow.value[key]
        val isCaptured = info?.isCaptured == true

        if (!isCaptured) {
            if (config.strictTemplateOnly) {
                return null
            }
            val fallback = fallbackNormalizedPoint(key, profile)
            return TemplateMatchResult(key, true, 0.5f, fallback.xRatio, fallback.yRatio, 0L)
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        var bestSeen: TemplateMatchResult? = null

        while (System.currentTimeMillis() <= deadline) {
            val bitmap = ScreenCaptureService.captureLatestBitmap()
            if (bitmap != null) {
                val res = try {
                    FrameAnalyzer.matchSingleButton(bitmap, key, templateStorage, config.matchThreshold)
                } finally {
                    bitmap.recycle()
                }
                _runtimeState.update { state ->
                    state.copy(lastMatchResults = state.lastMatchResults + (key to res))
                }
                if (bestSeen == null || res.confidence > bestSeen.confidence) {
                    bestSeen = res
                }
                if (res.found) {
                    return res
                }
            }
            delay(520L)
        }

        if (!config.strictTemplateOnly) {
            val fallback = fallbackNormalizedPoint(key, profile)
            return TemplateMatchResult(key, true, bestSeen?.confidence ?: 0f, fallback.xRatio, fallback.yRatio, 0L)
        }
        return null
    }

    private fun fallbackNormalizedPoint(key: ButtonTemplateKey, profile: CalibrationProfile): NormalizedPoint {
        return when (key) {
            ButtonTemplateKey.SCOUT_ICON -> profile.scoutCamp
            ButtonTemplateKey.EXPLORE_BTN -> profile.exploreButton
            ButtonTemplateKey.SEND_BTN -> profile.sendScout
            ButtonTemplateKey.MARCH_BTN -> profile.marchConfirm
            ButtonTemplateKey.CAVE_ICON, ButtonTemplateKey.VILLAGE_ICON -> profile.caveVillageScan
            ButtonTemplateKey.CAPTCHA_REF -> profile.captchaZone
        }
    }

    private suspend fun checkLiveCaptcha(
        sessionId: Long,
        config: AutomationConfig,
        profile: CalibrationProfile
    ): Boolean {
        val frame = ScreenCaptureService.captureLatestBitmap() ?: return false
        val analysis = try {
            FrameAnalyzer.analyzeFullFrame(
                bitmap = frame,
                profile = profile,
                templateStorage = templateStorage,
                matchThreshold = config.matchThreshold,
                captchaSensitivity = config.captchaSensitivity
            )
        } finally {
            frame.recycle()
        }
        _runtimeState.update {
            it.copy(
                screenSnapshot = analysis.snapshot,
                lastMatchResults = analysis.allMatches
            )
        }
        if (analysis.isCaptchaSuspected) {
            handleCaptchaDetected(sessionId, config)
            return true
        }
        return false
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
                ?: explorationRepository.startSession(config.scoutCount, "Quét trực tiếp game")

            if (simulateCaptcha) {
                handleCaptchaDetected(sid, config)
            } else {
                val bitmap = ScreenCaptureService.captureLatestBitmap()
                if (bitmap != null) {
                    val result = try {
                        FrameAnalyzer.analyzeFullFrame(
                            bitmap = bitmap,
                            profile = profile,
                            templateStorage = templateStorage,
                            matchThreshold = config.matchThreshold,
                            captchaSensitivity = config.captchaSensitivity
                        )
                    } finally {
                        bitmap.recycle()
                    }
                    _runtimeState.update {
                        it.copy(
                            screenSnapshot = result.snapshot,
                            lastMatchResults = result.allMatches,
                            lastActionDescription = "Quét game: Sương ${result.snapshot.fogRatioPercent}% • Khớp: ${result.snapshot.matchedSummary}"
                        )
                    }
                    explorationRepository.addLog(
                        sessionId = sid,
                        category = "Quét trực tiếp",
                        message = "Sương ${result.snapshot.fogRatioPercent}% • Khớp nút: ${result.snapshot.matchedSummary}",
                        severity = LogSeverity.INFO
                    )
                } else {
                    _runtimeState.update {
                        it.copy(lastActionDescription = "Chưa bật Quay chụp màn hình để lấy khung hình thật từ game.")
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
                            slot.copy(status = ScoutStatus.IDLE, remainingSeconds = 0, currentSector = "Rảnh")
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

    private fun computeSafeMapSweepNormalized(pattern: SweepPattern): PointF {
        spiralStepIndex = (spiralStepIndex + 1) % 12
        return when (pattern) {
            SweepPattern.SPIRAL_OUTWARD -> {
                val angle = spiralStepIndex * (Math.PI / 3.0)
                val radius = 0.10f + (spiralStepIndex * 0.015f)
                PointF(
                    (0.50f + cos(angle).toFloat() * radius).coerceIn(0.18f, 0.82f),
                    (0.46f + sin(angle).toFloat() * radius).coerceIn(0.20f, 0.72f)
                )
            }
            SweepPattern.GRID_SCAN -> {
                val col = spiralStepIndex % 4
                val row = spiralStepIndex / 4
                PointF(
                    0.24f + col * 0.17f,
                    0.24f + row * 0.20f
                )
            }
            SweepPattern.EDGE_FIRST -> {
                val edgeOffsets = listOf(
                    0.22f to 0.24f, 0.78f to 0.24f, 0.78f to 0.70f, 0.22f to 0.70f,
                    0.50f to 0.22f, 0.80f to 0.46f, 0.50f to 0.72f, 0.20f to 0.46f
                )
                val pair = edgeOffsets[spiralStepIndex % edgeOffsets.size]
                PointF(pair.first, pair.second)
            }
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
