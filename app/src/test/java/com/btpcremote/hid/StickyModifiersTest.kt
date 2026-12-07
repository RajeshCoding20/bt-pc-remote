package com.btpcremote.hid

import com.btpcremote.hid.StickyModifiers.Modifier.ALT
import com.btpcremote.hid.StickyModifiers.Modifier.CTRL
import com.btpcremote.hid.StickyModifiers.Modifier.SHIFT
import com.btpcremote.hid.StickyModifiers.Modifier.WIN
import com.btpcremote.hid.StickyModifiers.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickyModifiersTest {

    @Test
    fun `taps cycle off, once, locked, off`() {
        var m = StickyModifiers()
        assertEquals(State.OFF, m.stateOf(CTRL))
        m = m.tap(CTRL); assertEquals(State.ONCE, m.stateOf(CTRL))
        m = m.tap(CTRL); assertEquals(State.LOCKED, m.stateOf(CTRL))
        m = m.tap(CTRL); assertEquals(State.OFF, m.stateOf(CTRL))
    }

    @Test
    fun `a one-shot modifier applies to the next key only`() {
        val m = StickyModifiers().tap(CTRL)
        assertEquals(HidKeyCodes.MOD_LEFT_CTRL, m.activeMask)
        assertEquals(0.toByte(), m.lockedMask) // not held between keys
        val after = m.afterKey()
        assertEquals(0.toByte(), after.activeMask)
        assertFalse(after.anyActive)
    }

    @Test
    fun `a locked modifier stays for every key and is held between keys`() {
        val m = StickyModifiers().tap(ALT).tap(ALT)
        assertEquals(HidKeyCodes.MOD_LEFT_ALT, m.activeMask)
        assertEquals(HidKeyCodes.MOD_LEFT_ALT, m.lockedMask)
        assertEquals(m, m.afterKey())
    }

    @Test
    fun `modifiers combine, and only the one-shot ones drop after a key`() {
        val m = StickyModifiers().tap(CTRL).tap(SHIFT).tap(SHIFT).tap(WIN)
        val all = (HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_SHIFT.toInt() or HidKeyCodes.MOD_LEFT_GUI.toInt()).toByte()
        assertEquals(all, m.activeMask)
        val after = m.afterKey()
        assertEquals(HidKeyCodes.MOD_LEFT_SHIFT, after.activeMask)
        assertTrue(after.anyActive)
    }

    @Test
    fun `cleared turns everything off`() {
        val m = StickyModifiers().tap(CTRL).tap(CTRL).tap(ALT).cleared()
        assertEquals(0.toByte(), m.activeMask)
        assertEquals(0.toByte(), m.lockedMask)
    }
}
