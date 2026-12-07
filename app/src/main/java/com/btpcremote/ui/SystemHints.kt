package com.btpcremote.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * One-line hint while the app's notifications are off: without them the
 * user loses the connection status and the Pause/Stop buttons for Send Text
 * and the Jiggler. Closable (remembered); [onTurnOn] asks for the permission
 * or opens the notification settings (see AppScreen).
 */
@Composable
fun NotificationsHintBar(onTurnOn: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Notifications are off: no connection status or Pause/Stop buttons.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onTurnOn) { Text("Turn on") }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close notifications hint")
            }
        }
    }
}

/**
 * Shown once connected, while Android still applies battery optimization to
 * the app. Samsung, Xiaomi and OnePlus kill foreground services anyway,
 * which shows up as "it disconnects overnight". Opens the app's own system
 * page (Battery -> Unrestricted lives there on Android 12+) and a
 * per-manufacturer guide. Doesn't use the one-tap
 * REQUEST_IGNORE_BATTERY_OPTIMIZATIONS popup: Google Play restricts that
 * permission (decision recorded in HANDOFF.md).
 */
@Composable
fun BatteryHintCard(onOpenSettings: () -> Unit, onOpenGuide: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Stay connected in the background", style = MaterialTheme.typography.titleSmall)
            Text(
                "Your phone may close the connection to save battery. In the app's settings, " +
                    "tap Battery and choose Unrestricted.",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onOpenSettings) { Text("Battery settings") }
                TextButton(onClick = onOpenGuide) { Text("Guide for my phone") }
                TextButton(onClick = onDismiss) { Text("Not now") }
            }
        }
    }
}

/** This app's notification settings page. */
fun openAppNotificationSettings(context: Context) {
    startSafely(
        context,
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    )
}

/** This app's system "App info" page (Battery -> Unrestricted is in there). */
fun openAppDetailsSettings(context: Context) {
    startSafely(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    )
}

/**
 * dontkillmyapp.com's page for this phone's maker (it has per-vendor steps
 * for keeping apps alive). Only the manufacturer name goes into the URL,
 * nothing about the user. Opens in the browser.
 */
fun openBatteryGuide(context: Context) {
    val vendor = Build.MANUFACTURER.lowercase().filter { it.isLetterOrDigit() }
    val url = if (vendor in KNOWN_GUIDE_VENDORS) "https://dontkillmyapp.com/$vendor" else "https://dontkillmyapp.com/"
    startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private val KNOWN_GUIDE_VENDORS = setOf(
    "samsung", "xiaomi", "oneplus", "huawei", "oppo", "vivo", "realme", "nokia",
    "sony", "asus", "motorola", "google", "lenovo", "meizu", "tecno", "infinix", "honor"
)

private fun startSafely(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Settings page or browser missing on this build - nothing better to do.
    }
}
