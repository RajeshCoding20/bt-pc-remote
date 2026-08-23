package com.btpcremote.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.ConsumerControlCodes
import com.btpcremote.hid.HidBridge

/**
 * Media transport controls, sent as USB HID Consumer Control usages (page
 * 0x0C) over [com.btpcremote.hid.HidReportDescriptor.ID_CONSUMER] -
 * a separate report collection from the keyboard/mouse combo, so these don't
 * interfere with anything typed on the Keyboard tab.
 *
 * Styled like an actual player rather than a grid of flat buttons: a
 * spinning-disc visual, a large central Play/Pause, and prev/next flanking
 * it. [isPlaying] is a local, optimistic guess, not real playback state -
 * Bluetooth HID is send-only (see the project's one-way-link notes elsewhere
 * in this codebase), so there's no way to ask the PC what's actually
 * playing, and this deliberately never fabricates a track title/artist for
 * the same reason - showing invented metadata would look like a real "now
 * playing" readout the app doesn't actually have.
 */
@Composable
fun MediaScreen() {
    var isPlaying by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "disc")
    val discRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "discRotation"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AlbumDisc(rotationDegrees = if (isPlaying) discRotation else 0f)

        Text(
            "Bluetooth Media Remote",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 24.dp, bottom = 40.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            FilledTonalIconButton(
                onClick = { HidBridge.pressConsumerControl(ConsumerControlCodes.SCAN_PREVIOUS_TRACK) },
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track", modifier = Modifier.size(28.dp))
            }

            FilledIconButton(
                onClick = {
                    isPlaying = !isPlaying
                    HidBridge.pressConsumerControl(ConsumerControlCodes.PLAY_PAUSE)
                },
                modifier = Modifier.size(88.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(44.dp)
                )
            }

            FilledTonalIconButton(
                onClick = { HidBridge.pressConsumerControl(ConsumerControlCodes.SCAN_NEXT_TRACK) },
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next track", modifier = Modifier.size(28.dp))
            }
        }

        Row(
            modifier = Modifier
                .padding(top = 40.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { HidBridge.pressConsumerControl(ConsumerControlCodes.VOLUME_DECREMENT) }) {
                Icon(Icons.Filled.VolumeDown, contentDescription = "Volume down")
            }
            IconButton(onClick = { HidBridge.pressConsumerControl(ConsumerControlCodes.MUTE) }) {
                Icon(Icons.Filled.VolumeOff, contentDescription = "Mute")
            }
            IconButton(onClick = { HidBridge.pressConsumerControl(ConsumerControlCodes.VOLUME_INCREMENT) }) {
                Icon(Icons.Filled.VolumeUp, contentDescription = "Volume up")
            }
        }
    }
}

/**
 * A stylized vinyl-record stand-in for real album art (there is none - see
 * [MediaScreen]'s kdoc): a radial-gradient disc with a smaller "label" circle
 * in the middle, rotating continuously while [rotationDegrees] is being
 * animated (i.e. while playing) and frozen otherwise.
 */
@Composable
private fun AlbumDisc(rotationDegrees: Float) {
    Box(
        modifier = Modifier
            .size(200.dp)
            .rotate(rotationDegrees)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primaryContainer
                    )
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
