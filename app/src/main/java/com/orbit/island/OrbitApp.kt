package com.orbit.island

import android.app.Application
import com.orbit.island.model.SettingsRepository
import com.orbit.island.shizuku.ShizukuManager
import com.orbit.island.shizuku.SystemOverrideManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OrbitApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        ShizukuManager.init(this)
        SystemOverrideManager.init(this)

        // Safety watchdog: if user turned all suppression toggles off, ensure any leftover backup is restored
        val s = SettingsRepository.settings.value
        val anySuppressed = s.suppressNowBarChip ||
            s.suppressNowBarMusic ||
            s.suppressHeadsUpNotifications ||
            s.suppressBubbles
        if (!anySuppressed && SystemOverrideManager.state.value.hasBackup) {
            appScope.launch {
                SystemOverrideManager.restoreAll(this@OrbitApp)
            }
        }
    }
}
