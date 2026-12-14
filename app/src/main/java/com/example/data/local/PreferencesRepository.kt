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
        val STEP_INTERVAL_MS = intPreferencesKey("step_interval_ms")
        val POST_TAP_SETTLE_MS = intPreferencesKey("post_tap_settle_ms")
        val CYCLE_COOLDOWN_MS = intPreferencesKey("cycle_cooldown_ms")
        val MATCH_THRESHOLD = floatPreferencesKey("match_threshold")
        val STRICT_TEMPLATE_ONLY = booleanPreferencesKey("strict_template_only")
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

    private fun readConfigFromPrefs(prefs: Preferences): AutomationConfig {
        val mode = prefs[Keys.EXPLORATION_MODE]?.let {
            runCatching { ExplorationMode.valueOf(it) }.getOrNull()
        } ?: ExplorationMode.COMBINED
        val pattern = prefs[Keys.SWEEP_PATTERN]?.let {
            runCatching { SweepPattern.valueOf(it) }.getOrNull()
        } ?: SweepPattern.SPIRAL_OUTWARD

        return AutomationConfig(
            scoutCount = (prefs[Keys.SCOUT_COUNT] ?: 2).coerceIn(1, 3),
            explorationMode = mode,
            sweepPattern = pattern,
            collectCaves = prefs[Keys.COLLECT_CAVES] ?: true,
            collectVillages = prefs[Keys.COLLECT_VILLAGES] ?: true,
            stepIntervalMs = (prefs[Keys.STEP_INTERVAL_MS] ?: 1400).coerceIn(800, 4000),
            postTapSettleMs = (prefs[Keys.POST_TAP_SETTLE_MS] ?: 1200).coerceIn(600, 3500),
            cycleCooldownMs = (prefs[Keys.CYCLE_COOLDOWN_MS] ?: 2500).coerceIn(1200, 6000),
            matchThreshold = (prefs[Keys.MATCH_THRESHOLD] ?: 0.74f).coerceIn(0.60f, 0.92f),
            strictTemplateOnly = prefs[Keys.STRICT_TEMPLATE_ONLY] ?: true,
            jitterRadiusPx = (prefs[Keys.JITTER_RADIUS_PX] ?: 10).coerceIn(0, 24),
            autoBreakEnabled = prefs[Keys.AUTO_BREAK_ENABLED] ?: true,
            runDurationMinutes = (prefs[Keys.RUN_DURATION_MIN] ?: 45).coerceIn(10, 180),
            breakDurationMinutes = (prefs[Keys.BREAK_DURATION_MIN] ?: 8).coerceIn(2, 60),
            captchaAlertSound = prefs[Keys.CAPTCHA_SOUND] ?: true,
            captchaAlertVibration = prefs[Keys.CAPTCHA_VIBRATION] ?: true,
            captchaSensitivity = (prefs[Keys.CAPTCHA_SENSITIVITY] ?: 0.72f).coerceIn(0.45f, 0.95f),
            selectedPresetId = prefs[Keys.SELECTED_PRESET_ID] ?: CalibrationPresets.PRESET_16_9.id
        )
    }

    val configFlow: Flow<AutomationConfig> = context.dataStore.data.map(::readConfigFromPrefs)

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
            val current = readConfigFromPrefs(prefs)
            val updated = transform(current)
            prefs[Keys.SCOUT_COUNT] = updated.scoutCount.coerceIn(1, 3)
            prefs[Keys.EXPLORATION_MODE] = updated.explorationMode.name
            prefs[Keys.SWEEP_PATTERN] = updated.sweepPattern.name
            prefs[Keys.COLLECT_CAVES] = updated.collectCaves
            prefs[Keys.COLLECT_VILLAGES] = updated.collectVillages
            prefs[Keys.STEP_INTERVAL_MS] = updated.stepIntervalMs.coerceIn(800, 4000)
            prefs[Keys.POST_TAP_SETTLE_MS] = updated.postTapSettleMs.coerceIn(600, 3500)
            prefs[Keys.CYCLE_COOLDOWN_MS] = updated.cycleCooldownMs.coerceIn(1200, 6000)
            prefs[Keys.MATCH_THRESHOLD] = updated.matchThreshold.coerceIn(0.60f, 0.92f)
            prefs[Keys.STRICT_TEMPLATE_ONLY] = updated.strictTemplateOnly
            prefs[Keys.JITTER_RADIUS_PX] = updated.jitterRadiusPx.coerceIn(0, 24)
            prefs[Keys.AUTO_BREAK_ENABLED] = updated.autoBreakEnabled
            prefs[Keys.RUN_DURATION_MIN] = updated.runDurationMinutes.coerceIn(10, 180)
            prefs[Keys.BREAK_DURATION_MIN] = updated.breakDurationMinutes.coerceIn(2, 60)
            prefs[Keys.CAPTCHA_SOUND] = updated.captchaAlertSound
            prefs[Keys.CAPTCHA_VIBRATION] = updated.captchaAlertVibration
            prefs[Keys.CAPTCHA_SENSITIVITY] = updated.captchaSensitivity.coerceIn(0.45f, 0.95f)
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
