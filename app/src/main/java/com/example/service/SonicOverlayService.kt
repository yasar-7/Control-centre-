package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.SonicRepository
import com.example.model.EdgeSide
import com.example.model.TileActionType
import com.example.ui.components.SonicIconMapper
import com.example.ui.theme.SonicFontOption
import com.example.ui.theme.SonicTheme
import com.example.ui.theme.SonicThemeMode
import kotlin.math.roundToInt

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun performCreate() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun performDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

class SonicOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var repository: SonicRepository
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    private var floatingBubbleView: ComposeView? = null
    private var edgeHandleView: ComposeView? = null
    private var panelOverlayView: ComposeView? = null

    private var bubbleParams: WindowManager.LayoutParams? = null
    private var edgeParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        repository = SonicRepository.get(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        if (!Settings.canDrawOverlays(this)) {
            repository.setOverlayServiceState(false)
            stopSelf()
            return
        }

        startForegroundSafely()
        lifecycleOwner = OverlayLifecycleOwner().apply { performCreate() }
        attachOverlayViews()
        repository.setOverlayServiceState(true)

        if (repository.config.value.autoDetectResourceApps &&
            repository.permissionManager.hasUsageStatsPermission()
        ) {
            repository.appDetectionEngine.startMonitoring()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_OPEN_PANEL -> repository.setOverlayExpanded(true, fullScreen = false)
            ACTION_OPEN_FULL -> repository.setOverlayExpanded(true, fullScreen = true)
            ACTION_CLOSE_PANEL -> repository.setOverlayExpanded(false, fullScreen = false)
            ACTION_STOP -> {
                repository.setOverlayDesired(false)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        updateOverlayParamsFromTheme()
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val openPanelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SonicOverlayService::class.java).setAction(ACTION_OPEN_PANEL),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, SonicOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Open Panel", openPanelIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun attachOverlayViews() {
        val owner = lifecycleOwner ?: return
        val metrics = resources.displayMetrics
        val theme = repository.config.value.theme

        val bParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels * theme.floatingButtonXFraction).roundToInt() - 100
            y = (metrics.heightPixels * theme.floatingButtonYFraction).roundToInt()
        }
        bubbleParams = bParams

        val bubble = ComposeView(this).apply {
            attachOwner(owner)
            setContent {
                FloatingShortcutOverlayContent(
                    onDragBy = { dx, dy ->
                        bParams.x = (bParams.x + dx.roundToInt()).coerceIn(0, metrics.widthPixels - 80)
                        bParams.y = (bParams.y + dy.roundToInt()).coerceIn(60, metrics.heightPixels - 180)
                        runCatching { windowManager.updateViewLayout(this, bParams) }
                        repository.updateTheme {
                            it.copy(
                                floatingButtonXFraction = (bParams.x.toFloat() / metrics.widthPixels.coerceAtLeast(1)).coerceIn(0f, 1f),
                                floatingButtonYFraction = (bParams.y.toFloat() / metrics.heightPixels.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                            )
                        }
                    },
                    onTapOpen = {
                        repository.refreshTelemetry()
                        repository.setOverlayExpanded(true, fullScreen = false)
                        showOrUpdatePanelWindow()
                    }
                )
            }
        }
        floatingBubbleView = bubble
        runCatching { windowManager.addView(bubble, bParams) }

        val edgeGravity = resolveEdgeGravity(EdgeSide.fromId(theme.edgeTriggerSideId))
        val eParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = edgeGravity
        }
        edgeParams = eParams

        val edgeView = ComposeView(this).apply {
            attachOwner(owner)
            setContent {
                EdgeTriggerHandleContent(
                    onOpenPanel = {
                        repository.refreshTelemetry()
                        repository.setOverlayExpanded(true, fullScreen = false)
                        showOrUpdatePanelWindow()
                    }
                )
            }
        }
        edgeHandleView = edgeView
        runCatching { windowManager.addView(edgeView, eParams) }
    }

    private fun resolveEdgeGravity(side: EdgeSide): Int = when (side) {
        EdgeSide.LEFT -> Gravity.CENTER_VERTICAL or Gravity.START
        EdgeSide.RIGHT -> Gravity.CENTER_VERTICAL or Gravity.END
        EdgeSide.TOP_RIGHT -> Gravity.TOP or Gravity.END
    }

    private fun updateOverlayParamsFromTheme() {
        val theme = repository.config.value.theme
        val eParams = edgeParams
        val eView = edgeHandleView
        if (eParams != null && eView != null) {
            eParams.gravity = resolveEdgeGravity(EdgeSide.fromId(theme.edgeTriggerSideId))
            runCatching { windowManager.updateViewLayout(eView, eParams) }
        }
    }

    private fun showOrUpdatePanelWindow() {
        val owner = lifecycleOwner ?: return
        if (panelOverlayView != null) return

        val pParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = if (repository.resourceModeState.value.isActive) 0.3f else 0.52f
            gravity = Gravity.CENTER
        }

        val panelView = ComposeView(this).apply {
            attachOwner(owner)
            setContent {
                OverlayPanelHost(
                    repository = repository,
                    onDismiss = { removePanelWindow() },
                    onOpenMainApp = {
                        removePanelWindow()
                        val launch = Intent(this@SonicOverlayService, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(launch)
                    }
                )
            }
        }
        panelOverlayView = panelView
        runCatching { windowManager.addView(panelView, pParams) }
    }

    private fun removePanelWindow() {
        repository.setOverlayExpanded(false, fullScreen = false)
        panelOverlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        panelOverlayView = null
    }

    private fun ComposeView.attachOwner(owner: OverlayLifecycleOwner) {
        setViewTreeLifecycleOwner(owner)
        setViewTreeSavedStateRegistryOwner(owner)
        setViewTreeViewModelStoreOwner(owner)
    }

    override fun onDestroy() {
        removePanelWindow()
        floatingBubbleView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        edgeHandleView?.let { runCatching { windowManager.removeViewImmediate(it) } }
        floatingBubbleView = null
        edgeHandleView = null
        lifecycleOwner?.performDestroy()
        lifecycleOwner = null
        repository.setOverlayServiceState(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Composable
    private fun FloatingShortcutOverlayContent(
        onDragBy: (Float, Float) -> Unit,
        onTapOpen: () -> Unit
    ) {
        val config by repository.config.collectAsState()
        val eco by repository.resourceModeState.collectAsState()
        val expanded by repository.overlayExpanded.collectAsState()
        val theme = config.theme

        if (!theme.floatingButtonVisible || expanded) return

        // In Resource Mode, minimize floating UI footprint cleanly
        val sizeDp = if (eco.isActive) 42.dp else theme.floatingButtonSizeDp.dp
        val opacity = if (eco.isActive) 0.58f else theme.floatingButtonOpacity
        val accent = parseColorSafe(theme.accentHex, Color(0xFF00E5FF))

        Box(
            modifier = Modifier
                .size(sizeDp)
                .alpha(opacity)
                .clip(CircleShape)
                .background(if (eco.isActive) Color(0xFF0B1220) else Color(0xFF10192D))
                .border(2.dp, if (eco.isActive) Color(0xFF00E676) else accent, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragBy(dragAmount.x, dragAmount.y)
                    }
                }
                .clickable(onClick = onTapOpen),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (eco.isActive) Icons.Rounded.Bolt else Icons.Rounded.Tune,
                contentDescription = "Open SONIC Control Centre",
                tint = if (eco.isActive) Color(0xFF00E676) else accent,
                modifier = Modifier.size(if (eco.isActive) 20.dp else 24.dp)
            )
        }
    }

    @Composable
    private fun EdgeTriggerHandleContent(onOpenPanel: () -> Unit) {
        val config by repository.config.collectAsState()
        val eco by repository.resourceModeState.collectAsState()
        val expanded by repository.overlayExpanded.collectAsState()
        val theme = config.theme

        if (!theme.edgePanelEnabled || expanded) return
        if (eco.isActive && !theme.gameControlsEnabled) return

        val accent = parseColorSafe(theme.accentHex, Color(0xFF00E5FF))
        val side = EdgeSide.fromId(theme.edgeTriggerSideId)

        if (side == EdgeSide.TOP_RIGHT) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, end = 16.dp)
                    .width(if (eco.isActive) 72.dp else 96.dp)
                    .height(10.dp)
                    .alpha(if (eco.isActive) 0.55f else theme.floatingButtonOpacity)
                    .clip(RoundedCornerShape(50))
                    .background(if (eco.isActive) Color(0xFF00E676) else accent.copy(alpha = 0.85f))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount > 8f) onOpenPanel()
                        }
                    }
                    .clickable(onClick = onOpenPanel)
            )
        } else {
            val isLeft = side == EdgeSide.LEFT
            val shape = if (isLeft) {
                RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)
            } else {
                RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)
            }

            Box(
                modifier = Modifier
                    .width(if (eco.isActive) 8.dp else 12.dp)
                    .height(if (eco.isActive) 56.dp else 84.dp)
                    .alpha(if (eco.isActive) 0.55f else theme.floatingButtonOpacity)
                    .clip(shape)
                    .background(if (eco.isActive) Color(0xFF00E676) else accent.copy(alpha = 0.85f))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            if ((isLeft && dragAmount > 8f) || (!isLeft && dragAmount < -8f)) {
                                onOpenPanel()
                            }
                        }
                    }
                    .clickable(onClick = onOpenPanel)
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "sonic_overlay_channel"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_OPEN_PANEL = "com.example.sonic.ACTION_OPEN_PANEL"
        const val ACTION_OPEN_FULL = "com.example.sonic.ACTION_OPEN_FULL"
        const val ACTION_CLOSE_PANEL = "com.example.sonic.ACTION_CLOSE_PANEL"
        const val ACTION_STOP = "com.example.sonic.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, SonicOverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SonicOverlayService::class.java))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun OverlayPanelHost(
    repository: SonicRepository,
    onDismiss: () -> Unit,
    onOpenMainApp: () -> Unit
) {
    val config by repository.config.collectAsState()
    val telemetry by repository.telemetry.collectAsState()
    val eco by repository.resourceModeState.collectAsState()
    val isFullScreen by repository.overlayFullScreen.collectAsState()
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val theme = config.theme
    val accent = parseColorSafe(theme.accentHex, Color(0xFF00E5FF))
    val secondary = parseColorSafe(theme.secondaryHex, Color(0xFF2979FF))

    SonicTheme(
        themeMode = SonicThemeMode.fromId(theme.themeModeId),
        accentColor = accent,
        secondaryColor = secondary,
        fontOption = SonicFontOption.fromId(theme.fontId),
        lowResourceMode = eco.isActive
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (eco.isActive) 0.45f else 0.62f))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 28.dp),
            contentAlignment = if (isFullScreen) Alignment.Center else Alignment.TopCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .clickable(enabled = false) {}
                    .alpha(if (eco.isActive) 1f else theme.panelOpacity),
                shape = RoundedCornerShape(theme.tileCornerRadiusDp.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = if (eco.isActive) 0.dp else 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SONIC Control Centre",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (eco.isActive) eco.reason else "${telemetry.batteryPercent}% • ${telemetry.networkTypeLabel} • ${telemetry.audioOutputSummary}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (eco.isActive) Color(0xFF00E676) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                repository.setOverlayExpanded(true, fullScreen = !isFullScreen)
                            }) {
                                Icon(
                                    imageVector = if (isFullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Toggle full screen panel"
                                )
                            }
                            IconButton(onClick = onOpenMainApp) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = "Customize SONIC"
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close overlay panel"
                                )
                            }
                        }
                    }

                    if (!eco.isActive) {
                        AnimatedVisibility(visible = statusBanner != null) {
                            statusBanner?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        statusBanner?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Realme/One UI style 2x2 Connectivity Cluster
                    if (theme.showConnectivityHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConnectivityClusterChip(
                                title = "Wi-Fi",
                                subtitle = telemetry.wifiSsidOrStatus,
                                active = telemetry.isWifiConnected,
                                icon = Icons.Rounded.Wifi,
                                accent = accent,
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
                            ConnectivityClusterChip(
                                title = "Mobile Net",
                                subtitle = telemetry.networkTypeLabel,
                                active = telemetry.networkTypeLabel.contains("Cellular"),
                                icon = Icons.Rounded.SignalCellularAlt,
                                accent = secondary,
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConnectivityClusterChip(
                                title = "Bluetooth",
                                subtitle = telemetry.bluetoothDeviceSummary,
                                active = telemetry.isBluetoothEnabled,
                                icon = Icons.Rounded.Bluetooth,
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    repository.deviceControlEngine.openSettingsIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
                                    onDismiss()
                                }
                            )
                            ConnectivityClusterChip(
                                title = "Hotspot",
                                subtitle = "Tethering",
                                active = false,
                                icon = Icons.Rounded.WifiTethering,
                                accent = Color(0xFFFFB300),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    repository.deviceControlEngine.openSettingsIntent("android.settings.TETHER_SETTINGS", "Hotspot", Settings.ACTION_WIRELESS_SETTINGS)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    // Audio, Ringer & Display Sliders
                    if (theme.showAudioSlidersInOverlay) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Media Volume")
                            Slider(
                                value = telemetry.mediaVolume.toFloat(),
                                onValueChange = { v ->
                                    repository.deviceControlEngine.setStreamVolume(AudioManager.STREAM_MUSIC, v.roundToInt())
                                    repository.refreshTelemetry()
                                },
                                valueRange = 0f..telemetry.mediaMax.coerceAtLeast(1).toFloat(),
                                modifier = Modifier.weight(1f)
                            )
                            Row {
                                IconButton(
                                    onClick = { repository.deviceControlEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { repository.deviceControlEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        if (telemetry.isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { repository.deviceControlEngine.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (!eco.isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Ring Volume")
                                Slider(
                                    value = telemetry.ringVolume.toFloat(),
                                    onValueChange = { v ->
                                        repository.deviceControlEngine.setStreamVolume(AudioManager.STREAM_RING, v.roundToInt())
                                        repository.refreshTelemetry()
                                    },
                                    valueRange = 0f..telemetry.ringMax.coerceAtLeast(1).toFloat(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Brightness6, contentDescription = "Brightness")
                            Slider(
                                value = telemetry.brightnessPercent.toFloat(),
                                onValueChange = { v ->
                                    val res = repository.deviceControlEngine.setScreenBrightnessPercent(v.roundToInt())
                                    statusBanner = res.message
                                    repository.refreshTelemetry()
                                },
                                valueRange = 5f..100f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        }
                    }

                    // Modular Basic & Custom Tiles
                    val tilesToShow = if (isFullScreen) {
                        config.tiles.filter { it.enabled }.sortedBy { it.position }
                    } else {
                        config.tiles.filter { it.enabled }.sortedBy { it.position }.take(14)
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3
                    ) {
                        tilesToShow.forEach { tile ->
                            val tileColor = parseColorSafe(tile.colorHex, accent)
                            val isActive = when (tile.actionType) {
                                TileActionType.TOGGLE_FLASHLIGHT -> telemetry.isTorchOn
                                TileActionType.OPEN_WIFI_PANEL, TileActionType.OPEN_INTERNET_PANEL -> telemetry.isWifiConnected
                                TileActionType.OPEN_BLUETOOTH_SETTINGS -> telemetry.isBluetoothEnabled
                                TileActionType.TOGGLE_ROTATION -> telemetry.isAutoRotateEnabled
                                TileActionType.OPEN_DND -> telemetry.dndEnabled
                                TileActionType.OPEN_BATTERY_SAVER -> telemetry.isPowerSaveMode
                                TileActionType.TOGGLE_RESOURCE_MODE -> eco.isActive
                                else -> false
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActive) tileColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth(0.315f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = {
                                            val outcome = repository.deviceControlEngine.executeTileAction(
                                                tile = tile,
                                                longPress = false,
                                                onToggleResourceMode = { repository.toggleManualResourceMode() },
                                                onDismissNotifications = {
                                                    SonicNotificationListenerService.current()?.dismissEligible(config.filteredNotificationPackages)
                                                },
                                                onOpenNotificationsTab = onOpenMainApp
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
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = SonicIconMapper.iconFor(tile.iconKey),
                                        contentDescription = tile.title,
                                        tint = if (isActive) tileColor else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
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

                    // Bottom Telemetry Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                            Text("${telemetry.batteryPercent}% • ${telemetry.batteryTempCelsius}°C", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalIconButton(onClick = {
                                val res = repository.deviceControlEngine.toggleFlashlight()
                                statusBanner = res.message
                                repository.refreshTelemetry()
                            }) {
                                Icon(Icons.Rounded.FlashlightOn, contentDescription = "Toggle Flashlight")
                            }
                            FilledTonalIconButton(onClick = {
                                repository.toggleManualResourceMode()
                            }) {
                                Icon(Icons.Rounded.Bolt, contentDescription = "Toggle Eco Mode")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectivityClusterChip(
    title: String,
    subtitle: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (active) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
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

private fun parseColorSafe(hex: String, fallback: Color): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}
