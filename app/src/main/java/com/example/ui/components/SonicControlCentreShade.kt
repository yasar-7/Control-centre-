package com.example.ui.components

import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SonicRepository
import com.example.model.ControlTileConfig
import com.example.model.DeviceTelemetry
import com.example.model.ResourceModeState
import com.example.model.SonicBundleConfig
import com.example.model.SonicThemeConfig
import com.example.model.TileActionType
import com.example.service.SonicNotificationListenerService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SonicControlCentreShade(
    repository: SonicRepository,
    config: SonicBundleConfig,
    telemetry: DeviceTelemetry,
    eco: ResourceModeState,
    savedThemes: List<SonicThemeConfig>,
    onDismiss: () -> Unit,
    onOpenCustomizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var statusBanner by remember { mutableStateOf<String?>(null) }
    val theme = config.theme
    val accent = SonicIconMapper.parseHexColor(theme.accentHex)
    val secondary = SonicIconMapper.parseHexColor(theme.secondaryHex, Color(0xFF2979FF))
    val timeText = remember(telemetry.batteryPercent) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())
    }
    val dateText = remember(telemetry.batteryPercent) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (eco.isActive) {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                } else {
                    Color(0xFF040812).copy(alpha = (theme.panelOpacity * 0.88f).coerceIn(0.65f, 0.96f))
                }
            )
            .padding(horizontal = 16.dp, vertical = 22.dp)
            .testTag("flagship_control_centre_shade"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Flagship Status Bar Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (eco.isActive) eco.reason else "${telemetry.networkTypeLabel} • ${telemetry.batteryTempCelsius}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (eco.isActive) MaterialTheme.colorScheme.tertiary else accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text("${telemetry.batteryPercent}%", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    IconButton(onClick = onOpenCustomizer) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open SONIC Studio")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Control Centre")
                    }
                }
            }

            statusBanner?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // 2. Live Phone-Like Theme Switcher Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedThemes.forEach { itemTheme ->
                    val dotColor = SonicIconMapper.parseHexColor(itemTheme.accentHex)
                    val selected = itemTheme.id == theme.id
                    Surface(
                        onClick = {
                            repository.applyTheme(itemTheme)
                            statusBanner = "Theme: ${itemTheme.name}"
                        },
                        shape = CircleShape,
                        color = if (selected) dotColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.border(
                            width = if (selected) 1.5.dp else 0.dp,
                            color = if (selected) dotColor else Color.Transparent,
                            shape = CircleShape
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = itemTheme.name,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 3. Connectivity Cluster (Wi-Fi, Mobile Data, Bluetooth, Hotspot)
            if (theme.showConnectivityHeader) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShadeConnectivityTile(
                        title = "Wi-Fi",
                        subtitle = telemetry.wifiSsidOrStatus,
                        active = telemetry.isWifiConnected,
                        icon = Icons.Rounded.Wifi,
                        accent = accent,
                        cornerRadiusDp = theme.tileCornerRadiusDp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repository.deviceControlEngine.openSettingsIntent(
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIFI_SETTINGS,
                                "Internet & Wi-Fi",
                                Settings.ACTION_WIFI_SETTINGS
                            )
                            onDismiss()
                        }
                    )
                    ShadeConnectivityTile(
                        title = "Mobile Data",
                        subtitle = telemetry.networkTypeLabel,
                        active = telemetry.networkTypeLabel.contains("Cellular"),
                        icon = Icons.Rounded.SignalCellularAlt,
                        accent = secondary,
                        cornerRadiusDp = theme.tileCornerRadiusDp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repository.deviceControlEngine.openSettingsIntent(
                                Settings.ACTION_DATA_ROAMING_SETTINGS,
                                "Mobile Network",
                                Settings.ACTION_WIRELESS_SETTINGS
                            )
                            onDismiss()
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShadeConnectivityTile(
                        title = "Bluetooth",
                        subtitle = telemetry.bluetoothDeviceSummary,
                        active = telemetry.isBluetoothEnabled,
                        icon = Icons.Rounded.Bluetooth,
                        accent = accent,
                        cornerRadiusDp = theme.tileCornerRadiusDp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repository.deviceControlEngine.openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
                            onDismiss()
                        }
                    )
                    ShadeConnectivityTile(
                        title = "Hotspot",
                        subtitle = "Share Internet",
                        active = false,
                        icon = Icons.Rounded.WifiTethering,
                        accent = Color(0xFFFFB300),
                        cornerRadiusDp = theme.tileCornerRadiusDp,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            repository.deviceControlEngine.openSettingsIntent("android.settings.TETHER_SETTINGS", "Hotspot", Settings.ACTION_WIRELESS_SETTINGS)
                            onDismiss()
                        }
                    )
                }
            }

            // 4. Premium Music & Earbud Control Card
            MusicAndEarbudDeck(
                telemetry = telemetry,
                accent = accent,
                secondary = secondary,
                cornerRadiusDp = theme.tileCornerRadiusDp,
                lowResourceMode = eco.isActive,
                onMediaKey = { key ->
                    repository.deviceControlEngine.dispatchMediaKey(key)
                    repository.refreshTelemetry()
                },
                onOpenEqualizer = {
                    statusBanner = repository.deviceControlEngine.openEqualizerPanel().message
                },
                onOpenAudioOutput = {
                    repository.deviceControlEngine.openSettingsIntent(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_BLUETOOTH_SETTINGS,
                        "Audio Output",
                        Settings.ACTION_BLUETOOTH_SETTINGS
                    )
                    onDismiss()
                },
                onOpenBluetooth = {
                    repository.deviceControlEngine.openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Earbuds & Bluetooth")
                    onDismiss()
                }
            )

            // 5. Flagship Capsule Sliders (Brightness + Media Volume + Sound Mode)
            if (theme.showAudioSlidersInOverlay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlagshipCapsuleSlider(
                        label = "Brightness",
                        valueText = "${telemetry.brightnessPercent}%",
                        progress = (telemetry.brightnessPercent / 100f).coerceIn(0.05f, 1f),
                        icon = Icons.Rounded.Brightness6,
                        accent = Color(0xFFFFB300),
                        modifier = Modifier.weight(1f),
                        onProgressChange = { frac ->
                            val pct = (frac * 100f).roundToInt().coerceIn(5, 100)
                            val res = repository.deviceControlEngine.setScreenBrightnessPercent(pct)
                            if (!res.handled) statusBanner = res.message
                            repository.refreshTelemetry()
                        }
                    )
                    FlagshipCapsuleSlider(
                        label = "Media",
                        valueText = "${telemetry.mediaVolume}/${telemetry.mediaMax}",
                        progress = (telemetry.mediaVolume.toFloat() / telemetry.mediaMax.coerceAtLeast(1)).coerceIn(0f, 1f),
                        icon = Icons.Rounded.VolumeUp,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onProgressChange = { frac ->
                            val vol = (frac * telemetry.mediaMax).roundToInt().coerceIn(0, telemetry.mediaMax)
                            repository.deviceControlEngine.setStreamVolume(AudioManager.STREAM_MUSIC, vol)
                            repository.refreshTelemetry()
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = telemetry.ringerMode == AudioManager.RINGER_MODE_NORMAL,
                        onClick = {
                            statusBanner = repository.deviceControlEngine.setRingerMode(AudioManager.RINGER_MODE_NORMAL).message
                            repository.refreshTelemetry()
                        },
                        label = { Text("Ring") }
                    )
                    FilterChip(
                        selected = telemetry.ringerMode == AudioManager.RINGER_MODE_VIBRATE,
                        onClick = {
                            statusBanner = repository.deviceControlEngine.setRingerMode(AudioManager.RINGER_MODE_VIBRATE).message
                            repository.refreshTelemetry()
                        },
                        label = { Text("Vibrate") }
                    )
                    FilterChip(
                        selected = telemetry.ringerMode == AudioManager.RINGER_MODE_SILENT,
                        onClick = {
                            statusBanner = repository.deviceControlEngine.setRingerMode(AudioManager.RINGER_MODE_SILENT).message
                            repository.refreshTelemetry()
                        },
                        label = { Text("Silent") }
                    )
                    FilterChip(
                        selected = eco.isActive,
                        onClick = { repository.toggleManualResourceMode() },
                        leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (eco.isActive) "Eco On" else "Eco") }
                    )
                }
            }

            // 6. All Enabled Basic & Custom Tiles
            val tiles = config.tiles.filter { it.enabled }.sortedBy { it.position }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 4
            ) {
                tiles.forEach { tile ->
                    val tileColor = SonicIconMapper.parseHexColor(tile.colorHex, accent)
                    val isActive = isTileActive(tile, telemetry, eco.isActive)
                    Surface(
                        shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp),
                        color = if (isActive) tileColor.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth(0.232f)
                            .clip(RoundedCornerShape(theme.tileCornerRadiusDp.dp))
                            .border(
                                width = if (isActive) 1.dp else 0.dp,
                                color = if (isActive) tileColor.copy(alpha = 0.7f) else Color.Transparent,
                                shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp)
                            )
                            .combinedClickable(
                                onClick = {
                                    val outcome = repository.deviceControlEngine.executeTileAction(
                                        tile = tile,
                                        longPress = false,
                                        onToggleResourceMode = { repository.toggleManualResourceMode() },
                                        onDismissNotifications = {
                                            SonicNotificationListenerService.current()?.dismissEligible(config.filteredNotificationPackages)
                                        },
                                        onOpenNotificationsTab = onOpenCustomizer
                                    )
                                    statusBanner = outcome.message
                                    repository.refreshTelemetry()
                                },
                                onLongClick = {
                                    if (tile.longPressActionType != null) {
                                        val outcome = repository.deviceControlEngine.executeTileAction(
                                            tile = tile,
                                            longPress = true,
                                            onToggleResourceMode = { repository.toggleManualResourceMode() }
                                        )
                                        statusBanner = outcome.message
                                        repository.refreshTelemetry()
                                    }
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) tileColor else tileColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = SonicIconMapper.iconFor(tile.iconKey),
                                    contentDescription = tile.title,
                                    tint = if (isActive) Color(0xFF06111C) else tileColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Bottom Close Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                )
            }
        }
    }
}

@Composable
fun MusicAndEarbudDeck(
    telemetry: DeviceTelemetry,
    accent: Color,
    secondary: Color,
    cornerRadiusDp: Int,
    lowResourceMode: Boolean,
    onMediaKey: (Int) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenBluetooth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(cornerRadiusDp.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (lowResourceMode) {
                        Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                accent.copy(alpha = 0.16f),
                                secondary.copy(alpha = 0.12f),
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Track + Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Now Playing",
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = telemetry.mediaTitle.ifBlank {
                                    if (telemetry.isMediaPlaying) "Audio Playing" else "Music Control"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(telemetry.mediaArtist, telemetry.mediaAppName)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { "Tap play or open Spotify / YT Music" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                        }
                        Surface(
                            onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (telemetry.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = Color(0xFF06111C)
                                )
                            }
                        }
                        IconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                        }
                    }
                }

                // Connected Earbuds / Audio Output Strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenBluetooth)
                        ) {
                            Icon(
                                imageVector = if (telemetry.isEarbudConnected) Icons.Rounded.Headphones else Icons.Rounded.Speaker,
                                contentDescription = "Audio output device",
                                tint = if (telemetry.isEarbudConnected) MaterialTheme.colorScheme.tertiary else accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = telemetry.audioOutputSummary,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = telemetry.earbudCodecOrSampleRate.ifBlank { telemetry.audioOutputType },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (telemetry.isEarbudConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = onOpenEqualizer,
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Equalizer, contentDescription = "Equalizer", tint = accent, modifier = Modifier.size(15.dp))
                                    Text("EQ", style = MaterialTheme.typography.labelSmall, color = accent)
                                }
                            }
                            Surface(
                                onClick = onOpenAudioOutput,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Output",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlagshipCapsuleSlider(
    label: String,
    valueText: String,
    progress: Float,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onProgressChange: (Float) -> Unit
) {
    var localProgress by remember(progress) { mutableFloatStateOf(progress) }

    BoxWithConstraints(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    localProgress = frac
                    onProgressChange(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    localProgress = frac
                    onProgressChange(frac)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(localProgress.coerceIn(0.04f, 1f))
                .background(accent.copy(alpha = 0.28f))
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Text(valueText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ShadeConnectivityTile(
    title: String,
    subtitle: String,
    active: Boolean,
    icon: ImageVector,
    accent: Color,
    cornerRadiusDp: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = if (active) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.border(
            width = if (active) 1.2.dp else 0.dp,
            color = if (active) accent.copy(alpha = 0.65f) else Color.Transparent,
            shape = RoundedCornerShape(cornerRadiusDp.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (active) Color(0xFF06111C) else accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun isTileActive(tile: ControlTileConfig, t: DeviceTelemetry, ecoActive: Boolean): Boolean =
    when (tile.actionType) {
        TileActionType.TOGGLE_FLASHLIGHT -> t.isTorchOn
        TileActionType.OPEN_WIFI_PANEL, TileActionType.OPEN_INTERNET_PANEL -> t.isWifiConnected
        TileActionType.OPEN_BLUETOOTH_SETTINGS -> t.isBluetoothEnabled
        TileActionType.TOGGLE_ROTATION -> t.isAutoRotateEnabled
        TileActionType.OPEN_DND -> t.dndEnabled
        TileActionType.OPEN_BATTERY_SAVER -> t.isPowerSaveMode
        TileActionType.OPEN_LOCATION -> t.isLocationEnabled
        TileActionType.OPEN_NFC -> t.isNfcEnabled
        TileActionType.OPEN_DARK_MODE -> t.isDarkModeSystem
        TileActionType.TOGGLE_RESOURCE_MODE -> ecoActive
        else -> false
    }
