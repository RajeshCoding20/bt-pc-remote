package com.btpcremote.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.isUsable
import com.btpcremote.ui.CapturePhoneVolumeKeys
import com.btpcremote.ui.isLargeFont
import com.btpcremote.ui.touch.MotionAccumulator
import com.btpcremote.ui.touch.PointerSpeed
import kotlinx.coroutines.delay

/**
 * Presenting: big Previous / Next (Page Up / Page Down, which PowerPoint,
 * Google Slides, Keynote-in-a-browser and PDF viewers all understand),
 * start the slideshow (F5, or Shift+F5 from the current slide), black or
 * white screen (B / W, both toggles in PowerPoint and Google Slides), End
 * (Esc), an elapsed-time clock and a pad to move the mouse pointer.
 *
 * - With [phoneVolumeKeys] on, the phone's volume buttons turn slides
 *   (up = next, down = previous) while this tab is open; a held button
 *   turns one slide, not many.
 * - "Laser pointer while moving" shows PowerPoint's laser pointer (Ctrl+L)
 *   while a finger is on the pad, and the normal arrow (Ctrl+A) after.
 *   Only for a running PowerPoint slideshow: elsewhere Ctrl+L / Ctrl+A are
 *   other shortcuts (left-align, select all), so it's off by default.
 * - The phone's screen stays on while this tab is open.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresentationScreen(
    mouseSpeed: Float,
    phoneVolumeKeys: Boolean,
    onPhoneVolumeKeysChange: (Boolean) -> Unit
) {
    var laser by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    CapturePhoneVolumeKeys(enabled = phoneVolumeKeys) { up, repeat ->
        if (!HidBridge.connectionState.value.isUsable()) return@CapturePhoneVolumeKeys false
        if (!repeat) key(if (up) HidKeyCodes.KEY_PAGE_DOWN else HidKeyCodes.KEY_PAGE_UP)
        true // repeats of a held button are swallowed, not passed to the phone
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // One per line at large font sizes: side by side, "slideshow"
        // broke mid-word.
        val large = isLargeFont()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (large) 1 else 2
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    combo(0, HidKeyCodes.KEY_F5)
                    startClockIfConnected()
                }
            ) { Text("Start slideshow (F5)", textAlign = TextAlign.Center) }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    combo(HidKeyCodes.MOD_LEFT_SHIFT, HidKeyCodes.KEY_F5)
                    startClockIfConnected()
                }
            ) { Text("From this slide (Shift+F5)", textAlign = TextAlign.Center) }
        }

        // Huge, because these are pressed without looking.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(
                modifier = Modifier.weight(1f).heightIn(min = SLIDE_BUTTON_HEIGHT).fillMaxHeight(),
                contentPadding = SMALL_BUTTON_PADDING,
                onClick = { key(HidKeyCodes.KEY_PAGE_UP) }
            ) {
                SlideButtonContent(Icons.AutoMirrored.Filled.ArrowBack, "Previous")
            }
            Button(
                modifier = Modifier.weight(1.4f).heightIn(min = SLIDE_BUTTON_HEIGHT).fillMaxHeight(),
                contentPadding = SMALL_BUTTON_PADDING,
                onClick = { key(HidKeyCodes.KEY_PAGE_DOWN) }
            ) {
                SlideButtonContent(Icons.AutoMirrored.Filled.ArrowForward, "Next")
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = if (large) 1 else 3
        ) {
            OutlinedButton(modifier = Modifier.weight(1f), contentPadding = SMALL_BUTTON_PADDING, onClick = { combo(0, HidKeyCodes.letter('b' - 'a')) }) {
                Text("Black (B)", textAlign = TextAlign.Center)
            }
            OutlinedButton(modifier = Modifier.weight(1f), contentPadding = SMALL_BUTTON_PADDING, onClick = { combo(0, HidKeyCodes.letter('w' - 'a')) }) {
                Text("White (W)", textAlign = TextAlign.Center)
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                contentPadding = SMALL_BUTTON_PADDING,
                onClick = {
                    key(HidKeyCodes.KEY_ESCAPE)
                    PresentTimer.pause()
                }
            ) { Text("End (Esc)", textAlign = TextAlign.Center) }
        }

        ElapsedTimer()

        Text("Move mouse pointer", style = MaterialTheme.typography.titleSmall)
        PointerPad(
            mouseSpeed = mouseSpeed,
            laser = laser,
            modifier = Modifier.height(PAD_HEIGHT).fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = laser, role = Role.Switch, onValueChange = { laser = it }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Switch(checked = laser, onCheckedChange = null)
            Text(
                "Laser pointer while moving (PowerPoint slideshow only)",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = phoneVolumeKeys, role = Role.Switch, onValueChange = onPhoneVolumeKeysChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Switch(checked = phoneVolumeKeys, onCheckedChange = null)
            Text(
                "Phone volume buttons turn slides (up: next, down: previous)",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/** Starting the slideshow starts the clock, unless the key couldn't reach the PC. */
private fun startClockIfConnected() {
    if (HidBridge.connectionState.value.isUsable()) PresentTimer.start()
}

private fun key(usageId: Byte) = HidBridge.typeKeystroke(KeyStroke(usageId, shift = false))

private fun combo(modifiers: Byte, usageId: Byte) = HidBridge.pressKeyCombo(modifiers, usageId)

@Composable
private fun SlideButtonContent(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
        // Already large, so it doesn't grow with the system font size: at
        // the largest sizes "Previous" wouldn't fit the button any more.
        val size = with(LocalDensity.current) { 24.dp.toSp() }
        Text(label, fontSize = size, maxLines = 1, softWrap = false)
    }
}

/**
 * The presentation clock. Kept outside the screen so it keeps counting
 * while you visit another tab mid-talk; it only lives as long as the app.
 */
private object PresentTimer {
    /** When the clock was last started (elapsedRealtime), or null while stopped. */
    var startedAt by mutableStateOf<Long?>(null)
    /** Time counted before the last start. */
    var banked by mutableLongStateOf(0L)

    fun start() {
        if (startedAt == null) startedAt = SystemClock.elapsedRealtime()
    }

    fun pause() {
        startedAt?.let { banked += SystemClock.elapsedRealtime() - it }
        startedAt = null
    }

    fun reset() {
        banked = 0L
        startedAt = null
    }

    fun elapsedMs(now: Long): Long = banked + (startedAt?.let { now - it } ?: 0L)
}

@Composable
private fun ElapsedTimer() {
    val running = PresentTimer.startedAt != null
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(running) {
        now = SystemClock.elapsedRealtime()
        while (running) {
            delay(500)
            now = SystemClock.elapsedRealtime()
        }
    }
    val seconds = PresentTimer.elapsedMs(now) / 1000
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Time", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(
            "%d:%02d".format(seconds / 60, seconds % 60),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Medium
        )
        IconButton(onClick = { if (running) PresentTimer.pause() else PresentTimer.start() }) {
            Icon(
                if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (running) "Pause the clock" else "Start the clock"
            )
        }
        IconButton(onClick = { PresentTimer.reset() }) {
            Icon(Icons.Filled.Replay, contentDescription = "Reset the clock")
        }
    }
}

/**
 * Drag to move the PC's mouse pointer, at the Touchpad tab's speed. No tap
 * to click here: in a slideshow a click turns the slide. With [laser] on,
 * PowerPoint's laser pointer shows while the finger is down.
 */
@Composable
private fun PointerPad(mouseSpeed: Float, laser: Boolean, modifier: Modifier = Modifier) {
    val currentLaser by rememberUpdatedState(laser)
    Box(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
            .pointerInput(mouseSpeed) {
                val motion = MotionAccumulator()
                val factor = PointerSpeed.factor(density, mouseSpeed)
                var laserOn = false
                val laserOff = {
                    if (laserOn) combo(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('a' - 'a'))
                    laserOn = false
                }
                // The gesture can also be cut off without onDragCancel (tab
                // left mid-drag, pad rebuilt): finally still puts the arrow back.
                try {
                    detectDragGestures(
                        onDragStart = {
                            motion.reset()
                            if (currentLaser) {
                                combo(HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('l' - 'a'))
                                laserOn = true
                            }
                        },
                        onDragEnd = laserOff,
                        onDragCancel = laserOff
                    ) { change, dragAmount ->
                        change.consume()
                        motion.add(dragAmount.x * factor, dragAmount.y * factor) { dx, dy ->
                            HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)
                        }
                    }
                } finally {
                    laserOff()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (laser) "Drag to move the laser pointer" else "Drag to move the pointer",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // Centred and off the pad's edge when it wraps at large font sizes.
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

private val SLIDE_BUTTON_HEIGHT = 140.dp
private val PAD_HEIGHT = 200.dp
private val SMALL_BUTTON_PADDING = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
