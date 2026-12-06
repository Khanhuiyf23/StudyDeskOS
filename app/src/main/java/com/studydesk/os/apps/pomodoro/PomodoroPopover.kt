package com.studydesk.os.apps.pomodoro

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studydesk.os.data.PomodoroState
import java.util.Locale

fun formatPomodoroClock(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}

@Composable
fun PomodoroPopover(
    state: PomodoroState,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onSelectPreset: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val accentColor = if (state.isBreak) Color(0xFF10B981) else cs.primary

    Surface(
        modifier = modifier
            .width(268.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, cs.outline.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
        color = cs.surface,
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isBreak) "☕ Giờ nghỉ giải lao" else "🎯 Phiên học tập trung",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Đóng",
                    color = cs.onSurfaceVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { onDismiss() }
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = formatPomodoroClock(state.remainingSeconds),
                color = cs.onSurface,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            Spacer(Modifier.height(8.dp))

            // Presets
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetChip("25 / 5", state.focusMinutes == 25) { onSelectPreset(25, 5) }
                PresetChip("50 / 10", state.focusMinutes == 50) { onSelectPreset(50, 10) }
                PresetChip("45 / 15", state.focusMinutes == 45) { onSelectPreset(45, 15) }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onToggleRun,
                    modifier = Modifier.weight(1.3f).height(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text(if (state.isRunning) "Tạm dừng" else "Bắt đầu", fontSize = 11.5.sp)
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(0.9f).height(32.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text("Đặt lại", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier.weight(0.8f).height(32.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Text("Đổi", fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Daily study stats strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(cs.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Hôm nay", color = cs.onSurfaceVariant, fontSize = 10.sp)
                    Text(
                        text = "${state.todayFocusMinutes} phút",
                        color = cs.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Số phiên xong", color = cs.onSurfaceVariant, fontSize = 10.sp)
                    Text(
                        text = "${state.completedSessionsToday} phiên",
                        color = cs.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) cs.primary.copy(alpha = 0.2f) else cs.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = if (selected) cs.primary else cs.onSurfaceVariant,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
