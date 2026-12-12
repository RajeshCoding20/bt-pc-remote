package com.btpcremote.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.ui.graphics.vector.ImageVector
import com.btpcremote.R

enum class AppDestination(val route: String, val labelRes: Int, val icon: ImageVector) {
    Touchpad("touchpad", R.string.tab_touchpad, Icons.Filled.TouchApp),
    Keyboard("keyboard", R.string.tab_keyboard, Icons.Filled.Keyboard),
    SendText("send_text", R.string.tab_send_text, Icons.Filled.ContentPaste),
    Shortcuts("shortcuts", R.string.tab_shortcuts, Icons.Filled.Star),
    // Media, Present and System as sections of one tab (Round 6). Settings
    // is a full screen behind the top bar's gear (SETTINGS_ROUTE), not a tab.
    Controls("controls", R.string.tab_controls, Icons.Filled.SettingsRemote)
}
