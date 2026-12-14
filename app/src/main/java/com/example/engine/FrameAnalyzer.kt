package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import com.example.data.model.CalibrationProfile
import com.example.data.model.ScreenAnalysisSnapshot
import kotlin.math.abs

data class FrameAnalysisResult(
    val snapshot: ScreenAnalysisSnapshot,
    val bestFogPoint: PointF?,
    val bestCaveOrVillagePoint: PointF?,
    val isCaptchaSuspected: Boolean
)

/**
 * Analyzes downscaled MediaProjection Bitmap frames using color/luminance signatures:
 * - Fog regions: low-saturation cool gray/white cloud tones across map area
 * - Idle scout indicator: warm amber/emerald badge near calibrated scout camp region
 * - Cave/Village highlights: saturated gold/cyan map icon clusters
 * - Captcha popup: bright bounded center modal frame with high contrast border
 */
object FrameAnalyzer {

    fun analyze(
        bitmap: Bitmap,
        profile: CalibrationProfile,
        captchaSensitivity: Float
    ): FrameAnalysisResult {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 8 || height <= 8) {
            return FrameAnalysisResult(
                snapshot = ScreenAnalysisSnapshot(analysisSource = "Khung hình không hợp lệ"),
                bestFogPoint = null,
                bestCaveOrVillagePoint = null,
                isCaptchaSuspected = false
            )
        }

        val stepX = (width / 36).coerceAtLeast(4)
        val stepY = (height / 24).coerceAtLeast(4)

        var fogSamples = 0
        var mapSamples = 0
        var bestFogScore = -1f
        var bestFogPt: PointF? = null

        var candidateMarkers = 0
        var bestMarkerScore = -1f
        var bestMarkerPt: PointF? = null

        val hsv = FloatArray(3)
        val minMapX = (width * 0.14f).toInt()
        val maxMapX = (width * 0.88f).toInt()
        val minMapY = (height * 0.14f).toInt()
        val maxMapY = (height * 0.84f).toInt()

        var y = minMapY
        while (y < maxMapY) {
            var x = minMapX
            while (x < maxMapX) {
                val pixel = bitmap.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val valB = hsv[2]
                mapSamples++

                // Fog of war signature: pale desaturated cloud/mist tones
                if (sat < 0.22f && valB in 0.42f..0.88f) {
                    fogSamples++
                    val centerBias = 1f - (abs(x - width * 0.5f) / width + abs(y - height * 0.48f) / height) * 0.35f
                    val score = (1f - sat) * valB * centerBias
                    if (score > bestFogScore) {
                        bestFogScore = score
                        bestFogPt = PointF(x.toFloat(), y.toFloat())
                    }
                }

                // Cave (warm amber/gold) or Village (vivid cyan/emerald) markers
                val isGoldMarker = hue in 32f..54f && sat > 0.58f && valB > 0.65f
                val isVillageMarker = hue in 155f..195f && sat > 0.52f && valB > 0.58f
                if (isGoldMarker || isVillageMarker) {
                    candidateMarkers++
                    val score = sat * valB
                    if (score > bestMarkerScore) {
                        bestMarkerScore = score
                        bestMarkerPt = PointF(x.toFloat(), y.toFloat())
                    }
                }
                x += stepX
            }
            y += stepY
        }

        // Check idle scout badge near calibrated scout camp location
        val scoutX = (profile.scoutCamp.xRatio * width).toInt().coerceIn(4, width - 5)
        val scoutY = (profile.scoutCamp.yRatio * height).toInt().coerceIn(4, height - 5)
        var idleSignal = false
        for (dy in -12..12 step 6) {
            for (dx in -12..12 step 6) {
                val sx = (scoutX + dx).coerceIn(0, width - 1)
                val sy = (scoutY + dy).coerceIn(0, height - 1)
                Color.colorToHSV(bitmap.getPixel(sx, sy), hsv)
                if ((hsv[0] in 20f..65f || hsv[0] in 110f..165f) && hsv[1] > 0.45f && hsv[2] > 0.5f) {
                    idleSignal = true
                    break
                }
            }
            if (idleSignal) break
        }

        // Captcha modal detector: checks bright parchment/white dialog box in center with dimmed outer edges
        val capX = (profile.captchaZone.xRatio * width).toInt().coerceIn(10, width - 11)
        val capY = (profile.captchaZone.yRatio * height).toInt().coerceIn(10, height - 11)
        var brightCenterCount = 0
        var centerChecks = 0
        for (dy in -height / 8..height / 8 step (height / 24).coerceAtLeast(4)) {
            for (dx in -width / 8..width / 8 step (width / 24).coerceAtLeast(4)) {
                val px = (capX + dx).coerceIn(0, width - 1)
                val py = (capY + dy).coerceIn(0, height - 1)
                Color.colorToHSV(bitmap.getPixel(px, py), hsv)
                centerChecks++
                if (hsv[2] > 0.78f && hsv[1] < 0.35f) {
                    brightCenterCount++
                }
            }
        }
        val cornerBrightness = listOf(
            bitmap.getPixel(8, 8),
            bitmap.getPixel(width - 9, 8),
            bitmap.getPixel(8, height - 9),
            bitmap.getPixel(width - 9, height - 9)
        ).map { px ->
            Color.colorToHSV(px, hsv)
            hsv[2]
        }.average().toFloat()

        val centerBrightRatio = if (centerChecks > 0) brightCenterCount.toFloat() / centerChecks else 0f
        val dimmedEdgeFactor = (1f - cornerBrightness).coerceIn(0f, 1f)
        val captchaRisk = (centerBrightRatio * 0.65f + dimmedEdgeFactor * 0.35f).coerceIn(0f, 1f)
        val threshold = (1.18f - captchaSensitivity * 0.55f).coerceIn(0.45f, 0.92f)
        val captchaSuspected = centerBrightRatio > 0.52f && cornerBrightness < 0.32f && captchaRisk >= threshold

        val fogRatioPercent = if (mapSamples > 0) ((fogSamples * 100f) / mapSamples).toInt().coerceIn(0, 100) else 0

        val snapshot = ScreenAnalysisSnapshot(
            fogRatioPercent = fogRatioPercent,
            idleScoutIndicatorDetected = idleSignal,
            caveOrVillageCandidates = candidateMarkers,
            captchaRiskScore = captchaRisk,
            lastAnalyzedAt = System.currentTimeMillis(),
            frameWidth = width,
            frameHeight = height,
            analysisSource = "MediaProjection (${width}×${height})"
        )

        return FrameAnalysisResult(
            snapshot = snapshot,
            bestFogPoint = bestFogPt,
            bestCaveOrVillagePoint = bestMarkerPt,
            isCaptchaSuspected = captchaSuspected
        )
    }
}
