package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.NormalizedPoint
import kotlin.math.abs

data class VisionTarget(
    val found: Boolean,
    val xRatio: Float,
    val yRatio: Float,
    val confidence: Float,
    val label: String
)

data class LiveGameVisionReport(
    val spyglassButton: VisionTarget,
    val fogPercent: Int,
    val fogTarget: VisionTarget,
    val exploreConfirmButton: VisionTarget,
    val returnCityButton: VisionTarget,
    val caveOrVillageTarget: VisionTarget,
    val captchaRiskScore: Float,
    val isCaptchaSuspected: Boolean,
    val frameWidth: Int,
    val frameHeight: Int
)

/**
 * Zero-setup computer vision scanner for Rise of Kingdoms screens:
 * Detects the Spyglass (Kính lúp), Kingdom Fog patches (Sương mù),
 * Explore/March pill buttons (Thăm dò), Return-to-City button (Về thành phố),
 * Caves/Villages, and Captcha dialogs directly from MediaProjection frames.
 */
object RoKScreenVision {

    fun inspectFullFrame(
        bitmap: Bitmap,
        scoutCampPoint: NormalizedPoint,
        captchaSensitivity: Float
    ): LiveGameVisionReport {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)

        val spyglass = detectSpyglassInPixels(pixels, fw, fh, scoutCampPoint)
        val (fogPct, fogTarget) = detectFogInPixels(pixels, fw, fh)
        val exploreBtn = detectActionButtonInPixels(pixels, fw, fh)
        val returnCity = detectReturnCityInPixels(pixels, fw, fh)
        val caveOrVillage = detectCaveOrVillageInPixels(pixels, fw, fh)
        val captchaRisk = detectCaptchaRiskInPixels(pixels, fw, fh)
        val captchaThreshold = (1.18f - captchaSensitivity * 0.55f).coerceIn(0.48f, 0.92f)

        return LiveGameVisionReport(
            spyglassButton = spyglass,
            fogPercent = fogPct,
            fogTarget = fogTarget,
            exploreConfirmButton = exploreBtn,
            returnCityButton = returnCity,
            caveOrVillageTarget = caveOrVillage,
            captchaRiskScore = captchaRisk,
            isCaptchaSuspected = captchaRisk >= captchaThreshold,
            frameWidth = fw,
            frameHeight = fh
        )
    }

    fun detectSpyglass(bitmap: Bitmap, scoutCampPoint: NormalizedPoint): VisionTarget {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)
        return detectSpyglassInPixels(pixels, fw, fh, scoutCampPoint)
    }

    fun detectFog(bitmap: Bitmap): Pair<Int, VisionTarget> {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)
        return detectFogInPixels(pixels, fw, fh)
    }

    fun detectExploreConfirmButton(bitmap: Bitmap): VisionTarget {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)
        return detectActionButtonInPixels(pixels, fw, fh)
    }

    fun detectReturnCityButton(bitmap: Bitmap): VisionTarget {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)
        return detectReturnCityInPixels(pixels, fw, fh)
    }

    fun detectCaptchaRisk(bitmap: Bitmap): Float {
        val fw = bitmap.width
        val fh = bitmap.height
        val pixels = IntArray(fw * fh)
        bitmap.getPixels(pixels, 0, fw, 0, 0, fw, fh)
        return detectCaptchaRiskInPixels(pixels, fw, fh)
    }

    private fun detectSpyglassInPixels(
        pixels: IntArray,
        fw: Int,
        fh: Int,
        scoutCampPoint: NormalizedPoint
    ): VisionTarget {
        val hsv = FloatArray(3)
        // Search ring around Scout Camp + right-side scout list panel
        val minX = ((scoutCampPoint.xRatio - 0.22f) * fw).toInt().coerceIn(8, fw - 24)
        val maxX = ((scoutCampPoint.xRatio + 0.28f) * fw).toInt().coerceIn(minX + 16, fw - 8)
        val minY = ((scoutCampPoint.yRatio - 0.14f) * fh).toInt().coerceIn(8, fh - 24)
        val maxY = ((scoutCampPoint.yRatio + 0.30f) * fh).toInt().coerceIn(minY + 16, fh - 8)

        val cellW = (fw * 0.055f).toInt().coerceAtLeast(18)
        val cellH = (fh * 0.075f).toInt().coerceAtLeast(18)
        val step = (cellW / 3).coerceAtLeast(5)

        var bestScore = 0f
        var bestCx = scoutCampPoint.xRatio
        var bestCy = (scoutCampPoint.yRatio + 0.12f).coerceAtMost(0.85f)

        var y = minY
        while (y + cellH <= maxY) {
            var x = minX
            while (x + cellW <= maxX) {
                var buttonToneHits = 0
                var brightSymbolHits = 0
                var total = 0
                var sy = y
                while (sy < y + cellH) {
                    var sx = x
                    while (sx < x + cellW) {
                        Color.colorToHSV(pixels[sy * fw + sx], hsv)
                        total++
                        // RoK circular spyglass / explore button: cyan-blue or gold badge with white spyglass
                        val isCyanBlue = hsv[0] in 176f..226f && hsv[1] > 0.42f && hsv[2] > 0.48f
                        val isGold = hsv[0] in 30f..52f && hsv[1] > 0.48f && hsv[2] > 0.55f
                        if (isCyanBlue || isGold) buttonToneHits++
                        if (hsv[1] < 0.22f && hsv[2] > 0.82f) brightSymbolHits++
                        sx += step
                    }
                    sy += step
                }
                if (total > 0) {
                    val btnRatio = buttonToneHits.toFloat() / total
                    val symRatio = brightSymbolHits.toFloat() / total
                    val score = if (btnRatio > 0.26f && symRatio in 0.06f..0.48f) {
                        (btnRatio * 0.72f + symRatio * 0.55f).coerceIn(0f, 1f)
                    } else 0f
                    if (score > bestScore) {
                        bestScore = score
                        bestCx = ((x + cellW / 2f) / fw.toFloat()).coerceIn(0.05f, 0.95f)
                        bestCy = ((y + cellH / 2f) / fh.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                }
                x += step
            }
            y += step
        }

        // Fallback check on right-side scout list Explore icon if popup didn't match near building
        if (bestScore < 0.32f) {
            val rx0 = (fw * 0.62f).toInt()
            val rx1 = (fw * 0.88f).toInt()
            val ry0 = (fh * 0.24f).toInt()
            val ry1 = (fh * 0.78f).toInt()
            var ry = ry0
            while (ry + cellH <= ry1) {
                var rx = rx0
                while (rx + cellW <= rx1) {
                    var greenBlueHits = 0
                    var total = 0
                    var sy = ry
                    while (sy < ry + cellH) {
                        var sx = rx
                        while (sx < rx + cellW) {
                            Color.colorToHSV(pixels[sy * fw + sx], hsv)
                            total++
                            val isAction = (hsv[0] in 95f..155f || hsv[0] in 180f..222f) &&
                                hsv[1] > 0.45f && hsv[2] > 0.50f
                            if (isAction) greenBlueHits++
                            sx += step
                        }
                        sy += step
                    }
                    val ratio = if (total > 0) greenBlueHits.toFloat() / total else 0f
                    if (ratio > bestScore && ratio > 0.36f) {
                        bestScore = ratio
                        bestCx = ((rx + cellW / 2f) / fw.toFloat()).coerceIn(0.05f, 0.95f)
                        bestCy = ((ry + cellH / 2f) / fh.toFloat()).coerceIn(0.05f, 0.95f)
                    }
                    rx += step
                }
                ry += step
            }
        }

        return VisionTarget(
            found = bestScore >= 0.32f,
            xRatio = bestCx,
            yRatio = bestCy,
            confidence = bestScore.coerceIn(0f, 1f),
            label = "Kính lúp"
        )
    }

    private fun detectFogInPixels(pixels: IntArray, fw: Int, fh: Int): Pair<Int, VisionTarget> {
        val hsv = FloatArray(3)
        val cols = 7
        val rows = 5
        val minX = fw * 0.16f
        val maxX = fw * 0.84f
        val minY = fh * 0.16f
        val maxY = fh * 0.76f
        val cellW = (maxX - minX) / cols
        val cellH = (maxY - minY) / rows

        var totalSamples = 0
        var totalFog = 0
        var bestScore = 0f
        var bestX = 0.50f
        var bestY = 0.46f
        var bestDensity = 0f

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x0 = (minX + c * cellW).toInt()
                val y0 = (minY + r * cellH).toInt()
                val x1 = (x0 + cellW).toInt().coerceAtMost(fw - 2)
                val y1 = (y0 + cellH).toInt().coerceAtMost(fh - 2)
                val stepX = ((x1 - x0) / 5).coerceAtLeast(3)
                val stepY = ((y1 - y0) / 5).coerceAtLeast(3)

                var count = 0
                var fog = 0
                var y = y0
                while (y < y1) {
                    var x = x0
                    while (x < x1) {
                        Color.colorToHSV(pixels[y * fw + x], hsv)
                        count++
                        totalSamples++
                        if (hsv[1] < 0.23f && hsv[2] in 0.44f..0.89f) {
                            fog++
                            totalFog++
                        }
                        x += stepX
                    }
                    y += stepY
                }

                if (count > 0) {
                    val density = fog.toFloat() / count.toFloat()
                    val cx = ((x0 + x1) / 2f) / fw.toFloat()
                    val cy = ((y0 + y1) / 2f) / fh.toFloat()
                    val centerBias = 1f - (abs(cx - 0.5f) + abs(cy - 0.46f)) * 0.25f
                    val score = density * centerBias
                    if (density >= 0.28f && score > bestScore) {
                        bestScore = score
                        bestDensity = density
                        bestX = cx
                        bestY = cy
                    }
                }
            }
        }

        val overallPct = if (totalSamples > 0) ((totalFog * 100f) / totalSamples).toInt().coerceIn(0, 100) else 0
        return overallPct to VisionTarget(
            found = bestDensity >= 0.28f,
            xRatio = bestX,
            yRatio = bestY,
            confidence = bestDensity.coerceIn(0f, 1f),
            label = "Vùng sương"
        )
    }

    private fun detectActionButtonInPixels(pixels: IntArray, fw: Int, fh: Int): VisionTarget {
        val hsv = FloatArray(3)
        // RoK Explore / Thăm dò / Hành quân buttons appear in center-right or lower-right popup regions
        val minX = (fw * 0.36f).toInt()
        val maxX = (fw * 0.88f).toInt()
        val minY = (fh * 0.42f).toInt()
        val maxY = (fh * 0.88f).toInt()

        val boxW = (fw * 0.11f).toInt().coerceAtLeast(48)
        val boxH = (fh * 0.065f).toInt().coerceAtLeast(22)
        val stepX = (boxW / 4).coerceAtLeast(8)
        val stepY = (boxH / 3).coerceAtLeast(6)

        var bestRatio = 0f
        var bestX = 0.72f
        var bestY = 0.66f

        var y = minY
        while (y + boxH <= maxY) {
            var x = minX
            while (x + boxW <= maxX) {
                var hits = 0
                var total = 0
                var sy = y
                while (sy < y + boxH) {
                    var sx = x
                    while (sx < x + boxW) {
                        Color.colorToHSV(pixels[sy * fw + sx], hsv)
                        total++
                        val isGreenBtn = hsv[0] in 92f..156f && hsv[1] > 0.44f && hsv[2] > 0.42f
                        val isBlueBtn = hsv[0] in 188f..224f && hsv[1] > 0.46f && hsv[2] > 0.48f
                        val isGoldBtn = hsv[0] in 32f..52f && hsv[1] > 0.50f && hsv[2] > 0.56f
                        if (isGreenBtn || isBlueBtn || isGoldBtn) hits++
                        sx += stepX
                    }
                    sy += stepY
                }
                val ratio = if (total > 0) hits.toFloat() / total else 0f
                if (ratio > bestRatio) {
                    bestRatio = ratio
                    bestX = ((x + boxW / 2f) / fw.toFloat()).coerceIn(0.10f, 0.92f)
                    bestY = ((y + boxH / 2f) / fh.toFloat()).coerceIn(0.15f, 0.92f)
                }
                x += stepX
            }
            y += stepY
        }

        return VisionTarget(
            found = bestRatio >= 0.42f,
            xRatio = bestX,
            yRatio = bestY,
            confidence = bestRatio.coerceIn(0f, 1f),
            label = "Nút Thăm dò"
        )
    }

    private fun detectReturnCityInPixels(pixels: IntArray, fw: Int, fh: Int): VisionTarget {
        val hsv = FloatArray(3)
        // Bottom-left Home/Return-to-City button in RoK
        val minX = (fw * 0.02f).toInt()
        val maxX = (fw * 0.14f).toInt()
        val minY = (fh * 0.76f).toInt()
        val maxY = (fh * 0.96f).toInt()

        val boxW = (fw * 0.055f).toInt().coerceAtLeast(24)
        val boxH = (fh * 0.09f).toInt().coerceAtLeast(24)
        val step = 4

        var bestScore = 0f
        var bestX = 0.068f
        var bestY = 0.87f

        var y = minY
        while (y + boxH <= maxY) {
            var x = minX
            while (x + boxW <= maxX) {
                var warmOrCyanHits = 0
                var total = 0
                var sy = y
                while (sy < y + boxH) {
                    var sx = x
                    while (sx < x + boxW) {
                        Color.colorToHSV(pixels[sy * fw + sx], hsv)
                        total++
                        if (hsv[1] > 0.35f && hsv[2] > 0.45f) warmOrCyanHits++
                        sx += step
                    }
                    sy += step
                }
                val ratio = if (total > 0) warmOrCyanHits.toFloat() / total else 0f
                if (ratio > bestScore) {
                    bestScore = ratio
                    bestX = ((x + boxW / 2f) / fw.toFloat()).coerceIn(0.03f, 0.14f)
                    bestY = ((y + boxH / 2f) / fh.toFloat()).coerceIn(0.78f, 0.94f)
                }
                x += step
            }
            y += step
        }

        return VisionTarget(
            found = bestScore >= 0.25f,
            xRatio = bestX,
            yRatio = bestY,
            confidence = bestScore.coerceIn(0f, 1f),
            label = "Về thành phố"
        )
    }

    private fun detectCaveOrVillageInPixels(pixels: IntArray, fw: Int, fh: Int): VisionTarget {
        val hsv = FloatArray(3)
        val minX = (fw * 0.16f).toInt()
        val maxX = (fw * 0.84f).toInt()
        val minY = (fh * 0.16f).toInt()
        val maxY = (fh * 0.75f).toInt()
        val step = (fw / 48).coerceAtLeast(6)

        var bestScore = 0f
        var bestX = 0.5f
        var bestY = 0.5f
        var bestLabel = "Hang/Làng"

        var y = minY
        while (y < maxY) {
            var x = minX
            while (x < maxX) {
                Color.colorToHSV(pixels[y * fw + x], hsv)
                val isCaveGold = hsv[0] in 32f..50f && hsv[1] > 0.64f && hsv[2] > 0.70f
                val isVillageCyan = hsv[0] in 160f..192f && hsv[1] > 0.58f && hsv[2] > 0.62f
                if (isCaveGold || isVillageCyan) {
                    val score = hsv[1] * hsv[2]
                    if (score > bestScore) {
                        bestScore = score
                        bestX = x.toFloat() / fw.toFloat()
                        bestY = y.toFloat() / fh.toFloat()
                        bestLabel = if (isCaveGold) "Hang động" else "Làng bộ lạc"
                    }
                }
                x += step
            }
            y += step
        }

        return VisionTarget(
            found = bestScore > 0.48f,
            xRatio = bestX,
            yRatio = bestY,
            confidence = bestScore.coerceIn(0f, 1f),
            label = bestLabel
        )
    }

    private fun detectCaptchaRiskInPixels(pixels: IntArray, fw: Int, fh: Int): Float {
        val hsv = FloatArray(3)
        val capX = fw / 2
        val capY = (fh * 0.48f).toInt()
        var brightCenter = 0
        var totalCenter = 0

        val stepY = (fh / 24).coerceAtLeast(4)
        val stepX = (fw / 24).coerceAtLeast(4)
        for (dy in -fh / 8..fh / 8 step stepY) {
            for (dx in -fw / 8..fw / 8 step stepX) {
                val px = (capX + dx).coerceIn(0, fw - 1)
                val py = (capY + dy).coerceIn(0, fh - 1)
                Color.colorToHSV(pixels[py * fw + px], hsv)
                totalCenter++
                if (hsv[2] > 0.78f && hsv[1] < 0.32f) brightCenter++
            }
        }

        val cornerBrightness = listOf(
            pixels[10 * fw + 10],
            pixels[10 * fw + (fw - 11)],
            pixels[(fh - 11) * fw + 10],
            pixels[(fh - 11) * fw + (fw - 11)]
        ).map { px ->
            Color.colorToHSV(px, hsv)
            hsv[2]
        }.average().toFloat()

        val centerBrightRatio = if (totalCenter > 0) brightCenter.toFloat() / totalCenter else 0f
        if (centerBrightRatio < 0.50f || cornerBrightness > 0.34f) {
            return (centerBrightRatio * 0.4f).coerceIn(0f, 0.5f)
        }
        val dimmedEdge = (1f - cornerBrightness).coerceIn(0f, 1f)
        return (centerBrightRatio * 0.65f + dimmedEdge * 0.35f).coerceIn(0f, 1f)
    }
}
