package com.btpcremote.ui

import androidx.compose.ui.graphics.Color
import com.btpcremote.data.ShortcutColor
import com.btpcremote.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 7c: every shortcut swatch's icon is at least 3:1 against it. */
class ShortcutIconTintTest {

    @Test
    fun everySwatchHasAReadableIcon() {
        for (c in ShortcutColor.entries) {
            val r = contrastRatio(c.iconTint(), c.toComposeColor())
            assertTrue("$c: $r", r >= 3f)
        }
    }

    @Test
    fun onlyTheLightSwatchesGetBlackIcons() {
        val black = ShortcutColor.entries.filter { it.iconTint() == Color.Black }.toSet()
        assertEquals(setOf(ShortcutColor.ORANGE, ShortcutColor.YELLOW), black)
    }
}
