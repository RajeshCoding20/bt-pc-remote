package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.R

/** The three sections of the Controls tab, in switch order. */
enum class ControlsSection(val labelRes: Int, val icon: ImageVector) {
    MEDIA(R.string.tab_media, Icons.Filled.MusicNote),
    PRESENT(R.string.tab_presentation, Icons.Filled.Slideshow),
    SYSTEM(R.string.tab_system, Icons.Filled.PowerSettingsNew)
}

/**
 * One tab for the one-tap PC controls: Media, Present and System used to be
 * three of eight tabs (Round 6). A segmented switch picks the section; only
 * the chosen one is composed, so per-section behaviour follows it the way it
 * followed the old tabs - Media's and Present's phone volume buttons, and
 * Present's keep-screen-on, apply only while that section shows. The
 * Present clock lives outside the screen and keeps counting meanwhile.
 * [section] is held by the caller (AppViewModel), so the tab reopens on the
 * last section used.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlsScreen(
    section: ControlsSection,
    onSectionChange: (ControlsSection) -> Unit,
    media: @Composable () -> Unit,
    present: @Composable () -> Unit,
    system: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val sections = ControlsSection.entries
            // At large font sizes the icons ran into the labels
            // ("Present⏻System" at 2x): labels only there; the selected
            // segment is still filled.
            val showIcons = LocalDensity.current.fontScale < 1.3f
            sections.forEachIndexed { index, s ->
                SegmentedButton(
                    selected = s == section,
                    onClick = { onSectionChange(s) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = sections.size),
                    icon = {
                        if (showIcons) {
                            SegmentedButtonDefaults.Icon(active = s == section) { Icon(s.icon, contentDescription = null) }
                        }
                    }
                ) {
                    Text(stringResource(s.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        // Each section keeps its saved state (Present's laser switch, scroll
        // positions) while another section shows, instead of starting
        // fresh on every switch.
        val stateHolder = rememberSaveableStateHolder()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            stateHolder.SaveableStateProvider(section.name) {
                when (section) {
                    ControlsSection.MEDIA -> media()
                    ControlsSection.PRESENT -> present()
                    ControlsSection.SYSTEM -> system()
                }
            }
        }
    }
}
