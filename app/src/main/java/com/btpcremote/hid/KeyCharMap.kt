package com.btpcremote.hid

/** One keystroke: the HID usage id to send, and whether Shift must be held for it. */
data class KeyStroke(val usageId: Byte, val shift: Boolean)

data class TextConversionResult(
    val keystrokes: List<KeyStroke>,
    /** Characters from the input that have no HID keystroke equivalent (emoji, accents, ...). */
    val unsupportedChars: List<Char>
)

/**
 * Maps plain-text characters to US-QWERTY HID keystrokes for Send Text's
 * "type this text on the PC" feature. Only characters representable as a
 * single physical key (with or without Shift) can be sent - anything else
 * (emoji, accented/non-Latin letters, curly quotes, etc.) is reported back
 * as unsupported so the UI can warn the user instead of silently mistyping.
 */
object KeyCharMap {

    private val map: Map<Char, KeyStroke> = buildMap {
        for (i in 0..25) {
            val usage = HidKeyCodes.letter(i)
            val lower = 'a' + i
            val upper = 'A' + i
            put(lower, KeyStroke(usage, shift = false))
            put(upper, KeyStroke(usage, shift = true))
        }
        for (d in 0..9) {
            put('0' + d, KeyStroke(HidKeyCodes.digit(d), shift = false))
        }

        put(' ', KeyStroke(HidKeyCodes.KEY_SPACE, shift = false))
        put('\n', KeyStroke(HidKeyCodes.KEY_ENTER, shift = false))
        put('\t', KeyStroke(HidKeyCodes.KEY_TAB, shift = false))

        // Shifted number row symbols
        put('!', KeyStroke(HidKeyCodes.digit(1), shift = true))
        put('@', KeyStroke(HidKeyCodes.digit(2), shift = true))
        put('#', KeyStroke(HidKeyCodes.digit(3), shift = true))
        put('$', KeyStroke(HidKeyCodes.digit(4), shift = true))
        put('%', KeyStroke(HidKeyCodes.digit(5), shift = true))
        put('^', KeyStroke(HidKeyCodes.digit(6), shift = true))
        put('&', KeyStroke(HidKeyCodes.digit(7), shift = true))
        put('*', KeyStroke(HidKeyCodes.digit(8), shift = true))
        put('(', KeyStroke(HidKeyCodes.digit(9), shift = true))
        put(')', KeyStroke(HidKeyCodes.digit(0), shift = true))

        // Punctuation keys, unshifted / shifted pairs
        put('-', KeyStroke(0x2D, shift = false)); put('_', KeyStroke(0x2D, shift = true))
        put('=', KeyStroke(0x2E, shift = false)); put('+', KeyStroke(0x2E, shift = true))
        put('[', KeyStroke(0x2F, shift = false)); put('{', KeyStroke(0x2F, shift = true))
        put(']', KeyStroke(0x30, shift = false)); put('}', KeyStroke(0x30, shift = true))
        put('\\', KeyStroke(0x31, shift = false)); put('|', KeyStroke(0x31, shift = true))
        put(';', KeyStroke(0x33, shift = false)); put(':', KeyStroke(0x33, shift = true))
        put('\'', KeyStroke(0x34, shift = false)); put('"', KeyStroke(0x34, shift = true))
        put('`', KeyStroke(0x35, shift = false)); put('~', KeyStroke(0x35, shift = true))
        put(',', KeyStroke(0x36, shift = false)); put('<', KeyStroke(0x36, shift = true))
        put('.', KeyStroke(0x37, shift = false)); put('>', KeyStroke(0x37, shift = true))
        put('/', KeyStroke(0x38, shift = false)); put('?', KeyStroke(0x38, shift = true))
    }

    fun keystrokeFor(char: Char): KeyStroke? = map[char]

    /**
     * Reverse lookup: the unshifted character that types [usageId], if any -
     * used by the Shortcuts tab's edit dialog to pre-fill its "Key" field when
     * editing an existing shortcut. Returns the base (shift = false) entry
     * only, since a shortcut's own Shift requirement is tracked separately via
     * its modifier bitmask, not via the case of the typed character.
     */
    fun charFor(usageId: Byte): Char? = map.entries.firstOrNull { it.value.usageId == usageId && !it.value.shift }?.key

    fun convert(text: String): TextConversionResult {
        val strokes = mutableListOf<KeyStroke>()
        val unsupported = mutableListOf<Char>()
        for (c in text) {
            val stroke = map[c]
            if (stroke != null) strokes.add(stroke) else unsupported.add(c)
        }
        return TextConversionResult(strokes, unsupported)
    }
}
