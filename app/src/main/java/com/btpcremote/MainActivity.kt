package com.btpcremote

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.btpcremote.ui.AppScreen
import com.btpcremote.ui.AppViewModel
import com.btpcremote.ui.PhoneVolumeKeys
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

    // The phone's volume buttons go to the open tab when it asks for them
    // (Media: PC volume). A press the tab takes is swallowed, release
    // included, so the phone's own volume doesn't change too; holding the
    // button repeats through the system's own key repeat.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> true
            KeyEvent.KEYCODE_VOLUME_DOWN -> false
            else -> return super.dispatchKeyEvent(event)
        }
        val handler = PhoneVolumeKeys.handler ?: return super.dispatchKeyEvent(event)
        // A press the tab didn't take (e.g. not connected) changes the
        // phone's volume as usual, and so does its release. A release
        // follows its own press's result; if the tab changes in between,
        // only that one release is judged by the old result, which is
        // harmless (the volume changes on the press, not the release).
        if (event.action == KeyEvent.ACTION_DOWN) PhoneVolumeKeys.lastPressTaken = handler(up, event.repeatCount > 0)
        return PhoneVolumeKeys.lastPressTaken || super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        // Covers a grant made in system Settings while the app was in the
        // background, re-reads notification/battery status, and starts the
        // service on a normal launch.
        viewModel.onPermissionsMaybeChanged()
    }
}
