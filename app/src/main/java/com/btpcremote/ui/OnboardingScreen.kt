package com.btpcremote.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.btpcremote.BtPermissions

/** Where to go when onboarding ends. */
enum class OnboardingExit { PAIR_NEW, DEVICES, LATER }

/**
 * Three short first-run screens, before anything else:
 * 1. what the app does (nothing to install on the PC);
 * 2. the permissions it needs and why - requested here, with context,
 *    instead of a bare system dialog the moment the app opens;
 * 3. hand-off to the pairing wizard (or Devices, or later).
 *
 * Shown only on a fresh install (see SettingsRepository's onboarding flag).
 */
@Composable
fun OnboardingScreen(
    onPermissionsChanged: () -> Unit,
    onFinish: (OnboardingExit) -> Unit
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
            ) {
                when (page) {
                    0 -> WelcomePage()
                    1 -> PermissionsPage(onPermissionsChanged)
                    else -> ConnectPage(onFinish)
                }
            }
            PageDots(page = page, count = 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (page > 0) TextButton(onClick = { page-- }) { Text("Back") } else Box(Modifier)
                if (page < 2) Button(onClick = { page++ }) { Text("Next") }
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    BigIcon(Icons.Filled.PhoneAndroid)
    Text(
        "Your phone becomes a keyboard and mouse",
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        "Control your PC over Bluetooth: touchpad, keyboard, typing text you paste in, " +
            "media and presentation controls.",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        "Nothing to install on the PC. It sees your phone as an ordinary Bluetooth keyboard " +
            "and mouse. Works with Windows, Mac and Linux.",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PermissionsPage(onPermissionsChanged: () -> Unit) {
    val context = LocalContext.current
    // Bumped after every permission result so the rows re-read the grants.
    var refresh by remember { mutableIntStateOf(0) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val bluetoothOk = remember(refresh) { BtPermissions.hasBluetooth(context) }
    val notificationsOk = remember(refresh) { notificationPermissionGranted(context) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        askedOnce = true
        refresh++
        onPermissionsChanged()
    }
    val missing = BtPermissions.requestedAtOnboarding().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }

    BigIcon(Icons.Filled.Lock)
    Text(
        "What the app needs",
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    PermissionRow(
        icon = Icons.Filled.Bluetooth,
        // "Nearby devices" is the Android 12+ name; before that Bluetooth
        // access is granted at install, with no prompt.
        title = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Nearby devices (needed)"
        else "Bluetooth (allowed at install)",
        why = "To act as a Bluetooth keyboard and mouse and connect to your PC.",
        granted = bluetoothOk
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        PermissionRow(
            icon = Icons.Filled.Notifications,
            title = "Notifications (recommended)",
            why = "Shows whether you're connected, and Pause/Stop buttons while text is being " +
                "sent or the Jiggler is on.",
            granted = notificationsOk
        )
    }
    Text(
        "Nothing is collected or sent anywhere: the app has no internet access.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (missing.isNotEmpty()) {
        // Asked once and still missing: Android may no longer show its dialog
        // ("don't ask again"), so offer the app's settings page as well.
        Button(onClick = { launcher.launch(missing.toTypedArray()) }, modifier = Modifier.fillMaxWidth()) {
            Text("Allow")
        }
        if (askedOnce) {
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Open app settings") }
        }
    }
}

@Composable
private fun ConnectPage(onFinish: (OnboardingExit) -> Unit) {
    BigIcon(Icons.Filled.Computer)
    Text(
        "Connect your PC",
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        "Pair once: the phone becomes visible, you pick it on the PC and confirm a number on " +
            "both screens. After that it reconnects by itself.",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Button(onClick = { onFinish(OnboardingExit.PAIR_NEW) }, modifier = Modifier.fillMaxWidth()) {
        Text("Pair a PC")
    }
    OutlinedButton(onClick = { onFinish(OnboardingExit.DEVICES) }, modifier = Modifier.fillMaxWidth()) {
        Text("My PC is already paired")
    }
    TextButton(onClick = { onFinish(OnboardingExit.LATER) }, modifier = Modifier.fillMaxWidth()) {
        Text("Later")
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, why: String, granted: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(why, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Allowed",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun BigIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .size(72.dp)
    )
}

@Composable
private fun PageDots(page: Int, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Page ${page + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(8.dp)
                    .background(
                        if (i == page) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
            )
        }
    }
}

private fun notificationPermissionGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
