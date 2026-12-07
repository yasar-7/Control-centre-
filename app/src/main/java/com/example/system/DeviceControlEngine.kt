package com.example.system

import android.app.ActivityManager
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.audiofx.AudioEffect
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import android.view.KeyEvent
import com.example.model.ControlTileConfig
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.model.SonicConfigCodec
import com.example.model.TileActionType
import java.io.File
import kotlin.math.roundToInt

data class ActionOutcome(
    val handled: Boolean,
    val message: String
)

class DeviceControlEngine(
    private val context: Context,
    private val permissionManager: PermissionManager
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    @Volatile
    private var torchEnabled: Boolean = false
    private var torchCallbackRegistered = false
    private var cachedTorchCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == cachedTorchCameraId || cachedTorchCameraId == null) {
                torchEnabled = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == cachedTorchCameraId) {
                torchEnabled = false
            }
        }
    }

    fun registerHardwareCallbacks() {
        if (torchCallbackRegistered) return
        runCatching {
            cachedTorchCameraId = findFlashCameraId()
            cameraManager?.registerTorchCallback(torchCallback, null)
            torchCallbackRegistered = true
        }
    }

    fun unregisterHardwareCallbacks() {
        if (!torchCallbackRegistered) return
        runCatching {
            cameraManager?.unregisterTorchCallback(torchCallback)
            torchCallbackRegistered = false
        }
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val batteryPct = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val chargingSource = when {
            !isCharging -> "Discharging"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            plugged == BatteryManager.BATTERY_PLUGGED_AC -> "AC Fast"
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Charging"
        }
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val healthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Normal"
        }

        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val availStorage = statFs?.availableBytes ?: 0L
        val totalStorage = statFs?.totalBytes ?: 0L

        val activeNet = connectivityManager?.activeNetwork
        val caps = activeNet?.let { connectivityManager?.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val netType = buildString {
            when {
                isWifi -> append("Wi-Fi")
                isCell -> append("Cellular")
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> append("Ethernet")
                else -> append("Offline")
            }
            if (isVpn) append(" + VPN")
        }
        @Suppress("DEPRECATION")
        val wifiEnabled = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val wifiSummary = when {
            isWifi -> "Connected"
            wifiEnabled -> "Enabled (Idle)"
            else -> "Off"
        }

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAdapter: BluetoothAdapter? = runCatching { btManager?.adapter }.getOrNull()
        val btEnabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)
        val btSummary = when {
            btAdapter == null -> "Unavailable"
            !btEnabled -> "Off"
            !permissionManager.hasBluetoothConnectPermission() -> "On (Grant BT Connect)"
            else -> {
                val bonded = runCatching { btAdapter.bondedDevices?.size ?: 0 }.getOrDefault(0)
                if (bonded > 0) "On ($bonded paired)" else "On"
            }
        }

        val nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
        val nfcSupported = nfcAdapter != null
        val nfcEnabled = runCatching { nfcAdapter?.isEnabled == true }.getOrDefault(false)

        val locEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { locationManager?.isLocationEnabled == true }.getOrDefault(false)
        } else {
            @Suppress("DEPRECATION")
            Settings.Secure.getInt(context.contentResolver, Settings.Secure.LOCATION_MODE, 0) != 0
        }

        val powerSave = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        val autoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)

        val darkSystem = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val ringerMode = runCatching { audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)
        val dndEnabled = runCatching {
            val filter = notificationManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            filter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)

        val mediaVol = streamVol(AudioManager.STREAM_MUSIC)
        val mediaMax = streamMax(AudioManager.STREAM_MUSIC)
        val ringVol = streamVol(AudioManager.STREAM_RING)
        val ringMax = streamMax(AudioManager.STREAM_RING)
        val notifVol = streamVol(AudioManager.STREAM_NOTIFICATION)
        val notifMax = streamMax(AudioManager.STREAM_NOTIFICATION)
        val alarmVol = streamVol(AudioManager.STREAM_ALARM)
        val alarmMax = streamMax(AudioManager.STREAM_ALARM)
        val callVol = streamVol(AudioManager.STREAM_VOICE_CALL)
        val callMax = streamMax(AudioManager.STREAM_VOICE_CALL)

        val rawBright = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        val brightPct = ((rawBright.coerceIn(0, 255) / 255f) * 100f).roundToInt()

        val audioDetails = resolveAudioOutputDetails()
        val mediaSnapshot = readActiveMediaSession()
        val mediaPlaying = mediaSnapshot.isPlaying || runCatching { audioManager?.isMusicActive == true }.getOrDefault(false)

        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val runtime = Runtime.getRuntime()
        val sonicUsedHeapMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024f * 1024f)
        val cpuSec = readSelfCpuSeconds()

        return DeviceTelemetry(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            chargingSource = chargingSource,
            batteryTempCelsius = tempC,
            batteryHealthLabel = healthLabel,
            batteryVoltageMv = voltageMv,
            availableStorageBytes = availStorage,
            totalStorageBytes = totalStorage,
            isWifiConnected = isWifi,
            wifiSsidOrStatus = wifiSummary,
            networkTypeLabel = netType,
            isBluetoothEnabled = btEnabled,
            bluetoothDeviceSummary = btSummary,
            isNfcSupported = nfcSupported,
            isNfcEnabled = nfcEnabled,
            isLocationEnabled = locEnabled,
            isPowerSaveMode = powerSave,
            isAutoRotateEnabled = autoRotate,
            isTorchOn = torchEnabled,
            isDarkModeSystem = darkSystem,
            ringerMode = ringerMode,
            dndEnabled = dndEnabled,
            mediaVolume = mediaVol,
            mediaMax = mediaMax,
            ringVolume = ringVol,
            ringMax = ringMax,
            notificationVolume = notifVol,
            notificationMax = notifMax,
            alarmVolume = alarmVol,
            alarmMax = alarmMax,
            callVolume = callVol,
            callMax = callMax,
            brightnessPercent = brightPct,
            audioOutputSummary = audioDetails.deviceName,
            audioOutputType = audioDetails.outputType,
            isEarbudConnected = audioDetails.isEarbudOrHeadset,
            earbudCodecOrSampleRate = audioDetails.detailBadge,
            isMediaPlaying = mediaPlaying,
            mediaTitle = mediaSnapshot.title,
            mediaArtist = mediaSnapshot.artist,
            mediaAppName = mediaSnapshot.appName,
            sonicRamMb = sonicUsedHeapMb,
            systemAvailRamMb = availRamMb,
            systemTotalRamMb = totalRamMb,
            sonicCpuSeconds = cpuSec
        )
    }

    private fun streamVol(stream: Int): Int =
        runCatching { audioManager?.getStreamVolume(stream) ?: 0 }.getOrDefault(0)

    private fun streamMax(stream: Int): Int =
        runCatching { audioManager?.getStreamMaxVolume(stream)?.coerceAtLeast(1) ?: 10 }.getOrDefault(10)

    private data class AudioOutputDetails(
        val deviceName: String,
        val outputType: String,
        val isEarbudOrHeadset: Boolean,
        val detailBadge: String
    )

    private data class MediaSnapshot(
        val isPlaying: Boolean = false,
        val title: String = "",
        val artist: String = "",
        val appName: String = ""
    )

    private fun resolveAudioOutputDetails(): AudioOutputDetails {
        val devices = runCatching { audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
            ?: return AudioOutputDetails("Phone Speaker", "Built-in Speaker", false, "")

        val btDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
        if (btDevice != null) {
            val name = btDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Earbuds"
            val typeLabel = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && btDevice.type == AudioDeviceInfo.TYPE_BLE_HEADSET -> "LE Audio"
                btDevice.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT Call Audio"
                else -> "BT A2DP"
            }
            val maxRateKhz = btDevice.sampleRates.maxOrNull()?.let { "${it / 1000} kHz" } ?: ""
            return AudioOutputDetails(
                deviceName = name,
                outputType = typeLabel,
                isEarbudOrHeadset = true,
                detailBadge = listOf(typeLabel, maxRateKhz).filter { it.isNotEmpty() }.joinToString(" • ")
            )
        }
        val wired = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (wired != null) {
            val name = wired.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Earphones"
            val typeLabel = if (wired.type == AudioDeviceInfo.TYPE_USB_HEADSET) "USB-C DAC" else "3.5mm Jack"
            return AudioOutputDetails(name, typeLabel, true, typeLabel)
        }
        return AudioOutputDetails("Phone Speaker", "Stereo Speaker", false, "Built-in")
    }

    private fun activeMediaControllers(): List<MediaController> {
        if (!permissionManager.hasNotificationListenerPermission()) return emptyList()
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return emptyList()
        val listenerComp = ComponentName(context.packageName, "com.example.service.SonicNotificationListenerService")
        return runCatching { msm.getActiveSessions(listenerComp) }.getOrDefault(emptyList())
    }

    private fun readActiveMediaSession(): MediaSnapshot {
        val controllers = activeMediaControllers()
        val primary = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull() ?: return MediaSnapshot()

        val meta = primary.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim().orEmpty()
        val appLabel = runCatching {
            val ai = context.packageManager.getApplicationInfo(primary.packageName, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(primary.packageName)
        val playing = primary.playbackState?.state == PlaybackState.STATE_PLAYING
        return MediaSnapshot(
            isPlaying = playing,
            title = title,
            artist = artist,
            appName = appLabel
        )
    }

    private fun readSelfCpuSeconds(): Float {
        return runCatching {
            val stat = File("/proc/self/stat").readText().split(" ")
            if (stat.size > 15) {
                val utime = stat[13].toLongOrNull() ?: 0L
                val stime = stat[14].toLongOrNull() ?: 0L
                (utime + stime) / 100f
            } else 0f
        }.getOrDefault(0f)
    }

    fun setStreamVolume(stream: Int, value: Int): Boolean {
        val am = audioManager ?: return false
        val max = streamMax(stream)
        return runCatching {
            am.setStreamVolume(stream, value.coerceIn(0, max), 0)
            true
        }.getOrDefault(false)
    }

    fun dispatchMediaKey(keyCode: Int): Boolean {
        val controllers = activeMediaControllers()
        val primary = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()
        if (primary != null) {
            val controls = primary.transportControls
            val handled = runCatching {
                when (keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (primary.playbackState?.state == PlaybackState.STATE_PLAYING) controls.pause() else controls.play()
                    }
                    KeyEvent.KEYCODE_MEDIA_NEXT -> controls.skipToNext()
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS -> controls.skipToPrevious()
                    else -> return@runCatching false
                }
                true
            }.getOrDefault(false)
            if (handled) return true
        }

        val am = audioManager ?: return false
        return runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            true
        }.getOrDefault(false)
    }

    fun openEqualizerPanel(): ActionOutcome {
        val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(eqIntent)
            true
        }.getOrDefault(false)
        if (launched) return ActionOutcome(true, "Opened Sound & Earbud Equalizer")
        return openSettingsIntent(Settings.ACTION_SOUND_SETTINGS, "Sound & Earbud Settings")
    }

    fun setScreenBrightnessPercent(percent: Int): ActionOutcome {
        if (!permissionManager.hasWriteSettingsPermission()) {
            openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS)
            return ActionOutcome(false, "Grant Modify System Settings or adjust in Display Settings")
        }
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val value = ((percent.coerceIn(5, 100) / 100f) * 255f).roundToInt().coerceIn(5, 255)
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            ActionOutcome(true, "Brightness set to $percent%")
        }.getOrElse {
            ActionOutcome(false, "System restricted direct brightness write")
        }
    }

    fun toggleFlashlight(): ActionOutcome {
        val cm = cameraManager ?: return ActionOutcome(false, "Camera service unavailable")
        val camId = cachedTorchCameraId ?: findFlashCameraId()
            ?: return ActionOutcome(false, "No camera flash hardware found")
        cachedTorchCameraId = camId
        val next = !torchEnabled
        return runCatching {
            cm.setTorchMode(camId, next)
            torchEnabled = next
            ActionOutcome(true, if (next) "Flashlight turned ON" else "Flashlight turned OFF")
        }.getOrElse {
            ActionOutcome(false, "Flashlight unavailable: ${it.localizedMessage ?: "busy"}")
        }
    }

    fun toggleAutoRotation(): ActionOutcome {
        if (!permissionManager.hasWriteSettingsPermission()) {
            openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS)
            return ActionOutcome(false, "Opened Display Settings (Modify Settings required for direct toggle)")
        }
        return runCatching {
            val current = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
            val next = if (current) 0 else 1
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
            ActionOutcome(true, if (next == 1) "Auto-rotate enabled" else "Portrait lock enabled")
        }.getOrElse {
            openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS)
            ActionOutcome(false, "Opened Display Settings")
        }
    }

    fun cycleRingerMode(): ActionOutcome {
        val am = audioManager ?: return ActionOutcome(false, "Audio service unavailable")
        val current = am.ringerMode
        return when (current) {
            AudioManager.RINGER_MODE_NORMAL -> {
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                ActionOutcome(true, "Ringer set to Vibrate")
            }
            AudioManager.RINGER_MODE_VIBRATE -> {
                if (permissionManager.hasDndPolicyPermission()) {
                    am.ringerMode = AudioManager.RINGER_MODE_SILENT
                    ActionOutcome(true, "Ringer set to Silent")
                } else {
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    ActionOutcome(true, "Ringer set to Normal (Grant DND access for Silent)")
                }
            }
            else -> {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                ActionOutcome(true, "Ringer set to Normal")
            }
        }
    }

    fun setRingerMode(mode: Int): ActionOutcome {
        val am = audioManager ?: return ActionOutcome(false, "Audio service unavailable")
        if (mode == AudioManager.RINGER_MODE_SILENT && !permissionManager.hasDndPolicyPermission()) {
            permissionManager.openPermissionSettings(PermissionIds.DND_ACCESS)
            return ActionOutcome(false, "Grant Do Not Disturb access to enable Silent mode")
        }
        return runCatching {
            am.ringerMode = mode
            val label = when (mode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                else -> "Normal"
            }
            ActionOutcome(true, "Sound profile: $label")
        }.getOrElse {
            ActionOutcome(false, "Unable to change ringer mode")
        }
    }

    fun toggleDndOrOpenSettings(): ActionOutcome {
        val nm = notificationManager ?: return ActionOutcome(false, "Notification service unavailable")
        if (!permissionManager.hasDndPolicyPermission()) {
            permissionManager.openPermissionSettings(PermissionIds.DND_ACCESS)
            return ActionOutcome(false, "Grant DND Policy Access to toggle Focus directly")
        }
        val current = nm.currentInterruptionFilter
        val next = if (current == NotificationManager.INTERRUPTION_FILTER_ALL) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        return runCatching {
            nm.setInterruptionFilter(next)
            ActionOutcome(true, if (next == NotificationManager.INTERRUPTION_FILTER_ALL) "DND disabled" else "Do Not Disturb enabled")
        }.getOrElse {
            openSettingsIntent(Settings.ACTION_SOUND_SETTINGS)
            ActionOutcome(false, "Opened Sound & DND Settings")
        }
    }

    fun executeTileAction(
        tile: ControlTileConfig,
        longPress: Boolean = false,
        onToggleResourceMode: () -> Unit = {},
        onDismissNotifications: () -> Unit = {},
        onOpenNotificationsTab: () -> Unit = {}
    ): ActionOutcome {
        val action = if (longPress && tile.longPressActionType != null) tile.longPressActionType else tile.actionType
        return when (action) {
            TileActionType.TOGGLE_FLASHLIGHT -> toggleFlashlight()
            TileActionType.TOGGLE_ROTATION -> toggleAutoRotation()
            TileActionType.CYCLE_RINGER -> cycleRingerMode()
            TileActionType.SET_SILENT -> setRingerMode(AudioManager.RINGER_MODE_SILENT)
            TileActionType.SET_VIBRATE -> setRingerMode(AudioManager.RINGER_MODE_VIBRATE)
            TileActionType.OPEN_DND -> toggleDndOrOpenSettings()
            TileActionType.OPEN_INTERNET_PANEL -> openPanelOrSettings(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS,
                Settings.ACTION_WIFI_SETTINGS,
                "Internet Connectivity Panel"
            )
            TileActionType.OPEN_WIFI_PANEL -> openPanelOrSettings(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS,
                Settings.ACTION_WIFI_SETTINGS,
                "Wi-Fi Controls"
            )
            TileActionType.OPEN_VOLUME_PANEL -> openPanelOrSettings(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS,
                Settings.ACTION_SOUND_SETTINGS,
                "Volume Mixer Panel"
            )
            TileActionType.OPEN_NFC -> openPanelOrSettings(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_NFC else Settings.ACTION_NFC_SETTINGS,
                Settings.ACTION_NFC_SETTINGS,
                "NFC Settings"
            )
            TileActionType.OPEN_BLUETOOTH_SETTINGS -> openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            TileActionType.OPEN_MOBILE_DATA -> openSettingsIntent(Settings.ACTION_DATA_ROAMING_SETTINGS, "Mobile Network Settings", Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
            TileActionType.OPEN_SIM_SETTINGS -> openSettingsIntent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS, "SIM & Carrier Settings", Settings.ACTION_WIRELESS_SETTINGS)
            TileActionType.OPEN_HOTSPOT -> openSettingsIntent("android.settings.TETHER_SETTINGS", "Hotspot & Tethering", Settings.ACTION_WIRELESS_SETTINGS)
            TileActionType.OPEN_AIRPLANE -> openSettingsIntent(Settings.ACTION_AIRPLANE_MODE_SETTINGS, "Airplane Mode Settings")
            TileActionType.OPEN_AUDIO_OUTPUT -> openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Audio Output & Bluetooth", Settings.ACTION_SOUND_SETTINGS)
            TileActionType.OPEN_LOCATION -> openSettingsIntent(Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Location Settings")
            TileActionType.OPEN_BATTERY_SAVER -> openSettingsIntent(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery Saver")
            TileActionType.OPEN_DARK_MODE, TileActionType.OPEN_DISPLAY_SETTINGS -> openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS, "Display & Dark Mode")
            TileActionType.OPEN_EYE_COMFORT -> openSettingsIntent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS, "Eye Comfort / Night Light", Settings.ACTION_DISPLAY_SETTINGS)
            TileActionType.OPEN_CAST -> openSettingsIntent("android.settings.CAST_SETTINGS", "Wireless Display / Cast", Settings.ACTION_DISPLAY_SETTINGS)
            TileActionType.OPEN_VPN -> openSettingsIntent(Settings.ACTION_VPN_SETTINGS, "VPN Settings", Settings.ACTION_WIRELESS_SETTINGS)
            TileActionType.OPEN_SYNC_SETTINGS -> openSettingsIntent(Settings.ACTION_SYNC_SETTINGS, "Account Sync Settings", Settings.ACTION_SETTINGS)
            TileActionType.OPEN_ACCESSIBILITY -> openSettingsIntent(Settings.ACTION_ACCESSIBILITY_SETTINGS, "Accessibility Settings")
            TileActionType.OPEN_SOUND_SETTINGS -> openSettingsIntent(Settings.ACTION_SOUND_SETTINGS, "Sound & Vibration Settings")
            TileActionType.OPEN_SYSTEM_SETTINGS -> openSettingsIntent(Settings.ACTION_SETTINGS, "System Settings")
            TileActionType.OPEN_CALCULATOR -> launchCategoryOrAction(Intent.CATEGORY_APP_CALCULATOR, "Calculator")
            TileActionType.OPEN_CAMERA -> openSettingsIntent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA, "Camera")
            TileActionType.OPEN_ALARMS -> openSettingsIntent(android.provider.AlarmClock.ACTION_SHOW_ALARMS, "Clock & Alarms")
            TileActionType.OPEN_STORAGE -> openSettingsIntent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "Storage Info")
            TileActionType.OPEN_SCREENSHOT_GUIDE -> ActionOutcome(true, "Use Power + Volume Down or system Quick Settings for screen capture")
            TileActionType.OPEN_SCREEN_RECORDER -> openSettingsIntent(Settings.ACTION_DISPLAY_SETTINGS, "Use system Screen Record tile or MediaProjection prompt")
            TileActionType.TOGGLE_RESOURCE_MODE -> {
                onToggleResourceMode()
                ActionOutcome(true, "Toggled SONIC Resource Mode")
            }
            TileActionType.DISMISS_NOTIFICATIONS -> {
                onDismissNotifications()
                ActionOutcome(true, "Cleared eligible notifications")
            }
            TileActionType.OPEN_NOTIFICATION_HISTORY -> {
                onOpenNotificationsTab()
                ActionOutcome(true, "Opened Notification Hub")
            }
            TileActionType.OPEN_APP -> launchApp(tile.actionTarget)
            TileActionType.OPEN_URL -> openUrl(tile.actionTarget)
        }
    }

    fun launchApp(packageName: String): ActionOutcome {
        if (packageName.isBlank()) return ActionOutcome(false, "No application selected")
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ActionOutcome(false, "App is not installed or has no launcher")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            ActionOutcome(true, "Launched $packageName")
        }.getOrElse {
            ActionOutcome(false, "Unable to launch application")
        }
    }

    fun openUrl(url: String): ActionOutcome {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || !SonicConfigCodec.isSafeUrl(trimmed)) {
            return ActionOutcome(false, "Invalid or unsupported URL (use http:// or https://)")
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionOutcome(true, "Opened shortcut link")
        }.getOrElse {
            ActionOutcome(false, "No browser available to open URL")
        }
    }

    private fun launchCategoryOrAction(category: String, label: String): ActionOutcome {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionOutcome(true, "Opened $label")
        }.getOrElse {
            ActionOutcome(false, "$label app not found on device")
        }
    }

    private fun openPanelOrSettings(primaryAction: String, fallbackAction: String, label: String): ActionOutcome {
        return openSettingsIntent(primaryAction, label, fallbackAction)
    }

    fun openSettingsIntent(action: String, label: String = "System Settings", fallbackAction: String? = null): ActionOutcome {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return ActionOutcome(true, "Opened $label")

        if (fallbackAction != null) {
            val fb = Intent(fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(fb); true }.getOrDefault(false)) {
                return ActionOutcome(true, "Opened $label")
            }
        }
        val generic = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(generic) }
        return ActionOutcome(false, "Opened Settings fallback")
    }

    fun loadInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                val appInfo = info.activityInfo.applicationInfo
                val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appInfo.category == ApplicationInfo.CATEGORY_GAME
                } else {
                    @Suppress("DEPRECATION")
                    (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                } || pkg.contains("freefire", ignoreCase = true) ||
                    pkg.contains("pubg", ignoreCase = true) ||
                    pkg.contains("bgmi", ignoreCase = true)
                InstalledAppInfo(packageName = pkg, label = label, isLikelyGame = isGame)
            }
            .distinctBy { it.packageName }
            .sortedWith(compareByDescending<InstalledAppInfo> { it.isLikelyGame }.thenBy { it.label.lowercase() })
    }
}
