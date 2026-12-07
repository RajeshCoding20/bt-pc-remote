package com.btpcremote.hid

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The keyboard layout the PC is set to, as chosen in Settings (the PC
 * can't tell a Bluetooth keyboard its layout, so the user picks it). Kept
 * in step with the saved setting by the service and the UI; everything
 * that sends keys reads it from here.
 */
object PcKeyboard {

    private val _layout = MutableStateFlow(KeyboardLayouts.US)
    val layout: StateFlow<KeyboardLayout> = _layout.asStateFlow()

    fun setLayout(id: String?) {
        _layout.value = KeyboardLayouts.byId(id)
    }

    /**
     * Translates a shortcut key given as a US key position (how the app's
     * shortcuts are defined and saved) to the key with the same character
     * on the PC's layout. Windows, macOS and Linux bind letter shortcuts by
     * character: Ctrl+Z means the key labelled Z, which on a German
     * keyboard sits where US Y is, and "Select all" sent as the US A
     * position is Ctrl+Q on a French PC.
     *
     * Only translated when the PC's layout types that character with one
     * plain key. Otherwise (no character, like F5 or End, or the layout
     * needs Shift/AltGr for it, like digits on French) the key position
     * is kept, which is what the PC expects for those.
     */
    fun shortcutKey(usKey: Byte, layout: KeyboardLayout = _layout.value): Byte {
        val char = KeyboardLayouts.US.baseCharFor(usKey) ?: return usKey
        val stroke = layout.strokesFor(char)?.singleOrNull() ?: return usKey
        return if (stroke.shift || stroke.altGr) usKey else stroke.usageId
    }
}
