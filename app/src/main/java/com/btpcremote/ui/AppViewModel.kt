package com.btpcremote.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.btpcremote.BtPermissions
import com.btpcremote.data.AppSettings
import com.btpcremote.data.CustomShortcut
import com.btpcremote.data.EraseMode
import com.btpcremote.data.NavigationStyle
import com.btpcremote.data.SettingsRepository
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyCharMap
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.hid.isUsable
import com.btpcremote.service.BtRemoteHidService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Root view model shared by the whole Compose UI tree. */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)

    /** The one true connection state - sourced from the foreground service, never guessed. */
    val connectionState: StateFlow<ConnectionState> = HidBridge.connectionState

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _lastSendResult = MutableStateFlow<TextConversionResult?>(null)
    val lastSendResult: StateFlow<TextConversionResult?> = _lastSendResult.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    /**
     * True while an in-progress [sendTextToLaptop] is paused: the typing loop
     * is suspended between characters (never mid-keystroke - [HidBridge.typeKeystroke]
     * always presses and releases together, so there is no "stuck key" risk),
     * waiting to be resumed from the exact next character. Distinct from
     * [cancelSendText]/Stop, which ends the send entirely.
     */
    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    // Non-null only once a send has run to completion (not cancelled) - see
    // sendTextToLaptop. Send Text shows this as a "Sent N characters" line so
    // finishing a send has some positive confirmation, not just the button
    // going back to its idle label.
    private val _lastSentCharCount = MutableStateFlow<Int?>(null)
    val lastSentCharCount: StateFlow<Int?> = _lastSentCharCount.asStateFlow()

    /** Non-null when the last send could not start, or stopped because the link dropped. */
    private val _sendFailure = MutableStateFlow<String?>(null)
    val sendFailure: StateFlow<String?> = _sendFailure.asStateFlow()

    /**
     * Auto-clear progress: completed real sends since the box was last
     * cleared (auto or manual reset of the count). This deliberately lives
     * here and not as `remember`ed state inside
     * [com.btpcremote.ui.screens.SendTextScreen] - that composable
     * is destroyed and recreated by [androidx.navigation.NavHost] every time
     * the user leaves the Send Text tab (e.g. to change the interval in
     * Settings) and comes back, which used to reset a locally-remembered
     * counter to 0 *and* replay the still-non-null [lastSentCharCount] from
     * the ViewModel into a freshly-mounted `LaunchedEffect(lastSentCharCount)`
     * as if a brand new send had just completed - counting one phantom send
     * per remount and clearing the box after fewer real sends than the
     * configured interval. Root-caused via logcat: confirmed
     * `sendsSinceClear(before)=0` firing again with no matching
     * `sendTextToLaptop: send starting` in between. Counting here instead
     * means a screen remount can't touch it at all - only a completed send
     * (below) or an explicit reset can.
     */
    private val _sendsSinceClear = MutableStateFlow(0)
    val sendsSinceClear: StateFlow<Int> = _sendsSinceClear.asStateFlow()

    /**
     * Send Text's draft and typing-speed controls. These live here (Compose
     * snapshot state, so the text field binds to it synchronously) rather
     * than in `remember` inside [com.btpcremote.ui.screens.SendTextScreen]:
     * NavHost creates a brand-new Send Text screen on every tab switch, which
     * used to wipe pasted text when the user hopped to Touchpad to click into
     * the PC's field and came back. Also survives rotation. Auto-clear now
     * clears [sendTextDraft] directly instead of signalling the screen.
     */
    var sendTextDraft by mutableStateOf("")
    var sendTextCustomSpeedEnabled by mutableStateOf(false)
    var sendTextCharsPerSecond by mutableFloatStateOf(10f)

    /** The in-flight [sendTextToLaptop] coroutine, if any - lets [cancelSendText] stop it mid-send. */
    private var sendJob: Job? = null

    /** Bonded (OS-paired) devices, refreshed on demand since pairing can change outside the app. */
    private val _bondedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val bondedDevices: StateFlow<List<BluetoothDevice>> = _bondedDevices.asStateFlow()

    init {
        refreshBondedDevices()
        // One-time: installs the default shortcut set the very first time the
        // app runs, then never again (see its kdoc for why "list is empty"
        // alone isn't the right guard).
        viewModelScope.launch { settingsRepository.seedDefaultShortcutsIfNeeded() }
        // Remember whichever device we actually reach a live HID connection with,
        // so Settings can show it (and let the user jump straight back to it) even
        // after the link drops, without needing its own separate connect flow.
        viewModelScope.launch {
            connectionState.collect { state ->
                if (state is ConnectionState.Connected) {
                    rememberLastConnectedDevice(state.device)
                }
            }
        }
        // A device disappearing from the OS bond list (unpaired on either end)
        // won't show up in [bondedDevices] until re-read - refresh automatically
        // instead of leaving a dead entry in Settings until the user hits refresh.
        viewModelScope.launch {
            HidBridge.deviceUnbonded.collect { refreshBondedDevices() }
        }
    }

    /**
     * Explicit on/off for the HID service, independent of the app being open.
     * Needed because the phone's Bluetooth stack allows only one app at a time
     * to hold the HID Device profile registration - as long as our foreground
     * service is running (which, left to auto-start-on-open alone, is forever,
     * since nothing ever called [BtRemoteHidService.stop]), it holds that slot
     * and blocks any other HID app (e.g. a Play Store PC remote) from
     * registering, even while this app is merely backgrounded rather than
     * force-stopped/uninstalled. Turning this off calls [BtRemoteHidService.stop]
     * so [BluetoothHidManager.stop] actually runs `unregisterApp()` and frees it.
     */
    fun setRemoteEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRemoteEnabled(enabled) }
        val context = getApplication<Application>()
        if (enabled) {
            // Small safety buffer for a quick off-then-on toggle: stop() has to
            // wait for the Bluetooth stack to confirm unregisterApp() before the
            // HID slot is actually free (see BluetoothHidManager.pendingStop's
            // kdoc) - starting again before that confirmation lands risks the
            // new registerApp() racing the old one and never completing, which
            // is the likely cause of "toggled off and on, now stuck disconnected
            // until I reconnect manually." This delay doesn't block the UI (it's
            // a separate launch), it just defers the actual restart briefly.
            viewModelScope.launch {
                delay(REMOTE_TOGGLE_RESTART_GUARD_MS)
                startServiceIfPermitted()
            }
        } else {
            BtRemoteHidService.stop(context)
        }
    }

    /**
     * Whether the Bluetooth runtime permissions are granted. Re-checked on
     * every resume and after every permission dialog (see
     * [onPermissionsMaybeChanged]) since the user can change it in system
     * Settings at any time. The UI shows a "grant permission" banner while
     * this is false instead of silently sitting on "Service off".
     */
    private val _bluetoothPermissionGranted = MutableStateFlow(BtPermissions.hasBluetooth(application))
    val bluetoothPermissionGranted: StateFlow<Boolean> = _bluetoothPermissionGranted.asStateFlow()

    /**
     * Call after a permission dialog closes and on every Activity resume.
     * When permission is (now) granted: re-reads the paired-device list -
     * it read as empty if it was first loaded before the grant - and starts
     * the HID service if the user has the remote enabled.
     */
    fun onPermissionsMaybeChanged() {
        val granted = BtPermissions.hasBluetooth(getApplication())
        _bluetoothPermissionGranted.value = granted
        if (!granted) return
        refreshBondedDevices()
        viewModelScope.launch {
            if (settingsRepository.settings.first().remoteEnabled) startServiceIfPermitted()
        }
    }

    /** The only path that starts the service - never without the Bluetooth permission. */
    private fun startServiceIfPermitted() {
        val context = getApplication<Application>()
        if (!BtPermissions.hasBluetooth(context)) {
            Log.w(TAG, "startServiceIfPermitted: Bluetooth permission missing - not starting service")
            _bluetoothPermissionGranted.value = false
            return
        }
        BtRemoteHidService.start(context)
    }

    fun setMouseSpeed(value: Float) {
        viewModelScope.launch { settingsRepository.setMouseSpeed(value) }
    }

    fun setScrollSpeed(value: Float) {
        viewModelScope.launch { settingsRepository.setScrollSpeed(value) }
    }

    /**
     * Replaces the whole shortcut list in one write - see
     * [SettingsRepository.setCustomShortcuts] for why add/rename/restyle/
     * reorder/remove all funnel through here rather than having their own
     * methods: [com.btpcremote.ui.screens.ShortcutsScreen] always
     * has the current list already (it's passed in as [settings]'s
     * `customShortcuts`), so it builds the new list itself and hands it over.
     */
    fun setCustomShortcuts(shortcuts: List<CustomShortcut>) {
        viewModelScope.launch { settingsRepository.setCustomShortcuts(shortcuts) }
    }

    fun setNavigationStyle(style: NavigationStyle) {
        viewModelScope.launch { settingsRepository.setNavigationStyle(style) }
    }

    fun setAutoClearAfterSend(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoClearAfterSend(enabled) }
        // Restart progress from a clean slate whenever the feature is
        // toggled - otherwise turning it off, sending a few times, then back
        // on would carry over a stale count the user never saw accumulate.
        _sendsSinceClear.value = 0
    }

    fun setAutoClearSendInterval(interval: Int) {
        viewModelScope.launch { settingsRepository.setAutoClearSendInterval(interval) }
    }

    fun setJigglerIntervalSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setJigglerIntervalSeconds(seconds) }
    }

    fun setEraseMode(mode: EraseMode) {
        viewModelScope.launch { settingsRepository.setEraseMode(mode) }
    }

    fun setPauseOnSpaceEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPauseOnSpaceEnabled(enabled) }
    }

    fun setPauseOnSpaceSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.setPauseOnSpaceSeconds(seconds) }
    }

    fun setAutoScrollWhileSendingEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoScrollWhileSendingEnabled(enabled) }
    }

    fun setAutoScrollFrequency(value: Int) {
        viewModelScope.launch { settingsRepository.setAutoScrollFrequency(value) }
    }

    fun setCodeEditorMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCodeEditorMode(enabled) }
    }

    fun setNewlineAsShiftEnter(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setNewlineAsShiftEnter(enabled) }
    }

    fun setAutoScrollAmount(value: Int) {
        viewModelScope.launch { settingsRepository.setAutoScrollAmount(value) }
    }

    // Runtime-only (not persisted) - deliberately resets to off on every fresh
    // process, same as isSending/mouseOverlayEnabled elsewhere: this is a "keep
    // the PC awake right now" session action, not a durable preference. The
    // interval it jiggles on IS persisted (jigglerIntervalSeconds, above),
    // since that's a genuine setting.
    private val _jigglerEnabled = MutableStateFlow(false)
    val jigglerEnabled: StateFlow<Boolean> = _jigglerEnabled.asStateFlow()
    private var jigglerJob: Job? = null

    /**
     * Nudges the mouse a couple of pixels and immediately back - enough
     * movement for Windows to treat as activity and reset its idle/sleep
     * timer, without leaving the cursor anywhere different than where it
     * started. Re-reads [AppSettings.jigglerIntervalSeconds] on every cycle,
     * so changing it in Settings while the Jiggler is already running takes
     * effect on the next nudge, not just the next time it's turned on.
     */
    fun setJigglerEnabled(enabled: Boolean) {
        _jigglerEnabled.value = enabled
        jigglerJob?.cancel()
        if (!enabled) return
        jigglerJob = viewModelScope.launch {
            while (true) {
                delay(settings.value.jigglerIntervalSeconds.coerceAtLeast(1) * 1000L)
                HidBridge.sendMouseReport(0, JIGGLE_DISTANCE, 0, 0)
                delay(JIGGLE_STEP_GAP_MS)
                HidBridge.sendMouseReport(0, (-JIGGLE_DISTANCE.toInt()).toByte(), 0, 0)
            }
        }
    }

    /** Re-reads the OS's bonded-device list. Bluetooth Settings pairing happens outside this app. */
    @SuppressLint("MissingPermission")
    fun refreshBondedDevices() {
        val adapter = (getApplication<Application>().getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
            ?.adapter
        _bondedDevices.value = try {
            adapter?.bondedDevices?.toList().orEmpty()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /** Explicitly (re)connects to an already-bonded device from the Settings list. */
    fun connectToDevice(device: BluetoothDevice) {
        HidBridge.connectToDevice(device)
    }

    @SuppressLint("MissingPermission")
    private fun rememberLastConnectedDevice(device: BluetoothDevice) {
        val name = try {
            device.name ?: device.address
        } catch (e: SecurityException) {
            device.address
        }
        Log.i(TAG, "rememberLastConnectedDevice: persisting lastConnectedDeviceAddress=${device.address} ($name)")
        viewModelScope.launch { settingsRepository.setLastConnectedDevice(device.address, name) }
    }

    /**
     * Converts [text] to HID keystrokes and types it on the connected PC, one
     * key at a time. [charsPerSecond], if given, paces real characters at an
     * even rate instead of the default fixed gap - null (the default) keeps
     * existing behavior unchanged.
     *
     * Iterates the original [text] characters (not the flat [KeyCharMap.convert]
     * keystroke list) because two editor auto-behaviors need to see the actual
     * character, not just its keystroke, to be corrected for:
     *
     * - Auto-indent: a code editor re-indents a new line to match the previous
     *   one right after Enter. The text already carries each line's correct
     *   leading whitespace as literal characters, so that would double up on
     *   top of the editor's own - [CLEAR_AUTO_INDENT] (Home, Shift+End,
     *   Delete) wipes whatever the editor just inserted first.
     * - Auto-close brackets: typing `{`, `(`, or `[` makes editors like VS
     *   Code auto-insert the matching closer immediately after the cursor.
     *   Since the source text later types its own real closer, that phantom
     *   one is never consumed and drifts out of position as a stray extra
     *   character - sending Delete right after the opener removes it before
     *   it can do that, so the real closer typed later lands cleanly instead
     *   of duplicating it. (Deliberately scoped to brackets, not quotes:
     *   quote characters are used as both opener and closer, and telling
     *   which is which without actually parsing the text risks misfiring on
     *   things like an apostrophe inside a string.)
     *
     * Three more behaviors, each off/OFF by default so existing sends are
     * unchanged unless the user opts in via Settings:
     * - [EraseMode]: fires once, before the loop below starts, not per
     *   character - see its kdoc for what each mode does.
     * - Pause-on-space ([AppSettings.pauseOnSpaceEnabled]/[AppSettings.pauseOnSpaceSeconds]):
     *   an extra delay added on top of the normal per-character gap, only
     *   after a literal space is typed.
     * - Auto-scroll-while-sending ([AppSettings.autoScrollWhileSendingEnabled]/
     *   [AppSettings.autoScrollFrequency]/[AppSettings.autoScrollAmount]): a
     *   scroll-down mouse report interleaved every N typed characters, so a
     *   long paste keeps the PC's view roughly caught up to the typing
     *   position instead of typing off the bottom of a fixed viewport.
     */
    fun sendTextToLaptop(text: String, charsPerSecond: Int? = null) {
        if (text.isEmpty()) return
        val result = KeyCharMap.convert(text)
        _lastSendResult.value = result
        val charGapMs = charsPerSecond?.let { (1000L / it.coerceAtLeast(1)).coerceAtLeast(1L) } ?: KEY_SEND_GAP_MS
        val currentSettingsAtSendStart = settings.value
        sendJob?.cancel()
        _lastSentCharCount.value = null
        _sendFailure.value = null
        _isPaused.value = false
        // Reports to a dead link are silently dropped by BluetoothHidManager,
        // so the send must check the link itself rather than "finish" and
        // claim success. Checked before starting and before every character.
        if (!connectionState.value.isUsable()) {
            _sendFailure.value = "Not connected to a PC - nothing was sent."
            return
        }
        sendJob = viewModelScope.launch {
            _isSending.value = true
            var typedCount = 0
            try {
                when (currentSettingsAtSendStart.eraseMode) {
                    EraseMode.ERASE_TO_END -> {
                        // Shift+Ctrl+End selects from the cursor to the end of
                        // the line/document, then Delete removes the selection -
                        // one combo, fired once, not per character.
                        HidBridge.pressKeyCombo(
                            (HidKeyCodes.MOD_LEFT_SHIFT.toInt() or HidKeyCodes.MOD_LEFT_CTRL.toInt()).toByte(),
                            HidKeyCodes.KEY_END
                        )
                        delay(KEY_SEND_GAP_MS)
                        HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_DELETE, shift = false))
                        delay(KEY_SEND_GAP_MS)
                    }
                    EraseMode.INSERT_OVERWRITE -> {
                        // Real Insert keystroke, once - the PC's own overwrite
                        // mode then replaces characters natively as each one
                        // types below; this app never simulates it.
                        HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_INSERT, shift = false))
                        delay(KEY_SEND_GAP_MS)
                    }
                    EraseMode.OFF -> Unit
                }
                var charsSinceAutoScroll = 0
                for (c in text) {
                    // Pause point: parks here between characters (never mid-
                    // keystroke) until resumeSendText() flips the flag back off.
                    // A plain poll loop, not a signal/Deferred, because this is
                    // simple, cooperative-cancellation-friendly (Stop during a
                    // pause still cancels cleanly via the surrounding job), and
                    // a 100ms poll is more than responsive enough for a button
                    // the user just tapped by hand.
                    while (_isPaused.value) {
                        delay(PAUSE_POLL_INTERVAL_MS)
                    }
                    val baseStroke = KeyCharMap.keystrokeFor(c) ?: continue
                    // Plain Enter submits most chat boxes; Shift+Enter adds a
                    // line break there instead (opt-in, see AppSettings).
                    val stroke = if (c == '\n' && currentSettingsAtSendStart.newlineAsShiftEnter) {
                        baseStroke.copy(shift = true)
                    } else {
                        baseStroke
                    }
                    if (!connectionState.value.isUsable()) {
                        _sendFailure.value = "Connection lost - stopped after $typedCount of " +
                            "${result.keystrokes.size} characters. The rest was NOT sent."
                        return@launch
                    }
                    HidBridge.typeKeystroke(stroke)
                    typedCount++
                    delay(charGapMs)
                    // Opt-in only: these Deletes are right in code editors that
                    // auto-indent / auto-close brackets, but anywhere else (or
                    // when inserting mid-document) they erase real text.
                    if (currentSettingsAtSendStart.codeEditorMode) when (c) {
                        '\n' -> for (clearStroke in CLEAR_AUTO_INDENT) {
                            HidBridge.typeKeystroke(clearStroke)
                            delay(KEY_SEND_GAP_MS)
                        }
                        in AUTO_CLOSE_BRACKET_CHARS -> {
                            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.KEY_DELETE, shift = false))
                            delay(KEY_SEND_GAP_MS)
                        }
                    }
                    if (c == ' ' && currentSettingsAtSendStart.pauseOnSpaceEnabled) {
                        delay(currentSettingsAtSendStart.pauseOnSpaceSeconds.coerceAtLeast(1) * 1000L)
                    }
                    if (currentSettingsAtSendStart.autoScrollWhileSendingEnabled) {
                        charsSinceAutoScroll++
                        if (charsSinceAutoScroll >= currentSettingsAtSendStart.autoScrollFrequency.coerceAtLeast(1)) {
                            charsSinceAutoScroll = 0
                            // Matches every other mouse report in this codebase
                            // (Left/Right Click, the Jiggler nudge): a non-zero
                            // report is always followed by an all-zero one, and
                            // both get a KEY_SEND_GAP_MS pacing delay - unlike
                            // the very first version of this feature, which sent
                            // one bare wheel report with zero delay before the
                            // next character's keyboard report. That let a mouse
                            // write land unpaced, back-to-back with a keyboard
                            // write, on the same interrupt channel to the same
                            // device - the likely cause of a keyboard release
                            // report arriving late/out of order and leaving a
                            // key or modifier looking "stuck" to the receiving
                            // app (reported as VS Code freezing).
                            HidBridge.sendMouseReport(
                                0, 0, 0,
                                currentSettingsAtSendStart.autoScrollAmount.coerceAtLeast(1).toByte()
                            )
                            delay(KEY_SEND_GAP_MS)
                            HidBridge.sendMouseReport(0, 0, 0, 0)
                            delay(KEY_SEND_GAP_MS)
                        }
                    }
                }
                // Only reached if the loop above ran to completion - a Stop
                // mid-send throws out of the loop via cooperative cancellation
                // and skips straight to finally, so this correctly stays null
                // (no "Sent" confirmation) on a cancelled send.
                _lastSentCharCount.value = result.keystrokes.size
                // Auto-clear counting lives here, not in SendTextScreen - see
                // _sendsSinceClear's kdoc for why. Only a send that actually
                // finished (this line) advances it; a cancelled send never
                // reaches here, same as the "Sent N characters" confirmation.
                val currentSettings = settings.value
                if (currentSettings.autoClearAfterSend) {
                    val updated = _sendsSinceClear.value + 1
                    if (updated >= currentSettings.autoClearSendInterval.coerceAtLeast(1)) {
                        _sendsSinceClear.value = 0
                        sendTextDraft = ""
                    } else {
                        _sendsSinceClear.value = updated
                    }
                }
            } finally {
                // Also runs on cancellation (cooperative cancellation still
                // unwinds through finally), so a Stop mid-send can't leave the
                // UI stuck on "Sending..." or a key held down.
                _isSending.value = false
                HidBridge.releaseAllKeys()
            }
        }
    }

    /** Stops an in-progress [sendTextToLaptop] immediately - the rest of the text is never sent. */
    fun cancelSendText() {
        sendJob?.cancel()
        _isPaused.value = false
    }

    /**
     * Freezes an in-progress send between characters - distinct from
     * [cancelSendText]: the job keeps running, just parked, so
     * [resumeSendText] continues from the exact next character rather than
     * starting over. No-op if nothing is currently sending.
     */
    fun pauseSendText() {
        if (_isSending.value) _isPaused.value = true
    }

    /** Continues a send previously frozen by [pauseSendText] from where it left off. */
    fun resumeSendText() {
        _isPaused.value = false
    }

    /**
     * Shutdown and Restart used to send [com.btpcremote.hid.SystemControlCodes.POWER_DOWN]
     * / `COLD_RESTART` over the HID System Control collection, the same way
     * Sleep (`SystemControlCodes.SLEEP`, still sent directly from
     * [com.btpcremote.ui.screens.SystemControlScreen]) is - but
     * unlike Sleep, neither ever did anything on Windows.
     * Windows' HID input driver only actually implements System Power Down and
     * System Sleep from that collection (and even Power Down just replays
     * whatever the PC's physical power button is configured to do in Power
     * Options - often "Sleep", not "Shut down"); System Cold/Warm Restart isn't
     * wired up by Windows at all, so it silently did nothing. Windows' Power
     * User menu keyboard shortcut - Win+X, then U (Shut down or sign out
     * submenu), then U (Shut down) or R (Restart) - is a real keyboard path
     * that works regardless of Power Options config and doesn't depend on
     * Windows supporting a HID usage it doesn't, so both actions go through
     * that instead. See [com.btpcremote.ui.screens.SystemControlScreen].
     */
    fun sendShutdown() = sendPowerUserMenuAction(finalKeyLetter = 'u')

    fun sendRestart() = sendPowerUserMenuAction(finalKeyLetter = 'r')

    /** Same Power User menu path as Shutdown/Restart, just I ("Sign out") instead of U/R - see their kdoc. */
    fun sendSignOut() = sendPowerUserMenuAction(finalKeyLetter = 'i')

    private fun sendPowerUserMenuAction(finalKeyLetter: Char) {
        viewModelScope.launch {
            // Win+X: open the Power User menu.
            // Paced: Win+X is a shell hotkey, same as Win+PrtScn - back-to-back
            // press/release reports may not register (see pressKeyComboPaced).
            HidBridge.pressKeyComboPaced(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('x' - 'a'))
            delay(POWER_MENU_STEP_DELAY_MS)
            // U: "Shut down or sign out" submenu.
            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.letter('u' - 'a'), shift = false))
            delay(POWER_MENU_STEP_DELAY_MS)
            // U = Shut down, R = Restart, I = Sign out.
            HidBridge.typeKeystroke(KeyStroke(HidKeyCodes.letter(finalKeyLetter - 'a'), shift = false))
        }
    }

    companion object {
        // Default gap between real characters when no custom typing speed is
        // requested, and always the gap used for the internal correction
        // keystrokes below regardless of typing speed - those aren't
        // user-visible "typed characters" so they stay fast and fixed.
        private const val KEY_SEND_GAP_MS = 12L
        private const val PAUSE_POLL_INTERVAL_MS = 100L
        private const val REMOTE_TOGGLE_RESTART_GUARD_MS = 1200L

        // Home, then Shift+End to select to end of line (whatever the editor
        // auto-indented), then Delete to clear it - run after every Enter, see
        // sendTextToLaptop.
        private val CLEAR_AUTO_INDENT = listOf(
            KeyStroke(HidKeyCodes.KEY_HOME, shift = false),
            KeyStroke(HidKeyCodes.KEY_END, shift = true),
            KeyStroke(HidKeyCodes.KEY_DELETE, shift = false)
        )

        // Unambiguous bracket openers only - see sendTextToLaptop's kdoc for
        // why quotes are deliberately excluded.
        private val AUTO_CLOSE_BRACKET_CHARS = setOf('{', '(', '[')

        // Gap between each step of the Win+X power-user-menu sequence (see
        // sendPowerUserMenuAction) - long enough for the flyout menu's own
        // open animation to finish before the next keystroke targets it.
        private const val POWER_MENU_STEP_DELAY_MS = 400L

        // How far the Jiggler nudges the cursor each cycle, and how long it
        // pauses between the "there" and "back" halves of that nudge. 4px
        // (the original value) was too small to actually notice on screen -
        // bumped to a visibly-obvious jump while still snapping straight back
        // to the same spot, so it doesn't drift the cursor or disrupt normal
        // use in between nudges.
        private const val JIGGLE_DISTANCE: Byte = 20
        private const val JIGGLE_STEP_GAP_MS = 80L

        private const val TAG = "AppViewModel"
    }
}
