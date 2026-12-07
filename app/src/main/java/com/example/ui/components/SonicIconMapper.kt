package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object SonicIconMapper {
    val allIconKeys = listOf(
        "wifi", "bluetooth", "flashlight", "bolt", "dnd", "volume", "rotate",
        "battery", "cell", "hotspot", "airplane", "nfc", "location", "dark_mode",
        "headphones", "storage", "screenshot", "videocam", "clock", "memory",
        "music", "brightness", "notifications", "web", "apps", "widgets", "tune",
        "eye_comfort", "cast", "vpn", "sync", "accessibility", "settings",
        "calculator", "camera", "alarm"
    )

    fun iconFor(key: String): ImageVector = when (key) {
        "wifi" -> Icons.Rounded.Wifi
        "bluetooth" -> Icons.Rounded.Bluetooth
        "flashlight" -> Icons.Rounded.FlashlightOn
        "bolt" -> Icons.Rounded.Bolt
        "dnd" -> Icons.Rounded.DoNotDisturbOn
        "volume" -> Icons.Rounded.VolumeUp
        "rotate" -> Icons.Rounded.ScreenRotation
        "battery" -> Icons.Rounded.BatteryChargingFull
        "cell" -> Icons.Rounded.SignalCellularAlt
        "hotspot" -> Icons.Rounded.WifiTethering
        "airplane" -> Icons.Rounded.AirplanemodeActive
        "nfc" -> Icons.Rounded.Nfc
        "location" -> Icons.Rounded.LocationOn
        "dark_mode" -> Icons.Rounded.DarkMode
        "headphones" -> Icons.Rounded.Headphones
        "storage" -> Icons.Rounded.Storage
        "screenshot" -> Icons.Rounded.Screenshot
        "videocam" -> Icons.Rounded.Videocam
        "clock" -> Icons.Rounded.Schedule
        "calendar" -> Icons.Rounded.CalendarMonth
        "memory" -> Icons.Rounded.Memory
        "music" -> Icons.Rounded.MusicNote
        "brightness" -> Icons.Rounded.Brightness6
        "notifications" -> Icons.Rounded.Notifications
        "web" -> Icons.Rounded.Language
        "apps" -> Icons.Rounded.Apps
        "widgets" -> Icons.Rounded.Widgets
        "eye_comfort" -> Icons.Rounded.RemoveRedEye
        "cast" -> Icons.Rounded.Cast
        "vpn" -> Icons.Rounded.VpnKey
        "sync" -> Icons.Rounded.Sync
        "accessibility" -> Icons.Rounded.AccessibilityNew
        "settings" -> Icons.Rounded.Settings
        "calculator" -> Icons.Rounded.Calculate
        "camera" -> Icons.Rounded.PhotoCamera
        "alarm" -> Icons.Rounded.Alarm
        else -> Icons.Rounded.Tune
    }

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF00E5FF)): Color {
        return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }
            .getOrDefault(fallback)
    }
}
