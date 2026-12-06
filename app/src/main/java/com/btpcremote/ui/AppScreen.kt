package com.btpcremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import com.btpcremote.ui.screens.COMPACT_HEIGHT_DP
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.btpcremote.R
import com.btpcremote.data.NavigationStyle
import com.btpcremote.hid.isUsable
import com.btpcremote.ui.navigation.AppDestination
import com.btpcremote.ui.screens.KeyboardScreen
import com.btpcremote.ui.screens.MediaScreen
import com.btpcremote.ui.screens.PresentationScreen
import com.btpcremote.ui.screens.SendTextScreen
import com.btpcremote.ui.screens.SettingsScreen
import com.btpcremote.ui.screens.ShortcutsScreen
import com.btpcremote.ui.screens.SystemControlScreen
import com.btpcremote.ui.screens.TouchpadScreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppScreen(viewModel: AppViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val lastSendResult by viewModel.lastSendResult.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val lastSentCharCount by viewModel.lastSentCharCount.collectAsStateWithLifecycle()
    val sendsSinceClear by viewModel.sendsSinceClear.collectAsStateWithLifecycle()
    val bondedDevices by viewModel.bondedDevices.collectAsStateWithLifecycle()
    val jigglerEnabled by viewModel.jigglerEnabled.collectAsStateWithLifecycle()
    val sendFailure by viewModel.sendFailure.collectAsStateWithLifecycle()
    val bluetoothPermissionGranted by viewModel.bluetoothPermissionGranted.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val tabs = AppDestination.entries
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.Touchpad.route
    val selectedTabIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val useHamburgerNav = settings.navigationStyle == NavigationStyle.HAMBURGER
    val imeVisible = WindowInsets.isImeVisible
    var menuExpanded by remember { mutableStateOf(false) }

    // The mini touchpad only makes sense where you'd otherwise have to leave
    // the tab to move the cursor - not on Touchpad itself (already is one),
    // not on Settings (nothing there to reach for while typing/clicking), and
    // not on Send Text, which now renders its own copy of this toggle inline
    // (see SendTextScreen) so it can order it beside the speed toggle.
    val mouseToggleRelevant = currentRoute != AppDestination.Touchpad.route &&
        currentRoute != AppDestination.Settings.route &&
        currentRoute != AppDestination.SendText.route
    // The shared quick-key row (Esc/Tab/Enter/arrows/Ctrl combos) only earns
    // its place on tabs where you're actively typing/dragging and would
    // otherwise have to switch to the Keyboard tab for it - which now means
    // just Touchpad. Keyboard renders its own copy of this bar inline, right
    // below its Clear/Undo/Redo row, instead of pinned to the very bottom -
    // there was a lot of dead space between them (see KeyboardScreen's kdoc).
    val quickKeysBarRelevant = currentRoute == AppDestination.Touchpad.route
    var mouseOverlayEnabled by remember { mutableStateOf(false) }

    run {
        Scaffold(
            topBar = {
                // Landscape + keyboard on Send Text: the ~64dp title bar would
                // leave the text box almost nothing (see SendTextScreen's
                // sideActions). Send's own "Not connected" label still shows
                // the link state while it's hidden.
                val hideTopBarForIme = imeVisible &&
                    currentRoute == AppDestination.SendText.route &&
                    LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
                Column(if (hideTopBarForIme) Modifier.statusBarsPadding() else Modifier) {
                    if (!hideTopBarForIme) TopAppBar(
                        navigationIcon = {
                            if (useHamburgerNav) {
                                // Compact dropdown anchored to the menu icon -
                                // only as wide as its labels and as tall as its
                                // 8 items. Replaces a ModalNavigationDrawer
                                // whose default 360dp sheet covered ~94% of a
                                // phone screen to show 8 short labels.
                                Box {
                                    IconButton(onClick = { menuExpanded = true }) {
                                        Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        tabs.forEach { destination ->
                                            val isCurrent = destination.route == currentRoute
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        stringResource(destination.labelRes),
                                                        color = if (isCurrent) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        destination.icon,
                                                        contentDescription = null,
                                                        tint = if (isCurrent) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                },
                                                trailingIcon = if (isCurrent) {
                                                    { Icon(Icons.Filled.Check, contentDescription = "Current") }
                                                } else null,
                                                onClick = {
                                                    menuExpanded = false
                                                    navController.navigate(destination.route) { launchSingleTop = true }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        // With no tab row to show where you are, Menu mode
                        // titles the bar with the current screen instead.
                        title = {
                            Text(
                                if (useHamburgerNav) stringResource(tabs[selectedTabIndex].labelRes)
                                else stringResource(R.string.app_name),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            ConnectionStatusChip(connectionState)
                        }
                    )
                    if (!bluetoothPermissionGranted) {
                        PermissionBanner(onPermissionsMaybeChanged = viewModel::onPermissionsMaybeChanged)
                    }
                    // On Send Text the tab row hides while the keyboard is up -
                    // its ~72dp is worth more to the text box than to tabs
                    // you can't reach mid-typing anyway.
                    val hideTabsForIme = imeVisible && currentRoute == AppDestination.SendText.route
                    if (!useHamburgerNav && !hideTabsForIme) {
                        ScrollableTabRow(selectedTabIndex = selectedTabIndex) {
                            tabs.forEachIndexed { index, destination ->
                                Tab(
                                    selected = index == selectedTabIndex,
                                    onClick = {
                                        navController.navigate(destination.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    text = {
                                        // maxLines/ellipsis so a longer label
                                        // (e.g. "Send Text") can never wrap to
                                        // a second line and collide with the
                                        // tab next to it.
                                        Text(
                                            stringResource(destination.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    icon = { Icon(destination.icon, contentDescription = null) }
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                // Scaffold reserves space for this bar's measured height when
                // padding the main content, but doesn't itself keep the bar's
                // own content clear of the gesture-navigation inset - on a
                // gesture-nav phone that left whatever sits at the very
                // bottom (the mouse-toggle row, Touchpad's Quick keys row)
                // sitting right in the swipe-up-for-home strip. This pads the
                // bar's actual content up above that inset instead.
                Column(modifier = Modifier.navigationBarsPadding()) {
                    if (mouseToggleRelevant) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Switch(checked = mouseOverlayEnabled, onCheckedChange = { mouseOverlayEnabled = it })
                            Text("Keep mouse active", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (mouseOverlayEnabled) {
                            MiniTouchpadStrip(mouseSpeed = settings.mouseSpeed)
                        }
                    }
                    if (quickKeysBarRelevant) {
                        // Touchpad already has its own drag-based scroll
                        // strip for navigating around a screen - a second,
                        // redundant D-pad here was just clutter.
                        QuickKeysBar(showDpad = false)
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = AppDestination.Touchpad.route,
                // consumeWindowInsets: tells inset-aware children (Send Text's
                // imePadding) that the Scaffold already padded for the nav
                // bar/bottom bar, so it isn't counted a second time.
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                composable(AppDestination.Touchpad.route) {
                    TouchpadScreen(
                        mouseSpeed = settings.mouseSpeed,
                        scrollSpeed = settings.scrollSpeed,
                        jigglerEnabled = jigglerEnabled,
                        onJigglerEnabledChange = viewModel::setJigglerEnabled
                    )
                }
                composable(AppDestination.Keyboard.route) { KeyboardScreen() }
                composable(AppDestination.SendText.route) {
                    SendTextScreen(
                        text = viewModel.sendTextDraft,
                        onTextChange = { viewModel.sendTextDraft = it },
                        customSpeedEnabled = viewModel.sendTextCustomSpeedEnabled,
                        onCustomSpeedEnabledChange = { viewModel.sendTextCustomSpeedEnabled = it },
                        charsPerSecond = viewModel.sendTextCharsPerSecond,
                        onCharsPerSecondChange = { viewModel.sendTextCharsPerSecond = it },
                        isSending = isSending,
                        isPaused = isPaused,
                        lastResult = lastSendResult,
                        lastSentCharCount = lastSentCharCount,
                        isConnected = connectionState.isUsable(),
                        sendFailure = sendFailure,
                        mouseSpeed = settings.mouseSpeed,
                        mouseOverlayEnabled = mouseOverlayEnabled,
                        onMouseOverlayEnabledChange = { mouseOverlayEnabled = it },
                        autoClearAfterSend = settings.autoClearAfterSend,
                        autoClearSendInterval = settings.autoClearSendInterval,
                        sendsSinceClear = sendsSinceClear,
                        onSend = viewModel::sendTextToLaptop,
                        onPause = viewModel::pauseSendText,
                        onResume = viewModel::resumeSendText,
                        onCancel = viewModel::cancelSendText
                    )
                }
                composable(AppDestination.Shortcuts.route) {
                    ShortcutsScreen(
                        shortcuts = settings.customShortcuts,
                        onShortcutsChanged = viewModel::setCustomShortcuts
                    )
                }
                composable(AppDestination.Media.route) { MediaScreen() }
                composable(AppDestination.System.route) {
                    SystemControlScreen(
                        onShutdown = viewModel::sendShutdown,
                        onRestart = viewModel::sendRestart,
                        onSignOut = viewModel::sendSignOut
                    )
                }
                composable(AppDestination.Presentation.route) { PresentationScreen() }
                composable(AppDestination.Settings.route) {
                    SettingsScreen(
                        settings = settings,
                        bondedDevices = bondedDevices,
                        onMouseSpeedChange = viewModel::setMouseSpeed,
                        onScrollSpeedChange = viewModel::setScrollSpeed,
                        onConnectToDevice = viewModel::connectToDevice,
                        onRefreshDevices = viewModel::refreshBondedDevices,
                        onRemoteEnabledChange = viewModel::setRemoteEnabled,
                        onNavigationStyleChange = viewModel::setNavigationStyle,
                        onAutoClearAfterSendChange = viewModel::setAutoClearAfterSend,
                        onAutoClearSendIntervalChange = viewModel::setAutoClearSendInterval,
                        onJigglerIntervalSecondsChange = viewModel::setJigglerIntervalSeconds,
                        onEraseModeChange = viewModel::setEraseMode,
                        onPauseOnSpaceEnabledChange = viewModel::setPauseOnSpaceEnabled,
                        onPauseOnSpaceSecondsChange = viewModel::setPauseOnSpaceSeconds,
                        onAutoScrollWhileSendingEnabledChange = viewModel::setAutoScrollWhileSendingEnabled,
                        onAutoScrollFrequencyChange = viewModel::setAutoScrollFrequency,
                        onAutoScrollAmountChange = viewModel::setAutoScrollAmount,
                        onCodeEditorModeChange = viewModel::setCodeEditorMode,
                        onNewlineAsShiftEnterChange = viewModel::setNewlineAsShiftEnter
                    )
                }
            }
        }
    }
}
