package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.SystemControlCodes
import com.btpcremote.ui.components.SwitchListItem
import kotlinx.coroutines.launch

/**
 * System-level PC control. Windows-only per the project spec, and every
 * action here is a plain HID keystroke or key combo - nothing network-based.
 *
 * - **Open** (instant): Show desktop (Win+D), File Explorer (Win+E),
 *   Settings (Win+I), Run (Win+R), Screenshot (Win+Shift+S, snipping
 *   overlay) and Task Manager (Ctrl+Shift+Esc). The Win+ ones are shell
 *   hotkeys, so they're sent paced (see [HidBridge.pressKeyComboPaced]).
 * - **Lock** (Win+L) and **Sleep** (HID System Control usage over
 *   [com.btpcremote.hid.HidReportDescriptor.ID_SYSTEM]; Windows' HID input
 *   driver does act on System Sleep) are instant and harmless.
 * - **Switch user, Sign out, Hibernate, Restart, Shut down** ask first: they
 *   can lose unsaved work on the PC. All five look the same; the icon and
 *   text tell them apart (no red on one only). Sign out, Hibernate, Restart
 *   and Shut down drive Windows' Power User menu (Win+X -> U -> I/H/R/U, see
 *   [com.btpcremote.ui.AppViewModel.sendShutdown]): Windows' HID driver never
 *   implements System Cold/Warm Restart, and System Power Down replays the
 *   PC's power-button setting (often "Sleep"). Switch user goes through the
 *   Ctrl+Alt+Del screen ([com.btpcremote.ui.AppViewModel.sendSwitchUser]).
 *   The menu letters are the English ones; the ⓘ dialog says so.
 */
@Composable
fun SystemControlScreen(
    jigglerEnabled: Boolean,
    onJigglerEnabledChange: (Boolean) -> Unit,
    onShutdown: () -> Unit,
    onRestart: () -> Unit,
    onSignOut: () -> Unit,
    onHibernate: () -> Unit,
    onSwitchUser: () -> Unit,
    // A multi-step sequence is still sending (see AppViewModel.systemSequenceRunning):
    // every button waits, so nothing lands in the middle of it.
    busy: Boolean
) {
    var pendingAction by remember { mutableStateOf<PendingAction?>(null) }
    var showInfo by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // A shell hotkey (Win+...), paced so Windows' hotkey hook registers it.
    fun hotkey(modifiers: Byte, key: Byte) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { HidBridge.pressKeyComboPaced(modifiers, key) }
    }
    fun winPlus(letter: Char) = hotkey(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter(letter - 'a'))

    val openActions = listOf(
        SystemAction("Show desktop", Icons.Filled.DesktopWindows) { winPlus('d') },
        SystemAction("File Explorer", Icons.Filled.Folder) { winPlus('e') },
        SystemAction("Settings", Icons.Filled.Settings) { winPlus('i') },
        SystemAction("Run", Icons.Filled.Terminal) { winPlus('r') },
        SystemAction("Screenshot", Icons.Filled.PhotoCamera) {
            // Win+Shift+S opens Windows' snipping overlay, so the user sees
            // it worked. Win+PrtScn saved silently, which read as "nothing
            // happened".
            hotkey(
                (HidKeyCodes.MOD_LEFT_GUI.toInt() or HidKeyCodes.MOD_LEFT_SHIFT.toInt()).toByte(),
                HidKeyCodes.letter('s' - 'a')
            )
        },
        SystemAction("Task Manager", Icons.Filled.Memory) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            HidBridge.pressKeyCombo(
                (HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_SHIFT.toInt()).toByte(),
                HidKeyCodes.KEY_ESCAPE
            )
        }
    )
    val sessionActions = listOf(
        SystemAction("Lock", Icons.Filled.Lock) { winPlus('l') },
        SystemAction("Switch user", Icons.Filled.SwitchAccount) { pendingAction = PendingAction.SWITCH_USER },
        SystemAction("Sign out", Icons.Filled.Logout) { pendingAction = PendingAction.SIGN_OUT }
    )
    val powerActions = listOf(
        SystemAction("Sleep", Icons.Filled.Bedtime) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            HidBridge.pressSystemControl(SystemControlCodes.SLEEP)
        },
        SystemAction("Hibernate", Icons.Filled.AcUnit) { pendingAction = PendingAction.HIBERNATE },
        SystemAction("Restart", Icons.Filled.RestartAlt) { pendingAction = PendingAction.RESTART },
        SystemAction("Shut down", Icons.Filled.PowerSettingsNew) { pendingAction = PendingAction.SHUTDOWN }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Keep PC awake: works on Windows, macOS and Linux (it's only a mouse
        // nudge), so it sits above, and apart from, the Windows-only groups.
        // Runs in the service; the notification's Stop button turns it off
        // there and this switch follows the same state.
        Text("Keep PC awake", style = MaterialTheme.typography.titleMedium)
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            SwitchListItem(
                title = "Jiggler",
                description = "Nudges the mouse every few seconds to keep the PC from sleeping. " +
                    "Works on any PC.",
                checked = jigglerEnabled,
                onCheckedChange = onJigglerEnabledChange
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Just the essential label on screen; the how-it-works details live
        // behind the info button so the page isn't a wall of text.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Windows only",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Outlined.Info, contentDescription = "About these controls")
            }
        }

        GroupLabel("Open")
        ActionGrid(openActions, tonal = true, enabled = !busy)

        GroupLabel("Session")
        ActionGrid(sessionActions, tonal = false, enabled = !busy)

        GroupLabel("Power")
        ActionGrid(powerActions, tonal = false, enabled = !busy)
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("About these controls") },
            text = {
                // Scrolls: at large font sizes it's taller than the screen.
                Text(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    text = "These work on Windows PCs only.\n\n" +
                        "Screenshot opens Windows' snipping tool: drag to pick an area, " +
                        "and the capture is copied to the PC's clipboard.\n\n" +
                        "Sign out, Hibernate, Restart and Shut down pick from Windows' " +
                        "power menu (Win+X) by letter. The letters are the English ones: " +
                        "if Windows on the PC is set to another display language, they " +
                        "may pick a different entry or nothing.\n\n" +
                        "Hibernate only works if it's in the PC's power menu: hibernation " +
                        "turned on, and \"Hibernate\" ticked under Control Panel > Power " +
                        "Options > Choose what the power buttons do. Many PCs have it off.\n\n" +
                        "Switch user picks the second entry of the Ctrl+Alt+Del screen. " +
                        "If the PC's admin has turned switching users off, that entry " +
                        "is Sign out instead, which closes all apps.\n\n" +
                        "If a menu, dialog or full-screen app has keyboard focus on the " +
                        "PC, close it first."
                )
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("OK") } }
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(action.question) },
            text = { Text(action.explanation) },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        when (action) {
                            PendingAction.SWITCH_USER -> onSwitchUser()
                            PendingAction.SIGN_OUT -> onSignOut()
                            PendingAction.HIBERNATE -> onHibernate()
                            PendingAction.RESTART -> onRestart()
                            PendingAction.SHUTDOWN -> onShutdown()
                        }
                        pendingAction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(action.verb) }
            },
            dismissButton = {
                TextButton(onClick = { pendingAction = null }) { Text("Cancel") }
            }
        )
    }
}

private enum class PendingAction(val verb: String, val question: String, val explanation: String) {
    SWITCH_USER(
        "Switch user", "Switch user on the PC?",
        "Opens the PC's sign-in screen for another account; your apps stay open. " +
            "If switching users is turned off on the PC, this signs out instead and " +
            "closes all apps."
    ),
    SIGN_OUT(
        "Sign out", "Sign out of the PC?",
        "This closes all apps on the PC. Save anything unsaved there first."
    ),
    HIBERNATE(
        "Hibernate", "Hibernate the PC?",
        "Saves what's open and turns the PC off. Only works if Hibernate is in " +
            "the PC's power menu (see ⓘ); if not, nothing happens."
    ),
    RESTART(
        "Restart", "Restart the PC?",
        "This will restart the connected PC now. Save anything unsaved there first."
    ),
    SHUTDOWN(
        "Shut down", "Shut down the PC?",
        "This will shut down the connected PC now. Save anything unsaved there first."
    )
}

private class SystemAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() }
    )
}

/**
 * Two buttons per row; an odd last one keeps half the width so the grid
 * lines up. From 1.5x font size it's one per row: two columns broke labels
 * mid-word ("Hibern/ate", "Manag/er") at 2x. [tonal]: the quick "open
 * something" group is filled tonal; the session and power groups are
 * outlined, all alike.
 */
@Composable
private fun ActionGrid(actions: List<SystemAction>, tonal: Boolean, enabled: Boolean) {
    val perRow = if (LocalDensity.current.fontScale >= 1.5f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    ActionButton(action, tonal, enabled, Modifier.weight(1f))
                }
                if (row.size < perRow) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Icon + label, so every action reads by symbol as well as text. Labels may wrap at large font sizes. */
@Composable
private fun ActionButton(action: SystemAction, tonal: Boolean, enabled: Boolean, modifier: Modifier) {
    val content: @Composable () -> Unit = {
        Icon(action.icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
        Text(action.label, textAlign = TextAlign.Center)
    }
    if (tonal) {
        FilledTonalButton(onClick = action.onClick, enabled = enabled, modifier = modifier) { content() }
    } else {
        OutlinedButton(onClick = action.onClick, enabled = enabled, modifier = modifier) { content() }
    }
}
