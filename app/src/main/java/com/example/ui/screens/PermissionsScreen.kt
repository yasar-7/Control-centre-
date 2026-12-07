package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.PermissionIds
import com.example.tile.SonicControlTileService
import com.example.tile.SonicFlashlightTileService
import com.example.tile.SonicFocusTileService
import com.example.tile.SonicResourceModeTileService
import com.example.ui.SonicViewModel

@Composable
fun PermissionsScreen(
    viewModel: SonicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val permissions by viewModel.permissionStatuses.collectAsState()

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndServices()
        viewModel.showMessage(if (granted) "Notification permission granted" else "Notification permission denied")
    }

    val bluetoothConnectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissionsAndServices()
        viewModel.showMessage(if (granted) "Bluetooth Connect permission granted" else "Bluetooth Connect denied")
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            viewModel.showMessage("MediaProjection capture authorized for this session")
        } else {
            viewModel.showMessage("Screen capture prompt dismissed")
        }
    }

    val grantedCount = permissions.count { it.isGranted }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("permissions_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Permission & OS Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$grantedCount of ${permissions.size} capabilities authorized",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.refreshPermissionsAndServices() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Re-check permission status")
                }
            }
        }

        items(permissions, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("perm_card_${item.id}")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (item.isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (item.isGranted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (item.isGranted) {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = if (item.isGranted) "Granted" else "Needed",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!item.isGranted) {
                        FilledTonalButton(
                            onClick = {
                                when (item.id) {
                                    PermissionIds.POST_NOTIFICATIONS -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    PermissionIds.BLUETOOTH_CONNECT -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                            bluetoothConnectLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                        }
                                    }
                                    else -> viewModel.repository.permissionManager.openPermissionSettings(item.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Authorize ${item.title}")
                        }
                    }
                }
            }
        }

        // Native Quick Settings Tile Integration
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
                    Text("Native Android Quick Settings Tiles", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Add SONIC tiles directly to your Android Quick Settings shade (supported natively on Android 13+, or via the shade edit pencil on Android 8–12).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                requestAddQsTile(context, SonicControlTileService::class.java, R.string.qs_tile_control_centre) {
                                    viewModel.showMessage(it)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SONIC Panel")
                        }
                        FilledTonalButton(
                            onClick = {
                                requestAddQsTile(context, SonicResourceModeTileService::class.java, R.string.qs_tile_resource_mode) {
                                    viewModel.showMessage(it)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("SONIC Eco")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                requestAddQsTile(context, SonicFlashlightTileService::class.java, R.string.qs_tile_flashlight) {
                                    viewModel.showMessage(it)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("SONIC Torch")
                        }
                        FilledTonalButton(
                            onClick = {
                                requestAddQsTile(context, SonicFocusTileService::class.java, R.string.qs_tile_dnd) {
                                    viewModel.showMessage(it)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("SONIC Focus")
                        }
                    }
                }
            }
        }

        // MediaProjection Consent Verification
        item {
            OutlinedButton(
                onClick = {
                    val intent = viewModel.repository.permissionManager.createMediaProjectionIntent()
                    if (intent != null) {
                        mediaProjectionLauncher.launch(intent)
                    } else {
                        viewModel.showMessage("MediaProjection unavailable on this device")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Verify MediaProjection Capture Consent")
            }
        }
    }
}

private fun requestAddQsTile(
    context: android.content.Context,
    serviceClass: Class<*>,
    labelRes: Int,
    onResult: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val sbm = context.getSystemService(StatusBarManager::class.java)
        if (sbm != null) {
            sbm.requestAddTileService(
                ComponentName(context, serviceClass),
                context.getString(labelRes),
                AndroidIcon.createWithResource(context, R.drawable.ic_launcher_foreground),
                context.mainExecutor
            ) { resultCode ->
                val msg = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Added tile to Quick Settings"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Tile is already in Quick Settings"
                    else -> "Open Quick Settings edit mode to add tile"
                }
                onResult(msg)
            }
            return
        }
    }
    onResult("Pull down Quick Settings, tap Edit (pencil), and drag '${context.getString(labelRes)}' into active tiles")
}
