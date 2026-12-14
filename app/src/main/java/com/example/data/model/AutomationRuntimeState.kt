package com.example.data.model

enum class EnginePhase(val labelVi: String, val isActive: Boolean) {
    IDLE("Sẵn sàng", false),
    CHECKING_SCOUTS("Mở Trại Trinh Sát", true),
    WAITING_FOR_BUTTON("Quét & bấm Kính lúp", true),
    SCANNING_FOG("Quét & chọn Sương mù", true),
    DISPATCHING_SCOUT("Quét & bấm Thăm dò", true),
    RETURNING_CITY("Bấm Về thành phố", true),
    COLLECTING_CAVE_VILLAGE("Thu thập Hang & Làng", true),
    COOLDOWN_HUMANIZE("Nghỉ nhịp giữa các trinh sát", true),
    AUTO_BREAK("Tạm nghỉ an toàn theo lịch", true),
    CAPTCHA_PAUSED("Tạm dừng — Phát hiện Captcha!", false),
    ERROR("Cần cấp quyền hệ thống", false)
}

enum class ScoutActionStep(val index: Int, val labelVi: String) {
    NONE(0, "Chờ lượt"),
    OPEN_SCOUT(1, "Mở trinh sát"),
    TAP_SPYGLASS(2, "Kính lúp"),
    SELECT_FOG(3, "Chọn sương"),
    TAP_EXPLORE(4, "Thăm dò"),
    RETURN_CITY(5, "Về thành phố")
}

enum class ScoutStatus(val labelVi: String) {
    IDLE("Rảnh"),
    RUNNING_ACTION("Đang thao tác"),
    EXPLORING("Đang dò sương"),
    COLLECTING("Thu thập Hang/Làng"),
    DISABLED("Chưa mở")
}

data class ScoutSlotState(
    val slotNumber: Int,
    val status: ScoutStatus,
    val currentStep: ScoutActionStep = ScoutActionStep.NONE,
    val remainingSeconds: Int = 0,
    val totalDispatches: Int = 0,
    val currentSector: String = "—"
)

data class ScreenAnalysisSnapshot(
    val fogRatioPercent: Int = 0,
    val spyglassDetected: Boolean = false,
    val spyglassConfidence: Float = 0f,
    val exploreBtnDetected: Boolean = false,
    val exploreConfidence: Float = 0f,
    val returnCityDetected: Boolean = false,
    val caveOrVillageDetected: Boolean = false,
    val captchaRiskScore: Float = 0f,
    val lastAnalyzedAt: Long = 0L,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val analysisSource: String = "Chưa quét màn hình game",
    val matchedSummary: String = "Chưa có dữ liệu"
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
    val activeScoutSlot: Int = 0,
    val nextActionDelayMs: Int = 0,
    val lastActionDescription: String = "Chỉ cần đặt vị trí Trại Trinh Sát và chọn số lượng trinh sát",
    val pinScoutCampOverlayActive: Boolean = false,
    val scouts: List<ScoutSlotState> = listOf(
        ScoutSlotState(1, ScoutStatus.IDLE),
        ScoutSlotState(2, ScoutStatus.IDLE),
        ScoutSlotState(3, ScoutStatus.DISABLED)
    ),
    val screenSnapshot: ScreenAnalysisSnapshot = ScreenAnalysisSnapshot(),
    val permissions: PermissionStatus = PermissionStatus()
)
