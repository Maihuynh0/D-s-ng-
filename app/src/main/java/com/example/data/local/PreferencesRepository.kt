package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AutomationConfig
import com.example.data.model.CalibrationPresets
import com.example.data.model.CalibrationProfile
import com.example.data.model.CalibrationTargetKey
import com.example.data.model.ExplorationMode
import com.example.data.model.NormalizedPoint
import com.example.data.model.SweepPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rok_scout_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SCOUT_COUNT = intPreferencesKey("scout_count")
        val EXPLORATION_MODE = stringPreferencesKey("exploration_mode")
        val SWEEP_PATTERN = stringPreferencesKey("sweep_pattern")
        val COLLECT_CAVES = booleanPreferencesKey("collect_caves")
        val COLLECT_VILLAGES = booleanPreferencesKey("collect_villages")
        val MIN_DELAY_MS = intPreferencesKey("min_delay_ms")
        val MAX_DELAY_MS = intPreferencesKey("max_delay_ms")
        val JITTER_RADIUS_PX = intPreferencesKey("jitter_radius_px")
        val AUTO_BREAK_ENABLED = booleanPreferencesKey("auto_break_enabled")
        val RUN_DURATION_MIN = intPreferencesKey("run_duration_min")
        val BREAK_DURATION_MIN = intPreferencesKey("break_duration_min")
        val CAPTCHA_SOUND = booleanPreferencesKey("captcha_sound")
        val CAPTCHA_VIBRATION = booleanPreferencesKey("captcha_vibration")
        val CAPTCHA_SENSITIVITY = floatPreferencesKey("captcha_sensitivity")
        val SELECTED_PRESET_ID = stringPreferencesKey("selected_preset_id")

        fun pointX(key: CalibrationTargetKey) = floatPreferencesKey("cal_${key.name}_x")
        fun pointY(key: CalibrationTargetKey) = floatPreferencesKey("cal_${key.name}_y")
    }

    val configFlow: Flow<AutomationConfig> = context.dataStore.data.map { prefs ->
        val mode = prefs[Keys.EXPLORATION_MODE]?.let {
            runCatching { ExplorationMode.valueOf(it) }.getOrNull()
        } ?: ExplorationMode.COMBINED
        val pattern = prefs[Keys.SWEEP_PATTERN]?.let {
            runCatching { SweepPattern.valueOf(it) }.getOrNull()
        } ?: SweepPattern.SPIRAL_OUTWARD

        AutomationConfig(
            scoutCount = (prefs[Keys.SCOUT_COUNT] ?: 2).coerceIn(1, 3),
            explorationMode = mode,
            sweepPattern = pattern,
            collectCaves = prefs[Keys.COLLECT_CAVES] ?: true,
            collectVillages = prefs[Keys.COLLECT_VILLAGES] ?: true,
            minDelayMs = (prefs[Keys.MIN_DELAY_MS] ?: 750).coerceIn(300, 5000),
            maxDelayMs = (prefs[Keys.MAX_DELAY_MS] ?: 1650).coerceIn(500, 8000),
            jitterRadiusPx = (prefs[Keys.JITTER_RADIUS_PX] ?: 14).coerceIn(0, 40),
            autoBreakEnabled = prefs[Keys.AUTO_BREAK_ENABLED] ?: true,
            runDurationMinutes = (prefs[Keys.RUN_DURATION_MIN] ?: 45).coerceIn(10, 180),
            breakDurationMinutes = (prefs[Keys.BREAK_DURATION_MIN] ?: 8).coerceIn(2, 60),
            captchaAlertSound = prefs[Keys.CAPTCHA_SOUND] ?: true,
            captchaAlertVibration = prefs[Keys.CAPTCHA_VIBRATION] ?: true,
            captchaSensitivity = (prefs[Keys.CAPTCHA_SENSITIVITY] ?: 0.72f).coerceIn(0.4f, 0.95f),
            selectedPresetId = prefs[Keys.SELECTED_PRESET_ID] ?: CalibrationPresets.PRESET_16_9.id
        )
    }

    val calibrationFlow: Flow<CalibrationProfile> = context.dataStore.data.map { prefs ->
        val base = CalibrationPresets.byId(prefs[Keys.SELECTED_PRESET_ID] ?: CalibrationPresets.PRESET_16_9.id)
        fun readPoint(key: CalibrationTargetKey, fallback: NormalizedPoint): NormalizedPoint {
            val x = prefs[Keys.pointX(key)] ?: fallback.xRatio
            val y = prefs[Keys.pointY(key)] ?: fallback.yRatio
            return NormalizedPoint(x.coerceIn(0.02f, 0.98f), y.coerceIn(0.02f, 0.98f))
        }
        base.copy(
            scoutCamp = readPoint(CalibrationTargetKey.SCOUT_CAMP, base.scoutCamp),
            exploreButton = readPoint(CalibrationTargetKey.EXPLORE_BUTTON, base.exploreButton),
            fogTarget = readPoint(CalibrationTargetKey.FOG_TARGET, base.fogTarget),
            sendScout = readPoint(CalibrationTargetKey.SEND_SCOUT, base.sendScout),
            marchConfirm = readPoint(CalibrationTargetKey.MARCH_CONFIRM, base.marchConfirm),
            caveVillageScan = readPoint(CalibrationTargetKey.CAVE_VILLAGE_SCAN, base.caveVillageScan),
            captchaZone = readPoint(CalibrationTargetKey.CAPTCHA_ZONE, base.captchaZone)
        )
    }

    suspend fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
        context.dataStore.edit { prefs ->
            val current = AutomationConfig(
                scoutCount = prefs[Keys.SCOUT_COUNT] ?: 2,
                explorationMode = prefs[Keys.EXPLORATION_MODE]?.let {
                    runCatching { ExplorationMode.valueOf(it) }.getOrNull()
                } ?: ExplorationMode.COMBINED,
                sweepPattern = prefs[Keys.SWEEP_PATTERN]?.let {
                    runCatching { SweepPattern.valueOf(it) }.getOrNull()
                } ?: SweepPattern.SPIRAL_OUTWARD,
                collectCaves = prefs[Keys.COLLECT_CAVES] ?: true,
                collectVillages = prefs[Keys.COLLECT_VILLAGES] ?: true,
                minDelayMs = prefs[Keys.MIN_DELAY_MS] ?: 750,
                maxDelayMs = prefs[Keys.MAX_DELAY_MS] ?: 1650,
                jitterRadiusPx = prefs[Keys.JITTER_RADIUS_PX] ?: 14,
                autoBreakEnabled = prefs[Keys.AUTO_BREAK_ENABLED] ?: true,
                runDurationMinutes = prefs[Keys.RUN_DURATION_MIN] ?: 45,
                breakDurationMinutes = prefs[Keys.BREAK_DURATION_MIN] ?: 8,
                captchaAlertSound = prefs[Keys.CAPTCHA_SOUND] ?: true,
                captchaAlertVibration = prefs[Keys.CAPTCHA_VIBRATION] ?: true,
                captchaSensitivity = prefs[Keys.CAPTCHA_SENSITIVITY] ?: 0.72f,
                selectedPresetId = prefs[Keys.SELECTED_PRESET_ID] ?: CalibrationPresets.PRESET_16_9.id
            )
            val updated = transform(current)
            prefs[Keys.SCOUT_COUNT] = updated.scoutCount.coerceIn(1, 3)
            prefs[Keys.EXPLORATION_MODE] = updated.explorationMode.name
            prefs[Keys.SWEEP_PATTERN] = updated.sweepPattern.name
            prefs[Keys.COLLECT_CAVES] = updated.collectCaves
            prefs[Keys.COLLECT_VILLAGES] = updated.collectVillages
            prefs[Keys.MIN_DELAY_MS] = updated.minDelayMs
            prefs[Keys.MAX_DELAY_MS] = updated.maxDelayMs.coerceAtLeast(updated.minDelayMs + 100)
            prefs[Keys.JITTER_RADIUS_PX] = updated.jitterRadiusPx
            prefs[Keys.AUTO_BREAK_ENABLED] = updated.autoBreakEnabled
            prefs[Keys.RUN_DURATION_MIN] = updated.runDurationMinutes
            prefs[Keys.BREAK_DURATION_MIN] = updated.breakDurationMinutes
            prefs[Keys.CAPTCHA_SOUND] = updated.captchaAlertSound
            prefs[Keys.CAPTCHA_VIBRATION] = updated.captchaAlertVibration
            prefs[Keys.CAPTCHA_SENSITIVITY] = updated.captchaSensitivity
            prefs[Keys.SELECTED_PRESET_ID] = updated.selectedPresetId
        }
    }

    suspend fun updateCalibrationPoint(key: CalibrationTargetKey, point: NormalizedPoint) {
        context.dataStore.edit { prefs ->
            prefs[Keys.pointX(key)] = point.xRatio.coerceIn(0.02f, 0.98f)
            prefs[Keys.pointY(key)] = point.yRatio.coerceIn(0.02f, 0.98f)
        }
    }

    suspend fun applyPreset(presetId: String) {
        val preset = CalibrationPresets.byId(presetId)
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_PRESET_ID] = preset.id
            CalibrationTargetKey.entries.forEach { key ->
                val point = preset.pointFor(key)
                prefs[Keys.pointX(key)] = point.xRatio
                prefs[Keys.pointY(key)] = point.yRatio
            }
        }
    }
}
