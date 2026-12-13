package com.btpcremote.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.MouseButtons
import com.btpcremote.ui.isLargeFont
import com.btpcremote.ui.rememberRepeatOnHold
import com.btpcremote.ui.rememberTouchExplorationEnabled
import com.btpcremote.ui.touch.MotionAccumulator
import com.btpcremote.ui.touch.PointerSpeed
import com.btpcremote.ui.touch.TouchpadGestures
import kotlin.math.roundToInt

/**
 * Cursor pad. One finger: drag to move, tap to left-click, hold still then
 * drag to drag (left button held), hold still and lift to right-click. Two
 * fingers: move to scroll, tap to right-click. See [TouchpadGestures].
 */
@Composable
fun TouchpadScreen(
    mouseSpeed: Float,
    scrollSpeed: Float,
    reverseScroll: Boolean,
    pointerButtons: Boolean
) {
    // TalkBack takes the pad's drags for itself, so the arrow buttons show
    // while it's on whatever the setting says.
    val talkBackOn = rememberTouchExplorationEnabled()
    val largeFont = isLargeFont()
    val showPointerButtons = pointerButtons || talkBackOn
    // The Jiggler used to be the first row here; it's a keep-PC-awake
    // utility, not touchpad input, so it moved to the System tab.
    val haptic = LocalHapticFeedback.current
    // Landscape: the buttons go in a column beside the pad, so the pad gets
    // the full height instead of what's left under them (nothing, on a phone).
    val sideButtons = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (sideButtons) 8.dp else 16.dp, bottom = if (sideButtons) 8.dp else 16.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = if (sideButtons) 0.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                    .pointerInput(mouseSpeed, scrollSpeed, reverseScroll) {
                        touchpadGestures(mouseSpeed, scrollSpeed, reverseScroll) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    // For TalkBack: double-tap left-clicks; right and double
                    // click are in its Actions menu. Moving is the arrow
                    // buttons' job.
                    .clearAndSetSemantics {
                        contentDescription = "Touchpad"
                        onClick(label = "left-click on the PC") { click(MouseButtons.LEFT); true }
                        customActions = listOf(
                            CustomAccessibilityAction("Right-click on the PC") { click(MouseButtons.RIGHT); true },
                            CustomAccessibilityAction("Double-click on the PC") {
                                click(MouseButtons.LEFT); click(MouseButtons.LEFT); true
                            }
                        )
                    },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // At large font sizes the full hint ran off the bottom of the
                // pad mid-sentence; just the first line there.
                Text(
                    if (largeFont) "Drag to move  •  Tap to click"
                    else "Drag to move  •  Tap to click\n" +
                        "Two fingers: scroll, or tap to right-click\n" +
                        "Hold, then drag to drag  •  Hold and lift to right-click",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            ScrollStrip(scrollSpeed = scrollSpeed, reverseScroll = reverseScroll)

            if (sideButtons) {
                Column(
                    modifier = Modifier.width(SIDE_BUTTONS_WIDTH).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showPointerButtons) PointerButtons(mouseSpeed = mouseSpeed)
                    ClickButton("Left Click", MouseButtons.LEFT, Modifier.weight(1f).fillMaxWidth())
                    ClickButton("Right Click", MouseButtons.RIGHT, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }

        if (sideButtons) return@Column

        if (showPointerButtons) {
            PointerButtons(
                mouseSpeed = mouseSpeed,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
            )
        }

        // At least 56dp tall, taller when a label wraps at large font
        // sizes ("Right" over "Click" instead of cut to "Right").
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClickButton("Left Click", MouseButtons.LEFT, Modifier.weight(1f).heightIn(min = 56.dp).fillMaxHeight())
            ClickButton("Right Click", MouseButtons.RIGHT, Modifier.weight(1f).heightIn(min = 56.dp).fillMaxHeight())
        }
    }
}

@Composable
private fun ClickButton(label: String, button: Byte, modifier: Modifier) {
    Button(
        modifier = modifier,
        contentPadding = CLICK_BUTTON_PADDING,
        onClick = { click(button) }
    ) { Text(label, textAlign = TextAlign.Center) }
}

private val CLICK_BUTTON_PADDING = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

/** Landscape button column: wide enough for the four arrow buttons at 48dp. */
private val SIDE_BUTTONS_WIDTH = 224.dp

private fun click(button: Byte) {
    HidBridge.sendMouseReport(button, 0, 0, 0)
    HidBridge.sendMouseReport(0, 0, 0, 0)
}

/**
 * Left/Up/Down/Right buttons that step the PC's cursor: a tap moves it
 * [POINTER_STEP_DP] (scaled by Mouse speed, like a finger moving that far
 * on the pad), holding keeps it moving. For TalkBack users, who can't drag
 * on the pad, and anyone who wants fine steps (Settings switch).
 */
@Composable
private fun PointerButtons(mouseSpeed: Float, modifier: Modifier = Modifier) {
    val step = (POINTER_STEP_DP * PointerSpeed.COUNTS_PER_DP * mouseSpeed).roundToInt().coerceIn(1, 127)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PointerButton(Icons.Filled.KeyboardArrowLeft, "Move pointer left") { move(-step, 0) }
        PointerButton(Icons.Filled.KeyboardArrowUp, "Move pointer up") { move(0, -step) }
        PointerButton(Icons.Filled.KeyboardArrowDown, "Move pointer down") { move(0, step) }
        PointerButton(Icons.Filled.KeyboardArrowRight, "Move pointer right") { move(step, 0) }
    }
}

@Composable
private fun RowScope.PointerButton(icon: ImageVector, description: String, action: () -> Unit) {
    val (interaction, onClick) = rememberRepeatOnHold(everyMs = POINTER_REPEAT_MS, action = action)
    FilledTonalIconButton(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .weight(1f)
            .height(56.dp)
    ) { Icon(icon, contentDescription = description) }
}

private fun move(dx: Int, dy: Int) = HidBridge.sendMouseReport(0, dx.toByte(), dy.toByte(), 0)

/**
 * Narrow strip along the right edge of the touchpad surface, dedicated to
 * scrolling - the same spot a real laptop trackpad reserves for a scroll
 * gutter. Drag up/down anywhere on it; the up/down chevrons are just a static
 * hint of what it does; they don't need to be tapped precisely.
 */
@Composable
private fun ScrollStrip(scrollSpeed: Float, reverseScroll: Boolean) {
    Column(
        modifier = Modifier
            .width(44.dp)
            .fillMaxHeight()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .pointerInput(scrollSpeed, reverseScroll) {
                // Without carrying the remainder, any drag slower than
                // WHEEL_DRAG_DIVISOR px per event never scrolled at all.
                val wheelMotion = MotionAccumulator()
                detectVerticalDragGestures(onDragStart = { wheelMotion.reset() }) { change, dragAmount ->
                    change.consume()
                    wheelMotion.addWheel(wheelSteps(dragAmount, scrollSpeed, reverseScroll)) { wheel ->
                        HidBridge.sendMouseReport(0, 0, 0, wheel.toByte())
                    }
                }
            }
            // One TalkBack item with its own actions (in TalkBack's Actions
            // menu), instead of two arrow labels that did nothing when
            // double-tapped.
            .clearAndSetSemantics {
                contentDescription = "Scroll strip"
                customActions = listOf(
                    CustomAccessibilityAction("Scroll up on the PC") { HidBridge.sendMouseReport(0, 0, 0, ACCESSIBILITY_SCROLL_STEPS); true },
                    CustomAccessibilityAction("Scroll down on the PC") { HidBridge.sendMouseReport(0, 0, 0, (-ACCESSIBILITY_SCROLL_STEPS).toByte()); true }
                )
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Runs the pad's gestures: feeds every pointer event to [TouchpadGestures]
 * and sends what it decides as mouse reports. Waits for the hold deadline
 * with a timeout so a finger held perfectly still (no events) still becomes
 * a hold. If the pad leaves the screen mid-gesture, the finally block
 * releases a held left button.
 */
private suspend fun PointerInputScope.touchpadGestures(
    mouseSpeed: Float,
    scrollSpeed: Float,
    reverseScroll: Boolean,
    onHold: () -> Unit
) {
    val cursorFactor = PointerSpeed.factor(density, mouseSpeed)
    val motion = MotionAccumulator()
    val wheelMotion = MotionAccumulator()
    val gestures = TouchpadGestures(
        touchSlop = viewConfiguration.touchSlop,
        holdMillis = HOLD_MILLIS,
        sink = object : TouchpadGestures.Sink {
            override fun onGestureStart() {
                motion.reset()
                wheelMotion.reset()
            }
            override fun onMove(dx: Float, dy: Float, buttons: Int) {
                // Every movement report carries the held button, or the PC
                // would read the drag as released.
                motion.add(dx * cursorFactor, dy * cursorFactor) { x, y ->
                    HidBridge.sendMouseReport(buttons.toByte(), x.toByte(), y.toByte(), 0)
                }
            }
            override fun onScroll(dy: Float) {
                // Same direction and scale as the scroll strip.
                wheelMotion.addWheel(wheelSteps(dy, scrollSpeed, reverseScroll)) { wheel ->
                    HidBridge.sendMouseReport(0, 0, 0, wheel.toByte())
                }
            }
            override fun onClick(button: Int) {
                HidBridge.sendMouseReport(button.toByte(), 0, 0, 0)
                HidBridge.sendMouseReport(0, 0, 0, 0)
            }
            override fun onDragButton(down: Boolean) {
                HidBridge.sendMouseReport(if (down) MouseButtons.LEFT else 0, 0, 0, 0)
            }
            override fun onHold() = onHold()
        }
    )
    try {
        awaitPointerEventScope {
            while (true) {
                val deadline = gestures.holdDeadline
                val event = if (deadline != null) {
                    val wait = deadline - (currentEvent.changes.firstOrNull()?.uptimeMillis ?: deadline)
                    withTimeoutOrNull(wait.coerceAtLeast(1)) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    gestures.tick(deadline!!)
                    continue
                }
                // A system-cancelled touch (edge swipe, palm rejection,
                // screen off) arrives as every finger lifting, already
                // marked consumed - changedToUp() skips those. Treat it as
                // a cancel: release a held button, send no click.
                if (event.changes.any { it.previousPressed && !it.pressed && it.isConsumed }) {
                    gestures.cancel()
                    event.changes.forEach { it.consume() }
                    continue
                }
                for (change in event.changes) {
                    val id = change.id.value
                    when {
                        change.changedToDown() -> gestures.down(id, change.position.x, change.position.y, change.uptimeMillis)
                        change.changedToUp() -> gestures.up(id, change.uptimeMillis)
                        change.positionChanged() -> gestures.move(id, change.position.x, change.position.y, change.uptimeMillis)
                    }
                    change.consume()
                }
                // Safety net: no finger is down any more, so whatever the
                // gesture was, it's over (never leave a button held).
                if (event.changes.none { it.pressed } && gestures.state != TouchpadGestures.State.IDLE) {
                    gestures.cancel()
                }
            }
        }
    } finally {
        gestures.cancel()
    }
}

/**
 * Finger movement (pixels, + = down) to HID wheel steps (+ = scroll up).
 * Default is mouse-wheel style: fingers up scroll the page up, like
 * rolling a wheel. [reverse] gives phone style: fingers up move the
 * content up, so the page scrolls down.
 */
private fun wheelSteps(fingerDy: Float, scrollSpeed: Float, reverse: Boolean): Float {
    val steps = -fingerDy * scrollSpeed / WHEEL_DRAG_DIVISOR
    return if (reverse) -steps else steps
}

/** Hold this long without moving to drag or right-click (the user chose 0.4 s; fixed, not the system long-press time, so it's the same on every phone). */
private const val HOLD_MILLIS = 400L

/** How far one arrow-button press moves the cursor, as finger travel on the pad. */
private const val POINTER_STEP_DP = 10f

/** Repeat rate while an arrow button is held (about 33 steps a second). */
private const val POINTER_REPEAT_MS = 30L

/** Wheel notches per TalkBack scroll action (about 9 lines in Windows' default 3 lines per notch). */
private const val ACCESSIBILITY_SCROLL_STEPS: Byte = 3

// Scales how many raw drag pixels it takes to register as one wheel "click" -
// without this, a fast drag would instantly max out the wheel byte.
private const val WHEEL_DRAG_DIVISOR = 4f
