package com.btpcremote.hid

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Owns the BluetoothHidDevice profile proxy: registers this phone as a combo
 * keyboard+mouse HID device, tracks the real connection state reported back
 * by the Bluetooth stack, and sends keyboard/mouse input reports.
 *
 * [connectionState] is the ONLY thing the UI should trust for "are we
 * connected" - it is updated exclusively from [BluetoothHidDevice.Callback]
 * and from the adapter's own broadcast state, never optimistically from a
 * user action, which is what avoids the UI-says-connected-but-link-is-dead
 * bug called out in the project spec.
 *
 * Registration is NOT a one-time check: [startInternal] can be invoked
 * repeatedly (once explicitly from [start], and again any time the adapter
 * broadcasts [BluetoothAdapter.ACTION_STATE_CHANGED]) so turning Bluetooth on
 * *after* this service started - the exact bug this class used to have -
 * gets picked up automatically instead of leaving the UI stuck on a stale
 * "Bluetooth is turned off" read from whenever [start] first ran.
 *
 * One instance is created and kept alive by
 * [com.btpcremote.service.BtRemoteHidService] for as long as the
 * foreground service runs.
 */
class BluetoothHidManager(private val context: Context) {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Unregistered)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    /** Fires once whenever a device we were tracking gets unbonded at the OS level. */
    private val _deviceUnbonded = MutableSharedFlow<BluetoothDevice>(extraBufferCapacity = 1)
    val deviceUnbonded: SharedFlow<BluetoothDevice> = _deviceUnbonded

    /**
     * Fires once every time a fresh HID Device registration succeeds - i.e.
     * exactly when [connectionState] becomes [ConnectionState.Idle] with no
     * device connected yet (app just launched/reinstalled, or Bluetooth was
     * just toggled back on). Registering this profile does NOT by itself
     * reconnect to a previously-bonded host - the Bluetooth stack just sits
     * registered and waiting - which used to mean the OS could show the PC as
     * "Connected" (a stale classic-Bluetooth/ACL-level state) while this
     * app's own HID channel stayed idle until the user opened Settings and
     * tapped Connect by hand, every single time. [BtRemoteHidService] listens
     * for this to attempt that reconnect automatically instead.
     */
    private val _readyForAutoConnect = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val readyForAutoConnect: SharedFlow<Unit> = _readyForAutoConnect

    private var hidDevice: BluetoothHidDevice? = null
    private var receiverRegistered = false

    // Set while stop() is waiting for the Bluetooth stack to confirm
    // unregisterApp() actually completed (via onAppStatusChanged(registered =
    // false)) before closeProfileProxy() is called. See stop() for why this
    // matters: closing the proxy too early can leave the registration
    // dangling in the Bluetooth stack even though our side has moved on.
    private var pendingStop = false

    // Backs the bounded/backoff auto-reconnect: attemptReconnect() used to call
    // connect() again on every single STATE_DISCONNECTED with no limit, which
    // spun forever against a dead/unbonded device and froze the UI on
    // "Reconnecting...". These track one in-flight retry sequence at a time.
    // Main dispatcher on purpose: the HID callbacks (context.mainExecutor),
    // the profile listener and the broadcast receiver all run on the main
    // thread, so running the retry jobs there too means every read/write of
    // the fields below is serialized - no cross-thread races on hidDevice,
    // appRegistered, adapterOn, etc.
    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    // True from the moment registerApp() is accepted until the stack reports
    // registered=false, the proxy is lost, or Bluetooth goes off. Guards against
    // a second registerApp() on the same app (the stack allows only one, so a
    // duplicate call returns false - the "Failed to register HID app" bug when
    // both the STATE_ON handler and onServiceConnected raced to register).
    private var appRegistered = false

    // registerApp() returning true only means the Java-side HidDeviceService
    // accepted the call. Right after STATE_ON the native stack can silently
    // drop it (seen on a Galaxy S24 Ultra: no BTA_HD_REGISTER_APP_EVT, no
    // onAppStatusChanged ever), while the service still thinks we own the
    // single app slot - so every later registerApp() is refused. We wait for
    // the onAppStatusChanged(registered=true) confirmation and, if it doesn't
    // come, go straight to an actionable error. Retrying is pointless: the
    // native HID layer stays wedged until the Bluetooth process restarts
    // (toggling Bluetooth again does not clear it - verified on-device).
    private var registrationConfirmJob: Job? = null
    private var stateOnJob: Job? = null

    // Pending "did the HID_DEVICE proxy ever arrive?" check - see startInternal().
    private var proxyTimeoutJob: Job? = null

    // Address of the PC the user just tapped Disconnect on. Its next
    // DISCONNECTED callback is expected and must not start auto-reconnect.
    private var userDisconnectedAddress: String? = null

    // Whether the adapter is currently ON as far as we know. While false, the
    // off/turning-off handler is authoritative: late callbacks from the dying
    // stack (onServiceDisconnected, onConnectionStateChanged(DISCONNECTED),
    // onAppStatusChanged(false)) must not overwrite "Bluetooth is turned off"
    // or kick off a reconnect loop that can never succeed.
    private var adapterOn = false

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    private val sdpSettings = BluetoothHidDeviceAppSdpSettings(
        "BT PC Remote",
        "Phone as Bluetooth keyboard + mouse",
        "BT PC Remote",
        BluetoothHidDevice.SUBCLASS1_COMBO,
        HidReportDescriptor.DESCRIPTOR
    )

    // Values mirror the QoS profile Android's own HID Device sample uses for a
    // low-latency, best-effort keyboard/mouse link.
    private val qosSettings = BluetoothHidDeviceAppQosSettings(
        BluetoothHidDeviceAppQosSettings.SERVICE_GUARANTEED,
        800, 9, 0, 11250, 11250
    )

    /**
     * Reacts live to (a) the user flipping Bluetooth on/off in system settings,
     * mid-session, and (b) a device we're tracking getting unbonded outside the
     * app (Android Settings, or the far side removing the pairing) - without
     * (b), attemptReconnect() would keep retrying a dead bond forever since
     * BluetoothHidDevice.Callback alone never reports "this address is gone".
     */
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> handleAdapterStateChanged(intent)
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> handleBondStateChanged(intent)
            }
        }
    }

    private fun handleAdapterStateChanged(intent: Intent) {
        val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
        Log.d(TAG, "ACTION_STATE_CHANGED received: state=${adapterStateName(state)}")
        when (state) {
            BluetoothAdapter.STATE_ON -> {
                // The HID profile service starts a moment before STATE_ON is
                // broadcast but its native side can still be initialising;
                // give it a short settle time before registering.
                Log.i(TAG, "Bluetooth turned on - registering HID app in ${STATE_ON_SETTLE_MS}ms")
                stateOnJob?.cancel()
                stateOnJob = managerScope.launch {
                    delay(STATE_ON_SETTLE_MS)
                    startInternal()
                }
            }
            BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                Log.w(TAG, "Bluetooth turned off - closing HID proxy, will re-register when it's back on")
                adapterOn = false
                stateOnJob?.cancel()
                cancelReconnect()
                cancelRegistrationConfirm()
                cancelProxyTimeout()
                appRegistered = false
                pendingStop = false
                // Close the proxy, don't just forget it: an unclosed proxy is
                // silently re-bound by Android when Bluetooth comes back on and
                // fires onServiceConnected again, which used to trigger a second
                // registerApp() alongside the fresh proxy's own -> the stack
                // rejects the duplicate -> stuck on "Failed to register HID app".
                hidDevice?.let { proxy ->
                    try {
                        bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                    } catch (e: Exception) {
                        Log.w(TAG, "closeProfileProxy on Bluetooth off failed", e)
                    }
                }
                hidDevice = null
                _connectionState.value = ConnectionState.Error(ErrorKind.BLUETOOTH_OFF, BLUETOOTH_OFF_MESSAGE)
            }
            else -> Unit
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleBondStateChanged(intent: Intent) {
        val device = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            ?: return
        val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
        if (bondState != BluetoothDevice.BOND_NONE) return

        // Only care if this is the device we're currently connected/connecting/
        // retrying against - unrelated devices (earbuds, etc.) unbonding is none
        // of this class's business.
        // Error(CONNECTION_LOST) counts too: auto-reconnect gave up, but the
        // device is still the one remembered for next time.
        val current = _connectionState.value
        val trackedDevice = current.deviceOrNull()
            ?: (current as? ConnectionState.Error)?.device
            ?: return
        if (trackedDevice.address != device.address) return

        Log.w(TAG, "handleBondStateChanged: ${device.address} was unbonded - abandoning reconnect")
        _connectionState.value = abandonUnbonded(device)
    }

    /**
     * Whether [device] is still paired with this phone. Checked directly
     * because ACTION_BOND_STATE_CHANGED (handled above) is not delivered to
     * this app at all on some phones - seen on a Galaxy S24 Ultra running
     * Android 16, where the app is absent from that broadcast's delivery
     * list. Without this, unpairing the PC left the app retrying a pairing
     * that no longer existed. If the state can't be read, assume still
     * paired, so a permission hiccup can't make us forget a good PC.
     */
    @SuppressLint("MissingPermission")
    private fun isStillBonded(device: BluetoothDevice): Boolean = try {
        device.bondState != BluetoothDevice.BOND_NONE
    } catch (e: SecurityException) {
        true
    }

    /**
     * Stops everything aimed at a device that's no longer paired: no more
     * reconnect tries, back to idle, and [deviceUnbonded] fires so the
     * service forgets it as the saved PC. Returns the new state.
     */
    private fun abandonUnbonded(device: BluetoothDevice): ConnectionState {
        Log.w(TAG, "abandonUnbonded: ${device.address} is no longer paired - not reconnecting")
        cancelReconnect()
        managerScope.launch { _deviceUnbonded.emit(device) }
        return ConnectionState.Idle
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            val hid = proxy as BluetoothHidDevice
            val current = hidDevice
            if (current != null && current !== hid) {
                // Defensive: a second proxy showed up while we already hold one.
                // Keep the one we have and release the extra.
                Log.w(TAG, "onServiceConnected: extra HID proxy received, closing it")
                bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
                return
            }
            Log.d(TAG, "onServiceConnected: HID_DEVICE profile proxy obtained")
            cancelProxyTimeout()
            hidDevice = hid
            if (!adapterOn) {
                Log.d(TAG, "onServiceConnected: adapter not on, deferring registerApp() to STATE_ON")
                return
            }
            registerApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            Log.w(TAG, "onServiceDisconnected: HID_DEVICE profile proxy lost")
            hidDevice = null
            appRegistered = false
            cancelRegistrationConfirm()
            if (!adapterOn) {
                Log.d(TAG, "onServiceDisconnected: adapter off - keeping \"$BLUETOOTH_OFF_MESSAGE\" state")
                return
            }
            _connectionState.value = ConnectionState.Unregistered
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.i(TAG, "onAppStatusChanged: registered=$registered pluggedDevice=$pluggedDevice")
            if (!registered && pendingStop) {
                // This is the confirmation stop() was waiting for - the
                // Bluetooth stack has actually finished unregistering our app,
                // so it's now safe to close the proxy without leaving a
                // dangling registration behind.
                Log.d(TAG, "onAppStatusChanged: unregisterApp() confirmed, finishing stop()")
                finishStop()
                return
            }
            appRegistered = registered
            if (registered) {
                cancelRegistrationConfirm()
            }
            if (!adapterOn) {
                Log.d(TAG, "onAppStatusChanged: adapter off - ignoring stale callback")
                return
            }
            _connectionState.value =
                if (registered) ConnectionState.Idle else ConnectionState.Unregistered
            if (registered) {
                Log.d(TAG, "onAppStatusChanged: fresh registration - signaling readyForAutoConnect")
                _readyForAutoConnect.tryEmit(Unit)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            Log.i(TAG, "onConnectionStateChanged: device=${device.address} state=${profileStateName(state)}")
            if (!adapterOn) {
                // Late DISCONNECTED from the dying stack after Bluetooth off:
                // don't start a reconnect loop or overwrite the off state.
                Log.d(TAG, "onConnectionStateChanged: adapter off - ignoring stale callback")
                cancelReconnect()
                return
            }
            _connectionState.value = when (state) {
                BluetoothProfile.STATE_CONNECTING -> ConnectionState.Connecting(device)
                BluetoothProfile.STATE_CONNECTED -> {
                    // A real link landed - the retry sequence (if any) is done,
                    // and any earlier user Disconnect no longer applies.
                    cancelReconnect()
                    userDisconnectedAddress = null
                    ConnectionState.Connected(device)
                }
                BluetoothProfile.STATE_DISCONNECTING ->
                    // After the user's own Disconnect, "Reconnecting…" would be
                    // a lie - nothing will reconnect. Go straight to idle.
                    if (device.address == userDisconnectedAddress) ConnectionState.Idle
                    else ConnectionState.Reconnecting(device)
                BluetoothProfile.STATE_DISCONNECTED -> {
                    // The stack reports each drop twice (~20ms apart, seen on
                    // device). Only a drop from a live/in-progress link to this
                    // device starts or advances the backoff: a duplicate while a
                    // retry is already pending would burn an attempt, and one
                    // arriving after we gave up (Error) would restart the whole
                    // loop - an endless Lost connection / Reconnecting cycle.
                    val prev = _connectionState.value
                    val sameDevice = prev.deviceOrNull()?.address == device.address
                    if (device.address == userDisconnectedAddress) {
                        // The user tapped Disconnect: this drop is wanted, so
                        // no reconnect. The flag stays set so the duplicate
                        // DISCONNECTED that follows is ignored too; a new
                        // connect (by us or the PC) clears it.
                        Log.i(TAG, "onConnectionStateChanged: DISCONNECTED after user Disconnect - not reconnecting")
                        cancelReconnect()
                        _connectionState.value = ConnectionState.Idle
                        return
                    }
                    when {
                        prev is ConnectionState.Reconnecting && sameDevice && reconnectJob?.isActive == true -> {
                            Log.d(TAG, "onConnectionStateChanged: duplicate DISCONNECTED while retry pending - ignoring")
                            return
                        }
                        // Reconnecting with no pending job = our retry already
                        // fired and failed without a CONNECTING in between.
                        (prev is ConnectionState.Connected || prev is ConnectionState.Connecting ||
                            prev is ConnectionState.Reconnecting) && sameDevice ->
                            scheduleReconnect(device)
                        else -> {
                            Log.d(TAG, "onConnectionStateChanged: DISCONNECTED with state=$prev - not starting a reconnect loop")
                            return
                        }
                    }
                }
                else -> ConnectionState.Idle
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            // Host is polling for a feature/input report we don't provide on request.
            hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            // e.g. keyboard LED state (caps/num lock). Not consumed yet.
        }

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) {
            // No device-to-host feature channel is used.
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            Log.w(TAG, "onVirtualCableUnplug: device=${device.address}")
            _connectionState.value = ConnectionState.Idle
        }
    }

    /**
     * Registers the HID Device profile proxy and starts listening for adapter
     * on/off broadcasts. Call once the foreground service starts; safe to call
     * more than once (e.g. if the service is recreated).
     */
    fun start() {
        Log.d(TAG, "start() called")
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                bluetoothStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
            Log.d(TAG, "start(): registered ACTION_STATE_CHANGED / ACTION_BOND_STATE_CHANGED receiver")
        }
        startInternal()
    }

    /**
     * The actual registration attempt. Broken out from [start] so the adapter
     * on/off broadcast receiver can re-run it without re-registering itself.
     */
    @SuppressLint("MissingPermission")
    private fun startInternal() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            Log.e(TAG, "startInternal: BluetoothAdapter is null - no Bluetooth radio on this device")
            _connectionState.value = ConnectionState.Error(ErrorKind.NO_BLUETOOTH, "Bluetooth not available on this device")
            return
        }

        val enabled = try {
            adapter.isEnabled
        } catch (e: SecurityException) {
            // isEnabled() itself requires BLUETOOTH_CONNECT on API 31+; if we get
            // here, the permission MainActivity requested wasn't actually granted
            // (or was revoked) by the time the service started.
            Log.e(TAG, "startInternal: BLUETOOTH_CONNECT not granted, cannot read adapter state", e)
            _connectionState.value = ConnectionState.Error(ErrorKind.NO_PERMISSION, "Missing Bluetooth permission")
            return
        }
        Log.d(TAG, "startInternal: adapter present, isEnabled=$enabled")

        if (!enabled) {
            Log.w(TAG, "startInternal: Bluetooth is off - will retry automatically via ACTION_STATE_CHANGED")
            adapterOn = false
            _connectionState.value = ConnectionState.Error(ErrorKind.BLUETOOTH_OFF, BLUETOOTH_OFF_MESSAGE)
            return
        }
        adapterOn = true

        if (hidDevice != null) {
            if (appRegistered) {
                Log.d(TAG, "startInternal: proxy held and app already registered, nothing to do")
            } else {
                Log.d(TAG, "startInternal: proxy already held, registering app directly")
                registerApp()
            }
            return
        }

        if (proxyTimeoutJob?.isActive == true) {
            Log.d(TAG, "startInternal: proxy request already pending, not requesting another")
            return
        }
        Log.d(TAG, "startInternal: requesting HID_DEVICE profile proxy")
        val requested = adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        Log.d(TAG, "startInternal: getProfileProxy() returned $requested")
        if (!requested) {
            _connectionState.value = ConnectionState.Error(ErrorKind.NOT_SUPPORTED, NOT_SUPPORTED_MESSAGE)
            return
        }
        // getProfileProxy() returns true even on phones whose firmware leaves
        // the HID Device profile out - the bind then simply never completes
        // and onServiceConnected never fires. Without this, such a phone sat
        // on "Service off" forever with no explanation. If the proxy does
        // arrive late, onServiceConnected carries on normally and the state
        // moves on from this error by itself.
        proxyTimeoutJob = managerScope.launch {
            delay(PROXY_CONNECT_TIMEOUT_MS)
            if (!adapterOn || hidDevice != null) return@launch
            Log.e(TAG, "startInternal: no HID_DEVICE proxy after ${PROXY_CONNECT_TIMEOUT_MS}ms - profile not supported on this phone")
            _connectionState.value = ConnectionState.Error(ErrorKind.NOT_SUPPORTED, NOT_SUPPORTED_MESSAGE)
        }
    }

    private fun cancelProxyTimeout() {
        proxyTimeoutJob?.cancel()
        proxyTimeoutJob = null
    }

    @SuppressLint("MissingPermission")
    private fun registerApp() {
        val proxy = hidDevice
        if (proxy == null) {
            Log.e(TAG, "registerApp: hidDevice proxy is null, aborting")
            return
        }
        if (appRegistered) {
            Log.d(TAG, "registerApp: already registered/registering, skipping duplicate call")
            return
        }
        Log.d(TAG, "registerApp: calling BluetoothHidDevice.registerApp()")
        // A fresh registration attempt supersedes any stop() that was still
        // waiting on the old unregister confirmation (e.g. rapid off-then-on
        // toggling) - without this, that stale pendingStop could later close
        // the proxy this call just opened.
        pendingStop = false
        val ok = proxy.registerApp(sdpSettings, null, qosSettings, context.mainExecutor, hidCallback)
        Log.i(TAG, "registerApp: registerApp() returned $ok")
        if (ok) {
            appRegistered = true
            registrationConfirmJob?.cancel()
            registrationConfirmJob = managerScope.launch {
                delay(REGISTER_CONFIRM_TIMEOUT_MS)
                if (!adapterOn || hidDevice !== proxy) return@launch
                Log.e(TAG, "registerApp: no onAppStatusChanged within ${REGISTER_CONFIRM_TIMEOUT_MS}ms - native HID stack wedged")
                _connectionState.value = ConnectionState.Error(ErrorKind.SERVICE_STUCK, HID_STACK_STUCK_MESSAGE)
            }
            return
        }
        _connectionState.value = ConnectionState.Error(ErrorKind.SERVICE_STUCK, HID_STACK_STUCK_MESSAGE)
    }

    private fun cancelRegistrationConfirm() {
        registrationConfirmJob?.cancel()
        registrationConfirmJob = null
    }

    /**
     * Explicit connect - the user tapping a device in Settings, or the "Pair
     * New Device" flow reconnecting after discoverable mode. Always treated as
     * the start of a fresh attempt sequence, so it resets any backoff state
     * left over from a previous, abandoned retry run.
     */
    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        Log.d(TAG, "connect: requesting connection to ${device.address} (explicit)")
        cancelReconnect()
        userDisconnectedAddress = null
        connectInternal(device)
    }

    /**
     * User-initiated disconnect from the current PC. Unlike a link drop, this
     * must NOT start auto-reconnect: [userDisconnectedAddress] marks the
     * DISCONNECTED callback that follows as wanted. If there's no live link
     * (a reconnect retry pending, or auto-reconnect already gave up), there's
     * nothing to tear down - just stop retrying and go idle.
     */
    @SuppressLint("MissingPermission")
    fun disconnect() {
        val state = _connectionState.value
        val device = state.deviceOrNull() ?: (state as? ConnectionState.Error)?.device
        cancelReconnect()
        if (device == null) {
            Log.d(TAG, "disconnect: no device in state=$state, nothing to do")
            return
        }
        val proxy = hidDevice
        if ((state is ConnectionState.Connected || state is ConnectionState.Connecting) && proxy != null) {
            userDisconnectedAddress = device.address
            val ok = try {
                proxy.disconnect(device)
            } catch (e: SecurityException) {
                Log.e(TAG, "disconnect: disconnect(${device.address}) threw SecurityException", e)
                false
            }
            Log.i(TAG, "disconnect: disconnect(${device.address}) returned $ok")
            if (ok) return
            // Rejected: no DISCONNECTED callback will come. Drop the flag so
            // it can't swallow a later, genuine drop.
            userDisconnectedAddress = null
        }
        Log.i(TAG, "disconnect: no live link to ${device.address}, going idle")
        _connectionState.value = ConnectionState.Idle
    }

    @SuppressLint("MissingPermission")
    /** Returns whether the stack accepted the request (a callback will follow) - false means none will. */
    private fun connectInternal(device: BluetoothDevice): Boolean {
        val proxy = hidDevice
        if (proxy == null) {
            Log.w(TAG, "connectInternal: no hidDevice proxy held, cannot request connection to ${device.address}")
            return false
        }
        val result = try {
            proxy.connect(device)
        } catch (e: SecurityException) {
            Log.e(TAG, "connectInternal: connect(${device.address}) threw SecurityException", e)
            return false
        }
        Log.i(TAG, "connectInternal: connect(${device.address}) returned $result")
        return result
    }

    /**
     * Auto-reconnect after an unexpected drop: bounded retries with exponential
     * backoff, not an unconditional immediate retry - that used to spin forever
     * against a device that will never come back (e.g. its pairing was removed
     * on the far side), which is what froze the UI on "Reconnecting..." even
     * with the pairing gone on both ends.
     */
    private fun scheduleReconnect(device: BluetoothDevice): ConnectionState {
        // Unpaired (on the phone, or the link dropped because it was): a
        // reconnect can never succeed, so don't start or continue one.
        if (!isStillBonded(device)) return abandonUnbonded(device)
        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
            Log.w(TAG, "scheduleReconnect: giving up on ${device.address} after $reconnectAttempts attempts")
            cancelReconnect()
            return ConnectionState.Error(
                ErrorKind.CONNECTION_LOST,
                "Lost connection to ${deviceLabel(device)}",
                device
            )
        }
        reconnectAttempts++
        val delayMs = min(
            INITIAL_RECONNECT_DELAY_MS shl (reconnectAttempts - 1),
            MAX_RECONNECT_DELAY_MS
        )
        Log.d(TAG, "scheduleReconnect: attempt $reconnectAttempts/$MAX_RECONNECT_ATTEMPTS for ${device.address} in ${delayMs}ms")
        reconnectJob?.cancel()
        reconnectJob = managerScope.launch {
            delay(delayMs)
            if (!adapterOn) return@launch
            // The bond can disappear during the wait (the unpair often lands
            // just after the DISCONNECTED that started this retry).
            if (!isStillBonded(device)) {
                _connectionState.value = abandonUnbonded(device)
                return@launch
            }
            // A rejected request produces no DISCONNECTED callback, so nothing
            // would ever schedule the next step - the old "stuck on
            // Reconnecting…" path. Advance the backoff ourselves instead.
            if (!connectInternal(device)) {
                Log.w(TAG, "scheduleReconnect: attempt $reconnectAttempts rejected immediately, advancing backoff")
                _connectionState.value = scheduleReconnect(device)
            }
        }
        return ConnectionState.Reconnecting(device)
    }

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempts = 0
    }

    @SuppressLint("MissingPermission")
    private fun deviceLabel(device: BluetoothDevice): String = try {
        device.name ?: device.address
    } catch (e: SecurityException) {
        device.address
    }

    /**
     * Stops the manager: unregisters the HID app and releases the profile
     * proxy. `unregisterApp()` is asynchronous - it only *requests* that the
     * Bluetooth stack drop our registration, and the request completes later,
     * confirmed by [hidCallback]'s `onAppStatusChanged(registered = false)`.
     * This used to call `closeProfileProxy()` on the very next line, tearing
     * down the Binder connection that pending request needed to finish on -
     * which could leave the registration dangling in the Bluetooth stack even
     * though our side had already moved on to [ConnectionState.Unregistered].
     * That's what let another app's `registerApp()` (e.g. a different phone's
     * PC-remote app trying to use the same slot) hang forever on "Establishing
     * connection..." even after this app's service had stopped - only a full
     * process kill (uninstalling) forced the stack to notice our dead binder
     * and clean up, instead of a graceful, timely unregister.
     *
     * Now [finishStop] - the actual proxy close - is deferred until that
     * callback arrives, with [UNREGISTER_TIMEOUT_MS] as a bounded fallback in
     * case the callback never comes (e.g. the Bluetooth stack itself died
     * mid-request), so a failed confirmation still can't leak the
     * registration forever.
     */
    @SuppressLint("MissingPermission")
    fun stop() {
        Log.d(TAG, "stop() called")
        cancelReconnect()
        if (receiverRegistered) {
            context.unregisterReceiver(bluetoothStateReceiver)
            receiverRegistered = false
        }
        val proxy = hidDevice
        if (proxy == null) {
            Log.d(TAG, "stop: no proxy held, nothing to unregister")
            finishStop()
            return
        }
        pendingStop = true
        val ok = proxy.unregisterApp()
        Log.i(TAG, "stop: unregisterApp() returned $ok, awaiting onAppStatusChanged(registered=false)")
        managerScope.launch {
            delay(UNREGISTER_TIMEOUT_MS)
            if (pendingStop) {
                Log.w(TAG, "stop: no unregister confirmation after ${UNREGISTER_TIMEOUT_MS}ms - closing proxy anyway")
                finishStop()
            }
        }
    }

    private fun finishStop() {
        pendingStop = false
        appRegistered = false
        cancelRegistrationConfirm()
        cancelProxyTimeout()
        val proxy = hidDevice
        if (proxy != null) {
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
        }
        hidDevice = null
        _connectionState.value = ConnectionState.Unregistered
        managerScope.cancel()
    }

    // ---- Sending input reports ----

    @SuppressLint("MissingPermission")
    fun sendKeyboardReport(modifiers: Byte, keyCodes: ByteArray) {
        val device = _connectionState.value.deviceOrNull()
        if (device == null) {
            Log.w(TAG, "sendKeyboardReport: dropped, connectionState=${_connectionState.value} has no device")
            return
        }
        val report = ByteArray(HidReportDescriptor.KEYBOARD_REPORT_SIZE)
        report[0] = modifiers
        // report[1] is the reserved byte, left at 0
        for (i in 0 until minOf(6, keyCodes.size)) {
            report[2 + i] = keyCodes[i]
        }
        val ok = hidDevice?.sendReport(device, HidReportDescriptor.ID_KEYBOARD.toInt(), report)
        // Logs the actual byte values sent, not just success/failure - added
        // to chase down a "Lock triggers Sleep"-shaped report with live
        // evidence instead of re-reading the source and assuming it's right.
        Log.d(TAG, "sendKeyboardReport: modifiers=0x%02X keyCodes=%s sendReport() returned %s".format(modifiers, report.toHex(), ok))
    }

    /** Sends an all-zero report so no key is left "stuck" held down. */
    fun releaseAllKeys() {
        sendKeyboardReport(0, ByteArray(0))
    }

    @SuppressLint("MissingPermission")
    fun sendMouseReport(buttons: Byte, dx: Byte, dy: Byte, wheel: Byte) {
        val device = _connectionState.value.deviceOrNull()
        if (device == null) {
            Log.w(TAG, "sendMouseReport: dropped, connectionState=${_connectionState.value} has no device")
            return
        }
        val report = byteArrayOf(buttons, dx, dy, wheel)
        val ok = hidDevice?.sendReport(device, HidReportDescriptor.ID_MOUSE.toInt(), report)
        Log.d(TAG, "sendMouseReport: sendReport() returned $ok")
    }

    /** Sends one Consumer Control usage code (e.g. play/pause, volume up). 0x00 releases. */
    @SuppressLint("MissingPermission")
    fun sendConsumerControlReport(usageCode: Byte) {
        val device = _connectionState.value.deviceOrNull()
        if (device == null) {
            Log.w(TAG, "sendConsumerControlReport: dropped, connectionState=${_connectionState.value} has no device")
            return
        }
        hidDevice?.sendReport(device, HidReportDescriptor.ID_CONSUMER.toInt(), byteArrayOf(usageCode))
    }

    /** Sends one System Control usage code (e.g. sleep, power down). 0x00 releases. */
    @SuppressLint("MissingPermission")
    fun sendSystemControlReport(usageCode: Byte) {
        val device = _connectionState.value.deviceOrNull()
        if (device == null) {
            Log.w(TAG, "sendSystemControlReport: dropped, connectionState=${_connectionState.value} has no device")
            return
        }
        val ok = hidDevice?.sendReport(device, HidReportDescriptor.ID_SYSTEM.toInt(), byteArrayOf(usageCode))
        Log.d(TAG, "sendSystemControlReport: usageCode=0x%02X sendReport() returned %s".format(usageCode, ok))
    }

    private fun adapterStateName(state: Int): String = when (state) {
        BluetoothAdapter.STATE_OFF -> "OFF"
        BluetoothAdapter.STATE_TURNING_ON -> "TURNING_ON"
        BluetoothAdapter.STATE_ON -> "ON"
        BluetoothAdapter.STATE_TURNING_OFF -> "TURNING_OFF"
        else -> "UNKNOWN($state)"
    }

    private fun profileStateName(state: Int): String = when (state) {
        BluetoothProfile.STATE_DISCONNECTED -> "DISCONNECTED"
        BluetoothProfile.STATE_CONNECTING -> "CONNECTING"
        BluetoothProfile.STATE_CONNECTED -> "CONNECTED"
        BluetoothProfile.STATE_DISCONNECTING -> "DISCONNECTING"
        else -> "UNKNOWN($state)"
    }

    companion object {
        private const val TAG = "BluetoothHidManager"

        const val BLUETOOTH_OFF_MESSAGE = "Bluetooth is turned off"

        const val HID_STACK_STUCK_MESSAGE = "Phone's Bluetooth keyboard service is stuck — restart your phone"
        const val NOT_SUPPORTED_MESSAGE = "This phone doesn't support acting as a Bluetooth keyboard"

        // How long to wait for the HID_DEVICE profile proxy before deciding the
        // phone doesn't have the profile. Binding normally takes well under a
        // second; 5 s leaves room for a slow stack right after Bluetooth on.
        private const val PROXY_CONNECT_TIMEOUT_MS = 5_000L
        private const val REGISTER_CONFIRM_TIMEOUT_MS = 3_000L
        private const val STATE_ON_SETTLE_MS = 500L

        // Bounded/backoff auto-reconnect tuning: 5 tries, doubling from 2s up
        // to a 30s ceiling (2s, 4s, 8s, 16s, 30s), then give up rather than
        // retry a dead link forever.
        private const val MAX_RECONNECT_ATTEMPTS = 5
        private const val INITIAL_RECONNECT_DELAY_MS = 2_000L
        private const val MAX_RECONNECT_DELAY_MS = 30_000L

        // Bounded wait for the Bluetooth stack to confirm unregisterApp()
        // actually completed before stop() gives up and closes the proxy
        // anyway, so a missing callback can't leak the registration forever.
        private const val UNREGISTER_TIMEOUT_MS = 2_000L
    }
}

/** "0F 00 00 00 00 00 00 00" - for logging the exact bytes of a report, not just its send result. */
private fun ByteArray.toHex(): String = joinToString(" ") { "%02X".format(it) }
