package com.btpcremote.service

import android.app.Notification
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.annotation.SuppressLint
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
import com.btpcremote.data.SettingsRepository
import com.btpcremote.hid.BluetoothHidManager
import com.btpcremote.hid.ConnectionState
import com.btpcremote.hid.HidBridge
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
            startForegroundWithNotification(ConnectionState.Unregistered)
        } catch (e: SecurityException) {
            Log.e(TAG, "onCreate: startForeground rejected", e)
            stopSelf()
            return
        }

        settingsRepository = SettingsRepository(applicationContext)
        hidManager = BluetoothHidManager(applicationContext)
        HidBridge.attach(hidManager, lifecycleScope)

        lifecycleScope.launch {
            hidManager.connectionState.collect { state ->
                Log.d(TAG, "connectionState -> $state")
                updateNotification(state)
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
            adapter?.bondedDevices.orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "attemptAutoConnect: BLUETOOTH_CONNECT not granted, cannot read bonded devices", e)
            emptySet<BluetoothDevice>()
        }
        Log.i(TAG, "attemptAutoConnect: bonded devices = ${bonded.map { "${it.name}(${it.address})" }}")
        if (bonded.isEmpty()) {
            Log.d(TAG, "attemptAutoConnect: no bonded devices, nothing to reconnect to")
            return
        }
        lifecycleScope.launch {
            if (hidManager.connectionState.value != ConnectionState.Idle) {
                // Something else (a fast host-initiated reconnect, another
                // trigger) already moved us on since readyForAutoConnect fired -
                // don't step on an in-progress or already-live connection.
                Log.d(TAG, "attemptAutoConnect: no longer idle (${hidManager.connectionState.value}), skipping")
                return@launch
            }
            val lastAddress = settingsRepository.settings.first().lastConnectedDeviceAddress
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
        // The app may call startForegroundService() again while this service
        // is already running (e.g. after a permission grant). Each such call
        // requires startForeground() again, or Android crashes the app.
        startForegroundWithNotification(hidManager.connectionState.value)
        return START_STICKY
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        if (::hidManager.isInitialized) {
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

    private fun startForegroundWithNotification(state: ConnectionState) {
        val notification = buildNotification(state)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        )
    }

    private fun updateNotification(state: ConnectionState) {
        val notification = buildNotification(state)
        val manager = ContextCompat.getSystemService(this, android.app.NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(state: ConnectionState): Notification {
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

        return NotificationCompat.Builder(this, BtRemoteApp.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            // The launcher icon's foreground layer (see mipmap-anydpi-v26/ic_launcher.xml)
            // is already a white glyph on a transparent background - exactly the shape
            // Android wants for a status-bar icon, which renders only its alpha channel
            // as a solid white silhouette regardless of source color.
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        private const val TAG = "BtRemoteHidService"
        private const val NOTIFICATION_ID = 1001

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
