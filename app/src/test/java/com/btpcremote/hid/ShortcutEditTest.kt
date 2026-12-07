package com.btpcremote.hid

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutEditTest {
    @Test
    fun `one letter at the cursor is a typed key`() {
        assertEquals(ShortcutEdit.Typed('c'), ShortcutEdit.of("ab", 2, 2, "abc", 3, 3))
        assertEquals(ShortcutEdit.Typed('x'), ShortcutEdit.of("ab", 1, 1, "axb", 2, 2))
    }

    @Test
    fun `one character before the cursor removed is a delete`() {
        assertEquals(ShortcutEdit.Deleted, ShortcutEdit.of("abc", 3, 3, "ab", 2, 2))
    }

    @Test
    fun `typing over a selection is not a single key`() {
        // Two characters selected and replaced by one: length drops by one but it isn't a delete.
        assertEquals(ShortcutEdit.Other, ShortcutEdit.of("abcd", 1, 3, "axd", 2, 2))
        // One character selected and replaced: length unchanged.
        assertEquals(ShortcutEdit.Other, ShortcutEdit.of("abc", 1, 2, "axc", 2, 2))
    }

    @Test
    fun `pastes and whole words are not single keys`() {
        assertEquals(ShortcutEdit.Other, ShortcutEdit.of("ab", 2, 2, "abhello", 7, 7))
        assertEquals(ShortcutEdit.Other, ShortcutEdit.of("", 0, 0, "", 0, 0))
    }
}
