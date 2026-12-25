package com.jainaadi098.harpal.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.jainaadi098.harpal.HarPalApp

/**
 * Quick Settings Tile letting the user launch a Har Pal voice call in one tap
 * straight from the Android notification shade.
 */
class HarPalTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val app = applicationContext as? HarPalApp
        qsTile?.apply {
            label = app?.preferences?.getAssistantName() ?: "Har Pal"
            state = if (AlwaysAvailableService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        CallForegroundService.startDirectCall(this)
    }
}
