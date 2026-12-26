package com.orbit.island.model

import android.app.PendingIntent
import android.graphics.Bitmap
import android.media.session.MediaSession

/**
 * Display modes for the Dynamic Island morphing engine.
 */
enum class IslandVisualMode {
    HIDDEN,
    CAMERA_RING,
    COMPACT,
    SPLIT,
    EXPANDED
}

/**
 * Event categories ordered by default priority.
 */
enum class IslandEventType(val priority: Int) {
    INCOMING_CALL(100),
    TIMER_RINGING(95),
    ACTIVE_CALL(85),
    RINGER_MODE(75),
    NOTIFICATION(70),
    CHARGING(60),
    TIMER_RUNNING(50),
    MEDIA(40)
}

/**
 * Sealed representation of every live activity shown inside Orbit Island.
 */
sealed class IslandEvent {
    abstract val id: String
    abstract val type: IslandEventType
    abstract val timestampMs: Long
    abstract val packageName: String?
    abstract val accentColor: Int?

    data class Media(
        override val id: String = "media_active",
        override val packageName: String?,
        val title: String,
        val artist: String,
        val albumArt: Bitmap?,
        val isPlaying: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val sessionToken: MediaSession.Token? = null,
        val contentIntent: PendingIntent? = null,
        val playPauseAction: PendingIntent? = null,
        val nextAction: PendingIntent? = null,
        val prevAction: PendingIntent? = null,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis(),
        val isSimulated: Boolean = false
    ) : IslandEvent() {
        override val type: IslandEventType = IslandEventType.MEDIA
    }

    data class Call(
        override val id: String,
        override val packageName: String?,
        val appLabel: String,
        val callerName: String,
        val subtitle: String,
        val avatar: Bitmap?,
        val isIncoming: Boolean,
        val isVoip: Boolean,
        val startedAtMs: Long,
        val answerIntent: PendingIntent? = null,
        val declineIntent: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        val muteIntent: PendingIntent? = null,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis(),
        val isSimulated: Boolean = false
    ) : IslandEvent() {
        override val type: IslandEventType =
            if (isIncoming) IslandEventType.INCOMING_CALL else IslandEventType.ACTIVE_CALL
    }

    data class Timer(
        override val id: String,
        override val packageName: String?,
        val label: String,
        /** Target epoch ms for countdown timers, or start epoch ms for stopwatch. */
        val baseTimeMs: Long,
        val totalDurationMs: Long,
        val isCountDown: Boolean,
        val isPaused: Boolean,
        val isRinging: Boolean,
        val pauseResumeIntent: PendingIntent? = null,
        val stopIntent: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis(),
        val isSimulated: Boolean = false
    ) : IslandEvent() {
        override val type: IslandEventType =
            if (isRinging) IslandEventType.TIMER_RINGING else IslandEventType.TIMER_RUNNING
    }

    data class Ringer(
        override val id: String = "ringer_mode",
        val mode: RingerKind,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val type: IslandEventType = IslandEventType.RINGER_MODE
        override val packageName: String? = null
    }

    data class NotificationItem(
        override val id: String,
        val notificationKey: String?,
        override val packageName: String?,
        val appLabel: String,
        val title: String,
        val text: String,
        val appIcon: Bitmap?,
        val largeIcon: Bitmap?,
        val contentIntent: PendingIntent? = null,
        val actions: List<QuickAction> = emptyList(),
        val supportsInlineReply: Boolean = false,
        val replyAction: QuickAction? = null,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis(),
        val isSimulated: Boolean = false
    ) : IslandEvent() {
        override val type: IslandEventType = IslandEventType.NOTIFICATION
    }

    data class Charging(
        override val id: String = "charging_status",
        val percent: Int,
        val isCharging: Boolean,
        val isFastCharging: Boolean,
        override val accentColor: Int? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : IslandEvent() {
        override val type: IslandEventType = IslandEventType.CHARGING
        override val packageName: String? = null
    }
}

enum class RingerKind {
    SILENT,
    VIBRATE,
    NORMAL
}

data class QuickAction(
    val title: String,
    val intent: PendingIntent?,
    val remoteInputKey: String? = null,
    val androidAction: android.app.Notification.Action? = null
)

/**
 * Full user customization configuration — every aspect from basic layout
 * to spring physics, border glow, One UI 8.5 safe zones, and Shizuku options.
 */
data class IslandSettings(
    // Master & language
    val islandEnabled: Boolean = true,
    val languageCode: String = "ar", // "ar" or "en"

    // Geometry & Galaxy S23 One UI 8.5 calibration (in dp)
    val offsetXdp: Float = 0f,
    val offsetYdp: Float = 7f,
    val compactWidthDp: Float = 128f,
    val compactHeightDp: Float = 34f,
    val expandedWidthDp: Float = 356f,
    val expandedCornerRadiusDp: Float = 34f,
    val compactCornerRadiusDp: Float = 22f,
    val cutoutGapDp: Float = 28f,
    val oneUiSafeZoneEnabled: Boolean = true,
    val avoidNowBarZone: Boolean = true,
    val autoCenterToCutout: Boolean = true,
    val hideInLandscape: Boolean = true,
    val showOnLockScreen: Boolean = true,
    val stealthCameraRing: Boolean = false,
    val splitBubbleGapDp: Float = 7f,
    val dualBubbleEnabled: Boolean = true,

    // Visual Theme & Liquid Glass Style
    val usePureAmoledBlack: Boolean = true,
    val backgroundAlpha: Float = 0.98f,
    val borderGlowMode: BorderGlowMode = BorderGlowMode.SUBTLE_GLASS,
    val borderWidthDp: Float = 1.0f,
    val borderOpacity: Float = 0.55f,
    val dynamicAccentFromMedia: Boolean = true,
    val customAccentHex: Long = 0xFF6366F1,
    val textScale: Float = 1.0f,
    val iconScale: Float = 1.0f,
    val showAlbumArtGlow: Boolean = true,
    val waveformStyle: WaveformStyle = WaveformStyle.LIQUID_BARS,

    // Animation & Spring Physics Studio
    val springStiffness: Float = 420f,       // 150 (silky slow) .. 900 (snappy)
    val springDampingRatio: Float = 0.66f,   // 0.42 (bouncy iOS) .. 0.95 (no bounce)
    val morphDurationMs: Int = 340,
    val contentFadeMs: Int = 180,
    val glowPulseSpeed: Float = 1.0f,
    val hapticEnabled: Boolean = true,
    val hapticStyle: HapticStyle = HapticStyle.CRISP,

    // Timings & Auto-collapse
    val notificationAutoHideSec: Int = 6,
    val ringerAutoHideSec: Int = 3,
    val chargingAutoHideSec: Int = 4,
    val expandedAutoCollapseSec: Int = 8,
    val expandNotificationsAutomatically: Boolean = false,
    val expandIncomingCallsAutomatically: Boolean = true,

    // Gestures
    val singleTapAction: GestureAction = GestureAction.EXPAND_OR_OPEN,
    val doubleTapAction: GestureAction = GestureAction.TOGGLE_PLAY_OR_DISMISS,
    val longPressAction: GestureAction = GestureAction.OPEN_APP,
    val swipeHorizontalAction: GestureAction = GestureAction.CYCLE_OR_DISMISS,
    val swipeUpAction: GestureAction = GestureAction.COLLAPSE,

    // Feature Categories
    val enableMedia: Boolean = true,
    val enableCalls: Boolean = true,
    val enableVoipCalls: Boolean = true,
    val enableTimers: Boolean = true,
    val enableRingerMode: Boolean = true,
    val enableNotifications: Boolean = true,
    val enableCharging: Boolean = true,
    val showMediaWhenPaused: Boolean = true,
    val showInlineReply: Boolean = true,
    val showNotificationActions: Boolean = true,

    // App Filter
    val filterMode: AppFilterMode = AppFilterMode.BLACKLIST,
    val filteredPackages: Set<String> = emptySet(),

    // One UI & Now Bar Suppression (Always backed up with guaranteed restore)
    val suppressNowBarChip: Boolean = false,
    val suppressNowBarMusic: Boolean = false,
    val suppressHeadsUpNotifications: Boolean = false,
    val suppressBubbles: Boolean = false,
    val autoRestoreWhenServiceStops: Boolean = true,

    // Shizuku Persistence & Boot
    val shizukuAutoReconnectOnBoot: Boolean = true,
    val shizukuReenableServicesOnBoot: Boolean = true,
    val keepForegroundFallback: Boolean = false
)

enum class BorderGlowMode {
    NONE,
    SUBTLE_GLASS,
    ACCENT_HALO,
    LIQUID_AURORA,
    BREATHING_PULSE
}

enum class WaveformStyle {
    LIQUID_BARS,
    MIRROR_WAVE,
    DOT_EQUALIZER,
    MINIMAL_RING
}

enum class HapticStyle {
    SOFT,
    CRISP,
    HEAVY,
    OFF
}

enum class GestureAction {
    EXPAND_OR_OPEN,
    OPEN_APP,
    EXPAND_ONLY,
    DISMISS,
    COLLAPSE,
    CYCLE_OR_DISMISS,
    TOGGLE_PLAY_OR_DISMISS,
    NONE
}

enum class AppFilterMode {
    BLACKLIST,
    WHITELIST
}

/**
 * Device-calibrated presets so the user can test distinct looks in one tap.
 */
enum class IslandPreset(val id: String) {
    S23_ONE_UI_85("s23_one_ui_85"),
    S23_COMPACT_SAFE("s23_compact_safe"),
    IOS_28_LIQUID("ios_28_liquid"),
    MINIMAL_STEALTH("minimal_stealth")
}
