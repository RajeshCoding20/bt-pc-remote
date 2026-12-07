package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.btpcremote.R
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.ui.MiniTouchpadStrip
import com.btpcremote.ui.QuickKeysBar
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
 * then the typing-speed toggle beside "Show mini touchpad" on the same row,
 * then Send/Stop last. This tab renders that shortcuts row and mouse toggle
 * itself now, rather than through [com.btpcremote.ui.AppScreen]'s
 * shared bottomBar (Keyboard still gets the toggle from there) - the
 * ordering above only makes sense scoped to this screen's own layout. There
 * used to be a separate "Done" button here too, but it only cleared focus
 * and hid the keyboard - exactly what Send already does, and what tapping
 * outside the text field does anyway - so it was a redundant tap target, not
 * a distinct feature, and has been removed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendTextScreen(
    text: String,
    onTextChange: (String) -> Unit,
    customSpeedEnabled: Boolean,
    onCustomSpeedEnabledChange: (Boolean) -> Unit,
    charsPerSecond: Float,
    onCharsPerSecondChange: (Float) -> Unit,
    isSending: Boolean,
    isPaused: Boolean,
    lastResult: TextConversionResult?,
    lastSentCharCount: Int?,
    isConnected: Boolean,
    sendFailure: String?,
    mouseSpeed: Float,
    mouseOverlayEnabled: Boolean,
    onMouseOverlayEnabledChange: (Boolean) -> Unit,
    autoClearAfterSend: Boolean,
    autoClearSendInterval: Int,
    sendsSinceClear: Int,
    onSend: (String, Int?) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // While the on-screen keyboard is up there is only room for the text box
    // and one action row - everything else (quick keys, speed, mouse strip,
    // status lines) used to squeeze the weighted text box down to ~0dp.
    // Those controls come back as soon as the keyboard closes.
    val imeVisible = WindowInsets.isImeVisible

    val gap = if (imeVisible) 8.dp else 12.dp
    val density = LocalDensity.current
    // Measured height of the controls under the text box (quick keys, speed,
    // mouse strip, status lines). The text box gets whatever is left - but
    // never less than MIN_FIELD_HEIGHT; when that doesn't fit (landscape,
    // split screen, every option open) the body scrolls instead of squeezing
    // the box. A weighted box couldn't do this: weight() hands it an exact
    // height, which heightIn(min) can't raise, so in landscape it shrank to
    // ~30dp and pushed Send off the bottom of the screen.
    var controlsHeight by remember { mutableStateOf(0.dp) }

    // Landscape phone with the keyboard up leaves ~133dp between the status
    // bar and the keyboard - too little for box + Send row stacked, so Send
    // moves beside the box (and AppScreen hides the top bar, see there).
    val sideActions = imeVisible && LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP

    val textArea: @Composable (Modifier) -> Unit = { areaModifier ->
        BoxWithConstraints(modifier = areaModifier) {
            val reserved = if (imeVisible) 0.dp else controlsHeight + gap
            // Side-by-side (landscape + keyboard) has ~117dp in total, so the
            // 120dp floor can't hold there - the box simply takes all of it.
            val fieldHeight = if (sideActions) maxHeight else maxOf(MIN_FIELD_HEIGHT, maxHeight - reserved)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fieldHeight),
                    label = { Text(stringResource(R.string.send_text_hint)) }
                )

                // While the keyboard is up only the box + the action row
                // below are shown; these come back when it closes.
                if (!imeVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { controlsHeight = with(density) { it.height.toDp() } },
                        verticalArrangement = Arrangement.spacedBy(gap)
                    ) {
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
                            OutlinedButton(onClick = { onTextChange("") }) {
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
                                Switch(checked = customSpeedEnabled, onCheckedChange = onCustomSpeedEnabledChange)
                                Text(
                                    if (customSpeedEnabled) "Speed: ${charsPerSecond.roundToInt()}/s" else "Speed: default",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            // Whole row toggles (switch + words), not just the switch.
                            Row(
                                modifier = Modifier.toggleable(
                                    value = mouseOverlayEnabled,
                                    role = Role.Switch,
                                    onValueChange = onMouseOverlayEnabledChange
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Switch(checked = mouseOverlayEnabled, onCheckedChange = null)
                                Text("Show mini touchpad", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (customSpeedEnabled) {
                            Slider(
                                value = charsPerSecond,
                                onValueChange = onCharsPerSecondChange,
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
                                    "Skipped ${result.unsupportedChars.size} character(s) the PC's " +
                                        "${result.layoutName} layout can't type: " +
                                        result.unsupportedChars.distinct().joinToString(" ") { "'$it'" },
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        sendFailure?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (!isSending && !isConnected) {
                            Text(
                                "Connect to a PC to send.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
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
                        if (isSending && isPaused) {
                            Text(
                                "Paused",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }

    // The buttons that are always visible, keyboard or not: a row under the
    // box normally, a column beside it in [sideActions] mode.
    val actions: @Composable (vertical: Boolean, Modifier) -> Unit = { vertical, actionsModifier ->
        val items: @Composable (fill: Modifier) -> Unit = { fill ->
            if (imeVisible && !(vertical && isSending)) {
                IconButton(onClick = { onTextChange("") }, enabled = text.isNotEmpty()) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear box")
                }
            }
            if (isSending) {
                // Same button, label/action swaps with isPaused - pausing never
                // cancels the job (see AppViewModel.pauseSendText's kdoc), so
                // resuming continues from the exact next character, not from
                // scratch.
                OutlinedButton(
                    onClick = { if (isPaused) onResume() else onPause() },
                    modifier = fill
                ) { Text(if (isPaused) "Resume" else "Pause") }
                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = fill
                ) { Text("Stop") }
            } else {
                Button(
                    onClick = {
                        onSend(text, if (customSpeedEnabled) charsPerSecond.roundToInt() else null)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                    enabled = text.isNotEmpty() && isConnected,
                    modifier = fill
                ) {
                    Text(
                        if (imeVisible && !isConnected) "Not connected" else stringResource(R.string.send_text_button)
                    )
                }
            }
        }
        if (vertical) {
            Column(
                modifier = actionsModifier,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { items(Modifier.fillMaxWidth()) }
        } else {
            Row(
                modifier = actionsModifier,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { items(Modifier.weight(1f)) }
        }
    }

    val outerModifier = Modifier
        .fillMaxSize()
        // AppScreen consumes the Scaffold padding as insets, so this only
        // adds the part of the keyboard not already covered by it.
        .imePadding()
        .padding(horizontal = 16.dp, vertical = if (imeVisible) 8.dp else 16.dp)

    // One tree for both layouts: the text box always sits at the same spot
    // (Row > Column > textArea) and only the buttons move. Swapping a Column
    // for a Row instead re-created the TextField when the keyboard opened -
    // it lost focus, the keyboard closed again, and typing was impossible.
    Row(modifier = outerModifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            textArea(Modifier.weight(1f).fillMaxWidth())
            if (!sideActions) actions(false, Modifier.fillMaxWidth())
        }
        if (sideActions) actions(true, Modifier.width(SIDE_ACTIONS_WIDTH).fillMaxHeight())
    }
}

private val MIN_FIELD_HEIGHT = 120.dp

/** Below this window height (dp) the keyboard-up layout puts Send beside the box. */
const val COMPACT_HEIGHT_DP = 480

private val SIDE_ACTIONS_WIDTH = 168.dp
