package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.CalibrationPresets
import com.example.data.model.CalibrationProfile
import com.example.data.model.CalibrationTargetKey
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CommanderGold
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalOutline
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun CalibrationScreen(
    calibration: CalibrationProfile,
    runtimeState: AutomationRuntimeState,
    onSelectPreset: (String) -> Unit,
    onSelectTargetKey: (CalibrationTargetKey) -> Unit,
    onUpdatePoint: (CalibrationTargetKey, Float, Float) -> Unit,
    onToggleCalibrationOverlay: (CalibrationTargetKey?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeKey by rememberUpdatedState(runtimeState.activeCalibrationKey)
    val textMeasurer = rememberTextMeasurer()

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
                            Icon(
                                imageVector = Icons.Filled.CenterFocusStrong,
                                contentDescription = null,
                                tint = CommanderGold
                            )
                            Text(
                                text = "Hiệu Chuẩn Tọa Độ Màn Hình Ngang",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = "Chọn cấu hình chuẩn theo tỷ lệ máy hoặc kéo trực tiếp các điểm mốc trên bản đồ mô phỏng / trên game thật.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CalibrationPresets.ALL) { preset ->
                                val selected = calibration.id == preset.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPreset(preset.id) },
                                    modifier = Modifier.height(48.dp),
                                    label = {
                                        Text("${preset.nameVi} (${preset.resolutionLabel})")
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

                        InteractiveCalibrationCanvas(
                            calibration = calibration,
                            activeKey = activeKey,
                            textMeasurer = textMeasurer,
                            onPointChanged = { xRatio, yRatio ->
                                onUpdatePoint(activeKey, xRatio, yRatio)
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onToggleCalibrationOverlay(activeKey) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_calibration_overlay_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (runtimeState.calibrationOverlayActive) AlertCrimson else RadarEmerald,
                                    contentColor = ObsidianBackground
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (runtimeState.calibrationOverlayActive) {
                                        "Đóng Điểm Ngắm Nổi"
                                    } else {
                                        "Mở Điểm Ngắm Trên Game"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = { onSelectPreset(calibration.id) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("reset_preset_button"),
                                border = BorderStroke(1.dp, TacticalOutline),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = "Khôi phục mặc định",
                                    tint = CommanderGold
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Các Mốc Điều Khiển (Chạm để chọn chỉnh)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items(CalibrationTargetKey.entries) { key ->
                val point = calibration.pointFor(key)
                val selected = key == activeKey
                Surface(
                    color = if (selected) CommanderGold.copy(alpha = 0.14f) else TacticalSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (selected) CommanderGold else TacticalOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectTargetKey(key) }
                        .testTag("cal_key_${key.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (selected) CommanderGold else TacticalSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ObsidianBackground else CommanderGold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = key.titleVi,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = key.hintVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = String.format("%.0f%%, %.0f%%", point.xRatio * 100f, point.yRatio * 100f),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) RadarEmerald else TextMuted
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun InteractiveCalibrationCanvas(
    calibration: CalibrationProfile,
    activeKey: CalibrationTargetKey,
    textMeasurer: TextMeasurer,
    onPointChanged: (Float, Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBackground)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val xRatio = (offset.x / size.width.toFloat()).coerceIn(0.02f, 0.98f)
                    val yRatio = (offset.y / size.height.toFloat()).coerceIn(0.02f, 0.98f)
                    onPointChanged(xRatio, yRatio)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val xRatio = (change.position.x / size.width.toFloat()).coerceIn(0.02f, 0.98f)
                    val yRatio = (change.position.y / size.height.toFloat()).coerceIn(0.02f, 0.98f)
                    onPointChanged(xRatio, yRatio)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Tactical grid lines
            val cols = 8
            val rows = 5
            for (c in 1 until cols) {
                val x = w * c / cols
                drawLine(
                    color = TacticalOutline.copy(alpha = 0.55f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx()
                )
            }
            for (r in 1 until rows) {
                val y = h * r / rows
                drawLine(
                    color = TacticalOutline.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Outer tactical frame
            drawRect(
                color = TacticalOutline,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Draw all calibration points
            CalibrationTargetKey.entries.forEach { key ->
                val pt = calibration.pointFor(key)
                val cx = pt.xRatio * w
                val cy = pt.yRatio * h
                val isSelected = key == activeKey
                val pinColor = if (isSelected) RadarEmerald else CommanderGold.copy(alpha = 0.72f)

                if (isSelected) {
                    drawLine(
                        color = RadarEmerald.copy(alpha = 0.4f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = RadarEmerald.copy(alpha = 0.4f),
                        start = Offset(0f, cy),
                        end = Offset(w, cy),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawCircle(
                        color = RadarEmerald.copy(alpha = 0.2f),
                        radius = 20.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                drawCircle(
                    color = pinColor,
                    radius = if (isSelected) 12.dp.toPx() else 9.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = ObsidianBackground,
                    radius = if (isSelected) 4.dp.toPx() else 3.dp.toPx(),
                    center = Offset(cx, cy)
                )

                val measured = textMeasurer.measure(
                    text = key.shortCode,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        (cx - measured.size.width / 2f).coerceIn(2f, w - measured.size.width - 2f),
                        (cy - 24.dp.toPx()).coerceAtLeast(2f)
                    )
                )
            }
        }
    }
}
