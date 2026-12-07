package com.btpcremote.hid

/**
 * What one change to the Live keyboard box was, while a Ctrl/Alt/Shift/Win
 * modifier is on: one character typed at the cursor (sent as a shortcut,
 * e.g. Ctrl+C), one character deleted before the cursor (modifier +
 * Backspace, e.g. Ctrl+Backspace), or anything else (a paste, a whole
 * suggested word, typing over a selection), which is typed normally.
 */
sealed interface ShortcutEdit {
    data class Typed(val char: Char) : ShortcutEdit
    data object Deleted : ShortcutEdit
    data object Other : ShortcutEdit

    companion object {
        /** Cursor positions are the selection; a selection with start != end isn't a plain cursor. */
        fun of(
            oldText: String, oldSelStart: Int, oldSelEnd: Int,
            newText: String, newSelStart: Int, newSelEnd: Int
        ): ShortcutEdit {
            if (oldSelStart != oldSelEnd || newSelStart != newSelEnd) return Other
            val cursor = oldSelStart
            if (newText.length == oldText.length + 1 && newSelStart == cursor + 1 &&
                newText == oldText.substring(0, cursor) + newText[cursor] + oldText.substring(cursor)
            ) return Typed(newText[cursor])
            if (newText.length == oldText.length - 1 && cursor > 0 && newSelStart == cursor - 1 &&
                newText == oldText.removeRange(cursor - 1, cursor)
            ) return Deleted
            return Other
        }
    }
}
