package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.btpcremote.data.AppSettings
import com.btpcremote.data.EraseMode
import com.btpcremote.session.SendTiming
import com.btpcremote.ui.components.ChoiceListItem
import com.btpcremote.ui.components.DependentSettings
import com.btpcremote.ui.components.SettingsSectionHeader
import com.btpcremote.ui.components.StepperListItem
import com.btpcremote.ui.components.SwitchListItem

/** What the Send Text options sheet can change; AppScreen wires these to the view model. */
class SendTextOptionActions(
    val onSendCountdownChange: (Boolean) -> Unit,
    val onEraseModeChange: (EraseMode) -> Unit,
    val onNewlineAsShiftEnterChange: (Boolean) -> Unit,
    val onCodeEditorModeChange: (Boolean) -> Unit,
    val onAutoClearAfterSendChange: (Boolean) -> Unit,
    val onAutoClearSendIntervalChange: (Int) -> Unit,
    val onPauseOnSpaceEnabledChange: (Boolean) -> Unit,
    val onPauseOnSpaceSecondsChange: (Int) -> Unit,
    val onAutoScrollWhileSendingEnabledChange: (Boolean) -> Unit,
    val onAutoScrollFrequencyChange: (Int) -> Unit,
    val onAutoScrollAmountChange: (Int) -> Unit
)

/**
 * Send Text's options, opened from the tab itself (they used to sit in
 * Settings, two screens away from the box they change). Same rows and
 * same saved settings as before, plus the "Send in 3 s" countdown.
 * Sub-settings that only apply while a switch is on (pause length, scroll
 * interval and amount, clear interval) sit indented under it and only
 * appear when it's on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SendTextOptionsSheet(
    settings: AppSettings,
    actions: SendTextOptionActions,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            SettingsSectionHeader("Before typing")
            SwitchListItem(
                title = "Send in ${SendTiming.COUNTDOWN_SECONDS} s",
                description = "Wait ${SendTiming.COUNTDOWN_SECONDS} seconds after Send, so you can click " +
                    "into the right window on the PC",
                checked = settings.sendCountdown,
                onCheckedChange = actions.onSendCountdownChange
            )
            ChoiceListItem(
                title = "Erase mode",
                description = "What Send does to existing text before typing the new text",
                options = listOf(
                    EraseMode.OFF to "Off",
                    EraseMode.ERASE_TO_END to "Erase to end",
                    EraseMode.INSERT_OVERWRITE to "Overwrite"
                ),
                selected = settings.eraseMode,
                onSelect = actions.onEraseModeChange
            )

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            SettingsSectionHeader("Typing")
            SwitchListItem(
                title = "Line breaks as Shift+Enter",
                description = "For chat apps (ChatGPT, WhatsApp Web, Teams), so a new line doesn't send the message",
                checked = settings.newlineAsShiftEnter,
                onCheckedChange = actions.onNewlineAsShiftEnterChange
            )
            SwitchListItem(
                title = "Code editor mode",
                description = "Undo the editor's auto-indent after each new line and its auto-inserted closing " +
                    "bracket. Only for editors like VS Code - elsewhere it deletes real text.",
                checked = settings.codeEditorMode,
                onCheckedChange = actions.onCodeEditorModeChange
            )
            SwitchListItem(
                title = "Pause on space",
                description = "Pause typing for a moment every time a space is sent",
                checked = settings.pauseOnSpaceEnabled,
                onCheckedChange = actions.onPauseOnSpaceEnabledChange
            )
            DependentSettings(visible = settings.pauseOnSpaceEnabled) {
                StepperListItem(
                    title = "Pause length (seconds)",
                    value = settings.pauseOnSpaceSeconds,
                    range = 1..10,
                    onValueChange = actions.onPauseOnSpaceSecondsChange
                )
            }
            SwitchListItem(
                title = "Auto-scroll while sending",
                description = "Scroll the PC's view down periodically while typing is in progress",
                checked = settings.autoScrollWhileSendingEnabled,
                onCheckedChange = actions.onAutoScrollWhileSendingEnabledChange
            )
            DependentSettings(visible = settings.autoScrollWhileSendingEnabled) {
                StepperListItem(
                    title = "Scroll every N characters",
                    value = settings.autoScrollFrequency,
                    range = 5..100,
                    onValueChange = actions.onAutoScrollFrequencyChange
                )
                StepperListItem(
                    title = "Scroll amount",
                    value = settings.autoScrollAmount,
                    range = 1..10,
                    onValueChange = actions.onAutoScrollAmountChange
                )
            }

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            SettingsSectionHeader("After sending")
            SwitchListItem(
                title = "Auto-clear message box",
                description = "Clear the message box automatically after sending",
                checked = settings.autoClearAfterSend,
                onCheckedChange = actions.onAutoClearAfterSendChange
            )
            DependentSettings(visible = settings.autoClearAfterSend) {
                StepperListItem(
                    title = "Clear every N sends",
                    value = settings.autoClearSendInterval,
                    range = 1..20,
                    onValueChange = actions.onAutoClearSendIntervalChange
                )
            }
        }
    }
}
