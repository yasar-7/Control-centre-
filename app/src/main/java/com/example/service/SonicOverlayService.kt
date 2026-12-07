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
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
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
import com.example.ui.components.SonicControlCentreShade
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
            ACTION_OPEN_PANEL, ACTION_OPEN_FULL -> {
                repository.refreshTelemetry()
                repository.setOverlayExpanded(true, fullScreen = true)
                showOrUpdatePanelWindow()
            }
            ACTION_CLOSE_PANEL -> removePanelWindow()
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
            Intent(this, SonicOverlayService::class.java).setAction(ACTION_OPEN_FULL),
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
            .addAction(0, "Open Shade", openPanelIntent)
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
                        repository.setOverlayExpanded(true, fullScreen = true)
                        showOrUpdatePanelWindow()
                    }
                )
            }
        }
        floatingBubbleView = bubble
        runCatching { windowManager.addView(bubble, bParams) }

        val side = EdgeSide.fromId(theme.edgeTriggerSideId)
        val eParams = WindowManager.LayoutParams(
            resolveEdgeWidth(side),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = resolveEdgeGravity(side)
        }
        edgeParams = eParams

        val edgeView = ComposeView(this).apply {
            attachOwner(owner)
            setContent {
                EdgeTriggerHandleContent(
                    onOpenPanel = {
                        repository.refreshTelemetry()
                        repository.setOverlayExpanded(true, fullScreen = true)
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
        EdgeSide.TOP_FULL -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
    }

    private fun resolveEdgeWidth(side: EdgeSide): Int =
        if (side == EdgeSide.TOP_FULL) {
            WindowManager.LayoutParams.MATCH_PARENT
        } else {
            WindowManager.LayoutParams.WRAP_CONTENT
        }

    private fun updateOverlayParamsFromTheme() {
        val theme = repository.config.value.theme
        val eParams = edgeParams
        val eView = edgeHandleView
        if (eParams != null && eView != null) {
            val side = EdgeSide.fromId(theme.edgeTriggerSideId)
            eParams.gravity = resolveEdgeGravity(side)
            eParams.width = resolveEdgeWidth(side)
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
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = if (repository.resourceModeState.value.isActive) 0.35f else 0.58f
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }

        val panelView = ComposeView(this).apply {
            attachOwner(owner)
            setContent {
                val config by repository.config.collectAsState()
                val telemetry by repository.telemetry.collectAsState()
                val eco by repository.resourceModeState.collectAsState()
                val savedThemes by repository.savedThemes.collectAsState()
                val theme = config.theme

                SonicTheme(
                    themeMode = SonicThemeMode.fromId(theme.themeModeId),
                    accentColor = SonicIconMapper.parseHexColor(theme.accentHex),
                    secondaryColor = SonicIconMapper.parseHexColor(theme.secondaryHex, Color(0xFF2979FF)),
                    fontOption = SonicFontOption.fromId(theme.fontId),
                    lowResourceMode = eco.isActive
                ) {
                    SonicControlCentreShade(
                        repository = repository,
                        config = config,
                        telemetry = telemetry,
                        eco = eco,
                        savedThemes = savedThemes,
                        onDismiss = { removePanelWindow() },
                        onOpenCustomizer = {
                            removePanelWindow()
                            val launch = Intent(this@SonicOverlayService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                            startActivity(launch)
                        }
                    )
                }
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

        val sizeDp = if (eco.isActive) 42.dp else theme.floatingButtonSizeDp.dp
        val opacity = if (eco.isActive) 0.58f else theme.floatingButtonOpacity
        val accent = SonicIconMapper.parseHexColor(theme.accentHex)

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

        val accent = SonicIconMapper.parseHexColor(theme.accentHex)
        val side = EdgeSide.fromId(theme.edgeTriggerSideId)

        when (side) {
            EdgeSide.TOP_FULL -> {
                // Full-width subtle top status-bar swipe-down zone mimicking native Control Centre shade pull
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                if (dragAmount > 5f) onOpenPanel()
                            }
                        }
                        .clickable(onClick = onOpenPanel),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(if (eco.isActive) 54.dp else 72.dp)
                            .height(4.dp)
                            .alpha(if (eco.isActive) 0.45f else (theme.floatingButtonOpacity * 0.72f))
                            .clip(RoundedCornerShape(50))
                            .background(if (eco.isActive) Color(0xFF00E676) else accent.copy(alpha = 0.85f))
                    )
                }
            }
            EdgeSide.TOP_RIGHT -> {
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
                                if (dragAmount > 6f) onOpenPanel()
                            }
                        }
                        .clickable(onClick = onOpenPanel)
                )
            }
            EdgeSide.LEFT, EdgeSide.RIGHT -> {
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
                                if ((isLeft && dragAmount > 6f) || (!isLeft && dragAmount < -6f)) {
                                    onOpenPanel()
                                }
                            }
                        }
                        .clickable(onClick = onOpenPanel)
                )
            }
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
