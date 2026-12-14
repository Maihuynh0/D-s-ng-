package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AutomationRuntimeState
import com.example.data.model.ButtonTemplateInfo
import com.example.data.model.ButtonTemplateKey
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
fun CalibrationScreen(
    templates: Map<ButtonTemplateKey, ButtonTemplateInfo>,
    runtimeState: AutomationRuntimeState,
    onSelectTemplateKey: (ButtonTemplateKey) -> Unit,
    onToggleCaptureOverlay: (ButtonTemplateKey?) -> Unit,
    onDeleteTemplate: (ButtonTemplateKey) -> Unit,
    onTestLiveScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val requiredCaptured = ButtonTemplateKey.entries.count {
        it.isRequiredForFogLoop && (templates[it]?.isCaptured == true)
    }
    val requiredTotal = ButtonTemplateKey.entries.count { it.isRequiredForFogLoop }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = null,
                                    tint = CommanderGold
                                )
                                Text(
                                    text = "Chụp Ảnh Nút Trong Game",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Surface(
                                color = if (requiredCaptured == requiredTotal) RadarEmerald.copy(alpha = 0.16f)
                                else TacticalAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$requiredCaptured/$requiredTotal Nút chính",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (requiredCaptured == requiredTotal) RadarEmerald else TacticalAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Thay vì bấm theo tọa độ mù, hãy mở Khung Chụp Nút trực tiếp trên Rise of Kingdoms, kéo khung ôm sát từng nút rồi bấm Chụp & Lưu. Hệ thống sẽ chỉ bấm khi nhìn thấy đúng ảnh nút đó.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onToggleCaptureOverlay(runtimeState.activeTemplateKey) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_capture_overlay_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (runtimeState.captureOverlayActive) AlertCrimson else RadarEmerald,
                                    contentColor = ObsidianBackground
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddAPhoto,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (runtimeState.captureOverlayActive) {
                                        "Đóng Khung Chụp"
                                    } else {
                                        "Mở Khung Chụp Trên Game"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = onTestLiveScan,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("test_templates_scan_button"),
                                border = BorderStroke(1.dp, CommanderGold.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Radar,
                                    contentDescription = "Quét khớp nút",
                                    tint = CommanderGold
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
                                    text = "Kết quả quét gần nhất: ${runtimeState.screenSnapshot.matchedSummary}",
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

            items(ButtonTemplateKey.entries, key = { it.name }) { key ->
                val info = templates[key] ?: ButtonTemplateInfo(key)
                val match = runtimeState.lastMatchResults[key]
                val selected = runtimeState.activeTemplateKey == key

                ButtonTemplateCard(
                    info = info,
                    matchConfidence = match?.confidence,
                    matchFound = match?.found == true,
                    selected = selected,
                    onSelect = { onSelectTemplateKey(key) },
                    onCaptureThis = { onToggleCaptureOverlay(key) },
                    onDelete = { onDeleteTemplate(key) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ButtonTemplateCard(
    info: ButtonTemplateInfo,
    matchConfidence: Float?,
    matchFound: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onCaptureThis: () -> Unit,
    onDelete: () -> Unit
) {
    val key = info.key
    val thumbnail = remember(info.imagePath, info.capturedAt) {
        info.imagePath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }

    Surface(
        color = if (selected) CommanderGold.copy(alpha = 0.12f) else TacticalSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (selected) CommanderGold else TacticalOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("template_card_${key.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBackground)
                    .border(
                        1.dp,
                        if (info.isCaptured) RadarEmerald.copy(alpha = 0.6f) else TacticalOutline,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail,
                        contentDescription = key.titleVi,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = key.shortCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextMuted
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = key.titleVi,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (key.isRequiredForFogLoop) {
                        Text(
                            text = "Bắt buộc",
                            style = MaterialTheme.typography.labelSmall,
                            color = CommanderGold
                        )
                    }
                }
                Text(
                    text = key.hintVi,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (info.isCaptured) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = RadarEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Đã chụp",
                            style = MaterialTheme.typography.labelSmall,
                            color = RadarEmerald
                        )
                    } else {
                        Text(
                            text = "Chưa có ảnh mẫu",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalAmber
                        )
                    }
                    if (matchConfidence != null && info.isCaptured) {
                        Text(
                            text = "• Khớp ${(matchConfidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matchFound) RadarEmerald else TextMuted
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(
                    onClick = onCaptureThis,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("capture_${key.name.lowercase()}"),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CommanderGold.copy(alpha = 0.18f),
                        contentColor = CommanderGold
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (info.isCaptured) "Chụp lại" else "Chụp",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (info.isCaptured) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Xóa mẫu",
                            tint = AlertCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
