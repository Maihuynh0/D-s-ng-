package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Radar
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.CalibrationProfile
import com.example.data.model.ScoutActionStep
import com.example.data.model.ScoutSlotState
import com.example.data.model.ScoutStatus
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CommanderGold
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalOutline
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun CalibrationScreen(
    calibration: CalibrationProfile,
    config: AutomationConfig,
    runtimeState: AutomationRuntimeState,
    onScoutCountChange: (Int) -> Unit,
    onSaveScoutCampPosition: (Float, Float) -> Unit,
    onTogglePinOverlay: () -> Unit,
    onTestLiveScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val camp = calibration.scoutCamp
    val activeScouts = runtimeState.scouts.filter { it.slotNumber <= config.scoutCount }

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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = null,
                                    tint = CommanderGold
                                )
                                Text(
                                    text = "Đặt Vị Trí Trại Trinh Sát",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = RadarEmerald.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${(camp.xRatio * 100).toInt()}%, ${(camp.yRatio * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RadarEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Không cần chụp mẫu nút! Chỉ cần đặt đúng 1 vị trí Trại Trinh Sát trong thành phố, hệ thống sẽ tự quét trực tiếp màn hình game cho toàn bộ quy trình.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        ScoutCampInteractiveCanvas(
                            xRatio = camp.xRatio,
                            yRatio = camp.yRatio,
                            onPositionPicked = onSaveScoutCampPosition
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onTogglePinOverlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_pin_overlay_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (runtimeState.pinScoutCampOverlayActive) AlertCrimson else CommanderGold,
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
                                    text = if (runtimeState.pinScoutCampOverlayActive) {
                                        "Đóng Chấm Đặt TS"
                                    } else {
                                        "Mở Chấm TS Trên Game"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = onTestLiveScan,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("calibration_test_scan_button"),
                                border = BorderStroke(1.dp, RadarEmerald.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = "Quét thử màn hình game",
                                    tint = RadarEmerald
                                )
                            }
                        }

                        if (runtimeState.screenSnapshot.lastAnalyzedAt > 0L) {
                            Surface(
                                color = TacticalSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TacticalOutline)
                            ) {
                                Text(
                                    text = "Quét game gần nhất: ${runtimeState.screenSnapshot.matchedSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RadarEmerald,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Explore,
                                    contentDescription = null,
                                    tint = RadarEmerald
                                )
                                Text(
                                    text = "Số Trinh Sát & Hành Động Tương Ứng",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Text(
                            text = "Chọn số trinh sát bạn đang sở hữu. Mỗi trinh sát sẽ tự động thực hiện tuần tự 5 bước rõ ràng và lặp lại liên tục.",
                            style = MaterialTheme.typography.bodySmall,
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
                                        .testTag("calibration_scout_count_$count"),
                                    label = {
                                        Text(
                                            text = "$count Trinh sát",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

                        activeScouts.forEach { slot ->
                            ScoutActionFlowCard(
                                slot = slot,
                                stepIntervalMs = config.stepIntervalMs,
                                postTapSettleMs = config.postTapSettleMs
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ScoutCampInteractiveCanvas(
    xRatio: Float,
    yRatio: Float,
    onPositionPicked: (Float, Float) -> Unit
) {
    val density = LocalDensity.current
    val pinRadiusPx = with(density) { 18.dp.toPx() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBackground)
            .border(1.dp, TacticalOutline, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val xr = (offset.x / size.width.toFloat()).coerceIn(0.04f, 0.96f)
                    val yr = (offset.y / size.height.toFloat()).coerceIn(0.06f, 0.94f)
                    onPositionPicked(xr, yr)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val xr = (change.position.x / size.width.toFloat()).coerceIn(0.04f, 0.96f)
                    val yr = (change.position.y / size.height.toFloat()).coerceIn(0.06f, 0.94f)
                    onPositionPicked(xr, yr)
                }
            }
            .testTag("scout_camp_canvas")
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 6
            val rows = 4
            for (c in 1 until cols) {
                val x = size.width * (c / cols.toFloat())
                drawLine(
                    color = TacticalOutline.copy(alpha = 0.45f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
            }
            for (r in 1 until rows) {
                val y = size.height * (r / rows.toFloat())
                drawLine(
                    color = TacticalOutline.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }
        }

        Text(
            text = "Chạm hoặc kéo chấm TS vào vị trí Trại Trinh Sát",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (xRatio * widthPx - pinRadiusPx).roundToInt(),
                        y = (yRatio * heightPx - pinRadiusPx).roundToInt()
                    )
                }
                .size(36.dp)
                .clip(CircleShape)
                .background(CommanderGold.copy(alpha = 0.25f))
                .border(2.dp, CommanderGold, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "TS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = CommanderGold
            )
        }
    }
}

@Composable
private fun ScoutActionFlowCard(
    slot: ScoutSlotState,
    stepIntervalMs: Int,
    postTapSettleMs: Int
) {
    val steps = listOf(
        ScoutActionStep.OPEN_SCOUT to "Chạm Trại Trinh Sát đã đặt",
        ScoutActionStep.TAP_SPYGLASS to "Quét & bấm Kính lúp",
        ScoutActionStep.SELECT_FOG to "Quét trực tiếp & chọn sương",
        ScoutActionStep.TAP_EXPLORE to "Quét & bấm nút Thăm dò",
        ScoutActionStep.RETURN_CITY to "Bấm Về thành phố & lặp lại"
    )

    Surface(
        color = TacticalSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (slot.status == ScoutStatus.RUNNING_ACTION) RadarEmerald else TacticalOutline
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Hành động Trinh sát #${slot.slotNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    color = CommanderGold
                )
                Text(
                    text = "${slot.status.labelVi} • ${stepIntervalMs}ms / ${postTapSettleMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (slot.status == ScoutStatus.RUNNING_ACTION) RadarEmerald else TextSecondary
                )
            }

            steps.forEach { (step, desc) ->
                val active = slot.currentStep == step
                val done = slot.currentStep.index > step.index && slot.status == ScoutStatus.RUNNING_ACTION
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                active -> CommanderGold.copy(alpha = 0.18f)
                                done -> RadarEmerald.copy(alpha = 0.12f)
                                else -> ObsidianBackground.copy(alpha = 0.55f)
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (done) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = RadarEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (active) CommanderGold else TacticalOutline),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${step.index}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ObsidianBackground else TextSecondary
                            )
                        }
                    }
                    Text(
                        text = step.labelVi,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) CommanderGold else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• $desc",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
