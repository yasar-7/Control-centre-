package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ControlTileConfig
import com.example.model.DeviceTelemetry
import com.example.model.InstalledAppInfo
import com.example.model.ResourceModeState
import com.example.model.SonicBundleConfig
import com.example.model.SonicConfigCodec
import com.example.model.SonicNotificationItem
import com.example.model.SonicThemeConfig
import com.example.model.SonicWidgetConfig
import com.example.system.AppDetectionEngine
import com.example.system.DeviceControlEngine
import com.example.system.PermissionManager
import com.example.system.ResourceModeEvaluator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.sonicPrefs by preferencesDataStore(name = "sonic_prefs")

class SonicRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val permissionManager = PermissionManager(appContext)
    val deviceControlEngine = DeviceControlEngine(appContext, permissionManager)

    private val configFile = File(appContext.filesDir, "sonic_config_v1.json")
    private val themesFile = File(appContext.filesDir, "sonic_themes_v1.json")
    private val presetsFile = File(appContext.filesDir, "sonic_widget_presets_v1.json")

    private val keyOnboardingPrompted = booleanPreferencesKey("onboarding_prompted")
    private val keyOverlayRunning = booleanPreferencesKey("overlay_desired")

    private val _config = MutableStateFlow(loadInitialConfig())
    val config: StateFlow<SonicBundleConfig> = _config.asStateFlow()

    private val _savedThemes = MutableStateFlow(loadSavedThemes())
    val savedThemes: StateFlow<List<SonicThemeConfig>> = _savedThemes.asStateFlow()

    private val _widgetPresets = MutableStateFlow(loadSavedPresets())
    val widgetPresets: StateFlow<List<SonicWidgetConfig>> = _widgetPresets.asStateFlow()

    private val _resourceModeState = MutableStateFlow(ResourceModeState())
    val resourceModeState: StateFlow<ResourceModeState> = _resourceModeState.asStateFlow()

    private val _manualEcoOverride = MutableStateFlow(false)

    private val _telemetry = MutableStateFlow(deviceControlEngine.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _activeNotifications = MutableStateFlow<List<SonicNotificationItem>>(emptyList())
    val activeNotifications: StateFlow<List<SonicNotificationItem>> = _activeNotifications.asStateFlow()

    private val _notificationHistory = MutableStateFlow<List<SonicNotificationItem>>(emptyList())
    val notificationHistory: StateFlow<List<SonicNotificationItem>> = _notificationHistory.asStateFlow()

    private val _overlayActive = MutableStateFlow(false)
    val overlayActive: StateFlow<Boolean> = _overlayActive.asStateFlow()

    private val _overlayExpanded = MutableStateFlow(false)
    val overlayExpanded: StateFlow<Boolean> = _overlayExpanded.asStateFlow()

    private val _overlayFullScreen = MutableStateFlow(false)
    val overlayFullScreen: StateFlow<Boolean> = _overlayFullScreen.asStateFlow()

    val hasCompletedOnboardingPrompt: Flow<Boolean> = appContext.sonicPrefs.data.map {
        it[keyOnboardingPrompted] ?: false
    }

    val isOverlayDesired: Flow<Boolean> = appContext.sonicPrefs.data.map {
        it[keyOverlayRunning] ?: false
    }

    val appDetectionEngine = AppDetectionEngine(
        context = appContext,
        permissionManager = permissionManager,
        onForegroundPackageChanged = { pkg ->
            recomputeResourceMode(pkg)
        }
    )

    init {
        deviceControlEngine.registerHardwareCallbacks()
    }

    fun markOnboardingPrompted() {
        scope.launch {
            appContext.sonicPrefs.edit { it[keyOnboardingPrompted] = true }
        }
    }

    fun setOverlayDesired(desired: Boolean) {
        scope.launch {
            appContext.sonicPrefs.edit { it[keyOverlayRunning] = desired }
        }
    }

    fun setOverlayServiceState(active: Boolean) {
        _overlayActive.value = active
        if (!active) {
            _overlayExpanded.value = false
            _overlayFullScreen.value = false
        }
    }

    fun setOverlayExpanded(expanded: Boolean, fullScreen: Boolean = false) {
        _overlayExpanded.value = expanded
        _overlayFullScreen.value = fullScreen
    }

    fun refreshTelemetry() {
        _telemetry.value = deviceControlEngine.readTelemetry()
    }

    fun refreshInstalledApps() {
        scope.launch {
            val apps = deviceControlEngine.loadInstalledLaunchableApps()
            _installedApps.value = apps
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        _installedApps.value.firstOrNull { it.packageName == pkg }?.let { return it.label }
        return runCatching {
            val info = appContext.packageManager.getApplicationInfo(pkg, 0)
            appContext.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    private fun recomputeResourceMode(foregroundPackage: String?) {
        val cfg = _config.value
        val next = ResourceModeEvaluator.evaluate(
            foregroundPackage = foregroundPackage,
            selectedPackages = cfg.resourceModePackages,
            autoDetectEnabled = cfg.autoDetectResourceApps,
            manualOverride = _manualEcoOverride.value,
            appLabelResolver = ::resolveAppLabel
        )
        _resourceModeState.value = next
    }

    fun toggleManualResourceMode() {
        _manualEcoOverride.value = !_manualEcoOverride.value
        recomputeResourceMode(_resourceModeState.value.activePackage)
    }

    fun setManualResourceMode(enabled: Boolean) {
        _manualEcoOverride.value = enabled
        recomputeResourceMode(_resourceModeState.value.activePackage)
    }

    fun setAutoDetectResourceApps(enabled: Boolean) {
        updateConfig { it.copy(autoDetectResourceApps = enabled) }
        if (enabled && permissionManager.hasUsageStatsPermission()) {
            appDetectionEngine.startMonitoring()
        } else if (!enabled) {
            appDetectionEngine.stopMonitoring()
        }
        recomputeResourceMode(_resourceModeState.value.activePackage)
    }

    fun toggleAppInResourceMode(packageName: String) {
        updateConfig { current ->
            val updated = current.resourceModePackages.toMutableSet()
            if (updated.contains(packageName)) updated.remove(packageName) else updated.add(packageName)
            current.copy(resourceModePackages = updated)
        }
        recomputeResourceMode(_resourceModeState.value.activePackage)
    }

    fun updateTheme(transform: (SonicThemeConfig) -> SonicThemeConfig) {
        updateConfig { current -> current.copy(theme = transform(current.theme)) }
    }

    fun applyTheme(theme: SonicThemeConfig) {
        updateConfig { it.copy(theme = theme) }
    }

    fun saveCustomTheme(theme: SonicThemeConfig) {
        _savedThemes.update { list ->
            val mutable = list.toMutableList()
            val idx = mutable.indexOfFirst { it.id == theme.id }
            if (idx >= 0) mutable[idx] = theme else mutable.add(theme)
            mutable
        }
        persistThemes(_savedThemes.value)
        applyTheme(theme)
    }

    fun duplicateTheme(theme: SonicThemeConfig) {
        val copy = theme.copy(
            id = "theme_${System.currentTimeMillis()}",
            name = "${theme.name.take(28)} Copy"
        )
        saveCustomTheme(copy)
    }

    fun deleteTheme(themeId: String) {
        if (themeId == "sonic_signature") return
        _savedThemes.update { list -> list.filterNot { it.id == themeId } }
        persistThemes(_savedThemes.value)
        if (_config.value.theme.id == themeId) {
            applyTheme(SonicConfigCodec.presetThemes().first())
        }
    }

    fun resetThemeToDefault() {
        applyTheme(SonicThemeConfig())
    }

    fun updateTile(tile: ControlTileConfig) {
        updateConfig { current ->
            val list = current.tiles.toMutableList()
            val idx = list.indexOfFirst { it.id == tile.id }
            if (idx >= 0) list[idx] = tile else list.add(tile)
            current.copy(tiles = list.sortedBy { it.position })
        }
    }

    fun addCustomTile(tile: ControlTileConfig) {
        updateConfig { current ->
            val pos = (current.tiles.maxOfOrNull { it.position } ?: -1) + 1
            current.copy(tiles = current.tiles + tile.copy(position = pos))
        }
    }

    fun removeTile(tileId: String) {
        updateConfig { current ->
            current.copy(tiles = current.tiles.filterNot { it.id == tileId })
        }
    }

    fun moveTile(tileId: String, direction: Int) {
        updateConfig { current ->
            val sorted = current.tiles.sortedBy { it.position }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == tileId }
            val targetIdx = idx + direction
            if (idx >= 0 && targetIdx in sorted.indices) {
                val item = sorted.removeAt(idx)
                sorted.add(targetIdx, item)
                val reindexed = sorted.mapIndexed { i, t -> t.copy(position = i) }
                current.copy(tiles = reindexed)
            } else current
        }
    }

    fun updateWidget(widget: SonicWidgetConfig) {
        updateConfig { current ->
            val list = current.widgets.toMutableList()
            val idx = list.indexOfFirst { it.id == widget.id }
            if (idx >= 0) list[idx] = widget else list.add(widget)
            current.copy(widgets = list.sortedBy { it.position })
        }
    }

    fun addWidget(widget: SonicWidgetConfig) {
        updateConfig { current ->
            val pos = (current.widgets.maxOfOrNull { it.position } ?: -1) + 1
            current.copy(widgets = current.widgets + widget.copy(position = pos))
        }
    }

    fun duplicateWidget(widget: SonicWidgetConfig) {
        val copy = widget.copy(
            id = "w_${System.currentTimeMillis()}",
            title = "${widget.title.take(22)} +"
        )
        addWidget(copy)
    }

    fun removeWidget(widgetId: String) {
        updateConfig { current ->
            current.copy(widgets = current.widgets.filterNot { it.id == widgetId })
        }
    }

    fun moveWidget(widgetId: String, direction: Int) {
        updateConfig { current ->
            val sorted = current.widgets.sortedBy { it.position }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == widgetId }
            val targetIdx = idx + direction
            if (idx >= 0 && targetIdx in sorted.indices) {
                val item = sorted.removeAt(idx)
                sorted.add(targetIdx, item)
                current.copy(widgets = sorted.mapIndexed { i, w -> w.copy(position = i) })
            } else current
        }
    }

    fun saveWidgetAsPreset(widget: SonicWidgetConfig, presetName: String) {
        val preset = widget.copy(
            id = "preset_${System.currentTimeMillis()}",
            presetName = presetName.trim().take(28).ifEmpty { "Custom Preset" }
        )
        _widgetPresets.update { list -> (list + preset).takeLast(20) }
        persistPresets(_widgetPresets.value)
    }

    fun toggleNotificationPackageFilter(packageName: String) {
        updateConfig { current ->
            val set = current.filteredNotificationPackages.toMutableSet()
            if (set.contains(packageName)) set.remove(packageName) else set.add(packageName)
            current.copy(filteredNotificationPackages = set)
        }
    }

    fun updateActiveNotifications(items: List<SonicNotificationItem>) {
        if (_resourceModeState.value.isActive) return
        _activeNotifications.value = items
        if (items.isNotEmpty()) {
            _notificationHistory.update { history ->
                val merged = (items + history).distinctBy { "${it.key}_${it.postTimeMs}" }
                merged.take(60)
            }
        }
    }

    fun clearNotificationHistory() {
        _notificationHistory.value = emptyList()
    }

    fun exportConfigJson(): String = SonicConfigCodec.encodeBundle(_config.value)

    fun importConfigJson(rawJson: String): Result<SonicBundleConfig> {
        val result = SonicConfigCodec.decodeAndValidateBundle(rawJson)
        if (result.isSuccess) {
            val bundle = result.getOrThrow()
            _config.value = bundle
            persistConfig(bundle)
            return result
        }
        // Fallback: check if user imported a standalone Theme JSON object
        val themeResult = SonicConfigCodec.decodeAndValidateTheme(rawJson)
        if (themeResult.isSuccess) {
            val theme = themeResult.getOrThrow()
            saveCustomTheme(theme)
            return Result.success(_config.value)
        }
        return result
    }

    private fun updateConfig(transform: (SonicBundleConfig) -> SonicBundleConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        persistConfig(updated)
    }

    private fun loadInitialConfig(): SonicBundleConfig {
        if (configFile.exists()) {
            val text = runCatching { configFile.readText() }.getOrNull()
            if (!text.isNullOrBlank()) {
                val decoded = SonicConfigCodec.decodeAndValidateBundle(text)
                if (decoded.isSuccess) return decoded.getOrThrow()
            }
        }
        return SonicConfigCodec.defaultBundle()
    }

    private fun persistConfig(bundle: SonicBundleConfig) {
        scope.launch {
            runCatching {
                configFile.writeText(SonicConfigCodec.encodeBundle(bundle))
            }
        }
    }

    private fun loadSavedThemes(): List<SonicThemeConfig> {
        if (themesFile.exists()) {
            val text = runCatching { themesFile.readText() }.getOrNull()
            if (!text.isNullOrBlank()) {
                val parsed = runCatching {
                    val arr = JSONArray(text)
                    (0 until arr.length()).mapNotNull { i ->
                        SonicConfigCodec.decodeAndValidateTheme(arr.getJSONObject(i).toString()).getOrNull()
                    }
                }.getOrNull()
                if (!parsed.isNullOrEmpty()) {
                    val existingIds = parsed.map { it.id }.toSet()
                    val missingPresets = SonicConfigCodec.presetThemes().filterNot { existingIds.contains(it.id) }
                    return parsed + missingPresets
                }
            }
        }
        return SonicConfigCodec.presetThemes()
    }

    private fun persistThemes(themes: List<SonicThemeConfig>) {
        scope.launch {
            runCatching {
                val arr = JSONArray()
                themes.forEach { arr.put(SonicConfigCodec.encodeTheme(it)) }
                themesFile.writeText(arr.toString(2))
            }
        }
    }

    private fun loadSavedPresets(): List<SonicWidgetConfig> {
        if (presetsFile.exists()) {
            val text = runCatching { presetsFile.readText() }.getOrNull()
            if (!text.isNullOrBlank()) {
                val bundle = SonicConfigCodec.decodeAndValidateBundle(text).getOrNull()
                if (bundle != null && bundle.widgets.isNotEmpty()) return bundle.widgets
            }
        }
        return emptyList()
    }

    private fun persistPresets(presets: List<SonicWidgetConfig>) {
        scope.launch {
            runCatching {
                val wrapper = SonicBundleConfig(widgets = presets)
                presetsFile.writeText(SonicConfigCodec.encodeBundle(wrapper))
            }
        }
    }

    companion object {
        @Volatile
        private var instance: SonicRepository? = null

        fun get(context: Context): SonicRepository {
            return instance ?: synchronized(this) {
                instance ?: SonicRepository(context).also { instance = it }
            }
        }
    }
}
