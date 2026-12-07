package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EdgeSide
import com.example.model.PanelLayoutStyle
import com.example.model.SonicConfigCodec
import com.example.ui.SonicViewModel
import com.example.ui.components.SonicIconMapper
import com.example.ui.theme.SonicFontOption
import com.example.ui.theme.SonicThemeMode
import kotlin.math.roundToInt

private val STUDIO_ACCENTS = listOf("#00E5FF", "#2979FF", "#00E676", "#FFB300", "#FF5252", "#7C4DFF", "#FF4081")

@Composable
fun ThemeStudioScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsState()
    val savedThemes by viewModel.savedThemes.collectAsState()
    val theme = config.theme

    var showSaveDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var customAccentInput by remember(theme.accentHex) { mutableStateOf(theme.accentHex) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(viewModel.repository.exportConfigJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.showMessage("Exported SONIC configuration JSON")
            }.onFailure {
                viewModel.showMessage("Export failed: ${it.localizedMessage}")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                viewModel.importConfig(json)
            }.onFailure {
                viewModel.showMessage("Could not read file: ${it.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_studio_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Customization Studio",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Live themes, fonts, floating controls, and validated JSON import/export — zero rebuild required.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Live Preview Card
        item {
            val previewAccent = SonicIconMapper.parseHexColor(theme.accentHex)
            Surface(
                shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(theme.panelOpacity)
                    .border(1.5.dp, previewAccent, RoundedCornerShape(theme.tileCornerRadiusDp.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Preview • ${theme.name}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = SonicThemeMode.fromId(theme.themeModeId).label,
                            style = MaterialTheme.typography.labelLarge,
                            color = previewAccent
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape((theme.tileCornerRadiusDp / 1.5f).dp),
                            color = previewAccent.copy(alpha = 0.22f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "Active Tile",
                                modifier = Modifier.padding(12.dp),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape((theme.tileCornerRadiusDp / 1.5f).dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "Inactive Tile",
                                modifier = Modifier.padding(12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // Theme Mode & Typography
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
                    Text("Visual Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SonicThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = theme.themeModeId == mode.id,
                                onClick = { viewModel.repository.updateTheme { it.copy(themeModeId = mode.id) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Accent Colour", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        STUDIO_ACCENTS.forEach { hex ->
                            val c = SonicIconMapper.parseHexColor(hex)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (theme.accentHex.equals(hex, true)) 3.dp else 1.dp, Color.White, CircleShape)
                                    .clickable {
                                        viewModel.repository.updateTheme { it.copy(accentHex = hex) }
                                    }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customAccentInput,
                            onValueChange = { customAccentInput = it },
                            label = { Text("Custom Accent Hex") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            if (SonicConfigCodec.isValidHexColor(customAccentInput)) {
                                viewModel.repository.updateTheme { it.copy(accentHex = customAccentInput.trim()) }
                                viewModel.showMessage("Applied custom accent")
                            } else {
                                viewModel.showMessage("Enter hex like #00E5FF")
                            }
                        }) {
                            Text("Set")
                        }
                    }

                    Text("Typography", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SonicFontOption.entries.forEach { font ->
                            FilterChip(
                                selected = theme.fontId == font.id,
                                onClick = { viewModel.repository.updateTheme { it.copy(fontId = font.id) } },
                                label = { Text(font.label) }
                            )
                        }
                    }

                    Text("Corner Radius: ${theme.tileCornerRadiusDp}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = theme.tileCornerRadiusDp.toFloat(),
                        onValueChange = { v ->
                            viewModel.repository.updateTheme { it.copy(tileCornerRadiusDp = v.roundToInt()) }
                        },
                        valueRange = 6f..34f
                    )

                    Text("Panel Opacity: ${(theme.panelOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = theme.panelOpacity,
                        onValueChange = { v ->
                            viewModel.repository.updateTheme { it.copy(panelOpacity = v) }
                        },
                        valueRange = 0.45f..1.0f
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PanelLayoutStyle.entries.forEach { ls ->
                            FilterChip(
                                selected = theme.layoutStyleId == ls.id,
                                onClick = { viewModel.repository.updateTheme { it.copy(layoutStyleId = ls.id) } },
                                label = { Text(ls.label) }
                            )
                        }
                    }
                }
            }
        }

        // Universal Overlay & Floating Controls Customizer
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Swipe-Down Shade & Floating Shortcut", style = MaterialTheme.typography.titleMedium)

                    ToggleRow("Show Floating Shortcut Bubble", theme.floatingButtonVisible) { v ->
                        viewModel.repository.updateTheme { it.copy(floatingButtonVisible = v) }
                    }
                    ToggleRow("Enable Top Bar Pull-Down Trigger", theme.edgePanelEnabled) { v ->
                        viewModel.repository.updateTheme { it.copy(edgePanelEnabled = v) }
                    }
                    ToggleRow("Show Connectivity Cluster in Shade", theme.showConnectivityHeader) { v ->
                        viewModel.repository.updateTheme { it.copy(showConnectivityHeader = v) }
                    }
                    ToggleRow("Show Sound & Brightness Sliders", theme.showAudioSlidersInOverlay) { v ->
                        viewModel.repository.updateTheme { it.copy(showAudioSlidersInOverlay = v) }
                    }
                    ToggleRow("UI Animations", theme.animationsEnabled) { v ->
                        viewModel.repository.updateTheme { it.copy(animationsEnabled = v) }
                    }
                    ToggleRow("Game-Mode Controls", theme.gameControlsEnabled) { v ->
                        viewModel.repository.updateTheme { it.copy(gameControlsEnabled = v) }
                    }

                    Text("Pull Trigger Position", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EdgeSide.entries.forEach { side ->
                            FilterChip(
                                selected = theme.edgeTriggerSideId == side.id,
                                onClick = { viewModel.repository.updateTheme { it.copy(edgeTriggerSideId = side.id) } },
                                label = { Text(side.label) }
                            )
                        }
                    }

                    Text("Floating Button Size: ${theme.floatingButtonSizeDp}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = theme.floatingButtonSizeDp.toFloat(),
                        onValueChange = { v -> viewModel.repository.updateTheme { it.copy(floatingButtonSizeDp = v.roundToInt()) } },
                        valueRange = 38f..76f
                    )

                    Text("Floating Button Opacity: ${(theme.floatingButtonOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = theme.floatingButtonOpacity,
                        onValueChange = { v -> viewModel.repository.updateTheme { it.copy(floatingButtonOpacity = v) } },
                        valueRange = 0.25f..1.0f
                    )
                }
            }
        }

        // Theme Library & JSON Import/Export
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Theme Presets & JSON", style = MaterialTheme.typography.titleMedium)
                        Row {
                            IconButton(onClick = { showSaveDialog = true }) {
                                Icon(Icons.Rounded.Save, contentDescription = "Save current theme")
                            }
                            IconButton(onClick = {
                                viewModel.repository.resetThemeToDefault()
                                viewModel.showMessage("Theme reset to SONIC Signature")
                            }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Reset theme")
                            }
                        }
                    }

                    savedThemes.forEach { itemTheme ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.repository.applyTheme(itemTheme)
                                    viewModel.showMessage("Applied '${itemTheme.name}'")
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(SonicIconMapper.parseHexColor(itemTheme.accentHex))
                                    )
                                    Column {
                                        Text(itemTheme.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${SonicThemeMode.fromId(itemTheme.themeModeId).label} • ${SonicFontOption.fromId(itemTheme.fontId).label}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { viewModel.repository.duplicateTheme(itemTheme) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate theme", modifier = Modifier.size(18.dp))
                                    }
                                    if (itemTheme.id != "sonic_signature") {
                                        IconButton(onClick = { viewModel.repository.deleteTheme(itemTheme.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete theme", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { exportFileLauncher.launch("sonic_theme_config_v1.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        FilledTonalButton(
                            onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import File")
                        }
                    }
                    OutlinedButton(
                        onClick = { showImportJsonDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Paste & Validate Config JSON")
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var newName by remember { mutableStateOf("${theme.name} Custom") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Theme Preset") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Theme Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val saved = theme.copy(
                        id = "theme_${System.currentTimeMillis()}",
                        name = newName.trim().ifEmpty { "Custom Theme" }.take(34)
                    )
                    viewModel.repository.saveCustomTheme(saved)
                    showSaveDialog = false
                    viewModel.showMessage("Saved '${saved.name}'")
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showImportJsonDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = { Text("Import Validated JSON") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste SONIC v1 JSON") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importConfig(jsonInput)
                    showImportJsonDialog = false
                }) { Text("Validate & Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
