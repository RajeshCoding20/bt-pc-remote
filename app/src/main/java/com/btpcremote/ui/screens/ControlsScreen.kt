package com.btpcremote.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.btpcremote.R
import com.btpcremote.ui.isLargeFont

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
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ControlsScreen(
    section: ControlsSection,
    onSectionChange: (ControlsSection) -> Unit,
    media: @Composable () -> Unit,
    present: @Composable () -> Unit,
    system: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        val sections = ControlsSection.entries
        if (isLargeFont()) {
            // At large font sizes a third of the width cut the labels to
            // "Pres…" / "Syst…": chips instead, which wrap to a second line.
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sections.forEach { s ->
                    FilterChip(
                        selected = s == section,
                        onClick = { onSectionChange(s) },
                        label = { Text(stringResource(s.labelRes)) },
                        leadingIcon = if (s == section) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else null
                    )
                }
            }
        } else {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                sections.forEachIndexed { index, s ->
                    SegmentedButton(
                        selected = s == section,
                        onClick = { onSectionChange(s) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = sections.size),
                        icon = {
                            SegmentedButtonDefaults.Icon(active = s == section) { Icon(s.icon, contentDescription = null) }
                        }
                    ) {
                        Text(stringResource(s.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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
