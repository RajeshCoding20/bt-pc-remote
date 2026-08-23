package com.btpcremote.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.ui.graphics.vector.ImageVector
import com.btpcremote.R

enum class AppDestination(val route: String, val labelRes: Int, val icon: ImageVector) {
    Touchpad("touchpad", R.string.tab_touchpad, Icons.Filled.TouchApp),
    Keyboard("keyboard", R.string.tab_keyboard, Icons.Filled.Keyboard),
    SendText("send_text", R.string.tab_send_text, Icons.Filled.ContentPaste),
    Shortcuts("shortcuts", R.string.tab_shortcuts, Icons.Filled.Star),
    Media("media", R.string.tab_media, Icons.Filled.MusicNote),
    System("system", R.string.tab_system, Icons.Filled.PowerSettingsNew),
    Presentation("presentation", R.string.tab_presentation, Icons.Filled.Slideshow),
    Settings("settings", R.string.tab_settings, Icons.Filled.Settings)
}
