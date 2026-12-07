package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.btpcremote.hid.KeyboardLayout
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.hid.KeyStroke
import com.btpcremote.ui.QuickKeysBar

/**
 * Direct-typing keyboard: every character typed into the field is immediately
 * forwarded to the PC as a keystroke - it's a live passthrough/mirror of
 * what's on the PC, not a compose-then-send box (that's Send Text / Laptop
 * Mode). Because of that mirroring, Undo/Redo here don't just rewind the
 * phone-side text - they send the matching Backspace/retype keystrokes so the
 * PC stays in sync with whatever the box now shows, same as normal typing
 * does. Clear (the x inside the field) is the one exception: it only resets what's shown in
 * this box, with no keystrokes sent - see the comment on its trailingIcon.
 *
 * Special keys (Esc/Tab/Enter/Backspace/arrows) used to live in the shared
 * [com.btpcremote.ui.QuickKeysBar], pinned to the very bottom of
 * the screen via [com.btpcremote.ui.AppScreen]'s bottomBar - which
 * left a big dead gap between it and the input controls above, since this
 * screen's own content doesn't fill the whole height. It's rendered inline
 * here instead, directly under the text field, so the whole screen reads as one
 * continuous block of controls rather than two separated by empty space.
 * Touchpad is the only tab that still gets it from the shared bottomBar, and
 * without the D-pad/Undo/Redo cluster - see [QuickKeysBar]'s own kdoc.
 */
@Composable
fun KeyboardScreen() {
    // The PC's keyboard layout from Settings: decides which keys type each character.
    val layout by PcKeyboard.layout.collectAsState()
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
        val from = rawFrom.typeableOnly(layout)
        val to = rawTo.typeableOnly(layout)
        val commonPrefixLength = from.commonPrefixWith(to).length
        repeat(from.length - commonPrefixLength) {
            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_BACKSPACE, shift = false))
        }
        for (c in to.substring(commonPrefixLength)) {
            layout.strokesFor(c)?.forEach { HidBridge.typeKeystroke(it) }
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
    val skippedChars = remember(fieldValue.text, layout) {
        fieldValue.text.filter { layout.strokesFor(it) == null }
    }

    // Scrollable, so on a short screen (landscape, large font) the key
    // clusters scroll instead of the last row being squeezed to a sliver -
    // the old fixed-height Column gave Cut/Copy/Paste only whatever height
    // was left over. One 16dp horizontal margin for everything: the text
    // field pads itself, QuickKeysBar gets it as contentPadding.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
                .padding(horizontal = 16.dp),
            minLines = 3,
            label = { Text("Live keyboard") },
            placeholder = { Text("Each key is sent to the PC as you type") },
            // Clear only resets this box - it must NOT send Backspaces to the
            // PC, unlike every other action here. Useful when the box has
            // become a long scroll of already-sent text.
            trailingIcon = if (fieldValue.text.isNotEmpty()) {
                {
                    IconButton(onClick = {
                        fieldValue = TextFieldValue("")
                        history = listOf("")
                        historyIndex = 0
                    }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Clear box (nothing is sent to the PC)")
                    }
                }
            } else null,
            // Autocorrect rewrites whole words after the fact, which turns
            // into bursts of Backspace + retype on the PC.
            keyboardOptions = KeyboardOptions(
                autoCorrect = false,
                capitalization = KeyboardCapitalization.None
            ),
            isError = skippedChars.isNotEmpty(),
            supportingText = if (skippedChars.isNotEmpty()) {
                { Text("Not sent (the PC's ${layout.displayName} layout can't type these): $skippedChars") }
            } else null
        )

        Text(
            "Quick keys",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
        )
        QuickKeysBar(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 16.dp,
            onUndo = { jumpTo(historyIndex - 1) },
            undoEnabled = historyIndex > 0,
            onRedo = { jumpTo(historyIndex + 1) },
            redoEnabled = historyIndex < history.lastIndex
        )
    }
}

/** The part of this text the PC actually receives: only characters with a HID keystroke. */
private fun String.typeableOnly(layout: KeyboardLayout): String = filter { layout.strokesFor(it) != null }
