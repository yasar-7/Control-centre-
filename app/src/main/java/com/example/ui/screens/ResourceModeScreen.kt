package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.SonicViewModel
import java.util.Locale

private val ECO_OPTIMIZATIONS = listOf(
    "Disable unnecessary SONIC UI animations",
    "Pause optional background telemetry refresh",
    "Minimize floating shortcut size & HUD opacity",
    "Disable blur & glass transparency effects",
    "Pause repeated notification listener updates",
    "Avoid unnecessary disk config writes & wake-ups",
    "Keep only essential overlay & detection lifecycle",
    "Automatically restore SONIC state when app closes"
)

@Composable
fun ResourceModeScreen(
    viewModel: SonicViewModel,
    onNavigateToPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config by viewModel.config.collectAsState()
    val eco by viewModel.resourceModeState.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val permissions by viewModel.permissionStatuses.collectAsState()
    val overlayActive by viewModel.overlayActive.collectAsState()
    val isMonitoring by viewModel.repository.appDetectionEngine.isMonitoring.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var gamesOnly by remember { mutableStateOf(false) }

    val usageGranted = permissions.firstOrNull { it.id == "usage_access" }?.isGranted == true

    val filteredApps = remember(installedApps, searchQuery, gamesOnly, config.resourceModePackages) {
        installedApps.filter { app ->
            val matchesSearch = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesGame = !gamesOnly || app.isLikelyGame || config.resourceModePackages.contains(app.packageName)
            matchesSearch && matchesGame
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("resource_mode_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Smart Resource Mode",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Minimizes SONIC's own CPU, RAM, and battery overhead when selected games or apps are active.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Live Eco Status & Controls
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (eco.isActive) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = if (eco.isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (eco.isActive) "Resource Mode ACTIVE" else "Normal SONIC Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = eco.reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = eco.isActive,
                            onCheckedChange = { viewModel.repository.setManualResourceMode(it) },
                            modifier = Modifier.testTag("manual_eco_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Detect Selected Apps", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isMonitoring) "UsageStats lifecycle monitor running" else "Monitor paused",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.autoDetectResourceApps,
                            onCheckedChange = { viewModel.repository.setAutoDetectResourceApps(it) },
                            modifier = Modifier.testTag("auto_detect_eco_switch")
                        )
                    }

                    if (!usageGranted) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Text(
                                        text = "Grant Usage Access to auto-detect Free Fire, BGMI, or chosen apps.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                FilledTonalButton(onClick = onNavigateToPermissions) {
                                    Text("Grant")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Real Performance Diagnostics Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Performance Diagnostics", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = { viewModel.repository.refreshTelemetry() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh diagnostics")
                        }
                    }

                    val freeGb = telemetry.availableStorageBytes / (1024f * 1024f * 1024f)
                    DiagnosticRow("SONIC Heap RAM", String.format(Locale.US, "%.1f MB", telemetry.sonicRamMb))
                    DiagnosticRow("SONIC CPU Time", String.format(Locale.US, "%.2f s", telemetry.sonicCpuSeconds))
                    DiagnosticRow("System Free RAM", "${telemetry.systemAvailRamMb} / ${telemetry.systemTotalRamMb} MB")
                    DiagnosticRow("Battery & Temp", "${telemetry.batteryPercent}% • ${telemetry.batteryTempCelsius}°C (${telemetry.batteryHealthLabel})")
                    DiagnosticRow("Storage Available", String.format(Locale.US, "%.1f GB", freeGb))
                    DiagnosticRow("Overlay Service", if (overlayActive) "Running" else "Stopped (0 overhead)")
                }
            }
        }

        // Realme UI / Gaming Control Centre Setup Note
        item {
            val context = LocalContext.current
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Realme UI & Low-RAM Gaming Setup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "SONIC provides a Top-Right Pull trigger and floating Control Centre over supported apps and games. Android/Realme UI reserves the system status bar shade on lock/secure screens, so use Top-Right Pull or the Floating Bubble as your daily Control Centre. For smooth gaming on Realme 8 5G, allow background activity for SONIC while Eco Mode pauses animations and telemetry automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open SONIC Battery & App Info Settings")
                    }
                }
            }
        }

        // Resource Mode Behaviour List
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("SONIC Resource Mode Behaviour", style = MaterialTheme.typography.titleMedium)
                    ECO_OPTIMIZATIONS.forEach { itemText ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (eco.isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(itemText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Application Selection Manager Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Selected Apps (${config.resourceModePackages.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = gamesOnly,
                        onClick = { gamesOnly = !gamesOnly },
                        label = { Text("Games") },
                        leadingIcon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search installed apps (e.g. Free Fire, BGMI)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (filteredApps.isEmpty()) {
            item {
                Text(
                    text = "No matching launchable apps found. Preset game packages (Free Fire / BGMI) remain armed automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val isSelected = config.resourceModePackages.contains(app.packageName)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (app.isLikelyGame) {
                                    Text(
                                        text = "GAME",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = isSelected,
                            onCheckedChange = { viewModel.repository.toggleAppInResourceMode(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
