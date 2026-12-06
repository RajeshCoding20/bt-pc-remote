package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyCharMap
import com.btpcremote.hid.KeyStroke
import com.btpcremote.ui.QuickKeysBar

/**
 * Direct-typing keyboard: every character typed into the field is immediately
 * forwarded to the PC as a keystroke - it's a live passthrough/mirror of
 * what's on the PC, not a compose-then-send box (that's Send Text / Laptop
 * Mode). Because of that mirroring, Undo/Redo here don't just rewind the
 * phone-side text - they send the matching Backspace/retype keystrokes so the
 * PC stays in sync with whatever the box now shows, same as normal typing
 * does. Clear is the one deliberate exception: it only resets what's shown in
 * this box, with no keystrokes sent - see its own kdoc below for why.
 *
 * Special keys (Esc/Tab/Enter/Backspace/arrows) used to live in the shared
 * [com.btpcremote.ui.QuickKeysBar], pinned to the very bottom of
 * the screen via [com.btpcremote.ui.AppScreen]'s bottomBar - which
 * left a big dead gap between it and the input controls above, since this
 * screen's own content doesn't fill the whole height. It's rendered inline
 * here instead, directly under Clear, so the whole screen reads as one
 * continuous block of controls rather than two separated by empty space.
 * Touchpad is the only tab that still gets it from the shared bottomBar, and
 * without the D-pad/Undo/Redo cluster - see [QuickKeysBar]'s own kdoc.
 */
@Composable
fun KeyboardScreen() {
    var fieldValue by remember { mutableStateOf(TextFieldValue("")) }
    // Snapshots of the field's text after every real edit, so Undo/Redo have
    // somewhere to step to. history[historyIndex] is always what's currently
    // shown/sent - typing truncates anything past historyIndex (a normal
    // "redo branch is discarded once you type something new" undo stack).
    var history by remember { mutableStateOf(listOf("")) }
    var historyIndex by remember { mutableStateOf(0) }

    // Characters typed into the box that the PC never received (emoji,
    // accented letters...), shown under the field so the skip isn't silent.

    /**
     * Sends whatever Backspace/keystrokes are needed to turn [from] into [to] on the PC.
     *
     * Diffs only the *typeable* projection of each string - what the PC
     * actually received - not the raw box text. Unsupported characters are
     * never typed on the PC, so counting them (an emoji is even 2 UTF-16
     * chars) used to make a later delete send extra Backspaces that erased
     * real, previously-typed text on the PC.
     */
    fun syncPcTextTo(rawFrom: String, rawTo: String) {
        val from = rawFrom.typeableOnly()
        val to = rawTo.typeableOnly()
        val commonPrefixLength = from.commonPrefixWith(to).length
        repeat(from.length - commonPrefixLength) {
            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_BACKSPACE, shift = false))
        }
        for (c in to.substring(commonPrefixLength)) {
            KeyCharMap.keystrokeFor(c)?.let { HidBridge.typeKeystroke(it) }
        }
    }

    fun jumpTo(newIndex: Int) {
        val target = history[newIndex]
        syncPcTextTo(fieldValue.text, target)
        fieldValue = TextFieldValue(target, selection = TextRange(target.length))
        historyIndex = newIndex
    }

    // Everything in the box that never reached the PC (emoji, accents...).
    // Derived from the whole box rather than the last edit, so the warning
    // stays up for as long as box and PC actually differ - it used to vanish
    // on the very next keystroke while the emoji was still sitting there.
    val skippedChars = remember(fieldValue.text) {
        fieldValue.text.filter { KeyCharMap.keystrokeFor(it) == null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Type below - each key is sent to the PC as you type it.",
            style = MaterialTheme.typography.bodyLarge
        )

        OutlinedTextField(
            value = fieldValue,
            onValueChange = { new ->
                val textChanged = new.text != fieldValue.text
                if (textChanged) {
                    syncPcTextTo(fieldValue.text, new.text)
                }
                fieldValue = new
                // Cursor/selection-only changes don't create an undo step.
                if (textChanged) {
                    history = history.take(historyIndex + 1) + new.text
                    historyIndex = history.lastIndex
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp), // a bit taller than a single-line field, so more of what's typed stays visible
            minLines = 3,
            label = { Text("Live keyboard input") },
            // Autocorrect rewrites whole words after the fact, which turns
            // into bursts of Backspace + retype on the PC.
            keyboardOptions = KeyboardOptions(
                autoCorrect = false,
                capitalization = KeyboardCapitalization.None
            ),
            isError = skippedChars.isNotEmpty(),
            supportingText = if (skippedChars.isNotEmpty()) {
                { Text("Not sent (can't be typed as a key): $skippedChars") }
            } else null
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Undo/Redo used to live here as their own buttons - they now
            // live in the Undo/Redo row of the D-pad's neighboring cluster
            // below (still calling this same jumpTo(), just relocated), so
            // Clear no longer shares this row with them. Left un-weighted
            // (it used to be one of three equal-weight buttons) so it keeps
            // its natural compact size instead of stretching to fill the
            // row now that it's alone.
            OutlinedButton(
                onClick = {
                    // Clear only ever touches the phone-side box - it must NOT
                    // send Backspaces to "undo" what's already been typed on
                    // the PC, unlike every other action here. Useful when the
                    // box has become a long scroll of already-sent text and
                    // you just want a clean slate to keep typing into, while
                    // knowing the PC already has everything typed so far.
                    fieldValue = TextFieldValue("")
                    history = listOf("")
                    historyIndex = 0
                }
            ) {
                Icon(Icons.Filled.Clear, contentDescription = null)
                Text(" Clear")
            }
        }

        HorizontalDivider()

        Text(
            "Quick keys",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        QuickKeysBar(
            modifier = Modifier.fillMaxWidth(),
            onUndo = { jumpTo(historyIndex - 1) },
            undoEnabled = historyIndex > 0,
            onRedo = { jumpTo(historyIndex + 1) },
            redoEnabled = historyIndex < history.lastIndex
        )
    }
}

/** The part of this text the PC actually receives: only characters with a HID keystroke. */
private fun String.typeableOnly(): String = filter { KeyCharMap.keystrokeFor(it) != null }
