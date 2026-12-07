package com.btpcremote.hid

/**
 * The Keyboard tab's Ctrl / Alt / Shift / Win row, as a plain value so it
 * can be unit-tested. Each modifier is OFF, ONCE or LOCKED:
 *
 * - tap once: ONCE - applies to the next key only, then turns off;
 * - tap again: LOCKED - applies to every key until tapped a third time;
 * - tap a third time: OFF.
 *
 * Locked modifiers are also held down on the PC between keys ([lockedMask]),
 * which is what makes Alt+Tab work like on a real keyboard: lock Alt, tap
 * Tab a few times to walk the window switcher, unlock Alt to pick.
 */
data class StickyModifiers(
    private val states: Map<Modifier, State> = emptyMap()
) {
    enum class Modifier(val bit: Byte, val label: String) {
        CTRL(HidKeyCodes.MOD_LEFT_CTRL, "Ctrl"),
        ALT(HidKeyCodes.MOD_LEFT_ALT, "Alt"),
        SHIFT(HidKeyCodes.MOD_LEFT_SHIFT, "Shift"),
        WIN(HidKeyCodes.MOD_LEFT_GUI, "Win")
    }

    enum class State { OFF, ONCE, LOCKED }

    fun stateOf(m: Modifier): State = states[m] ?: State.OFF

    /** OFF → ONCE → LOCKED → OFF. */
    fun tap(m: Modifier): StickyModifiers {
        val next = when (stateOf(m)) {
            State.OFF -> State.ONCE
            State.ONCE -> State.LOCKED
            State.LOCKED -> State.OFF
        }
        return copy(states = states + (m to next))
    }

    /** After a key was sent with these modifiers: one-shot ones turn off, locked ones stay. */
    fun afterKey(): StickyModifiers =
        copy(states = states.mapValues { (_, s) -> if (s == State.ONCE) State.OFF else s })

    /** All modifiers off (leaving the tab, app in the background, Undo/Redo typing). */
    fun cleared(): StickyModifiers = StickyModifiers()

    /** Modifier bits to send with the next key. */
    val activeMask: Byte get() = mask { it != State.OFF }

    /** Modifier bits to keep held on the PC between keys. */
    val lockedMask: Byte get() = mask { it == State.LOCKED }

    val anyActive: Boolean get() = states.values.any { it != State.OFF }

    private fun mask(include: (State) -> Boolean): Byte =
        Modifier.entries.fold(0) { acc, m -> if (include(stateOf(m))) acc or m.bit.toInt() else acc }.toByte()
}
