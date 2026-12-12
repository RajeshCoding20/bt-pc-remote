package com.btpcremote.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.KeyboardLayout
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.hid.ShortcutEdit
import com.btpcremote.hid.StickyModifiers
import com.btpcremote.ui.QuickKeysBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
 *
 * Ctrl/Alt/Shift/Win row (see [StickyModifiers]): tap once for the next
 * key, twice to lock. While one is on, the next key - typed on the phone
 * keyboard, or a quick key / F-key - is sent as a shortcut (Ctrl+C,
 * Alt+F4, Shift+arrow...) and does not go into the box. All modifiers are
 * released when the tab closes or the app goes to the background, so the
 * PC is never left with Ctrl or Alt held down.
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
    var modifiers by remember { mutableStateOf(StickyModifiers()) }
    val scope = rememberCoroutineScope()
    val pc = remember { PcKeyState() }

    /**
     * Every key this tab sends goes through here, one job at a time, so a
     * quick tap can never land between another key's press and release.
     */
    fun enqueue(block: suspend () -> Unit) {
        pc.pending++
        scope.launch {
            try {
                pc.lock.withLock { block() }
            } finally {
                pc.pending--
            }
        }
    }

    /**
     * Presses [usageId] (or no key, for Start) with the row's modifiers plus
     * [extraModifiers] (the key's own Shift/AltGr, or a shortcut's Ctrl),
     * then lets go of everything except locked modifiers, which stay held
     * on the PC until unlocked (so Alt+Tab can walk windows). 20 ms between
     * press and release so Windows hotkeys (Win+R, Alt+Tab) register, the
     * same reason as HidBridge.pressKeyComboPaced.
     */
    fun sendShortcut(usageId: Byte?, extraModifiers: Byte = 0) {
        val down = (modifiers.activeMask.toInt() or extraModifiers.toInt()).toByte()
        modifiers = modifiers.afterKey()
        enqueue {
            HidBridge.sendKeyboardReport(down, usageId?.let { byteArrayOf(it) } ?: ByteArray(0))
            delay(20)
            // Read at release time: a modifier unlocked meanwhile is let go here.
            pc.held = modifiers.lockedMask
            HidBridge.sendKeyboardReport(pc.held, ByteArray(0))
        }
    }

    /** A quick key, arrow or F-key, with whatever modifiers are on. */
    fun sendKey(usageId: Byte) = sendShortcut(usageId)

    /** A fixed shortcut button (Ctrl+V, Cut, Undo...): its keys plus any modifiers that are on. */
    fun sendCombo(comboModifiers: Byte, usUsageId: Byte) =
        sendShortcut(PcKeyboard.shortcutKey(usUsageId), comboModifiers)

    fun tapModifier(m: StickyModifiers.Modifier) {
        modifiers = modifiers.tap(m)
        // Locking sends nothing yet: the modifier goes down together with the
        // next key. Unlocking lets go of it if a key had pressed it. (Pressing
        // and releasing Win or Alt with no key in between would open Start or
        // the app's menu bar on Windows.)
        val stillHeld = (pc.held.toInt() and modifiers.lockedMask.toInt()).toByte()
        if (stillHeld != pc.held) enqueue {
            pc.held = (pc.held.toInt() and modifiers.lockedMask.toInt()).toByte()
            HidBridge.sendKeyboardReport(pc.held, ByteArray(0))
        }
    }

    fun releaseModifiers() {
        if (!modifiers.anyActive && pc.held == 0.toByte()) return
        modifiers = modifiers.cleared()
        enqueue {
            pc.held = 0
            HidBridge.releaseAllKeys()
        }
    }

    // Never leave Ctrl/Alt held on the PC. Both releases are sent directly,
    // not queued: when the tab closes, queued jobs are cancelled with the
    // screen, so a queued release might never go out.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                modifiers = modifiers.cleared()
                pc.held = 0
                HidBridge.releaseAllKeys()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // A key may be half-sent (pressed, release not yet out) or a
            // locked modifier held: let go of everything.
            if (pc.pending > 0 || pc.held != 0.toByte()) HidBridge.releaseAllKeys()
        }
    }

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
        val strokes = List(from.length - commonPrefixLength) { KeyStroke(HidKeyCodes.KEY_BACKSPACE, shift = false) } +
            to.substring(commonPrefixLength).flatMap { layout.strokesFor(it).orEmpty() }
        if (strokes.isNotEmpty()) enqueue { strokes.forEach { HidBridge.typeKeystroke(it) } }
    }

    fun jumpTo(newIndex: Int) {
        // Typing the difference with Ctrl held would send shortcuts instead.
        releaseModifiers()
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
                // With a modifier on, one key typed or deleted on the phone
                // keyboard is a shortcut for the PC (Ctrl+C, Ctrl+Backspace)
                // and the box stays as it was.
                if (modifiers.anyActive) {
                    val edit = ShortcutEdit.of(
                        fieldValue.text, fieldValue.selection.start, fieldValue.selection.end,
                        new.text, new.selection.start, new.selection.end
                    )
                    when (edit) {
                        is ShortcutEdit.Typed -> {
                            val stroke = layout.strokesFor(edit.char)?.singleOrNull()
                            if (stroke != null) {
                                sendShortcut(stroke.usageId, stroke.modifiers)
                                return@OutlinedTextField
                            }
                        }
                        ShortcutEdit.Deleted -> {
                            sendShortcut(HidKeyCodes.KEY_BACKSPACE)
                            return@OutlinedTextField
                        }
                        ShortcutEdit.Other -> Unit
                    }
                    // Anything else (a paste, a whole word): type it normally.
                    releaseModifiers()
                }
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
                .padding(horizontal = 16.dp)
                // There's no visible label (see below), so name it for screen readers.
                .semantics { contentDescription = "Live keyboard" },
            minLines = 3,
            // No floating label: Material hides the placeholder behind it
            // until the box is tapped, and the hint is the point.
            placeholder = { Text("Live keyboard: type here and each key goes straight to the PC") },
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

        ModifierRow(modifiers, onTap = ::tapModifier)
        FunctionKeyRow(onKey = ::sendKey, onStart = { sendShortcut(null, HidKeyCodes.MOD_LEFT_GUI) })

        Text(
            "Quick keys",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
        )
        QuickKeysBar(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 16.dp,
            // Always available: with nothing typed here to step back
            // through, they send Ctrl+Z / Ctrl+Y so the PC app undoes instead.
            onUndo = {
                if (historyIndex > 0) jumpTo(historyIndex - 1)
                else sendCombo(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('z' - 'a'))
            },
            undoEnabled = true,
            onRedo = {
                if (historyIndex < history.lastIndex) jumpTo(historyIndex + 1)
                else sendCombo(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('y' - 'a'))
            },
            redoEnabled = true,
            sendKey = ::sendKey,
            sendCombo = ::sendCombo
        )
    }
}

/** What this tab has sent the PC: the send queue and the modifiers still held down there. */
private class PcKeyState {
    val lock = Mutex()
    var pending = 0
    var held: Byte = 0
}

/** The part of this text the PC actually receives: only characters with a HID keystroke. */
private fun String.typeableOnly(layout: KeyboardLayout): String = filter { layout.strokesFor(it) != null }

/**
 * Ctrl / Alt / Shift / Win. Off: outlined. Next key only: filled. Locked:
 * filled with a lock icon. The hint underneath says which.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModifierRow(modifiers: StickyModifiers, onTap: (StickyModifiers.Modifier) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        // FlowRow, not Row: at the largest font sizes four chips don't fit
        // side by side, and a Row would clip "Shift" to "Shi"; this wraps
        // them onto a second line instead.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 4
        ) {
            for (m in StickyModifiers.Modifier.entries) {
                val state = modifiers.stateOf(m)
                FilterChip(
                    selected = state != StickyModifiers.State.OFF,
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onTap(m) },
                    label = { Text(m.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, softWrap = false) },
                    leadingIcon = if (state == StickyModifiers.State.LOCKED) {
                        { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .semantics {
                            stateDescription = when (state) {
                                StickyModifiers.State.OFF -> "Off"
                                StickyModifiers.State.ONCE -> "On for the next key"
                                StickyModifiers.State.LOCKED -> "Locked on"
                            }
                        }
                )
            }
        }
        Text(
            text = when {
                StickyModifiers.Modifier.entries.any { modifiers.stateOf(it) == StickyModifiers.State.LOCKED } ->
                    "Locked keys stay held until you tap them again"
                modifiers.anyActive -> "Now press a key. Tap again to lock"
                else -> "Tap once for the next key, twice to lock"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** F1-F12 plus the Windows key on its own (opens Start), in one scrolling row. */
@Composable
private fun FunctionKeyRow(onKey: (Byte) -> Unit, onStart: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                // The Win key alone: down and up with nothing else, which Windows reads as "open Start".
                onStart()
            },
            label = { Text("Start (Win)", style = MaterialTheme.typography.bodyLarge) },
            modifier = Modifier.heightIn(min = 40.dp)
        )
        for (n in 1..12) {
            AssistChip(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onKey((HidKeyCodes.KEY_F1 + (n - 1)).toByte())
                },
                label = { Text("F$n", style = MaterialTheme.typography.bodyLarge) },
                modifier = Modifier.heightIn(min = 40.dp)
            )
        }
    }
}
