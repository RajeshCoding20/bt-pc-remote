package com.btpcremote

import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.btpcremote.ui.AppScreen
import com.btpcremote.ui.AppViewModel
import com.btpcremote.ui.theme.BtPcRemoteTheme

/**
 * Hosts the Compose UI and asks for the runtime permissions the HID service
 * needs. Starting the service itself is owned by
 * [AppViewModel.onPermissionsMaybeChanged], which only ever starts it once
 * the Bluetooth permissions are actually granted (and the user has the remote
 * enabled) - the notification permission is requested alongside for UX but
 * never blocks the service.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        results.forEach { (permission, granted) -> Log.d(TAG, "Permission result: $permission granted=$granted") }
        viewModel.onPermissionsMaybeChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars on every Android version (Android 15+
        // forces this at targetSdk 35+ anyway) so window insets - notably the
        // on-screen keyboard's - are reported consistently to Compose.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            val missing = BtPermissions.requestedAtLaunch().filter {
                checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
            }
            Log.d(TAG, "Missing permissions at launch: $missing")
            if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
        }

        setContent {
            BtPcRemoteTheme {
                AppScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Covers a grant made in system Settings while the app was in the
        // background, and starts the service on a normal launch.
        viewModel.onPermissionsMaybeChanged()
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
