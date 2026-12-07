package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.media.AudioManager
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DeviceTelemetry
import com.example.model.SonicWidgetConfig
import com.example.model.SonicWidgetType
import com.example.model.WidgetShape
import com.example.ui.SonicViewModel
import com.example.ui.components.SonicIconMapper
import com.example.ui.theme.SonicFontOption
import com.example.widget.SonicControlAppWidgetProvider
import com.example.widget.SonicSystemAppWidgetProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val presets by viewModel.widgetPresets.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val notifications by viewModel.activeNotifications.collectAsState()

    var editingWidget by remember { mutableStateOf<SonicWidgetConfig?>(null) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }
    var arrangeMode by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("widgets_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "One UI Widget Engine",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any widget to interact or edit • Arrange & pin to home screen",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { arrangeMode = !arrangeMode },
                        modifier = Modifier.testTag("arrange_widgets_button")
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Toggle widget arrangement controls",
                            tint = if (arrangeMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(
                        onClick = { showAddWidgetDialog = true },
                        modifier = Modifier.testTag("add_widget_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add new widget")
                    }
                }
            }
        }

        if (presets.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Saved Widget Presets", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    viewModel.repository.addWidget(
                                        preset.copy(id = "w_${System.currentTimeMillis()}")
                                    )
                                    viewModel.showMessage("Added widget from preset '${preset.presetName}'")
                                },
                                label = { Text(preset.presetName) }
                            )
                        }
                    }
                }
            }
        }

        // Interactive Widget Grid
        item {
            val sortedWidgets = config.widgets.sortedBy { it.position }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2
            ) {
                sortedWidgets.forEach { widget ->
                    SonicWidgetCard(
                        widget = widget,
                        telemetry = telemetry,
                        notificationCount = notifications.size,
                        arrangeMode = arrangeMode,
                        modifier = Modifier.fillMaxWidth(if (widget.colSpan >= 2) 1f else 0.485f),
                        onClick = {
                            if (arrangeMode) {
                                editingWidget = widget
                            } else {
                                handleWidgetTap(viewModel, widget)
                            }
                        },
                        onEdit = { editingWidget = widget },
                        onDuplicate = { viewModel.repository.duplicateWidget(widget) },
                        onMoveUp = { viewModel.repository.moveWidget(widget.id, -1) },
                        onMoveDown = { viewModel.repository.moveWidget(widget.id, 1) },
                        onDelete = { viewModel.repository.removeWidget(widget.id) },
                        onVolumeChange = { viewModel.setStreamVolume(AudioManager.STREAM_MUSIC, it) },
                        onBrightnessChange = { viewModel.setBrightness(it) },
                        onMediaKey = { viewModel.dispatchMediaKey(it) }
                    )
                }
            }
        }

        // Home-Screen AppWidget Pinning Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Android Home-Screen Widgets", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Add native SONIC AppWidgets to your device launcher (supported on Android 8.0+ launchers).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val mgr = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, SonicControlAppWidgetProvider::class.java)
                                val ok = mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(provider, null, null)
                                viewModel.showMessage(
                                    if (ok) "Launcher widget pin requested" else "Long-press your home screen -> Widgets -> SONIC"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin Hub Widget")
                        }
                        FilledTonalButton(
                            onClick = {
                                val mgr = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, SonicSystemAppWidgetProvider::class.java)
                                val ok = mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(provider, null, null)
                                viewModel.showMessage(
                                    if (ok) "System Pulse pin requested" else "Long-press your home screen -> Widgets -> SONIC"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin Pulse")
                        }
                    }
                }
            }
        }
    }

    editingWidget?.let { target ->
        WidgetEditorDialog(
            widget = target,
            installedApps = installedApps,
            onDismiss = { editingWidget = null },
            onSave = { updated ->
                viewModel.repository.updateWidget(updated)
                editingWidget = null
                viewModel.showMessage("Widget updated")
            },
            onSavePreset = { preset, name ->
                viewModel.repository.saveWidgetAsPreset(preset, name)
                viewModel.showMessage("Saved widget preset")
            }
        )
    }

    if (showAddWidgetDialog) {
        AddWidgetPickerDialog(
            onDismiss = { showAddWidgetDialog = false },
            onSelectType = { type ->
                val newWidget = SonicWidgetConfig(
                    id = "w_${System.currentTimeMillis()}",
                    type = type,
                    title = type.label,
                    colSpan = if (type in setOf(SonicWidgetType.MUSIC, SonicWidgetType.CLOCK_DIGITAL, SonicWidgetType.NOTIFICATION_SUMMARY)) 2 else 1,
                    iconKey = defaultIconForWidget(type)
                )
                viewModel.repository.addWidget(newWidget)
                showAddWidgetDialog = false
                editingWidget = newWidget
            }
        )
    }
}

@Composable
private fun SonicWidgetCard(
    widget: SonicWidgetConfig,
    telemetry: DeviceTelemetry,
    notificationCount: Int,
    arrangeMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onMediaKey: (Int) -> Unit
) {
    val bgColor = SonicIconMapper.parseHexColor(widget.bgColorHex, MaterialTheme.colorScheme.surfaceVariant)
    val accent = SonicIconMapper.parseHexColor(widget.accentColorHex, MaterialTheme.colorScheme.primary)
    val isLightBg = (bgColor.red * 0.299f + bgColor.green * 0.587f + bgColor.blue * 0.114f) > 0.65f
    val fgColor = if (isLightBg) Color(0xFF0E172A) else Color(0xFFF5F8FF)
    val subColor = if (isLightBg) Color(0xFF475569) else Color(0xFF9FB0CE)
    val fontFamily = SonicFontOption.fromId(widget.fontId).toFontFamily()

    val cardShape = when (widget.shape) {
        WidgetShape.ROUNDED -> RoundedCornerShape(widget.cornerRadiusDp.dp)
        WidgetShape.PILL -> RoundedCornerShape(50)
        WidgetShape.CUT_CORNER -> CutCornerShape(widget.cornerRadiusDp.dp)
        WidgetShape.SOFT_CARD -> RoundedCornerShape((widget.cornerRadiusDp / 2).dp)
    }

    Surface(
        modifier = modifier
            .height(widget.heightDp.dp)
            .alpha(widget.alpha)
            .border(1.dp, accent.copy(alpha = 0.45f), cardShape)
            .clickable(onClick = onClick)
            .testTag("widget_card_${widget.id}"),
        shape = cardShape,
        color = bgColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(widget.spacingDp.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = SonicIconMapper.iconFor(widget.iconKey),
                        contentDescription = widget.title,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.title,
                        color = fgColor,
                        fontFamily = fontFamily,
                        fontSize = widget.textSizeSp.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (arrangeMode) {
                    Row {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = fgColor, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = fgColor, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = onDuplicate, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", tint = accent, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF5252), modifier = Modifier.size(15.dp))
                        }
                    }
                } else {
                    IconButton(onClick = onEdit, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Customize widget", tint = subColor, modifier = Modifier.size(15.dp))
                    }
                }
            }

            WidgetDynamicBody(
                widget = widget,
                telemetry = telemetry,
                notificationCount = notificationCount,
                fgColor = fgColor,
                subColor = subColor,
                accent = accent,
                onVolumeChange = onVolumeChange,
                onBrightnessChange = onBrightnessChange,
                onMediaKey = onMediaKey
            )
        }
    }
}

@Composable
private fun WidgetDynamicBody(
    widget: SonicWidgetConfig,
    telemetry: DeviceTelemetry,
    notificationCount: Int,
    fgColor: Color,
    subColor: Color,
    accent: Color,
    onVolumeChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onMediaKey: (Int) -> Unit
) {
    when (widget.type) {
        SonicWidgetType.CLOCK_ANALOG -> {
            val cal = Calendar.getInstance()
            val hour = cal.get(Calendar.HOUR)
            val minute = cal.get(Calendar.MINUTE)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = accent.copy(alpha = 0.25f), radius = r, style = Stroke(width = 3f))
                    val minAngle = ((minute / 60f) * 2f * PI - PI / 2f).toFloat()
                    val hrAngle = (((hour + minute / 60f) / 12f) * 2f * PI - PI / 2f).toFloat()
                    drawLine(
                        color = fgColor,
                        start = center,
                        end = Offset(center.x + cos(hrAngle) * r * 0.55f, center.y + sin(hrAngle) * r * 0.55f),
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = accent,
                        start = center,
                        end = Offset(center.x + cos(minAngle) * r * 0.8f, center.y + sin(minAngle) * r * 0.8f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        SonicWidgetType.CLOCK_DIGITAL -> {
            val now = Date()
            val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
            val dateStr = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now)
            Column {
                Text(timeStr, color = fgColor, fontSize = (widget.textSizeSp + 10).sp, fontWeight = FontWeight.Bold)
                Text(dateStr, color = subColor, fontSize = (widget.textSizeSp - 2).sp)
            }
        }
        SonicWidgetType.BATTERY -> {
            Column {
                Text("${telemetry.batteryPercent}%", color = accent, fontSize = (widget.textSizeSp + 8).sp, fontWeight = FontWeight.Bold)
                Text("${telemetry.chargingSource} • ${telemetry.batteryTempCelsius}°C", color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.BATTERY_HEALTH -> {
            Column {
                Text(telemetry.batteryHealthLabel, color = accent, fontSize = (widget.textSizeSp + 4).sp, fontWeight = FontWeight.Bold)
                Text("${telemetry.batteryTempCelsius}°C • ${telemetry.batteryVoltageMv}mV", color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.WEATHER -> {
            Column {
                Text("${telemetry.batteryTempCelsius}°C Device", color = fgColor, fontSize = (widget.textSizeSp + 2).sp, fontWeight = FontWeight.Bold)
                Text(if (telemetry.isPowerSaveMode) "Eco Thermal Saver" else "Normal Thermal", color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.CALENDAR -> {
            val day = SimpleDateFormat("EEE d", Locale.getDefault()).format(Date())
            val month = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
            Column {
                Text(day, color = accent, fontSize = (widget.textSizeSp + 6).sp, fontWeight = FontWeight.Bold)
                Text(month, color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.MUSIC -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (telemetry.isMediaPlaying) "Playing" else "Media Ready", color = fgColor, fontWeight = FontWeight.SemiBold)
                    Text(telemetry.audioOutputSummary, color = subColor, fontSize = 12.sp, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalIconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }, modifier = Modifier.size(34.dp)) {
                        Icon(if (telemetry.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        SonicWidgetType.VOLUME -> {
            Column {
                Text("${telemetry.mediaVolume}/${telemetry.mediaMax}", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Slider(
                    value = telemetry.mediaVolume.toFloat(),
                    onValueChange = { onVolumeChange(it.roundToInt()) },
                    valueRange = 0f..telemetry.mediaMax.coerceAtLeast(1).toFloat()
                )
            }
        }
        SonicWidgetType.BRIGHTNESS -> {
            Column {
                Text("${telemetry.brightnessPercent}%", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Slider(
                    value = telemetry.brightnessPercent.toFloat(),
                    onValueChange = { onBrightnessChange(it.roundToInt()) },
                    valueRange = 5f..100f
                )
            }
        }
        SonicWidgetType.WIFI_STATUS -> {
            Column {
                Text(if (telemetry.isWifiConnected) "Connected" else "Idle", color = accent, fontWeight = FontWeight.Bold)
                Text(telemetry.wifiSsidOrStatus, color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.BLUETOOTH_STATUS -> {
            Column {
                Text(if (telemetry.isBluetoothEnabled) "Enabled" else "Off", color = accent, fontWeight = FontWeight.Bold)
                Text(telemetry.bluetoothDeviceSummary, color = subColor, fontSize = 12.sp, maxLines = 1)
            }
        }
        SonicWidgetType.NETWORK_INFO -> {
            Column {
                Text(telemetry.networkTypeLabel, color = fgColor, fontWeight = FontWeight.Bold)
                Text(telemetry.wifiSsidOrStatus, color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.APP_SHORTCUT, SonicWidgetType.CUSTOM_TILE -> {
            val targetLabel = when {
                widget.shortcutUrl.isNotBlank() -> widget.shortcutUrl.removePrefix("https://").take(22)
                widget.shortcutPackage.isNotBlank() -> widget.shortcutPackage.substringAfterLast('.')
                else -> "Tap Edit to link"
            }
            Text(targetLabel, color = subColor, fontSize = 12.sp, maxLines = 2)
        }
        SonicWidgetType.NOTIFICATION_SUMMARY -> {
            Column {
                Text("$notificationCount Active Alerts", color = accent, fontWeight = FontWeight.Bold)
                Text("Private on-device Notification Hub", color = subColor, fontSize = 12.sp)
            }
        }
        SonicWidgetType.SYSTEM_INFO -> {
            val freeGb = telemetry.availableStorageBytes / (1024f * 1024f * 1024f)
            Column {
                Text("${telemetry.systemAvailRamMb} MB RAM", color = accent, fontWeight = FontWeight.Bold)
                Text(String.format(Locale.US, "%.1f GB Storage Free", freeGb), color = subColor, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWidgetPickerDialog(
    onDismiss: () -> Unit,
    onSelectType: (SonicWidgetType) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add One UI Widget") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SonicWidgetType.entries.forEach { type ->
                    FilterChip(
                        selected = false,
                        onClick = { onSelectType(type) },
                        label = { Text(type.label) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun handleWidgetTap(viewModel: SonicViewModel, widget: SonicWidgetConfig) {
    when (widget.type) {
        SonicWidgetType.WIFI_STATUS, SonicWidgetType.NETWORK_INFO ->
            viewModel.repository.deviceControlEngine.openSettingsIntent(android.provider.Settings.ACTION_WIFI_SETTINGS, "Wi-Fi")
        SonicWidgetType.BLUETOOTH_STATUS ->
            viewModel.repository.deviceControlEngine.openSettingsIntent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
        SonicWidgetType.BATTERY, SonicWidgetType.BATTERY_HEALTH ->
            viewModel.repository.deviceControlEngine.openSettingsIntent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery")
        SonicWidgetType.APP_SHORTCUT, SonicWidgetType.CUSTOM_TILE -> {
            if (widget.shortcutUrl.isNotBlank()) {
                val res = viewModel.repository.deviceControlEngine.openUrl(widget.shortcutUrl)
                viewModel.showMessage(res.message)
            } else if (widget.shortcutPackage.isNotBlank()) {
                val res = viewModel.repository.deviceControlEngine.launchApp(widget.shortcutPackage)
                viewModel.showMessage(res.message)
            } else {
                viewModel.showMessage("Tap the pencil icon to assign an app or website")
            }
        }
        else -> viewModel.repository.refreshTelemetry()
    }
}

private fun defaultIconForWidget(type: SonicWidgetType): String = when (type) {
    SonicWidgetType.CLOCK_ANALOG, SonicWidgetType.CLOCK_DIGITAL -> "clock"
    SonicWidgetType.BATTERY, SonicWidgetType.BATTERY_HEALTH -> "battery"
    SonicWidgetType.WEATHER -> "bolt"
    SonicWidgetType.CALENDAR -> "calendar"
    SonicWidgetType.MUSIC -> "music"
    SonicWidgetType.VOLUME -> "volume"
    SonicWidgetType.BRIGHTNESS -> "brightness"
    SonicWidgetType.WIFI_STATUS, SonicWidgetType.NETWORK_INFO -> "wifi"
    SonicWidgetType.BLUETOOTH_STATUS -> "bluetooth"
    SonicWidgetType.APP_SHORTCUT -> "apps"
    SonicWidgetType.NOTIFICATION_SUMMARY -> "notifications"
    SonicWidgetType.CUSTOM_TILE -> "tune"
    SonicWidgetType.SYSTEM_INFO -> "memory"
}
