package com.btpcremote.data

/**
 * How the app's tabs are presented, user-chosen in Settings (see
 * [com.btpcremote.ui.screens.SettingsScreen]). Purely a navigation
 * UI preference - every tab and everything underneath it behaves identically
 * either way.
 */
enum class NavigationStyle {
    /** Current default: a horizontally-scrollable row of tabs under the top bar. */
    TABS,

    /** A hamburger icon opens a side drawer listing the same tabs. */
    HAMBURGER
}
