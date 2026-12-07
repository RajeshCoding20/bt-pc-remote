package com.btpcremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Lends the phone's volume buttons to the open tab. [MainActivity][com.btpcremote.MainActivity]
 * asks [handler] about every volume-button press; it returns true if it
 * used the press (then the phone's own volume doesn't change). Only one
 * tab is on screen at a time, so one handler is enough.
 */
object PhoneVolumeKeys {
    /**
     * Called with true for volume up, false for down, and whether this is a
     * held button's automatic repeat. Null: the buttons work as normal.
     */
    @Volatile
    var handler: ((up: Boolean, repeat: Boolean) -> Boolean)? = null

    /** Whether the last press was used, so its release is swallowed too. */
    @Volatile
    var lastPressTaken = false
}

/**
 * While this is in the composition and [enabled], the phone's volume
 * buttons call [onKey] instead of changing the phone's volume. [onKey]
 * returns false to let a press through (e.g. while not connected).
 * Released when the tab is left, so other tabs keep normal volume buttons.
 */
@Composable
fun CapturePhoneVolumeKeys(enabled: Boolean, onKey: (up: Boolean, repeat: Boolean) -> Boolean) {
    val currentOnKey by rememberUpdatedState(onKey)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val h: (Boolean, Boolean) -> Boolean = { up, repeat -> currentOnKey(up, repeat) }
        PhoneVolumeKeys.handler = h
        onDispose { if (PhoneVolumeKeys.handler === h) PhoneVolumeKeys.handler = null }
    }
}
