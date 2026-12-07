package com.btpcremote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
)

/**
 * Customizable shortcuts: a single ordered, editable list (seeded once with
 * sensible defaults - see [com.btpcremote.data.DefaultShortcuts])
 * rather than a fixed built-in set plus a separate custom-only list. Edit
 * mode is what turns this from "a row of buttons" into a real customization
 * surface: reorder with the arrows, restyle/rename/rebind via the row itself,
 * or delete - all in place, no separate hidden settings screen.
 */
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Shortcuts", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Edit mode", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = editMode, onCheckedChange = { editMode = it })
            }
        }
        if (editMode) {
            Text(
                "Tap a shortcut to rename or restyle it, use the arrows to reorder, " +
                    "or the trash icon to remove it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(shortcuts, key = { _, s -> s.id }) { index, shortcut ->
                ShortcutRow(
                    shortcut = shortcut,
                    editMode = editMode,
                    canMoveUp = index > 0,
                    canMoveDown = index < shortcuts.lastIndex,
                    onFire = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        // Win-key combos (e.g. the default "Lock screen" Win+L)
                        // are shell hotkeys that need a gap between press and
                        // release - same reason as System's Lock/Screenshot.
                        if (shortcut.modifiers.toInt() and HidKeyCodes.MOD_LEFT_GUI.toInt() != 0) {
                            scope.launch { HidBridge.pressKeyComboPaced(shortcut.modifiers, shortcut.key) }
                        } else {
                            HidBridge.pressKeyCombo(shortcut.modifiers, shortcut.key)
                        }
                    },
                    onEdit = { editingShortcut = shortcut },
                    onRemove = { onShortcutsChanged(shortcuts.filterNot { it.id == shortcut.id }) },
                    onMoveUp = { onShortcutsChanged(shortcuts.moved(index, index - 1)) },
                    onMoveDown = { onShortcutsChanged(shortcuts.moved(index, index + 1)) }
                )
            }
            item {
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add custom shortcut")
                }
            }
        }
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

@Composable
private fun ShortcutRow(
    shortcut: CustomShortcut,
    editMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onFire: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Surface(
        onClick = if (editMode) onEdit else onFire,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(shortcut.color.toComposeColor()),
                contentAlignment = Alignment.Center
            ) {
                Icon(shortcut.icon.toImageVector(), contentDescription = null, tint = Color.White)
            }
            Text(shortcut.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (editMode) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${shortcut.label} up")
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${shortcut.label} down")
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove ${shortcut.label}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
