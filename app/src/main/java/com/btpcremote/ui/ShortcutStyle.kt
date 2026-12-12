package com.btpcremote.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.btpcremote.data.ShortcutColor
import com.btpcremote.data.ShortcutIcon
import com.btpcremote.ui.theme.contrastRatio

/**
 * Maps the plain data-layer [ShortcutIcon]/[ShortcutColor] enums to actual
 * Compose types. Kept separate from [com.btpcremote.data.CustomShortcut]
 * so that file has no Compose/UI dependency, matching the rest of `data/`.
 */
fun ShortcutIcon.toImageVector(): ImageVector = when (this) {
    ShortcutIcon.STAR -> Icons.Filled.Star
    ShortcutIcon.KEYBOARD -> Icons.Filled.Keyboard
    ShortcutIcon.COPY -> Icons.Filled.ContentCopy
    ShortcutIcon.CUT -> Icons.Filled.ContentCut
    ShortcutIcon.PASTE -> Icons.Filled.ContentPaste
    ShortcutIcon.UNDO -> Icons.Filled.Undo
    ShortcutIcon.REDO -> Icons.Filled.Redo
    ShortcutIcon.SELECT_ALL -> Icons.Filled.SelectAll
    ShortcutIcon.LOCK -> Icons.Filled.Lock
    ShortcutIcon.DESKTOP -> Icons.Filled.DesktopWindows
    ShortcutIcon.APPS -> Icons.Filled.Apps
    ShortcutIcon.VOLUME -> Icons.Filled.VolumeUp
    ShortcutIcon.SEARCH -> Icons.Filled.Search
    ShortcutIcon.SAVE -> Icons.Filled.Save
    ShortcutIcon.REFRESH -> Icons.Filled.Refresh
    ShortcutIcon.BOLT -> Icons.Filled.Bolt
    ShortcutIcon.TASK_VIEW -> Icons.Filled.Dashboard
    ShortcutIcon.CLOSE -> Icons.Filled.Close
    ShortcutIcon.NEW_TAB -> Icons.Filled.Tab
    ShortcutIcon.REOPEN -> Icons.Filled.History
    ShortcutIcon.EMOJI -> Icons.Filled.EmojiEmotions
    ShortcutIcon.PREVIOUS -> Icons.Filled.ChevronLeft
    ShortcutIcon.NEXT -> Icons.Filled.ChevronRight
}

/** Fixed, legible-on-both-themes swatch per color - shown as a filled circle behind the icon. */
fun ShortcutColor.toComposeColor(): Color = when (this) {
    ShortcutColor.DEFAULT -> Color(0xFF6750A4)
    ShortcutColor.RED -> Color(0xFFE53935)
    ShortcutColor.ORANGE -> Color(0xFFFB8C00)
    ShortcutColor.YELLOW -> Color(0xFFF9A825)
    ShortcutColor.GREEN -> Color(0xFF43A047)
    ShortcutColor.TEAL -> Color(0xFF00897B)
    ShortcutColor.BLUE -> Color(0xFF1E88E5)
    ShortcutColor.PURPLE -> Color(0xFF8E24AA)
    ShortcutColor.PINK -> Color(0xFFD81B60)
}

/**
 * The icon colour on this swatch: white, or black where white would be
 * under 3:1 (orange and yellow; Round 7).
 */
fun ShortcutColor.iconTint(): Color {
    val swatch = toComposeColor()
    return if (contrastRatio(Color.White, swatch) >= 3f) Color.White else Color.Black
}

/** All icon choices offered in the shortcut edit dialog's icon picker, in a fixed, stable order. */
val allShortcutIcons: List<ShortcutIcon> = ShortcutIcon.entries

/** All color choices offered in the shortcut edit dialog's color picker, in a fixed, stable order. */
val allShortcutColors: List<ShortcutColor> = ShortcutColor.entries
