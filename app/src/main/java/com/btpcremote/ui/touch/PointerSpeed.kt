package com.btpcremote.ui.touch

/**
 * How far the PC cursor moves for a finger movement, the same on every phone.
 *
 * Touch positions come in screen pixels, and screens differ a lot (this
 * Galaxy has 2.8 pixels per dp, older phones 2 or less), so "one pixel = one
 * cursor step" made the cursor fast on sharp screens - faster than a laptop
 * trackpad. Movement is converted to dp (a fixed physical size) first, then
 * scaled: [COUNTS_PER_DP] cursor steps per dp at Mouse speed 1.0x, which is
 * about half the old speed on this phone and close to a laptop trackpad
 * with Windows' default pointer settings.
 */
object PointerSpeed {
    const val COUNTS_PER_DP = 1.4f

    /** Multiplier from touch pixels to HID mouse counts. */
    fun factor(pixelsPerDp: Float, mouseSpeed: Float): Float = mouseSpeed * COUNTS_PER_DP / pixelsPerDp
}
