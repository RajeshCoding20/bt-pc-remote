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

    /** Everything onboarding asks for: Bluetooth plus the (optional) notification permission. */
    fun requestedAtOnboarding(): List<String> = buildList {
        addAll(bluetooth())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun hasBluetooth(context: Context): Boolean = bluetooth().all { isGranted(context, it) }

    /**
     * What "Make phone visible" needs that's still missing: on API 31+ both
     * BLUETOOTH_ADVERTISE (for the request itself) and BLUETOOTH_CONNECT
     * (the system's visibility screen refuses callers without it -
     * "Permission Denial" in the log). Asking for ADVERTISE alone grants
     * only ADVERTISE, so both must be requested together.
     */
    fun missingForVisibility(context: Context): List<String> =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            emptyList()
        } else {
            listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
                .filterNot { isGranted(context, it) }
        }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
