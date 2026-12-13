package com.btpcremote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.btpcremote.ui.iconTint
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.data.CustomShortcut
import com.btpcremote.data.ShortcutColor
import com.btpcremote.data.ShortcutIcon
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyCharMap
import com.btpcremote.hid.KeyboardLayouts
import com.btpcremote.ui.allShortcutColors
import com.btpcremote.ui.allShortcutIcons
import com.btpcremote.ui.toComposeColor
import com.btpcremote.ui.toImageVector
import java.util.UUID

/**
 * A key (or key combo) offered in the edit dialog's "Key" picker for keys
 * that have no printable character - Tab, Escape, arrows, etc. Typed
 * printable characters (letters/digits/symbols) go through [KeyCharMap]
 * instead; see [ShortcutEditDialog].
 */
private data class NamedKey(val label: String, val usageId: Byte)

private val namedKeys = listOf(
    NamedKey("Tab", HidKeyCodes.KEY_TAB),
    NamedKey("Esc", HidKeyCodes.KEY_ESCAPE),
    NamedKey("Enter", HidKeyCodes.KEY_ENTER),
    NamedKey("Space", HidKeyCodes.KEY_SPACE),
    NamedKey("Backspace", HidKeyCodes.KEY_BACKSPACE),
    NamedKey("Delete", HidKeyCodes.KEY_DELETE),
    NamedKey("Home", HidKeyCodes.KEY_HOME),
    NamedKey("End", HidKeyCodes.KEY_END),
    NamedKey("↑", HidKeyCodes.KEY_UP_ARROW),
    NamedKey("↓", HidKeyCodes.KEY_DOWN_ARROW),
    NamedKey("←", HidKeyCodes.KEY_LEFT_ARROW),
    NamedKey("→", HidKeyCodes.KEY_RIGHT_ARROW)
) + (1..12).map { n ->
    // F-keys (Round 6): the starter "Close window" is Alt+F4, and without
    // these it couldn't be shown or saved in the edit dialog.
    NamedKey("F$n", (HidKeyCodes.KEY_F1 + n - 1).toByte())
}

/** "Ctrl+Shift+T", "Win+Tab", "Alt+F4" - shown under each tile's name. */
private fun comboLabel(s: CustomShortcut): String {
    val m = s.modifiers.toInt()
    val parts = buildList {
        if (m and HidKeyCodes.MOD_LEFT_CTRL.toInt() != 0) add("Ctrl")
        if (m and HidKeyCodes.MOD_LEFT_ALT.toInt() != 0) add("Alt")
        if (m and HidKeyCodes.MOD_LEFT_SHIFT.toInt() != 0) add("Shift")
        if (m and HidKeyCodes.MOD_LEFT_GUI.toInt() != 0) add("Win")
        add(
            namedKeys.firstOrNull { it.usageId == s.key }?.label
                ?: KeyCharMap.charFor(s.key, KeyboardLayouts.US)?.uppercaseChar()?.toString()
                ?: "?"
        )
    }
    return parts.joinToString("+")
}

/**
 * Customizable shortcuts: a single ordered, editable list (seeded once with
 * starter shortcuts - see [com.btpcremote.data.DefaultShortcuts]). Since
 * Round 6 a grid of tiles (2 columns, 1 at large font sizes): tap sends,
 * long-press edits. Edit mode adds move-earlier/later and remove buttons to
 * every tile, and a tap there edits too. "Add" is a floating button, so it's
 * always on screen however long the list gets.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ShortcutsScreen(
    shortcuts: List<CustomShortcut>,
    onShortcutsChanged: (List<CustomShortcut>) -> Unit
) {
    var editMode by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<CustomShortcut?>(null) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // 1 column at large font sizes. Also in Edit mode when a half-width tile
    // (screen minus 16dp padding each side and an 8dp gap, halved) can't fit
    // its three 48dp buttons plus 12dp padding each side: on narrow phones or
    // a large Display size the bin would otherwise be squeezed off the tile.
    val halfTileDp = (LocalConfiguration.current.screenWidthDp - 40) / 2
    val columns = if (LocalDensity.current.fontScale >= 1.5f || (editMode && halfTileDp < 3 * 48 + 24)) 1 else 2

    // Landscape: the floating Add button would sit over the few tiles that
    // fit, so Add goes in the heading row instead.
    val addInHeader = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // FlowRow: at the largest font sizes Edit mode drops to its own
            // line instead of squeezing the title into "Short / cuts".
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Shortcuts",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    // The whole row flips the switch, the words too (Round 7).
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .toggleable(value = editMode, role = Role.Switch, onValueChange = { editMode = it })
                            .padding(start = 8.dp)
                    ) {
                        Text("Edit mode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = editMode, onCheckedChange = null)
                    }
                    if (addInHeader) {
                        FilledTonalButton(onClick = { showAddDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Add", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
            Text(
                if (editMode) "Tap a shortcut to change it; arrows move it, the bin removes it."
                else "Tap to send to the PC. Long-press to change.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (shortcuts.isEmpty()) {
                Text(
                    "No shortcuts yet. Tap Add to make one.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 24.dp)
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                // Room under the last tiles so the Add button never covers them.
                contentPadding = PaddingValues(bottom = if (addInHeader) 16.dp else 88.dp)
            ) {
                itemsIndexed(shortcuts, key = { _, s -> s.id }) { index, shortcut ->
                    ShortcutTile(
                        shortcut = shortcut,
                        editMode = editMode,
                        canMoveEarlier = index > 0,
                        canMoveLater = index < shortcuts.lastIndex,
                        onFire = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            // Win-key combos (Win+Tab, Win+.) are shell hotkeys
                            // that need a gap between press and release - same
                            // reason as System's Lock/Screenshot.
                            if (shortcut.modifiers.toInt() and HidKeyCodes.MOD_LEFT_GUI.toInt() != 0) {
                                scope.launch { HidBridge.pressKeyComboPaced(shortcut.modifiers, shortcut.key) }
                            } else {
                                HidBridge.pressKeyCombo(shortcut.modifiers, shortcut.key)
                            }
                        },
                        onEdit = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            editingShortcut = shortcut
                        },
                        onRemove = { onShortcutsChanged(shortcuts.filterNot { it.id == shortcut.id }) },
                        onMoveEarlier = { onShortcutsChanged(shortcuts.moved(index, index - 1)) },
                        onMoveLater = { onShortcutsChanged(shortcuts.moved(index, index + 1)) }
                    )
                }
            }
        }
        if (!addInHeader) ExtendedFloatingActionButton(
            onClick = { showAddDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showAddDialog) {
        ShortcutEditDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { newShortcut ->
                onShortcutsChanged(shortcuts + newShortcut)
                showAddDialog = false
            }
        )
    }
    editingShortcut?.let { shortcut ->
        ShortcutEditDialog(
            initial = shortcut,
            onDismiss = { editingShortcut = null },
            onConfirm = { updated ->
                onShortcutsChanged(shortcuts.map { if (it.id == updated.id) updated else it })
                editingShortcut = null
            }
        )
    }
}

/** Returns a copy of the list with the item at [from] moved to [to], if [to] is in bounds. */
private fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (to !in indices) return this
    val mutable = toMutableList()
    mutable.add(to, mutable.removeAt(from))
    return mutable
}

/** One shortcut: colored icon, name and its keys. Tap sends (edits in Edit mode); long-press edits. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(
    shortcut: CustomShortcut,
    editMode: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onFire: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = if (editMode) onEdit else onFire,
                onClickLabel = if (editMode) "change ${shortcut.label}" else "send ${comboLabel(shortcut)} to the PC",
                onLongClick = onEdit,
                onLongClickLabel = "Change ${shortcut.label}"
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(shortcut.color.toComposeColor()),
                contentAlignment = Alignment.Center
            ) {
                Icon(shortcut.icon.toImageVector(), contentDescription = null, tint = shortcut.color.iconTint())
            }
            Text(
                shortcut.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                comboLabel(shortcut),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (editMode) {
                Row {
                    IconButton(onClick = onMoveEarlier, enabled = canMoveEarlier) {
                        Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Move ${shortcut.label} earlier")
                    }
                    IconButton(onClick = onMoveLater, enabled = canMoveLater) {
                        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Move ${shortcut.label} later")
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove ${shortcut.label}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutEditDialog(
    initial: CustomShortcut?,
    onDismiss: () -> Unit,
    onConfirm: (CustomShortcut) -> Unit
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    val initialNamedKey = remember(initial) { initial?.let { s -> namedKeys.firstOrNull { it.usageId == s.key } } }
    var typedChar by remember {
        mutableStateOf(
            if (initial != null && initialNamedKey == null) KeyCharMap.charFor(initial.key, KeyboardLayouts.US)?.toString() ?: "" else ""
        )
    }
    var selectedNamedKey by remember { mutableStateOf(initialNamedKey) }
    var ctrl by remember { mutableStateOf(initial?.let { it.modifiers.toInt() and HidKeyCodes.MOD_LEFT_CTRL.toInt() != 0 } ?: false) }
    var shift by remember { mutableStateOf(initial?.let { it.modifiers.toInt() and HidKeyCodes.MOD_LEFT_SHIFT.toInt() != 0 } ?: false) }
    var alt by remember { mutableStateOf(initial?.let { it.modifiers.toInt() and HidKeyCodes.MOD_LEFT_ALT.toInt() != 0 } ?: false) }
    var gui by remember { mutableStateOf(initial?.let { it.modifiers.toInt() and HidKeyCodes.MOD_LEFT_GUI.toInt() != 0 } ?: false) }
    var icon by remember { mutableStateOf(initial?.icon ?: ShortcutIcon.STAR) }
    var color by remember { mutableStateOf(initial?.color ?: ShortcutColor.DEFAULT) }

    // Reuses the same char->HID-usage table Send Text's sender uses, so
    // "which characters can be a key" stays defined in exactly one place.
    val typedUsageId = typedChar.firstOrNull()?.lowercaseChar()?.let { KeyCharMap.keystrokeFor(it, KeyboardLayouts.US)?.usageId }
    val usageId = selectedNamedKey?.usageId ?: typedUsageId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add custom shortcut" else "Edit shortcut") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = typedChar,
                    onValueChange = {
                        typedChar = it.take(1)
                        if (typedChar.isNotEmpty()) selectedNamedKey = null
                    },
                    label = { Text("Key (single character)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("...or a special key:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    namedKeys.forEach { key ->
                        FilterChip(
                            selected = selectedNamedKey == key,
                            onClick = {
                                selectedNamedKey = if (selectedNamedKey == key) null else key
                                if (selectedNamedKey != null) typedChar = ""
                            },
                            label = { Text(key.label) }
                        )
                    }
                }
                if ((typedChar.isNotEmpty() || selectedNamedKey != null) && usageId == null) {
                    Text(
                        "Unsupported key character",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Text("Modifiers:", style = MaterialTheme.typography.labelLarge)
                Row(
                    // Scrolls so "Win" isn't squeezed to nothing at large font sizes.
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = ctrl, onClick = { ctrl = !ctrl }, label = { Text("Ctrl") })
                    FilterChip(selected = shift, onClick = { shift = !shift }, label = { Text("Shift") })
                    FilterChip(selected = alt, onClick = { alt = !alt }, label = { Text("Alt") })
                    FilterChip(selected = gui, onClick = { gui = !gui }, label = { Text("Win") })
                }

                Text("Icon:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allShortcutIcons.forEach { choice ->
                        IconPickerSwatch(selected = choice == icon, onClick = { icon = choice }) {
                            Icon(choice.toImageVector(), contentDescription = choice.name)
                        }
                    }
                }

                Text("Color:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allShortcutColors.forEach { choice ->
                        ColorPickerSwatch(
                            color = choice.toComposeColor(),
                            selected = choice == color,
                            onClick = { color = choice }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = label.isNotBlank() && usageId != null,
                onClick = {
                    val modifiers = modifierByte(ctrl, shift, alt, gui)
                    onConfirm(
                        CustomShortcut(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            label = label,
                            modifiers = modifiers,
                            key = usageId!!,
                            icon = icon,
                            color = color
                        )
                    )
                }
            ) { Text(if (initial == null) "Add" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun IconPickerSwatch(selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick) { icon() }
    }
}

@Composable
private fun ColorPickerSwatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .padding(3.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick) { }
    }
}

private fun modifierByte(ctrl: Boolean, shift: Boolean, alt: Boolean, gui: Boolean): Byte {
    var mask = 0
    if (ctrl) mask = mask or HidKeyCodes.MOD_LEFT_CTRL.toInt()
    if (shift) mask = mask or HidKeyCodes.MOD_LEFT_SHIFT.toInt()
    if (alt) mask = mask or HidKeyCodes.MOD_LEFT_ALT.toInt()
    if (gui) mask = mask or HidKeyCodes.MOD_LEFT_GUI.toInt()
    return mask.toByte()
}
