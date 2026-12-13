package com.btpcremote.ui

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.BluetoothHidManager
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.ErrorKind
import com.btpcremote.ui.theme.ConnectedGreen
import com.btpcremote.ui.theme.ConnectingAmber
import com.btpcremote.ui.theme.DisconnectedGray

/**
 * The single "do the obvious thing" action for a connection state. The
 * status chip, the "not connected" bar and the empty state all use it, so
 * the same problem is always fixed the same way.
 */
sealed interface ConnectionFix {
    data object TurnOnBluetooth : ConnectionFix
    data object TurnOnRemote : ConnectionFix
    data class ShowHelp(val kind: ErrorKind) : ConnectionFix
    data class Connect(val device: BluetoothDevice) : ConnectionFix
    data object OpenDevices : ConnectionFix
}

/**
 * Picks the fix for [state]. Unregistered is split by cause: the user turned
 * the remote off, the phone's Bluetooth is off, or the service is starting.
 */
fun connectionFix(state: ConnectionState, remoteEnabled: Boolean, bluetoothOff: Boolean): ConnectionFix =
    when (state) {
        is ConnectionState.Unregistered -> when {
            !remoteEnabled -> ConnectionFix.TurnOnRemote
            bluetoothOff -> ConnectionFix.TurnOnBluetooth
            else -> ConnectionFix.OpenDevices
        }
        is ConnectionState.Error -> when (state.kind) {
            ErrorKind.BLUETOOTH_OFF -> ConnectionFix.TurnOnBluetooth
            ErrorKind.CONNECTION_LOST ->
                state.device?.let { ConnectionFix.Connect(it) } ?: ConnectionFix.OpenDevices
            ErrorKind.SERVICE_STUCK, ErrorKind.NOT_SUPPORTED, ErrorKind.NO_BLUETOOTH ->
                ConnectionFix.ShowHelp(state.kind)
            // The permission banner under the top bar is the fix; Devices
            // explains nothing more, but it's still a sensible place to land.
            ErrorKind.NO_PERMISSION -> ConnectionFix.OpenDevices
        }
        else -> ConnectionFix.OpenDevices
    }

fun ConnectionFix.buttonLabel(): String = when (this) {
    ConnectionFix.TurnOnBluetooth -> "Turn on Bluetooth"
    ConnectionFix.TurnOnRemote -> "Turn on"
    is ConnectionFix.ShowHelp -> "What can I do?"
    is ConnectionFix.Connect -> "Connect"
    ConnectionFix.OpenDevices -> "Devices"
}

/** Short label for the top-bar chip; the full message shows in the bar / dialogs. */
fun chipLabel(state: ConnectionState, remoteEnabled: Boolean, bluetoothOff: Boolean): String = when (state) {
    is ConnectionState.Connected -> "Connected"
    is ConnectionState.Connecting -> "Connecting…"
    is ConnectionState.Reconnecting -> "Reconnecting…"
    is ConnectionState.Idle -> "Waiting for PC"
    is ConnectionState.Unregistered -> when {
        !remoteEnabled -> "Remote off"
        bluetoothOff -> BluetoothHidManager.BLUETOOTH_OFF_MESSAGE
        else -> "Starting…"
    }
    is ConnectionState.Error -> when (state.kind) {
        ErrorKind.BLUETOOTH_OFF -> BluetoothHidManager.BLUETOOTH_OFF_MESSAGE
        ErrorKind.NO_BLUETOOTH -> "No Bluetooth"
        ErrorKind.NO_PERMISSION -> "Permission needed"
        ErrorKind.NOT_SUPPORTED -> "Not supported"
        ErrorKind.SERVICE_STUCK -> "Bluetooth stuck"
        ErrorKind.CONNECTION_LOST -> "Connection lost"
    }
}

/**
 * Renders exactly what [ConnectionState] says - never an independent
 * UI-held belief - and is tappable: [onClick] runs the state's
 * [ConnectionFix] (see AppScreen).
 */
@Composable
fun ConnectionStatusChip(
    state: ConnectionState,
    label: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val color = when (state) {
        is ConnectionState.Connected -> ConnectedGreen
        is ConnectionState.Connecting, is ConnectionState.Reconnecting -> ConnectingAmber
        is ConnectionState.Error -> MaterialTheme.colorScheme.error
        else -> DisconnectedGray
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .padding(end = 4.dp)
            // A real 48dp target (it was ~40dp tall).
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick)
            // TalkBack reads the new label when the connection changes.
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (isLargeFont()) {
            // At large font sizes the words took half the top bar and cut
            // the title to "BT ...". A Bluetooth icon in the state's colour
            // instead, its shape differing per state; TalkBack still reads
            // the words. Not-connected tabs also say it in words in their
            // "Not connected" bar.
            Icon(statusIcon(state), contentDescription = label, tint = color)
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .widthIn(max = 200.dp)
            )
        }
    }
}

private fun statusIcon(state: ConnectionState): ImageVector = when (state) {
    is ConnectionState.Connected -> Icons.Filled.BluetoothConnected
    is ConnectionState.Connecting, is ConnectionState.Reconnecting -> Icons.Filled.BluetoothSearching
    is ConnectionState.Error -> Icons.Filled.BluetoothDisabled
    else -> Icons.Filled.Bluetooth
}

/** Explains the errors no button can fix. */
@Composable
fun ConnectionHelpDialog(kind: ErrorKind, onDismiss: () -> Unit, onMoreHelp: () -> Unit) {
    val (title, body) = when (kind) {
        ErrorKind.SERVICE_STUCK ->
            "Bluetooth keyboard service is stuck" to
                "This is a known problem on some phones, seen on Samsung: after Bluetooth is " +
                "turned off and on, the phone's own Bluetooth keyboard service stops responding.\n\n" +
                "No app can reset it from inside, and turning Bluetooth off and on again doesn't " +
                "help. Restarting the phone does: after the restart, open this app and it " +
                "reconnects."
        ErrorKind.NOT_SUPPORTED ->
            "This phone can't act as a keyboard" to
                "This phone doesn't support acting as a Bluetooth keyboard. Its maker left out " +
                "the Bluetooth feature the app needs (the \"HID Device\" profile), and no app " +
                "setting can turn it on."
        ErrorKind.NO_BLUETOOTH ->
            "No Bluetooth" to "This device has no Bluetooth, so it can't connect to a PC."
        else -> "Connection problem" to "Open Devices to check the connection."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        dismissButton = { TextButton(onClick = onMoreHelp) { Text("More help") } }
    )
}

/**
 * Shown on the control tabs when no PC has ever been connected, instead of a
 * bare touchpad reading "Waiting for PC". If something blocks connecting
 * (Bluetooth off, remote off, …), that problem and its fix come first.
 */
@Composable
fun ConnectToComputerEmptyState(
    problem: String?,
    fix: ConnectionFix,
    onFix: () -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Surface (opaque, consumes touches) over the tab underneath.
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Filled.Computer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp)
            )
            Text(
                "Connect to a computer",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                "Your phone becomes a Bluetooth keyboard and mouse for your PC. " +
                    "Nothing to install on the PC.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            if (problem != null && fix != ConnectionFix.OpenDevices) {
                Text(
                    problem,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onFix) { Text(fix.buttonLabel()) }
            } else {
                Button(onClick = onOpenDevices) { Text("Choose or pair a PC") }
            }
        }
    }
}

/** One-line "you're not connected" bar above the control tabs, with its fix. */
@Composable
fun NotConnectedBar(text: String, actionLabel: String, onAction: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

fun isBluetoothOff(context: Context): Boolean = try {
    val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    adapter != null && !adapter.isEnabled
} catch (e: SecurityException) {
    false
}
