package com.btpcremote

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Single place that knows which runtime permissions Bluetooth HID needs.
 * Everything that starts the foreground service or touches discoverability
 * checks here first: on Android 14+ a `connectedDevice` foreground service
 * started without BLUETOOTH_CONNECT throws a SecurityException from
 * startForeground(), crashing the app.
 */
object BtPermissions {

    /** Permissions Bluetooth HID itself needs - required to start the service. Empty below API 31. */
    fun bluetooth(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
    }

    /** Everything requested up front: Bluetooth plus the (optional) notification prompt. */
    fun requestedAtLaunch(): List<String> = buildList {
        addAll(bluetooth())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun hasBluetooth(context: Context): Boolean = bluetooth().all { isGranted(context, it) }

    /** Needed for ACTION_REQUEST_DISCOVERABLE on API 31+. */
    fun hasAdvertise(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            isGranted(context, Manifest.permission.BLUETOOTH_ADVERTISE)

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
