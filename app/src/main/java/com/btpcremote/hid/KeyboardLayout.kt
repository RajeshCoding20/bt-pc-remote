package com.btpcremote.hid

import java.text.Normalizer

/**
 * One PC keyboard layout: which physical key (HID usage id) plus which
 * modifiers make each character on a PC set to that layout.
 *
 * Why this exists: a Bluetooth keyboard never sends characters, only "key
 * number N was pressed". The PC's own layout setting turns that into a
 * character, so the same key is `y` on a US PC and `z` on a German one. To
 * type a character correctly the phone has to know the PC's layout and look
 * the character up in reverse - that's what [strokesFor] does.
 *
 * A character can take more than one keystroke:
 * - a dead key typed on its own (German `^`, US-International `'`) is the
 *   dead key followed by Space, otherwise it would wait and accent the next
 *   character;
 * - an accented letter with no key of its own is the dead key followed by
 *   the letter (`^` then `e` = `ê`).
 *
 * Tables are written from the published Windows layouts and checked by
 * typing every character on a real Windows PC (see CHANGELOG, Round 2).
 */
class KeyboardLayout private constructor(
    val id: String,
    val displayName: String,
    private val strokes: Map<Char, List<KeyStroke>>,
    private val baseChars: Map<Byte, Char>
) {

    /** The keystrokes that type [char] on this layout, or null if it can't be typed. */
    fun strokesFor(char: Char): List<KeyStroke>? = strokes[char]

    /** The character a key types with no modifiers, e.g. for showing a shortcut's key. */
    fun baseCharFor(usageId: Byte): Char? = baseChars[usageId]

    /** Every character this layout can type (for tests and diagnostics). */
    val typeableChars: Set<Char> get() = strokes.keys

    fun convert(text: String): TextConversionResult {
        var typeable = 0
        val unsupported = mutableListOf<Char>()
        for (c in text) {
            if (strokes.containsKey(c)) typeable++ else unsupported.add(c)
        }
        return TextConversionResult(typeable, unsupported, displayName)
    }

    override fun toString(): String = "KeyboardLayout($id)"

    /** Collects a layout's keys; see [KeyboardLayouts] for how the tables read. */
    class Builder(private val id: String, private val displayName: String) {

        private class Entry(val char: Char, val stroke: KeyStroke, val dead: Boolean)

        private val entries = mutableListOf<Entry>()
        private class ComposeRule(val deadChar: Char, val letters: String, val capitals: String)

        private val composeRules = mutableListOf<ComposeRule>()

        /**
         * One physical key, by its HID usage id, with what it types plain,
         * with Shift, with AltGr and with Shift+AltGr (null = nothing).
         * [dead] lists which of those characters are dead keys here.
         * When two keys type the same character, the first one wins, and a
         * key that types it directly beats a dead key.
         */
        fun key(
            usage: Int,
            base: Char?,
            shift: Char? = null,
            altGr: Char? = null,
            shiftAltGr: Char? = null,
            dead: String = ""
        ) {
            val u = usage.toByte()
            base?.let { entries += Entry(it, KeyStroke(u), it in dead) }
            shift?.let { entries += Entry(it, KeyStroke(u, shift = true), it in dead) }
            altGr?.let { entries += Entry(it, KeyStroke(u, altGr = true), it in dead) }
            shiftAltGr?.let { entries += Entry(it, KeyStroke(u, shift = true, altGr = true), it in dead) }
        }

        /**
         * The 26 letter keys, named by their US position: [typed] holds what
         * each of US a..z types on this layout ('.' = that key isn't a
         * letter here and is set with [key] instead). Shift gives the capital.
         */
        fun letters(typed: String) {
            require(typed.length == 26) { "letters() needs 26 entries, got ${typed.length}" }
            typed.forEachIndexed { i, c ->
                if (c != '.') key(HidKeyCodes.letter(i).toInt(), c, c.uppercaseChar())
            }
        }

        /** Extra AltGr (and Shift+AltGr) characters on a letter key, by its US letter. */
        fun altGrLetter(usLetter: Char, altGr: Char, shiftAltGr: Char? = null) {
            val u = HidKeyCodes.letter(usLetter - 'a')
            entries += Entry(altGr, KeyStroke(u, altGr = true), false)
            shiftAltGr?.let { entries += Entry(it, KeyStroke(u, shift = true, altGr = true), false) }
        }

        /**
         * Dead key [deadChar] followed by each letter of [letters] makes an
         * accented letter; [capitals] are the capitals it works for (all of
         * them unless Windows leaves one out, as with Ÿ on some layouts).
         */
        fun compose(deadChar: Char, letters: String, capitals: String = letters.uppercase()) {
            composeRules += ComposeRule(deadChar, letters, capitals)
        }

        fun build(): KeyboardLayout {
            val strokes = LinkedHashMap<Char, List<KeyStroke>>()
            val baseChars = HashMap<Byte, Char>()
            val deadStrokes = HashMap<Char, KeyStroke>()

            // Typed the same way on every layout.
            strokes[' '] = listOf(KeyStroke(HidKeyCodes.KEY_SPACE))
            strokes['\n'] = listOf(KeyStroke(HidKeyCodes.KEY_ENTER))
            strokes['\t'] = listOf(KeyStroke(HidKeyCodes.KEY_TAB))

            for (e in entries) {
                if (!e.stroke.shift && !e.stroke.altGr) baseChars.putIfAbsent(e.stroke.usageId, e.char)
                if (e.dead) deadStrokes.putIfAbsent(e.char, e.stroke)
                else strokes.putIfAbsent(e.char, listOf(e.stroke))
            }
            // A dead key typed on its own: dead key + Space gives the plain mark.
            val space = KeyStroke(HidKeyCodes.KEY_SPACE)
            for ((c, stroke) in deadStrokes) strokes.putIfAbsent(c, listOf(stroke, space))

            // Accented letters with no key of their own: dead key + letter.
            for (rule in composeRules) {
                val deadChar = rule.deadChar
                val deadStroke = requireNotNull(deadStrokes[deadChar]) {
                    "$id: compose('$deadChar') but '$deadChar' isn't a dead key"
                }
                val mark = requireNotNull(COMBINING_MARKS[deadChar]) { "$id: no combining mark for '$deadChar'" }
                for (letter in rule.letters + rule.capitals) {
                    val letterStroke = strokes[letter]?.singleOrNull() ?: continue
                    val composed = Normalizer.normalize("$letter$mark", Normalizer.Form.NFC)
                    if (composed.length != 1) continue
                    strokes.putIfAbsent(composed[0], listOf(deadStroke, letterStroke))
                }
            }
            return KeyboardLayout(id, displayName, strokes, baseChars)
        }
    }

    private companion object {
        /** The Unicode combining mark each dead-key character adds. */
        val COMBINING_MARKS = mapOf(
            '´' to '́', '\'' to '́', // acute (US-International uses ')
            '`' to '̀',                   // grave
            '^' to '̂',                   // circumflex
            '¨' to '̈', '"' to '̈',  // diaeresis (US-International uses ")
            '~' to '̃'                    // tilde
        )
    }
}
