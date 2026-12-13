package com.btpcremote.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.ErrorKind
import com.btpcremote.ui.screens.DevicesScreen
import com.btpcremote.ui.screens.HelpScreen
import com.btpcremote.ui.screens.PairingWizardScreen
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import com.btpcremote.ui.screens.AboutScreen
import com.btpcremote.ui.screens.ControlsScreen
import com.btpcremote.ui.screens.KeyboardScreen
import com.btpcremote.ui.screens.MediaScreen
import com.btpcremote.ui.screens.PresentationScreen
import com.btpcremote.ui.screens.SendTextScreen
import com.btpcremote.ui.screens.SettingsScreen
import com.btpcremote.ui.screens.ShortcutsScreen
import com.btpcremote.ui.screens.SystemControlScreen
import com.btpcremote.ui.screens.TouchpadScreen
import com.btpcremote.ui.screens.SendTextOptionActions

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppScreen(viewModel: AppViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val lastSendResult by viewModel.lastSendResult.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val sendProgress by viewModel.sendProgress.collectAsStateWithLifecycle()
    val lastSentCharCount by viewModel.lastSentCharCount.collectAsStateWithLifecycle()
    val sendsSinceClear by viewModel.sendsSinceClear.collectAsStateWithLifecycle()
    val bondedDevices by viewModel.bondedDevices.collectAsStateWithLifecycle()
    val jigglerEnabled by viewModel.jigglerEnabled.collectAsStateWithLifecycle()
    val sendFailure by viewModel.sendFailure.collectAsStateWithLifecycle()
    val bluetoothPermissionGranted by viewModel.bluetoothPermissionGranted.collectAsStateWithLifecycle()
    val loadedSettings by viewModel.loadedSettings.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val batteryUnrestricted by viewModel.batteryUnrestricted.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val tabs = AppDestination.entries
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.Touchpad.route
    val selectedTabIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val useHamburgerNav = settings.navigationStyle == NavigationStyle.HAMBURGER
    // Full screens reached from the chip / Settings rather than tabs: they
    // get a back arrow and their own title, and hide the tab row.
    val fullScreenTitle = when (currentRoute) {
        DEVICES_ROUTE -> "Devices"
        PAIR_ROUTE -> "Pair a new PC"
        SETTINGS_ROUTE -> stringResource(R.string.tab_settings)
        ABOUT_ROUTE -> "About"
        HELP_ROUTE -> "Help"
        else -> null
    }
    val onDevices = currentRoute == DEVICES_ROUTE
    val onFullScreen = fullScreenTitle != null
    // Tabs that send input to the PC - where "not connected" matters. Every
    // tab does since Settings moved behind the gear (Round 6).
    val onControlTab = !onFullScreen

    // ---- Connection: chip, "not connected" bar, empty state ----
    val context = LocalContext.current
    val bluetoothOff = isBluetoothOff(context)
    val fix = connectionFix(connectionState, settings.remoteEnabled, bluetoothOff)
    var helpKind by remember { mutableStateOf<ErrorKind?>(null) }
    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* The adapter broadcast moves the state on; nothing to do here. */ }
    fun openDevices() = navController.navigate(DEVICES_ROUTE) { launchSingleTop = true }
    fun openHelp() = navController.navigate(HELP_ROUTE) { launchSingleTop = true }
    fun runFix(f: ConnectionFix) {
        when (f) {
            ConnectionFix.TurnOnBluetooth -> try {
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (e: SecurityException) {
                openDevices()
            } catch (e: ActivityNotFoundException) {
                openDevices()
            }
            ConnectionFix.TurnOnRemote -> viewModel.setRemoteEnabled(true)
            is ConnectionFix.ShowHelp -> helpKind = f.kind
            is ConnectionFix.Connect -> viewModel.connectToDevice(f.device)
            ConnectionFix.OpenDevices -> openDevices()
        }
    }
    // ---- First run: onboarding replaces the whole UI until finished ----
    // Hidden locally right away on finish; the DataStore flag follows.
    var onboardingFinishedHere by rememberSaveable { mutableStateOf(false) }
    val showOnboarding = loadedSettings?.onboardingDone == false && !onboardingFinishedHere
    // Where onboarding asked to go next. Navigated once the NavHost exists
    // (it isn't composed while onboarding is showing).
    var pendingRoute by rememberSaveable { mutableStateOf<String?>(null) }

    // ---- Notifications hint ----
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
        // Still off: permission denied for good, or blocked in settings.
        if (!viewModel.notificationsEnabled.value) openAppNotificationSettings(context)
    }
    fun turnOnNotifications() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else openAppNotificationSettings(context)
    }
    val showNotificationsHint = bluetoothPermissionGranted && !notificationsEnabled && !onFullScreen &&
        loadedSettings?.notificationHintDismissed == false
    val showBatteryHint = onControlTab && connectionState is ConnectionState.Connected &&
        !batteryUnrestricted && loadedSettings?.batteryHintDismissed == false

    // The bar and empty state follow the state with a short delay, so the
    // brief Idle between "registered" and "auto-connecting" at every launch
    // doesn't flash "Not connected" (the chip still shows every state live).
    val settledState by produceState<ConnectionState>(connectionState, connectionState) {
        if (connectionState !is ConnectionState.Connected) delay(STATE_SETTLE_MS)
        value = connectionState
    }
    val linkActive = settledState is ConnectionState.Connected ||
        settledState is ConnectionState.Connecting ||
        settledState is ConnectionState.Reconnecting
    val savedAddress = loadedSettings?.lastConnectedDeviceAddress
    val showEmptyState = onControlTab && loadedSettings != null && savedAddress == null && !linkActive
    val settledFix = connectionFix(settledState, settings.remoteEnabled, bluetoothOff)
    // Text + action for the slim bar, when a PC is saved but not connected.
    val notConnectedBar: Pair<String, Pair<String, () -> Unit>>? =
        if (!onControlTab || savedAddress == null || linkActive) null
        else when (val st = settledState) {
            is ConnectionState.Idle -> {
                val savedName = loadedSettings?.lastConnectedDeviceName ?: "your PC"
                val saved = bondedDevices.firstOrNull { it.address == savedAddress }
                "Not connected to $savedName" to (
                    "Connect" to { if (saved != null) viewModel.connectToDevice(saved) else openDevices() }
                )
            }
            is ConnectionState.Error -> st.message to (settledFix.buttonLabel() to { runFix(settledFix) })
            is ConnectionState.Unregistered -> when (settledFix) {
                ConnectionFix.TurnOnRemote -> "The remote is turned off" to ("Turn on" to { runFix(settledFix) })
                ConnectionFix.TurnOnBluetooth ->
                    "Bluetooth is turned off" to (settledFix.buttonLabel() to { runFix(settledFix) })
                else -> null
            }
            else -> null
        }
    val imeVisible = WindowInsets.isImeVisible
    var menuExpanded by remember { mutableStateOf(false) }

    // "Show mini touchpad" only where you type and then need to move or
    // click without leaving the tab: Keyboard (here, in the bottom bar) and
    // Send Text (which renders its own copy inline, beside the speed
    // toggle). Not on Touchpad (already one), and not on Shortcuts, Controls
    // or Settings - one-tap buttons, nothing to point at.
    val mouseToggleRelevant = currentRoute == AppDestination.Keyboard.route
    // The shared quick-key row (Esc/Tab/Enter/arrows/Ctrl combos) only earns
    // its place on tabs where you're actively typing/dragging and would
    // otherwise have to switch to the Keyboard tab for it - which now means
    // just Touchpad. Keyboard renders its own copy of this bar inline, right
    // below its Clear/Undo/Redo row, instead of pinned to the very bottom -
    // there was a lot of dead space between them (see KeyboardScreen's kdoc).
    val quickKeysBarRelevant = currentRoute == AppDestination.Touchpad.route
    var mouseOverlayEnabled by remember { mutableStateOf(false) }

    if (showOnboarding) {
        OnboardingScreen(
            onPermissionsChanged = viewModel::onPermissionsMaybeChanged,
            onFinish = { exit ->
                onboardingFinishedHere = true
                viewModel.finishOnboarding()
                pendingRoute = when (exit) {
                    OnboardingExit.PAIR_NEW -> PAIR_ROUTE
                    OnboardingExit.DEVICES -> DEVICES_ROUTE
                    OnboardingExit.LATER -> null
                }
            }
        )
    } else {
        LaunchedEffect(pendingRoute) {
            pendingRoute?.let { route ->
                pendingRoute = null
                navController.navigate(route) { launchSingleTop = true }
            }
        }
        // Landscape on a phone: the tabs go down the left side instead of
        // across the top, which left the tabs' content almost no height.
        val compactHeight = LocalConfiguration.current.screenHeightDp < COMPACT_HEIGHT_DP
        val showRail = compactHeight && !useHamburgerNav && !onFullScreen &&
            !(imeVisible && currentRoute == AppDestination.SendText.route)
        // Keeps everything clear of a camera hole at the side (landscape).
        // In portrait it's at the top, where the status bar inset covers it.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        ) {
        if (showRail) {
            NavigationRail {
                tabs.forEachIndexed { index, destination ->
                    NavigationRailItem(
                        selected = index == selectedTabIndex,
                        onClick = { navController.navigate(destination.route) { launchSingleTop = true } },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = {
                            Text(
                                stringResource(destination.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
        Scaffold(
            // The rail already sits clear of a side navigation bar.
            modifier = Modifier
                .weight(1f)
                .then(
                    if (showRail) Modifier.consumeWindowInsets(WindowInsets.systemBars.only(WindowInsetsSides.Start))
                    else Modifier
                ),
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
                            if (onFullScreen) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            } else if (useHamburgerNav) {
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
                                when {
                                    fullScreenTitle != null -> fullScreenTitle
                                    useHamburgerNav -> stringResource(tabs[selectedTabIndex].labelRes)
                                    else -> stringResource(R.string.app_name)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics { heading() }
                            )
                        },
                        actions = {
                            // Settings lives behind this gear, not in the
                            // tabs (Round 6). Full screens have a back arrow
                            // instead.
                            if (!onFullScreen) {
                                IconButton(onClick = {
                                    navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                                }) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                                }
                            }
                            // On Devices itself, "open Devices" would do nothing.
                            val chipFix = if (onDevices && fix == ConnectionFix.OpenDevices) null else fix
                            ConnectionStatusChip(
                                state = connectionState,
                                label = chipLabel(connectionState, settings.remoteEnabled, bluetoothOff),
                                actionLabel = chipFix?.buttonLabel() ?: "Connection status",
                                onClick = { chipFix?.let(::runFix) }
                            )
                        }
                    )
                    if (!bluetoothPermissionGranted) {
                        PermissionBanner(onPermissionsMaybeChanged = viewModel::onPermissionsMaybeChanged)
                    }
                    // On Send Text the tab row hides while the keyboard is up -
                    // its ~72dp is worth more to the text box than to tabs
                    // you can't reach mid-typing anyway.
                    val hideTabsForIme = imeVisible && currentRoute == AppDestination.SendText.route
                    if (showNotificationsHint) {
                        NotificationsHintBar(
                            onTurnOn = ::turnOnNotifications,
                            onDismiss = viewModel::dismissNotificationHint
                        )
                    }
                    if (!showEmptyState) notConnectedBar?.let { (text, action) ->
                        NotConnectedBar(text = text, actionLabel = action.first, onAction = action.second)
                    }
                    if (showBatteryHint) {
                        BatteryHintCard(
                            onOpenSettings = { openAppDetailsSettings(context) },
                            onOpenGuide = { openBatteryGuide(context) },
                            onDismiss = viewModel::dismissBatteryHint
                        )
                    }
                    if (!useHamburgerNav && !hideTabsForIme && !onFullScreen && !compactHeight) {
                        val onTabClick = { destination: AppDestination ->
                            navController.navigate(destination.route) { launchSingleTop = true }
                        }
                        // Five tabs (Round 6) share the width in a fixed row,
                        // so all are visible with no swiping. A
                        // ScrollableTabRow can't: it gives each tab at least
                        // 90dp plus a 52dp edge gap, more than a phone's
                        // ~385dp. Compact labels (labelMedium, little
                        // padding) fit "Send Text" / "Shortcuts" in ~77dp. At
                        // large font sizes they can't fit, so it scrolls.
                        if (!isLargeFont()) {
                            TabRow(selectedTabIndex = selectedTabIndex) {
                                tabs.forEachIndexed { index, destination ->
                                    Tab(
                                        selected = index == selectedTabIndex,
                                        onClick = { onTabClick(destination) },
                                        modifier = Modifier.height(72.dp)
                                    ) {
                                        Icon(destination.icon, contentDescription = null)
                                        Text(
                                            stringResource(destination.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            ScrollableTabRow(selectedTabIndex = selectedTabIndex) {
                                tabs.forEachIndexed { index, destination ->
                                    Tab(
                                        selected = index == selectedTabIndex,
                                        onClick = { onTabClick(destination) },
                                        text = {
                                            // maxLines/ellipsis so a longer label
                                            // can never wrap to a second line and
                                            // collide with the tab next to it.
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
                    if (mouseToggleRelevant && !showEmptyState && !onFullScreen) {
                        // The whole row (switch + words) toggles, not just the switch.
                        Row(
                            modifier = Modifier
                                .toggleable(
                                    value = mouseOverlayEnabled,
                                    role = Role.Switch,
                                    onValueChange = { mouseOverlayEnabled = it }
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Switch(checked = mouseOverlayEnabled, onCheckedChange = null)
                            Text("Show mini touchpad", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (mouseOverlayEnabled) {
                            MiniTouchpadStrip(mouseSpeed = settings.mouseSpeed)
                        }
                    }
                    if (quickKeysBarRelevant && !showEmptyState) {
                        // Touchpad already has its own drag-based scroll
                        // strip for navigating around a screen - a second,
                        // redundant D-pad here was just clutter.
                        QuickKeysBar(showDpad = false)
                    }
                }
            }
        ) { innerPadding ->
          Box(
              modifier = Modifier
                  .padding(innerPadding)
                  .consumeWindowInsets(innerPadding)
          ) {
            NavHost(
                navController = navController,
                startDestination = AppDestination.Touchpad.route,
                // consumeWindowInsets: tells inset-aware children (Send Text's
                // imePadding) that the Scaffold already padded for the nav
                // bar/bottom bar, so it isn't counted a second time.
                modifier = Modifier.fillMaxSize()
            ) {
                composable(AppDestination.Touchpad.route) {
                    TouchpadScreen(
                        mouseSpeed = settings.mouseSpeed,
                        scrollSpeed = settings.scrollSpeed,
                        reverseScroll = settings.reverseScroll,
                        pointerButtons = settings.pointerButtons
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
                        startsIn = sendProgress?.startsIn,
                        lastResult = lastSendResult,
                        lastSentCharCount = lastSentCharCount,
                        isConnected = connectionState.isUsable(),
                        sendFailure = sendFailure,
                        mouseSpeed = settings.mouseSpeed,
                        mouseOverlayEnabled = mouseOverlayEnabled,
                        onMouseOverlayEnabledChange = { mouseOverlayEnabled = it },
                        settings = settings,
                        optionActions = SendTextOptionActions(
                            onSendCountdownChange = viewModel::setSendCountdown,
                            onEraseModeChange = viewModel::setEraseMode,
                            onNewlineAsShiftEnterChange = viewModel::setNewlineAsShiftEnter,
                            onCodeEditorModeChange = viewModel::setCodeEditorMode,
                            onAutoClearAfterSendChange = viewModel::setAutoClearAfterSend,
                            onAutoClearSendIntervalChange = viewModel::setAutoClearSendInterval,
                            onPauseOnSpaceEnabledChange = viewModel::setPauseOnSpaceEnabled,
                            onPauseOnSpaceSecondsChange = viewModel::setPauseOnSpaceSeconds,
                            onAutoScrollWhileSendingEnabledChange = viewModel::setAutoScrollWhileSendingEnabled,
                            onAutoScrollFrequencyChange = viewModel::setAutoScrollFrequency,
                            onAutoScrollAmountChange = viewModel::setAutoScrollAmount
                        ),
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
                composable(AppDestination.Controls.route) {
                    ControlsScreen(
                        section = viewModel.controlsSection,
                        onSectionChange = { viewModel.controlsSection = it },
                        media = {
                            MediaScreen(
                                phoneVolumeKeys = settings.phoneVolumeKeysOnMedia,
                                onPhoneVolumeKeysChange = viewModel::setPhoneVolumeKeysOnMedia
                            )
                        },
                        present = {
                            PresentationScreen(
                                mouseSpeed = settings.mouseSpeed,
                                phoneVolumeKeys = settings.phoneVolumeKeysOnPresent,
                                onPhoneVolumeKeysChange = viewModel::setPhoneVolumeKeysOnPresent
                            )
                        },
                        system = {
                            SystemControlScreen(
                                jigglerEnabled = jigglerEnabled,
                                onJigglerEnabledChange = viewModel::setJigglerEnabled,
                                onShutdown = viewModel::sendShutdown,
                                onRestart = viewModel::sendRestart,
                                onSignOut = viewModel::sendSignOut,
                                onHibernate = viewModel::sendHibernate,
                                onSwitchUser = viewModel::sendSwitchUser,
                                busy = viewModel.systemSequenceRunning
                            )
                        }
                    )
                }
                composable(DEVICES_ROUTE) {
                    DevicesScreen(
                        connectionState = connectionState,
                        bondedDevices = bondedDevices,
                        lastConnectedAddress = settings.lastConnectedDeviceAddress,
                        remoteEnabled = settings.remoteEnabled,
                        onConnect = viewModel::connectToDevice,
                        onDisconnect = viewModel::disconnectDevice,
                        onForget = viewModel::forgetDevice,
                        onRefresh = viewModel::refreshBondedDevices,
                        onPairNew = { navController.navigate(PAIR_ROUTE) { launchSingleTop = true } },
                        batteryUnrestricted = batteryUnrestricted,
                        onOpenBatterySettings = { openAppDetailsSettings(context) },
                        onOpenBatteryGuide = { openBatteryGuide(context) },
                        onRemoteEnabledChange = viewModel::setRemoteEnabled
                    )
                }
                composable(PAIR_ROUTE) {
                    PairingWizardScreen(
                        connectionState = connectionState,
                        onConnect = viewModel::connectToDevice,
                        keyboardLayoutId = settings.keyboardLayoutId,
                        onKeyboardLayoutChange = viewModel::setKeyboardLayout,
                        // Straight back to the controls, dropping Devices /
                        // the wizard from the back stack.
                        onDone = {
                            navController.navigate(AppDestination.Touchpad.route) {
                                popUpTo(AppDestination.Touchpad.route) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(SETTINGS_ROUTE) {
                    SettingsScreen(
                        settings = settings,
                        onOpenDevices = ::openDevices,
                        onKeyboardLayoutChange = viewModel::setKeyboardLayout,
                        onMouseSpeedChange = viewModel::setMouseSpeed,
                        onScrollSpeedChange = viewModel::setScrollSpeed,
                        onReverseScrollChange = viewModel::setReverseScroll,
                        onPointerButtonsChange = viewModel::setPointerButtons,
                        onNavigationStyleChange = viewModel::setNavigationStyle,
                        onJigglerIntervalSecondsChange = viewModel::setJigglerIntervalSeconds,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onKeepScreenOnChange = viewModel::setKeepScreenOn,
                        onThemeModeChange = viewModel::setThemeMode,
                        onOpenAbout = { navController.navigate(ABOUT_ROUTE) { launchSingleTop = true } },
                        onOpenHelp = ::openHelp
                    )
                }
                composable(HELP_ROUTE) {
                    HelpScreen(
                        onPairNew = { navController.navigate(PAIR_ROUTE) { launchSingleTop = true } },
                        onOpenDevices = ::openDevices,
                        // A fresh Settings, scrolled to the top where the
                        // layout row is (going back to the one Help was
                        // opened from left it scrolled to the bottom).
                        onOpenKeyboardLayout = {
                            navController.navigate(SETTINGS_ROUTE) {
                                popUpTo(SETTINGS_ROUTE) { inclusive = true }
                            }
                        }
                    )
                }
                composable(ABOUT_ROUTE) {
                    AboutScreen()
                }
            }
            if (showEmptyState) {
                ConnectToComputerEmptyState(
                    problem = (settledState as? ConnectionState.Error)?.message
                        ?: chipLabel(settledState, settings.remoteEnabled, bluetoothOff)
                            .takeIf { settledState is ConnectionState.Unregistered },
                    fix = settledFix,
                    onFix = { runFix(settledFix) },
                    onOpenDevices = ::openDevices
                )
            }
          }
        }
        }
    }

    helpKind?.let { kind ->
        ConnectionHelpDialog(
            kind = kind,
            onDismiss = { helpKind = null },
            onMoreHelp = { helpKind = null; openHelp() }
        )
    }
}

/** Devices is a full screen reached from the chip / Settings, not a tab. */
const val DEVICES_ROUTE = "devices"

/** The pairing wizard, opened from Devices. */
const val PAIR_ROUTE = "pair"

/** Settings: a full screen behind the top bar's gear since Round 6, not a tab. */
const val SETTINGS_ROUTE = "settings"

/** About: version and privacy policy, opened from Settings. */
const val ABOUT_ROUTE = "about"

/** Help: answers to common problems, opened from Settings and error dialogs. */
const val HELP_ROUTE = "help"

private const val STATE_SETTLE_MS = 800L
