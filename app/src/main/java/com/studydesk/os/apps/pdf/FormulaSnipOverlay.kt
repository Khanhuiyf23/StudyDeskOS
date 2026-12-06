package com.studydesk.os.apps.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

@Composable
fun FormulaSnipOverlay(
    onConfirmCrop: (Rect) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    val selectionRect: Rect? = remember(dragStart, dragEnd) {
        val s = dragStart
        val e = dragEnd
        if (s != null && e != null) {
            Rect(
                left = min(s.x, e.x),
                top = min(s.y, e.y),
                right = max(s.x, e.x),
                bottom = max(s.y, e.y)
            )
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStart = offset
                        dragEnd = offset
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragEnd = change.position
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maskColor = Color(0x88000000)
            val rect = selectionRect
            if (rect == null || rect.width < 8f || rect.height < 8f) {
                drawRect(color = maskColor)
            } else {
                // Top mask
                drawRect(maskColor, Offset.Zero, Size(size.width, rect.top))
                // Bottom mask
                drawRect(maskColor, Offset(0f, rect.bottom), Size(size.width, size.height - rect.bottom))
                // Left mask
                drawRect(maskColor, Offset(0f, rect.top), Size(rect.left, rect.height))
                // Right mask
                drawRect(maskColor, Offset(rect.right, rect.top), Size(size.width - rect.right, rect.height))
                // Highlight border
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    style = Stroke(width = 3f)
                )
            }
        }

        // Top instruction banner
        Text(
            text = "✂ Kéo chọn vùng công thức / hình vẽ để gửi sang Gemini PC",
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .background(Color(0xCC0F172A), RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp)
        )

        // Action buttons at bottom
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .background(Color(0xDD111827), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCancel,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text("Hủy", fontSize = 12.sp)
            }
            Button(
                onClick = {
                    val r = selectionRect
                    if (r != null && r.width > 16f && r.height > 16f) {
                        onConfirmCrop(r)
                    }
                },
                enabled = selectionRect != null && selectionRect.width > 16f && selectionRect.height > 16f,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
            ) {
                Text("✨ Gửi sang Gemini PC", fontSize = 12.sp)
            }
        }
    }
}
