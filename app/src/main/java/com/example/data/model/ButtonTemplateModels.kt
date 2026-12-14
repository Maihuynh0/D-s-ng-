package com.example.data.model

enum class ButtonTemplateKey(
    val titleVi: String,
    val hintVi: String,
    val shortCode: String,
    val isRequiredForFogLoop: Boolean,
    val isDynamicMapObject: Boolean,
    val defaultAnchorX: Float,
    val defaultAnchorY: Float
) {
    SCOUT_ICON(
        titleVi = "Nút Trinh Sát Rảnh",
        hintVi = "Chụp biểu tượng trinh sát đang rảnh ở mép trái hoặc Trại trinh sát",
        shortCode = "TS",
        isRequiredForFogLoop = true,
        isDynamicMapObject = false,
        defaultAnchorX = 0.08f,
        defaultAnchorY = 0.34f
    ),
    EXPLORE_BTN(
        titleVi = "Nút Dò Sương",
        hintVi = "Chụp nút ống nhòm 'Dò' hiện ra sau khi bấm vào trinh sát",
        shortCode = "DS",
        isRequiredForFogLoop = true,
        isDynamicMapObject = false,
        defaultAnchorX = 0.34f,
        defaultAnchorY = 0.68f
    ),
    SEND_BTN(
        titleVi = "Nút Gửi Trinh Sát",
        hintVi = "Chụp nút 'Gửi' khi chọn mục tiêu sương mù trên bản đồ",
        shortCode = "GT",
        isRequiredForFogLoop = true,
        isDynamicMapObject = false,
        defaultAnchorX = 0.72f,
        defaultAnchorY = 0.64f
    ),
    MARCH_BTN(
        titleVi = "Nút Hành Quân",
        hintVi = "Chụp nút 'Hành quân' xác nhận cử trinh sát xuất phát",
        shortCode = "HQ",
        isRequiredForFogLoop = true,
        isDynamicMapObject = false,
        defaultAnchorX = 0.76f,
        defaultAnchorY = 0.78f
    ),
    CAVE_ICON(
        titleVi = "Biểu tượng Hang Động",
        hintVi = "Chụp mẫu biểu tượng Hang động chưa khám phá trên bản đồ",
        shortCode = "HD",
        isRequiredForFogLoop = false,
        isDynamicMapObject = true,
        defaultAnchorX = 0.50f,
        defaultAnchorY = 0.50f
    ),
    VILLAGE_ICON(
        titleVi = "Biểu tượng Làng Bộ Lạc",
        hintVi = "Chụp mẫu biểu tượng Làng bộ lạc trên bản đồ",
        shortCode = "LB",
        isRequiredForFogLoop = false,
        isDynamicMapObject = true,
        defaultAnchorX = 0.50f,
        defaultAnchorY = 0.50f
    ),
    CAPTCHA_REF(
        titleVi = "Khung Xác Minh Captcha",
        hintVi = "Chụp tiêu đề hoặc nút xác nhận của bảng Captcha khi xuất hiện",
        shortCode = "CP",
        isRequiredForFogLoop = false,
        isDynamicMapObject = false,
        defaultAnchorX = 0.50f,
        defaultAnchorY = 0.45f
    )
}

data class ButtonTemplateInfo(
    val key: ButtonTemplateKey,
    val isCaptured: Boolean = false,
    val imagePath: String? = null,
    val anchorXRatio: Float = key.defaultAnchorX,
    val anchorYRatio: Float = key.defaultAnchorY,
    val widthRatio: Float = 0.08f,
    val heightRatio: Float = 0.10f,
    val sourceFrameWidth: Int = 960,
    val sourceFrameHeight: Int = 540,
    val capturedAt: Long = 0L,
    val lastMatchConfidence: Float = 0f,
    val lastMatchedAt: Long = 0L
)

data class TemplateMatchResult(
    val key: ButtonTemplateKey,
    val found: Boolean,
    val confidence: Float,
    val centerXRatio: Float,
    val centerYRatio: Float,
    val searchTimeMs: Long = 0L
)
