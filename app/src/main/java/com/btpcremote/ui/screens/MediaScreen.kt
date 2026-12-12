package com.btpcremote.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.ConsumerControlCodes
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.isUsable
import com.btpcremote.ui.CapturePhoneVolumeKeys
import kotlinx.coroutines.delay

/**
 * Media controls. Play/Pause, tracks, Stop and volume are USB HID Consumer
 * Control usages (page 0x0C, [com.btpcremote.hid.HidReportDescriptor.ID_CONSUMER]),
 * which the PC's media system handles whichever window has focus. Seek and
 * Fullscreen have no such usage, so they're plain keys (← / → and F) for
 * the player window in front: what they do depends on the player.
 *
 * [isPlaying] is a local guess, not real playback state: Bluetooth HID is
 * send-only, so the app can't ask the PC what's playing, and it never
 * shows an invented track title for the same reason.
 *
 * With [phoneVolumeKeys] on, the phone's own volume buttons change the PC's
 * volume while this tab is open and connected (see [CapturePhoneVolumeKeys]).
 */
@Composable
fun MediaScreen(
    phoneVolumeKeys: Boolean,
    onPhoneVolumeKeysChange: (Boolean) -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }

    CapturePhoneVolumeKeys(enabled = phoneVolumeKeys) { up, _ ->
        if (!HidBridge.connectionState.value.isUsable()) return@CapturePhoneVolumeKeys false
        media(if (up) ConsumerControlCodes.VOLUME_INCREMENT else ConsumerControlCodes.VOLUME_DECREMENT)
        true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        SpinningDisc(spinning = isPlaying)

        // Tracks and Play/Pause.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            FilledTonalIconButton(
                onClick = { media(ConsumerControlCodes.SCAN_PREVIOUS_TRACK) },
                modifier = Modifier.size(64.dp)
            ) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track", modifier = Modifier.size(32.dp))
            }
            FilledIconButton(
                onClick = {
                    isPlaying = !isPlaying
                    media(ConsumerControlCodes.PLAY_PAUSE)
                },
                modifier = Modifier.size(88.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = "Play or pause",
                    modifier = Modifier.size(44.dp)
                )
            }
            FilledTonalIconButton(
                onClick = { media(ConsumerControlCodes.SCAN_NEXT_TRACK) },
                modifier = Modifier.size(64.dp)
            ) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next track", modifier = Modifier.size(32.dp))
            }
        }

        // Seek and Stop.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            RepeatOnHoldIconButton(Icons.Filled.Replay10, "Seek back (left arrow key)") {
                key(HidKeyCodes.KEY_LEFT_ARROW)
            }
            FilledTonalIconButton(
                onClick = {
                    isPlaying = false
                    media(ConsumerControlCodes.STOP)
                },
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop", modifier = Modifier.size(28.dp))
            }
            RepeatOnHoldIconButton(Icons.Filled.Forward10, "Seek forward (right arrow key)") {
                key(HidKeyCodes.KEY_RIGHT_ARROW)
            }
        }

        // Volume: big, hold to keep changing.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RepeatOnHoldButton(Icons.Filled.VolumeDown, "Vol −", "Volume down") {
                media(ConsumerControlCodes.VOLUME_DECREMENT)
            }
            FilledTonalIconButton(
                onClick = { media(ConsumerControlCodes.MUTE) },
                modifier = Modifier.size(64.dp)
            ) {
                Icon(Icons.Filled.VolumeOff, contentDescription = "Mute", modifier = Modifier.size(28.dp))
            }
            RepeatOnHoldButton(Icons.Filled.VolumeUp, "Vol +", "Volume up") {
                media(ConsumerControlCodes.VOLUME_INCREMENT)
            }
        }

        OutlinedButton(onClick = { HidBridge.pressKeyCombo(0, HidKeyCodes.letter('f' - 'a')) }) {
            Icon(Icons.Filled.Fullscreen, contentDescription = null)
            Text(" Fullscreen (F)")
        }

        Text(
            "Seek and Fullscreen press keys in the player window on the PC (← → and F). " +
                "How far seek jumps depends on the player: 5 s on YouTube, 10 s on Netflix.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        // Whole row toggles (switch + words), not just the switch.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = phoneVolumeKeys, role = Role.Switch, onValueChange = onPhoneVolumeKeysChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Switch(checked = phoneVolumeKeys, onCheckedChange = null)
            Text(
                "Phone volume buttons change the PC's volume while Media is open",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun media(usage: Byte) = HidBridge.pressConsumerControl(usage)

private fun key(usageId: Byte) = HidBridge.typeKeystroke(KeyStroke(usageId, shift = false))

/**
 * Hold to repeat: a tap sends [action] once (through onClick, so screen
 * readers work too); holding repeats it every [REPEAT_EVERY_MS] after
 * [REPEAT_AFTER_MS], plus the one on release, like holding a key. The
 * repeats only depend on the press state, so a press that gets cancelled
 * (finger slides off, the tab scrolls) just stops; it can't affect the next tap.
 */
@Composable
private fun rememberRepeatOnHold(action: () -> Unit): Pair<MutableInteractionSource, () -> Unit> {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        delay(REPEAT_AFTER_MS)
        while (true) {
            currentAction()
            delay(REPEAT_EVERY_MS)
        }
    }
    return interaction to { currentAction() }
}

@Composable
private fun RowScope.RepeatOnHoldButton(icon: ImageVector, label: String, description: String, action: () -> Unit) {
    val (interaction, onClick) = rememberRepeatOnHold(action)
    FilledTonalButton(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 72.dp)
            .semantics { contentDescription = description }
    ) {
        // Icon above the word, so the word still fits at the largest font sizes.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun RepeatOnHoldIconButton(icon: ImageVector, description: String, action: () -> Unit) {
    val (interaction, onClick) = rememberRepeatOnHold(action)
    FilledTonalIconButton(onClick = onClick, interactionSource = interaction, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(28.dp))
    }
}

/** A small spinning-record picture; there's no real album art (see [MediaScreen]). */
@Composable
private fun SpinningDisc(spinning: Boolean) {
    // The animation only exists while spinning, so a still disc costs no frames.
    val rotation = if (spinning) discRotation() else 0f
    Box(
        modifier = Modifier
            .size(96.dp)
            .rotate(rotation)
            .background(
                brush = Brush.radialGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun discRotation(): Float {
    val transition = rememberInfiniteTransition(label = "disc")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 5000, easing = LinearEasing), RepeatMode.Restart),
        label = "discRotation"
    )
    return rotation
}

private const val REPEAT_AFTER_MS = 400L
private const val REPEAT_EVERY_MS = 120L
