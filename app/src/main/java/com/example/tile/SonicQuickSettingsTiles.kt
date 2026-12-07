package com.example.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.data.SonicRepository
import com.example.service.SonicOverlayService

class SonicControlTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = SonicRepository.get(applicationContext)
        qsTile?.apply {
            state = if (repo.overlayActive.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (repo.overlayActive.value) "Overlay Active" else "Open Panel"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = SonicRepository.get(applicationContext)
        if (repo.permissionManager.hasOverlayPermission()) {
            if (repo.overlayActive.value) {
                val intent = Intent(this, SonicOverlayService::class.java).setAction(SonicOverlayService.ACTION_OPEN_PANEL)
                startService(intent)
            } else {
                repo.setOverlayDesired(true)
                SonicOverlayService.start(this)
            }
        } else {
            val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchActivitySafely(intent)
        }
        onStartListening()
    }

    private fun launchActivitySafely(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(this, 10, intent, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class SonicResourceModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = SonicRepository.get(applicationContext)
        val active = repo.resourceModeState.value.isActive
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (active) "Low Overhead" else "Standard"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = SonicRepository.get(applicationContext)
        repo.toggleManualResourceMode()
        onStartListening()
    }
}

class SonicFlashlightTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = SonicRepository.get(applicationContext)
        repo.refreshTelemetry()
        val on = repo.telemetry.value.isTorchOn
        qsTile?.apply {
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (on) "On" else "Off"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = SonicRepository.get(applicationContext)
        repo.deviceControlEngine.toggleFlashlight()
        onStartListening()
    }
}

class SonicFocusTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val repo = SonicRepository.get(applicationContext)
        repo.refreshTelemetry()
        val dnd = repo.telemetry.value.dndEnabled
        qsTile?.apply {
            state = if (dnd) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (dnd) "DND Active" else "Normal"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val repo = SonicRepository.get(applicationContext)
        repo.deviceControlEngine.toggleDndOrOpenSettings()
        onStartListening()
    }
}
