package com.btpcremote.service

import android.app.Notification
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.annotation.SuppressLint
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.btpcremote.BtPermissions
import com.btpcremote.BtRemoteApp
import com.btpcremote.MainActivity
import com.btpcremote.R
import com.btpcremote.data.AppSettings
import com.btpcremote.data.SettingsRepository
import com.btpcremote.hid.BluetoothHidManager
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.HidBridge
import com.btpcremote.hid.PcKeyboard
import com.btpcremote.session.RemoteSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the [BluetoothHidManager] for as long as the
 * user wants the phone to act as a Bluetooth keyboard/mouse. Runs in the
 * foreground (with a persistent status notification) specifically so the HID
 * link survives the user switching to other apps, per the project spec.
 */
class BtRemoteHidService : LifecycleService() {

    private lateinit var hidManager: BluetoothHidManager
    private lateinit var settingsRepository: SettingsRepository
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        // Permission can be missing here if it was revoked while the service
        // ran: Android kills the process, then restarts this START_STICKY
        // service on its own. On Android 14+ startForeground() with the
        // connectedDevice type would then throw SecurityException and crash.
        // Callers in the app never start the service without the permission
        // (see BtPermissions), so this only covers that system-restart path.
        if (!BtPermissions.hasBluetooth(this)) {
            Log.w(TAG, "onCreate: Bluetooth permission missing - stopping instead of crashing")
            stopSelf()
            return
        }
        try {
            startForegroundWithNotification(NotificationModel(ConnectionState.Unregistered, false, null, false))
        } catch (e: SecurityException) {
            Log.e(TAG, "onCreate: startForeground rejected", e)
            stopSelf()
            return
        }

        settingsRepository = SettingsRepository(applicationContext)
        hidManager = BluetoothHidManager(applicationContext)
        HidBridge.attach(hidManager, lifecycleScope)

        // Jiggler and Send Text run here, on the service's scope, so they
        // keep going when the UI is swiped away (see RemoteSession's kdoc).
        val settingsState = settingsRepository.settings
            .stateIn(lifecycleScope, SharingStarted.Eagerly, AppSettings())
        RemoteSession.attach(lifecycleScope) { settingsState.value }
        // Keep the PC's keyboard layout in step with Settings for everything that sends keys.
        lifecycleScope.launch {
            settingsState.collect { PcKeyboard.setLayout(it.keyboardLayoutId) }
        }

        lifecycleScope.launch {
            hidManager.connectionState.collect { state ->
                Log.d(TAG, "connectionState -> $state")
            }
        }

        // One notification for link state + any running work. conflate() +
        // a short delay caps updates at a few per second - a send changes
        // progress every character, which would otherwise spam notify().
        lifecycleScope.launch {
            combine(
                hidManager.connectionState,
                RemoteSession.jigglerEnabled,
                RemoteSession.progress,
                RemoteSession.isPaused
            ) { state, jiggler, progress, paused -> NotificationModel(state, jiggler, progress, paused) }
                .conflate()
                .collect { model ->
                    updateNotification(model)
                    delay(NOTIFICATION_MIN_INTERVAL_MS)
                }
        }

        // Partial wakelock only while work is running, so a locked, unplugged
        // phone can't suspend the CPU mid-send or between Jiggler nudges.
        // Re-acquired with a timeout on a loop (never held open-ended), and
        // released the moment the work stops.
        lifecycleScope.launch {
            combine(RemoteSession.isSending, RemoteSession.jigglerEnabled) { sending, jiggler -> sending || jiggler }
                .distinctUntilChanged()
                .collectLatest { busy ->
                    if (!busy) {
                        releaseWakeLock()
                        return@collectLatest
                    }
                    while (true) {
                        acquireWakeLock(WAKE_LOCK_TIMEOUT_MS)
                        delay(WAKE_LOCK_RENEW_MS)
                    }
                }
        }

        lifecycleScope.launch {
            hidManager.deviceUnbonded.collect { device ->
                Log.i(TAG, "deviceUnbonded: clearing ${device.address} from remembered device if it matches")
                settingsRepository.clearLastConnectedDeviceIfMatches(device.address)
            }
        }

        lifecycleScope.launch {
            hidManager.readyForAutoConnect.collect {
                Log.i(TAG, "readyForAutoConnect received - starting attemptAutoConnect()")
                attemptAutoConnect()
            }
        }

        hidManager.start()
    }

    /**
     * Reconnects to the PC automatically instead of leaving the app sitting
     * on "Waiting for PC" until the user opens Settings and taps Connect -
     * which used to be required after every app restart/reinstall, even
     * though the OS-level bond (and often Windows' own "Connected" Bluetooth
     * Settings label) survived just fine.
     *
     * Deliberately narrow: only ever targets [SettingsRepository]'s
     * `lastConnectedDeviceAddress`, i.e. whichever bonded device we last
     * actually reached a *live HID connection* with - never any other bonded
     * device. An earlier version fell back to requesting a connection to
     * *every* bonded device when there was no last-connected match, which
     * broke real setups: this app's `connectionState` is a single shared
     * StateFlow, so firing simultaneous connect() attempts at, say, a
     * Bluetooth mouse ("Arcticfox-BTM") alongside the actual PC raced against
     * each other for that state - the mouse's own doomed reconnect attempts
     * (it will never accept an HID *Device* connection; it's a peripheral,
     * not a host) surfaced as spurious "Lost connection to Arcticfox-BTM"
     * errors, and juggling multiple simultaneous outbound HID connections
     * from the phone left Windows' own scan showing a garbled "Unknown
     * device". If there's no remembered device yet (a genuinely fresh
     * install, or the remembered one is no longer bonded), this now does
     * nothing and stays Idle - exactly like a fresh install, where pairing/
     * connecting once by hand is expected and remembered from then on.
     */
    @SuppressLint("MissingPermission")
    private fun attemptAutoConnect() {
        val adapter = ContextCompat.getSystemService(this, BluetoothManager::class.java)?.adapter
        val bonded = try {
            adapter?.bondedDevices
        } catch (e: SecurityException) {
            Log.w(TAG, "attemptAutoConnect: BLUETOOTH_CONNECT not granted, cannot read bonded devices", e)
            null
        }
        // null = couldn't read the list at all. Don't treat that as "nothing
        // paired", or the cleanup below would wipe a perfectly good saved PC.
        if (bonded == null) return
        Log.i(TAG, "attemptAutoConnect: bonded devices = ${bonded.map { "${it.name}(${it.address})" }}")
        lifecycleScope.launch {
            val lastAddress = settingsRepository.settings.first().lastConnectedDeviceAddress
            if (lastAddress != null && bonded.none { it.address == lastAddress }) {
                // The saved PC isn't paired with this phone: it was unpaired
                // while the app wasn't running, or Android's backup restored
                // the app's settings onto a new phone. Forget it, so the app
                // doesn't keep pointing at a PC it can never reach.
                Log.i(TAG, "attemptAutoConnect: saved device $lastAddress is not bonded - clearing it")
                settingsRepository.clearLastConnectedDeviceIfMatches(lastAddress)
                return@launch
            }
            if (bonded.isEmpty()) {
                Log.d(TAG, "attemptAutoConnect: no bonded devices, nothing to reconnect to")
                return@launch
            }
            if (hidManager.connectionState.value != ConnectionState.Idle) {
                // Something else (a fast host-initiated reconnect, another
                // trigger) already moved us on since readyForAutoConnect fired -
                // don't step on an in-progress or already-live connection.
                Log.d(TAG, "attemptAutoConnect: no longer idle (${hidManager.connectionState.value}), skipping")
                return@launch
            }
            Log.i(TAG, "attemptAutoConnect: lastConnectedDeviceAddress = $lastAddress")
            val lastMatch = bonded.firstOrNull { it.address == lastAddress }
            if (lastMatch != null) {
                Log.i(TAG, "attemptAutoConnect: reconnecting to last-connected device ${lastMatch.address}")
                hidManager.connect(lastMatch)
            } else {
                Log.i(TAG, "attemptAutoConnect: no last-connected device bonded (lastAddress=$lastAddress) - staying idle for manual connect")
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (!::hidManager.isInitialized) {
            // onCreate bailed out (no permission) - don't ask to be restarted.
            return START_NOT_STICKY
        }
        // Notification action buttons.
        when (intent?.action) {
            ACTION_PAUSE_SEND -> RemoteSession.pauseSend()
            ACTION_RESUME_SEND -> RemoteSession.resumeSend()
            ACTION_STOP_SEND -> RemoteSession.cancelSend()
            ACTION_STOP_JIGGLER -> RemoteSession.setJigglerEnabled(false)
        }
        // The app may call startForegroundService() again while this service
        // is already running (e.g. after a permission grant). Each such call
        // requires startForeground() again, or Android crashes the app.
        startForegroundWithNotification(currentNotificationModel())
        return START_STICKY
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        if (::hidManager.isInitialized) {
            RemoteSession.detach()
            releaseWakeLock()
            hidManager.releaseAllKeys()
            hidManager.stop()
            HidBridge.detach()
        }
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun deviceName(device: BluetoothDevice?): String =
        try {
            device?.name ?: device?.address ?: "device"
        } catch (e: SecurityException) {
            "device"
        }

    private data class NotificationModel(
        val state: ConnectionState,
        val jiggler: Boolean,
        val progress: RemoteSession.SendProgress?,
        val paused: Boolean
    )

    private fun currentNotificationModel() = NotificationModel(
        hidManager.connectionState.value,
        RemoteSession.jigglerEnabled.value,
        RemoteSession.progress.value,
        RemoteSession.isPaused.value
    )

    private fun startForegroundWithNotification(model: NotificationModel) {
        val notification = buildNotification(model)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        )
    }

    private fun updateNotification(model: NotificationModel) {
        val notification = buildNotification(model)
        val manager = ContextCompat.getSystemService(this, android.app.NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, BtRemoteHidService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun buildNotification(model: NotificationModel): Notification {
        val state = model.state
        val title = when (state) {
            is ConnectionState.Connected -> getString(R.string.notif_title_connected, deviceName(state.device))
            is ConnectionState.Connecting -> getString(R.string.notif_title_connecting)
            is ConnectionState.Reconnecting -> getString(R.string.notif_title_connecting)
            else -> getString(R.string.notif_title_disconnected)
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, BtRemoteApp.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            // The launcher icon's foreground layer is a white glyph on a
            // transparent background - the shape a status-bar icon needs.
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        val progress = model.progress
        val lines = mutableListOf<String>()
        if (progress != null) {
            lines += when {
                model.paused -> getString(R.string.notif_send_paused, progress.typed, progress.total)
                progress.startsIn != null -> getString(R.string.notif_send_starts_in, progress.startsIn)
                else -> getString(R.string.notif_send_progress, progress.typed, progress.total)
            }
            builder.setProgress(progress.total.coerceAtLeast(1), progress.typed, false)
            if (model.paused) {
                builder.addAction(0, getString(R.string.notif_action_resume), serviceAction(ACTION_RESUME_SEND, 2))
            } else {
                builder.addAction(0, getString(R.string.notif_action_pause), serviceAction(ACTION_PAUSE_SEND, 1))
            }
            builder.addAction(0, getString(R.string.notif_action_stop_send), serviceAction(ACTION_STOP_SEND, 3))
        }
        if (model.jiggler) {
            lines += getString(R.string.notif_jiggler_on)
            builder.addAction(0, getString(R.string.notif_action_stop_jiggler), serviceAction(ACTION_STOP_JIGGLER, 4))
        }
        if (lines.isNotEmpty()) builder.setContentText(lines.joinToString(" · "))

        return builder.build()
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock(timeoutMs: Long) {
        val lock = wakeLock ?: ContextCompat.getSystemService(this, PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            ?.also { it.setReferenceCounted(false); wakeLock = it }
        lock?.acquire(timeoutMs)
        Log.d(TAG, "wakelock acquired for ${timeoutMs}ms")
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Log.d(TAG, "wakelock released")
            }
        }
    }

    companion object {
        private const val TAG = "BtRemoteHidService"
        private const val NOTIFICATION_ID = 1001
        private const val NOTIFICATION_MIN_INTERVAL_MS = 400L

        private const val WAKE_LOCK_TAG = "BtPcRemote:work"
        // Held in 10-minute slices renewed every 9 minutes while work runs, so
        // a bug can never leave the CPU pinned awake for more than 10 minutes.
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L
        private const val WAKE_LOCK_RENEW_MS = 9 * 60 * 1000L

        private const val ACTION_PAUSE_SEND = "com.btpcremote.action.PAUSE_SEND"
        private const val ACTION_RESUME_SEND = "com.btpcremote.action.RESUME_SEND"
        private const val ACTION_STOP_SEND = "com.btpcremote.action.STOP_SEND"
        private const val ACTION_STOP_JIGGLER = "com.btpcremote.action.STOP_JIGGLER"

        fun start(context: Context) {
            Log.d(TAG, "start() requested")
            val intent = Intent(context, BtRemoteHidService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException (API 31+) when the
                // app is no longer in the foreground, e.g. the user left right
                // after toggling the remote on. The next app resume retries.
                Log.w(TAG, "start(): not allowed to start foreground service now", e)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BtRemoteHidService::class.java))
        }
    }
}
