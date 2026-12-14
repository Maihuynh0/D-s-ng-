package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationConfig
import com.example.data.model.ExplorationMode
import com.example.data.model.SweepPattern
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CommanderGold
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalOutline
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TextSecondary

@Composable
fun ConfigScreen(
    config: AutomationConfig,
    onScoutCountChange: (Int) -> Unit,
    onModeChange: (ExplorationMode) -> Unit,
    onSweepPatternChange: (SweepPattern) -> Unit,
    onCollectCavesChange: (Boolean) -> Unit,
    onCollectVillagesChange: (Boolean) -> Unit,
    onStepTimingChange: (Int, Int, Int) -> Unit,
    onTemplateMatchSettingsChange: (Float, Boolean) -> Unit,
    onJitterChange: (Int) -> Unit,
    onAutoBreakChange: (Boolean, Int, Int) -> Unit,
    onCaptchaSettingsChange: (Boolean, Boolean, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ConfigSectionCard(
                    icon = Icons.Filled.Timer,
                    title = "Khoảng Cách Bấm Nút & Nhịp Độ Rõ Ràng"
                ) {
                    SliderSettingItem(
                        title = "Khoảng cách giữa các lần bấm nút",
                        valueLabel = "${config.stepIntervalMs} ms (${String.format("%.1f", config.stepIntervalMs / 1000f)}s)",
                        value = config.stepIntervalMs.toFloat(),
                        range = 800f..4000f,
                        accentColor = RadarEmerald,
                        onValueChange = {
                            onStepTimingChange(it.toInt(), config.postTapSettleMs, config.cycleCooldownMs)
                        }
                    )

                    SliderSettingItem(
                        title = "Chờ game mở bảng / chuyển cảnh sau khi bấm",
                        valueLabel = "${config.postTapSettleMs} ms (${String.format("%.1f", config.postTapSettleMs / 1000f)}s)",
                        value = config.postTapSettleMs.toFloat(),
                        range = 600f..3500f,
                        accentColor = CommanderGold,
                        onValueChange = {
                            onStepTimingChange(config.stepIntervalMs, it.toInt(), config.cycleCooldownMs)
                        }
                    )

                    SliderSettingItem(
                        title = "Khoảng nghỉ giữa mỗi lượt gửi trinh sát",
                        valueLabel = "${config.cycleCooldownMs} ms (${String.format("%.1f", config.cycleCooldownMs / 1000f)}s)",
                        value = config.cycleCooldownMs.toFloat(),
                        range = 1200f..6000f,
                        accentColor = CommanderGold,
                        onValueChange = {
                            onStepTimingChange(config.stepIntervalMs, config.postTapSettleMs, it.toInt())
                        }
                    )
                }
            }

            item {
                ConfigSectionCard(
                    icon = Icons.Filled.PhotoCamera,
                    title = "Nhận Diện Ảnh Nút & Chống Bấm Loạn"
                ) {
                    ToggleSettingRow(
                        title = "Bắt buộc thấy đúng ảnh nút mới bấm",
                        subtitle = "Nếu không thấy mẫu nút trên màn hình game thì hủy lượt, tuyệt đối không bấm mù",
                        checked = config.strictTemplateOnly,
                        tag = "toggle_strict_template",
                        onCheckedChange = { strict ->
                            onTemplateMatchSettingsChange(config.matchThreshold, strict)
                        }
                    )

                    SliderSettingItem(
                        title = "Ngưỡng khớp ảnh nút tối thiểu",
                        valueLabel = "${(config.matchThreshold * 100).toInt()}%",
                        value = config.matchThreshold,
                        range = 0.60f..0.92f,
                        accentColor = RadarEmerald,
                        onValueChange = { threshold ->
                            onTemplateMatchSettingsChange(threshold, config.strictTemplateOnly)
                        }
                    )
                }
            }

            item {
                ConfigSectionCard(
                    icon = Icons.Filled.Groups,
                    title = "Đội Hình Trinh Sát & Mục Tiêu"
                ) {
                    Text(
                        text = "Số trinh sát hoạt động đồng thời",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(1, 2, 3).forEach { count ->
                            val selected = config.scoutCount == count
                            FilterChip(
                                selected = selected,
                                onClick = { onScoutCountChange(count) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("scout_count_$count"),
                                label = {
                                    Text(
                                        text = "$count Trinh sát",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CommanderGold,
                                    selectedLabelColor = ObsidianBackground,
                                    containerColor = TacticalSurfaceElevated,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Chế độ tự động hóa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    ExplorationMode.entries.forEach { mode ->
                        val selected = config.explorationMode == mode
                        Surface(
                            color = if (selected) CommanderGold.copy(alpha = 0.12f) else TacticalSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) CommanderGold else TacticalOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onModeChange(mode) }
                                .testTag("mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onModeChange(mode) },
                                    colors = RadioButtonDefaults.colors(selectedColor = CommanderGold)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.labelVi,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.descriptionVi,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    ToggleSettingRow(
                        title = "Tự động mở Hang động (Caves)",
                        subtitle = "Ưu tiên tìm mẫu Hang động đã chụp trên bản đồ game",
                        checked = config.collectCaves,
                        tag = "toggle_collect_caves",
                        onCheckedChange = onCollectCavesChange
                    )

                    ToggleSettingRow(
                        title = "Tự động thăm Làng bộ lạc (Villages)",
                        subtitle = "Ưu tiên tìm mẫu Làng bộ lạc đã chụp trên bản đồ game",
                        checked = config.collectVillages,
                        tag = "toggle_collect_villages",
                        onCheckedChange = onCollectVillagesChange
                    )
                }
            }

            item {
                ConfigSectionCard(
                    icon = Icons.Filled.Speed,
                    title = "Chiến Thuật Quét Bản Đồ"
                ) {
                    SweepPattern.entries.forEach { pattern ->
                        val selected = config.sweepPattern == pattern
                        Surface(
                            color = if (selected) RadarEmerald.copy(alpha = 0.12f) else TacticalSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) RadarEmerald else TacticalOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSweepPatternChange(pattern) }
                                .testTag("pattern_${pattern.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSweepPatternChange(pattern) },
                                    colors = RadioButtonDefaults.colors(selectedColor = RadarEmerald)
                                )
                                Text(
                                    text = pattern.labelVi,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item {
                ConfigSectionCard(
                    icon = Icons.Filled.Security,
                    title = "Anti-Ban Humanizer & Nghỉ An Toàn"
                ) {
                    SliderSettingItem(
                        title = "Lệch điểm chạm vi mô trong phạm vi nút",
                        valueLabel = "±${config.jitterRadiusPx} px",
                        value = config.jitterRadiusPx.toFloat(),
                        range = 0f..24f,
                        onValueChange = { onJitterChange(it.toInt()) }
                    )

                    ToggleSettingRow(
                        title = "Tự động tạm nghỉ giữa phiên",
                        subtitle = "Chạy ${config.runDurationMinutes} phút • Nghỉ ${config.breakDurationMinutes} phút",
                        checked = config.autoBreakEnabled,
                        tag = "toggle_auto_break",
                        onCheckedChange = { enabled ->
                            onAutoBreakChange(enabled, config.runDurationMinutes, config.breakDurationMinutes)
                        }
                    )

                    if (config.autoBreakEnabled) {
                        SliderSettingItem(
                            title = "Thời gian chạy liên tục",
                            valueLabel = "${config.runDurationMinutes} phút",
                            value = config.runDurationMinutes.toFloat(),
                            range = 15f..120f,
                            onValueChange = {
                                onAutoBreakChange(true, it.toInt(), config.breakDurationMinutes)
                            }
                        )
                        SliderSettingItem(
                            title = "Thời gian nghỉ ngơi",
                            valueLabel = "${config.breakDurationMinutes} phút",
                            value = config.breakDurationMinutes.toFloat(),
                            range = 2f..30f,
                            onValueChange = {
                                onAutoBreakChange(true, config.runDurationMinutes, it.toInt())
                            }
                        )
                    }
                }
            }

            item {
                ConfigSectionCard(
                    icon = Icons.Filled.WarningAmber,
                    title = "Bảo Vệ & Cảnh Báo Captcha"
                ) {
                    ToggleSettingRow(
                        title = "Phát chuông báo động khi gặp Captcha",
                        subtitle = "Âm báo mức ưu tiên cao đánh thức người chơi",
                        checked = config.captchaAlertSound,
                        tag = "toggle_captcha_sound",
                        onCheckedChange = { sound ->
                            onCaptchaSettingsChange(sound, config.captchaAlertVibration, config.captchaSensitivity)
                        }
                    )

                    ToggleSettingRow(
                        title = "Rung cảnh báo khẩn cấp",
                        subtitle = "Rung theo nhịp SOS và tự động dừng mọi trinh sát",
                        checked = config.captchaAlertVibration,
                        tag = "toggle_captcha_vibration",
                        onCheckedChange = { vib ->
                            onCaptchaSettingsChange(config.captchaAlertSound, vib, config.captchaSensitivity)
                        }
                    )

                    SliderSettingItem(
                        title = "Độ nhạy phát hiện popup Captcha",
                        valueLabel = "${(config.captchaSensitivity * 100).toInt()}%",
                        value = config.captchaSensitivity,
                        range = 0.45f..0.92f,
                        accentColor = AlertCrimson,
                        onValueChange = { sens ->
                            onCaptchaSettingsChange(config.captchaAlertSound, config.captchaAlertVibration, sens)
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ConfigSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TacticalSurface),
        border = BorderStroke(1.dp, TacticalOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = CommanderGold)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = TacticalSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TacticalOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(tag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBackground,
                    checkedTrackColor = RadarEmerald
                )
            )
        }
    }
}

@Composable
private fun SliderSettingItem(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color = CommanderGold,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor
            )
        )
    }
}
