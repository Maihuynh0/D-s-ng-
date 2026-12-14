package com.example.data.model

enum class EnginePhase(val labelVi: String, val isActive: Boolean) {
    IDLE("Sẵn sàng", false),
    CHECKING_SCOUTS("Quét nút Trinh sát rảnh", true),
    WAITING_FOR_BUTTON("Chờ nút kế tiếp xuất hiện", true),
    SCANNING_FOG("Quét sương & Hang/Làng trong game", true),
    DISPATCHING_SCOUT("Xác nhận gửi trinh sát", true),
    COLLECTING_CAVE_VILLAGE("Thu thập Hang & Làng", true),
    COOLDOWN_HUMANIZE("Nghỉ nhịp giữa chu trình", true),
    AUTO_BREAK("Tạm nghỉ an toàn theo lịch", true),
    CAPTCHA_PAUSED("Tạm dừng — Phát hiện Captcha!", false),
    ERROR("Cần đủ quyền & mẫu nút", false)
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
    val idleScoutMatched: Boolean = false,
    val caveMatched: Boolean = false,
    val villageMatched: Boolean = false,
    val captchaRiskScore: Float = 0f,
    val lastAnalyzedAt: Long = 0L,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val analysisSource: String = "Chưa có khung hình game",
    val matchedSummary: String = "Chưa quét"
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
    val lastActionDescription: String = "Hãy chụp ảnh các nút trong game để nhận diện chính xác",
    val captureOverlayActive: Boolean = false,
    val activeTemplateKey: ButtonTemplateKey = ButtonTemplateKey.SCOUT_ICON,
    val captureBoxSizeLevel: Int = 1, // 0 = Nhỏ, 1 = Vừa, 2 = Lớn
    val scouts: List<ScoutSlotState> = listOf(
        ScoutSlotState(1, ScoutStatus.IDLE),
        ScoutSlotState(2, ScoutStatus.IDLE),
        ScoutSlotState(3, ScoutStatus.DISABLED)
    ),
    val screenSnapshot: ScreenAnalysisSnapshot = ScreenAnalysisSnapshot(),
    val lastMatchResults: Map<ButtonTemplateKey, TemplateMatchResult> = emptyMap(),
    val permissions: PermissionStatus = PermissionStatus()
)
