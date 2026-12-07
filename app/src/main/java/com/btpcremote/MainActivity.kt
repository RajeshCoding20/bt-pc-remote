package com.btpcremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.btpcremote.ui.AppScreen
import com.btpcremote.ui.AppViewModel
import com.btpcremote.ui.theme.BtPcRemoteTheme

/**
 * Hosts the Compose UI. Runtime permissions are not requested here: the
 * first-run onboarding asks for them with an explanation (see
 * OnboardingScreen), and a permission revoked later shows the
 * PermissionBanner. Starting the service is owned by
 * [AppViewModel.onPermissionsMaybeChanged], which only starts it once the
 * Bluetooth permissions are actually granted (and the remote is enabled).
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars on every Android version (Android 15+
        // forces this at targetSdk 35+ anyway) so window insets - notably the
        // on-screen keyboard's - are reported consistently to Compose.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BtPcRemoteTheme {
                AppScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Covers a grant made in system Settings while the app was in the
        // background, re-reads notification/battery status, and starts the
        // service on a normal launch.
        viewModel.onPermissionsMaybeChanged()
    }
}
