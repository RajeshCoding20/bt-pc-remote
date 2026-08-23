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
    LOCK, DESKTOP, APPS, VOLUME, SEARCH, SAVE, REFRESH, BOLT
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
    val list: List<CustomShortcut> = listOf(
        CustomShortcut("builtin-copy", "Copy", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('c' - 'a'), ShortcutIcon.COPY, ShortcutColor.BLUE),
        CustomShortcut("builtin-paste", "Paste", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('v' - 'a'), ShortcutIcon.PASTE, ShortcutColor.GREEN),
        CustomShortcut("builtin-cut", "Cut", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('x' - 'a'), ShortcutIcon.CUT, ShortcutColor.ORANGE),
        CustomShortcut("builtin-undo", "Undo", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('z' - 'a'), ShortcutIcon.UNDO, ShortcutColor.PURPLE),
        CustomShortcut("builtin-select-all", "Select All", HidKeyCodes.MOD_LEFT_CTRL, HidKeyCodes.letter('a' - 'a'), ShortcutIcon.SELECT_ALL, ShortcutColor.TEAL),
        CustomShortcut("builtin-alt-tab", "Alt+Tab", HidKeyCodes.MOD_LEFT_ALT, HidKeyCodes.KEY_TAB, ShortcutIcon.APPS, ShortcutColor.DEFAULT),
        CustomShortcut("builtin-lock", "Lock screen", HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('l' - 'a'), ShortcutIcon.LOCK, ShortcutColor.RED),
        CustomShortcut("builtin-show-desktop", "Show desktop", HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('d' - 'a'), ShortcutIcon.DESKTOP, ShortcutColor.DEFAULT)
    )
}
