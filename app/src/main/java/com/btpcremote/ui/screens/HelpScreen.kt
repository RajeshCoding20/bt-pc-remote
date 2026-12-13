package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Help: answers to the common problems, each with a button to the screen
 * that fixes it where there is one. Opened from Settings and from the
 * connection error dialog's "More help".
 */
@Composable
fun HelpScreen(
    onPairNew: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenKeyboardLayout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HelpSection(
            "The PC doesn't see my phone",
            "Pair from this app: Settings → Devices → Pair a new PC. Start adding a Bluetooth " +
                "device on the PC first, then make the phone visible; it stays visible for 2 minutes.\n\n" +
                "Paired this phone with the PC before, for something else? Remove it on the PC " +
                "(Windows: Settings → Bluetooth & devices), forget the PC on this phone, then pair again.\n\n" +
                "On Devices, \"Use this phone as keyboard & mouse\" must be on.",
            buttonLabel = "Pair a new PC",
            onButton = onPairNew
        )
        HelpSection(
            "Connected, but nothing types",
            "Keys go to the window that's active on the PC: click into the place where the " +
                "text should go first.\n\n" +
                "Still nothing? On Devices, tap Disconnect, then Connect again.\n\n" +
                "Only one app at a time can be the phone's Bluetooth keyboard. If another remote " +
                "app is installed, turn its keyboard mode off.",
            buttonLabel = "Open Devices",
            onButton = onOpenDevices
        )
        HelpSection(
            "Wrong characters come out",
            "The keyboard layout in this app must match the one set on the PC, or symbols and " +
                "some letters come out wrong (for example @ and \" swap between US and UK). " +
                "Choose it in Settings → PC keyboard layout: US, US-International, UK, German, " +
                "French, Spanish or Italian.\n\n" +
                "Send Text shows how many characters it can type with the chosen layout.",
            buttonLabel = "Keyboard layout",
            onButton = onOpenKeyboardLayout
        )
        HelpSection(
            "\"Bluetooth keyboard service is stuck\"",
            "A known problem on some phones, seen on Samsung: after Bluetooth is turned off and " +
                "on, the phone's own Bluetooth keyboard service stops responding. No app can reset " +
                "it, and turning Bluetooth off and on again doesn't help. Restart the phone, then " +
                "open this app and it reconnects."
        )
        HelpSection(
            "Which computers work",
            "Touchpad, Keyboard, Send Text, Media, Present and Keep PC awake use a standard " +
                "Bluetooth keyboard and mouse, so they work on Windows, Mac and Linux.\n\n" +
                "The System controls (lock, sleep, shut down, Task Manager...) and Windows " +
                "shortcuts such as Win+Tab are for Windows only."
        )
    }
}

@Composable
private fun HelpSection(
    title: String,
    body: String,
    buttonLabel: String? = null,
    onButton: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() }
        )
        Text(body, style = MaterialTheme.typography.bodyMedium)
        if (buttonLabel != null) {
            OutlinedButton(onClick = onButton) { Text(buttonLabel) }
        }
        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
    }
}
