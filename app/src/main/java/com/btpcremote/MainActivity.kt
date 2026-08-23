package com.btpcremote

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.btpcremote.data.SettingsRepository
import com.btpcremote.service.BtRemoteHidService
import com.btpcremote.ui.AppScreen
import com.btpcremote.ui.theme.BtPcRemoteTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Hosts the Compose UI and gates the always-on foreground HID service behind
 * the runtime permissions it needs. The service itself never asks for
 * permissions - by the time [BtRemoteHidService.start] is called here, the
 * permissions Bluetooth actually needs are already granted.
 */
class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        results.forEach { (permission, granted) -> Log.d(TAG, "Permission result: $permission granted=$granted") }
        startServiceIfBluetoothPermissionsGranted()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestRequiredPermissionsThenStartService()

        setContent {
            BtPcRemoteTheme {
                AppScreen()
            }
        }
    }

    private fun requestRequiredPermissionsThenStartService() {
        val required = requiredPermissions()
        val missing = required.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        Log.d(TAG, "Required permissions: $required, missing: $missing")
        if (missing.isEmpty()) {
            startServiceIfBluetoothPermissionsGranted()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    /**
     * Starts the HID service as soon as the permissions Bluetooth itself needs
     * are granted. Notifications are requested alongside them for UX (so the
     * status notification can show immediately) but are NOT required to start
     * the service - denying that one prompt used to silently block the whole
     * HID service from ever starting, which looked identical to a Bluetooth
     * failure from the UI's point of view.
     *
     * Also gated on the persisted "remote enabled" flag: without this check,
     * every app open would unconditionally restart the service even after the
     * user explicitly turned it off (e.g. to free up the phone's one-app-at-a-
     * time HID Device profile slot for another Bluetooth HID app) - silently
     * undoing that choice the next time they opened this app.
     */
    private fun startServiceIfBluetoothPermissionsGranted() {
        val bluetoothGranted = bluetoothPermissions().all {
            checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
        Log.d(TAG, "startServiceIfBluetoothPermissionsGranted: bluetoothGranted=$bluetoothGranted")
        if (!bluetoothGranted) {
            Log.w(TAG, "Bluetooth permissions not granted - HID service not started")
            return
        }
        lifecycleScope.launch {
            val remoteEnabled = SettingsRepository(applicationContext).settings.first().remoteEnabled
            Log.d(TAG, "startServiceIfBluetoothPermissionsGranted: remoteEnabled=$remoteEnabled")
            if (remoteEnabled) {
                BtRemoteHidService.start(this@MainActivity)
            }
        }
    }

    /** Permissions Bluetooth HID itself needs - required to start the service. */
    private fun bluetoothPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
        }
    }

    /** Everything requested up front, including the notification prompt (optional, see above). */
    private fun requiredPermissions(): List<String> = buildList {
        addAll(bluetoothPermissions())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
