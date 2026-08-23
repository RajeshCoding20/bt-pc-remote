package com.btpcremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.MouseButtons
import kotlin.math.roundToInt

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
 * [compact] swaps this for Send Text's own trimmed-down set: just the
 * edit-relevant combos (Select All/Cut/Copy/Paste/Backspace/Undo/Redo), shown
 * as icons instead of text labels, with no arrow pad or navigation keys -
 * those don't apply to proofreading text that's about to be sent, not typed
 * live. [SendTextScreen][com.btpcremote.ui.screens.SendTextScreen]
 * renders this one inline itself now (see its own kdoc), not from the shared
 * bottomBar.
 */
@Composable
fun QuickKeysBar(modifier: Modifier = Modifier, compact: Boolean = false) {
    if (compact) {
        CompactQuickKeysRow(modifier)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickKeyChip("Esc") { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_ESCAPE, shift = false)) }
        QuickKeyChip("Tab") { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_TAB, shift = false)) }
        QuickKeyChip("Enter") { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_ENTER, shift = false)) }
        QuickKeyChip("⌫") { HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_BACKSPACE, shift = false)) }
        QuickKeyChip("Ctrl+A") { ctrlCombo('a') }
        QuickKeyChip("Ctrl+C") { ctrlCombo('c') }
        QuickKeyChip("Ctrl+V") { ctrlCombo('v') }
        QuickKeyChip("Undo") { ctrlCombo('z') }
        QuickKeyChip("Redo") { ctrlCombo('y') } // Windows convention (Ctrl+Y); macOS/some Linux apps use Ctrl+Shift+Z instead
        ArrowPad()
    }
}

@Composable
private fun CompactQuickKeysRow(modifier: Modifier = Modifier) {
    // Wrapped in horizontalScroll (rather than the fillMaxWidth+SpaceEvenly it
    // used to have) so a narrower screen or a larger system font doesn't clip
    // the last icon - it just becomes swipeable instead.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickKeyIconButton(Icons.Filled.SelectAll, "Select all (Ctrl+A)") { ctrlCombo('a') }
        QuickKeyIconButton(Icons.Filled.ContentCut, "Cut (Ctrl+X)") { ctrlCombo('x') }
        QuickKeyIconButton(Icons.Filled.ContentCopy, "Copy (Ctrl+C)") { ctrlCombo('c') }
        QuickKeyIconButton(Icons.Filled.ContentPaste, "Paste (Ctrl+V)") { ctrlCombo('v') }
        QuickKeyIconButton(Icons.Filled.Backspace, "Backspace") {
            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_BACKSPACE, shift = false))
        }
        QuickKeyIconButton(Icons.Filled.Undo, "Undo (Ctrl+Z)") { ctrlCombo('z') }
        QuickKeyIconButton(Icons.Filled.Redo, "Redo (Ctrl+Y)") { ctrlCombo('y') }
    }
}

private fun ctrlCombo(letter: Char) {
    HidBridge.pressKeyCombo(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter(letter - 'a'))
}

@Composable
private fun QuickKeyChip(label: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    AssistChip(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        label = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        modifier = Modifier.height(40.dp) // a bit taller than AssistChip's default ~32dp - easier to hit while typing
    )
}

@Composable
private fun QuickKeyIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }) {
        Icon(icon, contentDescription = contentDescription)
    }
}

/** Up/Left/Down/Right grouped into one dpad-shaped cluster instead of four flat buttons. */
@Composable
private fun ArrowPad() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ArrowKeyButton("↑", HidKeyCodes.KEY_UP_ARROW)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ArrowKeyButton("←", HidKeyCodes.KEY_LEFT_ARROW)
            ArrowKeyButton("↓", HidKeyCodes.KEY_DOWN_ARROW)
            ArrowKeyButton("→", HidKeyCodes.KEY_RIGHT_ARROW)
        }
    }
}

@Composable
private fun ArrowKeyButton(label: String, usageId: Byte) {
    IconButton(
        onClick = { HidBridge.typeKeystroke(KeyStroke(usageId, shift = false)) },
        modifier = Modifier.size(36.dp) // up from 28dp, to match the rest of this row's bigger touch targets
    ) { Text(label, style = MaterialTheme.typography.titleMedium) }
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
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val dx = (dragAmount.x * mouseSpeed).roundToInt().coerceIn(-127, 127)
                    val dy = (dragAmount.y * mouseSpeed).roundToInt().coerceIn(-127, 127)
                    HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    HidBridge.sendMouseReport(MouseButtons.LEFT, 0, 0, 0)
                    HidBridge.sendMouseReport(0, 0, 0, 0)
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Text("Drag to move • Tap to click", style = MaterialTheme.typography.labelMedium)
    }
}
