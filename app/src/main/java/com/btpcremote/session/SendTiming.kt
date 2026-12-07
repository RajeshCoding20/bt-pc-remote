package com.btpcremote.session

import com.btpcremote.data.AppSettings
import com.btpcremote.data.EraseMode
import com.btpcremote.hid.KeyboardLayout

/**
 * Send Text's pacing, shared by the send loop in [RemoteSession] and the
 * "about N s" estimate shown on the tab before sending, so the two can't
 * drift apart. Plain Kotlin so the estimate can be unit-tested.
 */
object SendTiming {
    /**
     * Default gap between real characters, and always the gap for the
     * internal keystrokes (dead-key second strokes, erase mode, code-editor
     * fixes, auto-scroll) regardless of typing speed.
     */
    const val KEY_GAP_MS = 12L

    /**
     * Rough time one keystroke's two Bluetooth reports take on top of the
     * gaps (measured: 400 characters at the default speed took 6.7 s,
     * about 4 ms per character more than the gaps alone). Only used for
     * the estimate.
     */
    const val REPORT_MS = 4L

    /** Seconds Send waits before typing when the countdown option is on. */
    const val COUNTDOWN_SECONDS = 3

    val AUTO_CLOSE_BRACKET_CHARS = setOf('{', '(', '[')

    /** Gap after each character: from the chosen speed, or [KEY_GAP_MS] at the default speed. */
    fun charGapMs(charsPerSecond: Int?): Long =
        charsPerSecond?.let { (1000L / it.coerceAtLeast(1)).coerceAtLeast(1L) } ?: KEY_GAP_MS

    /**
     * Roughly how long sending [text] takes with these options, counting
     * every wait the send loop makes (countdown, gaps, pause on space, code
     * editor fixes, auto-scroll) plus [REPORT_MS] per keystroke. A rough
     * guide: the real time depends on the phone and the Bluetooth link.
     */
    fun estimateMillis(text: String, layout: KeyboardLayout, charsPerSecond: Int?, s: AppSettings): Long {
        val charGap = charGapMs(charsPerSecond)
        var ms = if (s.sendCountdown) COUNTDOWN_SECONDS * 1000L else 0L
        ms += when (s.eraseMode) {
            EraseMode.ERASE_TO_END -> 2 * KEY_GAP_MS
            EraseMode.INSERT_OVERWRITE -> KEY_GAP_MS
            EraseMode.OFF -> 0L
        }
        var typed = 0
        for (c in text) {
            val strokes = layout.strokesFor(c) ?: continue
            typed++
            val strokeCount = if (c == '\n' && s.newlineAsShiftEnter) 1 else strokes.size
            ms += strokeCount * REPORT_MS + (strokeCount - 1) * KEY_GAP_MS + charGap
            if (s.codeEditorMode) {
                if (c == '\n') ms += 3 * KEY_GAP_MS
                else if (c in AUTO_CLOSE_BRACKET_CHARS) ms += KEY_GAP_MS
            }
            if (c == ' ' && s.pauseOnSpaceEnabled) ms += s.pauseOnSpaceSeconds.coerceAtLeast(1) * 1000L
            if (s.autoScrollWhileSendingEnabled && typed % s.autoScrollFrequency.coerceAtLeast(1) == 0) {
                ms += 2 * KEY_GAP_MS
            }
        }
        return ms
    }
}
