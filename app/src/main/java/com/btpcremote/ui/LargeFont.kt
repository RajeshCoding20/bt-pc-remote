package com.btpcremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

/**
 * System font size from which layouts switch to their roomier form: rows
 * of buttons stack, segmented choices become lists, the status chip drops
 * its words. Android's font size steps are 1.0, 1.15, 1.3, 1.5, 1.8, 2.0.
 */
const val LARGE_FONT_SCALE = 1.3f

@Composable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
