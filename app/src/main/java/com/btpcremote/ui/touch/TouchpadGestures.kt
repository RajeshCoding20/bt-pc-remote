package com.btpcremote.ui.touch

import kotlin.math.hypot

/**
 * Decides what a touch on the Touchpad pad means. Plain Kotlin (no Android
 * types) so it can be unit-tested with made-up touches and timings; the
 * screen feeds it pointer events and turns its output into HID reports.
 *
 * | Gesture                                   | Output                      |
 * |-------------------------------------------|-----------------------------|
 * | one finger, quick tap                     | left click                  |
 * | one finger, move                          | cursor move                 |
 * | one finger, hold still, then move         | left button down, move, up  |
 * | one finger, hold still, lift              | right click                 |
 * | two fingers, move                         | scroll                      |
 * | two fingers, quick tap                    | right click                 |
 *
 * Why the hold's right-click comes on lift, not at the hold moment: until
 * the finger either moves (drag) or lifts, there's no telling which one the
 * user wants. [Sink.onHold] fires at the hold moment so the screen can buzz.
 *
 * A second finger counts as a two-finger gesture only if it lands before
 * the first has started moving the cursor or been held (people never put
 * two fingers down at the same instant). Once the cursor is moving, or
 * during a hold or drag, extra fingers are ignored - a thumb brushing the
 * pad mid-move mustn't turn it into a scroll.
 *
 * The left button is never left down: lifting ends a drag, and [cancel]
 * (called when the pad goes away mid-gesture) releases it too.
 */
class TouchpadGestures(
    private val touchSlop: Float,
    private val holdMillis: Long,
    private val twoFingerTapMillis: Long = 300L,
    private val sink: Sink
) {
    interface Sink {
        /** A new touch started: reset any carried sub-pixel remainders. */
        fun onGestureStart() {}
        /** Cursor movement in pad pixels (the screen applies mouse speed). [buttons] is held during it. */
        fun onMove(dx: Float, dy: Float, buttons: Int)
        /** Scroll movement in pad pixels (finger movement, the screen converts to wheel steps). */
        fun onScroll(dy: Float)
        /** A full click (press + release) of [button]. */
        fun onClick(button: Int)
        /** The left button goes down (true) or up (false) for a drag. */
        fun onDragButton(down: Boolean)
        /** The finger has been held still long enough: drag or right-click is next. */
        fun onHold() {}
    }

    enum class State { IDLE, PENDING, MOVING, HOLD, DRAGGING, TWO_PENDING, SCROLLING }

    var state: State = State.IDLE
        private set

    private class Pointer(var x: Float, var y: Float, val startX: Float, val startY: Float)

    private val pointers = LinkedHashMap<Long, Pointer>()
    private var primaryId = -1L
    private var downTime = 0L
    private var holdX = 0f
    private var holdY = 0f

    /** When the current single-finger touch becomes a hold, or null if no hold is pending. */
    val holdDeadline: Long? get() = if (state == State.PENDING) downTime + holdMillis else null

    fun down(id: Long, x: Float, y: Float, time: Long) {
        // A hold that's due but not yet ticked counts first, same as in move()/up().
        tick(time)
        pointers[id] = Pointer(x, y, x, y)
        when (state) {
            State.IDLE -> {
                primaryId = id
                downTime = time
                state = State.PENDING
                sink.onGestureStart()
            }
            State.PENDING -> state = State.TWO_PENDING
            // Moving, hold, drag and two-finger gestures ignore extra fingers.
            else -> Unit
        }
    }

    fun move(id: Long, x: Float, y: Float, time: Long) {
        val p = pointers[id] ?: return
        val dx = x - p.x
        val dy = y - p.y
        p.x = x
        p.y = y
        when (state) {
            State.PENDING -> {
                if (time - downTime >= holdMillis) {
                    // The hold deadline passed before this event was seen: it's a hold.
                    becomeHold()
                    move(id, x, y, time) // re-check as a hold (may already be a drag)
                    return
                }
                // Movement inside the slop is dropped, as Compose's drag detector does.
                if (hypot(x - p.startX, y - p.startY) > touchSlop) state = State.MOVING
            }
            State.MOVING -> if (id == primaryId) sink.onMove(dx, dy, 0)
            State.HOLD -> if (id == primaryId && hypot(x - holdX, y - holdY) > touchSlop) {
                state = State.DRAGGING
                sink.onDragButton(true)
            }
            State.DRAGGING -> if (id == primaryId) sink.onMove(dx, dy, LEFT)
            State.TWO_PENDING -> if (hypot(x - p.startX, y - p.startY) > touchSlop) state = State.SCROLLING
            State.SCROLLING -> sink.onScroll(dy / pointers.size.coerceAtLeast(1))
            State.IDLE -> Unit
        }
    }

    fun up(id: Long, time: Long) {
        pointers.remove(id) ?: return
        when (state) {
            State.PENDING -> {
                if (time - downTime < holdMillis) sink.onClick(LEFT) else sink.onClick(RIGHT)
            }
            State.HOLD -> if (id == primaryId) sink.onClick(RIGHT) else return
            State.DRAGGING -> if (id == primaryId) sink.onDragButton(false) else return
            State.MOVING -> if (id != primaryId) return // an ignored extra finger lifting
            State.TWO_PENDING -> if (pointers.isEmpty() && time - downTime <= twoFingerTapMillis) sink.onClick(RIGHT)
            State.SCROLLING, State.IDLE -> Unit
        }
        when (state) {
            // Two-finger gestures end when the last finger lifts.
            State.TWO_PENDING, State.SCROLLING -> if (pointers.isEmpty()) reset()
            else -> reset()
        }
    }

    /** Call at [holdDeadline] if no event came in by then. */
    fun tick(time: Long) {
        if (state == State.PENDING && time - downTime >= holdMillis) becomeHold()
    }

    /**
     * The touch was cut off: the pad went away mid-gesture (tab change, app
     * closed) or the system cancelled it (edge swipe, palm rejection, screen
     * off). Releases a held button and sends no click.
     */
    fun cancel() {
        if (state == State.DRAGGING) sink.onDragButton(false)
        reset()
    }

    private fun becomeHold() {
        val p = pointers[primaryId] ?: return
        state = State.HOLD
        holdX = p.x
        holdY = p.y
        sink.onHold()
    }

    private fun reset() {
        state = State.IDLE
        pointers.clear()
        primaryId = -1L
    }

    companion object {
        const val LEFT = 1
        const val RIGHT = 2
    }
}
