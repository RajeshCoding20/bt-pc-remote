package com.btpcremote.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.BtPermissions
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
 * in five sections: Connection, Touchpad & mouse, Send Text: typing,
 * Send Text: while sending, Appearance. Sub-settings that only apply while a
 * switch is on (intervals, pause length, scroll amount) sit indented under it
 * and only appear when it's on.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    bondedDevices: List<BluetoothDevice>,
    onMouseSpeedChange: (Float) -> Unit,
    onScrollSpeedChange: (Float) -> Unit,
    onConnectToDevice: (BluetoothDevice) -> Unit,
    onRefreshDevices: () -> Unit,
    onRemoteEnabledChange: (Boolean) -> Unit,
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
    // Pairing happens outside the app (Android's Bluetooth settings or the
    // PC's "Add a device"), so re-read the bonded list each time this tab opens.
    LaunchedEffect(Unit) { onRefreshDevices() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        // ---- Connection ----
        SettingsSectionHeader("Connection")
        // Android lets only ONE app at a time hold the Bluetooth HID Device
        // registration; this stops the foreground service so another HID app
        // can use it without uninstalling this one.
        SwitchListItem(
            title = "Remote enabled",
            description = "Turn off to release this phone's Bluetooth keyboard/mouse connection " +
                "so another PC remote app can use it. Only one app can hold it at a time.",
            checked = settings.remoteEnabled,
            onCheckedChange = onRemoteEnabledChange
        )
        PairedDevicesSection(
            bondedDevices = bondedDevices,
            lastConnectedAddress = settings.lastConnectedDeviceAddress,
            onConnectToDevice = onConnectToDevice,
            onRefreshDevices = onRefreshDevices
        )
        PairNewDeviceSection()

        HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

        // ---- Touchpad & mouse ----
        SettingsSectionHeader("Touchpad & mouse")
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

/**
 * Registering the HID Device profile does NOT make this phone show up in the
 * PC's "Add a device" scan - Android phones aren't discoverable by default.
 * This fires [BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE] (system consent
 * dialog) to make it visible for [DISCOVERABLE_DURATION_SECONDS].
 *
 * The PC's scan list shows the phone's own Bluetooth name, not "BT PC Remote".
 * That name is deliberately NOT read and displayed here: it often defaults to
 * "<Owner's name>'s <model>", and a screenshot of Settings shouldn't leak it.
 */
@SuppressLint("MissingPermission")
@Composable
private fun PairNewDeviceSection() {
    var discoverableSecondsLeft by remember { mutableStateOf<Int?>(null) }
    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // For ACTION_REQUEST_DISCOVERABLE, resultCode IS the granted duration in
        // seconds when the user accepts, or RESULT_CANCELED if they declined.
        discoverableSecondsLeft =
            result.resultCode.takeIf { it != Activity.RESULT_CANCELED }
    }
    val context = LocalContext.current
    var advertiseDenied by remember { mutableStateOf(false) }

    fun launchDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(
            BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,
            DISCOVERABLE_DURATION_SECONDS
        )
        try {
            discoverableLauncher.launch(intent)
        } catch (e: SecurityException) {
            advertiseDenied = true
        } catch (e: ActivityNotFoundException) {
            advertiseDenied = false
        }
    }

    // ACTION_REQUEST_DISCOVERABLE requires BLUETOOTH_ADVERTISE on API 31+;
    // ask for it first instead of firing the intent without it.
    val advertisePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        advertiseDenied = !granted
        if (granted) launchDiscoverable()
    }

    Column {
        ListItem(
            headlineContent = { Text("Pair a new PC") },
            supportingContent = {
                Text(
                    "Makes this phone visible for 2 minutes. On the PC, open \"Add a device\" " +
                        "and pick your phone's own Bluetooth name (not \"BT PC Remote\")."
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
        FilledTonalButton(
            onClick = {
                if (BtPermissions.hasAdvertise(context)) {
                    launchDiscoverable()
                } else {
                    advertisePermissionLauncher.launch(Manifest.permission.BLUETOOTH_ADVERTISE)
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text("Make phone discoverable")
        }
        if (advertiseDenied) {
            Text(
                "Pairing needs the \"Nearby devices\" permission - allow it in this app's system settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        discoverableSecondsLeft?.let { seconds ->
            Text(
                "Discoverable for $seconds seconds - open \"Add a device\" on the PC now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

private const val DISCOVERABLE_DURATION_SECONDS = 120

@Composable
private fun PairedDevicesSection(
    bondedDevices: List<BluetoothDevice>,
    lastConnectedAddress: String?,
    onConnectToDevice: (BluetoothDevice) -> Unit,
    onRefreshDevices: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Paired devices",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconButton(onClick = onRefreshDevices) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh paired devices")
            }
        }

        if (bondedDevices.isEmpty()) {
            Text(
                "No paired Bluetooth devices found. Pair with a PC first (below, or in " +
                    "Android's Bluetooth settings), then refresh.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        } else {
            bondedDevices.forEach { device ->
                PairedDeviceRow(
                    device = device,
                    isLastConnected = device.address == lastConnectedAddress,
                    onConnect = { onConnectToDevice(device) }
                )
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun PairedDeviceRow(
    device: BluetoothDevice,
    isLastConnected: Boolean,
    onConnect: () -> Unit
) {
    val name = try {
        device.name ?: device.address
    } catch (e: SecurityException) {
        device.address
    }

    ListItem(
        leadingContent = { Icon(Icons.Filled.Computer, contentDescription = null) },
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = if (isLastConnected) {
            { Text("Last connected", color = MaterialTheme.colorScheme.primary) }
        } else null,
        // TextButton (not a filled Button) keeps the trailing slot narrow, so
        // "Connect" stays on one line even at the largest font size.
        trailingContent = {
            TextButton(onClick = onConnect) { Text("Connect", maxLines = 1) }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}
