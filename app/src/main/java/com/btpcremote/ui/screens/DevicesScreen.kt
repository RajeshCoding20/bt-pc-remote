package com.btpcremote.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.deviceOrNull
import com.btpcremote.ui.components.SettingsSectionHeader
import com.btpcremote.ui.components.SwitchListItem

/**
 * Everything about which PC the phone talks to, separate from Settings:
 * paired PCs (Connect / Disconnect / Forget), pairing a new PC, and the
 * Advanced on/off switch for the whole remote. Opened from the status chip,
 * the "not connected" bar / empty state, and Settings.
 *
 * Only computers are listed by default (by Bluetooth device class), plus the
 * PC this app last connected to whatever its class says - headphones and
 * speakers can never accept a keyboard connection, so a Connect button on
 * them was a dead end. Everything else sits behind "Show all devices".
 */
@Composable
fun DevicesScreen(
    connectionState: ConnectionState,
    bondedDevices: List<BluetoothDevice>,
    lastConnectedAddress: String?,
    remoteEnabled: Boolean,
    onConnect: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onForget: (BluetoothDevice) -> Unit,
    onRefresh: () -> Unit,
    onPairNew: () -> Unit,
    batteryUnrestricted: Boolean,
    onOpenBatterySettings: () -> Unit,
    onOpenBatteryGuide: () -> Unit,
    onRemoteEnabledChange: (Boolean) -> Unit
) {
    // Pairing happens outside the app (Android's Bluetooth settings or the
    // PC's "Add a device"), so re-read the bonded list each time this opens.
    LaunchedEffect(Unit) { onRefresh() }

    val context = LocalContext.current
    var showAll by rememberSaveable { mutableStateOf(false) }
    var forgetTarget by remember { mutableStateOf<BluetoothDevice?>(null) }

    val (computers, others) = bondedDevices.partition {
        it.address == lastConnectedAddress || it.isComputer()
    }
    val activeAddress = connectionState.deviceOrNull()?.address

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionHeader("Your PCs")
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh paired devices")
            }
        }

        if (computers.isEmpty()) {
            Text(
                "No PCs paired yet. Tap \"Pair a new PC\" below.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        computers.forEach { device ->
            DeviceRow(
                device = device,
                isComputer = true,
                status = deviceStatus(device, connectionState, lastConnectedAddress),
                isActive = device.address == activeAddress,
                onConnect = { onConnect(device) },
                onDisconnect = onDisconnect,
                onForget = { forgetTarget = device }
            )
        }

        if (others.isNotEmpty()) {
            TextButton(
                onClick = { showAll = !showAll },
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(if (showAll) "Hide other devices" else "Show all devices (${others.size} more)")
            }
            if (showAll) {
                Text(
                    "These aren't computers (headphones, speakers, …). They normally can't " +
                        "be controlled as a keyboard and mouse.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                others.forEach { device ->
                    DeviceRow(
                        device = device,
                        isComputer = false,
                        status = deviceStatus(device, connectionState, lastConnectedAddress),
                        isActive = device.address == activeAddress,
                        onConnect = { onConnect(device) },
                        onDisconnect = onDisconnect,
                        onForget = { forgetTarget = device }
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        SettingsSectionHeader("Pair a new PC")
        Text(
            "Step by step: make this phone visible, pick it on the PC, confirm the number.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        FilledTonalButton(onClick = onPairNew, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Pair a new PC")
        }

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
        SettingsSectionHeader("Advanced")
        // Battery optimization: the usual cause of "disconnects overnight" on
        // Samsung / Xiaomi / OnePlus. Re-checked on every app resume.
        ListItem(
            headlineContent = { Text("Battery") },
            supportingContent = {
                Text(
                    if (batteryUnrestricted) {
                        "Unrestricted: the connection can stay up in the background."
                    } else {
                        "Restricted: your phone may close the connection to save battery. " +
                            "Tap to open the app's settings, then Battery → Unrestricted."
                    }
                )
            },
            trailingContent = {
                TextButton(onClick = onOpenBatteryGuide) { Text("Guide") }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClick = onOpenBatterySettings)
        )
        // Android lets only ONE app at a time hold the Bluetooth HID Device
        // registration; turning this off stops the foreground service so
        // another remote app can use it without uninstalling this one.
        SwitchListItem(
            title = "Use this phone as keyboard & mouse",
            description = "Turn off only if you want another remote app to use Bluetooth " +
                "keyboard mode. Only one app can use it at a time.",
            checked = remoteEnabled,
            onCheckedChange = onRemoteEnabledChange
        )
    }

    forgetTarget?.let { device ->
        val name = device.displayName()
        AlertDialog(
            onDismissRequest = { forgetTarget = null },
            title = { Text("Forget $name?") },
            text = {
                Text(
                    "The app disconnects and stops reconnecting to it.\n\n" +
                        "To unpair it completely, Android's Bluetooth settings open next: tap the " +
                        "gear next to $name and choose Unpair. Also remove the phone in the " +
                        "PC's Bluetooth settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    forgetTarget = null
                    onForget(device)
                    try {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    } catch (e: ActivityNotFoundException) {
                        // No Bluetooth settings screen (unusual builds) - the
                        // app-side forget above has still happened.
                    }
                }) { Text("Forget") }
            },
            dismissButton = {
                TextButton(onClick = { forgetTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@SuppressLint("MissingPermission")
private fun BluetoothDevice.isComputer(): Boolean = try {
    bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.COMPUTER
} catch (e: SecurityException) {
    // Can't tell without the permission - keep it visible rather than hide a PC.
    true
}

@SuppressLint("MissingPermission")
internal fun BluetoothDevice.displayName(): String = try {
    name ?: address
} catch (e: SecurityException) {
    address
}

private fun deviceStatus(
    device: BluetoothDevice,
    state: ConnectionState,
    lastConnectedAddress: String?
): String? {
    if (state.deviceOrNull()?.address == device.address) {
        return when (state) {
            is ConnectionState.Connected -> "Connected"
            is ConnectionState.Connecting -> "Connecting…"
            is ConnectionState.Reconnecting -> "Reconnecting…"
            else -> null
        }
    }
    return if (device.address == lastConnectedAddress) "Last used" else null
}

@Composable
private fun DeviceRow(
    device: BluetoothDevice,
    isComputer: Boolean,
    status: String?,
    isActive: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onForget: () -> Unit
) {
    val name = device.displayName()
    ListItem(
        leadingContent = {
            Icon(
                if (isComputer) Icons.Filled.Computer else Icons.Filled.Bluetooth,
                contentDescription = null
            )
        },
        headlineContent = { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        // Actions sit on their own line under the name rather than in the
        // trailing slot: at large font sizes the trailing buttons squeezed
        // the name to "RAJE…" and broke "Connected" mid-word.
        supportingContent = {
            Column {
                status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // The connected (or connecting / retrying) device offers
                    // Disconnect instead - which also stops auto-reconnect to it.
                    if (isActive) {
                        TextButton(onClick = onDisconnect, contentPadding = ROW_BUTTON_PADDING) {
                            Text("Disconnect")
                        }
                    } else {
                        TextButton(onClick = onConnect, contentPadding = ROW_BUTTON_PADDING) {
                            Text("Connect")
                        }
                    }
                    TextButton(
                        onClick = onForget,
                        contentPadding = ROW_BUTTON_PADDING,
                        modifier = Modifier.semantics { contentDescription = "Forget $name" }
                    ) {
                        Text("Forget")
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}


// Small start padding so the first button's label lines up with the text above.
private val ROW_BUTTON_PADDING = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
