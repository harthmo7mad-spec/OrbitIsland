package com.orbit.island.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.orbit.island.model.IslandEvent
import com.orbit.island.model.RingerKind
import com.orbit.island.model.SettingsRepository
import com.orbit.island.service.IslandForegroundService
import com.orbit.island.shizuku.ShizukuManager
import com.orbit.island.shizuku.SystemOverrideManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Listens for Silent / Vibrate / Normal mode switches on Samsung One UI.
 */
class RingerModeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AudioManager.RINGER_MODE_CHANGED_ACTION) return
        val modeInt = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
        val kind = when (modeInt) {
            AudioManager.RINGER_MODE_SILENT -> RingerKind.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerKind.VIBRATE
            else -> RingerKind.NORMAL
        }
        val color = when (kind) {
            RingerKind.SILENT -> Color.parseColor("#EF4444")
            RingerKind.VIBRATE -> Color.parseColor("#F59E0B")
            RingerKind.NORMAL -> Color.parseColor("#10B981")
        }
        IslandStateManager.postOrUpdateEvent(IslandEvent.Ringer(mode = kind, accentColor = color))
    }
}

/**
 * Listens for charger connect / disconnect & fast charging state.
 */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_POWER_CONNECTED && action != Intent.ACTION_POWER_DISCONNECTED) return
        val isCharging = action == Intent.ACTION_POWER_CONNECTED
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        val batteryIntent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val voltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val isFast = isCharging && (plugged == BatteryManager.BATTERY_PLUGGED_AC || voltage >= 4350)

        IslandStateManager.postOrUpdateEvent(
            IslandEvent.Charging(
                percent = pct,
                isCharging = isCharging,
                isFastCharging = isFast,
                accentColor = Color.parseColor(if (isCharging) "#22C55E" else "#94A3B8")
            )
        )
    }
}

/**
 * Auto-recovers Orbit Island (and optionally restores services via Shizuku)
 * after device reboot, shutdown/power-on, or app update.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        val appCtx = context.applicationContext
        SettingsRepository.init(appCtx)
        ShizukuManager.init(appCtx)
        SystemOverrideManager.init(appCtx)

        val settings = SettingsRepository.settings.value
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Guaranteed safety rollback if user disabled overrides before reboot
                val anySuppressed = settings.suppressNowBarChip ||
                    settings.suppressNowBarMusic ||
                    settings.suppressHeadsUpNotifications ||
                    settings.suppressBubbles
                if (!anySuppressed && SystemOverrideManager.state.value.hasBackup) {
                    SystemOverrideManager.restoreAll(appCtx)
                }

                // Shizuku boot recovery
                if (settings.shizukuAutoReconnectOnBoot && ShizukuManager.isRunning() && ShizukuManager.hasPermission()) {
                    if (settings.shizukuReenableServicesOnBoot) {
                        ShizukuManager.ensureIslandServicesEnabled(appCtx)
                    }
                    if (anySuppressed) {
                        SystemOverrideManager.applyDesiredState(appCtx, settings)
                    }
                }

                // Optional foreground keep-alive service
                if (settings.islandEnabled && settings.keepForegroundFallback) {
                    runCatching {
                        val svcIntent = Intent(appCtx, IslandForegroundService::class.java)
                        ContextCompat.startForegroundService(appCtx, svcIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
