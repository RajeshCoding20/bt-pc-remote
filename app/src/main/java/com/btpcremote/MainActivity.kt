package com.btpcremote

import android.graphics.Color as AndroidColor
import android.app.UiModeManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.btpcremote.data.KeepScreenOn
import com.btpcremote.data.ThemeMode
import com.btpcremote.hid.ConnectionState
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
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

// enableEdgeToEdge()'s own default scrims for 3-button navigation.
private val LIGHT_SCRIM = AndroidColor.argb(0xe6, 0xFF, 0xFF, 0xFF)
private const val MAX_SPLASH_HOLD_MS = 1_000L

private val DARK_SCRIM = AndroidColor.argb(0x80, 0x1b, 0x1b, 0x1b)

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    /**
     * Holds the launch splash (Android 12+; the plain launch window before
     * that) until settings are read, instead of showing a blank frame
     * between it and the app. Given up after [MAX_SPLASH_HOLD_MS] so a
     * slow read can't keep it forever.
     */
    private fun keepSplashUntilSettingsLoad() {
        val content = findViewById<View>(android.R.id.content)
        val start = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val ready = viewModel.loadedSettings.value != null ||
                    SystemClock.uptimeMillis() - start > MAX_SPLASH_HOLD_MS
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars on every Android version (Android 15+
        // forces this at targetSdk 35+ anyway) so window insets - notably the
        // on-screen keyboard's - are reported consistently to Compose.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        keepSplashUntilSettingsLoad()
        setContent {
            // Null until DataStore is read (a split second). Nothing is drawn
            // until then, so a forced Light/Dark theme doesn't first flash
            // the default (System) one.
            val settings = viewModel.loadedSettings.collectAsState().value ?: return@setContent
            val connection by viewModel.connectionState.collectAsState()

            // Android 12+: tell the system the app's choice. It's kept across
            // launches, so the launch window (values-night theme) already
            // matches before any of this code runs. Changing it recreates
            // the activity once; saved UI state survives that.
            LaunchedEffect(settings.themeMode) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(UiModeManager::class.java).setApplicationNightMode(
                        when (settings.themeMode) {
                            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                        }
                    )
                }
            }
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status/navigation bar icons follow the app's theme, not the
            // phone's, so they stay readable on a forced Light or Dark.
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark }
                )
            }

            // A window flag, separate from Present's own view.keepScreenOn,
            // so neither turns the other off. Reconnecting counts as
            // connected, so a short link blip doesn't let the phone lock
            // mid-session; if the reconnect gives up the state becomes an
            // Error and the flag is cleared.
            val keepOn = settings.keepScreenOn == KeepScreenOn.WHILE_CONNECTED &&
                (connection is ConnectionState.Connected || connection is ConnectionState.Reconnecting)
            LaunchedEffect(keepOn) {
                if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            BtPcRemoteTheme(darkTheme = dark) {
                // Haptics off: every button reads LocalHapticFeedback, so one
                // do-nothing stand-in here silences them all.
                val haptics = if (settings.hapticsEnabled) LocalHapticFeedback.current else NoHaptics
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    AppScreen(viewModel)
                }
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
