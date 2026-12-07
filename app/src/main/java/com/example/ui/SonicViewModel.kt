package com.example.ui

import android.app.Application
import android.content.Intent
import android.media.AudioManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SonicRepository
import com.example.model.ControlTileConfig
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.model.PermissionItemStatus
import com.example.model.ResourceModeState
import com.example.model.SonicBundleConfig
import com.example.model.SonicNotificationItem
import com.example.model.SonicThemeConfig
import com.example.model.SonicWidgetConfig
import com.example.service.SonicNotificationListenerService
import com.example.service.SonicOverlayService
import com.example.widget.SonicControlAppWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SonicViewModel(application: Application) : AndroidViewModel(application) {

    val repository = SonicRepository.get(application)

    val config: StateFlow<SonicBundleConfig> = repository.config
    val savedThemes: StateFlow<List<SonicThemeConfig>> = repository.savedThemes
    val widgetPresets: StateFlow<List<SonicWidgetConfig>> = repository.widgetPresets
    val resourceModeState: StateFlow<ResourceModeState> = repository.resourceModeState
    val telemetry: StateFlow<DeviceTelemetry> = repository.telemetry
    val installedApps: StateFlow<List<InstalledAppInfo>> = repository.installedApps
    val activeNotifications: StateFlow<List<SonicNotificationItem>> = repository.activeNotifications
    val notificationHistory: StateFlow<List<SonicNotificationItem>> = repository.notificationHistory
    val overlayActive: StateFlow<Boolean> = repository.overlayActive
    val hasCompletedOnboardingPrompt: StateFlow<Boolean> = repository.hasCompletedOnboardingPrompt
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    private val _permissionStatuses = MutableStateFlow(repository.permissionManager.getAllStatuses())
    val permissionStatuses: StateFlow<List<PermissionItemStatus>> = _permissionStatuses.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var telemetryLoopJob: Job? = null

    init {
        repository.refreshInstalledApps()
        refreshPermissionsAndServices()
    }

    fun startForegroundTelemetry() {
        if (telemetryLoopJob?.isActive == true) return
        telemetryLoopJob = viewModelScope.launch {
            while (isActive) {
                if (!resourceModeState.value.isActive) {
                    repository.refreshTelemetry()
                    _permissionStatuses.value = repository.permissionManager.getAllStatuses()
                }
                delay(3_500L)
            }
        }
    }

    fun stopForegroundTelemetry() {
        telemetryLoopJob?.cancel()
        telemetryLoopJob = null
    }

    fun refreshPermissionsAndServices() {
        _permissionStatuses.value = repository.permissionManager.getAllStatuses()
        repository.refreshTelemetry()
        val cfg = config.value
        if (cfg.autoDetectResourceApps && repository.permissionManager.hasUsageStatsPermission()) {
            repository.appDetectionEngine.startMonitoring()
        } else {
            repository.appDetectionEngine.stopMonitoring()
        }
        SonicNotificationListenerService.current()?.publishNotifications()
    }

    fun showMessage(message: String) {
        _statusBanner.value = message
    }

    fun clearMessage() {
        _statusBanner.value = null
    }

    fun toggleOverlayService() {
        val ctx = getApplication<Application>()
        if (!repository.permissionManager.hasOverlayPermission()) {
            repository.permissionManager.openPermissionSettings("overlay")
            showMessage("Grant Overlay Access to show SONIC over supported apps")
            return
        }
        if (overlayActive.value) {
            repository.setOverlayDesired(false)
            SonicOverlayService.stop(ctx)
            showMessage("SONIC Universal Overlay stopped")
        } else {
            repository.setOverlayDesired(true)
            SonicOverlayService.start(ctx)
            showMessage("SONIC Universal Overlay active across supported apps")
        }
    }

    fun openOverlayPanelNow() {
        val ctx = getApplication<Application>()
        if (!repository.permissionManager.hasOverlayPermission()) {
            repository.permissionManager.openPermissionSettings("overlay")
            showMessage("Grant Overlay Access first")
            return
        }
        if (!overlayActive.value) {
            repository.setOverlayDesired(true)
            SonicOverlayService.start(ctx)
        }
        val intent = Intent(ctx, SonicOverlayService::class.java)
            .setAction(SonicOverlayService.ACTION_OPEN_PANEL)
        ctx.startService(intent)
    }

    fun executeTile(tile: ControlTileConfig, longPress: Boolean = false, onOpenNotifications: () -> Unit = {}) {
        val outcome = repository.deviceControlEngine.executeTileAction(
            tile = tile,
            longPress = longPress,
            onToggleResourceMode = {
                repository.toggleManualResourceMode()
                SonicControlAppWidgetProvider.refreshWidgets(getApplication())
            },
            onDismissNotifications = {
                SonicNotificationListenerService.current()?.dismissEligible(config.value.filteredNotificationPackages)
            },
            onOpenNotificationsTab = onOpenNotifications
        )
        showMessage(outcome.message)
        repository.refreshTelemetry()
        SonicControlAppWidgetProvider.refreshWidgets(getApplication())
    }

    fun setStreamVolume(stream: Int, value: Int) {
        repository.deviceControlEngine.setStreamVolume(stream, value)
        repository.refreshTelemetry()
    }

    fun setBrightness(percent: Int) {
        val res = repository.deviceControlEngine.setScreenBrightnessPercent(percent)
        if (!res.handled) showMessage(res.message)
        repository.refreshTelemetry()
    }

    fun dispatchMediaKey(keyCode: Int) {
        repository.deviceControlEngine.dispatchMediaKey(keyCode)
        viewModelScope.launch {
            delay(200)
            repository.refreshTelemetry()
        }
    }

    fun dismissNotification(key: String) {
        SonicNotificationListenerService.current()?.dismissByKey(key)
    }

    fun dismissEligibleNotifications() {
        SonicNotificationListenerService.current()?.dismissEligible(config.value.filteredNotificationPackages)
        showMessage("Dismissed eligible notifications")
    }

    fun triggerNotificationAction(key: String, index: Int) {
        val ok = SonicNotificationListenerService.current()?.invokeAction(key, index) == true
        showMessage(if (ok) "Triggered notification action" else "Action unavailable")
    }

    fun setRingerMode(mode: Int) {
        val res = repository.deviceControlEngine.setRingerMode(mode)
        showMessage(res.message)
        repository.refreshTelemetry()
    }

    fun toggleResourceModeManual() {
        repository.toggleManualResourceMode()
        SonicControlAppWidgetProvider.refreshWidgets(getApplication())
    }

    fun importConfig(rawJson: String) {
        val result = repository.importConfigJson(rawJson)
        if (result.isSuccess) {
            showMessage("Configuration imported and validated safely")
        } else {
            showMessage("Import rejected: ${result.exceptionOrNull()?.message ?: "Invalid JSON"}")
        }
    }

    override fun onCleared() {
        stopForegroundTelemetry()
        super.onCleared()
    }
}
