package com.btpcremote.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 7c: accents too light to read get nudged until they pass 4.5:1. */
class ContrastTest {

    // Measured on the test Samsung in light mode (Material You).
    private val samsungPrimary = Color(0xFF387AFF)
    private val samsungSurface = Color(0xFFF8F8FA)
    private val onPrimaryWhite = Color(0xFFFCFCFF)

    @Test
    fun contrastRatioMatchesWcag() {
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(1f, contrastRatio(Color.Red, Color.Red), 0.001f)
        // The screenshot measurement: primary text on the background.
        assertEquals(3.67f, contrastRatio(samsungPrimary, samsungSurface), 0.02f)
    }

    @Test
    fun tooLightPrimaryIsDarkenedUntilReadable() {
        val fixed = readableAccent(samsungPrimary, onPrimaryWhite, listOf(samsungSurface), dark = false)
        assertTrue(contrastRatio(fixed, samsungSurface) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(fixed, onPrimaryWhite) >= MIN_TEXT_CONTRAST)
        // Still blue, just darker: blue stays the strongest channel.
        assertTrue(fixed.blue > fixed.red && fixed.blue > fixed.green)
        assertTrue(fixed.luminance() < samsungPrimary.luminance())
    }

    @Test
    fun readableAccentIsLeftAlone() {
        val ok = Color(0xFF1565C0) // the app's own light primary, 5.75:1 on white
        assertEquals(ok, readableAccent(ok, Color.White, listOf(Color.White), dark = false))
    }

    @Test
    fun darkFallbackErrorIsLightened() {
        // Android 9-11 dark theme: #B00020 on the dark background was about 2.6:1.
        val scheme = darkColorScheme(error = Color(0xFFB00020)).withReadableAccents(dark = true)
        assertTrue(contrastRatio(scheme.error, scheme.surface) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(scheme.error, scheme.background) >= MIN_TEXT_CONTRAST)
        assertTrue(contrastRatio(scheme.error, scheme.onError) >= MIN_TEXT_CONTRAST)
    }
}
