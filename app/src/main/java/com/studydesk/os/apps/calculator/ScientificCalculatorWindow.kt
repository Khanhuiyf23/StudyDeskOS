package com.studydesk.os.apps.calculator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studydesk.os.ui.theme.MacOsColors
import kotlin.math.roundToInt

@Composable
fun ScientificCalculatorWindow(
    onClose: () -> Unit,
    onCopiedResult: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var offsetX by remember { mutableFloatStateOf(40f) }
    var offsetY by remember { mutableFloatStateOf(36f) }
    var expression by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("0") }
    var lastAns by remember { mutableDoubleStateOf(0.0) }
    var useDegrees by remember { mutableStateOf(true) }

    Surface(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .width(336.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, cs.outline.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
        shadowElevation = 14.dp,
        color = cs.surface
    ) {
        Column {
            // Draggable macOS Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(cs.surfaceVariant)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y
                        }
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(MacOsColors.TrafficRed)
                        .clickable { onClose() }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Máy tính khoa học PC",
                    color = cs.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (useDegrees) "DEG" else "RAD",
                    color = cs.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(cs.primary.copy(alpha = 0.16f))
                        .clickable { useDegrees = !useDegrees }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            // Display Screen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.background)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = expression.ifEmpty { "0" },
                    color = cs.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy kết quả",
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Calc Result", resultText))
                                onCopiedResult("Đã sao chép: $resultText")
                            }
                    )
                    Text(
                        text = resultText,
                        color = cs.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact 6-column Scientific Keypad
            val rows = listOf(
                listOf("sin", "cos", "tan", "(", ")", "AC"),
                listOf("ln", "log", "√", "^", "!", "⌫"),
                listOf("π", "7", "8", "9", "÷", "Ans"),
                listOf("e", "4", "5", "6", "×", "abs"),
                listOf("asin", "1", "2", "3", "−", "+"),
                listOf("acos", "0", ".", "atan", "=", "=")
            )

            Column(
                modifier = Modifier.padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEachIndexed { rIdx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val effectiveRow = if (rIdx == rows.lastIndex) row.dropLast(1) else row
                        effectiveRow.forEach { key ->
                            val isEquals = key == "="
                            val isClear = key == "AC" || key == "⌫"
                            val isOp = key in listOf("+", "−", "×", "÷", "^")
                            val bg = when {
                                isEquals -> cs.primary
                                isClear -> Color(0xFFEF4444).copy(alpha = 0.22f)
                                isOp -> cs.primary.copy(alpha = 0.18f)
                                else -> cs.surfaceVariant.copy(alpha = 0.7f)
                            }
                            val fg = when {
                                isEquals -> Color.White
                                isClear -> Color(0xFFF87171)
                                isOp -> cs.primary
                                else -> cs.onSurface
                            }
                            Box(
                                modifier = Modifier
                                    .weight(if (isEquals) 2f else 1f)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .clickable {
                                        when (key) {
                                            "AC" -> {
                                                expression = ""
                                                resultText = "0"
                                            }
                                            "⌫" -> {
                                                if (expression.isNotEmpty()) {
                                                    expression = expression.dropLast(1)
                                                }
                                            }
                                            "=" -> {
                                                val res = MathExpressionEvaluator.evaluate(expression, useDegrees, lastAns)
                                                res.onSuccess { v ->
                                                    lastAns = v
                                                    resultText = MathExpressionEvaluator.formatResult(v)
                                                }.onFailure {
                                                    resultText = "Lỗi"
                                                }
                                            }
                                            in listOf("sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "√", "abs") -> {
                                                expression += "$key("
                                            }
                                            else -> expression += key
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    color = fg,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
