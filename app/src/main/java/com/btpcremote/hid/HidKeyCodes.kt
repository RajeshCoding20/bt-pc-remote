package com.btpcremote.hid

/**
 * USB HID Usage Tables (Keyboard/Keypad page, 0x07) keycodes and modifier bits
 * used across the app - typed keys, shortcuts, and the Send Text sender
 * all build reports out of these same constants.
 */
object HidKeyCodes {
    // Modifier bitmask (byte 0 of a keyboard report)
    const val MOD_LEFT_CTRL: Byte = 0x01
    const val MOD_LEFT_SHIFT: Byte = 0x02
    const val MOD_LEFT_ALT: Byte = 0x04
    const val MOD_LEFT_GUI: Byte = 0x08 // Windows / Command key
    const val MOD_RIGHT_CTRL: Byte = 0x10
    const val MOD_RIGHT_SHIFT: Byte = 0x20
    const val MOD_RIGHT_ALT: Byte = 0x40
    const val MOD_RIGHT_GUI: Byte = 0x80.toByte()

    const val KEY_NONE: Byte = 0x00
    const val KEY_ENTER: Byte = 0x28
    const val KEY_ESCAPE: Byte = 0x29
    const val KEY_BACKSPACE: Byte = 0x2A
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C
    const val KEY_PRINT_SCREEN: Byte = 0x46

    const val KEY_RIGHT_ARROW: Byte = 0x4F
    const val KEY_LEFT_ARROW: Byte = 0x50
    const val KEY_DOWN_ARROW: Byte = 0x51
    const val KEY_UP_ARROW: Byte = 0x52
    const val KEY_PAGE_UP: Byte = 0x4B
    const val KEY_PAGE_DOWN: Byte = 0x4E
    const val KEY_HOME: Byte = 0x4A
    const val KEY_END: Byte = 0x4D
    const val KEY_DELETE: Byte = 0x4C
    const val KEY_INSERT: Byte = 0x49
    const val KEY_PERIOD: Byte = 0x37 // '.' on US (Win+. opens the emoji panel)

    const val KEY_F1: Byte = 0x3A
    const val KEY_F2: Byte = 0x3B
    const val KEY_F3: Byte = 0x3C
    const val KEY_F4: Byte = 0x3D
    const val KEY_F5: Byte = 0x3E
    const val KEY_F6: Byte = 0x3F
    const val KEY_F7: Byte = 0x40
    const val KEY_F8: Byte = 0x41
    const val KEY_F9: Byte = 0x42
    const val KEY_F10: Byte = 0x43
    const val KEY_F11: Byte = 0x44
    const val KEY_F12: Byte = 0x45

    /** Letter usage IDs, indexed 0='a' .. 25='z'. */
    fun letter(index: Int): Byte = (0x04 + index).toByte()

    /** Digit usage IDs: '1'..'9' -> 0x1E..0x26, '0' -> 0x27. */
    fun digit(d: Int): Byte = if (d == 0) 0x27 else (0x1E + (d - 1)).toByte()
}
