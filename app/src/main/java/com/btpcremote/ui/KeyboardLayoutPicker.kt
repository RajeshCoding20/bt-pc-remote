package com.btpcremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.KeyboardLayouts

/**
 * "PC keyboard layout" row: shows the chosen layout and opens a picker.
 * Used in Settings and at the end of the pairing wizard.
 */
@Composable
fun KeyboardLayoutListItem(selectedId: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    ListItem(
        leadingContent = { Icon(Icons.Filled.Keyboard, contentDescription = null) },
        headlineContent = { Text("PC keyboard layout") },
        supportingContent = {
            Text(
                "${KeyboardLayouts.byId(selectedId).displayName}. Must match the layout set on the " +
                    "PC, or symbols and some letters come out wrong."
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clickable { showPicker = true }
    )
    if (showPicker) {
        KeyboardLayoutDialog(
            selectedId = selectedId,
            onSelect = { onSelect(it); showPicker = false },
            onDismiss = { showPicker = false }
        )
    }
}

@Composable
fun KeyboardLayoutDialog(selectedId: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PC keyboard layout") },
        text = {
            Column(Modifier.selectableGroup()) {
                Text(
                    "Pick the layout your PC uses (on Windows: the language button next to the " +
                        "clock, e.g. ENG US or DEU). The PC can't tell the phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                for (layout in KeyboardLayouts.ALL) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = layout.id == selectedId,
                                onClick = { onSelect(layout.id) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = layout.id == selectedId, onClick = null)
                        Text(layout.displayName, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
