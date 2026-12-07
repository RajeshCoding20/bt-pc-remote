package com.btpcremote.hid

import android.bluetooth.BluetoothDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide bridge between [com.btpcremote.service.BtRemoteHidService]
 * (which owns the live [BluetoothHidManager]) and the Compose UI, which never
 * talks to Bluetooth APIs directly.
 *
 * The UI only ever reads [connectionState] and calls the send* functions here;
 * it never sets its own "connected" flag, so it can't drift from what the
 * Bluetooth stack is actually doing. When the service isn't running, send
 * calls are simply no-ops.
 */
object HidBridge {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Unregistered)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    /** Re-fired from [BluetoothHidManager.deviceUnbonded] so the UI can refresh its bonded-device list. */
    private val _deviceUnbonded = MutableSharedFlow<BluetoothDevice>(extraBufferCapacity = 1)
    val deviceUnbonded: SharedFlow<BluetoothDevice> = _deviceUnbonded

    private var manager: BluetoothHidManager? = null

    fun attach(manager: BluetoothHidManager, scope: CoroutineScope) {
        this.manager = manager
        scope.launch {
            manager.connectionState.collect { _connectionState.value = it }
        }
        scope.launch {
            manager.deviceUnbonded.collect { _deviceUnbonded.emit(it) }
        }
    }

    fun detach() {
        manager = null
        _connectionState.value = ConnectionState.Unregistered
    }

    val isServiceRunning: Boolean get() = manager != null

    fun sendKeyboardReport(modifiers: Byte, keyCodes: ByteArray) {
        manager?.sendKeyboardReport(modifiers, keyCodes)
    }

    fun releaseAllKeys() {
        manager?.releaseAllKeys()
    }

    fun sendMouseReport(buttons: Byte, dx: Byte, dy: Byte, wheel: Byte) {
        manager?.sendMouseReport(buttons, dx, dy, wheel)
    }

    /** Sends one keystroke (key down with its Shift/AltGr held) then releases all keys. */
    fun typeKeystroke(stroke: KeyStroke) {
        sendKeyboardReport(stroke.modifiers, byteArrayOf(stroke.usageId))
        releaseAllKeys()
    }

    /**
     * Presses a shortcut (e.g. Ctrl+C, or a single letter key with no
     * modifiers) and immediately releases it. [usageId] is a US key
     * position; it's translated to the PC's layout (see
     * [PcKeyboard.shortcutKey]), so Ctrl+Z is still Undo on a German PC.
     * Not for typing text - that goes through [typeKeystroke] with strokes
     * already worked out for the layout.
     */
    fun pressKeyCombo(modifiers: Byte, usageId: Byte) {
        sendKeyboardReport(modifiers, byteArrayOf(PcKeyboard.shortcutKey(usageId)))
        releaseAllKeys()
    }

    /**
     * Same as [pressKeyCombo], but with a short pacing gap between the press
     * and release reports instead of sending them back-to-back. Needed for
     * combos a system-level hotkey hook has to actually register (e.g.
     * Win+PrintScreen for Screenshot) - two Bluetooth HID reports with zero
     * gap between them can arrive out of order or get coalesced, the same
     * failure mode already documented and paced-around elsewhere in this file
     * (see the autoscroll-while-sending note in AppViewModel.sendTextToLaptop).
     * A plain press/release with no delay is fine for ordinary typed keys,
     * which is why [pressKeyCombo] itself is left as-is.
     */
    suspend fun pressKeyComboPaced(modifiers: Byte, usageId: Byte, gapMs: Long = 20L) {
        sendKeyboardReport(modifiers, byteArrayOf(PcKeyboard.shortcutKey(usageId)))
        kotlinx.coroutines.delay(gapMs)
        releaseAllKeys()
    }

    /** Presses one Consumer Control key (media transport) and immediately releases it. */
    fun pressConsumerControl(usageCode: Byte) {
        manager?.sendConsumerControlReport(usageCode)
        manager?.sendConsumerControlReport(ConsumerControlCodes.NONE)
    }

    /** Presses one System Control key (power action) and immediately releases it. */
    fun pressSystemControl(usageCode: Byte) {
        manager?.sendSystemControlReport(usageCode)
        manager?.sendSystemControlReport(SystemControlCodes.NONE)
    }

    /** Explicitly (re)connects to a bonded device, e.g. from the Settings device list. */
    fun connectToDevice(device: BluetoothDevice) {
        manager?.connect(device)
    }

    /** Disconnects from the current PC without triggering auto-reconnect. */
    fun disconnect() {
        manager?.disconnect()
    }
}
