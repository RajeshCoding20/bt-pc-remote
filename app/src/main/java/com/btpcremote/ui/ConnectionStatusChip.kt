package com.btpcremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.ConnectionState
import com.btpcremote.ui.theme.ConnectedGreen
import com.btpcremote.ui.theme.ConnectingAmber
import com.btpcremote.ui.theme.DisconnectedGray

/** Renders exactly what [ConnectionState] says - never an independent UI-held belief. */
@Composable
fun ConnectionStatusChip(state: ConnectionState) {
    val (color, label) = when (state) {
        is ConnectionState.Connected -> ConnectedGreen to "Connected"
        is ConnectionState.Connecting -> ConnectingAmber to "Connecting…"
        is ConnectionState.Reconnecting -> ConnectingAmber to "Reconnecting…"
        is ConnectionState.Idle -> DisconnectedGray to "Waiting for PC"
        is ConnectionState.Unregistered -> DisconnectedGray to "Service off"
        is ConnectionState.Error -> MaterialTheme.colorScheme.error to state.message
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}
