package com.btpcremote.data

/**
 * Send Text's erase-mode selector (see
 * [com.btpcremote.ui.screens.SettingsScreen]) - only one mode is
 * ever active at a time. Off by default so existing Send behavior is
 * unchanged unless the user opts in. Applied once per Send tap in
 * [com.btpcremote.ui.AppViewModel.sendTextToLaptop], never per
 * character.
 */
enum class EraseMode {
    /** Default: Send just types the text, nothing is erased first. */
    OFF,

    /**
     * "Erase to end": before typing, selects from the cursor to the end of
     * the line/document (Shift+Ctrl+End) and deletes that selection - one
     * combo + one Delete, fired once per Send tap.
     */
    ERASE_TO_END,

    /**
     * "Insert/Overwrite": before typing, sends a real Insert keystroke once
     * so the PC's own overwrite mode replaces characters natively as each
     * one types - the app never simulates the overwrite itself.
     */
    INSERT_OVERWRITE
}
