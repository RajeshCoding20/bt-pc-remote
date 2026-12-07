package com.btpcremote.session

import com.btpcremote.data.AppSettings
import com.btpcremote.data.EraseMode
import com.btpcremote.hid.KeyboardLayouts
import org.junit.Assert.assertEquals
import org.junit.Test

class SendTimingTest {

    private val us = KeyboardLayouts.US
    private val gap = SendTiming.KEY_GAP_MS
    private val report = SendTiming.REPORT_MS

    @Test
    fun `default speed is one key gap plus report time per character`() {
        assertEquals(5 * (gap + report), SendTiming.estimateMillis("hello", us, null, AppSettings()))
    }

    @Test
    fun `a chosen speed sets the gap after each character`() {
        // 10 characters a second = 100 ms each.
        assertEquals(10 * (100L + report), SendTiming.estimateMillis("abcdefghij", us, 10, AppSettings()))
    }

    @Test
    fun `characters the layout can't type take no time`() {
        assertEquals(2 * (gap + report), SendTiming.estimateMillis("aéb", us, null, AppSettings()))
    }

    @Test
    fun `a dead-key character counts its extra keystroke`() {
        // US-International types ' as dead key ' then Space: two strokes.
        val intl = KeyboardLayouts.US_INTERNATIONAL
        assertEquals(2, intl.strokesFor('\'')!!.size)
        assertEquals(2 * report + gap + gap, SendTiming.estimateMillis("'", intl, null, AppSettings()))
    }

    @Test
    fun `countdown and pause on space are added`() {
        val s = AppSettings(sendCountdown = true, pauseOnSpaceEnabled = true, pauseOnSpaceSeconds = 2)
        val expected = SendTiming.COUNTDOWN_SECONDS * 1000L + 3 * (gap + report) + 2000L
        assertEquals(expected, SendTiming.estimateMillis("a b", us, null, s))
    }

    @Test
    fun `auto-scroll adds two gaps every N typed characters`() {
        val s = AppSettings(autoScrollWhileSendingEnabled = true, autoScrollFrequency = 5)
        // 10 typeable characters (the untypeable one doesn't count) = 2 scrolls.
        assertEquals(10 * (gap + report) + 2 * 2 * gap, SendTiming.estimateMillis("abcde\u00e9fghij", us, null, s))
    }

    @Test
    fun `code editor mode adds its fix-up keys after new lines and brackets`() {
        val s = AppSettings(codeEditorMode = true)
        assertEquals(2 * (gap + report) + 3 * gap + gap, SendTiming.estimateMillis("\n(", us, null, s))
    }

    @Test
    fun `erase mode adds its keys once`() {
        assertEquals(gap + report + 2 * gap,
            SendTiming.estimateMillis("a", us, null, AppSettings(eraseMode = EraseMode.ERASE_TO_END)))
        assertEquals(gap + report + gap,
            SendTiming.estimateMillis("a", us, null, AppSettings(eraseMode = EraseMode.INSERT_OVERWRITE)))
    }
}
