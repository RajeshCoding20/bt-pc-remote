package com.btpcremote.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.btpcremote.R

/**
 * The privacy policy, a public GitHub Gist (not in the source repo, which
 * is private). Its page URL stays the same when the Gist is edited. The
 * same link goes in Play Console.
 */
const val PRIVACY_POLICY_URL = "https://gist.github.com/RajeshCoding20/047962c92d0417e8b2d9a032633ad172"

/** About: version, what the app does with data, the privacy policy link. Opened from Settings. */
@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember { appVersion(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                "Version $version",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "Turns your phone into a Bluetooth keyboard and mouse for your PC.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Text(
            "No data collected. The app has no internet access: what you type and " +
                "do goes only to your own PC, over Bluetooth. The app never sends " +
                "your settings or shortcuts anywhere.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        ListItem(
            leadingContent = { Icon(Icons.Filled.PrivacyTip, contentDescription = null) },
            headlineContent = { Text("Privacy policy") },
            supportingContent = { Text("Opens in your browser") },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(onClickLabel = "open the privacy policy") {
                try {
                    uriHandler.openUri(PRIVACY_POLICY_URL)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, "No browser found. The policy is at $PRIVACY_POLICY_URL", Toast.LENGTH_LONG).show()
                } catch (e: IllegalStateException) {
                    Toast.makeText(context, "No browser found. The policy is at $PRIVACY_POLICY_URL", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

private fun appVersion(context: Context): String = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    info.versionName ?: "?"
} catch (e: Exception) {
    "?"
}
