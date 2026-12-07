package com.btpcremote.ui.touch

import org.junit.Assert.assertEquals
import org.junit.Test

class PointerSpeedTest {
    @Test
    fun `the same finger distance moves the cursor the same on any screen density`() {
        // 100 dp of finger travel at 1.0x: 140 counts whether the screen has 2 or 2.8 px per dp.
        assertEquals(140f, 200f * PointerSpeed.factor(2f, 1f), 0.01f)
        assertEquals(140f, 280f * PointerSpeed.factor(2.8f, 1f), 0.01f)
    }

    @Test
    fun `mouse speed scales it`() {
        assertEquals(2f * PointerSpeed.factor(2.8f, 1f), PointerSpeed.factor(2.8f, 2f), 0.0001f)
    }
}
