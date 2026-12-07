package com.example.model

import org.json.JSONArray
import org.json.JSONObject

object SonicConfigCodec {
    const val CURRENT_SCHEMA_VERSION = 1
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
    private val SAFE_URL_REGEX = Regex("^https?://[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]+$")

    fun isValidHexColor(hex: String): Boolean = HEX_COLOR_REGEX.matches(hex.trim())

    fun isSafeUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() || SAFE_URL_REGEX.matches(trimmed)
    }

    fun encodeBundle(bundle: SonicBundleConfig): String {
        val root = JSONObject()
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("autoDetectResourceApps", bundle.autoDetectResourceApps)
        root.put("theme", encodeTheme(bundle.theme))

        val tilesArray = JSONArray()
        bundle.tiles.forEach { tile ->
            tilesArray.put(JSONObject().apply {
                put("id", tile.id)
                put("title", tile.title)
                put("subtitle", tile.subtitle)
                put("category", tile.category.name)
                put("iconKey", tile.iconKey)
                put("colorHex", tile.colorHex)
                put("enabled", tile.enabled)
                put("size", tile.size.id)
                put("position", tile.position)
                put("actionType", tile.actionType.id)
                put("actionTarget", tile.actionTarget)
                tile.longPressActionType?.let { put("longPressActionType", it.id) }
            })
        }
        root.put("tiles", tilesArray)

        val widgetsArray = JSONArray()
        bundle.widgets.forEach { widget ->
            widgetsArray.put(JSONObject().apply {
                put("id", widget.id)
                put("type", widget.type.id)
                put("title", widget.title)
                put("colSpan", widget.colSpan)
                put("heightDp", widget.heightDp)
                put("bgColorHex", widget.bgColorHex)
                put("accentColorHex", widget.accentColorHex)
                put("alpha", widget.alpha.toDouble())
                put("cornerRadiusDp", widget.cornerRadiusDp)
                put("fontId", widget.fontId)
                put("textSizeSp", widget.textSizeSp)
                put("spacingDp", widget.spacingDp)
                put("shape", widget.shape.id)
                put("iconKey", widget.iconKey)
                put("shortcutPackage", widget.shortcutPackage)
                put("shortcutUrl", widget.shortcutUrl)
                put("position", widget.position)
                put("presetName", widget.presetName)
            })
        }
        root.put("widgets", widgetsArray)

        root.put("resourceModePackages", JSONArray(bundle.resourceModePackages.toList()))
        root.put("filteredNotificationPackages", JSONArray(bundle.filteredNotificationPackages.toList()))
        return root.toString(2)
    }

    fun encodeTheme(theme: SonicThemeConfig): JSONObject = JSONObject().apply {
        put("schemaVersion", CURRENT_SCHEMA_VERSION)
        put("id", theme.id)
        put("name", theme.name)
        put("themeModeId", theme.themeModeId)
        put("accentHex", theme.accentHex)
        put("secondaryHex", theme.secondaryHex)
        put("fontId", theme.fontId)
        put("tileCornerRadiusDp", theme.tileCornerRadiusDp)
        put("panelOpacity", theme.panelOpacity.toDouble())
        put("layoutStyleId", theme.layoutStyleId)
        put("animationsEnabled", theme.animationsEnabled)
        put("blurEffectsEnabled", theme.blurEffectsEnabled)
        put("edgeTriggerSideId", theme.edgeTriggerSideId)
        put("edgePanelEnabled", theme.edgePanelEnabled)
        put("floatingButtonVisible", theme.floatingButtonVisible)
        put("floatingButtonSizeDp", theme.floatingButtonSizeDp)
        put("floatingButtonOpacity", theme.floatingButtonOpacity.toDouble())
        put("floatingButtonXFraction", theme.floatingButtonXFraction.toDouble())
        put("floatingButtonYFraction", theme.floatingButtonYFraction.toDouble())
        put("gameControlsEnabled", theme.gameControlsEnabled)
        put("swipeDownOpenEnabled", theme.swipeDownOpenEnabled)
        put("showConnectivityHeader", theme.showConnectivityHeader)
        put("showAudioSlidersInOverlay", theme.showAudioSlidersInOverlay)
    }

    fun decodeAndValidateTheme(jsonString: String): Result<SonicThemeConfig> = runCatching {
        require(jsonString.length <= 128_000) { "Theme file exceeds maximum allowed size" }
        val obj = JSONObject(jsonString)
        val version = obj.optInt("schemaVersion", CURRENT_SCHEMA_VERSION)
        require(version in 1..CURRENT_SCHEMA_VERSION) { "Unsupported theme schema version: $version" }

        val accent = obj.optString("accentHex", "#00E5FF").trim()
        val secondary = obj.optString("secondaryHex", "#2979FF").trim()
        require(isValidHexColor(accent)) { "Invalid accent color hex" }
        require(isValidHexColor(secondary)) { "Invalid secondary color hex" }

        val name = obj.optString("name", "Imported Theme").trim().take(40)
        require(name.isNotEmpty()) { "Theme name cannot be empty" }

        SonicThemeConfig(
            id = obj.optString("id", "imported_${System.currentTimeMillis()}").take(48),
            name = name,
            themeModeId = obj.optString("themeModeId", "dark").let {
                if (it in setOf("dark", "light", "amoled", "transparent", "dynamic")) it else "dark"
            },
            accentHex = accent,
            secondaryHex = secondary,
            fontId = obj.optString("fontId", "plus_jakarta"),
            tileCornerRadiusDp = obj.optInt("tileCornerRadiusDp", 20).coerceIn(4, 36),
            panelOpacity = obj.optDouble("panelOpacity", 0.94).toFloat().coerceIn(0.35f, 1.0f),
            layoutStyleId = obj.optString("layoutStyleId", "expanded").let {
                if (it in setOf("compact", "expanded")) it else "expanded"
            },
            animationsEnabled = obj.optBoolean("animationsEnabled", true),
            blurEffectsEnabled = obj.optBoolean("blurEffectsEnabled", true),
            edgeTriggerSideId = obj.optString("edgeTriggerSideId", "top_right").let {
                if (it in setOf("left", "right", "top_right", "top_full")) it else "top_right"
            },
            edgePanelEnabled = obj.optBoolean("edgePanelEnabled", true),
            floatingButtonVisible = obj.optBoolean("floatingButtonVisible", true),
            floatingButtonSizeDp = obj.optInt("floatingButtonSizeDp", 52).coerceIn(36, 84),
            floatingButtonOpacity = obj.optDouble("floatingButtonOpacity", 0.88).toFloat().coerceIn(0.20f, 1.0f),
            floatingButtonXFraction = obj.optDouble("floatingButtonXFraction", 0.92).toFloat().coerceIn(0.0f, 1.0f),
            floatingButtonYFraction = obj.optDouble("floatingButtonYFraction", 0.42).toFloat().coerceIn(0.05f, 0.95f),
            gameControlsEnabled = obj.optBoolean("gameControlsEnabled", true),
            swipeDownOpenEnabled = obj.optBoolean("swipeDownOpenEnabled", true),
            showConnectivityHeader = obj.optBoolean("showConnectivityHeader", true),
            showAudioSlidersInOverlay = obj.optBoolean("showAudioSlidersInOverlay", true)
        )
    }

    fun decodeAndValidateBundle(jsonString: String): Result<SonicBundleConfig> = runCatching {
        require(jsonString.length <= 512_000) { "Configuration file exceeds maximum allowed size" }
        val root = JSONObject(jsonString)
        val version = root.optInt("schemaVersion", -1)
        require(version in 1..CURRENT_SCHEMA_VERSION) { "Unsupported config schema version: $version" }

        val theme = if (root.has("theme")) {
            decodeAndValidateTheme(root.getJSONObject("theme").toString()).getOrThrow()
        } else {
            SonicThemeConfig()
        }

        val tiles = mutableListOf<ControlTileConfig>()
        val tilesArr = root.optJSONArray("tiles") ?: JSONArray()
        for (i in 0 until minOf(tilesArr.length(), 64)) {
            val t = tilesArr.getJSONObject(i)
            val color = t.optString("colorHex", "#00E5FF").trim()
            val safeColor = if (isValidHexColor(color)) color else "#00E5FF"
            val target = t.optString("actionTarget", "").trim()
            val actionType = TileActionType.fromId(t.optString("actionType", "open_wifi_panel"))
            if (actionType == TileActionType.OPEN_URL) {
                require(isSafeUrl(target)) { "Unsafe URL rejected in tile configuration" }
            }
            val category = runCatching {
                TileCategory.valueOf(t.optString("category", "DEVICE"))
            }.getOrDefault(TileCategory.DEVICE)

            tiles.add(
                ControlTileConfig(
                    id = t.optString("id", "tile_$i").take(48),
                    title = t.optString("title", "Tile").trim().take(28),
                    subtitle = t.optString("subtitle", "").trim().take(36),
                    category = category,
                    iconKey = t.optString("iconKey", "tune").take(32),
                    colorHex = safeColor,
                    enabled = t.optBoolean("enabled", true),
                    size = TileSize.fromId(t.optString("size", "1x1")),
                    position = t.optInt("position", i).coerceIn(0, 200),
                    actionType = actionType,
                    actionTarget = target.take(240),
                    longPressActionType = if (t.has("longPressActionType")) {
                        TileActionType.fromId(t.optString("longPressActionType"))
                    } else null
                )
            )
        }

        val widgets = mutableListOf<SonicWidgetConfig>()
        val widgetsArr = root.optJSONArray("widgets") ?: JSONArray()
        for (i in 0 until minOf(widgetsArr.length(), 32)) {
            val w = widgetsArr.getJSONObject(i)
            val bg = w.optString("bgColorHex", "#16223B").trim()
            val accent = w.optString("accentColorHex", "#00E5FF").trim()
            val url = w.optString("shortcutUrl", "").trim()
            require(isSafeUrl(url)) { "Unsafe widget URL rejected" }

            widgets.add(
                SonicWidgetConfig(
                    id = w.optString("id", "widget_$i").take(48),
                    type = SonicWidgetType.fromId(w.optString("type", "clock_digital")),
                    title = w.optString("title", "Widget").trim().take(30),
                    colSpan = w.optInt("colSpan", 1).coerceIn(1, 2),
                    heightDp = w.optInt("heightDp", 132).coerceIn(88, 280),
                    bgColorHex = if (isValidHexColor(bg)) bg else "#16223B",
                    accentColorHex = if (isValidHexColor(accent)) accent else "#00E5FF",
                    alpha = w.optDouble("alpha", 0.92).toFloat().coerceIn(0.20f, 1.0f),
                    cornerRadiusDp = w.optInt("cornerRadiusDp", 24).coerceIn(4, 36),
                    fontId = w.optString("fontId", "plus_jakarta"),
                    textSizeSp = w.optInt("textSizeSp", 15).coerceIn(11, 28),
                    spacingDp = w.optInt("spacingDp", 12).coerceIn(4, 24),
                    shape = WidgetShape.fromId(w.optString("shape", "rounded")),
                    iconKey = w.optString("iconKey", "widgets").take(32),
                    shortcutPackage = w.optString("shortcutPackage", "").take(120),
                    shortcutUrl = url.take(240),
                    position = w.optInt("position", i).coerceIn(0, 100),
                    presetName = w.optString("presetName", "Default").take(32)
                )
            )
        }

        val resourcePkgs = mutableSetOf<String>()
        val resArr = root.optJSONArray("resourceModePackages") ?: JSONArray()
        for (i in 0 until resArr.length()) {
            val pkg = resArr.optString(i, "").trim()
            if (pkg.isNotEmpty()) resourcePkgs.add(pkg.take(160))
        }

        val filteredPkgs = mutableSetOf<String>()
        val filtArr = root.optJSONArray("filteredNotificationPackages") ?: JSONArray()
        for (i in 0 until filtArr.length()) {
            val pkg = filtArr.optString(i, "").trim()
            if (pkg.isNotEmpty()) filteredPkgs.add(pkg.take(160))
        }

        SonicBundleConfig(
            schemaVersion = version,
            theme = theme,
            tiles = tiles,
            widgets = widgets,
            resourceModePackages = resourcePkgs,
            filteredNotificationPackages = filteredPkgs,
            autoDetectResourceApps = root.optBoolean("autoDetectResourceApps", true)
        )
    }

    fun defaultBundle(): SonicBundleConfig = SonicBundleConfig(
        schemaVersion = CURRENT_SCHEMA_VERSION,
        theme = SonicThemeConfig(),
        tiles = defaultTiles(),
        widgets = defaultWidgets(),
        resourceModePackages = setOf(
            "com.dts.freefireth",
            "com.dts.freefiremax",
            "com.pubg.imobile",
            "com.tencent.ig"
        ),
        filteredNotificationPackages = emptySet(),
        autoDetectResourceApps = true
    )

    fun defaultTiles(): List<ControlTileConfig> = listOf(
        ControlTileConfig("wifi", "Wi-Fi", "Network", TileCategory.CONNECTIVITY, "wifi", "#2979FF", true, TileSize.WIDE_2X1, 0, TileActionType.OPEN_INTERNET_PANEL, longPressActionType = TileActionType.OPEN_WIFI_PANEL),
        ControlTileConfig("bluetooth", "Bluetooth", "Audio & Devices", TileCategory.CONNECTIVITY, "bluetooth", "#00E5FF", true, TileSize.WIDE_2X1, 1, TileActionType.OPEN_BLUETOOTH_SETTINGS),
        ControlTileConfig("flashlight", "Torch", "Camera LED", TileCategory.DEVICE, "flashlight", "#FFB300", true, TileSize.COMPACT_1X1, 2, TileActionType.TOGGLE_FLASHLIGHT),
        ControlTileConfig("eco_mode", "SONIC Eco", "Resource Mode", TileCategory.SYSTEM, "bolt", "#00E676", true, TileSize.COMPACT_1X1, 3, TileActionType.TOGGLE_RESOURCE_MODE),
        ControlTileConfig("dnd", "Focus DND", "Do Not Disturb", TileCategory.NOTIFICATIONS, "dnd", "#7C4DFF", true, TileSize.COMPACT_1X1, 4, TileActionType.OPEN_DND),
        ControlTileConfig("ringer", "Sound Mode", "Ring / Vibrate", TileCategory.SOUND, "volume", "#00B0FF", true, TileSize.COMPACT_1X1, 5, TileActionType.CYCLE_RINGER, longPressActionType = TileActionType.OPEN_VOLUME_PANEL),
        ControlTileConfig("rotate", "Auto Rotate", "Screen Orientation", TileCategory.DEVICE, "rotate", "#26C6DA", true, TileSize.COMPACT_1X1, 6, TileActionType.TOGGLE_ROTATION),
        ControlTileConfig("battery_saver", "Power Saver", "Battery Profile", TileCategory.DEVICE, "battery", "#00E676", true, TileSize.COMPACT_1X1, 7, TileActionType.OPEN_BATTERY_SAVER),
        ControlTileConfig("mobile_data", "Mobile Net", "Cellular / 5G", TileCategory.CONNECTIVITY, "cell", "#448AFF", true, TileSize.COMPACT_1X1, 8, TileActionType.OPEN_MOBILE_DATA, longPressActionType = TileActionType.OPEN_SIM_SETTINGS),
        ControlTileConfig("hotspot", "Hotspot", "Tethering", TileCategory.CONNECTIVITY, "hotspot", "#FF6D00", true, TileSize.COMPACT_1X1, 9, TileActionType.OPEN_HOTSPOT),
        ControlTileConfig("airplane", "Airplane", "Radio Controls", TileCategory.CONNECTIVITY, "airplane", "#FF5252", true, TileSize.COMPACT_1X1, 10, TileActionType.OPEN_AIRPLANE),
        ControlTileConfig("nfc", "NFC", "Contactless", TileCategory.CONNECTIVITY, "nfc", "#1DE9B6", true, TileSize.COMPACT_1X1, 11, TileActionType.OPEN_NFC),
        ControlTileConfig("location", "Location", "GPS & Privacy", TileCategory.DEVICE, "location", "#40C4FF", true, TileSize.COMPACT_1X1, 12, TileActionType.OPEN_LOCATION),
        ControlTileConfig("dark_mode", "Dark Theme", "Display Mode", TileCategory.DEVICE, "dark_mode", "#7E57C2", true, TileSize.COMPACT_1X1, 13, TileActionType.OPEN_DARK_MODE, longPressActionType = TileActionType.OPEN_DISPLAY_SETTINGS),
        ControlTileConfig("audio_out", "Audio Output", "Speaker / BT", TileCategory.SOUND, "headphones", "#00E5FF", true, TileSize.COMPACT_1X1, 14, TileActionType.OPEN_AUDIO_OUTPUT),
        ControlTileConfig("storage", "Storage", "Disk Usage", TileCategory.SYSTEM, "storage", "#29B6F6", true, TileSize.COMPACT_1X1, 15, TileActionType.OPEN_STORAGE),
        ControlTileConfig("screenshot", "Screenshot", "Capture Helper", TileCategory.DEVICE, "screenshot", "#FFAB40", true, TileSize.COMPACT_1X1, 16, TileActionType.OPEN_SCREENSHOT_GUIDE),
        ControlTileConfig("screen_record", "Screen Rec", "System Capture", TileCategory.DEVICE, "videocam", "#FF5252", true, TileSize.COMPACT_1X1, 17, TileActionType.OPEN_SCREEN_RECORDER),
        ControlTileConfig("eye_comfort", "Eye Comfort", "Night Light", TileCategory.DEVICE, "eye_comfort", "#FFB300", true, TileSize.COMPACT_1X1, 18, TileActionType.OPEN_EYE_COMFORT),
        ControlTileConfig("cast", "Screencast", "Wireless Display", TileCategory.CONNECTIVITY, "cast", "#00E5FF", true, TileSize.COMPACT_1X1, 19, TileActionType.OPEN_CAST),
        ControlTileConfig("volume_mixer", "Volume Mixer", "All Streams", TileCategory.SOUND, "volume", "#2979FF", true, TileSize.COMPACT_1X1, 20, TileActionType.OPEN_VOLUME_PANEL, longPressActionType = TileActionType.OPEN_SOUND_SETTINGS),
        ControlTileConfig("vpn", "VPN", "Tunnel Settings", TileCategory.CONNECTIVITY, "vpn", "#7C4DFF", true, TileSize.COMPACT_1X1, 21, TileActionType.OPEN_VPN),
        ControlTileConfig("auto_sync", "Auto-Sync", "Accounts & Sync", TileCategory.SYSTEM, "sync", "#26C6DA", true, TileSize.COMPACT_1X1, 22, TileActionType.OPEN_SYNC_SETTINGS),
        ControlTileConfig("calculator", "Calculator", "Quick Math", TileCategory.SHORTCUT, "calculator", "#00E676", true, TileSize.COMPACT_1X1, 23, TileActionType.OPEN_CALCULATOR),
        ControlTileConfig("camera", "Camera", "Quick Snap", TileCategory.SHORTCUT, "camera", "#FF4081", true, TileSize.COMPACT_1X1, 24, TileActionType.OPEN_CAMERA),
        ControlTileConfig("alarms", "Clock & Alarm", "Alarms & Timers", TileCategory.SHORTCUT, "alarm", "#FFAB40", true, TileSize.COMPACT_1X1, 25, TileActionType.OPEN_ALARMS),
        ControlTileConfig("accessibility", "Accessibility", "Display & Touch", TileCategory.SYSTEM, "accessibility", "#40C4FF", true, TileSize.COMPACT_1X1, 26, TileActionType.OPEN_ACCESSIBILITY),
        ControlTileConfig("settings", "Settings", "System Settings", TileCategory.SYSTEM, "settings", "#90CAF9", true, TileSize.COMPACT_1X1, 27, TileActionType.OPEN_SYSTEM_SETTINGS)
    )

    fun defaultWidgets(): List<SonicWidgetConfig> = listOf(
        SonicWidgetConfig("w_clock", SonicWidgetType.CLOCK_DIGITAL, "Time & Date", 2, 136, "#142038", "#00E5FF", 0.94f, 26, "space_grotesk", 18, 12, WidgetShape.ROUNDED, "clock", position = 0),
        SonicWidgetConfig("w_battery", SonicWidgetType.BATTERY, "Battery Pulse", 1, 132, "#142038", "#00E676", 0.94f, 24, "plus_jakarta", 15, 12, WidgetShape.ROUNDED, "battery", position = 1),
        SonicWidgetConfig("w_system", SonicWidgetType.SYSTEM_INFO, "System Telemetry", 1, 132, "#142038", "#2979FF", 0.94f, 24, "jetbrains_mono", 13, 12, WidgetShape.ROUNDED, "memory", position = 2),
        SonicWidgetConfig("w_music", SonicWidgetType.MUSIC, "Media Deck", 2, 128, "#16223B", "#00E5FF", 0.94f, 24, "plus_jakarta", 15, 12, WidgetShape.ROUNDED, "music", position = 3),
        SonicWidgetConfig("w_volume", SonicWidgetType.VOLUME, "Quick Volume", 1, 132, "#16223B", "#2979FF", 0.94f, 24, "plus_jakarta", 14, 12, WidgetShape.ROUNDED, "volume", position = 4),
        SonicWidgetConfig("w_bright", SonicWidgetType.BRIGHTNESS, "Brightness", 1, 132, "#16223B", "#FFB300", 0.94f, 24, "plus_jakarta", 14, 12, WidgetShape.ROUNDED, "brightness", position = 5),
        SonicWidgetConfig("w_notif", SonicWidgetType.NOTIFICATION_SUMMARY, "Alerts", 2, 126, "#16223B", "#7C4DFF", 0.92f, 24, "plus_jakarta", 14, 12, WidgetShape.ROUNDED, "notifications", position = 6)
    )

    fun presetThemes(): List<SonicThemeConfig> = listOf(
        SonicThemeConfig(
            id = "sonic_signature",
            name = "SONIC Signature",
            themeModeId = "dark",
            accentHex = "#00E5FF",
            secondaryHex = "#2979FF",
            fontId = "plus_jakarta"
        ),
        SonicThemeConfig(
            id = "one_ui_frost",
            name = "One UI Frost",
            themeModeId = "light",
            accentHex = "#007AFF",
            secondaryHex = "#3E64FF",
            fontId = "outfit"
        ),
        SonicThemeConfig(
            id = "amoled_stealth",
            name = "AMOLED Stealth",
            themeModeId = "amoled",
            accentHex = "#00E676",
            secondaryHex = "#00B0FF",
            fontId = "jetbrains_mono",
            animationsEnabled = false,
            blurEffectsEnabled = false
        ),
        SonicThemeConfig(
            id = "crystal_hud",
            name = "Crystal Glass HUD",
            themeModeId = "transparent",
            accentHex = "#40C4FF",
            secondaryHex = "#7C4DFF",
            fontId = "space_grotesk",
            panelOpacity = 0.84f
        ),
        SonicThemeConfig(
            id = "obsidian_gold",
            name = "Obsidian Gold",
            themeModeId = "dark",
            accentHex = "#FFB300",
            secondaryHex = "#FF6D00",
            fontId = "outfit",
            tileCornerRadiusDp = 24
        ),
        SonicThemeConfig(
            id = "neon_prism",
            name = "Neon Prism",
            themeModeId = "transparent",
            accentHex = "#FF4081",
            secondaryHex = "#7C4DFF",
            fontId = "space_grotesk",
            panelOpacity = 0.88f
        )
    )
}
