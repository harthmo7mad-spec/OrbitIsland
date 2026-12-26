package com.orbit.island.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.orbit.island.model.SettingsRepository
import com.orbit.island.shizuku.ShizukuManager
import com.orbit.island.shizuku.SystemOverrideManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * One UI Quick Settings Tile for instant one-tap restoration of Now Bar & system notifications.
 */
class RestoreSystemTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        SettingsRepository.init(this)
        ShizukuManager.init(this)
        SystemOverrideManager.init(this)

        CoroutineScope(Dispatchers.Main).launch {
            SettingsRepository.update {
                it.copy(
                    suppressNowBarChip = false,
                    suppressNowBarMusic = false,
                    suppressHeadsUpNotifications = false,
                    suppressBubbles = false
                )
            }
            val msg = SystemOverrideManager.restoreAll(applicationContext)
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
            updateTile()
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val hasBackup = SystemOverrideManager.state.value.hasBackup
        tile.state = if (hasBackup) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (hasBackup) "استعادة Now Bar" else "النظام طبيعي"
        tile.updateTile()
    }
}

class EmergencyRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_EMERGENCY_RESTORE) return
        val appCtx = context.applicationContext
        SettingsRepository.init(appCtx)
        ShizukuManager.init(appCtx)
        SystemOverrideManager.init(appCtx)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SettingsRepository.update {
                    it.copy(
                        suppressNowBarChip = false,
                        suppressNowBarMusic = false,
                        suppressHeadsUpNotifications = false,
                        suppressBubbles = false
                    )
                }
                SystemOverrideManager.restoreAll(appCtx)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_EMERGENCY_RESTORE = "com.orbit.island.ACTION_EMERGENCY_RESTORE"
    }
}
