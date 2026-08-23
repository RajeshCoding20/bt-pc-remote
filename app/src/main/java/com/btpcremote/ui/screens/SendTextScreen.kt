package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.btpcremote.R
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.ui.MiniTouchpadStrip
import com.btpcremote.ui.QuickKeysBar
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

/**
 * Send Text: the user pastes clipboard text here (Android restricts
 * background clipboard reads, so this manual step is the deliberate design,
 * not a fallback) and taps Send to type it on the PC over HID. Always
 * available - there used to be a Phone Mode/Laptop Mode toggle gating this
 * tab, but Send Text already makes its own intent explicit (you're here
 * specifically to type something on the PC), so the mode switch was a
 * redundant extra step and has been removed.
 *
 * Deliberately minimal, in this fixed order below the message box: the
 * compact icon-only edit shortcuts (Select All/Cut/Copy/Paste/Backspace/Undo/
 * Redo - swipeable if they don't all fit), the auto-clear progress caption
 * (only while that Setting is on) beside a local-only "Clear box" button,
 * then the typing-speed toggle beside "Keep mouse active" on the same row,
 * then Send/Stop last. This tab renders that shortcuts row and mouse toggle
 * itself now, rather than through [com.btpcremote.ui.AppScreen]'s
 * shared bottomBar (every other tab still gets those from there) - the
 * ordering above only makes sense scoped to this screen's own layout. There
 * used to be a separate "Done" button here too, but it only cleared focus
 * and hid the keyboard - exactly what Send already does, and what tapping
 * outside the text field does anyway - so it was a redundant tap target, not
 * a distinct feature, and has been removed.
 */
@Composable
fun SendTextScreen(
    isSending: Boolean,
    lastResult: TextConversionResult?,
    lastSentCharCount: Int?,
    mouseSpeed: Float,
    mouseOverlayEnabled: Boolean,
    onMouseOverlayEnabledChange: (Boolean) -> Unit,
    autoClearAfterSend: Boolean,
    autoClearSendInterval: Int,
    sendsSinceClear: Int,
    clearBoxSignal: Flow<Unit>,
    onSend: (String, Int?) -> Unit,
    onCancel: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var customSpeedEnabled by remember { mutableStateOf(false) }
    var charsPerSecond by remember { mutableStateOf(10f) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Auto-clear counting/comparison happens in AppViewModel, not here - a
    // remembered counter in this composable used to get reset (and the still
    // non-null lastSentCharCount re-counted as a phantom extra send) every
    // time NavHost destroyed and recreated this screen, e.g. when the user
    // left for Settings to change the interval and came back - confirmed via
    // logcat, see AppViewModel.sendsSinceClear's kdoc. This just reacts to
    // the one-shot "clear now" signal once the ViewModel decides it's time.
    LaunchedEffect(clearBoxSignal) {
        clearBoxSignal.collect { text = "" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .imePadding(), // keeps Send above the on-screen keyboard, no manual scrolling needed
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = { Text(stringResource(R.string.send_text_hint)) }
        )

        QuickKeysBar(compact = true)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Only shown while the Setting is on - meaningless otherwise, same
            // condition the interval stepper in Settings itself uses.
            if (autoClearAfterSend) {
                val remaining = (autoClearSendInterval - sendsSinceClear).coerceAtLeast(0)
                Text(
                    "Total limit: $autoClearSendInterval · Remaining: $remaining",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = { text = "" }) {
                // Local-only, like Keyboard tab's Clear - empties this box
                // without sending anything (not even a Backspace) to the PC.
                Icon(Icons.Filled.Clear, contentDescription = null)
                Text(" Clear box")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = customSpeedEnabled, onCheckedChange = { customSpeedEnabled = it })
                Text(
                    if (customSpeedEnabled) "Speed: ${charsPerSecond.roundToInt()}/s" else "Speed: default",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = mouseOverlayEnabled, onCheckedChange = onMouseOverlayEnabledChange)
                Text("Keep mouse active", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (customSpeedEnabled) {
            Slider(
                value = charsPerSecond,
                onValueChange = { charsPerSecond = it },
                valueRange = 1f..30f,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (mouseOverlayEnabled) {
            MiniTouchpadStrip(mouseSpeed = mouseSpeed)
        }

        lastResult?.let { result ->
            if (result.unsupportedChars.isNotEmpty()) {
                Text(
                    "Skipped ${result.unsupportedChars.size} unsupported character(s): " +
                        result.unsupportedChars.distinct().joinToString(" ") { "'$it'" },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        // Positive confirmation once a send finishes - without this the only
        // feedback was the button label reverting to "Send", easy to miss and
        // indistinguishable from "nothing happened yet".
        if (!isSending && lastSentCharCount != null) {
            Text(
                "Sent $lastSentCharCount character(s) ✓",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge
            )
        }

        if (isSending) {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Stop") }
        } else {
            Button(
                onClick = {
                    onSend(text, if (customSpeedEnabled) charsPerSecond.roundToInt() else null)
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                enabled = text.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.send_text_button)) }
        }
    }
}
