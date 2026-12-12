package com.btpcremote.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "app_settings")

/** Persisted user preferences: mouse/scroll tuning, Send Text options, shortcuts, device history. */
data class AppSettings(
    val mouseSpeed: Float = 1.0f,
    val scrollSpeed: Float = 1.0f,
    /**
     * Off (default): PC/mouse-wheel style - fingers up scroll the page up.
     * On: phone style - fingers up push the content up (page scrolls down).
     * Applies to the scroll strip and two-finger scroll.
     */
    val reverseScroll: Boolean = false,
    /**
     * Arrow buttons on the Touchpad tab that step the cursor (Round 7).
     * Off by default; they show anyway while TalkBack is on, since TalkBack
     * takes over the pad's drag gestures.
     */
    val pointerButtons: Boolean = false,
    /**
     * Whether the HID foreground service should be running at all. Defaults to
     * true so existing behavior (auto-start on app open) is unchanged, but lets
     * the user explicitly release the phone's single system-wide HID Device
     * profile slot - e.g. to let another Bluetooth HID app (Play Store remote,
     * etc.) register - without having to uninstall this app to force the
     * process to die.
     */
    val remoteEnabled: Boolean = true,
    val customShortcuts: List<CustomShortcut> = emptyList(),
    /** True once [SettingsRepository.seedDefaultShortcutsIfNeeded] has run - see its kdoc. */
    val shortcutsSeeded: Boolean = false,
    val lastConnectedDeviceAddress: String? = null,
    val lastConnectedDeviceName: String? = null,
    val navigationStyle: NavigationStyle = NavigationStyle.TABS,
    /** Send Text: whether the message box clears itself automatically - see [autoClearSendInterval]. */
    val autoClearAfterSend: Boolean = false,
    /** Send Text clears the box every this-many sends when [autoClearAfterSend] is on; 1 = every send ("once"). */
    val autoClearSendInterval: Int = 1,
    /** Jiggler (System tab): seconds between each tiny nudge while it's switched on. */
    val jigglerIntervalSeconds: Int = 30,
    /** Send Text: which erase behavior (if any) fires once before typing begins - see [EraseMode]. */
    val eraseMode: EraseMode = EraseMode.OFF,
    /** Send Text: whether typing pauses on every space character - see [pauseOnSpaceSeconds]. Off by default. */
    val pauseOnSpaceEnabled: Boolean = false,
    /** Send Text: how many seconds to pause on each space when [pauseOnSpaceEnabled] is on. */
    val pauseOnSpaceSeconds: Int = 1,
    /** Send Text: whether periodic scroll-down commands are interleaved with typing - see [autoScrollFrequency]/[autoScrollAmount]. Off by default. */
    val autoScrollWhileSendingEnabled: Boolean = false,
    /** Send Text: sends one auto-scroll-down command every this-many typed characters. */
    val autoScrollFrequency: Int = 20,
    /** Send Text: how many wheel "clicks" each auto-scroll-down command scrolls. */
    val autoScrollAmount: Int = 1,
    /**
     * Send Text: after each Enter, clear the editor's auto-indent (Home,
     * Shift+End, Delete), and after each `(`/`[`/`{` delete the editor's
     * auto-inserted closer. Only correct in code editors that do both -
     * anywhere else those Deletes erase real text - so it's opt-in.
     */
    val codeEditorMode: Boolean = false,
    /** Send Text: type line breaks as Shift+Enter, so chat boxes add a new line instead of sending. */
    val newlineAsShiftEnter: Boolean = false,
    /** Send Text: wait 3 seconds after Send before typing, to click into the right PC window. */
    val sendCountdown: Boolean = false,
    /** Media tab: the phone's volume buttons change the PC's volume while that tab is open. */
    val phoneVolumeKeysOnMedia: Boolean = true,
    /** Present tab: the phone's volume buttons go to the next / previous slide. */
    val phoneVolumeKeysOnPresent: Boolean = true,
    /** First-run onboarding finished (or skipped as an existing install - see seedDefaultShortcutsIfNeeded). */
    val onboardingDone: Boolean = false,
    /** The user closed the "notifications are off" hint. */
    val notificationHintDismissed: Boolean = false,
    /** The user closed the "allow unrestricted battery" hint. */
    val batteryHintDismissed: Boolean = false,
    /**
     * The keyboard layout the PC is set to (a KeyboardLayout id, e.g. "DE").
     * The PC can't report it, so the user picks it; Send Text, the Keyboard
     * tab and letter shortcuts all depend on it. US by default.
     */
    val keyboardLayoutId: String = "US",
    /** Vibrate on button and key presses. On by default. */
    val hapticsEnabled: Boolean = true,
    /** Keep the phone's screen on while connected to a PC. Off (NEVER) by default. */
    val keepScreenOn: KeepScreenOn = KeepScreenOn.NEVER,
    /** Light/dark theme; SYSTEM follows the phone. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MOUSE_SPEED = floatPreferencesKey("mouse_speed")
        val SCROLL_SPEED = floatPreferencesKey("scroll_speed")
        val REMOTE_ENABLED = booleanPreferencesKey("remote_enabled")
        val CUSTOM_SHORTCUTS = stringPreferencesKey("custom_shortcuts")
        val SHORTCUTS_SEEDED = booleanPreferencesKey("shortcuts_seeded")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val NAVIGATION_STYLE = stringPreferencesKey("navigation_style")
        val AUTO_CLEAR_AFTER_SEND = booleanPreferencesKey("auto_clear_after_send")
        val AUTO_CLEAR_SEND_INTERVAL = intPreferencesKey("auto_clear_send_interval")
        val JIGGLER_INTERVAL_SECONDS = intPreferencesKey("jiggler_interval_seconds")
        val ERASE_MODE = stringPreferencesKey("erase_mode")
        val PAUSE_ON_SPACE_ENABLED = booleanPreferencesKey("pause_on_space_enabled")
        val PAUSE_ON_SPACE_SECONDS = intPreferencesKey("pause_on_space_seconds")
        val AUTO_SCROLL_WHILE_SENDING_ENABLED = booleanPreferencesKey("auto_scroll_while_sending_enabled")
        val AUTO_SCROLL_FREQUENCY = intPreferencesKey("auto_scroll_frequency")
        val AUTO_SCROLL_AMOUNT = intPreferencesKey("auto_scroll_amount")
        val CODE_EDITOR_MODE = booleanPreferencesKey("code_editor_mode")
        val NEWLINE_AS_SHIFT_ENTER = booleanPreferencesKey("newline_as_shift_enter")
        val SEND_COUNTDOWN = booleanPreferencesKey("send_countdown")
        val PHONE_VOLUME_KEYS_ON_MEDIA = booleanPreferencesKey("phone_volume_keys_on_media")
        val PHONE_VOLUME_KEYS_ON_PRESENT = booleanPreferencesKey("phone_volume_keys_on_present")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val NOTIFICATION_HINT_DISMISSED = booleanPreferencesKey("notification_hint_dismissed")
        val BATTERY_HINT_DISMISSED = booleanPreferencesKey("battery_hint_dismissed")
        val KEYBOARD_LAYOUT = stringPreferencesKey("keyboard_layout")
        val REVERSE_SCROLL = booleanPreferencesKey("reverse_scroll")
        val POINTER_BUTTONS = booleanPreferencesKey("pointer_buttons")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val KEEP_SCREEN_ON = stringPreferencesKey("keep_screen_on")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            mouseSpeed = prefs[Keys.MOUSE_SPEED] ?: 1.0f,
            scrollSpeed = prefs[Keys.SCROLL_SPEED] ?: 1.0f,
            reverseScroll = prefs[Keys.REVERSE_SCROLL] ?: false,
            pointerButtons = prefs[Keys.POINTER_BUTTONS] ?: false,
            remoteEnabled = prefs[Keys.REMOTE_ENABLED] ?: true,
            customShortcuts = decodeShortcuts(prefs[Keys.CUSTOM_SHORTCUTS] ?: ""),
            shortcutsSeeded = prefs[Keys.SHORTCUTS_SEEDED] ?: false,
            lastConnectedDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS],
            lastConnectedDeviceName = prefs[Keys.LAST_DEVICE_NAME],
            navigationStyle = prefs[Keys.NAVIGATION_STYLE]?.let { raw ->
                runCatching { NavigationStyle.valueOf(raw) }.getOrDefault(NavigationStyle.TABS)
            } ?: NavigationStyle.TABS,
            autoClearAfterSend = prefs[Keys.AUTO_CLEAR_AFTER_SEND] ?: false,
            autoClearSendInterval = prefs[Keys.AUTO_CLEAR_SEND_INTERVAL] ?: 1,
            jigglerIntervalSeconds = prefs[Keys.JIGGLER_INTERVAL_SECONDS] ?: 30,
            eraseMode = prefs[Keys.ERASE_MODE]?.let { raw ->
                runCatching { EraseMode.valueOf(raw) }.getOrDefault(EraseMode.OFF)
            } ?: EraseMode.OFF,
            pauseOnSpaceEnabled = prefs[Keys.PAUSE_ON_SPACE_ENABLED] ?: false,
            pauseOnSpaceSeconds = prefs[Keys.PAUSE_ON_SPACE_SECONDS] ?: 1,
            autoScrollWhileSendingEnabled = prefs[Keys.AUTO_SCROLL_WHILE_SENDING_ENABLED] ?: false,
            autoScrollFrequency = prefs[Keys.AUTO_SCROLL_FREQUENCY] ?: 20,
            autoScrollAmount = prefs[Keys.AUTO_SCROLL_AMOUNT] ?: 1,
            codeEditorMode = prefs[Keys.CODE_EDITOR_MODE] ?: false,
            newlineAsShiftEnter = prefs[Keys.NEWLINE_AS_SHIFT_ENTER] ?: false,
            sendCountdown = prefs[Keys.SEND_COUNTDOWN] ?: false,
            phoneVolumeKeysOnMedia = prefs[Keys.PHONE_VOLUME_KEYS_ON_MEDIA] ?: true,
            phoneVolumeKeysOnPresent = prefs[Keys.PHONE_VOLUME_KEYS_ON_PRESENT] ?: true,
            // Unset = decided on first run (seedDefaultShortcutsIfNeeded).
            // Until then, an install that has already run before (shortcuts
            // seeded) counts as done, so existing users never see onboarding
            // and a fresh install never flashes the main screen first.
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: (prefs[Keys.SHORTCUTS_SEEDED] == true),
            notificationHintDismissed = prefs[Keys.NOTIFICATION_HINT_DISMISSED] ?: false,
            batteryHintDismissed = prefs[Keys.BATTERY_HINT_DISMISSED] ?: false,
            keyboardLayoutId = prefs[Keys.KEYBOARD_LAYOUT] ?: "US",
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON]?.let { raw ->
                KeepScreenOn.entries.firstOrNull { it.name == raw }
            } ?: KeepScreenOn.NEVER,
            themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                ThemeMode.entries.firstOrNull { it.name == raw }
            } ?: ThemeMode.SYSTEM
        )
    }

    suspend fun setHapticsEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = value }
    }

    suspend fun setKeepScreenOn(value: KeepScreenOn) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = value.name }
    }

    suspend fun setThemeMode(value: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = value.name }
    }

    suspend fun setMouseSpeed(value: Float) {
        context.dataStore.edit { it[Keys.MOUSE_SPEED] = value }
    }

    suspend fun setScrollSpeed(value: Float) {
        context.dataStore.edit { it[Keys.SCROLL_SPEED] = value }
    }

    suspend fun setRemoteEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.REMOTE_ENABLED] = value }
    }

    suspend fun setNavigationStyle(value: NavigationStyle) {
        context.dataStore.edit { it[Keys.NAVIGATION_STYLE] = value.name }
    }

    suspend fun setAutoClearAfterSend(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLEAR_AFTER_SEND] = value }
    }

    suspend fun setAutoClearSendInterval(value: Int) {
        context.dataStore.edit { it[Keys.AUTO_CLEAR_SEND_INTERVAL] = value.coerceAtLeast(1) }
    }

    suspend fun setJigglerIntervalSeconds(value: Int) {
        context.dataStore.edit { it[Keys.JIGGLER_INTERVAL_SECONDS] = value.coerceAtLeast(1) }
    }

    suspend fun setEraseMode(value: EraseMode) {
        context.dataStore.edit { it[Keys.ERASE_MODE] = value.name }
    }

    suspend fun setPauseOnSpaceEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.PAUSE_ON_SPACE_ENABLED] = value }
    }

    suspend fun setPauseOnSpaceSeconds(value: Int) {
        context.dataStore.edit { it[Keys.PAUSE_ON_SPACE_SECONDS] = value.coerceAtLeast(1) }
    }

    suspend fun setAutoScrollWhileSendingEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL_WHILE_SENDING_ENABLED] = value }
    }

    suspend fun setAutoScrollFrequency(value: Int) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL_FREQUENCY] = value.coerceAtLeast(1) }
    }

    suspend fun setCodeEditorMode(value: Boolean) {
        context.dataStore.edit { it[Keys.CODE_EDITOR_MODE] = value }
    }

    suspend fun setNewlineAsShiftEnter(value: Boolean) {
        context.dataStore.edit { it[Keys.NEWLINE_AS_SHIFT_ENTER] = value }
    }

    suspend fun setSendCountdown(value: Boolean) {
        context.dataStore.edit { it[Keys.SEND_COUNTDOWN] = value }
    }

    suspend fun setPhoneVolumeKeysOnMedia(value: Boolean) {
        context.dataStore.edit { it[Keys.PHONE_VOLUME_KEYS_ON_MEDIA] = value }
    }

    suspend fun setPhoneVolumeKeysOnPresent(value: Boolean) {
        context.dataStore.edit { it[Keys.PHONE_VOLUME_KEYS_ON_PRESENT] = value }
    }

    suspend fun setReverseScroll(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REVERSE_SCROLL] = enabled }
    }

    suspend fun setPointerButtons(enabled: Boolean) {
        context.dataStore.edit { it[Keys.POINTER_BUTTONS] = enabled }
    }

    suspend fun setKeyboardLayout(id: String) {
        context.dataStore.edit { it[Keys.KEYBOARD_LAYOUT] = id }
    }

    suspend fun setOnboardingDone() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun setNotificationHintDismissed() {
        context.dataStore.edit { it[Keys.NOTIFICATION_HINT_DISMISSED] = true }
    }

    suspend fun setBatteryHintDismissed() {
        context.dataStore.edit { it[Keys.BATTERY_HINT_DISMISSED] = true }
    }

    suspend fun setAutoScrollAmount(value: Int) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL_AMOUNT] = value.coerceAtLeast(1) }
    }

    /**
     * Installs [DefaultShortcuts.list] as the starting shortcut set, but only
     * the first time this ever runs (guarded by [Keys.SHORTCUTS_SEEDED]) -
     * after that, a user who deletes every shortcut in Edit mode won't find
     * them all silently reappear on the next app launch. [Keys.SHORTCUTS_SEEDED]
     * is new in the same update that introduced this method, so it's unset
     * for every pre-existing install too, not just fresh ones - the extra
     * emptiness check keeps that from clobbering shortcuts a user already
     * saved under the old (built-ins-hardcoded, customs-only) scheme, while a
     * genuinely fresh install (nothing stored yet) still gets seeded. Both the
     * write and the flag are set in one atomic `edit {}` so a process death
     * between them can't cause a re-seed on next launch.
     */
    suspend fun seedDefaultShortcutsIfNeeded() {
        context.dataStore.edit { prefs ->
            // First run of a version with onboarding: pin the flag. Fresh
            // install (never seeded) -> show onboarding; an install that ran
            // before -> skip it. Done in this same atomic edit, before
            // SHORTCUTS_SEEDED flips, so the decision can't change under the UI.
            if (prefs[Keys.ONBOARDING_DONE] == null) {
                prefs[Keys.ONBOARDING_DONE] = prefs[Keys.SHORTCUTS_SEEDED] == true
            }
            if (prefs[Keys.SHORTCUTS_SEEDED] != true) {
                if (decodeShortcuts(prefs[Keys.CUSTOM_SHORTCUTS] ?: "").isEmpty()) {
                    prefs[Keys.CUSTOM_SHORTCUTS] = encodeShortcuts(DefaultShortcuts.list)
                }
                prefs[Keys.SHORTCUTS_SEEDED] = true
            } else {
                // Round 6: an install still on the untouched old starter
                // list gets the new one; any edited list is left alone.
                val stored = decodeShortcuts(prefs[Keys.CUSTOM_SHORTCUTS] ?: "")
                DefaultShortcuts.upgradeIfUntouched(stored)?.let {
                    prefs[Keys.CUSTOM_SHORTCUTS] = encodeShortcuts(it)
                }
            }
        }
    }

    /**
     * Replaces the whole shortcut list. Used for every mutation (add/rename/
     * restyle/reorder/remove) - the caller (see
     * [com.btpcremote.ui.screens.ShortcutsScreen]) always already
     * has the current list on hand to build the new one from, so there's no
     * need for narrower add/remove-by-shortcut methods that would each have to
     * re-decode-then-re-encode the same string anyway.
     */
    suspend fun setCustomShortcuts(shortcuts: List<CustomShortcut>) {
        context.dataStore.edit { it[Keys.CUSTOM_SHORTCUTS] = encodeShortcuts(shortcuts) }
    }

    suspend fun setLastConnectedDevice(address: String, name: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_DEVICE_ADDRESS] = address
            prefs[Keys.LAST_DEVICE_NAME] = name
        }
    }

    /**
     * Clears the remembered device, but only if [address] is the one currently
     * remembered. Called when [BluetoothHidManager][com.btpcremote.hid.BluetoothHidManager]
     * reports that device got unbonded, so Settings stops offering to reconnect
     * to a pairing that no longer exists.
     */
    suspend fun clearLastConnectedDeviceIfMatches(address: String) {
        context.dataStore.edit { prefs ->
            if (prefs[Keys.LAST_DEVICE_ADDRESS] == address) {
                prefs.remove(Keys.LAST_DEVICE_ADDRESS)
                prefs.remove(Keys.LAST_DEVICE_NAME)
            }
        }
    }

    companion object {
        // Preferences DataStore has no native "list of objects" type, so custom
        // shortcuts are packed into one string: fields within a shortcut are
        // joined with FIELD_SEP, shortcuts with RECORD_SEP. Both are control
        // characters that can never appear in a shortcut's own label/modifiers/
        // key text, so no escaping of the encoded fields is needed.
        private const val FIELD_SEP = '\u001F' // ASCII Unit Separator
        private const val RECORD_SEP = '\u001E' // ASCII Record Separator

        private fun encodeShortcuts(shortcuts: List<CustomShortcut>): String =
            shortcuts.joinToString(RECORD_SEP.toString()) { s ->
                listOf(s.id, s.label, s.modifiers.toString(), s.key.toString(), s.icon.name, s.color.name)
                    .joinToString(FIELD_SEP.toString())
            }

        private fun decodeShortcuts(raw: String): List<CustomShortcut> {
            if (raw.isEmpty()) return emptyList()
            return raw.split(RECORD_SEP).mapNotNull { record ->
                val parts = record.split(FIELD_SEP)
                when (parts.size) {
                    // Pre-customization format (label, modifiers, key only) - keep
                    // reading it so an upgrade doesn't wipe out a user's existing
                    // custom shortcuts; backfill the fields it never had.
                    3 -> {
                        val modifiers = parts[1].toByteOrNull() ?: return@mapNotNull null
                        val key = parts[2].toByteOrNull() ?: return@mapNotNull null
                        CustomShortcut(UUID.randomUUID().toString(), parts[0], modifiers, key)
                    }
                    6 -> {
                        val modifiers = parts[2].toByteOrNull() ?: return@mapNotNull null
                        val key = parts[3].toByteOrNull() ?: return@mapNotNull null
                        val icon = runCatching { ShortcutIcon.valueOf(parts[4]) }.getOrDefault(ShortcutIcon.KEYBOARD)
                        val color = runCatching { ShortcutColor.valueOf(parts[5]) }.getOrDefault(ShortcutColor.DEFAULT)
                        CustomShortcut(parts[0], parts[1], modifiers, key, icon, color)
                    }
                    else -> null
                }
            }
        }
    }
}
