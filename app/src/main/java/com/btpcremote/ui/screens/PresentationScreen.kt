package com.btpcremote.ui.screens

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import kotlin.math.roundToInt

/**
 * Slide navigation plus an on-screen pointer surface driven off the mouse HID
 * report. Used to also show the shared [com.btpcremote.ui.QuickKeysBar]
 * row (Esc/Tab/Enter/arrows/Ctrl combos) below it - none of that is relevant
 * mid-presentation, so [com.btpcremote.ui.AppScreen] no longer
 * shows it here. In its place: Win+D and Alt+Tab (jumping to the desktop or
 * another window without leaving fullscreen slideshow-navigation-by-feel),
 * and Pause/Resume, which sends PowerPoint's own "B" blank-screen shortcut -
 * PowerPoint treats B as a toggle, so one button/one key does both.
 */
@Composable
fun PresentationScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_PAGE_UP, shift = false)) }
            ) { Text("◀ Previous") }

            Button(
                modifier = Modifier.weight(1f),
                onClick = { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_PAGE_DOWN, shift = false)) }
            ) { Text("Next ▶") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    HidBridge.pressKeyCombo(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('d' - 'a'))
                }
            ) { Text("Win+D") }

            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    HidBridge.pressKeyCombo(HidKeyCodes.MOD_LEFT_ALT, HidKeyCodes.KEY_TAB)
                }
            ) { Text("Alt+Tab") }

            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.letter('b' - 'a'), shift = false)) }
            ) { Text("Pause/Resume") }
        }

        Text("Pointer surface", style = MaterialTheme.typography.bodyLarge)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val dx = dragAmount.x.roundToInt().coerceIn(-127, 127)
                        val dy = dragAmount.y.roundToInt().coerceIn(-127, 127)
                        HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)
                    }
                },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Drag to move the on-screen pointer")
        }

        Row(modifier = Modifier.height(56.dp)) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_ESCAPE, shift = false))
                }
            ) { Text("End Slideshow (Esc)") }
        }
    }
}
