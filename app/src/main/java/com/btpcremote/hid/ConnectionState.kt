package com.btpcremote.hid

import android.bluetooth.BluetoothDevice

/**
 * Single source of truth for "are we actually able to send HID reports right now".
 *
 * This is intentionally derived ONLY from real callbacks off the Bluetooth stack
 * (BluetoothHidDevice.Callback + periodic getConnectedDevices() reconciliation),
 * never from UI-side assumptions - that mismatch (UI says "Connected" while the
 * OS has silently dropped the link) is the classic bug called out in the project
 * spec, and the fix is to never let the UI hold its own belief about the link.
 */
sealed interface ConnectionState {

    /** HID Device profile not yet registered with the system, or registration failed. */
    data object Unregistered : ConnectionState

    /** Registered and advertising/waiting for a host to connect. */
    data object Idle : ConnectionState

    /** A host is in the process of connecting. */
    data class Connecting(val device: BluetoothDevice) : ConnectionState

    /** A host is connected and reports can be sent. */
    data class Connected(val device: BluetoothDevice) : ConnectionState

    /** Was connected, link dropped; auto-reconnect is being attempted. */
    data class Reconnecting(val device: BluetoothDevice) : ConnectionState

    /**
     * Something stops the remote from working. [kind] says what, so the UI
     * can react to it (e.g. offer to turn Bluetooth on) instead of parsing
     * [message], which is only for display. [device] is set for
     * [ErrorKind.CONNECTION_LOST]: the PC auto-reconnect gave up on.
     */
    data class Error(
        val kind: ErrorKind,
        val message: String,
        val device: BluetoothDevice? = null
    ) : ConnectionState
}

enum class ErrorKind {
    /** The phone's Bluetooth is switched off. */
    BLUETOOTH_OFF,

    /** The phone has no Bluetooth radio at all. */
    NO_BLUETOOTH,

    /** The "Nearby devices" (BLUETOOTH_CONNECT) permission isn't granted. */
    NO_PERMISSION,

    /** The phone has no Bluetooth HID Device profile, so it can't act as a keyboard. */
    NOT_SUPPORTED,

    /** The HID profile exists but its registration never completes (Samsung native wedge, bug 5). */
    SERVICE_STUCK,

    /** A live link dropped and auto-reconnect gave up. */
    CONNECTION_LOST
}

fun ConnectionState.deviceOrNull(): BluetoothDevice? = when (this) {
    is ConnectionState.Connecting -> device
    is ConnectionState.Connected -> device
    is ConnectionState.Reconnecting -> device
    else -> null
}

fun ConnectionState.isUsable(): Boolean = this is ConnectionState.Connected
