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

    data class Error(val message: String) : ConnectionState
}

fun ConnectionState.deviceOrNull(): BluetoothDevice? = when (this) {
    is ConnectionState.Connecting -> device
    is ConnectionState.Connected -> device
    is ConnectionState.Reconnecting -> device
    else -> null
}

fun ConnectionState.isUsable(): Boolean = this is ConnectionState.Connected
