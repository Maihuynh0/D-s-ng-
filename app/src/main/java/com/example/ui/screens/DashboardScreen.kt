package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AutomationConfig
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.CalibrationProfile
import com.example.data.model.EnginePhase
import com.example.data.model.ScoutActionStep
import com.example.data.model.ScoutSlotState
import com.example.data.model.ScoutStatus
import com.example.ui.TotalsSummary
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CommanderGold
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadarEmerald
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalOutline
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    runtimeState: AutomationRuntimeState,
    config: AutomationConfig,
    calibration: CalibrationProfile,
    totals: TotalsSummary,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onRequestNotifications: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleAutomation: () -> Unit,
    onLaunchRoK: () -> Unit,
    onScoutCountChange: (Int) -> Unit,
    onTogglePinScoutCamp: () -> Unit,
    onOpenScoutSetupTab: () -> Unit,
    onTestScreenScan: () -> Unit,
    onTestCaptchaAlert: () -> Unit,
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
                TacticalHeroCard(
                    runtimeState = runtimeState,
                    config = config,
                    onToggleOverlay = onToggleOverlay,
                    onToggleAutomation = onToggleAutomation,
                    onLaunchRoK = onLaunchRoK
                )
            }

            item {
                ScoutCampQuickSetupCard(
                    calibration = calibration,
                    config = config,
                    pinActive = runtimeState.pinScoutCampOverlayActive,
                    onScoutCountChange = onScoutCountChange,
                    onTogglePinScoutCamp = onTogglePinScoutCamp,
                    onOpenScoutSetupTab = onOpenScoutSetupTab
                )
            }

            item {
                MultiScoutStatusCard(
                    scoutCount = config.scoutCount,
                    scouts = runtimeState.scouts
                )
            }

            item {
                TotalsGridRow(
                    runtimeState = runtimeState,
                    totals = totals
                )
            }

            item {
                PermissionChecklistCard(
                    runtimeState = runtimeState,
                    onRequestAccessibility = onRequestAccessibility,
                    onRequestOverlay = onRequestOverlay,
                    onRequestScreenCapture = onRequestScreenCapture,
                    onRequestNotifications = onRequestNotifications
                )
            }

            item {
                ScreenVisionCard(
                    runtimeState = runtimeState,
                    onTestScreenScan = onTestScreenScan,
                    onTestCaptchaAlert = onTestCaptchaAlert
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ScoutCampQuickSetupCard(
    calibration: CalibrationProfile,
    config: AutomationConfig,
    pinActive: Boolean,
    onScoutCountChange: (Int) -> Unit,
    onTogglePinScoutCamp: () -> Unit,
    onOpenScoutSetupTab: () -> Unit
) {
    val camp = calibration.scoutCamp
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TacticalSurface),
        border = BorderStroke(1.dp, CommanderGold.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = null,
                    tint = CommanderGold,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vị trí Trại Trinh Sát: (${(camp.xRatio * 100).toInt()}%, ${(camp.yRatio * 100).toInt()}%)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tự quét màn hình game • Không cần chụp mẫu nút",
                        style = MaterialTheme.typography.bodySmall,
                        color = RadarEmerald
                    )
                }
                FilledTonalButton(
                    onClick = onTogglePinScoutCamp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("dashboard_pin_scout_camp_button"),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (pinActive) AlertCrimson.copy(alpha = 0.2f) else CommanderGold.copy(alpha = 0.2f),
                        contentColor = if (pinActive) AlertCrimson else CommanderGold
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (pinActive) "Đóng chấm" else "Đặt TS",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1, 2, 3).forEach { count ->
                    val selected = config.scoutCount == count
                    FilterChip(
                        selected = selected,
                        onClick = { onScoutCountChange(count) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_scout_count_$count"),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nhịp bấm: ${config.stepIntervalMs}ms • Chờ bảng: ${config.postTapSettleMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                OutlinedButton(
                    onClick = onOpenScoutSetupTab,
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("open_scout_tab_button"),
                    border = BorderStroke(1.dp, TacticalOutline),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Xem sơ đồ 5 bước",
                        style = MaterialTheme.typography.labelSmall,
                        color = CommanderGold
                    )
                }
            }
        }
    }
}

@Composable
private fun TacticalHeroCard(
    runtimeState: AutomationRuntimeState,
    config: AutomationConfig,
    onToggleOverlay: () -> Unit,
    onToggleAutomation: () -> Unit,
    onLaunchRoK: () -> Unit
) {
    val phaseColor = when (runtimeState.phase) {
        EnginePhase.CAPTCHA_PAUSED, EnginePhase.ERROR -> AlertCrimson
        EnginePhase.IDLE -> CommanderGold
        else -> RadarEmerald
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = TacticalSurface),
        border = BorderStroke(1.dp, TacticalOutline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_tactical_banner),
                    contentDescription = "Bản đồ chiến thuật RoK Scout",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ObsidianBackground.copy(alpha = 0.28f),
                                    ObsidianBackground.copy(alpha = 0.94f)
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = ObsidianBackground.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(phaseColor)
                            )
                            Text(
                                text = runtimeState.phase.labelVi,
                                style = MaterialTheme.typography.labelLarge,
                                color = phaseColor
                            )
                        }
                    }

                    Surface(
                        color = ObsidianBackground.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TacticalOutline)
                    ) {
                        Text(
                            text = "${config.scoutCount} TRINH SÁT",
                            style = MaterialTheme.typography.labelSmall,
                            color = CommanderGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Trung Tâm Điều Phối Dò Sương",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = runtimeState.lastActionDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleOverlay,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("toggle_overlay_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (runtimeState.overlayVisible) TacticalAmber else CommanderGold,
                            contentColor = ObsidianBackground
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (runtimeState.overlayVisible) "Tắt Bong Bóng" else "Bật Bong Bóng",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = onToggleAutomation,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("toggle_automation_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (runtimeState.phase.isActive) AlertCrimson else RadarEmerald,
                            contentColor = ObsidianBackground
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (runtimeState.phase.isActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (runtimeState.phase.isActive) "Tạm Dừng" else "Chạy Ngay",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                OutlinedButton(
                    onClick = onLaunchRoK,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("launch_rok_button"),
                    border = BorderStroke(1.dp, TacticalOutline),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Launch,
                        contentDescription = null,
                        tint = CommanderGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (runtimeState.permissions.rokInstalledPackage != null) {
                            "Mở Game Rise of Kingdoms"
                        } else {
                            "Mở Rise of Kingdoms (Chưa phát hiện trên máy)"
                        },
                        color = CommanderGold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiScoutStatusCard(
    scoutCount: Int,
    scouts: List<ScoutSlotState>
) {
    val activeScouts = scouts.filter { it.slotNumber <= scoutCount }
    val steps = listOf(
        ScoutActionStep.OPEN_SCOUT,
        ScoutActionStep.TAP_SPYGLASS,
        ScoutActionStep.SELECT_FOG,
        ScoutActionStep.TAP_EXPLORE,
        ScoutActionStep.RETURN_CITY
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = TacticalSurface),
        border = BorderStroke(1.dp, TacticalOutline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                        text = "Hành Động Theo Trinh Sát ($scoutCount)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "5 bước / lượt",
                    style = MaterialTheme.typography.labelSmall,
                    color = CommanderGold
                )
            }

            activeScouts.forEach { slot ->
                val accent = when (slot.status) {
                    ScoutStatus.RUNNING_ACTION -> CommanderGold
                    ScoutStatus.EXPLORING -> RadarEmerald
                    ScoutStatus.COLLECTING -> TacticalAmber
                    ScoutStatus.IDLE -> TextSecondary
                    ScoutStatus.DISABLED -> TextMuted
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(TacticalSurfaceElevated)
                        .border(
                            1.dp,
                            if (slot.status == ScoutStatus.RUNNING_ACTION) CommanderGold.copy(alpha = 0.7f) else TacticalOutline,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trinh sát #${slot.slotNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${slot.status.labelVi} • ${slot.currentSector}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (slot.remainingSeconds > 0) "${slot.remainingSeconds}s" else "--",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                            Text(
                                text = "${slot.totalDispatches} lượt",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        steps.forEach { step ->
                            val isCurrent = slot.currentStep == step
                            val isPassed = slot.currentStep.index > step.index && slot.status == ScoutStatus.RUNNING_ACTION
                            val bg = when {
                                isCurrent -> CommanderGold
                                isPassed -> RadarEmerald.copy(alpha = 0.22f)
                                else -> ObsidianBackground
                            }
                            val fg = when {
                                isCurrent -> ObsidianBackground
                                isPassed -> RadarEmerald
                                else -> TextMuted
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .padding(vertical = 5.dp, horizontal = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${step.index}.${step.labelVi.substringBefore(" ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalsGridRow(
    runtimeState: AutomationRuntimeState,
    totals: TotalsSummary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatTile(
            label = "Dò sương",
            value = "${runtimeState.sessionFogsExplored}",
            sub = "Tổng: ${totals.totalFogs}",
            accent = RadarEmerald,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "Hang động",
            value = "${runtimeState.sessionCavesCollected}",
            sub = "Tổng: ${totals.totalCaves}",
            accent = CommanderGold,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "Làng bộ lạc",
            value = "${runtimeState.sessionVillagesVisited}",
            sub = "Tổng: ${totals.totalVillages}",
            accent = TacticalAmber,
            modifier = Modifier.weight(1f)
        )
        StatTile(
            label = "Captcha",
            value = "${runtimeState.sessionCaptchaCount}",
            sub = "Chặn: ${totals.totalCaptchas}",
            accent = AlertCrimson,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = TacticalSurface),
        border = BorderStroke(1.dp, TacticalOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PermissionChecklistCard(
    runtimeState: AutomationRuntimeState,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val perms = runtimeState.permissions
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
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = CommanderGold
                )
                Text(
                    text = "Quyền Hệ Thống Bắt Buộc",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            PermissionRowItem(
                icon = Icons.Filled.AccessibilityNew,
                title = "Trợ năng (AccessibilityService)",
                subtitle = "Chạm theo 5 bước tự động trên màn hình game",
                granted = perms.accessibilityEnabled,
                buttonTag = "grant_accessibility_button",
                onAction = onRequestAccessibility
            )

            PermissionRowItem(
                icon = Icons.Filled.Layers,
                title = "Hiển thị trên ứng dụng khác",
                subtitle = "Bong bóng nổi & Chấm tròn đặt vị trí Trại Trinh Sát",
                granted = perms.overlayEnabled,
                buttonTag = "grant_overlay_button",
                onAction = onRequestOverlay
            )

            PermissionRowItem(
                icon = Icons.Filled.ScreenshotMonitor,
                title = "Quay chụp màn hình (MediaProjection)",
                subtitle = "Tự quét Kính lúp, Sương mù, Nút Thăm dò & Về thành phố",
                granted = perms.mediaProjectionGranted,
                buttonTag = "grant_capture_button",
                onAction = onRequestScreenCapture
            )

            AnimatedVisibility(visible = !perms.notificationGranted) {
                PermissionRowItem(
                    icon = Icons.Filled.NotificationsActive,
                    title = "Thông báo & Báo động Captcha",
                    subtitle = "Cần thiết trên Android 13+ để chạy nền",
                    granted = perms.notificationGranted,
                    buttonTag = "grant_notification_button",
                    onAction = onRequestNotifications
                )
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonTag: String,
    onAction: () -> Unit
) {
    Surface(
        color = TacticalSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (granted) RadarEmerald.copy(alpha = 0.4f) else TacticalOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) RadarEmerald else CommanderGold,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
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
            if (granted) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Đã cấp quyền",
                        tint = RadarEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sẵn sàng",
                        style = MaterialTheme.typography.labelSmall,
                        color = RadarEmerald
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(buttonTag),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CommanderGold.copy(alpha = 0.18f),
                        contentColor = CommanderGold
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Cấp quyền",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenVisionCard(
    runtimeState: AutomationRuntimeState,
    onTestScreenScan: () -> Unit,
    onTestCaptchaAlert: () -> Unit
) {
    val snap = runtimeState.screenSnapshot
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
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        tint = RadarEmerald
                    )
                    Text(
                        text = "Quét Dữ Liệu Trực Tiếp Game",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = snap.analysisSource,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mật độ sương vùng bản đồ chính",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "${snap.fogRatioPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = RadarEmerald
                    )
                }
                LinearProgressIndicator(
                    progress = { (snap.fogRatioPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = RadarEmerald,
                    trackColor = TacticalSurfaceElevated
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VisionBadge("Kính lúp", snap.spyglassDetected, Modifier.weight(1f))
                VisionBadge("Thăm dò", snap.exploreBtnDetected, Modifier.weight(1f))
                VisionBadge("Về TP", snap.returnCityDetected, Modifier.weight(1f))
                VisionBadge("Hang/Làng", snap.caveOrVillageDetected, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = snap.matchedSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = CommanderGold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Captcha: ${(snap.captchaRiskScore * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snap.captchaRiskScore > 0.6f) AlertCrimson else TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTestScreenScan,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_screen_scan_button"),
                    border = BorderStroke(1.dp, RadarEmerald.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = RadarEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Quét game",
                        style = MaterialTheme.typography.labelLarge,
                        color = RadarEmerald
                    )
                }

                OutlinedButton(
                    onClick = onTestCaptchaAlert,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_captcha_alert_button"),
                    border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = AlertCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Thử còi Captcha",
                        style = MaterialTheme.typography.labelLarge,
                        color = AlertCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun VisionBadge(
    label: String,
    detected: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (detected) RadarEmerald.copy(alpha = 0.16f) else TacticalSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (detected) RadarEmerald.copy(alpha = 0.5f) else TacticalOutline
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (detected) RadarEmerald else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        )
    }
}
