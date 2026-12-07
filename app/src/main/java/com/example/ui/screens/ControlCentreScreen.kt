package com.example.ui.screens

import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.ControlTileConfig
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.model.SonicNotificationItem
import com.example.model.TileActionType
import com.example.model.TileCategory
import com.example.model.TileSize
import com.example.ui.SonicViewModel
import com.example.ui.components.FlagshipCapsuleSlider
import com.example.ui.components.MusicAndEarbudDeck
import com.example.ui.components.SonicControlCentreShade
import com.example.ui.components.SonicIconMapper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ControlCentreScreen(
    viewModel: SonicViewModel,
    onNavigateToPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config by viewModel.config.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val eco by viewModel.resourceModeState.collectAsState()
    val overlayActive by viewModel.overlayActive.collectAsState()
    val notifications by viewModel.activeNotifications.collectAsState()
    val notifHistory by viewModel.notificationHistory.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val permissions by viewModel.permissionStatuses.collectAsState()
    val savedThemes by viewModel.savedThemes.collectAsState()

    var selectedCategory by remember { mutableStateOf<TileCategory?>(null) }
    var isEditingTiles by remember { mutableStateOf(false) }
    var showAddTileDialog by remember { mutableStateOf(false) }
    var showNotifHistory by remember { mutableStateOf(false) }
    var expandedAudioSliders by remember { mutableStateOf(false) }
    var showFullShadePreview by remember { mutableStateOf(false) }
    var editingTile by remember { mutableStateOf<ControlTileConfig?>(null) }

    BackHandler(enabled = showFullShadePreview) {
        showFullShadePreview = false
    }

    val theme = config.theme
    val accent = SonicIconMapper.parseHexColor(theme.accentHex)
    val secondary = SonicIconMapper.parseHexColor(theme.secondaryHex, Color(0xFF2979FF))
    val notifListenerGranted = permissions.firstOrNull { it.id == "notification_listener" }?.isGranted == true
    val timeText = remember(telemetry.batteryPercent) {
        SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date())
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("control_centre_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Header Banner
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (!eco.isActive) {
                        Image(
                            painter = painterResource(id = R.drawable.img_sonic_banner),
                            contentDescription = "SONIC Control Centre Banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.35f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SONIC",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (eco.isActive) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (eco.isActive) Icons.Rounded.Bolt else Icons.Rounded.BatteryChargingFull,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (eco.isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (eco.isActive) "ECO ACTIVE" else "${telemetry.batteryPercent}%",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        // Primary Universal Control Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.toggleOverlayService() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("toggle_overlay_button"),
                                colors = if (overlayActive) {
                                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = Color.Black)
                                } else {
                                    ButtonDefaults.buttonColors()
                                }
                            ) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (overlayActive) "Swipe Shade On" else "Enable Swipe Shade")
                            }

                            FilledTonalButton(
                                onClick = { viewModel.toggleResourceModeManual() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("toggle_eco_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (eco.isActive) "Exit Eco" else "Eco Mode")
                            }
                        }

                        FilledTonalButton(
                            onClick = { showFullShadePreview = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_shade_preview_button")
                        ) {
                            Text("Open Flagship Control Centre Shade")
                        }

                        if (overlayActive) {
                            OutlinedButton(
                                onClick = { viewModel.openOverlayPanelNow() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pull Down Over Supported Apps Now")
                            }
                        }
                    }
                }
            }
        }

        // 1b. Quick Phone-Like Theme Switcher Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedThemes.forEach { preset ->
                    val dot = SonicIconMapper.parseHexColor(preset.accentHex)
                    val selected = preset.id == theme.id
                    Surface(
                        onClick = {
                            viewModel.repository.applyTheme(preset)
                            viewModel.showMessage("Applied '${preset.name}'")
                        },
                        shape = CircleShape,
                        color = if (selected) dot.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.border(
                            width = if (selected) 1.5.dp else 0.dp,
                            color = if (selected) dot else Color.Transparent,
                            shape = CircleShape
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dot)
                            )
                            Text(preset.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Modular Quick Control Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick Control Tiles",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { isEditingTiles = !isEditingTiles },
                        modifier = Modifier.testTag("edit_tiles_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Customize tile order and visibility",
                            tint = if (isEditingTiles) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { showAddTileDialog = true },
                        modifier = Modifier.testTag("add_tile_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add custom shortcut tile")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") }
                )
                TileCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        item {
            val filteredTiles = config.tiles
                .filter { (isEditingTiles || it.enabled) && (selectedCategory == null || it.category == selectedCategory) }
                .sortedBy { it.position }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                filteredTiles.forEach { tile ->
                    val isWide = tile.size != TileSize.COMPACT_1X1
                    val isActiveState = resolveRealTileActiveState(tile, telemetry, eco.isActive)
                    val tileAccent = SonicIconMapper.parseHexColor(tile.colorHex, MaterialTheme.colorScheme.primary)
                    val liveSubtitle = resolveRealTileSubtitle(tile, telemetry, eco.isActive)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth(if (isWide) 1f else 0.485f)
                            .clip(RoundedCornerShape(theme.tileCornerRadiusDp.dp))
                            .combinedClickable(
                                onClick = {
                                    if (!isEditingTiles) {
                                        viewModel.executeTile(tile, longPress = false)
                                    } else {
                                        viewModel.repository.updateTile(tile.copy(enabled = !tile.enabled))
                                    }
                                },
                                onLongClick = {
                                    if (tile.longPressActionType != null) {
                                        viewModel.executeTile(tile, longPress = true)
                                    } else {
                                        isEditingTiles = true
                                    }
                                }
                            )
                            .border(
                                width = if (isActiveState) 1.5.dp else 1.dp,
                                color = if (isActiveState) tileAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp)
                            )
                            .testTag("tile_${tile.id}"),
                        color = if (isActiveState) {
                            tileAccent.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActiveState) tileAccent else tileAccent.copy(alpha = 0.16f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = SonicIconMapper.iconFor(tile.iconKey),
                                        contentDescription = tile.title,
                                        tint = if (isActiveState) Color(0xFF06111C) else tileAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isEditingTiles) {
                                    Row {
                                        IconButton(
                                            onClick = { editingTile = tile },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = "Customize tile", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.repository.moveTile(tile.id, -1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move tile up", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.repository.moveTile(tile.id, 1) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move tile down", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.repository.removeTile(tile.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Remove tile", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isEditingTiles) {
                                    if (tile.enabled) "Visible • Tap to hide" else "Hidden • Tap to show"
                                } else liveSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Premium Music, Earbud & Audio/Display Engine
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MusicAndEarbudDeck(
                    telemetry = telemetry,
                    accent = accent,
                    secondary = secondary,
                    cornerRadiusDp = theme.tileCornerRadiusDp,
                    lowResourceMode = eco.isActive,
                    onMediaKey = { viewModel.dispatchMediaKey(it) },
                    onOpenEqualizer = {
                        viewModel.showMessage(viewModel.repository.deviceControlEngine.openEqualizerPanel().message)
                    },
                    onOpenAudioOutput = {
                        viewModel.repository.deviceControlEngine.openSettingsIntent(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_BLUETOOTH_SETTINGS,
                            "Audio Output",
                            Settings.ACTION_BLUETOOTH_SETTINGS
                        )
                    },
                    onOpenBluetooth = {
                        viewModel.repository.deviceControlEngine.openSettingsIntent(
                            Settings.ACTION_BLUETOOTH_SETTINGS,
                            "Earbuds & Bluetooth"
                        )
                    }
                )

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Display & Volume Mixers", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { expandedAudioSliders = !expandedAudioSliders }) {
                                Text(if (expandedAudioSliders) "Compact" else "All Sliders")
                            }
                        }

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
                                    viewModel.setBrightness((frac * 100f).roundToInt().coerceIn(5, 100))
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
                                    viewModel.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (frac * telemetry.mediaMax).roundToInt().coerceIn(0, telemetry.mediaMax)
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = telemetry.ringerMode == AudioManager.RINGER_MODE_NORMAL,
                                onClick = { viewModel.setRingerMode(AudioManager.RINGER_MODE_NORMAL) },
                                label = { Text("Ring") }
                            )
                            FilterChip(
                                selected = telemetry.ringerMode == AudioManager.RINGER_MODE_VIBRATE,
                                onClick = { viewModel.setRingerMode(AudioManager.RINGER_MODE_VIBRATE) },
                                label = { Text("Vibrate") }
                            )
                            FilterChip(
                                selected = telemetry.ringerMode == AudioManager.RINGER_MODE_SILENT,
                                onClick = { viewModel.setRingerMode(AudioManager.RINGER_MODE_SILENT) },
                                label = { Text("Silent") }
                            )
                        }

                        if (expandedAudioSliders) {
                            AudioSliderRow(
                                label = "Ring (${telemetry.ringVolume}/${telemetry.ringMax})",
                                value = telemetry.ringVolume,
                                max = telemetry.ringMax,
                                onValueChange = { viewModel.setStreamVolume(AudioManager.STREAM_RING, it) }
                            )
                            AudioSliderRow(
                                label = "Notifications (${telemetry.notificationVolume}/${telemetry.notificationMax})",
                                value = telemetry.notificationVolume,
                                max = telemetry.notificationMax,
                                onValueChange = { viewModel.setStreamVolume(AudioManager.STREAM_NOTIFICATION, it) }
                            )
                            AudioSliderRow(
                                label = "Alarm (${telemetry.alarmVolume}/${telemetry.alarmMax})",
                                value = telemetry.alarmVolume,
                                max = telemetry.alarmMax,
                                onValueChange = { viewModel.setStreamVolume(AudioManager.STREAM_ALARM, it) }
                            )
                            AudioSliderRow(
                                label = "Call (${telemetry.callVolume}/${telemetry.callMax})",
                                value = telemetry.callVolume,
                                max = telemetry.callMax,
                                onValueChange = { viewModel.setStreamVolume(AudioManager.STREAM_VOICE_CALL, it) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Notification Hub Card
        item {
            NotificationHubCard(
                notifications = notifications,
                history = notifHistory,
                filteredPackages = config.filteredNotificationPackages,
                hasAccess = notifListenerGranted,
                showHistory = showNotifHistory,
                onToggleHistory = { showNotifHistory = !showNotifHistory },
                onGrantAccess = onNavigateToPermissions,
                onDismissAll = { viewModel.dismissEligibleNotifications() },
                onDismissOne = { viewModel.dismissNotification(it) },
                onTriggerAction = { key, idx -> viewModel.triggerNotificationAction(key, idx) },
                onTogglePackageFilter = { viewModel.repository.toggleNotificationPackageFilter(it) }
            )
        }
    }

    if (showAddTileDialog) {
        AddCustomTileDialog(
            installedApps = installedApps,
            onDismiss = { showAddTileDialog = false },
            onAddTile = { tile ->
                viewModel.repository.addCustomTile(tile)
                showAddTileDialog = false
                viewModel.showMessage("Added '${tile.title}' tile")
            }
        )
    }

    editingTile?.let { target ->
        TileEditorDialog(
            tile = target,
            installedApps = installedApps,
            onDismiss = { editingTile = null },
            onSave = { updated ->
                viewModel.repository.updateTile(updated)
                editingTile = null
                viewModel.showMessage("Updated '${updated.title}' tile")
            }
        )
    }

    if (showFullShadePreview) {
        Dialog(
            onDismissRequest = { showFullShadePreview = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            SonicControlCentreShade(
                repository = viewModel.repository,
                config = config,
                telemetry = telemetry,
                eco = eco,
                savedThemes = savedThemes,
                onDismiss = { showFullShadePreview = false },
                onOpenCustomizer = { showFullShadePreview = false }
            )
        }
    }
}

@Composable
private fun AudioSliderRow(
    label: String,
    value: Int,
    max: Int,
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (value == 0) Icons.Rounded.VolumeMute else Icons.Rounded.VolumeUp,
            contentDescription = label,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = value.toFloat(),
                onValueChange = { onValueChange(it.roundToInt()) },
                valueRange = 0f..max.coerceAtLeast(1).toFloat()
            )
        }
    }
}

@Composable
private fun NotificationHubCard(
    notifications: List<SonicNotificationItem>,
    history: List<SonicNotificationItem>,
    filteredPackages: Set<String>,
    hasAccess: Boolean,
    showHistory: Boolean,
    onToggleHistory: () -> Unit,
    onGrantAccess: () -> Unit,
    onDismissAll: () -> Unit,
    onDismissOne: (String) -> Unit,
    onTriggerAction: (String, Int) -> Unit,
    onTogglePackageFilter: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showHistory) "Notification History" else "Notification Hub",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Private on-device previews • ${notifications.size} active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onToggleHistory) {
                        Icon(Icons.Rounded.History, contentDescription = "Toggle notification history")
                    }
                    if (hasAccess && !showHistory && notifications.isNotEmpty()) {
                        IconButton(onClick = onDismissAll) {
                            Icon(Icons.Rounded.ClearAll, contentDescription = "Dismiss eligible notifications")
                        }
                    }
                }
            }

            if (!hasAccess) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grant Notification Access to preview, group, filter, and dismiss alerts.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = onGrantAccess) {
                            Text("Enable")
                        }
                    }
                }
            } else {
                val displayList = if (showHistory) history else notifications.filterNot { filteredPackages.contains(it.packageName) }
                if (displayList.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (showHistory) "No notification history recorded yet" else "All clear — no active notifications",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val grouped = displayList.groupBy { it.appName }
                    grouped.entries.take(8).forEach { (appName, items) ->
                        val pkg = items.first().packageName
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$appName (${items.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(
                                        onClick = { onTogglePackageFilter(pkg) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.FilterList, contentDescription = "Filter app notifications", modifier = Modifier.size(16.dp))
                                    }
                                }
                                items.take(3).forEach { n ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (n.isPriority) "★ ${n.title}" else n.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (n.text.isNotBlank()) {
                                                Text(
                                                    text = n.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (!showHistory && n.isClearable) {
                                            IconButton(onClick = { onDismissOne(n.key) }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss notification", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    if (!showHistory && n.actionTitles.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            n.actionTitles.take(2).forEachIndexed { idx, actionTitle ->
                                                AssistChip(
                                                    onClick = { onTriggerAction(n.key, idx) },
                                                    label = { Text(actionTitle, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomTileDialog(
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onAddTile: (ControlTileConfig) -> Unit
) {
    var mode by remember { mutableStateOf(0) } // 0 = URL, 1 = App, 2 = System Action
    var title by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("https://") }
    var selectedApp by remember { mutableStateOf(installedApps.firstOrNull()) }
    var selectedAction by remember { mutableStateOf(TileActionType.OPEN_HOTSPOT) }
    var selectedSize by remember { mutableStateOf(TileSize.COMPACT_1X1) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Custom Tile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Website") })
                    FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("App") })
                    FilterChip(selected = mode == 2, onClick = { mode = 2 }, label = { Text("System") })
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tile Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                when (mode) {
                    0 -> {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Website URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    1 -> {
                        Text("Select Installed App:", style = MaterialTheme.typography.labelLarge)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            installedApps.take(30).forEach { app ->
                                FilterChip(
                                    selected = selectedApp?.packageName == app.packageName,
                                    onClick = {
                                        selectedApp = app
                                        if (title.isBlank()) title = app.label.take(18)
                                    },
                                    label = { Text(app.label, maxLines = 1) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    else -> {
                        Text("System Action:", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                TileActionType.OPEN_HOTSPOT,
                                TileActionType.OPEN_SIM_SETTINGS,
                                TileActionType.SET_SILENT,
                                TileActionType.SET_VIBRATE,
                                TileActionType.OPEN_STORAGE,
                                TileActionType.DISMISS_NOTIFICATIONS
                            ).forEach { act ->
                                FilterChip(
                                    selected = selectedAction == act,
                                    onClick = {
                                        selectedAction = act
                                        if (title.isBlank()) title = act.label
                                    },
                                    label = { Text(act.label) }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TileSize.entries.forEach { sz ->
                        FilterChip(
                            selected = selectedSize == sz,
                            onClick = { selectedSize = sz },
                            label = { Text(sz.id) }
                        )
                    }
                }

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val finalTitle = title.trim().ifEmpty {
                    when (mode) {
                        0 -> "Web Shortcut"
                        1 -> selectedApp?.label ?: "App"
                        else -> selectedAction.label
                    }
                }.take(24)

                val action = when (mode) {
                    0 -> TileActionType.OPEN_URL
                    1 -> TileActionType.OPEN_APP
                    else -> selectedAction
                }
                val target = when (mode) {
                    0 -> urlInput.trim()
                    1 -> selectedApp?.packageName.orEmpty()
                    else -> ""
                }
                if (mode == 0 && !com.example.model.SonicConfigCodec.isSafeUrl(target)) {
                    errorMsg = "Enter a valid http:// or https:// URL"
                    return@Button
                }
                if (mode == 1 && target.isBlank()) {
                    errorMsg = "Please choose an application"
                    return@Button
                }

                onAddTile(
                    ControlTileConfig(
                        id = "custom_${System.currentTimeMillis()}",
                        title = finalTitle,
                        category = if (mode == 2) TileCategory.SYSTEM else TileCategory.SHORTCUT,
                        iconKey = when (mode) {
                            0 -> "web"
                            1 -> "apps"
                            else -> "tune"
                        },
                        colorHex = "#00E5FF",
                        enabled = true,
                        size = selectedSize,
                        actionType = action,
                        actionTarget = target
                    )
                )
            }) {
                Text("Add Tile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun resolveRealTileActiveState(
    tile: ControlTileConfig,
    t: DeviceTelemetry,
    ecoActive: Boolean
): Boolean = when (tile.actionType) {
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
    TileActionType.CYCLE_RINGER -> t.ringerMode == AudioManager.RINGER_MODE_NORMAL
    else -> false
}

private fun resolveRealTileSubtitle(
    tile: ControlTileConfig,
    t: DeviceTelemetry,
    ecoActive: Boolean
): String = when (tile.actionType) {
    TileActionType.TOGGLE_FLASHLIGHT -> if (t.isTorchOn) "On" else "Off"
    TileActionType.OPEN_WIFI_PANEL, TileActionType.OPEN_INTERNET_PANEL -> t.wifiSsidOrStatus
    TileActionType.OPEN_BLUETOOTH_SETTINGS -> t.bluetoothDeviceSummary
    TileActionType.TOGGLE_ROTATION -> if (t.isAutoRotateEnabled) "Auto" else "Locked"
    TileActionType.OPEN_DND -> if (t.dndEnabled) "Focus On" else "Off"
    TileActionType.OPEN_BATTERY_SAVER -> if (t.isPowerSaveMode) "Saving" else "Standard"
    TileActionType.OPEN_LOCATION -> if (t.isLocationEnabled) "GPS On" else "Off"
    TileActionType.OPEN_NFC -> if (!t.isNfcSupported) "No NFC" else if (t.isNfcEnabled) "Ready" else "Off"
    TileActionType.TOGGLE_RESOURCE_MODE -> if (ecoActive) "Active" else "Standby"
    TileActionType.CYCLE_RINGER -> when (t.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> "Silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
        else -> "Normal"
    }
    TileActionType.OPEN_STORAGE -> {
        val gb = t.availableStorageBytes / (1024f * 1024f * 1024f)
        String.format(Locale.US, "%.1f GB free", gb)
    }
    TileActionType.OPEN_AUDIO_OUTPUT -> t.audioOutputSummary
    TileActionType.OPEN_URL -> tile.actionTarget.removePrefix("https://").removePrefix("http://").take(22)
    TileActionType.OPEN_APP -> "Launch App"
    else -> tile.subtitle.ifEmpty { tile.category.label }
}
