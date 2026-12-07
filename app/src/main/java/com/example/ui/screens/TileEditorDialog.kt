package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.ControlTileConfig
import com.example.model.InstalledAppInfo
import com.example.model.SonicConfigCodec
import com.example.model.TileActionType
import com.example.model.TileCategory
import com.example.model.TileSize
import com.example.ui.components.SonicIconMapper

private val TILE_COLORS = listOf(
    "#00E5FF", "#2979FF", "#00E676", "#FFB300", "#FF5252", "#7C4DFF", "#FF4081", "#26C6DA"
)

@Composable
fun TileEditorDialog(
    tile: ControlTileConfig,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (ControlTileConfig) -> Unit
) {
    var title by remember { mutableStateOf(tile.title) }
    var subtitle by remember { mutableStateOf(tile.subtitle) }
    var colorHex by remember { mutableStateOf(tile.colorHex) }
    var iconKey by remember { mutableStateOf(tile.iconKey) }
    var size by remember { mutableStateOf(tile.size) }
    var category by remember { mutableStateOf(tile.category) }
    var actionType by remember { mutableStateOf(tile.actionType) }
    var longPressAction by remember { mutableStateOf(tile.longPressActionType) }
    var actionTarget by remember { mutableStateOf(tile.actionTarget) }
    var enabled by remember { mutableStateOf(tile.enabled) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize '${tile.title}'") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tile Visible in Control Centre", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Custom Subtitle (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tile Size", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TileSize.entries.forEach { sz ->
                        FilterChip(
                            selected = size == sz,
                            onClick = { size = sz },
                            label = { Text(sz.label) }
                        )
                    }
                }

                Text("Tile Colour", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TILE_COLORS.forEach { hex ->
                        val c = SonicIconMapper.parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    if (colorHex.equals(hex, true)) 2.5.dp else 1.dp,
                                    Color.White,
                                    CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text("Icon", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SonicIconMapper.allIconKeys.forEach { key ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = {
                                Icon(
                                    imageVector = SonicIconMapper.iconFor(key),
                                    contentDescription = key,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TileCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                Text("Tap Action", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TileActionType.entries.forEach { act ->
                        FilterChip(
                            selected = actionType == act,
                            onClick = { actionType = act },
                            label = { Text(act.label) }
                        )
                    }
                }

                if (actionType == TileActionType.OPEN_URL) {
                    OutlinedTextField(
                        value = actionTarget,
                        onValueChange = { actionTarget = it },
                        label = { Text("Website URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (actionType == TileActionType.OPEN_APP) {
                    Text("Target App", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        installedApps.take(20).forEach { app ->
                            FilterChip(
                                selected = actionTarget == app.packageName,
                                onClick = { actionTarget = app.packageName },
                                label = { Text(app.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Text("Long-Press Action (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = longPressAction == null,
                        onClick = { longPressAction = null },
                        label = { Text("Edit Mode") }
                    )
                    listOf(
                        TileActionType.OPEN_WIFI_PANEL,
                        TileActionType.OPEN_VOLUME_PANEL,
                        TileActionType.OPEN_SOUND_SETTINGS,
                        TileActionType.OPEN_SIM_SETTINGS,
                        TileActionType.OPEN_DISPLAY_SETTINGS,
                        TileActionType.OPEN_SYSTEM_SETTINGS
                    ).forEach { act ->
                        FilterChip(
                            selected = longPressAction == act,
                            onClick = { longPressAction = act },
                            label = { Text(act.label) }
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
                if (actionType == TileActionType.OPEN_URL && !SonicConfigCodec.isSafeUrl(actionTarget)) {
                    errorMsg = "URL must start with http:// or https://"
                    return@Button
                }
                onSave(
                    tile.copy(
                        title = title.trim().ifEmpty { tile.title }.take(24),
                        subtitle = subtitle.trim().take(30),
                        colorHex = colorHex,
                        iconKey = iconKey,
                        size = size,
                        category = category,
                        actionType = actionType,
                        actionTarget = actionTarget.trim(),
                        longPressActionType = longPressAction,
                        enabled = enabled
                    )
                )
            }) {
                Text("Save Tile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
