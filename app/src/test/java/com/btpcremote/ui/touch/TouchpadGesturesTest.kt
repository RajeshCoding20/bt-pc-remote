package com.btpcremote.ui.touch

import com.btpcremote.ui.touch.TouchpadGestures.Companion.LEFT
import com.btpcremote.ui.touch.TouchpadGestures.Companion.RIGHT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadGesturesTest {

    /** Records what the pad would send, as short strings. */
    private class Recorder : TouchpadGestures.Sink {
        val out = mutableListOf<String>()
        var moved = 0f
        var scrolled = 0f
        var dragMoves = 0
        override fun onMove(dx: Float, dy: Float, buttons: Int) {
            moved += dx
            if (buttons == LEFT) dragMoves++
        }
        override fun onScroll(dy: Float) { scrolled += dy }
        override fun onClick(button: Int) { out += if (button == LEFT) "click-left" else "click-right" }
        override fun onDragButton(down: Boolean) { out += if (down) "left-down" else "left-up" }
        override fun onHold() { out += "hold" }
    }

    private val rec = Recorder()
    private val g = TouchpadGestures(touchSlop = 10f, holdMillis = 400L, sink = rec)

    @Test
    fun `quick tap is a left click`() {
        g.down(0, 100f, 100f, 0)
        g.move(0, 103f, 101f, 50) // jitter inside the slop
        g.up(0, 120)
        assertEquals(listOf("click-left"), rec.out)
    }

    @Test
    fun `moving one finger moves the cursor and clicks nothing`() {
        g.down(0, 100f, 100f, 0)
        g.move(0, 115f, 100f, 30)  // past the slop: starts moving, slop part dropped
        g.move(0, 140f, 100f, 60)
        g.up(0, 900)               // lifting late doesn't make it a hold
        assertEquals(emptyList<String>(), rec.out)
        assertEquals(25f, rec.moved)
    }

    @Test
    fun `hold then lift is a right click`() {
        g.down(0, 100f, 100f, 0)
        assertEquals(400L, g.holdDeadline)
        g.tick(400)
        g.up(0, 700)
        assertEquals(listOf("hold", "click-right"), rec.out)
    }

    @Test
    fun `hold then move drags with the left button held, and lifting releases it`() {
        g.down(0, 100f, 100f, 0)
        g.tick(400)
        g.move(0, 105f, 100f, 450)  // inside the slop: still just held
        g.move(0, 120f, 100f, 500)  // past it: button down
        g.move(0, 160f, 100f, 550)
        g.up(0, 600)
        assertEquals(listOf("hold", "left-down", "left-up"), rec.out)
        assertTrue(rec.dragMoves >= 1)
        assertEquals(40f, rec.moved)
    }

    @Test
    fun `hold is noticed from a late event even without a tick`() {
        g.down(0, 100f, 100f, 0)
        g.move(0, 101f, 100f, 450) // first event after the deadline
        g.move(0, 140f, 100f, 500)
        g.up(0, 550)
        assertEquals(listOf("hold", "left-down", "left-up"), rec.out)
    }

    @Test
    fun `leaving the pad mid-drag releases the button`() {
        g.down(0, 100f, 100f, 0)
        g.tick(400)
        g.move(0, 140f, 100f, 450)
        g.cancel()
        assertEquals(listOf("hold", "left-down", "left-up"), rec.out)
        assertEquals(TouchpadGestures.State.IDLE, g.state)
    }

    @Test
    fun `two-finger quick tap is a right click`() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 40)  // second finger a moment later
        g.up(0, 150)
        g.up(1, 180)
        assertEquals(listOf("click-right"), rec.out)
    }

    @Test
    fun `slow two-finger tap does nothing`() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 40)
        g.up(0, 600)
        g.up(1, 620)
        assertEquals(emptyList<String>(), rec.out)
    }

    @Test
    fun `two fingers moving scroll by the average of both fingers`() {
        g.down(0, 100f, 300f, 0)
        g.down(1, 200f, 300f, 20)
        g.move(0, 100f, 280f, 50) // past the slop: scrolling
        g.move(1, 200f, 280f, 50)
        g.move(0, 100f, 260f, 80)
        g.move(1, 200f, 260f, 80)
        g.up(0, 900)
        g.up(1, 900)
        assertEquals(emptyList<String>(), rec.out)
        // The move that crosses the slop starts scrolling and is dropped (like a
        // drag's slop); the other three each move the two-finger midpoint 10px.
        assertEquals(-30f, rec.scrolled)
        assertEquals(0f, rec.moved)
    }

    @Test
    fun `second finger while the cursor is moving is ignored`() {
        g.down(0, 100f, 300f, 0)
        g.move(0, 130f, 300f, 30)  // cursor moving
        g.down(1, 200f, 300f, 60)  // e.g. a thumb brushing the pad
        g.move(1, 200f, 250f, 90)
        assertEquals(TouchpadGestures.State.MOVING, g.state)
        assertEquals(0f, rec.scrolled)
        g.up(1, 100)               // the extra finger lifting doesn't end the move
        g.move(0, 150f, 300f, 120)
        assertEquals(20f, rec.moved)
        g.up(0, 150)
        assertEquals(emptyList<String>(), rec.out)
        assertEquals(TouchpadGestures.State.IDLE, g.state)
    }

    @Test
    fun `extra finger during a drag is ignored and the drag still ends`() {
        g.down(0, 100f, 100f, 0)
        g.tick(400)
        g.move(0, 140f, 100f, 450)
        g.down(1, 300f, 300f, 500)
        g.move(1, 300f, 200f, 520)
        g.up(1, 540)
        assertEquals(TouchpadGestures.State.DRAGGING, g.state)
        g.up(0, 600)
        assertEquals(listOf("hold", "left-down", "left-up"), rec.out)
        assertEquals(0f, rec.scrolled)
    }

    @Test
    fun `cancel while pending or holding sends no click, and the next tap works`() {
        g.down(0, 100f, 100f, 0)
        g.cancel()                 // e.g. an edge swipe took over the touch
        g.down(1, 100f, 100f, 500)
        g.tick(900)                // now holding
        g.cancel()
        g.down(2, 100f, 100f, 2000)
        g.up(2, 2050)
        assertEquals(listOf("hold", "click-left"), rec.out)
    }

    @Test
    fun `two-finger tap works whichever finger lifts first`() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 30)
        g.up(1, 120)               // second finger first
        g.up(0, 150)
        assertEquals(listOf("click-right"), rec.out)
    }

    @Test
    fun `one finger lifting mid-scroll leaves the other scrolling`() {
        g.down(0, 100f, 300f, 0)
        g.down(1, 200f, 300f, 20)
        g.move(0, 100f, 280f, 50)  // starts scrolling (dropped)
        g.up(0, 60)
        g.move(1, 200f, 250f, 90)  // alone now: its full movement counts
        assertEquals(TouchpadGestures.State.SCROLLING, g.state)
        assertEquals(-50f, rec.scrolled)
        g.up(1, 120)
        assertEquals(TouchpadGestures.State.IDLE, g.state)
        assertEquals(emptyList<String>(), rec.out)
    }

    @Test
    fun `a second finger after the hold deadline doesn't turn a hold into two fingers`() {
        g.down(0, 100f, 100f, 0)
        g.down(1, 200f, 100f, 450) // the hold was due at 400 but not ticked yet
        assertEquals(TouchpadGestures.State.HOLD, g.state)
        g.up(1, 470)
        g.up(0, 500)
        assertEquals(listOf("hold", "click-right"), rec.out)
    }

    @Test
    fun `a gesture after a cancel starts clean`() {
        g.down(0, 100f, 100f, 0)
        g.cancel()
        g.down(5, 50f, 50f, 1000)
        g.up(5, 1050)
        assertEquals(listOf("click-left"), rec.out)
    }
}
