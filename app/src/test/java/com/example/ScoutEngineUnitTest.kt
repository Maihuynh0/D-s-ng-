package com.example

import com.example.data.model.CalibrationPresets
import com.example.data.model.CalibrationTargetKey
import com.example.data.model.NormalizedPoint
import com.example.data.model.ScoutActionStep
import com.example.engine.Humanizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutEngineUnitTest {

    @Test
    fun humanizer_delayStaysWithinBounds() {
        repeat(50) {
            val delay = Humanizer.nextDelayMs(700, 1500)
            assertTrue("Delay $delay out of bounds", delay in 700..1500)
        }
    }

    @Test
    fun humanizer_tapAndSwipeDurationsAreOrganic() {
        repeat(25) {
            val tap = Humanizer.nextTapDurationMs()
            val swipe = Humanizer.nextSwipeDurationMs()
            assertTrue(tap in 68L..142L)
            assertTrue(swipe in 320L..580L)
        }
    }

    @Test
    fun calibrationPresets_convertNormalizedCoordinatesSafely() {
        val preset = CalibrationPresets.PRESET_20_9
        val screenW = 2400
        val screenH = 1080
        CalibrationTargetKey.entries.forEach { key ->
            val pt = preset.pointFor(key)
            val px = pt.toPixelX(screenW)
            val py = pt.toPixelY(screenH)
            assertTrue("Pixel X out of bounds for $key", px in 0f..screenW.toFloat())
            assertTrue("Pixel Y out of bounds for $key", py in 0f..screenH.toFloat())
        }
    }

    @Test
    fun calibrationProfile_withPointUpdatesTargetOnly() {
        val base = CalibrationPresets.PRESET_16_9
        val updated = base.withPoint(CalibrationTargetKey.FOG_TARGET, NormalizedPoint(0.66f, 0.33f))
        assertEquals(0.66f, updated.fogTarget.xRatio, 0.0001f)
        assertEquals(0.33f, updated.fogTarget.yRatio, 0.0001f)
        assertEquals(base.scoutCamp, updated.scoutCamp)
    }

    @Test
    fun scoutActionSteps_followExactFiveStepOrder() {
        val steps = ScoutActionStep.entries.filter { it != ScoutActionStep.NONE }
        assertEquals(5, steps.size)
        assertEquals(listOf(1, 2, 3, 4, 5), steps.map { it.index })
        assertEquals(
            listOf("Mở trinh sát", "Kính lúp", "Chọn sương", "Thăm dò", "Về thành phố"),
            steps.map { it.labelVi }
        )
    }
}
