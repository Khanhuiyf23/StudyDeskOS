package com.studydesk.os.ui.mouse

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun VirtualMouseOverlay(
    onDisable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootView = LocalView.current
    var screenSize by remember { mutableStateOf(IntSize(1920, 1080)) }
    var cursorX by remember { mutableFloatStateOf(420f) }
    var cursorY by remember { mutableFloatStateOf(240f) }

    var padOffsetX by remember { mutableFloatStateOf(16f) }
    var padOffsetY by remember { mutableFloatStateOf(16f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                screenSize = size
                cursorX = cursorX.coerceIn(0f, size.width.toFloat().coerceAtLeast(1f))
                cursorY = cursorY.coerceIn(0f, size.height.toFloat().coerceAtLeast(1f))
            }
    ) {
        // Non-intercepting macOS Arrow Cursor Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path().apply {
                moveTo(cursorX, cursorY)
                lineTo(cursorX, cursorY + 26f)
                lineTo(cursorX + 6.5f, cursorY + 20f)
                lineTo(cursorX + 12f, cursorY + 30f)
                lineTo(cursorX + 16f, cursorY + 28f)
                lineTo(cursorX + 10.5f, cursorY + 18.5f)
                lineTo(cursorX + 19f, cursorY + 18.5f)
                close()
            }
            drawPath(path = path, color = Color(0xFF0F172A))
            drawPath(path = path, color = Color.White, style = Stroke(width = 2.2f))
        }

        // Compact Draggable Semi-Transparent Trackpad
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset { IntOffset(-padOffsetX.roundToInt(), -padOffsetY.roundToInt()) }
                .width(164.dp)
                .height(114.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xCC0F172A))
                .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            // Drag Handle Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            padOffsetX = (padOffsetX - dragAmount.x).coerceIn(4f, (screenSize.width - 200).coerceAtLeast(100).toFloat())
                            padOffsetY = (padOffsetY - dragAmount.y).coerceIn(4f, (screenSize.height - 150).coerceAtLeast(80).toFloat())
                        }
                    }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("🖱 Trackpad PC", color = Color(0xFF93C5FD), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Tắt",
                    color = Color(0xFFF87171),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onDisable() }
                )
            }

            // Touchpad surface + Scroll strip
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Main cursor move + tap to left click surface
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF1E293B))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    dispatchVirtualClick(rootView, cursorX, cursorY)
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                cursorX = (cursorX + dragAmount.x * 1.45f).coerceIn(0f, screenSize.width.toFloat())
                                cursorY = (cursorY + dragAmount.y * 1.45f).coerceIn(0f, screenSize.height.toFloat())
                                dispatchVirtualHover(rootView, cursorX, cursorY)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Di chuột • Chạm Click", color = Color(0xFF64748B), fontSize = 9.sp)
                }

                // Vertical scroll strip
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF334155))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                dispatchVirtualScroll(rootView, cursorX, cursorY, -dragAmount.y / 14f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⇅", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                }
            }

            // Left / Right mouse buttons
            Row(
                modifier = Modifier.fillMaxWidth().height(22.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF2563EB).copy(alpha = 0.75f))
                        .clickable { dispatchVirtualClick(rootView, cursorX, cursorY) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Click Trái", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF334155))
                        .clickable { dispatchVirtualLongPress(rootView, cursorX, cursorY) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Menu Phải", color = Color(0xFFE2E8F0), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun dispatchVirtualHover(rootView: View, x: Float, y: Float) {
    val now = SystemClock.uptimeMillis()
    val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_MOVE, x, y, 0)
    ev.source = InputDevice.SOURCE_MOUSE
    rootView.dispatchGenericMotionEvent(ev)
    ev.recycle()
}

private fun dispatchVirtualClick(rootView: View, x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
    val up = MotionEvent.obtain(downTime, downTime + 45, MotionEvent.ACTION_UP, x, y, 0)
    rootView.dispatchTouchEvent(down)
    rootView.dispatchTouchEvent(up)
    down.recycle()
    up.recycle()
}

private fun dispatchVirtualLongPress(rootView: View, x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
    rootView.dispatchTouchEvent(down)
    down.recycle()
    rootView.postDelayed({
        val up = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0)
        rootView.dispatchTouchEvent(up)
        up.recycle()
    }, 550)
}

private fun dispatchVirtualScroll(rootView: View, x: Float, y: Float, vScroll: Float) {
    val now = SystemClock.uptimeMillis()
    val props = arrayOf(MotionEvent.PointerProperties().apply {
        id = 0
        toolType = MotionEvent.TOOL_TYPE_MOUSE
    })
    val coords = arrayOf(MotionEvent.PointerCoords().apply {
        this.x = x
        this.y = y
        setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll)
    })
    val ev = MotionEvent.obtain(
        now, now, MotionEvent.ACTION_SCROLL, 1, props, coords,
        0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0
    )
    rootView.dispatchGenericMotionEvent(ev)
    ev.recycle()
}
