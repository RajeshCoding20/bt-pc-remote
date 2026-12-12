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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.btpcremote.data.AppSettings
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.session.SendTiming
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.btpcremote.R
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.ui.MiniTouchpadStrip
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
 * Below the box, in order: Paste (from the phone's clipboard, only on that
 * tap) and Clear box; the speed chip, Options (the Send Text settings, in a
 * sheet) and "Show mini touchpad"; then a live preview of the send
 * (characters, rough time, characters the PC's layout can't type) and
 * status lines; Send/Stop last. There's no row of edit keys: the same icons
 * send keys to the PC on other tabs, which made it unclear whether they
 * edited this box or the PC.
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
    startsIn: Int?,
    lastResult: TextConversionResult?,
    lastSentCharCount: Int?,
    isConnected: Boolean,
    sendFailure: String?,
    mouseSpeed: Float,
    mouseOverlayEnabled: Boolean,
    onMouseOverlayEnabledChange: (Boolean) -> Unit,
    settings: AppSettings,
    optionActions: SendTextOptionActions,
    sendsSinceClear: Int,
    onSend: (String, Int?) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val layout by PcKeyboard.layout.collectAsState()
    var showOptions by remember { mutableStateOf(false) }
    val speed = if (customSpeedEnabled) charsPerSecond.roundToInt() else null
    // Live preview of what Send will do, worked out the same way the send does.
    val preview = remember(text, layout, speed, settings) {
        if (text.isEmpty()) null
        else layout.convert(text) to SendTiming.estimateMillis(text, layout, speed, settings)
    }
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
                        // Paste is the one way text gets from the phone's clipboard
                        // into the box: read only on this tap, never in the background.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    if (clip.isNotEmpty()) onTextChange(text + clip)
                                    else Toast.makeText(context, "The clipboard has no text", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null)
                                Text(" Paste")
                            }
                            // Local-only, like Keyboard tab's Clear - empties this box
                            // without sending anything (not even a Backspace) to the PC.
                            OutlinedButton(
                                onClick = { onTextChange("") },
                                enabled = text.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = null)
                                Text(" Clear box", textAlign = TextAlign.Center)
                            }
                        }
                        // Only shown while auto-clear is on - meaningless otherwise.
                        if (settings.autoClearAfterSend) {
                            val remaining = (settings.autoClearSendInterval - sendsSinceClear).coerceAtLeast(0)
                            Text(
                                "Auto-clear every ${settings.autoClearSendInterval} sends · $remaining to go",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            SpeedChip(
                                speed = speed,
                                onSpeedChange = { new ->
                                    onCustomSpeedEnabledChange(new != null)
                                    if (new != null) onCharsPerSecondChange(new.toFloat())
                                }
                            )
                            AssistChip(
                                onClick = { showOptions = true },
                                label = { Text("Options") },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            // Whole row toggles (switch + words), not just the switch.
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .toggleable(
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
                        if (mouseOverlayEnabled) {
                            MiniTouchpadStrip(mouseSpeed = mouseSpeed)
                        }

                        if (!isSending && preview != null) {
                            val (result, millis) = preview
                            Text(
                                if (result.typeableCount == 0) "Nothing here can be typed on the PC"
                                else "${result.typeableCount} character(s) · ${formatDuration(millis)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (result.unsupportedChars.isNotEmpty()) {
                                Text(
                                    "${result.unsupportedChars.size} character(s) can't be typed on the PC's " +
                                        "${result.layoutName} layout and will be skipped: " +
                                        result.unsupportedChars.distinct().take(MAX_SHOWN_UNTYPEABLE)
                                            .joinToString(" ") { "'$it'" },
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        if (isSending && !isPaused && startsIn != null) {
                            Text(
                                "Typing starts in $startsIn s. Click into the window on the PC where the text should go.",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyLarge,
                                // A fixed description, so TalkBack says it once
                                // instead of again on every tick of the count.
                                modifier = Modifier.semantics {
                                    contentDescription = "Typing starts in a few seconds. Click into the window on the PC where the text should go."
                                    liveRegion = LiveRegionMode.Polite
                                }
                            )
                        }
                        // After a send that auto-clear emptied the box, the preview
                        // above is gone, so the skipped characters are listed here.
                        lastResult?.takeIf { text.isEmpty() }?.let { result ->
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
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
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
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                        if (isSending && isPaused) {
                            Text(
                                "Paused",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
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
                        onSend(text, speed)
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

    if (showOptions) {
        SendTextOptionsSheet(settings = settings, actions = optionActions, onDismiss = { showOptions = false })
    }
}

/** "Speed: Fast" chip; tapping it lists the speeds. [speed] is characters per second, null = fastest (default). */
@Composable
private fun SpeedChip(speed: Int?, onSpeedChange: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { open = true },
            label = { Text(if (speed == null) "Speed: Fast" else "Speed: $speed/s") },
            leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Fast (default)") },
                onClick = { onSpeedChange(null); open = false },
                trailingIcon = { if (speed == null) Icon(Icons.Filled.Check, contentDescription = "Selected") }
            )
            for (cps in SPEED_CHOICES) {
                DropdownMenuItem(
                    text = { Text("$cps characters a second") },
                    onClick = { onSpeedChange(cps); open = false },
                    trailingIcon = { if (speed == cps) Icon(Icons.Filled.Check, contentDescription = "Selected") }
                )
            }
        }
    }
}

/** "about 4 s", "about 2 min 5 s". */
private fun formatDuration(millis: Long): String {
    val seconds = ((millis + 999) / 1000).coerceAtLeast(1)
    return when {
        seconds < 60 -> "about $seconds s"
        seconds % 60 == 0L -> "about ${seconds / 60} min"
        else -> "about ${seconds / 60} min ${seconds % 60} s"
    }
}

private val SPEED_CHOICES = listOf(30, 20, 10, 5, 2)
private const val MAX_SHOWN_UNTYPEABLE = 12

private val MIN_FIELD_HEIGHT = 120.dp

/** Below this window height (dp) the keyboard-up layout puts Send beside the box. */
const val COMPACT_HEIGHT_DP = 480

private val SIDE_ACTIONS_WIDTH = 168.dp
