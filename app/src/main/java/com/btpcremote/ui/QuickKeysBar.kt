package com.btpcremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.KeyboardReturn
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.MouseButtons
import com.btpcremote.ui.touch.MotionAccumulator
import com.btpcremote.ui.touch.PointerSpeed

/**
 * Compact, one-tap row of special keys and common Ctrl combos. Wired once in
 * [AppScreen]'s bottomBar, but only shown on tabs that actually benefit from
 * typing-adjacent shortcuts while the on-screen keyboard is up - Touchpad and
 * Keyboard - so it no longer clutters screens (Shortcuts, Media, System,
 * Presentation, Settings) that either have their own dedicated controls or no
 * use for it at all. Sized a bit larger than a typical chip row since these
 * two are exactly the tabs where you're reaching for it mid-typing/mid-drag,
 * not glancing at it.
 *
 * [showDpad] hides the direction-keys/Enter cluster (see [DPad]) - only
 * Keyboard shows it now. Touchpad already has its own drag-based scroll
 * strip for moving around a screen, so a second, redundant D-pad there was
 * just clutter. [onUndo]/[undoEnabled]/[onRedo]/[redoEnabled] feed the
 * Undo/Redo row inside [NavKeyGrid], shown next to the D-pad only when
 * [showDpad] is true - Keyboard passes its own history-based undo/redo
 * (see [KeyboardScreen][com.btpcremote.ui.screens.KeyboardScreen]'s
 * `jumpTo`, which sends the matching Backspace/retype keystrokes to keep the
 * PC in sync, not a bare Ctrl+Z/Ctrl+Y) so this button behaves exactly like
 * the standalone Undo/Redo it replaces, not the generic chip-row version.
 * No other caller needs to pass these - they default to disabled no-ops.
 *
 * [sendKey] presses one key (Esc, Tab, ⌫, Delete, arrows, Enter, Home/End,
 * Page Up/Down). The default sends it plain; Keyboard passes its own, which
 * adds the held Ctrl/Alt/Shift/Win from its modifier row (Shift+arrow to
 * select, Alt+Tab, Ctrl+Home...). [sendCombo] does the same for the fixed
 * shortcut buttons (Ctrl+A, Ctrl+V, Undo/Redo chips, Cut/Copy/Paste): its
 * arguments are the shortcut's modifiers and its US key position.
 */
@Composable
fun QuickKeysBar(
    modifier: Modifier = Modifier,
    showDpad: Boolean = true,
    onUndo: () -> Unit = {},
    undoEnabled: Boolean = false,
    onRedo: () -> Unit = {},
    redoEnabled: Boolean = false,
    sendKey: (Byte) -> Unit = ::sendPlainKey,
    sendCombo: (Byte, Byte) -> Unit = HidBridge::pressKeyCombo,
    // Horizontal inset for every row. Keyboard passes its own 16dp screen
    // margin here (and no padding of its own) so chips, D-pad and clipboard
    // row all share one left/right edge, and the chip row can scroll all the
    // way to the screen edge instead of being clipped 16dp short of it.
    contentPadding: Dp = 12.dp
) {
    // Two rows instead of one: the chip row scrolls horizontally and can run
    // past the screen edge on a narrow phone, which used to also carry Enter
    // and the arrow keys - meaning reaching them meant scrolling right and
    // finding four separate buttons trailing off the row ("scattered/cut off
    // at the screen edge"). Direction keys + Enter are pulled out into their
    // own fixed DPad row below instead, never inside horizontalScroll, so
    // it's always fully on-screen with no swipe needed.
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = contentPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickKeyChip("Esc") { sendKey(HidKeyCodes.KEY_ESCAPE) }
            QuickKeyChip("Tab") { sendKey(HidKeyCodes.KEY_TAB) }
            QuickKeyChip("⌫", description = "Backspace") { sendKey(HidKeyCodes.KEY_BACKSPACE) }
            if (showDpad) {
                // Keyboard: the home of the editing keys (Round 6). Ctrl+C
                // lives in the Cut/Copy/Paste row next to the D-pad, so this
                // slot is Delete.
                QuickKeyChip("Ctrl+A") { sendCombo.ctrl('a') }
                QuickKeyChip("Delete") { sendKey(HidKeyCodes.KEY_DELETE) }
                QuickKeyChip("Ctrl+V") { sendCombo.ctrl('v') }
                QuickKeyChip("Undo") { sendCombo.ctrl('z') }
                QuickKeyChip("Redo") { sendCombo.ctrl('y') } // Windows convention (Ctrl+Y); macOS/some Linux apps use Ctrl+Shift+Z instead
            } else {
                // Touchpad keeps only Copy and Paste of the editing keys
                // (Round 6): drag to select, then copy, is the touchpad's
                // own use. Select all, Undo and Redo live on Keyboard.
                QuickKeyChip("Ctrl+C") { sendCombo.ctrl('c') }
                QuickKeyChip("Ctrl+V") { sendCombo.ctrl('v') }
            }
        }
        if (showDpad) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val navGrid: @Composable (Modifier) -> Unit = { gridModifier ->
                    NavKeyGrid(
                        sendKey = sendKey,
                        modifier = gridModifier,
                        onUndo = onUndo,
                        undoEnabled = undoEnabled,
                        onRedo = onRedo,
                        redoEnabled = redoEnabled
                    )
                }
                // On a narrow screen (the largest Display size leaves 320dp)
                // the nav keys beside the D-pad shrank to ~39dp wide: they
                // go under it there instead.
                if (maxWidth - contentPadding * 2 < DPAD_WIDTH + NAV_GRID_MIN_WIDTH + 10.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = contentPadding, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DPad(sendKey)
                        navGrid(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = contentPadding, vertical = 6.dp)
                            // Forces both children to the height of whichever is
                            // tallest, instead of trusting that D-pad's 3 rows and
                            // NavKeyGrid's 3 rows measure out pixel-identical on
                            // every device/font-scale - fillMaxHeight below then
                            // actually stretches the shorter one to match, so a
                            // mismatch can't leave a dead gap under either cluster.
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // D-pad stays its small fixed cross shape (no weight - its
                        // own intrinsic width). NavKeyGrid gets weight(1f) so it
                        // claims the rest of this now-fillMaxWidth row instead of
                        // shrink-wrapping to its buttons and leaving the remainder
                        // as empty background on the right.
                        DPad(sendKey, modifier = Modifier.fillMaxHeight())
                        navGrid(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            // Same combined width as the row above (fillMaxWidth, same
            // horizontal padding) - ClipboardKeyRow stretches its own three
            // buttons to fill it via weight(1f), instead of shrink-wrapping
            // to a narrow row with empty space beside it.
            ClipboardKeyRow(sendCombo, modifier = Modifier.fillMaxWidth().padding(horizontal = contentPadding, vertical = 6.dp))
        }
    }
}

private fun sendPlainKey(usageId: Byte) {
    HidBridge.typeKeystroke(KeyStroke(usageId, shift = false))
}

/** Ctrl + [letter] through this sender. */
private fun ((Byte, Byte) -> Unit).ctrl(letter: Char) =
    this(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter(letter - 'a'))

@Composable
private fun QuickKeyChip(label: String, description: String? = null, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    AssistChip(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        label = {
            // [description] replaces a symbol label for TalkBack ("⌫" -> "Backspace").
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = if (description != null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier
            )
        },
        modifier = Modifier.heightIn(min = 40.dp) // a bit taller than AssistChip's default ~32dp - easier to hit while typing
    )
}

/**
 * Up/Left/Right/Down plus a center Enter, arranged as one D-pad-style cross -
 * Up top-center, Left/Enter/Right in the middle row, Down bottom-center -
 * instead of four separate buttons (previously trailing loose at the end of
 * the scrollable chip row, with Enter as yet another unrelated chip earlier
 * in that same row).
 *
 * Each key is its own [FilledTonalIconButton] (rounded-square, filled,
 * built-in ripple) rather than bare [Text] sitting in a shared box - the
 * first version of this cluster was structurally a D-pad but visually just
 * four glyphs floating on one background, easy to mistake for a placeholder.
 * A light [Surface] backing panel groups the five buttons as one component;
 * Enter is a filled (not tonal) button in the primary color to read as the
 * cluster's one "confirm" action, the same way a remote control's OK button
 * is usually the odd one out in its D-pad.
 */
/** DPad's width: three 48dp buttons, two 6dp gaps, 10dp padding each side. */
private val DPAD_WIDTH = 176.dp

/** NavKeyGrid's narrowest with 48dp buttons: two, a 6dp gap, 10dp padding each side. */
private val NAV_GRID_MIN_WIDTH = 122.dp

@Composable
private fun DPad(sendKey: (Byte) -> Unit, modifier: Modifier = Modifier) {
    val buttonSize = 48.dp
    val gap = 6.dp
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            // SpaceEvenly (not spacedBy) so that if this panel ever gets
            // stretched taller than its natural content (see the shared
            // Row's IntrinsicSize.Max above), the three rows spread out to
            // fill the extra height evenly instead of leaving it as a gap
            // at the bottom. A no-op when the panel is already exactly its
            // natural height, which is the common case.
            // spacedBy(gap) - the same 6dp gap NavKeyGrid uses - centered,
            // so a panel stretched by the shared row's IntrinsicSize.Max
            // keeps identical gaps and splits the extra height above/below.
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)
        ) {
            DPadButton(Icons.Filled.KeyboardArrowUp, "Up arrow", HidKeyCodes.KEY_UP_ARROW, sendKey, Modifier.size(buttonSize))
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                DPadButton(Icons.Filled.KeyboardArrowLeft, "Left arrow", HidKeyCodes.KEY_LEFT_ARROW, sendKey, Modifier.size(buttonSize))
                DPadEnterButton(buttonSize) { sendKey(HidKeyCodes.KEY_ENTER) }
                DPadButton(Icons.Filled.KeyboardArrowRight, "Right arrow", HidKeyCodes.KEY_RIGHT_ARROW, sendKey, Modifier.size(buttonSize))
            }
            DPadButton(Icons.Filled.KeyboardArrowDown, "Down arrow", HidKeyCodes.KEY_DOWN_ARROW, sendKey, Modifier.size(buttonSize))
        }
    }
}

@Composable
private fun DPadButton(icon: ImageVector, contentDescription: String, usageId: Byte, sendKey: (Byte) -> Unit, modifier: Modifier) {
    DPadButton(icon, contentDescription, modifier, enabled = true) { sendKey(usageId) }
}

/**
 * [enabled]/custom-[onClick] overload - used by Undo/Redo, which need a
 * disabled state and app-specific logic instead of a single keystroke. Takes
 * a full [modifier] (rather than a fixed size) so D-pad can stay a small
 * fixed square while [NavKeyGrid]/[ClipboardKeyRow]'s buttons can be given
 * `Modifier.weight(1f)` instead, to actually stretch and fill a wider panel.
 */
@Composable
private fun DPadButton(icon: ImageVector, contentDescription: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    FilledTonalIconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) { Icon(icon, contentDescription = contentDescription) }
}

@Composable
private fun DPadEnterButton(size: Dp, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    FilledIconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onClick()
        },
        shape = RoundedCornerShape(14.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier.size(size)
    ) { Icon(Icons.Filled.KeyboardReturn, contentDescription = "Enter") }
}

/**
 * Home/End/Page Up/Page Down/Undo/Redo as a 2x3 grid, sitting right beside
 * [DPad] with the exact same button chrome ([FilledTonalIconButton], same
 * size/shape/gap, same backing [Surface]) so the two clusters read as one
 * matched pair instead of two differently-styled widgets bolted together -
 * and, now that both are three rows tall, the same height too, so they line
 * up flush along both the top and bottom edges. First Page/Last Page icons
 * for Home/End (the same "jump to an edge" pairing they're usually used
 * for), double-chevron up/down for Page Up/Page Down - visually the "bigger
 * jump" version of the single-chevron arrows on the D-pad right next to it.
 * Undo/Redo replace the standalone icon buttons that used to sit next to
 * Clear above the chip row - same behavior, just grouped here instead.
 */
@Composable
private fun NavKeyGrid(
    sendKey: (Byte) -> Unit,
    modifier: Modifier = Modifier,
    onUndo: () -> Unit,
    undoEnabled: Boolean,
    onRedo: () -> Unit,
    redoEnabled: Boolean
) {
    val buttonSize = 48.dp
    val gap = 6.dp
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxHeight()
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            // See DPad's matching comment - SpaceEvenly instead of
            // spacedBy so a stretched panel (from the shared row's
            // IntrinsicSize.Max) distributes the extra height evenly
            // instead of leaving it as a gap under the last row.
            // Same 6dp vertical gap as DPad - SpaceEvenly used to leave these
            // rows touching whenever the panel was exactly its natural height.
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)
        ) {
            // Each row (and each button in it, via weight(1f)) fills the
            // full width this panel is given - the panel itself gets
            // Modifier.weight(1f) from the shared Row in QuickKeysBar, so
            // it claims whatever's left after D-pad's fixed width instead
            // of shrink-wrapping to its buttons and leaving that space
            // empty on the right.
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                DPadButton(Icons.Filled.FirstPage, "Home", HidKeyCodes.KEY_HOME, sendKey, Modifier.weight(1f).height(buttonSize))
                DPadButton(Icons.Filled.LastPage, "End", HidKeyCodes.KEY_END, sendKey, Modifier.weight(1f).height(buttonSize))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                DPadButton(Icons.Filled.KeyboardDoubleArrowUp, "Page up", HidKeyCodes.KEY_PAGE_UP, sendKey, Modifier.weight(1f).height(buttonSize))
                DPadButton(Icons.Filled.KeyboardDoubleArrowDown, "Page down", HidKeyCodes.KEY_PAGE_DOWN, sendKey, Modifier.weight(1f).height(buttonSize))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                DPadButton(Icons.Filled.Undo, "Undo", Modifier.weight(1f).height(buttonSize), enabled = undoEnabled, onClick = onUndo)
                DPadButton(Icons.Filled.Redo, "Redo", Modifier.weight(1f).height(buttonSize), enabled = redoEnabled, onClick = onRedo)
            }
        }
    }
}

/**
 * Cut/Copy/Paste in one row below [DPad]/[NavKeyGrid], same button chrome as
 * both (same [DPadButton], same size/shape/gap, same backing [Surface]) -
 * Copy used to be a chip in the scrollable row above; it's the same Ctrl+C
 * here, just grouped with Cut/Paste instead of sitting alone next to Delete.
 */
@Composable
private fun ClipboardKeyRow(sendCombo: (Byte, Byte) -> Unit, modifier: Modifier = Modifier) {
    val buttonSize = 48.dp
    val gap = 6.dp
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            val buttonModifier = Modifier.weight(1f).height(buttonSize)
            DPadButton(Icons.Filled.ContentCut, "Cut", buttonModifier, enabled = true) { sendCombo.ctrl('x') }
            DPadButton(Icons.Filled.ContentCopy, "Copy", buttonModifier, enabled = true) { sendCombo.ctrl('c') }
            DPadButton(Icons.Filled.ContentPaste, "Paste", buttonModifier, enabled = true) { sendCombo.ctrl('v') }
        }
    }
}

/**
 * A small persistent drag-to-move-cursor strip, for tabs where you'd
 * otherwise have to switch to the Touchpad tab just to nudge the mouse.
 * Deliberately minimal - full drag/click/right-click gestures live on the
 * Touchpad tab itself; this only needs to cover "keep the mouse usable while
 * I'm doing something else."
 */
@Composable
fun MiniTouchpadStrip(mouseSpeed: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .pointerInput(mouseSpeed) {
                // Same sub-pixel carry as the Touchpad tab - see MotionAccumulator.
                val motion = MotionAccumulator()
                val factor = PointerSpeed.factor(density, mouseSpeed)
                detectDragGestures(onDragStart = { motion.reset() }) { change, dragAmount ->
                    change.consume()
                    motion.add(dragAmount.x * factor, dragAmount.y * factor) { dx, dy ->
                        HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { leftClick() })
            }
            // TalkBack can't drag here (it takes the gestures), but it can
            // click: double-tap with TalkBack on sends a left click.
            .clearAndSetSemantics {
                contentDescription = "Mini touchpad, moves the PC's pointer"
                onClick(label = "left-click on the PC") { leftClick(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        Text("Drag to move • Tap to click", style = MaterialTheme.typography.labelMedium)
    }
}

private fun leftClick() {
    HidBridge.sendMouseReport(MouseButtons.LEFT, 0, 0, 0)
    HidBridge.sendMouseReport(0, 0, 0, 0)
}
