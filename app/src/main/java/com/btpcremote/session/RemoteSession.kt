package com.btpcremote.session

import android.util.Log
import com.btpcremote.data.AppSettings
import com.btpcremote.data.EraseMode
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.hid.isUsable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Long-running "work" the phone does for the PC with no finger on the screen:
 * the Jiggler and Send Text's typing loop.
 *
 * These used to run in AppViewModel.viewModelScope. That kept working while
 * the app was merely backgrounded, but swiping the app away from Recents
 * clears the ViewModel - which silently cancelled both loops while the
 * foreground service (and its "Connected" notification) carried on. Verified
 * on-device: a 750-character send stopped at 116, and the Jiggler sent no
 * nudges at all after the swipe.
 *
 * Now the loops run on the scope [com.btpcremote.service.BtRemoteHidService]
 * hands to [attach], so they live exactly as long as the service and the
 * Bluetooth link do, independent of any Activity/ViewModel. The UI only reads
 * the StateFlows here and calls the control functions, like [HidBridge].
 */
object RemoteSession {

    /** Snapshot of an in-progress send, for the notification and the UI. */
    data class SendProgress(
        val typed: Int,
        val total: Int,
        /** Seconds left before typing starts (the "Send in 3 s" countdown), or null once typing. */
        val startsIn: Int? = null
    )

    private var scope: CoroutineScope? = null
    private var settingsProvider: () -> AppSettings = { AppSettings() }

    // ---- Jiggler ----

    private val _jigglerEnabled = MutableStateFlow(false)
    val jigglerEnabled: StateFlow<Boolean> = _jigglerEnabled.asStateFlow()
    private var jigglerJob: Job? = null

    // ---- Send Text ----

    private val _lastSendResult = MutableStateFlow<TextConversionResult?>(null)
    val lastSendResult: StateFlow<TextConversionResult?> = _lastSendResult.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    /** True while a send is parked between characters (never mid-keystroke). */
    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    /** Non-null while a send is running (paused or not). */
    private val _progress = MutableStateFlow<SendProgress?>(null)
    val progress: StateFlow<SendProgress?> = _progress.asStateFlow()

    /** Non-null only once a send has run to completion (not cancelled). */
    private val _lastSentCharCount = MutableStateFlow<Int?>(null)
    val lastSentCharCount: StateFlow<Int?> = _lastSentCharCount.asStateFlow()

    /** Non-null when the last send could not start, or stopped because the link dropped. */
    private val _sendFailure = MutableStateFlow<String?>(null)
    val sendFailure: StateFlow<String?> = _sendFailure.asStateFlow()

    /**
     * Completed sends since the Send Text box was last auto-cleared. Kept
     * here (not in a composable) so a screen remount can't replay a finished
     * send and count it twice - only a completed send or [resetSendsSinceClear]
     * changes it.
     */
    private val _sendsSinceClear = MutableStateFlow(0)
    val sendsSinceClear: StateFlow<Int> = _sendsSinceClear.asStateFlow()

    /** Fires when auto-clear says the Send Text draft should be emptied. The draft itself lives in the UI. */
    private val _clearDraftRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val clearDraftRequests: SharedFlow<Unit> = _clearDraftRequests

    private var sendJob: Job? = null

    // ---- Lifecycle (called by the service) ----

    fun attach(serviceScope: CoroutineScope, settings: () -> AppSettings) {
        scope = serviceScope
        settingsProvider = settings
    }

    /** Service is stopping: end all work and leave no key held down. */
    fun detach() {
        sendJob?.cancel()
        jigglerJob?.cancel()
        _jigglerEnabled.value = false
        _isSending.value = false
        _isPaused.value = false
        _progress.value = null
        HidBridge.releaseAllKeys()
        scope = null
    }

    // ---- Jiggler ----

    /**
     * Nudges the mouse [JIGGLE_DISTANCE] px and straight back every
     * jigglerIntervalSeconds (re-read each cycle, so a Settings change applies
     * on the next nudge), resetting the PC's idle/sleep timer.
     */
    fun setJigglerEnabled(enabled: Boolean) {
        jigglerJob?.cancel()
        val serviceScope = scope
        if (!enabled || serviceScope == null) {
            _jigglerEnabled.value = false
            return
        }
        _jigglerEnabled.value = true
        jigglerJob = serviceScope.launch {
            while (true) {
                delay(settingsProvider().jigglerIntervalSeconds.coerceAtLeast(1) * 1000L)
                HidBridge.sendMouseReport(0, JIGGLE_DISTANCE, 0, 0)
                delay(JIGGLE_STEP_GAP_MS)
                HidBridge.sendMouseReport(0, (-JIGGLE_DISTANCE.toInt()).toByte(), 0, 0)
            }
        }
    }

    // ---- Send Text ----

    fun resetSendsSinceClear() {
        _sendsSinceClear.value = 0
    }

    /**
     * Converts [text] to HID keystrokes and types it on the connected PC, one
     * key at a time. [charsPerSecond], if given, paces real characters at an
     * even rate instead of the default fixed gap.
     *
     * Iterates the original characters (not the flat keystroke list) because
     * two editor auto-behaviors need the actual character, both opt-in via
     * Code editor mode:
     * - Auto-indent: after Enter, [CLEAR_AUTO_INDENT] (Home, Shift+End,
     *   Delete) wipes whatever indentation the editor inserted, since the
     *   text carries its own.
     * - Auto-close brackets: after `{`, `(` or `[`, Delete removes the closer
     *   the editor auto-inserted, so the text's own closer lands cleanly.
     *   (Brackets only - quotes are both opener and closer.)
     *
     * Also opt-in: [EraseMode] (once, before typing), pause-on-space, and
     * auto-scroll-while-sending (a paced scroll report every N characters).
     */
    fun sendText(text: String, charsPerSecond: Int? = null) {
        if (text.isEmpty()) return
        val serviceScope = scope
        if (serviceScope == null) {
            _sendFailure.value = "Remote is off - turn on \"Remote enabled\" in Settings."
            return
        }
        // One layout for the whole send, even if Settings changes mid-send.
        val layout = PcKeyboard.layout.value
        val result = layout.convert(text)
        _lastSendResult.value = result
        val charGapMs = SendTiming.charGapMs(charsPerSecond)
        val s = settingsProvider()
        sendJob?.cancel()
        _lastSentCharCount.value = null
        _sendFailure.value = null
        _isPaused.value = false
        // Reports to a dead link are silently dropped by BluetoothHidManager,
        // so the send checks the link itself, before starting and before
        // every character, rather than "finishing" and claiming success.
        if (!HidBridge.connectionState.value.isUsable()) {
            _sendFailure.value = "Not connected to a PC - nothing was sent."
            return
        }
        val total = result.typeableCount
        Log.i(TAG, "sendText: starting, $total characters, PC layout ${layout.id}")
        sendJob = serviceScope.launch {
            _isSending.value = true
            _progress.value = SendProgress(0, total)
            var typedCount = 0
            try {
                if (s.sendCountdown) {
                    // Time to click into the right window on the PC. Stop
                    // cancels it like any send. Pause holds it, and Resume
                    // starts the full countdown again, so there's always
                    // time to switch windows after resuming.
                    var left = SendTiming.COUNTDOWN_SECONDS
                    while (left > 0) {
                        _progress.value = SendProgress(0, total, startsIn = left)
                        var waited = 0L
                        while (waited < 1000L && !_isPaused.value) {
                            delay(PAUSE_POLL_INTERVAL_MS)
                            waited += PAUSE_POLL_INTERVAL_MS
                        }
                        if (_isPaused.value) {
                            while (_isPaused.value) delay(PAUSE_POLL_INTERVAL_MS)
                            left = SendTiming.COUNTDOWN_SECONDS
                        } else {
                            left--
                        }
                    }
                    _progress.value = SendProgress(0, total)
                    if (!HidBridge.connectionState.value.isUsable()) {
                        _sendFailure.value = "Connection lost before typing started - nothing was sent."
                        return@launch
                    }
                }
                when (s.eraseMode) {
                    EraseMode.ERASE_TO_END -> {
                        // Shift+Ctrl+End selects to the end, Delete removes it - once.
                        HidBridge.pressKeyCombo(
                            (HidKeyCodes.MOD_LEFT_SHIFT.toInt() or HidKeyCodes.MOD_LEFT_CTRL.toInt()).toByte(),
                            HidKeyCodes.KEY_END
                        )
                        delay(KEY_SEND_GAP_MS)
                        HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_DELETE, shift = false))
                        delay(KEY_SEND_GAP_MS)
                    }
                    EraseMode.INSERT_OVERWRITE -> {
                        // Real Insert keystroke, once - the PC's own overwrite mode does the rest.
                        HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_INSERT, shift = false))
                        delay(KEY_SEND_GAP_MS)
                    }
                    EraseMode.OFF -> Unit
                }
                var charsSinceAutoScroll = 0
                for (c in text) {
                    // Pause point: between characters only, polled - Stop
                    // during a pause still cancels cleanly via the job.
                    while (_isPaused.value) {
                        delay(PAUSE_POLL_INTERVAL_MS)
                    }
                    // One character can be several keystrokes (a dead key then
                    // a letter, or a dead key then Space) - see KeyboardLayout.
                    val baseStrokes = layout.strokesFor(c) ?: continue
                    // Plain Enter submits most chat boxes; Shift+Enter adds a line break (opt-in).
                    val strokes = if (c == '\n' && s.newlineAsShiftEnter) {
                        listOf(KeyStroke(HidKeyCodes.KEY_ENTER, shift = true))
                    } else {
                        baseStrokes
                    }
                    if (!HidBridge.connectionState.value.isUsable()) {
                        _sendFailure.value = "Connection lost - stopped after $typedCount of " +
                            "$total characters. The rest was NOT sent."
                        return@launch
                    }
                    strokes.forEachIndexed { i, stroke ->
                        if (i > 0) delay(KEY_SEND_GAP_MS)
                        HidBridge.typeKeystroke(stroke)
                    }
                    typedCount++
                    _progress.value = SendProgress(typedCount, total)
                    delay(charGapMs)
                    if (s.codeEditorMode) when (c) {
                        '\n' -> for (clearStroke in CLEAR_AUTO_INDENT) {
                            HidBridge.typeKeystroke(clearStroke)
                            delay(KEY_SEND_GAP_MS)
                        }
                        in AUTO_CLOSE_BRACKET_CHARS -> {
                            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_DELETE, shift = false))
                            delay(KEY_SEND_GAP_MS)
                        }
                    }
                    if (c == ' ' && s.pauseOnSpaceEnabled) {
                        delay(s.pauseOnSpaceSeconds.coerceAtLeast(1) * 1000L)
                    }
                    if (s.autoScrollWhileSendingEnabled) {
                        charsSinceAutoScroll++
                        if (charsSinceAutoScroll >= s.autoScrollFrequency.coerceAtLeast(1)) {
                            charsSinceAutoScroll = 0
                            // Paced wheel report + all-zero report, like every
                            // other mouse report: an unpaced mouse write
                            // back-to-back with keyboard writes could make a
                            // key release arrive late ("stuck" key in VS Code).
                            HidBridge.sendMouseReport(0, 0, 0, s.autoScrollAmount.coerceAtLeast(1).toByte())
                            delay(KEY_SEND_GAP_MS)
                            HidBridge.sendMouseReport(0, 0, 0, 0)
                            delay(KEY_SEND_GAP_MS)
                        }
                    }
                }
                // Only reached when the loop completed - a Stop skips to finally.
                _lastSentCharCount.value = total
                Log.i(TAG, "sendText: completed, $total keystrokes")
                val current = settingsProvider()
                if (current.autoClearAfterSend) {
                    val updated = _sendsSinceClear.value + 1
                    if (updated >= current.autoClearSendInterval.coerceAtLeast(1)) {
                        _sendsSinceClear.value = 0
                        _clearDraftRequests.tryEmit(Unit)
                    } else {
                        _sendsSinceClear.value = updated
                    }
                }
            } finally {
                // Also runs on cancellation, so a Stop can't leave the UI on
                // "Sending..." or a key held down.
                _isSending.value = false
                _isPaused.value = false
                _progress.value = null
                HidBridge.releaseAllKeys()
            }
        }
    }

    /** Stops an in-progress send immediately - the rest of the text is never sent. */
    fun cancelSend() {
        sendJob?.cancel()
        _isPaused.value = false
    }

    /** Parks an in-progress send between characters; [resumeSend] continues from the next one. */
    fun pauseSend() {
        if (_isSending.value) _isPaused.value = true
    }

    fun resumeSend() {
        _isPaused.value = false
    }

    private const val TAG = "RemoteSession"

    private const val KEY_SEND_GAP_MS = SendTiming.KEY_GAP_MS
    private const val PAUSE_POLL_INTERVAL_MS = 100L

    private val CLEAR_AUTO_INDENT = listOf(
        KeyStroke(HidKeyCodes.KEY_HOME, shift = false),
        KeyStroke(HidKeyCodes.KEY_END, shift = true),
        KeyStroke(HidKeyCodes.KEY_DELETE, shift = false)
    )
    private val AUTO_CLOSE_BRACKET_CHARS = SendTiming.AUTO_CLOSE_BRACKET_CHARS

    // A visibly obvious jump that snaps straight back, so it doesn't drift the cursor.
    private const val JIGGLE_DISTANCE: Byte = 20
    private const val JIGGLE_STEP_GAP_MS = 80L
}
