package com.btpcremote.data

import com.btpcremote.hid.HidKeyCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Round 6: the new starter shortcuts, and when an install's list is swapped for them. */
class DefaultShortcutsTest {

    @Test
    fun untouchedOldList_getsNewList() {
        assertEquals(DefaultShortcuts.list, DefaultShortcuts.upgradeIfUntouched(DefaultShortcuts.legacyList))
    }

    @Test
    fun renamedEntry_isLeftAlone() {
        val edited = DefaultShortcuts.legacyList.mapIndexed { i, s -> if (i == 0) s.copy(label = "Copy it") else s }
        assertNull(DefaultShortcuts.upgradeIfUntouched(edited))
    }

    @Test
    fun restyledEntry_isLeftAlone() {
        val edited = DefaultShortcuts.legacyList.mapIndexed { i, s -> if (i == 2) s.copy(color = ShortcutColor.PINK) else s }
        assertNull(DefaultShortcuts.upgradeIfUntouched(edited))
    }

    @Test
    fun reorderedList_isLeftAlone() {
        assertNull(DefaultShortcuts.upgradeIfUntouched(DefaultShortcuts.legacyList.reversed()))
    }

    @Test
    fun removedOrAddedEntry_isLeftAlone() {
        assertNull(DefaultShortcuts.upgradeIfUntouched(DefaultShortcuts.legacyList.drop(1)))
        val extra = CustomShortcut("mine", "Mine", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('q' - 'a'))
        assertNull(DefaultShortcuts.upgradeIfUntouched(DefaultShortcuts.legacyList + extra))
    }

    @Test
    fun emptyList_isLeftAlone() {
        // A user who deleted every shortcut meant it.
        assertNull(DefaultShortcuts.upgradeIfUntouched(emptyList()))
    }

    @Test
    fun newList_isNotSwappedAgain() {
        assertNull(DefaultShortcuts.upgradeIfUntouched(DefaultShortcuts.list))
    }

    @Test
    fun newList_hasUniqueIds_andNoDuplicatesOfOtherTabs() {
        val list = DefaultShortcuts.list
        assertEquals(list.size, list.map { it.id }.toSet().size)
        val ctrl = HidKeyCodes.MOD_LEFT_CTRL
        val win = HidKeyCodes.MOD_LEFT_GUI
        // Keyboard tab: Copy, Paste, Cut, Undo, Select all. Controls -> System: Lock, Show desktop.
        val elsewhere = listOf('c', 'v', 'x', 'z', 'a').map { ctrl to HidKeyCodes.letter(it - 'a') } +
            listOf('l', 'd').map { win to HidKeyCodes.letter(it - 'a') }
        list.forEach { s -> assertFalse(s.label, (s.modifiers to s.key) in elsewhere) }
    }
}
