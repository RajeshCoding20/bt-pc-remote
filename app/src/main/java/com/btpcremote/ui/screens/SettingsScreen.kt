package com.btpcremote.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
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
import com.btpcremote.data.EraseMode
import com.btpcremote.data.NavigationStyle
import com.btpcremote.ui.components.ChoiceListItem
import com.btpcremote.ui.components.DependentSettings
import com.btpcremote.ui.components.SettingsSectionHeader
import com.btpcremote.ui.components.SliderListItem
import com.btpcremote.ui.components.StepperListItem
import com.btpcremote.ui.components.SwitchListItem

/**
 * Settings, laid out as Material 3 list rows (see ui/components/SettingRows.kt)
 * in five sections: Connection (a link to the Devices screen), Touchpad & mouse, Send Text: typing,
 * Send Text: while sending, Appearance. Sub-settings that only apply while a
 * switch is on (intervals, pause length, scroll amount) sit indented under it
 * and only appear when it's on.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onOpenDevices: () -> Unit,
    onKeyboardLayoutChange: (String) -> Unit,
    onMouseSpeedChange: (Float) -> Unit,
    onScrollSpeedChange: (Float) -> Unit,
    onReverseScrollChange: (Boolean) -> Unit,
    onNavigationStyleChange: (NavigationStyle) -> Unit,
    onAutoClearAfterSendChange: (Boolean) -> Unit,
    onAutoClearSendIntervalChange: (Int) -> Unit,
    onJigglerIntervalSecondsChange: (Int) -> Unit,
    onEraseModeChange: (EraseMode) -> Unit,
    onPauseOnSpaceEnabledChange: (Boolean) -> Unit,
    onPauseOnSpaceSecondsChange: (Int) -> Unit,
    onAutoScrollWhileSendingEnabledChange: (Boolean) -> Unit,
    onAutoScrollFrequencyChange: (Int) -> Unit,
    onAutoScrollAmountChange: (Int) -> Unit,
    onCodeEditorModeChange: (Boolean) -> Unit,
    onNewlineAsShiftEnterChange: (Boolean) -> Unit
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
        StepperListItem(
            title = "Jiggler interval",
            description = "Seconds between mouse nudges",
            value = settings.jigglerIntervalSeconds,
            range = 5..300,
            onValueChange = onJigglerIntervalSecondsChange
        )

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Send Text: typing ----
        SettingsSectionHeader("Send Text: typing")
        ChoiceListItem(
            title = "Erase mode",
            description = "What Send does to existing text before typing the new text",
            options = listOf(
                EraseMode.OFF to "Off",
                EraseMode.ERASE_TO_END to "Erase to end",
                EraseMode.INSERT_OVERWRITE to "Overwrite"
            ),
            selected = settings.eraseMode,
            onSelect = onEraseModeChange
        )
        SwitchListItem(
            title = "Line breaks as Shift+Enter",
            description = "For chat apps (ChatGPT, WhatsApp Web, Teams), so a new line doesn't send the message",
            checked = settings.newlineAsShiftEnter,
            onCheckedChange = onNewlineAsShiftEnterChange
        )
        SwitchListItem(
            title = "Code editor mode",
            description = "Undo the editor's auto-indent after each new line and its auto-inserted closing " +
                "bracket. Only for editors like VS Code - elsewhere it deletes real text.",
            checked = settings.codeEditorMode,
            onCheckedChange = onCodeEditorModeChange
        )

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Send Text: while sending ----
        SettingsSectionHeader("Send Text: while sending")
        SwitchListItem(
            title = "Auto-clear message box",
            description = "Clear the message box automatically after sending",
            checked = settings.autoClearAfterSend,
            onCheckedChange = onAutoClearAfterSendChange
        )
        DependentSettings(visible = settings.autoClearAfterSend) {
            StepperListItem(
                title = "Clear every N sends",
                value = settings.autoClearSendInterval,
                range = 1..20,
                onValueChange = onAutoClearSendIntervalChange
            )
        }
        SwitchListItem(
            title = "Pause on space",
            description = "Pause typing for a moment every time a space is sent",
            checked = settings.pauseOnSpaceEnabled,
            onCheckedChange = onPauseOnSpaceEnabledChange
        )
        DependentSettings(visible = settings.pauseOnSpaceEnabled) {
            StepperListItem(
                title = "Pause length (seconds)",
                value = settings.pauseOnSpaceSeconds,
                range = 1..10,
                onValueChange = onPauseOnSpaceSecondsChange
            )
        }
        SwitchListItem(
            title = "Auto-scroll while sending",
            description = "Scroll the PC's view down periodically while typing is in progress",
            checked = settings.autoScrollWhileSendingEnabled,
            onCheckedChange = onAutoScrollWhileSendingEnabledChange
        )
        DependentSettings(visible = settings.autoScrollWhileSendingEnabled) {
            StepperListItem(
                title = "Scroll every N characters",
                value = settings.autoScrollFrequency,
                range = 5..100,
                onValueChange = onAutoScrollFrequencyChange
            )
            StepperListItem(
                title = "Scroll amount",
                value = settings.autoScrollAmount,
                range = 1..10,
                onValueChange = onAutoScrollAmountChange
            )
        }

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Appearance ----
        SettingsSectionHeader("Appearance")
        ChoiceListItem(
            title = "Navigation style",
            options = listOf(
                NavigationStyle.TABS to "Tabs",
                NavigationStyle.HAMBURGER to "Menu"
            ),
            selected = settings.navigationStyle,
            onSelect = onNavigationStyleChange
        )
    }
}

private val SPEED_RANGE = 0.2f..3.0f
