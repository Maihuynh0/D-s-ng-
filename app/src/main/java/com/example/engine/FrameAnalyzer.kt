package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import com.example.data.local.TemplateStorage
import com.example.data.model.ButtonTemplateKey
import com.example.data.model.CalibrationProfile
import com.example.data.model.ScreenAnalysisSnapshot
import com.example.data.model.TemplateMatchResult
import kotlin.math.abs

data class FrameAnalysisResult(
    val snapshot: ScreenAnalysisSnapshot,
    val bestFogPointNormalized: PointF?,
    val caveMatch: TemplateMatchResult?,
    val villageMatch: TemplateMatchResult?,
    val isCaptchaSuspected: Boolean,
    val allMatches: Map<ButtonTemplateKey, TemplateMatchResult>
)

/**
 * Analyzes live MediaProjection frames directly from Rise of Kingdoms:
 * 1. Matches user-captured button templates via TemplateMatcher
 * 2. Scans ONLY the central Kingdom playfield (excluding HUD bars/minimap/chat) for fog cells
 * 3. Detects Captcha dialogs using captured CAPTCHA_REF template or modal contrast signature
 */
object FrameAnalyzer {

    fun matchSingleButton(
        bitmap: Bitmap,
        key: ButtonTemplateKey,
        templateStorage: TemplateStorage,
        threshold: Float
    ): TemplateMatchResult {
        val info = templateStorage.templatesFlow.value[key]
            ?: return TemplateMatchResult(key, false, 0f, key.defaultAnchorX, key.defaultAnchorY)
        if (!info.isCaptured) {
            return TemplateMatchResult(key, false, 0f, info.anchorXRatio, info.anchorYRatio)
        }
        val tmpl = templateStorage.loadTemplateBitmap(key)
            ?: return TemplateMatchResult(key, false, 0f, info.anchorXRatio, info.anchorYRatio)
        return try {
            val result = TemplateMatcher.match(bitmap, tmpl, info, threshold)
            templateStorage.updateLastMatch(key, result.confidence)
            result
        } finally {
            tmpl.recycle()
        }
    }

    fun analyzeFullFrame(
        bitmap: Bitmap,
        profile: CalibrationProfile,
        templateStorage: TemplateStorage,
        matchThreshold: Float,
        captchaSensitivity: Float
    ): FrameAnalysisResult {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 64 || height <= 64) {
            return FrameAnalysisResult(
                snapshot = ScreenAnalysisSnapshot(analysisSource = "Khung hình không hợp lệ"),
                bestFogPointNormalized = null,
                caveMatch = null,
                villageMatch = null,
                isCaptchaSuspected = false,
                allMatches = emptyMap()
            )
        }

        // 1. Run template matching for all captured templates
        val matchMap = mutableMapOf<ButtonTemplateKey, TemplateMatchResult>()
        ButtonTemplateKey.entries.forEach { key ->
            val info = templateStorage.templatesFlow.value[key]
            if (info?.isCaptured == true) {
                matchMap[key] = matchSingleButton(bitmap, key, templateStorage, matchThreshold)
            }
        }

        // 2. Scan central playable Kingdom map ONLY (exclude HUD edges)
        val fogResult = scanPlayfieldFog(bitmap)

        // 3. Captcha check: either captured CAPTCHA_REF matched OR center modal contrast
        val captchaTemplateMatch = matchMap[ButtonTemplateKey.CAPTCHA_REF]
        val modalCaptchaRisk = detectCenterModalCaptchaRisk(bitmap, profile)
        val threshold = (1.18f - captchaSensitivity * 0.55f).coerceIn(0.48f, 0.92f)
        val captchaSuspected = (captchaTemplateMatch?.found == true) ||
            (modalCaptchaRisk >= threshold)

        val matchedNames = matchMap.values
            .filter { it.found }
            .joinToString(", ") { "${it.key.shortCode} ${(it.confidence * 100).toInt()}%" }
            .ifBlank { "Không có nút nào khớp" }

        val snapshot = ScreenAnalysisSnapshot(
            fogRatioPercent = fogResult.first,
            idleScoutMatched = matchMap[ButtonTemplateKey.SCOUT_ICON]?.found == true,
            caveMatched = matchMap[ButtonTemplateKey.CAVE_ICON]?.found == true,
            villageMatched = matchMap[ButtonTemplateKey.VILLAGE_ICON]?.found == true,
            captchaRiskScore = maxOf(modalCaptchaRisk, captchaTemplateMatch?.confidence ?: 0f),
            lastAnalyzedAt = System.currentTimeMillis(),
            frameWidth = width,
            frameHeight = height,
            analysisSource = "Game Live (${width}×${height})",
            matchedSummary = matchedNames
        )

        return FrameAnalysisResult(
            snapshot = snapshot,
            bestFogPointNormalized = fogResult.second,
            caveMatch = matchMap[ButtonTemplateKey.CAVE_ICON],
            villageMatch = matchMap[ButtonTemplateKey.VILLAGE_ICON],
            isCaptchaSuspected = captchaSuspected,
            allMatches = matchMap
        )
    }

    /**
     * Scans a 7x5 grid inside the safe central playfield (15%..85% X, 16%..76% Y)
     * so taps never hit HUD menus, chat box, minimap, or resource bars.
     */
    fun scanPlayfieldFog(bitmap: Bitmap): Pair<Int, PointF?> {
        val width = bitmap.width
        val height = bitmap.height
        val hsv = FloatArray(3)

        val cols = 7
        val rows = 5
        val minX = width * 0.16f
        val maxX = width * 0.84f
        val minY = height * 0.17f
        val maxY = height * 0.75f
        val cellW = (maxX - minX) / cols
        val cellH = (maxY - minY) / rows

        var totalSamples = 0
        var totalFogSamples = 0
        var bestCellScore = 0f
        var bestCellCenter: PointF? = null

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val cx0 = (minX + c * cellW).toInt()
                val cy0 = (minY + r * cellH).toInt()
                val cx1 = (cx0 + cellW).toInt().coerceAtMost(width - 2)
                val cy1 = (cy0 + cellH).toInt().coerceAtMost(height - 2)

                var cellCount = 0
                var cellFog = 0
                val stepX = ((cx1 - cx0) / 5).coerceAtLeast(3)
                val stepY = ((cy1 - cy0) / 5).coerceAtLeast(3)

                var y = cy0
                while (y < cy1) {
                    var x = cx0
                    while (x < cx1) {
                        val px = bitmap.getPixel(x, y)
                        Color.colorToHSV(px, hsv)
                        cellCount++
                        totalSamples++
                        // RoK Fog of War: pale cool cloud/mist (low saturation, medium-high value)
                        if (hsv[1] < 0.23f && hsv[2] in 0.44f..0.89f) {
                            cellFog++
                            totalFogSamples++
                        }
                        x += stepX
                    }
                    y += stepY
                }

                if (cellCount > 0) {
                    val density = cellFog.toFloat() / cellCount.toFloat()
                    // Slight preference for middle ring over extreme corners
                    val normCx = ((cx0 + cx1) / 2f) / width.toFloat()
                    val normCy = ((cy0 + cy1) / 2f) / height.toFloat()
                    val centerWeight = 1f - (abs(normCx - 0.5f) + abs(normCy - 0.46f)) * 0.25f
                    val score = density * centerWeight
                    if (density >= 0.30f && score > bestCellScore) {
                        bestCellScore = score
                        bestCellCenter = PointF(normCx, normCy)
                    }
                }
            }
        }

        val overallFogPercent = if (totalSamples > 0) {
            ((totalFogSamples * 100f) / totalSamples).toInt().coerceIn(0, 100)
        } else 0

        return overallFogPercent to bestCellCenter
    }

    private fun detectCenterModalCaptchaRisk(bitmap: Bitmap, profile: CalibrationProfile): Float {
        val width = bitmap.width
        val height = bitmap.height
        val hsv = FloatArray(3)
        val capX = (profile.captchaZone.xRatio * width).toInt().coerceIn(10, width - 11)
        val capY = (profile.captchaZone.yRatio * height).toInt().coerceIn(10, height - 11)
        var brightCenter = 0
        var totalCenter = 0

        val stepY = (height / 24).coerceAtLeast(4)
        val stepX = (width / 24).coerceAtLeast(4)
        for (dy in -height / 8..height / 8 step stepY) {
            for (dx in -width / 8..width / 8 step stepX) {
                val px = (capX + dx).coerceIn(0, width - 1)
                val py = (capY + dy).coerceIn(0, height - 1)
                Color.colorToHSV(bitmap.getPixel(px, py), hsv)
                totalCenter++
                if (hsv[2] > 0.78f && hsv[1] < 0.32f) {
                    brightCenter++
                }
            }
        }

        val cornerBrightness = listOf(
            bitmap.getPixel(10, 10),
            bitmap.getPixel(width - 11, 10),
            bitmap.getPixel(10, height - 11),
            bitmap.getPixel(width - 11, height - 11)
        ).map { px ->
            Color.colorToHSV(px, hsv)
            hsv[2]
        }.average().toFloat()

        val centerBrightRatio = if (totalCenter > 0) brightCenter.toFloat() / totalCenter else 0f
        if (centerBrightRatio < 0.50f || cornerBrightness > 0.34f) return (centerBrightRatio * 0.4f).coerceIn(0f, 0.5f)
        val dimmedEdge = (1f - cornerBrightness).coerceIn(0f, 1f)
        return (centerBrightRatio * 0.65f + dimmedEdge * 0.35f).coerceIn(0f, 1f)
    }
}
