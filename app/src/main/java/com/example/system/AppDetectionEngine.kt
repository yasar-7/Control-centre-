package com.example.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import com.example.model.ResourceModeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware foreground application detector powered strictly by UsageStatsManager.
 * - Avoids AccessibilityService abuse.
 * - Pauses automatically when screen is locked/off or permission is revoked.
 * - Uses adaptive interval checking rather than aggressive high-frequency loops.
 */
class AppDetectionEngine(
    private val context: Context,
    private val permissionManager: PermissionManager,
    private val onForegroundPackageChanged: (String?) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private var monitorJob: Job? = null
    private var receiverRegistered = false
    private var isScreenInteractive = true
    private var lastDetectedPackage: String? = null

    private val _isMonitoring = MutableStateFlow(false)
    val isMonitoring: StateFlow<Boolean> = _isMonitoring.asStateFlow()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                }
            }
        }
    }

    fun startMonitoring() {
        if (monitorJob?.isActive == true) return
        isScreenInteractive = runCatching { powerManager?.isInteractive == true }.getOrDefault(true)
        registerScreenReceiver()
        _isMonitoring.value = true

        monitorJob = scope.launch {
            while (isActive) {
                if (!permissionManager.hasUsageStatsPermission()) {
                    if (lastDetectedPackage != null) {
                        lastDetectedPackage = null
                        onForegroundPackageChanged(null)
                    }
                    delay(5_000L)
                    continue
                }

                if (!isScreenInteractive) {
                    delay(4_000L)
                    continue
                }

                val currentPkg = queryRecentForegroundPackage()
                if (currentPkg != null && currentPkg != lastDetectedPackage) {
                    lastDetectedPackage = currentPkg
                    onForegroundPackageChanged(currentPkg)
                }

                // Longer interval when already in a selected app to minimize SONIC CPU overhead
                delay(2_500L)
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        _isMonitoring.value = false
        unregisterScreenReceiver()
    }

    fun evaluateNow(): String? {
        if (!permissionManager.hasUsageStatsPermission()) return null
        val pkg = queryRecentForegroundPackage()
        if (pkg != null && pkg != lastDetectedPackage) {
            lastDetectedPackage = pkg
            onForegroundPackageChanged(pkg)
        }
        return pkg
    }

    private fun queryRecentForegroundPackage(): String? {
        val usm = usageStatsManager ?: return null
        val endTime = System.currentTimeMillis()
        val beginTime = endTime - 15_000L
        return runCatching {
            val events = usm.queryEvents(beginTime, endTime)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTime = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForegroundEvent = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                        @Suppress("DEPRECATION")
                        (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND))
                if (isForegroundEvent && event.timeStamp >= latestTime) {
                    latestTime = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            latestPkg
        }.getOrNull()
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(screenReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        runCatching {
            context.unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
    }
}

object ResourceModeEvaluator {
    fun evaluate(
        foregroundPackage: String?,
        selectedPackages: Set<String>,
        autoDetectEnabled: Boolean,
        manualOverride: Boolean,
        appLabelResolver: (String) -> String
    ): ResourceModeState {
        if (manualOverride) {
            return ResourceModeState(
                isActive = true,
                manualOverride = true,
                activePackage = foregroundPackage,
                activeAppName = foregroundPackage?.let(appLabelResolver),
                reason = "Manual Resource Mode enabled"
            )
        }
        if (autoDetectEnabled && foregroundPackage != null && selectedPackages.contains(foregroundPackage)) {
            val label = appLabelResolver(foregroundPackage)
            return ResourceModeState(
                isActive = true,
                manualOverride = false,
                activePackage = foregroundPackage,
                activeAppName = label,
                reason = "Auto-optimized for $label"
            )
        }
        return ResourceModeState(
            isActive = false,
            manualOverride = false,
            activePackage = foregroundPackage,
            activeAppName = null,
            reason = "Normal SONIC operation"
        )
    }
}
