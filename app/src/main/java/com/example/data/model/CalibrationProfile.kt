package com.example.data.model

data class NormalizedPoint(
    val xRatio: Float,
    val yRatio: Float
) {
    fun toPixelX(screenWidth: Int): Float = (xRatio.coerceIn(0.02f, 0.98f)) * screenWidth
    fun toPixelY(screenHeight: Int): Float = (yRatio.coerceIn(0.02f, 0.98f)) * screenHeight
}

enum class CalibrationTargetKey(
    val titleVi: String,
    val hintVi: String,
    val shortCode: String
) {
    SCOUT_CAMP("Trại Trinh Sát / Phím tắt", "Biểu tượng trinh sát rảnh ở mép trái hoặc Trại Trinh Sát", "TS"),
    EXPLORE_BUTTON("Nút Dò Sương", "Nút ống nhòm 'Dò' trong menu trinh sát", "DS"),
    FOG_TARGET("Vùng Sương Mục Tiêu", "Khu vực sương mù ưu tiên trên bản đồ vương quốc", "SM"),
    SEND_SCOUT("Nút Gửi Trinh Sát", "Nút 'Gửi' khi chọn điểm sương mù", "GT"),
    MARCH_CONFIRM("Nút Hành Quân", "Nút xác nhận cử trinh sát xuất phát", "HQ"),
    CAVE_VILLAGE_SCAN("Vùng Hang & Làng", "Tâm vùng quét biểu tượng Hang động / Làng bộ lạc", "HL"),
    CAPTCHA_ZONE("Vùng Kiểm Tra Captcha", "Khung trung tâm nơi popup xác minh xuất hiện", "CP")
}

data class CalibrationProfile(
    val id: String,
    val nameVi: String,
    val resolutionLabel: String,
    val scoutCamp: NormalizedPoint,
    val exploreButton: NormalizedPoint,
    val fogTarget: NormalizedPoint,
    val sendScout: NormalizedPoint,
    val marchConfirm: NormalizedPoint,
    val caveVillageScan: NormalizedPoint,
    val captchaZone: NormalizedPoint
) {
    fun pointFor(key: CalibrationTargetKey): NormalizedPoint = when (key) {
        CalibrationTargetKey.SCOUT_CAMP -> scoutCamp
        CalibrationTargetKey.EXPLORE_BUTTON -> exploreButton
        CalibrationTargetKey.FOG_TARGET -> fogTarget
        CalibrationTargetKey.SEND_SCOUT -> sendScout
        CalibrationTargetKey.MARCH_CONFIRM -> marchConfirm
        CalibrationTargetKey.CAVE_VILLAGE_SCAN -> caveVillageScan
        CalibrationTargetKey.CAPTCHA_ZONE -> captchaZone
    }

    fun withPoint(key: CalibrationTargetKey, point: NormalizedPoint): CalibrationProfile = when (key) {
        CalibrationTargetKey.SCOUT_CAMP -> copy(scoutCamp = point)
        CalibrationTargetKey.EXPLORE_BUTTON -> copy(exploreButton = point)
        CalibrationTargetKey.FOG_TARGET -> copy(fogTarget = point)
        CalibrationTargetKey.SEND_SCOUT -> copy(sendScout = point)
        CalibrationTargetKey.MARCH_CONFIRM -> copy(marchConfirm = point)
        CalibrationTargetKey.CAVE_VILLAGE_SCAN -> copy(caveVillageScan = point)
        CalibrationTargetKey.CAPTCHA_ZONE -> copy(captchaZone = point)
    }
}

object CalibrationPresets {
    val PRESET_16_9 = CalibrationProfile(
        id = "preset_16_9",
        nameVi = "Chuẩn 16:9 Phổ Thông",
        resolutionLabel = "1920 × 1080",
        scoutCamp = NormalizedPoint(0.06f, 0.34f),
        exploreButton = NormalizedPoint(0.32f, 0.68f),
        fogTarget = NormalizedPoint(0.52f, 0.45f),
        sendScout = NormalizedPoint(0.72f, 0.64f),
        marchConfirm = NormalizedPoint(0.76f, 0.78f),
        caveVillageScan = NormalizedPoint(0.48f, 0.50f),
        captchaZone = NormalizedPoint(0.50f, 0.48f)
    )

    val PRESET_20_9 = CalibrationProfile(
        id = "preset_20_9",
        nameVi = "Màn Tràn Viền 20:9",
        resolutionLabel = "2400 × 1080",
        scoutCamp = NormalizedPoint(0.07f, 0.33f),
        exploreButton = NormalizedPoint(0.34f, 0.67f),
        fogTarget = NormalizedPoint(0.50f, 0.46f),
        sendScout = NormalizedPoint(0.69f, 0.63f),
        marchConfirm = NormalizedPoint(0.74f, 0.77f),
        caveVillageScan = NormalizedPoint(0.50f, 0.50f),
        captchaZone = NormalizedPoint(0.50f, 0.48f)
    )

    val PRESET_TABLET = CalibrationProfile(
        id = "preset_tablet",
        nameVi = "Máy Tính Bảng 16:10",
        resolutionLabel = "2560 × 1600",
        scoutCamp = NormalizedPoint(0.05f, 0.36f),
        exploreButton = NormalizedPoint(0.31f, 0.70f),
        fogTarget = NormalizedPoint(0.51f, 0.46f),
        sendScout = NormalizedPoint(0.73f, 0.65f),
        marchConfirm = NormalizedPoint(0.77f, 0.79f),
        caveVillageScan = NormalizedPoint(0.49f, 0.52f),
        captchaZone = NormalizedPoint(0.50f, 0.48f)
    )

    val ALL = listOf(PRESET_16_9, PRESET_20_9, PRESET_TABLET)

    fun byId(id: String): CalibrationProfile = ALL.firstOrNull { it.id == id } ?: PRESET_16_9
}
