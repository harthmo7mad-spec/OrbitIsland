package com.orbit.island.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.orbit.island.core.CutoutHelper
import com.orbit.island.core.IslandStateManager
import com.orbit.island.core.PowerConnectionReceiver
import com.orbit.island.core.RingerModeReceiver
import com.orbit.island.model.IslandVisualMode
import com.orbit.island.model.SettingsRepository
import com.orbit.island.shizuku.SystemOverrideManager
import com.orbit.island.ui.overlay.DynamicIslandOverlay
import com.orbit.island.ui.theme.OrbitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * AccessibilityService hosting the floating Jetpack Compose Dynamic Island overlay
 * safely above One UI 8.5 status bar without intercepting touches outside the pill.
 */
class IslandAccessibilityService : AccessibilityService(),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var ringerReceiver: RingerModeReceiver? = null
    private var powerReceiver: PowerConnectionReceiver? = null

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        SettingsRepository.init(this)
        SystemOverrideManager.init(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        IslandStateManager.setAccessibilityConnected(true)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        registerSystemReceivers()
        attachOverlay()
        observeOverlayLayout()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Minimal event type: only tracks orientation / fullscreen changes gently
    }

    override fun onInterrupt() {
        // Required override
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        updateWindowLayout(
            IslandStateManager.snapshot.value.mode,
            IslandStateManager.snapshot.value.replyInputOpen
        )
    }

    override fun onDestroy() {
        instance = null
        IslandStateManager.setAccessibilityConnected(false)

        // Guaranteed safety rollback if user enabled auto-restore on service stop
        if (SettingsRepository.settings.value.autoRestoreWhenServiceStops &&
            SystemOverrideManager.state.value.hasBackup
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                SystemOverrideManager.restoreAll(applicationContext)
            }
        }

        unregisterSystemReceivers()
        detachOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerSystemReceivers() {
        if (ringerReceiver == null) {
            ringerReceiver = RingerModeReceiver()
            androidx.core.content.ContextCompat.registerReceiver(
                this,
                ringerReceiver,
                IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION),
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
        }
        if (powerReceiver == null) {
            powerReceiver = PowerConnectionReceiver()
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            androidx.core.content.ContextCompat.registerReceiver(
                this,
                powerReceiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
        }
    }

    private fun unregisterSystemReceivers() {
        ringerReceiver?.let { runCatching { unregisterReceiver(it) } }
        powerReceiver?.let { runCatching { unregisterReceiver(it) } }
        ringerReceiver = null
        powerReceiver = null
    }

    private fun attachOverlay() {
        if (overlayView != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandAccessibilityService)
            setViewTreeSavedStateRegistryOwner(this@IslandAccessibilityService)
            setViewTreeViewModelStoreOwner(this@IslandAccessibilityService)
            setContent {
                val settings by SettingsRepository.settings.collectAsState()
                val snapshot by IslandStateManager.snapshot.collectAsState()
                OrbitTheme {
                    DynamicIslandOverlay(
                        snapshot = snapshot,
                        settings = settings,
                        isPreview = false
                    )
                }
            }
        }
        overlayView = view
        runCatching { wm.addView(view, params) }
        updateWindowLayout(IslandStateManager.snapshot.value.mode, false)
    }

    private fun detachOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager?.removeViewImmediate(view) }
        overlayView = null
        layoutParams = null
    }

    private fun observeOverlayLayout() {
        serviceScope.launch {
            IslandStateManager.snapshot.collectLatest { snap ->
                updateWindowLayout(snap.mode, snap.replyInputOpen)
            }
        }
        serviceScope.launch {
            SettingsRepository.settings.collectLatest {
                updateWindowLayout(
                    IslandStateManager.snapshot.value.mode,
                    IslandStateManager.snapshot.value.replyInputOpen
                )
            }
        }
    }

    private fun updateWindowLayout(mode: IslandVisualMode, needsKeyboard: Boolean) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        val settings = SettingsRepository.settings.value
        val density = resources.displayMetrics.density
        val cutout = CutoutHelper.measure(this)

        val hideNow = !settings.islandEnabled ||
            mode == IslandVisualMode.HIDDEN ||
            (cutout.isLandscape && settings.hideInLandscape)

        if (hideNow) {
            params.width = 0
            params.height = 0
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        } else {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT

            val xCutout = if (settings.autoCenterToCutout) cutout.centerXpx else 0
            params.x = xCutout + (settings.offsetXdp * density).toInt()
            params.y = (settings.offsetYdp * density).toInt()

            var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

            // Only steal focus when user actively taps inline reply field
            if (!needsKeyboard) {
                flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
            if (mode == IslandVisualMode.CAMERA_RING) {
                flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            params.flags = flags
        }

        runCatching { wm.updateViewLayout(view, params) }
    }

    companion object {
        @Volatile
        var instance: IslandAccessibilityService? = null
            private set
    }
}
