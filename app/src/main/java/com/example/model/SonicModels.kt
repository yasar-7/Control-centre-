package com.example.model

enum class TileCategory(val label: String) {
    CONNECTIVITY("Connectivity"),
    SOUND("Sound"),
    DEVICE("Device"),
    NOTIFICATIONS("Notifications"),
    SYSTEM("System"),
    SHORTCUT("Shortcuts")
}

enum class TileSize(val id: String, val label: String, val colSpan: Int) {
    COMPACT_1X1("1x1", "Compact (1x1)", 1),
    WIDE_2X1("2x1", "Wide (2x1)", 2),
    LARGE_2X2("2x2", "Feature (2x2)", 2);

    companion object {
        fun fromId(id: String): TileSize = entries.firstOrNull { it.id == id } ?: COMPACT_1X1
    }
}

enum class TileActionType(val id: String, val label: String) {
    TOGGLE_FLASHLIGHT("toggle_flashlight", "Flashlight"),
    OPEN_WIFI_PANEL("open_wifi_panel", "Wi-Fi Panel"),
    OPEN_BLUETOOTH_SETTINGS("open_bluetooth", "Bluetooth"),
    OPEN_INTERNET_PANEL("open_internet_panel", "Internet Panel"),
    OPEN_MOBILE_DATA("open_mobile_data", "Mobile Network"),
    OPEN_SIM_SETTINGS("open_sim_settings", "SIM Settings"),
    OPEN_HOTSPOT("open_hotspot", "Hotspot"),
    OPEN_AIRPLANE("open_airplane", "Airplane Mode"),
    OPEN_NFC("open_nfc", "NFC"),
    TOGGLE_ROTATION("toggle_rotation", "Auto Rotate"),
    CYCLE_RINGER("cycle_ringer", "Ringer Mode"),
    SET_SILENT("set_silent", "Silent Mode"),
    SET_VIBRATE("set_vibrate", "Vibrate Mode"),
    OPEN_DND("open_dnd", "Do Not Disturb"),
    OPEN_VOLUME_PANEL("open_volume_panel", "Volume Mixer"),
    OPEN_AUDIO_OUTPUT("open_audio_output", "Audio Output"),
    OPEN_LOCATION("open_location", "Location"),
    OPEN_BATTERY_SAVER("open_battery_saver", "Battery Saver"),
    OPEN_DARK_MODE("open_dark_mode", "Dark Mode"),
    OPEN_DISPLAY_SETTINGS("open_display", "Display Settings"),
    OPEN_EYE_COMFORT("open_eye_comfort", "Eye Comfort"),
    OPEN_CAST("open_cast", "Screencast / Cast"),
    OPEN_VPN("open_vpn", "VPN"),
    OPEN_SYNC_SETTINGS("open_sync", "Auto-Sync"),
    OPEN_ACCESSIBILITY("open_accessibility", "Accessibility"),
    OPEN_SOUND_SETTINGS("open_sound_settings", "Sound Settings"),
    OPEN_SYSTEM_SETTINGS("open_system_settings", "Device Settings"),
    OPEN_CALCULATOR("open_calculator", "Calculator"),
    OPEN_CAMERA("open_camera", "Camera"),
    OPEN_ALARMS("open_alarms", "Alarms & Clock"),
    OPEN_STORAGE("open_storage", "Storage Info"),
    OPEN_SCREENSHOT_GUIDE("open_screenshot", "Screenshot Helper"),
    OPEN_SCREEN_RECORDER("open_screen_recorder", "Screen Recorder"),
    TOGGLE_RESOURCE_MODE("toggle_resource_mode", "SONIC Eco Mode"),
    DISMISS_NOTIFICATIONS("dismiss_notifications", "Clear Alerts"),
    OPEN_NOTIFICATION_HISTORY("open_notif_history", "Notification History"),
    OPEN_APP("open_app", "Launch App"),
    OPEN_URL("open_url", "Open Website");

    companion object {
        fun fromId(id: String): TileActionType =
            entries.firstOrNull { it.id == id } ?: OPEN_WIFI_PANEL
    }
}

data class ControlTileConfig(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val category: TileCategory,
    val iconKey: String,
    val colorHex: String,
    val enabled: Boolean = true,
    val size: TileSize = TileSize.COMPACT_1X1,
    val position: Int = 0,
    val actionType: TileActionType,
    val actionTarget: String = "",
    val longPressActionType: TileActionType? = null
)

enum class SonicWidgetType(val id: String, val label: String) {
    CLOCK_ANALOG("clock_analog", "Analog Clock"),
    CLOCK_DIGITAL("clock_digital", "Digital Clock"),
    BATTERY("battery", "Battery"),
    BATTERY_HEALTH("battery_health", "Battery Health"),
    WEATHER("weather", "Environment"),
    CALENDAR("calendar", "Calendar"),
    MUSIC("music", "Music Player"),
    VOLUME("volume", "Volume"),
    BRIGHTNESS("brightness", "Brightness"),
    WIFI_STATUS("wifi_status", "Wi-Fi Status"),
    BLUETOOTH_STATUS("bluetooth_status", "Bluetooth"),
    NETWORK_INFO("network_info", "Network Info"),
    APP_SHORTCUT("app_shortcut", "App Shortcut"),
    NOTIFICATION_SUMMARY("notification_summary", "Notifications"),
    CUSTOM_TILE("custom_tile", "Custom Tile"),
    SYSTEM_INFO("system_info", "System Info");

    companion object {
        fun fromId(id: String): SonicWidgetType =
            entries.firstOrNull { it.id == id } ?: CLOCK_DIGITAL
    }
}

enum class WidgetShape(val id: String, val label: String) {
    ROUNDED("rounded", "One UI Squircle"),
    PILL("pill", "Capsule Pill"),
    CUT_CORNER("cut", "Precision Cut"),
    SOFT_CARD("soft", "Soft Card");

    companion object {
        fun fromId(id: String): WidgetShape = entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

data class SonicWidgetConfig(
    val id: String,
    val type: SonicWidgetType,
    val title: String,
    val colSpan: Int = 1,
    val heightDp: Int = 132,
    val bgColorHex: String = "#16223B",
    val accentColorHex: String = "#00E5FF",
    val alpha: Float = 0.92f,
    val cornerRadiusDp: Int = 24,
    val fontId: String = "plus_jakarta",
    val textSizeSp: Int = 15,
    val spacingDp: Int = 12,
    val shape: WidgetShape = WidgetShape.ROUNDED,
    val iconKey: String = "widgets",
    val shortcutPackage: String = "",
    val shortcutUrl: String = "",
    val position: Int = 0,
    val presetName: String = "Default"
)

enum class EdgeSide(val id: String, val label: String) {
    TOP_RIGHT("top_right", "Top-Right Pull"),
    TOP_FULL("top_full", "Top Bar Pull"),
    RIGHT("right", "Right Edge"),
    LEFT("left", "Left Edge");

    companion object {
        fun fromId(id: String): EdgeSide = entries.firstOrNull { it.id == id } ?: TOP_RIGHT
    }
}

enum class PanelLayoutStyle(val id: String, val label: String) {
    COMPACT("compact", "Compact"),
    EXPANDED("expanded", "Expanded");

    companion object {
        fun fromId(id: String): PanelLayoutStyle =
            entries.firstOrNull { it.id == id } ?: EXPANDED
    }
}

data class SonicThemeConfig(
    val id: String = "sonic_signature",
    val name: String = "SONIC Signature",
    val themeModeId: String = "dark",
    val accentHex: String = "#00E5FF",
    val secondaryHex: String = "#2979FF",
    val fontId: String = "plus_jakarta",
    val tileCornerRadiusDp: Int = 20,
    val panelOpacity: Float = 0.94f,
    val layoutStyleId: String = "expanded",
    val animationsEnabled: Boolean = true,
    val blurEffectsEnabled: Boolean = true,
    val edgeTriggerSideId: String = "top_full",
    val edgePanelEnabled: Boolean = true,
    val floatingButtonVisible: Boolean = false,
    val floatingButtonSizeDp: Int = 52,
    val floatingButtonOpacity: Float = 0.88f,
    val floatingButtonXFraction: Float = 0.92f,
    val floatingButtonYFraction: Float = 0.42f,
    val gameControlsEnabled: Boolean = true,
    val swipeDownOpenEnabled: Boolean = true,
    val showConnectivityHeader: Boolean = true,
    val showAudioSlidersInOverlay: Boolean = true
)

data class SonicBundleConfig(
    val schemaVersion: Int = 1,
    val theme: SonicThemeConfig = SonicThemeConfig(),
    val tiles: List<ControlTileConfig> = emptyList(),
    val widgets: List<SonicWidgetConfig> = emptyList(),
    val resourceModePackages: Set<String> = emptySet(),
    val filteredNotificationPackages: Set<String> = emptySet(),
    val autoDetectResourceApps: Boolean = true
)

data class ResourceModeState(
    val isActive: Boolean = false,
    val manualOverride: Boolean = false,
    val activePackage: String? = null,
    val activeAppName: String? = null,
    val reason: String = "Normal SONIC operation"
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isLikelyGame: Boolean = false
)

data class SonicNotificationItem(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long,
    val isOngoing: Boolean,
    val isClearable: Boolean,
    val isPriority: Boolean,
    val actionTitles: List<String> = emptyList()
)

data class PermissionItemStatus(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isOptional: Boolean = false
)

data class DeviceTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val chargingSource: String = "Battery",
    val batteryTempCelsius: Float = 0f,
    val batteryHealthLabel: String = "Good",
    val batteryVoltageMv: Int = 0,
    val availableStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val isWifiConnected: Boolean = false,
    val wifiSsidOrStatus: String = "Disconnected",
    val networkTypeLabel: String = "Offline",
    val isBluetoothEnabled: Boolean = false,
    val bluetoothDeviceSummary: String = "Off",
    val isNfcSupported: Boolean = false,
    val isNfcEnabled: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val isAutoRotateEnabled: Boolean = false,
    val isTorchOn: Boolean = false,
    val isDarkModeSystem: Boolean = false,
    val ringerMode: Int = 2,
    val dndEnabled: Boolean = false,
    val mediaVolume: Int = 5,
    val mediaMax: Int = 15,
    val ringVolume: Int = 5,
    val ringMax: Int = 7,
    val notificationVolume: Int = 5,
    val notificationMax: Int = 7,
    val alarmVolume: Int = 5,
    val alarmMax: Int = 7,
    val callVolume: Int = 3,
    val callMax: Int = 5,
    val brightnessPercent: Int = 50,
    val audioOutputSummary: String = "Device Speaker",
    val audioOutputType: String = "Speaker",
    val isEarbudConnected: Boolean = false,
    val earbudCodecOrSampleRate: String = "",
    val isMediaPlaying: Boolean = false,
    val mediaTitle: String = "",
    val mediaArtist: String = "",
    val mediaAppName: String = "",
    val sonicRamMb: Float = 0f,
    val systemAvailRamMb: Long = 0L,
    val systemTotalRamMb: Long = 0L,
    val sonicCpuSeconds: Float = 0f
)
