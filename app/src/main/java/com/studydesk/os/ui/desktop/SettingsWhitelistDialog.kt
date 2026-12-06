package com.studydesk.os.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studydesk.os.data.DesktopSettings
import com.studydesk.os.data.PcViewportPreset
import com.studydesk.os.ui.theme.MacOsColors
import kotlin.math.roundToInt

@Composable
fun SettingsWhitelistDialog(
    settings: DesktopSettings,
    hasAllFilesPermission: Boolean,
    onDismiss: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onToggleFocusShield: () -> Unit,
    onSelectViewport: (PcViewportPreset) -> Unit,
    onZoomChange: (Int) -> Unit,
    onAddDomain: (String) -> Unit,
    onRemoveDomain: (String) -> Unit,
    onResetWhitelist: () -> Unit,
    onRequestStoragePermission: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var newDomain by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, cs.outline.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
            color = cs.surface,
            shadowElevation = 16.dp
        ) {
            Column {
                // macOS Window Title Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .background(cs.surfaceVariant)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(MacOsColors.TrafficRed)
                            .clickable { onDismiss() }
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Cài đặt hệ thống StudyDesk OS & Whitelist học tập",
                        color = cs.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left column: Display, PC Viewport & Storage
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("HIỂN THỊ & BẢN RỘNG PC", color = cs.primary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Giao diện tối (Dark Mode)", color = cs.onSurface, fontSize = 12.sp)
                            Switch(checked = settings.isDarkTheme, onCheckedChange = { onToggleDarkTheme() })
                        }

                        Text("Chiều rộng khung nhìn PC mặc định:", color = cs.onSurfaceVariant, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PcViewportPreset.entries.forEach { preset ->
                                val selected = settings.viewportPreset == preset
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) cs.primary else cs.surfaceVariant)
                                        .clickable { onSelectViewport(preset) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = preset.label,
                                        color = if (selected) cs.onPrimary else cs.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Tỷ lệ Zoom Chromium PC:", color = cs.onSurfaceVariant, fontSize = 11.sp)
                            Text("${settings.browserZoomPercent}%", color = cs.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = settings.browserZoomPercent.toFloat(),
                            onValueChange = { onZoomChange(it.roundToInt()) },
                            valueRange = 50f..150f,
                            steps = 9
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quyền bộ nhớ máy", color = cs.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (hasAllFilesPermission) "Đã cấp quyền truy cập Documents/Download" else "Chưa cấp quyền All Files",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 10.sp
                                )
                            }
                            if (!hasAllFilesPermission) {
                                OutlinedButton(onClick = onRequestStoragePermission) {
                                    Text("Cấp quyền", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    Box(Modifier.width(1.dp).height(280.dp).background(cs.outline.copy(alpha = 0.4f)))

                    // Right column: Study Whitelist Management
                    Column(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("WHITELIST WEB HỌC TẬP", color = cs.primary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (settings.focusShieldEnabled) "Đang chặn" else "Đang mở", color = cs.onSurfaceVariant, fontSize = 10.5.sp)
                                Switch(checked = settings.focusShieldEnabled, onCheckedChange = { onToggleFocusShield() })
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = newDomain,
                                onValueChange = { newDomain = it },
                                placeholder = { Text("VD: hocmai.vn, coursera.org", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (newDomain.isNotBlank()) {
                                    onAddDomain(newDomain)
                                    newDomain = ""
                                }
                            }) {
                                Text("Thêm", fontSize = 11.5.sp)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(cs.surfaceVariant.copy(alpha = 0.45f))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(settings.whitelistDomains, key = { it }) { domain ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(cs.surface)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(domain, color = cs.onSurface, fontSize = 11.sp)
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Xóa",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { onRemoveDomain(domain) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(onClick = onResetWhitelist) {
                                Text("Khôi phục mặc định", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
