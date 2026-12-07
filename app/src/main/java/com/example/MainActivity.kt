package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.system.PermissionIds
import com.example.ui.SonicViewModel
import com.example.ui.components.SonicIconMapper
import com.example.ui.screens.ControlCentreScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.ResourceModeScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.WidgetsScreen
import com.example.ui.theme.SonicFontOption
import com.example.ui.theme.SonicTheme
import com.example.ui.theme.SonicThemeMode

enum class SonicTab(val route: String, val label: String, val icon: ImageVector) {
    CONTROL("control", "Control", Icons.Rounded.Dashboard),
    WIDGETS("widgets", "Widgets", Icons.Rounded.Widgets),
    ECO("eco", "Eco Mode", Icons.Rounded.Bolt),
    STUDIO("studio", "Studio", Icons.Rounded.Palette),
    SYSTEM("system", "System", Icons.Rounded.Security)
}

class MainActivity : ComponentActivity() {

    private val viewModel: SonicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SonicRootApp(viewModel = viewModel)
        }
    }
}

@Composable
fun SonicRootApp(viewModel: SonicViewModel) {
    val config by viewModel.config.collectAsState()
    val eco by viewModel.resourceModeState.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val permissions by viewModel.permissionStatuses.collectAsState()
    val hasPrompted by viewModel.hasCompletedOnboardingPrompt.collectAsState()

    val theme = config.theme
    val accent = SonicIconMapper.parseHexColor(theme.accentHex)
    val secondary = SonicIconMapper.parseHexColor(theme.secondaryHex)

    var currentTab by rememberSaveable { mutableStateOf(SonicTab.CONTROL) }
    var showFirstLaunchPermissions by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val runtimePermsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndServices()
    }

    LaunchedEffect(hasPrompted, permissions) {
        if (!hasPrompted && permissions.any { !it.isGranted }) {
            showFirstLaunchPermissions = true
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // Lifecycle-aware telemetry & permission re-validation on resume
    LaunchedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshPermissionsAndServices()
                    viewModel.startForegroundTelemetry()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.stopForegroundTelemetry()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
    }

    if (currentTab != SonicTab.CONTROL) {
        BackHandler { currentTab = SonicTab.CONTROL }
    }

    SonicTheme(
        themeMode = SonicThemeMode.fromId(theme.themeModeId),
        accentColor = accent,
        secondaryColor = secondary,
        fontOption = SonicFontOption.fromId(theme.fontId),
        lowResourceMode = eco.isActive
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            SonicTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            SonicTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp)

                        when (currentTab) {
                            SonicTab.CONTROL -> ControlCentreScreen(
                                viewModel = viewModel,
                                onNavigateToPermissions = { currentTab = SonicTab.SYSTEM },
                                modifier = contentModifier
                            )
                            SonicTab.WIDGETS -> WidgetsScreen(
                                viewModel = viewModel,
                                modifier = contentModifier
                            )
                            SonicTab.ECO -> ResourceModeScreen(
                                viewModel = viewModel,
                                onNavigateToPermissions = { currentTab = SonicTab.SYSTEM },
                                modifier = contentModifier
                            )
                            SonicTab.STUDIO -> ThemeStudioScreen(
                                viewModel = viewModel,
                                modifier = contentModifier
                            )
                            SonicTab.SYSTEM -> PermissionsScreen(
                                viewModel = viewModel,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }

        if (showFirstLaunchPermissions) {
            AlertDialog(
                onDismissRequest = {
                    showFirstLaunchPermissions = false
                    viewModel.repository.markOnboardingPrompted()
                },
                title = { Text("Enable SONIC Control Centre") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Granting system permissions unlocks SONIC's floating overlay, automatic Eco Mode for games, grouped notifications, and direct brightness/DND controls.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        permissions.filter { !it.isGranted }.forEach { perm ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = perm.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    when (perm.id) {
                                        PermissionIds.POST_NOTIFICATIONS -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                runtimePermsLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                            }
                                        }
                                        PermissionIds.BLUETOOTH_CONNECT -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                runtimePermsLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
                                            }
                                        }
                                        else -> viewModel.repository.permissionManager.openPermissionSettings(perm.id)
                                    }
                                }) {
                                    Text("Grant")
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val runtimeToAsk = buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                add(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }
                        if (runtimeToAsk.isNotEmpty()) {
                            runtimePermsLauncher.launch(runtimeToAsk.toTypedArray())
                        }
                        showFirstLaunchPermissions = false
                        viewModel.repository.markOnboardingPrompted()
                        currentTab = SonicTab.SYSTEM
                    }) {
                        Text("Open Permission Hub")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showFirstLaunchPermissions = false
                        viewModel.repository.markOnboardingPrompted()
                    }) {
                        Text("Later")
                    }
                }
            )
        }
    }
}
