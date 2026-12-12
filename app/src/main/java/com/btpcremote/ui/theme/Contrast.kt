package com.btpcremote.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** WCAG AA for normal text. */
const val MIN_TEXT_CONTRAST = 4.5f

/** WCAG contrast ratio between two colours, 1 to 21. */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * Round 7: some phones' Material You palettes are too light to read in
 * light mode (the test Samsung's primary #387AFF is 3.7:1 on the
 * background, and white on it 3.8:1). The app draws text in primary (tab
 * labels, section headers, text buttons) and on it (filled buttons), so
 * each accent role used that way is nudged darker (light theme) or lighter
 * (dark theme), keeping its hue, until it reaches [MIN_TEXT_CONTRAST]
 * against the background and against its "on" colour. Roles that already
 * pass are left exactly as they are.
 */
fun ColorScheme.withReadableAccents(dark: Boolean): ColorScheme {
    fun fix(accent: Color, on: Color): Color = readableAccent(accent, on, listOf(surface, background), dark)
    return copy(
        primary = fix(primary, onPrimary),
        secondary = fix(secondary, onSecondary),
        tertiary = fix(tertiary, onTertiary),
        error = fix(error, onError)
    )
}

/**
 * [accent] moved towards black (light theme) or white (dark theme) in small
 * steps until it has [MIN_TEXT_CONTRAST] against [on] and every one of
 * [backgrounds]; unchanged if it already does. Stops at the end colour if
 * the target can't be met (then it's as readable as this hue allows).
 */
fun readableAccent(accent: Color, on: Color, backgrounds: List<Color>, dark: Boolean): Color {
    fun ok(c: Color) = contrastRatio(c, on) >= MIN_TEXT_CONTRAST &&
        backgrounds.all { contrastRatio(c, it) >= MIN_TEXT_CONTRAST }
    if (ok(accent)) return accent
    val end = if (dark) Color.White else Color.Black
    for (step in 1..40) {
        val c = lerp(accent, end, step / 40f)
        if (ok(c)) return c
    }
    return end
}
