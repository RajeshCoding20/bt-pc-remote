package com.btpcremote.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.btpcremote.BtPermissions
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.deviceOrNull
import com.btpcremote.ui.KeyboardLayoutListItem
import kotlinx.coroutines.delay

/**
 * Step-by-step pairing with a new PC:
 *
 * 1. READY: what to open on the PC, then "Make phone visible".
 * 2. VISIBLE: a live countdown, the phone's own Bluetooth name in big type
 *    (the PC lists that, not "BT PC Remote" - the #1 pairing confusion), a
 *    drawn sketch of the PC's "Add a device" list, and the "confirm the
 *    number on both screens" reminder.
 * 3. PAIRED: a new bond appeared; waiting for the PC to open the keyboard
 *    connection (it normally does by itself), nudging it if it doesn't.
 * 4. DONE: connected - moves on automatically, no button to find.
 *
 * Showing the phone's Bluetooth name here was agreed with the user: it's
 * needed to find the phone on the PC, and it only appears in this wizard
 * (it often contains the owner's name, so not in Settings or Devices).
 *
 * The countdown can't notice Android ending visibility early: that
 * broadcast (ACTION_SCAN_MODE_CHANGED) needs BLUETOOTH_SCAN, a permission
 * this app deliberately doesn't hold. It runs from the duration Android
 * actually granted, and offers "Make visible again" when it ends.
 */
@Composable
fun PairingWizardScreen(
    connectionState: ConnectionState,
    onConnect: (BluetoothDevice) -> Unit,
    keyboardLayoutId: String,
    onKeyboardLayoutChange: (String) -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val adapter = remember {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    var step by rememberSaveable { mutableStateOf(WizardStep.READY) }
    // Visibility deadline on the elapsedRealtime clock (survives rotation;
    // unaffected by the user changing the wall clock).
    var visibleUntil by rememberSaveable { mutableLongStateOf(0L) }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var visibilityDeclined by rememberSaveable { mutableStateOf(false) }
    var advertiseDenied by rememberSaveable { mutableStateOf(false) }
    // Re-read on each step: reading the name needs BLUETOOTH_CONNECT, which
    // may only be granted from this screen's "Make phone visible".
    val phoneName = remember(step, advertiseDenied) { adapter?.safeName() }
    // A PC already connected when the phone became visible doesn't count as
    // "the new PC connected" (e.g. the wizard opened while connected).
    var connectedAtStart by rememberSaveable { mutableStateOf<String?>(null) }
    var bondingName by rememberSaveable { mutableStateOf<String?>(null) }
    var pairedAddress by rememberSaveable { mutableStateOf<String?>(null) }
    var pairedName by rememberSaveable { mutableStateOf<String?>(null) }
    var doneName by rememberSaveable { mutableStateOf<String?>(null) }
    var showConnectFallback by rememberSaveable { mutableStateOf(false) }
    // Paired devices before the PC pairs: a new address in the bonded list
    // later = the PC the user just paired. Taken by the polling loop below,
    // NOT when the wizard opens: then the bonded list can read as empty
    // (no Nearby-devices permission yet - it's granted from this screen's
    // "Make phone visible" - or Bluetooth still turning on), and every
    // device already paired would look new. Seen on the test phone: the
    // wizard took the user's Philips headphones for the new PC and tried to
    // connect to them as a keyboard while the real PC was pairing.
    var bondedBaseline by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // For ACTION_REQUEST_DISCOVERABLE, resultCode IS the granted duration
        // in seconds, or RESULT_CANCELED if the user declined.
        if (result.resultCode == Activity.RESULT_CANCELED) {
            visibilityDeclined = true
            return@rememberLauncherForActivityResult
        }
        Log.i(TAG, "discoverable granted for ${result.resultCode}s")
        visibilityDeclined = false
        visibleUntil = SystemClock.elapsedRealtime() + result.resultCode * 1000L
        if (step == WizardStep.READY) {
            connectedAtStart = (connectionState as? ConnectionState.Connected)?.device?.address
            step = WizardStep.VISIBLE
        }
    }

    fun launchDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
            .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, DISCOVERABLE_SECONDS)
        try {
            discoverableLauncher.launch(intent)
        } catch (e: SecurityException) {
            advertiseDenied = true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no activity for ACTION_REQUEST_DISCOVERABLE", e)
        }
    }

    // ACTION_REQUEST_DISCOVERABLE needs BLUETOOTH_ADVERTISE and
    // BLUETOOTH_CONNECT on API 31+ (see BtPermissions.missingForVisibility).
    val visibilityPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val granted = BtPermissions.missingForVisibility(context).isEmpty()
        advertiseDenied = !granted
        if (granted) launchDiscoverable()
    }

    fun makeVisible() {
        val missing = BtPermissions.missingForVisibility(context)
        if (missing.isEmpty()) launchDiscoverable()
        else visibilityPermissionLauncher.launch(missing.toTypedArray())
    }

    // Countdown tick.
    LaunchedEffect(visibleUntil) {
        while (true) {
            secondsLeft = ((visibleUntil - SystemClock.elapsedRealtime() + 999) / 1000)
                .toInt().coerceAtLeast(0)
            if (secondsLeft == 0) break
            delay(250)
        }
    }

    fun onNewBond(device: BluetoothDevice) {
        bondingName = null
        if (pairedAddress == device.address) return
        pairedAddress = device.address
        pairedName = device.displayName()
        if (step == WizardStep.READY || step == WizardStep.VISIBLE) step = WizardStep.PAIRED
    }

    // Detect the new pairing by polling the bonded list. On the test phone
    // (Galaxy S24 Ultra, Android 16) ACTION_BOND_STATE_CHANGED is NOT
    // delivered to this app at all - it's absent from the broadcast's
    // delivery list even though the receiver is registered and
    // BLUETOOTH_CONNECT is granted - so the receiver below alone never
    // fired. The PC usually connects within seconds anyway (the
    // connection check below catches that); this catches a PC that pairs
    // but doesn't connect, so the auto-connect fallback can kick in.
    // Only once the phone is visible: no PC can pair before that.
    LaunchedEffect(step) {
        if (step != WizardStep.VISIBLE) return@LaunchedEffect
        while (true) {
            // Only trust the list while Bluetooth is on and readable.
            val bonded = adapter?.takeIf { it.safeIsEnabled() }?.safeBondedDevices()
            val baseline = bondedBaseline
            if (bonded != null) {
                if (baseline == null) {
                    bondedBaseline = ArrayList(bonded.map { it.address })
                    Log.i(TAG, "bonded baseline taken: ${bonded.size} device(s)")
                } else {
                    bonded.firstOrNull { it.address !in baseline && it.couldBeComputer() }?.let {
                        Log.i(TAG, "new bonded device found by polling: ${it.address}")
                        onNewBond(it)
                        return@LaunchedEffect
                    }
                }
            }
            delay(BOND_POLL_MS)
        }
    }

    // Same, from the broadcast, on phones that do deliver it - there it
    // also gives the "Pairing… confirm the number" hint (BONDING).
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val device = IntentCompat.getParcelableExtra(
                    intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                ) ?: return
                when (intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)) {
                    BluetoothDevice.BOND_BONDING -> {
                        Log.i(TAG, "bonding with ${device.address}")
                        bondingName = device.displayName()
                    }
                    BluetoothDevice.BOND_BONDED -> {
                        Log.i(TAG, "bonded with ${device.address}")
                        if (device.couldBeComputer()) onNewBond(device)
                    }
                    BluetoothDevice.BOND_NONE -> bondingName = null // cancelled / PIN rejected
                }
            }
        }
        ContextCompat.registerReceiver(
            context, receiver,
            IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Success: a PC that wasn't already connected when we started connects.
    LaunchedEffect(connectionState, step) {
        val connected = connectionState as? ConnectionState.Connected ?: return@LaunchedEffect
        if (step != WizardStep.VISIBLE && step != WizardStep.PAIRED) return@LaunchedEffect
        val address = connected.device.address
        if (address == pairedAddress || address != connectedAtStart) {
            Log.i(TAG, "new PC connected: $address")
            doneName = connected.device.displayName()
            step = WizardStep.DONE
        }
    }

    // Paired but the PC hasn't opened the keyboard link: ask for it once,
    // then offer a manual button.
    LaunchedEffect(step, pairedAddress) {
        if (step != WizardStep.PAIRED) return@LaunchedEffect
        val device = pairedAddress?.let { runCatching { adapter?.getRemoteDevice(it) }.getOrNull() }
            ?: return@LaunchedEffect
        delay(AUTO_CONNECT_AFTER_MS)
        Log.i(TAG, "paired but not connected after ${AUTO_CONNECT_AFTER_MS}ms - requesting connection")
        onConnect(device)
        delay(SHOW_CONNECT_BUTTON_AFTER_MS)
        showConnectFallback = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (step) {
            WizardStep.READY -> ReadyStep(
                phoneName = phoneName,
                declined = visibilityDeclined,
                advertiseDenied = advertiseDenied,
                onMakeVisible = ::makeVisible
            )
            WizardStep.VISIBLE -> VisibleStep(
                phoneName = phoneName,
                secondsLeft = secondsLeft,
                bondingName = bondingName,
                onMakeVisibleAgain = ::makeVisible
            )
            WizardStep.PAIRED -> PairedStep(
                pcName = pairedName ?: "your PC",
                showConnect = showConnectFallback,
                attempt = pairedAttempt(connectionState, pairedAddress),
                onConnect = {
                    pairedAddress?.let { address ->
                        runCatching { adapter?.getRemoteDevice(address) }.getOrNull()?.let(onConnect)
                    }
                }
            )
            WizardStep.DONE -> DoneStep(
                pcName = doneName ?: "your PC",
                keyboardLayoutId = keyboardLayoutId,
                onKeyboardLayoutChange = onKeyboardLayoutChange,
                onDone = onDone
            )
        }
    }
}

private enum class WizardStep { READY, VISIBLE, PAIRED, DONE }

@Composable
private fun ReadyStep(
    phoneName: String?,
    declined: Boolean,
    advertiseDenied: Boolean,
    onMakeVisible: () -> Unit
) {
    // (No heading: the top bar already says "Pair a new PC".)
    NumberedStep(1, "On the PC, start adding a Bluetooth device.") {
        Text(
            "Windows: Settings → Bluetooth & devices → Add device → Bluetooth\n" +
                "Mac: System Settings → Bluetooth\n" +
                "Linux: Bluetooth settings",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    NumberedStep(2, "Make this phone visible to the PC for 2 minutes (button below).")
    NumberedStep(
        3,
        "On the PC, pick ${phoneName?.let { "\"$it\"" } ?: "your phone's name"}: " +
            "that's your phone's own name. \"BT PC Remote\" won't appear in the list."
    )
    NumberedStep(4, "A number appears on the PC and on this phone. Check they match, then confirm on both.")
    Button(onClick = onMakeVisible, modifier = Modifier.fillMaxWidth()) {
        Text("Make phone visible")
    }
    if (declined) {
        Text(
            "The phone wasn't made visible. Tap the button again and choose Allow.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
    }
    if (advertiseDenied) {
        Text(
            "Pairing needs the \"Nearby devices\" permission. Allow it in this app's system settings.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun VisibleStep(
    phoneName: String?,
    secondsLeft: Int,
    bondingName: String?,
    onMakeVisibleAgain: () -> Unit
) {
    if (secondsLeft > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "%d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text("This phone is visible to nearby PCs", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        Text(
            "The phone isn't visible any more.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error
        )
        OutlinedButton(onClick = onMakeVisibleAgain) { Text("Make visible again") }
    }

    Text("On the PC, pick this name:", style = MaterialTheme.typography.titleMedium)
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                phoneName ?: "Your phone's Bluetooth name",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Not \"BT PC Remote\": the PC shows your phone's own name.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    AddDeviceSketch(phoneName = phoneName ?: "Your phone")

    if (bondingName != null) {
        Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                Text(
                    "Pairing with $bondingName… Check the number matches on both screens and " +
                        "confirm on both.",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 16.dp)
                )
            }
        }
    } else {
        Text(
            "When a number appears on the PC and on this phone, check they match and confirm on " +
                "both. If you miss the phone's prompt, pairing fails silently.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/**
 * A simple drawn stand-in for the PC's "Add a device" list - not a
 * screenshot of anyone's real UI. It shows the one thing that matters:
 * the entry to pick is the phone's own name.
 */
@Composable
private fun AddDeviceSketch(phoneName: String) {
    Text("On the PC it looks something like this:", style = MaterialTheme.typography.titleSmall)
    Surface(
        color = Color(0xFF2B2B2B),
        contentColor = Color.White,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Add a device", style = MaterialTheme.typography.titleMedium)
            Text(
                "Select a device below to connect.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFBDBDBD)
            )
            SketchRow(Icons.Filled.Smartphone, phoneName, highlighted = true)
            SketchRow(Icons.Filled.Headphones, "Other device", highlighted = false)
        }
    }
}

@Composable
private fun SketchRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, highlighted: Boolean) {
    Surface(
        color = if (highlighted) Color(0xFF3A3A3A) else Color.Transparent,
        contentColor = if (highlighted) Color.White else Color(0xFF9E9E9E),
        border = if (highlighted) BorderStroke(2.dp, SKETCH_ACCENT) else null,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Text(label, modifier = Modifier.padding(start = 12.dp).weight(1f))
            if (highlighted) {
                Text(
                    "← pick this",
                    color = SKETCH_ACCENT,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { contentDescription = "pick this one" }
                )
            }
        }
    }
}

@Composable
private fun PairedStep(
    pcName: String,
    showConnect: Boolean,
    attempt: PairedAttempt,
    onConnect: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator()
        Text(
            "Paired with $pcName. Connecting…",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        if (showConnect) {
            // A refused try used to leave this screen unchanged, so tapping
            // Connect looked like it did nothing.
            Text(
                if (attempt == PairedAttempt.REFUSED) {
                    "The PC didn't accept the connection. On the PC, turn Bluetooth off and " +
                        "on again, then tap Connect."
                } else {
                    "The PC hasn't connected yet. Try connecting from here:"
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Button(onClick = onConnect, enabled = attempt != PairedAttempt.TRYING) {
                Text(if (attempt == PairedAttempt.TRYING) "Connecting…" else "Connect")
            }
        }
    }
}

@Composable
private fun DoneStep(
    pcName: String,
    keyboardLayoutId: String,
    onKeyboardLayoutChange: (String) -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp)
        )
        Text("Connected to $pcName", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            "Your phone now works as this PC's keyboard and mouse. It reconnects by itself next time.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        // Asked here because a wrong layout silently mistypes symbols and
        // letters, and right after pairing is when the user is looking.
        KeyboardLayoutListItem(selectedId = keyboardLayoutId, onSelect = onKeyboardLayoutChange)
        Button(onClick = onDone) { Text("Start using it") }
    }
}

@Composable
private fun NumberedStep(number: Int, text: String, extra: (@Composable () -> Unit)? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(50),
            modifier = Modifier.size(28.dp)
        ) {
            Text(
                "$number",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            extra?.invoke()
        }
    }
}

@SuppressLint("MissingPermission")
private fun BluetoothAdapter.safeBondedDevices(): Set<BluetoothDevice>? = try {
    bondedDevices
} catch (e: SecurityException) {
    null
}

private fun BluetoothAdapter.safeIsEnabled(): Boolean = try {
    isEnabled
} catch (e: SecurityException) {
    false
}

/**
 * False for devices that are clearly not a PC (headphones, speakers, mice,
 * watches, ...), so pairing one of those while the wizard is open can't be
 * mistaken for the new PC. Unknown/uncategorized classes count as a
 * possible PC: some PCs report no useful class.
 */
@SuppressLint("MissingPermission")
private fun BluetoothDevice.couldBeComputer(): Boolean {
    val major = try {
        bluetoothClass?.majorDeviceClass
    } catch (e: SecurityException) {
        null
    } ?: return true
    return major !in NOT_A_COMPUTER_CLASSES
}

private val NOT_A_COMPUTER_CLASSES = setOf(
    BluetoothClass.Device.Major.AUDIO_VIDEO,
    BluetoothClass.Device.Major.PERIPHERAL,
    BluetoothClass.Device.Major.WEARABLE,
    BluetoothClass.Device.Major.HEALTH,
    BluetoothClass.Device.Major.TOY,
    BluetoothClass.Device.Major.IMAGING,
    BluetoothClass.Device.Major.PHONE
)

@SuppressLint("MissingPermission")
private fun BluetoothAdapter.safeName(): String? = try {
    name
} catch (e: SecurityException) {
    null
}

/** How the connection to the just-paired PC is going, for the Connect button. */
private enum class PairedAttempt { NONE, TRYING, REFUSED }

private fun pairedAttempt(state: ConnectionState, pairedAddress: String?): PairedAttempt {
    val device = state.deviceOrNull() ?: (state as? ConnectionState.Error)?.device
    if (pairedAddress == null || device?.address != pairedAddress) return PairedAttempt.NONE
    return when (state) {
        is ConnectionState.Connecting -> PairedAttempt.TRYING
        is ConnectionState.Reconnecting, is ConnectionState.Error -> PairedAttempt.REFUSED
        else -> PairedAttempt.NONE
    }
}

private const val TAG = "PairingWizard"
private const val DISCOVERABLE_SECONDS = 120
private const val AUTO_CONNECT_AFTER_MS = 8_000L
private const val BOND_POLL_MS = 1_000L
private const val SHOW_CONNECT_BUTTON_AFTER_MS = 7_000L

/**
 * Accent in the dark Windows sketch, like Windows' own dark-mode accent.
 * Fixed rather than the theme's primary: the light theme's dark blue was
 * 2.3:1 on the sketch's dark grey; this is 6.3:1 (Round 7).
 */
private val SKETCH_ACCENT = Color(0xFF60CDFF)
