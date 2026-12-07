package com.btpcremote.hid

import org.junit.Assert.assertEquals
import org.junit.Test

/** Letter shortcuts follow the PC's layout; keys without a plain character keep their position. */
class PcKeyboardTest {

    private fun usLetter(c: Char): Byte = HidKeyCodes.letter(c - 'a')

    private fun key(usKey: Byte, layout: KeyboardLayout) = PcKeyboard.shortcutKey(usKey, layout)

    @Test
    fun `US leaves every key alone`() {
        for (usage in 0..0x65) {
            assertEquals(usage.toByte(), key(usage.toByte(), KeyboardLayouts.US))
        }
    }

    @Test
    fun `letters move to where that letter is on the PC's layout`() {
        // German: Ctrl+Z (Undo) is the key where US has Y, and the other way round.
        assertEquals(usLetter('y'), key(usLetter('z'), KeyboardLayouts.GERMAN))
        assertEquals(usLetter('z'), key(usLetter('y'), KeyboardLayouts.GERMAN))
        // French: Select All (Ctrl+A) is the US-Q key; Win+... M is right of L.
        assertEquals(usLetter('q'), key(usLetter('a'), KeyboardLayouts.FRENCH))
        assertEquals(usLetter('w'), key(usLetter('z'), KeyboardLayouts.FRENCH))
        assertEquals(0x33.toByte(), key(usLetter('m'), KeyboardLayouts.FRENCH))
        // Letters that don't move stay put.
        assertEquals(usLetter('c'), key(usLetter('c'), KeyboardLayouts.GERMAN))
        assertEquals(usLetter('l'), key(usLetter('l'), KeyboardLayouts.FRENCH))
    }

    @Test
    fun `keys with no plain character on the layout keep their position`() {
        // French digits need Shift, so Ctrl+1 stays on the 1 key (as Windows expects).
        assertEquals(HidKeyCodes.digit(1), key(HidKeyCodes.digit(1), KeyboardLayouts.FRENCH))
        // Named keys have no character at all.
        for (k in listOf(HidKeyCodes.KEY_TAB, HidKeyCodes.KEY_END, HidKeyCodes.KEY_F5, HidKeyCodes.KEY_DELETE)) {
            assertEquals(k, key(k, KeyboardLayouts.GERMAN))
        }
    }

    @Test
    fun `punctuation follows the layout when it's a plain key there`() {
        // German '-' is the US '/' key, so Ctrl+- (zoom out) still zooms out.
        assertEquals(0x38.toByte(), key(0x2D, KeyboardLayouts.GERMAN))
    }

    @Test
    fun `capital Y with diaeresis is not offered where Windows can't compose it`() {
        // Found on a real PC: French ¨+Y and US-International "+Y type two characters.
        for (layout in listOf(KeyboardLayouts.FRENCH, KeyboardLayouts.US_INTERNATIONAL)) {
            assertEquals(null, layout.strokesFor('Ÿ'))
            assertEquals(2, layout.strokesFor('ÿ')?.size)
        }
    }

    @Test
    fun `conversion result names its layout`() {
        assertEquals("German", KeyboardLayouts.GERMAN.convert("a").layoutName)
    }
}
