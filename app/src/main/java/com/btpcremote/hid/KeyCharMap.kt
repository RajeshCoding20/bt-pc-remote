package com.btpcremote.hid

/**
 * One keystroke: the HID usage id (a physical key position) and the
 * modifiers held with it. AltGr is sent as Right Alt, which is what a real
 * keyboard's AltGr key sends.
 */
data class KeyStroke(val usageId: Byte, val shift: Boolean = false, val altGr: Boolean = false) {
    val modifiers: Byte
        get() = ((if (shift) HidKeyCodes.MOD_LEFT_SHIFT.toInt() else 0) or
            (if (altGr) HidKeyCodes.MOD_RIGHT_ALT.toInt() else 0)).toByte()
}

data class TextConversionResult(
    /** How many characters of the input will be typed (each may take several keystrokes). */
    val typeableCount: Int,
    /** Characters the PC's layout can't type (emoji, letters it has no key for, ...). */
    val unsupportedChars: List<Char>,
    /** The layout this was worked out for, for messages ("…the PC's German layout…"). */
    val layoutName: String = "US"
)

/**
 * Text -> keystrokes for Send Text and the Keyboard tab, on a given PC
 * keyboard layout (see [KeyboardLayouts]). Anything the layout can't type is
 * reported as unsupported so the UI can warn instead of silently mistyping.
 *
 * [layout] defaults to the PC's layout from Settings ([PcKeyboard]).
 */
object KeyCharMap {

    /** The keystrokes that type [char], or null if [layout] can't type it. */
    fun strokesFor(char: Char, layout: KeyboardLayout = PcKeyboard.layout.value): List<KeyStroke>? =
        layout.strokesFor(char)

    /**
     * The single keystroke for [char], or null if it takes none or several
     * (a dead-key sequence). Used where one key is needed, e.g. a shortcut's key.
     */
    fun keystrokeFor(char: Char, layout: KeyboardLayout = PcKeyboard.layout.value): KeyStroke? =
        layout.strokesFor(char)?.singleOrNull()

    /**
     * Reverse lookup: the unshifted character [usageId] types - used by the
     * Shortcuts edit dialog to pre-fill its "Key" field. A shortcut's own
     * Shift is tracked in its modifier bits, not via the character's case.
     */
    fun charFor(usageId: Byte, layout: KeyboardLayout = PcKeyboard.layout.value): Char? =
        layout.baseCharFor(usageId)

    fun convert(text: String, layout: KeyboardLayout = PcKeyboard.layout.value): TextConversionResult =
        layout.convert(text)
}
