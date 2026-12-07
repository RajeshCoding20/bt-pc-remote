package com.btpcremote.hid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the layout tables for internal consistency. Whether they match
 * what a real PC types is checked separately, by typing on Windows (Round 2c).
 */
class KeyboardLayoutsTest {

    private val printableAscii = (0x20..0x7E).map { it.toChar() }

    private fun stroke(usage: Int, shift: Boolean = false, altGr: Boolean = false) =
        KeyStroke(usage.toByte(), shift, altGr)

    private val space = stroke(0x2C)

    @Test
    fun `US types all printable ASCII with one keystroke each, as before`() {
        for (c in printableAscii) {
            val strokes = KeyboardLayouts.US.strokesFor(c)
            assertEquals("'$c'", 1, strokes?.size)
            assertTrue("'$c' must not use AltGr on US", !strokes!!.single().altGr)
        }
        // Spot checks against the old hand-written US table.
        assertEquals(listOf(stroke(0x04)), KeyboardLayouts.US.strokesFor('a'))
        assertEquals(listOf(stroke(0x04, shift = true)), KeyboardLayouts.US.strokesFor('A'))
        assertEquals(listOf(stroke(0x1F, shift = true)), KeyboardLayouts.US.strokesFor('@'))
        assertEquals(listOf(stroke(0x34, shift = true)), KeyboardLayouts.US.strokesFor('"'))
        assertEquals(listOf(stroke(0x35, shift = true)), KeyboardLayouts.US.strokesFor('~'))
        assertEquals(listOf(stroke(0x27)), KeyboardLayouts.US.strokesFor('0'))
    }

    @Test
    fun `every layout types all printable ASCII except its documented gaps`() {
        val gaps = mapOf("IT" to setOf('`', '~'))
        for (layout in KeyboardLayouts.ALL) {
            val missing = printableAscii.filter { layout.strokesFor(it) == null }.toSet()
            assertEquals("$layout missing", gaps[layout.id].orEmpty(), missing)
            for (c in listOf('\n', '\t', ' ')) assertTrue("$layout '$c'", layout.strokesFor(c) != null)
        }
    }

    @Test
    fun `no two characters share the same single keystroke`() {
        for (layout in KeyboardLayouts.ALL) {
            val seen = HashMap<KeyStroke, Char>()
            for (c in layout.typeableChars) {
                val single = layout.strokesFor(c)!!.singleOrNull() ?: continue
                val other = seen.put(single, c)
                assertNull("$layout: '$c' and '$other' both use $single", other)
            }
        }
    }

    @Test
    fun `dead keys typed alone get a Space after them`() {
        assertEquals(listOf(stroke(0x34), space), KeyboardLayouts.US_INTERNATIONAL.strokesFor('\''))
        assertEquals(listOf(stroke(0x34, shift = true), space), KeyboardLayouts.US_INTERNATIONAL.strokesFor('"'))
        assertEquals(listOf(stroke(0x35), space), KeyboardLayouts.GERMAN.strokesFor('^'))
        assertEquals(listOf(stroke(0x2F), space), KeyboardLayouts.SPANISH.strokesFor('`'))
        // French ^ has its own non-dead key (AltGr+9), which wins over the dead one.
        assertEquals(listOf(stroke(0x26, altGr = true)), KeyboardLayouts.FRENCH.strokesFor('^'))
    }

    @Test
    fun `accented letters use their own key when there is one, else dead key plus letter`() {
        // Own keys.
        assertEquals(listOf(stroke(0x2F)), KeyboardLayouts.GERMAN.strokesFor('ü'))
        assertEquals(listOf(stroke(0x1F)), KeyboardLayouts.FRENCH.strokesFor('é'))
        assertEquals(listOf(stroke(0x33)), KeyboardLayouts.SPANISH.strokesFor('ñ'))
        assertEquals(listOf(stroke(0x34)), KeyboardLayouts.ITALIAN.strokesFor('à'))
        // Composed: French ê = dead ^ then e; Spanish á = dead ´ then a; German é = dead ´ then e.
        assertEquals(listOf(stroke(0x2F), stroke(0x08)), KeyboardLayouts.FRENCH.strokesFor('ê'))
        assertEquals(listOf(stroke(0x34), stroke(0x04)), KeyboardLayouts.SPANISH.strokesFor('á'))
        assertEquals(listOf(stroke(0x34), stroke(0x04, shift = true)), KeyboardLayouts.SPANISH.strokesFor('Á'))
        assertEquals(listOf(stroke(0x2E), stroke(0x08)), KeyboardLayouts.GERMAN.strokesFor('é'))
        // French ã: dead ~ (AltGr+2) then a, where a is the US-Q key.
        assertEquals(listOf(stroke(0x1F, altGr = true), stroke(0x14)), KeyboardLayouts.FRENCH.strokesFor('ã'))
    }

    @Test
    fun `letters follow the layout's key positions`() {
        // German: y and z swapped.
        assertEquals(listOf(stroke(0x1D)), KeyboardLayouts.GERMAN.strokesFor('y'))
        assertEquals(listOf(stroke(0x1C)), KeyboardLayouts.GERMAN.strokesFor('z'))
        // French: a<->q, z<->w, m right of L.
        assertEquals(listOf(stroke(0x14)), KeyboardLayouts.FRENCH.strokesFor('a'))
        assertEquals(listOf(stroke(0x1A)), KeyboardLayouts.FRENCH.strokesFor('z'))
        assertEquals(listOf(stroke(0x33)), KeyboardLayouts.FRENCH.strokesFor('m'))
        // AltGr characters.
        assertEquals(listOf(stroke(0x14, altGr = true)), KeyboardLayouts.GERMAN.strokesFor('@'))
        assertEquals(listOf(stroke(0x21, altGr = true)), KeyboardLayouts.UK.strokesFor('€'))
        assertEquals(listOf(stroke(0x2F, shift = true, altGr = true)), KeyboardLayouts.ITALIAN.strokesFor('{'))
    }

    @Test
    fun `what each layout can't type is reported, not mistyped`() {
        assertNull(KeyboardLayouts.US.strokesFor('é'))
        assertNull(KeyboardLayouts.ITALIAN.strokesFor('~'))
        assertNull(KeyboardLayouts.FRENCH.strokesFor('É')) // no key and no acute dead key on French
        val result = KeyboardLayouts.US.convert("héllo 😀")
        assertEquals(5, result.typeableCount) // h l l o and the space
        assertEquals(listOf('é', '\uD83D', '\uDE00'), result.unsupportedChars)
    }

    @Test
    fun `byId falls back to US`() {
        assertEquals(KeyboardLayouts.GERMAN, KeyboardLayouts.byId("DE"))
        assertEquals(KeyboardLayouts.US, KeyboardLayouts.byId(null))
        assertEquals(KeyboardLayouts.US, KeyboardLayouts.byId("XX"))
    }
}
