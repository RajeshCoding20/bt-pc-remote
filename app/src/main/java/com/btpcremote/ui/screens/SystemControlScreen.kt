package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.SystemControlCodes

/**
 * System-level PC control. Windows-only per the project spec, and every
 * action here is a plain HID keystroke or key combo - nothing network-based.
 * - Lock is a real keystroke (Win+L).
 * - Sleep is a USB HID System Control usage (Generic Desktop page 0x01) over
 *   [com.btpcremote.hid.HidReportDescriptor.ID_SYSTEM] - Windows'
 *   HID input driver does act on System Sleep, so this one usage code alone
 *   is enough.
 * - Task Manager (Ctrl+Shift+Esc) and Screenshot (Win+PrtScn) are single
 *   instant key combos, same shape as Lock.
 * - Sign Out, Restart, and Shutdown all drive Windows' Power User menu
 *   (Win+X -> U -> I/R/U - see [AppViewModel.sendSignOut]/[AppViewModel.sendRestart]/
 *   [AppViewModel.sendShutdown]) rather than the HID System Control
 *   collection: Windows' HID driver never implements System Cold/Warm
 *   Restart at all, and System Power Down just replays the PC's configured
 *   physical-power-button action (often "Sleep", not "Shut down") rather
 *   than actually shutting down - both were silently unreliable/no-ops in
 *   testing. The Power User menu path works regardless of Power Options
 *   config.
 *
 * Sign Out/Restart/Shutdown are also destructive and hard to undo - unlike
 * the rest, they get their own full-width row, escalating warning color, and
 * a confirmation dialog first; an accidental tap here can lose unsaved work
 * on the PC.
 */
@Composable
fun SystemControlScreen(onShutdown: () -> Unit, onRestart: () -> Unit, onSignOut: () -> Unit) {
    var pendingAction by remember { mutableStateOf<PendingAction?>(null) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    fun fireInstant(action: () -> Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        action()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Windows only. Sign Out/Restart/Shutdown use Windows' Power User " +
                "menu (Win+X) shortcut, so a menu, dialog, or full-screen app " +
                "with keyboard focus on the PC may need to be closed first.",
            style = MaterialTheme.typography.bodyLarge
        )

        // Routine, non-destructive utilities - paired up two-per-row so this
        // group doesn't sprawl the way one-button-per-row would.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconLabelButton(
                label = "Lock",
                icon = Icons.Filled.Lock,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    // Paced like Screenshot below: Win+L is a system hotkey
                    // that needs a real gap between press and release.
                    scope.launch {
                        HidBridge.pressKeyComboPaced(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('l' - 'a'))
                    }
                }
            )
            IconLabelButton(
                label = "Sleep",
                icon = Icons.Filled.Bedtime,
                modifier = Modifier.weight(1f),
                onClick = { fireInstant { HidBridge.pressSystemControl(SystemControlCodes.SLEEP) } }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconLabelButton(
                label = "Task Manager",
                icon = Icons.Filled.Memory,
                modifier = Modifier.weight(1f),
                onClick = {
                    fireInstant {
                        val modifiers = (HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_SHIFT.toInt()).toByte()
                        HidBridge.pressKeyCombo(modifiers, HidKeyCodes.KEY_ESCAPE)
                    }
                }
            )
            IconLabelButton(
                label = "Screenshot",
                icon = Icons.Filled.PhotoCamera,
                modifier = Modifier.weight(1f),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    // Paced, not fireInstant/pressKeyCombo: a global hotkey hook
                    // like Win+PrtScn needs the press and release reports to
                    // arrive with a small real gap between them to register
                    // reliably - see HidBridge.pressKeyComboPaced's kdoc.
                    scope.launch {
                        HidBridge.pressKeyComboPaced(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.KEY_PRINT_SCREEN)
                    }
                }
            )
        }

        HorizontalDivider()

        // Destructive/hard-to-undo actions - each gets its own full-width row
        // and a confirmation dialog, escalating in color with how disruptive
        // it is: Sign Out (closes your session) < Restart < Shutdown.
        IconLabelButton(
            label = "Sign Out",
            icon = Icons.Filled.Logout,
            modifier = Modifier.fillMaxWidth(),
            outlined = true,
            onClick = { pendingAction = PendingAction.SIGN_OUT }
        )
        IconLabelButton(
            label = "Restart",
            icon = Icons.Filled.RestartAlt,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            onClick = { pendingAction = PendingAction.RESTART }
        )
        IconLabelButton(
            label = "Shutdown",
            icon = Icons.Filled.PowerSettingsNew,
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            onClick = { pendingAction = PendingAction.SHUTDOWN }
        )
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("${action.verb} the PC?") },
            text = {
                Text("This will ${action.verb.lowercase()} the connected PC now. Close anything unsaved there first.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        when (action) {
                            PendingAction.SHUTDOWN -> onShutdown()
                            PendingAction.RESTART -> onRestart()
                            PendingAction.SIGN_OUT -> onSignOut()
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

private enum class PendingAction(val verb: String) {
    SIGN_OUT("Sign out"),
    RESTART("Restart"),
    SHUTDOWN("Shut down")
}

/** An icon+label button - used throughout this screen so every action reads by symbol, not just text. */
@Composable
private fun IconLabelButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    // Must be paired with containerColor: buttonColors() otherwise keeps
    // onPrimary (white), which was unreadable on the light-pink errorContainer.
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    onClick: () -> Unit
) {
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
        Text(label)
    }
    if (outlined) {
        OutlinedButton(onClick = onClick, modifier = modifier) { content() }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
        ) { content() }
    }
}
