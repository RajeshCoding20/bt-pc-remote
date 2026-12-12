package com.btpcremote.data

import com.btpcremote.hid.HidKeyCodes

/**
 * Small, fixed icon palette a shortcut can be tagged with. Kept as a plain
 * enum (no Compose/ImageVector dependency) so this data-layer file stays free
 * of UI imports - [com.btpcremote.ui.toImageVector] maps each value
 * to an actual icon.
 */
enum class ShortcutIcon {
    STAR, KEYBOARD, COPY, CUT, PASTE, UNDO, REDO, SELECT_ALL,
    LOCK, DESKTOP, APPS, VOLUME, SEARCH, SAVE, REFRESH, BOLT,
    // Added in Round 6 for the new starter shortcuts. Stored by name, so
    // new entries go at the end and old saved lists still decode.
    TASK_VIEW, CLOSE, NEW_TAB, REOPEN, EMOJI, PREVIOUS, NEXT
}

/** Small, fixed color palette a shortcut can be tagged with - see [ShortcutIcon]. */
enum class ShortcutColor {
    DEFAULT, RED, ORANGE, YELLOW, GREEN, TEAL, BLUE, PURPLE, PINK
}

/**
 * One user-visible keyboard shortcut: a modifier bitmask plus a single HID
 * key usage id, styled with an icon/color and given a stable [id] so it can
 * be renamed, restyled, reordered, and removed independently of its label
 * (labels are no longer unique keys - see [SettingsRepository.setCustomShortcuts]).
 */
data class CustomShortcut(
    val id: String,
    val label: String,
    val modifiers: Byte,
    val key: Byte,
    val icon: ShortcutIcon = ShortcutIcon.KEYBOARD,
    val color: ShortcutColor = ShortcutColor.DEFAULT
)

/**
 * The shortcut set a fresh install starts with. These used to be a hardcoded,
 * permanent list baked into [com.btpcremote.ui.screens.ShortcutsScreen];
 * now they're just the seed data written once (see
 * [SettingsRepository.seedDefaultShortcutsIfNeeded]) into the same editable
 * list custom shortcuts live in - the user can rename, restyle, reorder, or
 * delete any of these from then on.
 */
object DefaultShortcuts {
    private fun mods(vararg m: Byte): Byte = m.fold(0) { acc, b -> acc or b.toInt() }.toByte()
    private val CTRL = HidKeyCodes.MOD_LEFT_CTRL
    private val SHIFT = HidKeyCodes.MOD_LEFT_SHIFT
    private val ALT = HidKeyCodes.MOD_LEFT_ALT
    private val WIN = HidKeyCodes.MOD_LEFT_GUI

    /**
     * Since Round 6. No Copy/Paste/Cut/Undo/Select all (they're on the
     * Keyboard tab) and no Lock/Show desktop (Controls -> System); these are
     * shortcuts the other tabs don't have.
     */
    val list: List<CustomShortcut> = listOf(
        CustomShortcut("starter-task-view", "Task View", WIN, HidKeyCodes.KEY_TAB, ShortcutIcon.TASK_VIEW, ShortcutColor.BLUE),
        CustomShortcut("builtin-alt-tab", "Alt+Tab", ALT, HidKeyCodes.KEY_TAB, ShortcutIcon.APPS, ShortcutColor.DEFAULT),
        CustomShortcut("starter-close-window", "Close window", ALT, HidKeyCodes.KEY_F4, ShortcutIcon.CLOSE, ShortcutColor.RED),
        CustomShortcut("starter-new-tab", "New tab", CTRL, HidKeyCodes.letter('t' - 'a'), ShortcutIcon.NEW_TAB, ShortcutColor.GREEN),
        CustomShortcut("starter-reopen-tab", "Reopen closed tab", mods(CTRL, SHIFT), HidKeyCodes.letter('t' - 'a'), ShortcutIcon.REOPEN, ShortcutColor.TEAL),
        CustomShortcut("starter-emoji", "Emoji", WIN, HidKeyCodes.KEY_PERIOD, ShortcutIcon.EMOJI, ShortcutColor.YELLOW),
        CustomShortcut("starter-desktop-left", "Desktop left", mods(WIN, CTRL), HidKeyCodes.KEY_LEFT_ARROW, ShortcutIcon.PREVIOUS, ShortcutColor.PURPLE),
        CustomShortcut("starter-desktop-right", "Desktop right", mods(WIN, CTRL), HidKeyCodes.KEY_RIGHT_ARROW, ShortcutIcon.NEXT, ShortcutColor.PURPLE)
    )

    /** The starter list before Round 6, exactly as it was seeded. Only used to spot an untouched list. */
    val legacyList: List<CustomShortcut> = listOf(
        CustomShortcut("builtin-copy", "Copy", CTRL, HidKeyCodes.letter('c' - 'a'), ShortcutIcon.COPY, ShortcutColor.BLUE),
        CustomShortcut("builtin-paste", "Paste", CTRL, HidKeyCodes.letter('v' - 'a'), ShortcutIcon.PASTE, ShortcutColor.GREEN),
        CustomShortcut("builtin-cut", "Cut", CTRL, HidKeyCodes.letter('x' - 'a'), ShortcutIcon.CUT, ShortcutColor.ORANGE),
        CustomShortcut("builtin-undo", "Undo", CTRL, HidKeyCodes.letter('z' - 'a'), ShortcutIcon.UNDO, ShortcutColor.PURPLE),
        CustomShortcut("builtin-select-all", "Select All", CTRL, HidKeyCodes.letter('a' - 'a'), ShortcutIcon.SELECT_ALL, ShortcutColor.TEAL),
        CustomShortcut("builtin-alt-tab", "Alt+Tab", ALT, HidKeyCodes.KEY_TAB, ShortcutIcon.APPS, ShortcutColor.DEFAULT),
        CustomShortcut("builtin-lock", "Lock screen", WIN, HidKeyCodes.letter('l' - 'a'), ShortcutIcon.LOCK, ShortcutColor.RED),
        CustomShortcut("builtin-show-desktop", "Show desktop", WIN, HidKeyCodes.letter('d' - 'a'), ShortcutIcon.DESKTOP, ShortcutColor.DEFAULT)
    )

    /**
     * The new starter list if [stored] is still exactly the old one (same
     * entries, names, keys, icons, colors and order), else null: a list the
     * user changed in any way is theirs and is left alone (agreed 2026-12-13).
     * Running it again is harmless - after the swap the list no longer
     * matches.
     */
    fun upgradeIfUntouched(stored: List<CustomShortcut>): List<CustomShortcut>? =
        if (stored == legacyList) list else null
}
