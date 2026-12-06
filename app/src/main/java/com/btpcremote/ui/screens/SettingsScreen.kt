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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.btpcremote.BtPermissions
import com.btpcremote.data.AppSettings
import com.btpcremote.data.EraseMode
import com.btpcremote.data.NavigationStyle

/**
 * Organized into clearly labeled sections (Connection / Input & Control /
 * Send Text / Appearance) rather than one flat list of sliders and switches -
 * settings that belong together are grouped together, each under its own
 * icon+label header, the way a polished system settings screen reads.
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionHeader("Connection", Icons.Filled.Bluetooth)
        RemoteEnabledSection(
            enabled = settings.remoteEnabled,
            onEnabledChange = onRemoteEnabledChange
        )
        PairNewDeviceSection()
        PairedDevicesSection(
            bondedDevices = bondedDevices,
            lastConnectedAddress = settings.lastConnectedDeviceAddress,
            onConnectToDevice = onConnectToDevice,
            onRefreshDevices = onRefreshDevices
        )

        HorizontalDivider()

        SectionHeader("Input & Control", Icons.Filled.Tune)
        LabeledSlider(
            label = "Mouse speed",
            value = settings.mouseSpeed,
            onValueChange = onMouseSpeedChange
        )
        LabeledSlider(
            label = "Scroll speed",
            value = settings.scrollSpeed,
            onValueChange = onScrollSpeedChange
        )
        NumberStepperRow(
            label = "Jiggler interval (seconds)",
            value = settings.jigglerIntervalSeconds,
            range = 5..300,
            onValueChange = onJigglerIntervalSecondsChange
        )

        HorizontalDivider()

        SectionHeader("Send Text", Icons.Filled.Send)
        AutoClearSection(
            enabled = settings.autoClearAfterSend,
            interval = settings.autoClearSendInterval,
            onEnabledChange = onAutoClearAfterSendChange,
            onIntervalChange = onAutoClearSendIntervalChange
        )
        EraseModeSection(
            selected = settings.eraseMode,
            onSelect = onEraseModeChange
        )
        PauseOnSpaceSection(
            enabled = settings.pauseOnSpaceEnabled,
            seconds = settings.pauseOnSpaceSeconds,
            onEnabledChange = onPauseOnSpaceEnabledChange,
            onSecondsChange = onPauseOnSpaceSecondsChange
        )
        SwitchSettingRow(
            title = "Line breaks as Shift+Enter",
            description = "Use in chat apps (ChatGPT, WhatsApp Web, Teams) so a new line doesn't send the message",
            checked = settings.newlineAsShiftEnter,
            onCheckedChange = onNewlineAsShiftEnterChange
        )
        SwitchSettingRow(
            title = "Code editor mode",
            description = "Undo the editor's auto-indent after each new line and its auto-inserted closing " +
                "bracket. Only for editors like VS Code - elsewhere it deletes real text.",
            checked = settings.codeEditorMode,
            onCheckedChange = onCodeEditorModeChange
        )
        AutoScrollSection(
            enabled = settings.autoScrollWhileSendingEnabled,
            frequency = settings.autoScrollFrequency,
            amount = settings.autoScrollAmount,
            onEnabledChange = onAutoScrollWhileSendingEnabledChange,
            onFrequencyChange = onAutoScrollFrequencyChange,
            onAmountChange = onAutoScrollAmountChange
        )

        HorizontalDivider()

        SectionHeader("Appearance", Icons.Filled.Palette)
        NavigationStyleSection(
            selected = settings.navigationStyle,
            onSelect = onNavigationStyleChange
        )
    }
}

/** A section's icon+label header - the visual anchor each group of settings below it belongs to. */
@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * On/off switch for the HID foreground service itself, as opposed to a
 * per-feature toggle - this is the one thing that actually connects/
 * disconnects the phone as a Bluetooth HID device. Android allows
 * only ONE app at a time to hold the Bluetooth HID Device profile
 * registration system-wide, and this service holds it for as long as it's
 * running - which, without this switch, was forever once started, since
 * nothing else ever stopped it. Turning this off is the only way to free that
 * slot for another Bluetooth HID app (e.g. a Play Store PC remote) without
 * uninstalling this one.
 */
@Composable
private fun RemoteEnabledSection(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.padding(end = 16.dp)) {
            Text("Remote enabled", style = MaterialTheme.typography.titleSmall)
            Text(
                "Turn off to fully release this phone's Bluetooth HID connection - " +
                    "e.g. to let a different PC remote app use it instead. Only one " +
                    "app can hold it at a time.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Switch(checked = enabled, onCheckedChange = onEnabledChange)
    }
}

/**
 * Send Text: whether the message box clears itself after sending, and how
 * often - see [AppSettings.autoClearAfterSend]/[AppSettings.autoClearSendInterval].
 * An interval of 1 reads as "clear every time" ("once" per send); the
 * stepper only appears once the feature is switched on, since it's
 * meaningless otherwise.
 */
@Composable
private fun AutoClearSection(
    enabled: Boolean,
    interval: Int,
    onEnabledChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(end = 16.dp)) {
                Text("Auto-clear message box", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Clears the message box automatically after it's sent",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        if (enabled) {
            NumberStepperRow(
                label = "Clear every N send(s)",
                value = interval,
                range = 1..20,
                onValueChange = onIntervalChange
            )
        }
    }
}

/**
 * Send Text's erase-mode selector - see [EraseMode] for what each mode does.
 * Three mutually-exclusive chips (only one active at a time, including Off)
 * rather than a switch, since this is a "which one of three things" choice,
 * not an on/off toggle.
 */
@Composable
private fun EraseModeSection(selected: EraseMode, onSelect: (EraseMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Erase mode", style = MaterialTheme.typography.titleSmall)
        Text(
            "What Send does to existing text before typing the new text",
            style = MaterialTheme.typography.bodyMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == EraseMode.OFF,
                onClick = { onSelect(EraseMode.OFF) },
                label = { Text("Off") }
            )
            FilterChip(
                selected = selected == EraseMode.ERASE_TO_END,
                onClick = { onSelect(EraseMode.ERASE_TO_END) },
                label = { Text("Erase to end") }
            )
            FilterChip(
                selected = selected == EraseMode.INSERT_OVERWRITE,
                onClick = { onSelect(EraseMode.INSERT_OVERWRITE) },
                label = { Text("Insert/Overwrite") }
            )
        }
    }
}

/**
 * Send Text: pauses the auto-typing sequence for [seconds] every time it
 * encounters a space character - e.g. to give a slow-to-render UI time to
 * catch up mid-sentence. Off by default; the stepper only appears once
 * switched on, same pattern as [AutoClearSection]'s interval.
 */
@Composable
private fun PauseOnSpaceSection(
    enabled: Boolean,
    seconds: Int,
    onEnabledChange: (Boolean) -> Unit,
    onSecondsChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(end = 16.dp)) {
                Text("Pause on space", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Pauses typing for a moment every time a space is sent",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        if (enabled) {
            NumberStepperRow(
                label = "Pause length (seconds)",
                value = seconds,
                range = 1..10,
                onValueChange = onSecondsChange
            )
        }
    }
}

/**
 * Send Text: interleaves periodic scroll-down commands with typing while a
 * send is in progress, so the PC's view keeps pace with a long paste instead
 * of typing off the bottom of a fixed viewport. Off by default; both steppers
 * (how often, how far) only appear once switched on.
 */
@Composable
private fun AutoScrollSection(
    enabled: Boolean,
    frequency: Int,
    amount: Int,
    onEnabledChange: (Boolean) -> Unit,
    onFrequencyChange: (Int) -> Unit,
    onAmountChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(end = 16.dp)) {
                Text("Auto-scroll while sending", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Scrolls the PC's view down periodically while typing is in progress",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
        if (enabled) {
            NumberStepperRow(
                label = "Scroll every N character(s)",
                value = frequency,
                range = 5..100,
                onValueChange = onFrequencyChange
            )
            NumberStepperRow(
                label = "Scroll amount",
                value = amount,
                range = 1..10,
                onValueChange = onAmountChange
            )
        }
    }
}

/** Title + description + trailing switch - same layout as the other toggle rows on this screen. */
@Composable
private fun SwitchSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A labeled -/value/+ row for a small persisted integer setting - used for send-interval and jiggler-interval. */
@Composable
private fun NumberStepperRow(label: String, value: Int, range: IntRange, onValueChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onValueChange((value - 1).coerceIn(range)) }, enabled = value > range.first) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
            }
            Text(
                "$value",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = { onValueChange((value + 1).coerceIn(range)) }, enabled = value < range.last) {
                Icon(Icons.Filled.Add, contentDescription = "Increase")
            }
        }
    }
}

/**
 * Purely cosmetic navigation preference - both styles reach the exact same
 * tabs and screens, see [NavigationStyle]. Shown as two selectable chips
 * rather than a single on/off switch since "which of two named things" reads
 * more clearly than an unlabeled toggle would for a setting like this.
 */
@Composable
private fun NavigationStyleSection(selected: NavigationStyle, onSelect: (NavigationStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Navigation style", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected == NavigationStyle.TABS,
                onClick = { onSelect(NavigationStyle.TABS) },
                label = { Text("Tabs") }
            )
            FilterChip(
                selected = selected == NavigationStyle.HAMBURGER,
                onClick = { onSelect(NavigationStyle.HAMBURGER) },
                label = { Text("Menu") }
            )
        }
    }
}

/**
 * Registering the HID Device profile does NOT make this phone show up in
 * Windows' (or macOS's/Linux's) "Add a device" scan - Android phones aren't
 * discoverable by default, and nothing elsewhere in this app ever requested
 * that. This is the one place that does: it fires [BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE],
 * which pops the system consent dialog and, once accepted, makes the phone
 * visible to a fresh inquiry scan for [DISCOVERABLE_DURATION_SECONDS].
 *
 * One easy-to-miss detail worth calling out in the UI itself: the PC's scan
 * list shows this phone under its own system Bluetooth adapter name (Settings
 * > Bluetooth > device name), NOT the app-level SDP service name ("BT PC
 * Remote") - that only surfaces once the PC queries service records, normally
 * after the phone is already selected. Without pointing that out, the phone
 * just looks like an ordinary phone in the list and is easy to scroll past.
 *
 * Deliberately does NOT read/display the phone's actual Bluetooth adapter
 * name (e.g. via `BluetoothAdapter.getName()`) here, even though that name is
 * exactly what the PC's scan list shows - many phones' adapter names default
 * to "<Owner's name>'s <model>" from initial device setup, and this screen
 * has no reason to surface that real name in the app's own UI (a screenshot
 * or screen-share of Settings shouldn't leak it). The phrasing below points
 * the user at their own device settings to find the name instead.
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pair a new PC", style = MaterialTheme.typography.titleSmall)
        Text(
            "Windows' \"Add a device\" (or macOS/Linux's Bluetooth pairing) only " +
                "finds this phone while it's in discoverable mode. Tap below, allow " +
                "the prompt, then on the PC look for your phone's name (check " +
                "Settings → Bluetooth on this phone if you're not sure what " +
                "that is) in the scan list — not an app name — and select it.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = {
            if (BtPermissions.hasAdvertise(context)) {
                launchDiscoverable()
            } else {
                advertisePermissionLauncher.launch(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
        }) {
            Text("Pair New Device")
        }
        if (advertiseDenied) {
            Text(
                "Pairing needs the \"Nearby devices\" permission - allow it in this app's system settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        discoverableSecondsLeft?.let { seconds ->
            Text(
                "Discoverable for $seconds seconds — open \"Add a device\" on the PC now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Saved / paired devices", style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = onRefreshDevices) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh paired devices")
            }
        }

        if (bondedDevices.isEmpty()) {
            Text(
                "No paired Bluetooth devices found. Pair with a PC in Android's " +
                    "Bluetooth settings first, then refresh here.",
                style = MaterialTheme.typography.bodyLarge
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (isLastConnected) {
                Text(
                    "Last connected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Button(onClick = onConnect) { Text("Connect") }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column {
        Text("$label: ${"%.1f".format(value)}x", style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0.2f..3.0f,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
