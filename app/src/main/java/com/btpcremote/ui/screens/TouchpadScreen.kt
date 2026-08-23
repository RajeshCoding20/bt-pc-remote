package com.btpcremote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.MouseButtons
import kotlin.math.roundToInt

/**
 * Cursor pad: drag to move, tap for left-click, long-press context for right-click.
 */
@Composable
fun TouchpadScreen(
    mouseSpeed: Float,
    scrollSpeed: Float,
    jigglerEnabled: Boolean,
    onJigglerEnabledChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(end = 16.dp)) {
                Text("Jiggler", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Nudges the mouse every few seconds to keep the PC from sleeping",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = jigglerEnabled, onCheckedChange = onJigglerEnabledChange)
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .pointerInput(mouseSpeed) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dx = (dragAmount.x * mouseSpeed).roundToInt().coerceIn(-127, 127)
                            val dy = (dragAmount.y * mouseSpeed).roundToInt().coerceIn(-127, 127)
                            HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                HidBridge.sendMouseReport(MouseButtons.LEFT, 0, 0, 0)
                                HidBridge.sendMouseReport(0, 0, 0, 0)
                            },
                            onLongPress = {
                                HidBridge.sendMouseReport(MouseButtons.RIGHT, 0, 0, 0)
                                HidBridge.sendMouseReport(0, 0, 0, 0)
                            }
                        )
                    },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Drag to move  •  Tap to click  •  Long-press to right-click")
            }

            ScrollStrip(scrollSpeed = scrollSpeed)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    HidBridge.sendMouseReport(MouseButtons.LEFT, 0, 0, 0)
                    HidBridge.sendMouseReport(0, 0, 0, 0)
                }
            ) { Text("Left Click") }

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    HidBridge.sendMouseReport(MouseButtons.RIGHT, 0, 0, 0)
                    HidBridge.sendMouseReport(0, 0, 0, 0)
                }
            ) { Text("Right Click") }
        }
    }
}

/**
 * Narrow strip along the right edge of the touchpad surface, dedicated to
 * scrolling - the same spot a real laptop trackpad reserves for a scroll
 * gutter. Drag up/down anywhere on it; the up/down chevrons are just a static
 * hint of what it does; they don't need to be tapped precisely.
 */
@Composable
private fun ScrollStrip(scrollSpeed: Float) {
    Column(
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .pointerInput(scrollSpeed) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    // Dragging up feels like "push the page content up" i.e.
                    // scroll down (content moves up, same as a real trackpad's
                    // natural-scrolling convention) - matches the two-finger
                    // scroll gesture most people already know.
                    val wheel = (-dragAmount * scrollSpeed / WHEEL_DRAG_DIVISOR).roundToInt().coerceIn(-127, 127)
                    if (wheel != 0) HidBridge.sendMouseReport(0, 0, 0, wheel.toByte())
                }
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll up", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll down", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// Scales how many raw drag pixels it takes to register as one wheel "click" -
// without this, a fast drag would instantly max out the wheel byte.
private const val WHEEL_DRAG_DIVISOR = 4f
