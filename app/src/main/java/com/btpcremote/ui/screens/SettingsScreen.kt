package com.btpcremote.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.btpcremote.ui.KeyboardLayoutListItem
import com.btpcremote.data.AppSettings
import com.btpcremote.data.KeepScreenOn
import com.btpcremote.data.NavigationStyle
import com.btpcremote.data.ThemeMode
import com.btpcremote.ui.components.ChoiceListItem
import com.btpcremote.ui.components.SettingsSectionHeader
import com.btpcremote.ui.components.SliderListItem
import com.btpcremote.ui.components.StepperListItem
import com.btpcremote.ui.components.SwitchListItem

/**
 * Settings, laid out as Material 3 list rows (see ui/components/SettingRows.kt)
 * in three sections: Connection (a link to the Devices screen), Mouse & Jiggler,
 * Behavior & look (vibration, keep screen on, theme, navigation style).
 * Send Text's options moved to an Options sheet on that tab (SendTextOptionsSheet).
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onOpenDevices: () -> Unit,
    onKeyboardLayoutChange: (String) -> Unit,
    onMouseSpeedChange: (Float) -> Unit,
    onScrollSpeedChange: (Float) -> Unit,
    onReverseScrollChange: (Boolean) -> Unit,
    onPointerButtonsChange: (Boolean) -> Unit,
    onNavigationStyleChange: (NavigationStyle) -> Unit,
    onJigglerIntervalSecondsChange: (Int) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (KeepScreenOn) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenHelp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        // ---- Connection ----
        // Paired PCs, pairing and the remote on/off switch live on their own
        // Devices screen (also reachable from the status chip).
        SettingsSectionHeader("Connection")
        ListItem(
            leadingContent = { Icon(Icons.Filled.Computer, contentDescription = null) },
            headlineContent = { Text("Devices") },
            supportingContent = { Text("Paired PCs, pair a new PC, connect or disconnect") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onOpenDevices)
        )
        KeyboardLayoutListItem(selectedId = settings.keyboardLayoutId, onSelect = onKeyboardLayoutChange)

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Mouse & Jiggler ----
        // The Jiggler switch is on the System tab; its interval stays here
        // with the other mouse settings.
        SettingsSectionHeader("Mouse & Jiggler")
        SliderListItem(
            title = "Mouse speed",
            value = settings.mouseSpeed,
            valueLabel = "%.1fx".format(settings.mouseSpeed),
            onValueChange = onMouseSpeedChange,
            valueRange = SPEED_RANGE
        )
        SliderListItem(
            title = "Scroll speed",
            value = settings.scrollSpeed,
            valueLabel = "%.1fx".format(settings.scrollSpeed),
            onValueChange = onScrollSpeedChange,
            valueRange = SPEED_RANGE
        )
        SwitchListItem(
            title = "Reverse scroll direction",
            description = if (settings.reverseScroll) {
                "Phone style: fingers up move the page content up"
            } else {
                "Mouse-wheel style: fingers up scroll the page up"
            },
            checked = settings.reverseScroll,
            onCheckedChange = onReverseScrollChange
        )
        SwitchListItem(
            title = "Arrow buttons to move the pointer",
            description = "On the Touchpad tab, below the pad. They show anyway while TalkBack is on.",
            checked = settings.pointerButtons,
            onCheckedChange = onPointerButtonsChange
        )
        StepperListItem(
            title = "Jiggler interval",
            description = "Seconds between mouse nudges",
            value = settings.jigglerIntervalSeconds,
            range = 5..300,
            onValueChange = onJigglerIntervalSecondsChange
        )

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Behavior & look ----
        SettingsSectionHeader("Behavior & look")
        SwitchListItem(
            title = "Vibrate on presses",
            description = "A short buzz when you press a button or key",
            checked = settings.hapticsEnabled,
            onCheckedChange = onHapticsChange
        )
        ChoiceListItem(
            title = "Keep screen on",
            description = "Present keeps the screen on while it's open either way",
            options = listOf(
                KeepScreenOn.NEVER to "Never",
                KeepScreenOn.WHILE_CONNECTED to "While connected"
            ),
            selected = settings.keepScreenOn,
            onSelect = onKeepScreenOnChange
        )
        ChoiceListItem(
            title = "Theme",
            options = listOf(
                ThemeMode.SYSTEM to "System",
                ThemeMode.LIGHT to "Light",
                ThemeMode.DARK to "Dark"
            ),
            selected = settings.themeMode,
            onSelect = onThemeModeChange
        )
        ChoiceListItem(
            title = "Navigation style",
            options = listOf(
                NavigationStyle.TABS to "Tabs",
                NavigationStyle.HAMBURGER to "Menu"
            ),
            selected = settings.navigationStyle,
            onSelect = onNavigationStyleChange
        )
        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Help & about ----
        SettingsSectionHeader("Help & about")
        ListItem(
            leadingContent = { Icon(Icons.AutoMirrored.Filled.Help, contentDescription = null) },
            headlineContent = { Text("Help") },
            supportingContent = { Text("PC doesn't see the phone, nothing types, wrong characters") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onOpenHelp)
        )
        ListItem(
            leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
            headlineContent = { Text("About") },
            supportingContent = { Text("Version, privacy policy") },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onOpenAbout)
        )
    }
}

private val SPEED_RANGE = 0.2f..3.0f
