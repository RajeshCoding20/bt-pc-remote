package com.btpcremote.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.ui.isLargeFont

/*
 * Shared Material 3 rows for settings-style screens (Settings, and the
 * System tab's Jiggler toggle). Built on ListItem so the trailing control
 * always gets its own measured slot: the old hand-rolled Row(SpaceBetween)
 * layouts gave the text column no weight, so long descriptions pushed the
 * Switch past the screen edge.
 */

private val transparentListColors @Composable get() =
    ListItemDefaults.colors(containerColor = Color.Transparent)

/** Small primary-coloured section header, Material 3 settings style. */
@Composable
fun SettingsSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

/**
 * Title + optional description + trailing Switch. The whole row is the
 * toggle target (Modifier.toggleable, Role.Switch) so it reads as a single
 * switch to TalkBack; the Switch itself is display-only (onCheckedChange = null).
 */
@Composable
fun SwitchListItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = transparentListColors,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    )
}

/** Indented block of sub-settings that only apply while their parent switch is on. */
@Composable
fun DependentSettings(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column(modifier = Modifier.padding(start = 16.dp), content = content)
    }
}

/** Title + description with a full-width single-choice segmented button row underneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceListItem(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    description: String? = null
) {
    Column {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = description?.let { { Text(it) } },
            colors = transparentListColors
        )
        // At large font sizes a third of the width split words ("Over /
        // write", "Erase to e…"): one radio row per option there instead.
        if (isLargeFont()) {
            Column(modifier = Modifier.selectableGroup().padding(bottom = 8.dp)) {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) })
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Text(label, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            return@Column
        }
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        ) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    // No checkmark: the filled background already marks the
                    // selection, and the icon's width made "Overwrite" break
                    // mid-word at the largest font size.
                    icon = {}
                ) {
                    // Up to two lines, so labels like "Erase to end" wrap at
                    // the largest font sizes instead of truncating to "Erase …".
                    Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Title with the current value at the end of the title line, full-width slider underneath. */
@Composable
fun SliderListItem(
    title: String,
    value: Float,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>
) {
    // Value sits on the title line (not in trailingContent), so the slider
    // underneath gets the full row width instead of sharing it with the label.
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f))
                Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        },
        supportingContent = {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.fillMaxWidth()
            )
        },
        colors = transparentListColors
    )
}

/** Title (+ optional description) with a trailing  −  value  +  stepper. */
@Composable
fun StepperListItem(
    title: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    description: String? = null
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = description?.let { { Text(it) } },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onValueChange((value - 1).coerceIn(range)) },
                    enabled = value > range.first
                ) { Icon(Icons.Filled.Remove, contentDescription = "Decrease $title") }
                Text(
                    "$value",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 28.dp)
                )
                IconButton(
                    onClick = { onValueChange((value + 1).coerceIn(range)) },
                    enabled = value < range.last
                ) { Icon(Icons.Filled.Add, contentDescription = "Increase $title") }
            }
        },
        colors = transparentListColors
    )
}
