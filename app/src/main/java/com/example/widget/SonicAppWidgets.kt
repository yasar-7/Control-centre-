package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.SonicRepository
import java.util.Locale

class SonicControlAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val repo = SonicRepository.get(context)
        when (intent.action) {
            ACTION_TOGGLE_TORCH -> {
                repo.deviceControlEngine.toggleFlashlight()
                refreshWidgets(context)
            }
            ACTION_TOGGLE_ECO -> {
                repo.toggleManualResourceMode()
                refreshWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TORCH = "com.example.sonic.widget.TOGGLE_TORCH"
        const val ACTION_TOGGLE_ECO = "com.example.sonic.widget.TOGGLE_ECO"

        fun refreshWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SonicControlAppWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateAll(context, mgr, ids)
            }
        }

        private fun updateAll(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val repo = SonicRepository.get(context)
            repo.refreshTelemetry()
            val t = repo.telemetry.value
            val eco = repo.resourceModeState.value

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_sonic_control)
                views.setTextViewText(R.id.widget_battery, "${t.batteryPercent}%")
                val modeText = if (eco.isActive) "Eco Mode Active" else "${t.networkTypeLabel} • BT ${if (t.isBluetoothEnabled) "On" else "Off"}"
                views.setTextViewText(R.id.widget_status_line, modeText)
                views.setTextViewText(R.id.btn_widget_torch, if (t.isTorchOn) "Torch On" else "Torch")
                views.setTextViewText(R.id.btn_widget_eco, if (eco.isActive) "Eco On" else "Eco")

                val torchPi = PendingIntent.getBroadcast(
                    context,
                    101,
                    Intent(context, SonicControlAppWidgetProvider::class.java).setAction(ACTION_TOGGLE_TORCH),
                    PendingIntent.FLAG_IMMUTABLE
                )
                val ecoPi = PendingIntent.getBroadcast(
                    context,
                    102,
                    Intent(context, SonicControlAppWidgetProvider::class.java).setAction(ACTION_TOGGLE_ECO),
                    PendingIntent.FLAG_IMMUTABLE
                )
                val openPi = PendingIntent.getActivity(
                    context,
                    103,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE
                )

                views.setOnClickPendingIntent(R.id.btn_widget_torch, torchPi)
                views.setOnClickPendingIntent(R.id.btn_widget_eco, ecoPi)
                views.setOnClickPendingIntent(R.id.btn_widget_open, openPi)
                views.setOnClickPendingIntent(R.id.widget_root, openPi)
                mgr.updateAppWidget(id, views)
            }
        }
    }
}

class SonicSystemAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val repo = SonicRepository.get(context)
        repo.refreshTelemetry()
        val t = repo.telemetry.value
        val freeStorageGb = t.availableStorageBytes / (1024f * 1024f * 1024f)
        val availRamGb = t.systemAvailRamMb / 1024f

        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_sonic_system)
            views.setTextViewText(
                R.id.widget_sys_metrics,
                String.format(Locale.US, "Bat: %d%% (%s) • RAM: %.1f GB free", t.batteryPercent, t.chargingSource, availRamGb)
            )
            views.setTextViewText(
                R.id.widget_sys_storage,
                String.format(Locale.US, "Storage: %.1f GB free • %s", freeStorageGb, t.networkTypeLabel)
            )
            val openPi = PendingIntent.getActivity(
                context,
                104,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_sys_root, openPi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
