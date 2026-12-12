package com.btpcremote.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.app.NotificationManager
import android.content.Context
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.btpcremote.BtRemoteApp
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
import com.btpcremote.data.KeepScreenOn
import com.btpcremote.data.NavigationStyle
import com.btpcremote.data.ThemeMode
import com.btpcremote.data.SettingsRepository
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.deviceOrNull
import com.btpcremote.session.RemoteSession
import com.btpcremote.hid.HidKeyCodes
import com.btpcremote.hid.KeyStroke
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.hid.TextConversionResult
import com.btpcremote.service.BtRemoteHidService
import com.btpcremote.ui.screens.ControlsSection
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

    /**
     * Same settings, but null until DataStore has actually been read. The
     * "Connect to a computer" empty state keys off "no saved PC", and the
     * defaults in [settings] say exactly that for the first frames after
     * launch - this stops it flashing up for users who do have a saved PC.
     */
    val loadedSettings: StateFlow<AppSettings?> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Send Text and Jiggler state now lives in RemoteSession, which runs in
    // the foreground service - see its kdoc. These are pass-throughs so the
    // screens don't change.
    val lastSendResult: StateFlow<TextConversionResult?> = RemoteSession.lastSendResult
    val isSending: StateFlow<Boolean> = RemoteSession.isSending
    val sendProgress: StateFlow<RemoteSession.SendProgress?> = RemoteSession.progress
    val isPaused: StateFlow<Boolean> = RemoteSession.isPaused
    val lastSentCharCount: StateFlow<Int?> = RemoteSession.lastSentCharCount
    val sendFailure: StateFlow<String?> = RemoteSession.sendFailure
    val sendsSinceClear: StateFlow<Int> = RemoteSession.sendsSinceClear
    val jigglerEnabled: StateFlow<Boolean> = RemoteSession.jigglerEnabled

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

    /** Bonded (OS-paired) devices, refreshed on demand since pairing can change outside the app. */
    private val _bondedDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val bondedDevices: StateFlow<List<BluetoothDevice>> = _bondedDevices.asStateFlow()

    init {
        // The PC's keyboard layout, for the Keyboard tab and warnings even
        // while the service isn't running (the service keeps it in step too).
        viewModelScope.launch {
            settingsRepository.settings.collect { PcKeyboard.setLayout(it.keyboardLayoutId) }
        }
        refreshBondedDevices()
        // Auto-clear decides in the service; the draft lives here.
        viewModelScope.launch {
            RemoteSession.clearDraftRequests.collect { sendTextDraft = "" }
        }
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
        refreshSystemStatus()
        val granted = BtPermissions.hasBluetooth(getApplication())
        _bluetoothPermissionGranted.value = granted
        if (!granted) return
        refreshBondedDevices()
        forgetSavedPcIfUnpaired()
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

    /**
     * Whether this app's notifications can show: app-level switch and the
     * status channel both on (and, on Android 13+, the permission granted -
     * areNotificationsEnabled covers that). Without them the user loses the
     * connection status and the Pause/Stop buttons, so the UI hints at it.
     */
    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    /**
     * Whether Android exempts the app from battery optimization (Samsung's
     * "Unrestricted"). Without it, Samsung/Xiaomi/OnePlus tend to kill the
     * foreground service overnight - the "disconnects by itself" complaint.
     */
    private val _batteryUnrestricted = MutableStateFlow(true)
    val batteryUnrestricted: StateFlow<Boolean> = _batteryUnrestricted.asStateFlow()

    /** Re-read on every resume: the user may have just changed either in system Settings. */
    fun refreshSystemStatus() {
        val app = getApplication<Application>()
        val manager = NotificationManagerCompat.from(app)
        val channelBlocked = manager.getNotificationChannel(BtRemoteApp.NOTIFICATION_CHANNEL_ID)
            ?.importance == NotificationManager.IMPORTANCE_NONE
        _notificationsEnabled.value = manager.areNotificationsEnabled() && !channelBlocked
        val power = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        _batteryUnrestricted.value = power?.isIgnoringBatteryOptimizations(app.packageName) ?: true
    }

    fun finishOnboarding() {
        viewModelScope.launch { settingsRepository.setOnboardingDone() }
    }

    fun dismissNotificationHint() {
        viewModelScope.launch { settingsRepository.setNotificationHintDismissed() }
    }

    fun dismissBatteryHint() {
        viewModelScope.launch { settingsRepository.setBatteryHintDismissed() }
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

    fun setReverseScroll(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setReverseScroll(enabled) }
    }

    fun setPointerButtons(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPointerButtons(enabled) }
    }

    fun setKeyboardLayout(id: String) {
        PcKeyboard.setLayout(id) // right away, before the setting round-trips through DataStore
        viewModelScope.launch { settingsRepository.setKeyboardLayout(id) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setKeepScreenOn(value: KeepScreenOn) {
        viewModelScope.launch { settingsRepository.setKeepScreenOn(value) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setNavigationStyle(style: NavigationStyle) {
        viewModelScope.launch { settingsRepository.setNavigationStyle(style) }
    }

    fun setAutoClearAfterSend(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoClearAfterSend(enabled) }
        // Restart progress from a clean slate whenever the feature is
        // toggled - otherwise turning it off, sending a few times, then back
        // on would carry over a stale count the user never saw accumulate.
        RemoteSession.resetSendsSinceClear()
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

    fun setSendCountdown(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSendCountdown(enabled) }
    }

    fun setPhoneVolumeKeysOnMedia(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPhoneVolumeKeysOnMedia(enabled) }
    }

    fun setPhoneVolumeKeysOnPresent(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPhoneVolumeKeysOnPresent(enabled) }
    }

    fun setAutoScrollAmount(value: Int) {
        viewModelScope.launch { settingsRepository.setAutoScrollAmount(value) }
    }

    /** Runtime-only "keep the PC awake now" action; runs in the service via [RemoteSession]. */
    fun setJigglerEnabled(enabled: Boolean) = RemoteSession.setJigglerEnabled(enabled)

    /**
     * Runs on every resume: if the saved PC is no longer paired with this
     * phone (unpaired in Android's Bluetooth settings while the app was in
     * the background), forget it, so the "Not connected to <PC>" bar doesn't
     * offer a Connect that can never work. Needed because the bond-change
     * broadcast never reaches this app on some phones (see
     * BluetoothHidManager.isStillBonded).
     *
     * Only while Bluetooth is on: with it off the bonded list reads as
     * empty, which would wrongly wipe a perfectly good saved PC.
     */
    @SuppressLint("MissingPermission")
    private fun forgetSavedPcIfUnpaired() {
        val adapter = (getApplication<Application>().getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
            ?.adapter ?: return
        val bonded = try {
            if (!adapter.isEnabled) return
            adapter.bondedDevices.map { it.address }.toSet()
        } catch (e: SecurityException) {
            return
        }
        viewModelScope.launch {
            val saved = settingsRepository.settings.first().lastConnectedDeviceAddress ?: return@launch
            if (saved !in bonded) {
                Log.i(TAG, "forgetSavedPcIfUnpaired: saved device $saved is no longer paired - forgetting it")
                settingsRepository.clearLastConnectedDeviceIfMatches(saved)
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

    /** User-initiated disconnect; the manager won't auto-reconnect after it. */
    fun disconnectDevice() {
        HidBridge.disconnect()
    }

    /**
     * App-side "forget": disconnect if it's the current PC (stopping any
     * reconnect) and drop it as the saved PC. The OS-level unpair happens in
     * Android's Bluetooth settings, which the Devices screen opens next -
     * apps have no supported API to remove a bond themselves.
     */
    fun forgetDevice(device: BluetoothDevice) {
        val state = connectionState.value
        val current = state.deviceOrNull() ?: (state as? ConnectionState.Error)?.device
        if (current?.address == device.address) HidBridge.disconnect()
        viewModelScope.launch { settingsRepository.clearLastConnectedDeviceIfMatches(device.address) }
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

    /** Types [text] on the PC. Runs in the service via [RemoteSession], so it survives the UI going away. */
    fun sendTextToLaptop(text: String, charsPerSecond: Int? = null) = RemoteSession.sendText(text, charsPerSecond)

    fun cancelSendText() = RemoteSession.cancelSend()

    fun pauseSendText() = RemoteSession.pauseSend()

    fun resumeSendText() = RemoteSession.resumeSend()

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

    /**
     * Same Power User menu path, H ("Hibernate"). The submenu only lists
     * Hibernate when hibernation is enabled on the PC (`powercfg /h on`)
     * AND "Hibernate" is ticked under Power Options -> "Choose what the
     * power buttons do" -> "Show in power menu" (off by default). Otherwise
     * H matches nothing and the menu stays open with keyboard focus, where
     * a later u/r/i typed from the app would shut down, restart or sign out
     * - so two Escapes close the submenu and the menu afterwards. Only
     * here: after Restart/Shut down/Sign out an Escape could cancel
     * Windows' "apps are preventing shutdown" screen.
     */
    fun sendHibernate() = sendPowerUserMenuAction(finalKeyLetter = 'h', closeMenuAfter = true)

    /**
     * Ctrl+Alt+Del, then Down + Enter: the second entry of Windows'
     * Ctrl+Alt+Del screen (Lock, Switch user, Sign out, ...). The Win+X menu
     * has no Switch user entry. Ctrl+Alt+Del from a HID keyboard is a real
     * secure attention sequence, so Windows shows the screen; it takes a
     * moment to switch desktops, hence the longer first wait. Checked on
     * Windows 11 (2026-12-12): the screen opens with Lock selected, and
     * Down moves to Switch user. Picked by position: where switching users
     * is turned off by policy, the second entry is Sign out (the confirm
     * dialog and the ⓘ box say so). The keys are sent blind; there's no way
     * to see the screen from here.
     */
    fun sendSwitchUser() = runSystemSequence {
        HidBridge.pressKeyComboPaced(
            (HidKeyCodes.MOD_LEFT_CTRL.toInt() or HidKeyCodes.MOD_LEFT_ALT.toInt()).toByte(),
            HidKeyCodes.KEY_DELETE
        )
        delay(SECURE_SCREEN_OPEN_DELAY_MS)
        HidBridge.pressKeyCombo(0, HidKeyCodes.KEY_DOWN_ARROW)
        delay(POWER_MENU_STEP_DELAY_MS)
        HidBridge.pressKeyCombo(0, HidKeyCodes.KEY_ENTER)
    }

    /**
     * True while a multi-step System sequence (power menu, Ctrl+Alt+Del) is
     * still sending. The System tab disables its buttons meanwhile: another
     * hotkey in between (Win+D...) would close the menu, and the rest of the
     * sequence would land in whatever window came to the front.
     */
    var systemSequenceRunning by mutableStateOf(false)
        private set

    /**
     * The Controls tab's open section. Held here, not in the screen, so the
     * tab reopens on the last section used after visiting another tab (for
     * the app's lifetime; a fresh start opens Media).
     */
    var controlsSection by mutableStateOf(ControlsSection.MEDIA)



    private fun runSystemSequence(block: suspend () -> Unit) {
        if (systemSequenceRunning) return
        systemSequenceRunning = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                systemSequenceRunning = false
            }
        }
    }

    private fun sendPowerUserMenuAction(finalKeyLetter: Char, closeMenuAfter: Boolean = false) = runSystemSequence {
        // Win+X: open the Power User menu.
        // Paced: Win+X is a shell hotkey, same as Win+PrtScn - back-to-back
        // press/release reports may not register (see pressKeyComboPaced).
        HidBridge.pressKeyComboPaced(HidKeyCodes.MOD_LEFT_GUI, HidKeyCodes.letter('x' - 'a'))
        delay(POWER_MENU_STEP_DELAY_MS)
        // U: "Shut down or sign out" submenu.
        HidBridge.pressKeyCombo(0, HidKeyCodes.letter('u' - 'a'))
        delay(POWER_MENU_STEP_DELAY_MS)
        // U = Shut down, R = Restart, I = Sign out, H = Hibernate.
        HidBridge.pressKeyCombo(0, HidKeyCodes.letter(finalKeyLetter - 'a'))
        if (closeMenuAfter) {
            // In case the letter matched nothing: close the submenu, then the menu.
            delay(POWER_MENU_STEP_DELAY_MS)
            HidBridge.pressKeyCombo(0, HidKeyCodes.KEY_ESCAPE)
            delay(POWER_MENU_STEP_DELAY_MS)
            HidBridge.pressKeyCombo(0, HidKeyCodes.KEY_ESCAPE)
        }
    }

    companion object {
        private const val REMOTE_TOGGLE_RESTART_GUARD_MS = 1200L

        // Gap between each step of the Win+X power-user-menu sequence (see
        // sendPowerUserMenuAction) - long enough for the flyout menu's own
        // open animation to finish before the next keystroke targets it.
        private const val POWER_MENU_STEP_DELAY_MS = 400L

        // Ctrl+Alt+Del switches to the secure desktop, which is slower than
        // a flyout menu opening.
        private const val SECURE_SCREEN_OPEN_DELAY_MS = 1500L

        private const val TAG = "AppViewModel"
    }
}
