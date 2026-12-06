package com.btpcremote.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.btpcremote.BtPermissions

/**
 * Shown while the Bluetooth runtime permissions are missing, so a denial at
 * first launch isn't a dead end. "Grant" re-opens the system dialog; once
 * Android stops showing that dialog (denied twice / "don't ask again"), the
 * button switches to opening this app's system settings page instead.
 */
@Composable
fun PermissionBanner(onPermissionsMaybeChanged: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onPermissionsMaybeChanged()
        val activity = context.findActivity()
        // Denied and Android won't show a rationale any more = the dialog
        // will no longer appear; only system Settings can grant it now.
        permanentlyDenied = activity != null && results.any { (permission, granted) ->
            !granted && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Bluetooth permission needed", style = MaterialTheme.typography.titleSmall)
            Text(
                if (permanentlyDenied) {
                    "Android won't ask again. Open app settings → Permissions → Nearby devices and allow it."
                } else {
                    "The remote can't connect to your PC without the \"Nearby devices\" permission."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = {
                if (permanentlyDenied) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                    )
                } else {
                    launcher.launch(BtPermissions.bluetooth().toTypedArray())
                }
            }) {
                Text(if (permanentlyDenied) "Open app settings" else "Grant permission")
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
