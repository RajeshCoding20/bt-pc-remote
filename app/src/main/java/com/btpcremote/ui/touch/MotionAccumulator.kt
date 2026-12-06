package com.btpcremote.ui.touch

import kotlin.math.truncate

/**
 * Turns fractional touch movement into whole HID report units without losing
 * any of it.
 *
 * The touchpad used to convert every drag event on its own with
 * `(delta * speed).roundToInt().coerceIn(-127, 127)`, which:
 * - threw away the fraction each time, so a slow drag (~0.3px per event at
 *   120 Hz) rounded to 0 every event and the cursor didn't move at all;
 * - rounded .5 up (+0.5 -> 1 but -0.5 -> 0), biasing slow drags right/down;
 * - clipped anything past ±127, so fast flicks lost distance.
 *
 * Here the scaled movement is added to a running remainder per axis; only the
 * whole part is emitted (truncated toward zero, so it's symmetric) and the
 * fraction carries into the next event. Anything beyond the HID report's
 * ±127 range is split into several reports instead of being clipped.
 *
 * Call [reset] at the start of each drag so a leftover fraction from the
 * previous gesture can't nudge the cursor.
 */
class MotionAccumulator {
    private var remainderX = 0f
    private var remainderY = 0f

    fun reset() {
        remainderX = 0f
        remainderY = 0f
    }

    /** Adds scaled movement; calls [emit] zero or more times with whole steps, each within ±[MAX_STEP]. */
    fun add(dx: Float, dy: Float, emit: (Int, Int) -> Unit) {
        remainderX += dx
        remainderY += dy
        var outX = truncate(remainderX).toInt()
        var outY = truncate(remainderY).toInt()
        remainderX -= outX
        remainderY -= outY
        while (outX != 0 || outY != 0) {
            val stepX = outX.coerceIn(-MAX_STEP, MAX_STEP)
            val stepY = outY.coerceIn(-MAX_STEP, MAX_STEP)
            emit(stepX, stepY)
            outX -= stepX
            outY -= stepY
        }
    }

    /** One-axis version for the scroll wheel. */
    fun addWheel(delta: Float, emit: (Int) -> Unit) = add(0f, delta) { _, y -> emit(y) }

    companion object {
        /** HID mouse report X/Y/wheel are signed bytes. */
        const val MAX_STEP = 127
    }
}
