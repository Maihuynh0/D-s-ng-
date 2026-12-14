package com.example.data.model

enum class ExplorationMode(val labelVi: String, val descriptionVi: String) {
    COMBINED("Toàn diện (Sương + Hang/Làng)", "Ưu tiên dò sương liên tục và thu thập Hang động, Làng bộ lạc phát hiện trực tiếp trên bản đồ game."),
    FOG_ONLY("Chỉ dò sương mù", "Tối đa tốc độ mở bản đồ sương mù, bỏ qua Hang động và Làng bộ lạc."),
    CAVES_AND_VILLAGES("Chỉ Hang & Làng", "Chỉ tìm và thu thập các mẫu Hang động, Làng bộ lạc đã chụp trên bản đồ.")
}

enum class SweepPattern(val labelVi: String) {
    SPIRAL_OUTWARD("Xoắn ốc từ trung tâm"),
    GRID_SCAN("Quét lưới ngang dọc"),
    EDGE_FIRST("Bám rìa sương chưa mở")
}

data class AutomationConfig(
    val scoutCount: Int = 2,
    val explorationMode: ExplorationMode = ExplorationMode.COMBINED,
    val sweepPattern: SweepPattern = SweepPattern.SPIRAL_OUTWARD,
    val collectCaves: Boolean = true,
    val collectVillages: Boolean = true,
    val stepIntervalMs: Int = 1400,
    val postTapSettleMs: Int = 1200,
    val cycleCooldownMs: Int = 2500,
    val matchThreshold: Float = 0.74f,
    val strictTemplateOnly: Boolean = true,
    val jitterRadiusPx: Int = 10,
    val autoBreakEnabled: Boolean = true,
    val runDurationMinutes: Int = 45,
    val breakDurationMinutes: Int = 8,
    val captchaAlertSound: Boolean = true,
    val captchaAlertVibration: Boolean = true,
    val captchaSensitivity: Float = 0.72f,
    val selectedPresetId: String = CalibrationPresets.PRESET_16_9.id
)
