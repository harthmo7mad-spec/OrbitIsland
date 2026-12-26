package com.orbit.island.core

import android.graphics.Color
import com.orbit.island.model.AppFilterMode
import com.orbit.island.model.IslandEvent
import com.orbit.island.model.IslandEventType
import com.orbit.island.model.IslandSettings
import com.orbit.island.model.IslandVisualMode
import com.orbit.island.model.RingerKind
import com.orbit.island.model.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class IslandUiSnapshot(
    val mode: IslandVisualMode = IslandVisualMode.HIDDEN,
    val primaryEvent: IslandEvent? = null,
    val secondaryEvent: IslandEvent? = null,
    val allEvents: List<IslandEvent> = emptyList(),
    val replyInputOpen: Boolean = false
)

/**
 * Central reactive hub managing all live Dynamic Island activities, priority ordering,
 * dual-bubble split states, auto-collapse timers, and test simulators.
 */
object IslandStateManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val eventsMap = LinkedHashMap<String, IslandEvent>()
    private var pinnedEventId: String? = null
    private var isExpanded = false
    private var replyInputOpen = false

    private val _snapshot = MutableStateFlow(IslandUiSnapshot())
    val snapshot: StateFlow<IslandUiSnapshot> = _snapshot.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _notificationListenerConnected = MutableStateFlow(false)
    val notificationListenerConnected: StateFlow<Boolean> = _notificationListenerConnected.asStateFlow()

    private val autoDismissJobs = HashMap<String, Job>()
    private var autoCollapseJob: Job? = null

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun setNotificationListenerConnected(connected: Boolean) {
        _notificationListenerConnected.value = connected
    }

    fun isPackageAllowed(packageName: String?, settings: IslandSettings): Boolean {
        if (packageName == null) return true
        if (packageName == "com.orbit.island") return true
        val listed = settings.filteredPackages.contains(packageName)
        return when (settings.filterMode) {
            AppFilterMode.BLACKLIST -> !listed
            AppFilterMode.WHITELIST -> if (settings.filteredPackages.isEmpty()) true else listed
        }
    }

    fun postOrUpdateEvent(event: IslandEvent, forceExpand: Boolean = false) {
        val settings = SettingsRepository.settings.value
        if (!settings.islandEnabled) return

        // Category filters
        val categoryEnabled = when (event.type) {
            IslandEventType.MEDIA -> settings.enableMedia
            IslandEventType.ACTIVE_CALL, IslandEventType.INCOMING_CALL -> {
                if (event is IslandEvent.Call && event.isVoip) settings.enableVoipCalls else settings.enableCalls
            }
            IslandEventType.TIMER_RUNNING, IslandEventType.TIMER_RINGING -> settings.enableTimers
            IslandEventType.RINGER_MODE -> settings.enableRingerMode
            IslandEventType.NOTIFICATION -> settings.enableNotifications
            IslandEventType.CHARGING -> settings.enableCharging
        }
        if (!categoryEnabled) return
        if (!isPackageAllowed(event.packageName, settings)) return

        // Hide paused media if user prefers
        if (event is IslandEvent.Media && !event.isPlaying && !settings.showMediaWhenPaused) {
            removeEvent(event.id)
            return
        }

        val isNew = !eventsMap.containsKey(event.id)
        eventsMap[event.id] = event

        // Auto-dismiss transient events
        autoDismissJobs.remove(event.id)?.cancel()
        val dismissSec = when (event.type) {
            IslandEventType.NOTIFICATION -> settings.notificationAutoHideSec
            IslandEventType.RINGER_MODE -> settings.ringerAutoHideSec
            IslandEventType.CHARGING -> settings.chargingAutoHideSec
            else -> 0
        }
        if (dismissSec > 0) {
            autoDismissJobs[event.id] = scope.launch {
                delay(dismissSec * 1000L)
                if (!isExpanded || _snapshot.value.primaryEvent?.id != event.id) {
                    removeEvent(event.id)
                } else {
                    // Wait until collapsed before removing
                    while (isExpanded && _snapshot.value.primaryEvent?.id == event.id) {
                        delay(1000L)
                    }
                    removeEvent(event.id)
                }
            }
        }

        // Auto-expand logic
        if (forceExpand ||
            (event.type == IslandEventType.INCOMING_CALL && settings.expandIncomingCallsAutomatically) ||
            (event.type == IslandEventType.NOTIFICATION && isNew && settings.expandNotificationsAutomatically) ||
            (event.type == IslandEventType.TIMER_RINGING)
        ) {
            pinnedEventId = event.id
            isExpanded = true
            scheduleAutoCollapse(event.type, settings)
        }

        emit()
    }

    fun removeEvent(id: String) {
        autoDismissJobs.remove(id)?.cancel()
        val removed = eventsMap.remove(id) != null
        if (pinnedEventId == id) {
            pinnedEventId = null
            if (isExpanded) {
                isExpanded = false
                replyInputOpen = false
                autoCollapseJob?.cancel()
            }
        }
        if (removed) emit()
    }

    fun removeByNotificationKey(key: String) {
        val ids = eventsMap.values
            .filterIsInstance<IslandEvent.NotificationItem>()
            .filter { it.notificationKey == key }
            .map { it.id }
        ids.forEach { removeEvent(it) }
    }

    fun clearAllTransient() {
        val toRemove = eventsMap.values.filter {
            it.type == IslandEventType.NOTIFICATION ||
                it.type == IslandEventType.RINGER_MODE ||
                it.type == IslandEventType.CHARGING
        }.map { it.id }
        toRemove.forEach { removeEvent(it) }
    }

    fun clearSimulated() {
        val ids = eventsMap.values.filter {
            when (it) {
                is IslandEvent.Media -> it.isSimulated
                is IslandEvent.Call -> it.isSimulated
                is IslandEvent.Timer -> it.isSimulated
                is IslandEvent.NotificationItem -> it.isSimulated
                is IslandEvent.Ringer -> true
                is IslandEvent.Charging -> true
            }
        }.map { it.id }
        ids.forEach { removeEvent(it) }
    }

    fun expand(eventId: String? = null) {
        if (eventsMap.isEmpty()) return
        if (eventId != null && eventsMap.containsKey(eventId)) {
            pinnedEventId = eventId
        }
        isExpanded = true
        val active = resolvePrimary()
        if (active != null) {
            scheduleAutoCollapse(active.type, SettingsRepository.settings.value)
        }
        emit()
    }

    fun collapse() {
        isExpanded = false
        replyInputOpen = false
        autoCollapseJob?.cancel()
        emit()
    }

    fun toggleExpanded() {
        if (isExpanded) collapse() else expand()
    }

    fun setReplyInputOpen(open: Boolean) {
        replyInputOpen = open
        if (open) {
            autoCollapseJob?.cancel()
        } else {
            val active = resolvePrimary()
            if (active != null) scheduleAutoCollapse(active.type, SettingsRepository.settings.value)
        }
        emit()
    }

    fun cyclePrimary() {
        val sorted = sortedEvents()
        if (sorted.size <= 1) return
        val currentIdx = sorted.indexOfFirst { it.id == resolvePrimary()?.id }.coerceAtLeast(0)
        val next = sorted[(currentIdx + 1) % sorted.size]
        pinnedEventId = next.id
        emit()
    }

    fun swapPrimaryAndSecondary() {
        val secondary = _snapshot.value.secondaryEvent ?: return
        pinnedEventId = secondary.id
        emit()
    }

    fun dismissCurrent() {
        val primary = resolvePrimary() ?: return
        removeEvent(primary.id)
    }

    fun toggleSimulatedMediaPlayback() {
        val current = eventsMap["media_active"]
        if (current is IslandEvent.Media) {
            if (current.isSimulated) {
                postOrUpdateEvent(current.copy(isPlaying = !current.isPlaying))
            }
        }
    }

    fun toggleSimulatedTimerPause() {
        val current = eventsMap.values.firstOrNull { it is IslandEvent.Timer && it.isSimulated } as? IslandEvent.Timer
            ?: return
        if (current.isPaused) {
            // resume with remaining estimated time
            postOrUpdateEvent(
                current.copy(
                    isPaused = false,
                    baseTimeMs = System.currentTimeMillis() + 180_000L
                )
            )
        } else {
            postOrUpdateEvent(current.copy(isPaused = true))
        }
    }

    fun refreshVisualState() {
        emit()
    }

    private fun scheduleAutoCollapse(type: IslandEventType, settings: IslandSettings) {
        autoCollapseJob?.cancel()
        // Never auto-collapse ringing call/timer while user hasn't responded
        if (type == IslandEventType.INCOMING_CALL || type == IslandEventType.TIMER_RINGING) return
        val sec = settings.expandedAutoCollapseSec
        if (sec <= 0) return
        autoCollapseJob = scope.launch {
            delay(sec * 1000L)
            if (!replyInputOpen) {
                collapse()
            }
        }
    }

    private fun sortedEvents(): List<IslandEvent> {
        return eventsMap.values.sortedWith(
            compareByDescending<IslandEvent> { it.type.priority }
                .thenByDescending { it.timestampMs }
        )
    }

    private fun resolvePrimary(): IslandEvent? {
        val sorted = sortedEvents()
        if (sorted.isEmpty()) return null
        val pinned = pinnedEventId?.let { id -> sorted.firstOrNull { it.id == id } }
        return pinned ?: sorted.first()
    }

    private fun emit() {
        val settings = SettingsRepository.settings.value
        val sorted = sortedEvents()
        if (!settings.islandEnabled) {
            _snapshot.value = IslandUiSnapshot(mode = IslandVisualMode.HIDDEN)
            return
        }
        val primary = resolvePrimary()
        if (primary == null) {
            _snapshot.value = IslandUiSnapshot(
                mode = if (settings.stealthCameraRing) IslandVisualMode.CAMERA_RING else IslandVisualMode.HIDDEN,
                allEvents = emptyList()
            )
            return
        }
        val secondary = sorted.firstOrNull { it.id != primary.id }
        val mode = when {
            isExpanded -> IslandVisualMode.EXPANDED
            secondary != null && settings.dualBubbleEnabled -> IslandVisualMode.SPLIT
            else -> IslandVisualMode.COMPACT
        }
        _snapshot.value = IslandUiSnapshot(
            mode = mode,
            primaryEvent = primary,
            secondaryEvent = secondary,
            allEvents = sorted,
            replyInputOpen = replyInputOpen
        )
    }

    // --- Built-in Live Simulator Helpers (for instant testing on S23!) ---

    fun simulateMusic() {
        postOrUpdateEvent(
            IslandEvent.Media(
                id = "sim_media",
                packageName = "com.spotify.music",
                title = "Midnight Echoes",
                artist = "Orbit Synth Collective",
                albumArt = null,
                isPlaying = true,
                positionMs = 74_000L,
                durationMs = 218_000L,
                accentColor = Color.parseColor("#8B5CF6"),
                isSimulated = true
            )
        )
    }

    fun simulateCall(isVoip: Boolean) {
        val now = System.currentTimeMillis()
        postOrUpdateEvent(
            IslandEvent.Call(
                id = if (isVoip) "sim_call_voip" else "sim_call_cell",
                packageName = if (isVoip) "com.whatsapp" else "com.samsung.android.dialer",
                appLabel = if (isVoip) "WhatsApp" else "الهاتف",
                callerName = if (isVoip) "أحمد العتيبي" else "سارة محمد",
                subtitle = if (isVoip) "مكالمة واتساب واردة..." else "مكالمة جوال واردة...",
                avatar = null,
                isIncoming = true,
                isVoip = isVoip,
                startedAtMs = now,
                accentColor = if (isVoip) Color.parseColor("#25D366") else Color.parseColor("#22C55E"),
                isSimulated = true
            ),
            forceExpand = true
        )
    }

    fun simulateTimer() {
        val total = 5 * 60 * 1000L
        postOrUpdateEvent(
            IslandEvent.Timer(
                id = "sim_timer",
                packageName = "com.sec.android.app.clockpackage",
                label = "مؤقت القهوة",
                baseTimeMs = System.currentTimeMillis() + total,
                totalDurationMs = total,
                isCountDown = true,
                isPaused = false,
                isRinging = false,
                accentColor = Color.parseColor("#F59E0B"),
                isSimulated = true
            )
        )
    }

    fun simulateNotification() {
        postOrUpdateEvent(
            IslandEvent.NotificationItem(
                id = "sim_notif_${System.currentTimeMillis() % 10000}",
                notificationKey = null,
                packageName = "com.whatsapp",
                appLabel = "WhatsApp",
                title = "خالد",
                text = "جاهز نجرب الجزيرة التفاعلية الجديدة على S23؟ ✨",
                appIcon = null,
                largeIcon = null,
                supportsInlineReply = true,
                accentColor = Color.parseColor("#25D366"),
                isSimulated = true
            )
        )
    }

    fun simulateRinger(mode: RingerKind) {
        postOrUpdateEvent(
            IslandEvent.Ringer(
                mode = mode,
                accentColor = when (mode) {
                    RingerKind.SILENT -> Color.parseColor("#EF4444")
                    RingerKind.VIBRATE -> Color.parseColor("#F59E0B")
                    RingerKind.NORMAL -> Color.parseColor("#10B981")
                }
            )
        )
    }

    fun simulateCharging() {
        postOrUpdateEvent(
            IslandEvent.Charging(
                percent = 84,
                isCharging = true,
                isFastCharging = true,
                accentColor = Color.parseColor("#22C55E")
            )
        )
    }

    fun simulateDualActivity() {
        simulateMusic()
        simulateTimer()
    }
}
