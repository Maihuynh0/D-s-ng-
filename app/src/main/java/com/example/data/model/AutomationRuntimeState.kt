package com.example.data.model

enum class EnginePhase(val labelVi: String, val isActive: Boolean) {
    IDLE("Sẵn sàng", false),
    CHECKING_SCOUTS("Kiểm tra trinh sát rảnh", true),
    SCANNING_FOG("Quét vùng sương mù", true),
    DISPATCHING_SCOUT("Gửi trinh sát xuất phát", true),
    COLLECTING_CAVE_VILLAGE("Thu thập Hang & Làng", true),
    COOLDOWN_HUMANIZE("Nghỉ nhịp Anti-ban", true),
    AUTO_BREAK("Tạm nghỉ an toàn theo lịch", true),
    CAPTCHA_PAUSED("Tạm dừng — Phát hiện Captcha!", false),
    ERROR("Cần kiểm tra quyền hệ thống", false)
}

enum class ScoutStatus(val labelVi: String) {
    IDLE("Rảnh"),
    EXPLORING("Đang dò sương"),
    COLLECTING("Thu thập Hang/Làng"),
    RETURNING("Đang hồi về"),
    DISABLED("Chưa mở")
}

data class ScoutSlotState(
    val slotNumber: Int,
    val status: ScoutStatus,
    val remainingSeconds: Int = 0,
    val totalDispatches: Int = 0,
    val currentSector: String = "—"
)

data class ScreenAnalysisSnapshot(
    val fogRatioPercent: Int = 0,
    val idleScoutIndicatorDetected: Boolean = false,
    val caveOrVillageCandidates: Int = 0,
    val captchaRiskScore: Float = 0f,
    val lastAnalyzedAt: Long = 0L,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val analysisSource: String = "Chờ khung hình"
)

data class PermissionStatus(
    val accessibilityEnabled: Boolean = false,
    val overlayEnabled: Boolean = false,
    val mediaProjectionGranted: Boolean = false,
    val notificationGranted: Boolean = true,
    val rokInstalledPackage: String? = null
) {
    val allRequiredForOverlay: Boolean
        get() = accessibilityEnabled && overlayEnabled

    val allReadyForFullAuto: Boolean
        get() = accessibilityEnabled && overlayEnabled && mediaProjectionGranted
}

data class AutomationRuntimeState(
    val phase: EnginePhase = EnginePhase.IDLE,
    val overlayVisible: Boolean = false,
    val activeSessionId: Long? = null,
    val sessionStartedAt: Long? = null,
    val sessionFogsExplored: Int = 0,
    val sessionCavesCollected: Int = 0,
    val sessionVillagesVisited: Int = 0,
    val sessionCaptchaCount: Int = 0,
    val nextActionDelayMs: Int = 0,
    val lastActionDescription: String = "Chưa bắt đầu phiên dò sương",
    val calibrationOverlayActive: Boolean = false,
    val activeCalibrationKey: CalibrationTargetKey = CalibrationTargetKey.SCOUT_CAMP,
    val scouts: List<ScoutSlotState> = listOf(
        ScoutSlotState(1, ScoutStatus.IDLE),
        ScoutSlotState(2, ScoutStatus.IDLE),
        ScoutSlotState(3, ScoutStatus.DISABLED)
    ),
    val screenSnapshot: ScreenAnalysisSnapshot = ScreenAnalysisSnapshot(),
    val permissions: PermissionStatus = PermissionStatus()
)
