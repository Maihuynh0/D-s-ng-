package com.example.engine

import android.graphics.PointF
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Anti-ban humanizer generating organic tap jitter, natural press durations,
 * and randomized inter-action pauses.
 */
object Humanizer {

    fun jitteredPoint(
        baseX: Float,
        baseY: Float,
        radiusPx: Int,
        screenWidth: Int,
        screenHeight: Int
    ): PointF {
        if (radiusPx <= 0) return PointF(baseX, baseY)
        val angle = Random.nextDouble(0.0, Math.PI * 2.0)
        val distance = sqrt(Random.nextDouble()) * radiusPx
        val dx = (cos(angle) * distance).toFloat()
        val dy = (sin(angle) * distance).toFloat()
        val clampedX = (baseX + dx).coerceIn(12f, (screenWidth - 12).coerceAtLeast(16).toFloat())
        val clampedY = (baseY + dy).coerceIn(12f, (screenHeight - 12).coerceAtLeast(16).toFloat())
        return PointF(clampedX, clampedY)
    }

    fun nextDelayMs(minMs: Int, maxMs: Int): Int {
        val low = minMs.coerceAtLeast(250)
        val high = maxMs.coerceAtLeast(low + 50)
        // Average of two uniforms approximates a triangular human-like distribution
        val u1 = Random.nextInt(low, high + 1)
        val u2 = Random.nextInt(low, high + 1)
        return (u1 + u2) / 2
    }

    fun nextTapDurationMs(): Long = Random.nextLong(68L, 142L)

    fun nextSwipeDurationMs(): Long = Random.nextLong(320L, 580L)
}
