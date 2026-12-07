package com.btpcremote.hid

/**
 * The supported PC keyboard layouts, written from the published Windows
 * layouts (US 00000409, US-International 00020409, UK 00000809, German
 * 00000407, French 0000040C, Spanish 0000040A, Italian 00000410).
 *
 * How the tables read: every physical key is named by what it is on a US
 * keyboard (HID usage ids are positions, not characters), then lists what
 * it types on that layout: plain, Shift, AltGr, Shift+AltGr. So on German,
 * `key(MINUS, 'ß', '?', '\\')` means "the key right of 0 types ß, ? with
 * Shift and \ with AltGr".
 *
 * Known gaps, typed as "unsupported" (the app warns, never mistypes):
 * - Italian has no ` or ~ key at all.
 * - French has no capital É/Ç/À key (Windows needs Caps Lock for them).
 * - Mac ISO keyboards swap two keys (§ and `) compared with Windows; these
 *   tables follow Windows/Linux.
 */
object KeyboardLayouts {

    // Physical keys, named by their US-keyboard character (HID usage ids).
    private const val GRAVE = 0x35       // ` key, left of 1
    private const val MINUS = 0x2D       // right of 0
    private const val EQUAL = 0x2E       // left of Backspace
    private const val LBRACKET = 0x2F    // right of P
    private const val RBRACKET = 0x30
    private const val BACKSLASH = 0x31   // US \ key; on ISO keyboards the key left of Enter
    private const val SEMICOLON = 0x33   // right of L
    private const val QUOTE = 0x34
    private const val COMMA = 0x36
    private const val PERIOD = 0x37
    private const val SLASH = 0x38
    private const val ISO_EXTRA = 0x64   // ISO keyboards only: the key left of Z

    private fun digit(d: Int): Int = HidKeyCodes.digit(d).toInt()

    private const val US_LETTERS = "abcdefghijklmnopqrstuvwxyz"

    private fun KeyboardLayout.Builder.usPunctuation() {
        key(GRAVE, '`', '~')
        key(digit(1), '1', '!'); key(digit(2), '2', '@'); key(digit(3), '3', '#')
        key(digit(4), '4', '$'); key(digit(5), '5', '%'); key(digit(6), '6', '^')
        key(digit(7), '7', '&'); key(digit(8), '8', '*'); key(digit(9), '9', '(')
        key(digit(0), '0', ')')
        key(MINUS, '-', '_'); key(EQUAL, '=', '+')
        key(LBRACKET, '[', '{'); key(RBRACKET, ']', '}'); key(BACKSLASH, '\\', '|')
        key(SEMICOLON, ';', ':'); key(QUOTE, '\'', '"')
        key(COMMA, ',', '<'); key(PERIOD, '.', '>'); key(SLASH, '/', '?')
    }

    val US: KeyboardLayout = KeyboardLayout.Builder("US", "US").apply {
        letters(US_LETTERS)
        usPunctuation()
    }.build()

    /**
     * US-International: the US keys, but ` ~ ^ ' " are dead keys (so a plain
     * ' is ' then Space), plus accented letters on AltGr.
     */
    val US_INTERNATIONAL: KeyboardLayout = KeyboardLayout.Builder("US_INTL", "US-International").apply {
        letters(US_LETTERS)
        key(GRAVE, '`', '~', dead = "`~")
        key(digit(1), '1', '!', '¡', '¹'); key(digit(2), '2', '@', '²'); key(digit(3), '3', '#', '³')
        key(digit(4), '4', '$', '¤', '£'); key(digit(5), '5', '%', '€'); key(digit(6), '6', '^', '¼', dead = "^")
        key(digit(7), '7', '&', '½'); key(digit(8), '8', '*', '¾'); key(digit(9), '9', '(', '‘')
        key(digit(0), '0', ')', '’')
        key(MINUS, '-', '_', '¥'); key(EQUAL, '=', '+', '×', '÷')
        key(LBRACKET, '[', '{', '«'); key(RBRACKET, ']', '}', '»'); key(BACKSLASH, '\\', '|', '¬', '¦')
        key(SEMICOLON, ';', ':', '¶', '°'); key(QUOTE, '\'', '"', '´', '¨', dead = "'\"")
        key(COMMA, ',', '<', 'ç', 'Ç'); key(PERIOD, '.', '>'); key(SLASH, '/', '?', '¿')
        altGrLetter('q', 'ä', 'Ä'); altGrLetter('w', 'å', 'Å'); altGrLetter('e', 'é', 'É')
        altGrLetter('r', '®'); altGrLetter('t', 'þ', 'Þ'); altGrLetter('y', 'ü', 'Ü')
        altGrLetter('u', 'ú', 'Ú'); altGrLetter('i', 'í', 'Í'); altGrLetter('o', 'ó', 'Ó')
        altGrLetter('p', 'ö', 'Ö'); altGrLetter('a', 'á', 'Á'); altGrLetter('s', 'ß', '§')
        altGrLetter('d', 'ð', 'Ð'); altGrLetter('l', 'ø', 'Ø'); altGrLetter('z', 'æ', 'Æ')
        altGrLetter('c', '©', '¢'); altGrLetter('n', 'ñ', 'Ñ'); altGrLetter('m', 'µ')
        compose('\'', "aeiouy")
        // Windows gives ÿ but not Ÿ here (" then Y types "Y) - checked on a real PC.
        compose('"', "aeiouy", capitals = "AEIOU")
        compose('`', "aeiou")
        compose('^', "aeiou")
        compose('~', "aon")
    }.build()

    val UK: KeyboardLayout = KeyboardLayout.Builder("UK", "UK").apply {
        letters(US_LETTERS)
        key(GRAVE, '`', '¬', '¦')
        key(digit(1), '1', '!'); key(digit(2), '2', '"'); key(digit(3), '3', '£')
        key(digit(4), '4', '$', '€'); key(digit(5), '5', '%'); key(digit(6), '6', '^')
        key(digit(7), '7', '&'); key(digit(8), '8', '*'); key(digit(9), '9', '(')
        key(digit(0), '0', ')')
        key(MINUS, '-', '_'); key(EQUAL, '=', '+')
        key(LBRACKET, '[', '{'); key(RBRACKET, ']', '}')
        key(BACKSLASH, '#', '~')
        key(SEMICOLON, ';', ':'); key(QUOTE, '\'', '@')
        key(COMMA, ',', '<'); key(PERIOD, '.', '>'); key(SLASH, '/', '?')
        key(ISO_EXTRA, '\\', '|')
        altGrLetter('a', 'á', 'Á'); altGrLetter('e', 'é', 'É'); altGrLetter('i', 'í', 'Í')
        altGrLetter('o', 'ó', 'Ó'); altGrLetter('u', 'ú', 'Ú')
    }.build()

    /** German QWERTZ: Y and Z swapped, umlauts on their own keys, ^ ´ ` dead. */
    val GERMAN: KeyboardLayout = KeyboardLayout.Builder("DE", "German").apply {
        letters("abcdefghijklmnopqrstuvwxzy")
        key(GRAVE, '^', '°', dead = "^")
        key(digit(1), '1', '!'); key(digit(2), '2', '"', '²'); key(digit(3), '3', '§', '³')
        key(digit(4), '4', '$'); key(digit(5), '5', '%'); key(digit(6), '6', '&')
        key(digit(7), '7', '/', '{'); key(digit(8), '8', '(', '['); key(digit(9), '9', ')', ']')
        key(digit(0), '0', '=', '}')
        key(MINUS, 'ß', '?', '\\'); key(EQUAL, '´', '`', dead = "´`")
        key(LBRACKET, 'ü', 'Ü'); key(RBRACKET, '+', '*', '~')
        key(BACKSLASH, '#', '\'')
        key(SEMICOLON, 'ö', 'Ö'); key(QUOTE, 'ä', 'Ä')
        key(COMMA, ',', ';'); key(PERIOD, '.', ':'); key(SLASH, '-', '_')
        key(ISO_EXTRA, '<', '>', '|')
        altGrLetter('q', '@'); altGrLetter('e', '€'); altGrLetter('m', 'µ')
        compose('^', "aeiou")
        compose('´', "aeiouy")
        compose('`', "aeiou")
    }.build()

    /**
     * French AZERTY: A/Q and Z/W swapped, M right of L, digits need Shift,
     * ^ ¨ (and AltGr ~ `) are dead keys.
     */
    val FRENCH: KeyboardLayout = KeyboardLayout.Builder("FR", "French").apply {
        letters("qbcdefghijkl.noparstuvzxyw")
        key(HidKeyCodes.letter('m' - 'a').toInt(), ',', '?')
        key(SEMICOLON, 'm', 'M')
        key(GRAVE, '²')
        key(digit(1), '&', '1'); key(digit(2), 'é', '2', '~', dead = "~"); key(digit(3), '"', '3', '#')
        key(digit(4), '\'', '4', '{'); key(digit(5), '(', '5', '['); key(digit(6), '-', '6', '|')
        key(digit(7), 'è', '7', '`', dead = "`"); key(digit(8), '_', '8', '\\'); key(digit(9), 'ç', '9', '^')
        key(digit(0), 'à', '0', '@')
        key(MINUS, ')', '°', ']'); key(EQUAL, '=', '+', '}')
        key(LBRACKET, '^', '¨', dead = "^¨"); key(RBRACKET, '$', '£', '¤')
        key(BACKSLASH, '*', 'µ')
        key(QUOTE, 'ù', '%')
        key(COMMA, ';', '.'); key(PERIOD, ':', '/'); key(SLASH, '!', '§')
        key(ISO_EXTRA, '<', '>')
        altGrLetter('e', '€')
        compose('^', "aeiou")
        // Windows gives ÿ but not Ÿ here (¨ then Y types ¨Y) - checked on a real PC.
        compose('¨', "aeiouy", capitals = "AEIOU")
        compose('`', "aeiou")
        compose('~', "aon")
    }.build()

    /** Spanish: ñ on its own key, ` ^ ´ ¨ (and AltGr ~) dead. */
    val SPANISH: KeyboardLayout = KeyboardLayout.Builder("ES", "Spanish").apply {
        letters(US_LETTERS)
        key(GRAVE, 'º', 'ª', '\\')
        key(digit(1), '1', '!', '|'); key(digit(2), '2', '"', '@'); key(digit(3), '3', '·', '#')
        key(digit(4), '4', '$', '~', dead = "~"); key(digit(5), '5', '%', '€'); key(digit(6), '6', '&', '¬')
        key(digit(7), '7', '/'); key(digit(8), '8', '('); key(digit(9), '9', ')')
        key(digit(0), '0', '=')
        key(MINUS, '\'', '?'); key(EQUAL, '¡', '¿')
        key(LBRACKET, '`', '^', '[', dead = "`^"); key(RBRACKET, '+', '*', ']')
        key(BACKSLASH, 'ç', 'Ç', '}')
        key(SEMICOLON, 'ñ', 'Ñ'); key(QUOTE, '´', '¨', '{', dead = "´¨")
        key(COMMA, ',', ';'); key(PERIOD, '.', ':'); key(SLASH, '-', '_')
        key(ISO_EXTRA, '<', '>')
        altGrLetter('e', '€')
        compose('´', "aeiouy")
        compose('`', "aeiou")
        compose('^', "aeiou")
        compose('¨', "aeiou")
        compose('~', "aon")
    }.build()

    /** Italian: accented vowels on their own keys, no dead keys, no ` or ~. */
    val ITALIAN: KeyboardLayout = KeyboardLayout.Builder("IT", "Italian").apply {
        letters(US_LETTERS)
        key(GRAVE, '\\', '|')
        key(digit(1), '1', '!'); key(digit(2), '2', '"'); key(digit(3), '3', '£')
        key(digit(4), '4', '$'); key(digit(5), '5', '%', '€'); key(digit(6), '6', '&')
        key(digit(7), '7', '/'); key(digit(8), '8', '('); key(digit(9), '9', ')')
        key(digit(0), '0', '=')
        key(MINUS, '\'', '?'); key(EQUAL, 'ì', '^')
        key(LBRACKET, 'è', 'é', '[', '{'); key(RBRACKET, '+', '*', ']', '}')
        key(BACKSLASH, 'ù', '§')
        key(SEMICOLON, 'ò', 'ç', '@'); key(QUOTE, 'à', '°', '#')
        key(COMMA, ',', ';'); key(PERIOD, '.', ':'); key(SLASH, '-', '_')
        key(ISO_EXTRA, '<', '>')
        altGrLetter('e', '€')
    }.build()

    /** In the order shown in Settings. */
    val ALL: List<KeyboardLayout> = listOf(US, UK, GERMAN, FRENCH, SPANISH, ITALIAN, US_INTERNATIONAL)

    /** The layout with this [KeyboardLayout.id], or US for an unknown/missing id. */
    fun byId(id: String?): KeyboardLayout = ALL.firstOrNull { it.id == id } ?: US
}
