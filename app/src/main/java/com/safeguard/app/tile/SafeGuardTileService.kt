package com.safeguard.app.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SafeGuardTileService : TileService() {

    @Inject
    lateinit var triggerManager: TriggerManager

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            label = "SafeGuard SOS"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        Log.i(TAG, "Quick Settings SOS tile clicked! Triggering Level 1 alert.")
        triggerManager.triggerDirect(
            level = AlertLevel.LEVEL_1,
            source = TriggerSource.TILE
        )
    }

    companion object {
        private const val TAG = "SafeGuardTileService"
    }
}
