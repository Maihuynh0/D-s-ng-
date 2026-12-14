package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.ButtonTemplateInfo
import com.example.data.model.TemplateMatchResult
import kotlin.math.abs

/**
 * Fast 2-pass coarse-to-fine RGB+Luma template matcher for locating captured
 * Rise of Kingdoms UI buttons and map icons on live MediaProjection frames.
 */
object TemplateMatcher {

    fun match(
        frame: Bitmap,
        template: Bitmap,
        info: ButtonTemplateInfo,
        threshold: Float
    ): TemplateMatchResult {
        val startMs = System.currentTimeMillis()
        val fw = frame.width
        val fh = frame.height
        if (fw < 64 || fh < 64) {
            return TemplateMatchResult(info.key, false, 0f, info.anchorXRatio, info.anchorYRatio, 0L)
        }

        // Scale template if current frame width differs from capture frame width
        val scaleFactor = if (info.sourceFrameWidth > 0 && abs(fw - info.sourceFrameWidth) > 12) {
            fw.toFloat() / info.sourceFrameWidth.toFloat()
        } else {
            1f
        }

        val scaledTemplate = if (abs(scaleFactor - 1f) > 0.04f) {
            val tw = (template.width * scaleFactor).toInt().coerceIn(12, fw - 4)
            val th = (template.height * scaleFactor).toInt().coerceIn(12, fh - 4)
            Bitmap.createScaledBitmap(template, tw, th, true)
        } else {
            template
        }

        try {
            val tw = scaledTemplate.width
            val th = scaledTemplate.height
            if (tw >= fw || th >= fh || tw < 8 || th < 8) {
                return TemplateMatchResult(info.key, false, 0f, info.anchorXRatio, info.anchorYRatio, 0L)
            }

            // Define search bounds
            val (minX, maxX, minY, maxY) = if (info.key.isDynamicMapObject) {
                // Search playable Kingdom map area excluding HUD borders
                val x0 = (fw * 0.12f).toInt().coerceIn(0, fw - tw)
                val x1 = (fw * 0.88f - tw).toInt().coerceIn(x0, fw - tw)
                val y0 = (fh * 0.13f).toInt().coerceIn(0, fh - th)
                val y1 = (fh * 0.80f - th).toInt().coerceIn(y0, fh - th)
                intArrayOf(x0, x1, y0, y1)
            } else {
                // Search generous neighborhood around captured button anchor (±24%)
                val anchorCx = (info.anchorXRatio * fw).toInt()
                val anchorCy = (info.anchorYRatio * fh).toInt()
                val marginX = (fw * 0.24f).toInt()
                val marginY = (fh * 0.24f).toInt()
                val x0 = (anchorCx - marginX - tw / 2).coerceIn(0, fw - tw)
                val x1 = (anchorCx + marginX - tw / 2).coerceIn(x0, fw - tw)
                val y0 = (anchorCy - marginY - th / 2).coerceIn(0, fh - th)
                val y1 = (anchorCy + marginY - th / 2).coerceIn(y0, fh - th)
                intArrayOf(x0, x1, y0, y1)
            }

            val framePixels = IntArray(fw * fh)
            frame.getPixels(framePixels, 0, fw, 0, 0, fw, fh)
            val tmplPixels = IntArray(tw * th)
            scaledTemplate.getPixels(tmplPixels, 0, tw, 0, 0, tw, th)

            // Pass 1: Coarse scan
            val coarseStep = 3
            val sampleStep = 3
            var bestCoarseScore = -1f
            var bestX = minX
            var bestY = minY

            var y = minY
            while (y <= maxY) {
                var x = minX
                while (x <= maxX) {
                    val score = computeSimilarity(
                        framePixels, fw,
                        tmplPixels, tw, th,
                        x, y, sampleStep
                    )
                    if (score > bestCoarseScore) {
                        bestCoarseScore = score
                        bestX = x
                        bestY = y
                    }
                    x += coarseStep
                }
                y += coarseStep
            }

            // Pass 2: Fine 1px refinement around top coarse match
            val fineX0 = (bestX - coarseStep).coerceIn(minX, maxX)
            val fineX1 = (bestX + coarseStep).coerceIn(minX, maxX)
            val fineY0 = (bestY - coarseStep).coerceIn(minY, maxY)
            val fineY1 = (bestY + coarseStep).coerceIn(minY, maxY)

            var bestFineScore = bestCoarseScore
            var fineBestX = bestX
            var fineBestY = bestY

            for (fy in fineY0..fineY1) {
                for (fx in fineX0..fineX1) {
                    val score = computeSimilarity(
                        framePixels, fw,
                        tmplPixels, tw, th,
                        fx, fy, 2
                    )
                    if (score > bestFineScore) {
                        bestFineScore = score
                        fineBestX = fx
                        fineBestY = fy
                    }
                }
            }

            val centerXRatio = ((fineBestX + tw / 2f) / fw.toFloat()).coerceIn(0.02f, 0.98f)
            val centerYRatio = ((fineBestY + th / 2f) / fh.toFloat()).coerceIn(0.02f, 0.98f)
            val elapsed = System.currentTimeMillis() - startMs

            return TemplateMatchResult(
                key = info.key,
                found = bestFineScore >= threshold,
                confidence = bestFineScore.coerceIn(0f, 1f),
                centerXRatio = centerXRatio,
                centerYRatio = centerYRatio,
                searchTimeMs = elapsed
            )
        } finally {
            if (scaledTemplate !== template) {
                scaledTemplate.recycle()
            }
        }
    }

    private fun computeSimilarity(
        framePixels: IntArray,
        fw: Int,
        tmplPixels: IntArray,
        tw: Int,
        th: Int,
        offsetX: Int,
        offsetY: Int,
        step: Int
    ): Float {
        var totalDiff = 0L
        var samples = 0
        var ty = 1
        while (ty < th - 1) {
            val fRow = (offsetY + ty) * fw
            val tRow = ty * tw
            var tx = 1
            while (tx < tw - 1) {
                val fp = framePixels[fRow + offsetX + tx]
                val tp = tmplPixels[tRow + tx]
                val dr = abs(Color.red(fp) - Color.red(tp))
                val dg = abs(Color.green(fp) - Color.green(tp))
                val db = abs(Color.blue(fp) - Color.blue(tp))
                totalDiff += (dr + dg + db)
                samples++
                tx += step
            }
            ty += step
        }
        if (samples == 0) return 0f
        val maxPossible = samples * 3.0 * 255.0
        return (1.0 - (totalDiff.toDouble() / maxPossible)).toFloat().coerceIn(0f, 1f)
    }
}
