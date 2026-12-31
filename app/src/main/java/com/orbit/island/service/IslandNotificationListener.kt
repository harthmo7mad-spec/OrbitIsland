package com.orbit.island.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.RemoteInput
import com.orbit.island.core.IslandStateManager
import com.orbit.island.core.NotificationParser
import com.orbit.island.model.IslandEvent
import com.orbit.island.model.QuickAction

/**
 * Integrates Orbit Island with:
 * - General app notifications (with quick actions & inline RemoteInput reply)
 * - Cellular & VoIP calls (WhatsApp, Telegram, Messenger, Dialer, etc.)
 * - Timers & Stopwatches (Samsung Clock, Google Clock, Chronometer notifications)
 * - Live Media playback via MediaSessionManager + MediaController callbacks
 */
class IslandNotificationListener : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestMediaController(controllers)
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushCurrentMedia()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushCurrentMedia()
        }

        override fun onSessionDestroyed() {
            activeController?.unregisterCallback(this)
            activeController = null
            IslandStateManager.removeEvent("media_active")
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        IslandStateManager.setNotificationListenerConnected(true)
        setupMediaObserver()
        scanExistingCallsAndTimers()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
        IslandStateManager.setNotificationListenerConnected(false)
        teardownMediaObserver()
        runCatching { requestRebind(ComponentName(this, IslandNotificationListener::class.java)) }
    }

    override fun onDestroy() {
        instance = null
        IslandStateManager.setNotificationListenerConnected(false)
        teardownMediaObserver()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val event = NotificationParser.parse(this, sbn) ?: return
        IslandStateManager.postOrUpdateEvent(event)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        IslandStateManager.removeByNotificationKey(sbn.key)
        // Also remove ongoing call/timer if removed from shade
        val pkg = sbn.packageName
        if (pkg != null) {
            if (sbn.notification.category == Notification.CATEGORY_CALL) {
                IslandStateManager.removeEvent("call_$pkg")
            }
            if (sbn.notification.category == Notification.CATEGORY_ALARM ||
                sbn.notification.category == Notification.CATEGORY_STOPWATCH ||
                pkg == "com.sec.android.app.clockpackage" ||
                pkg == "com.google.android.deskclock"
            ) {
                IslandStateManager.removeEvent("timer_${sbn.key.hashCode()}")
            }
        }
    }

    private fun scanExistingCallsAndTimers() {
        runCatching {
            val active = activeNotifications ?: return
            for (sbn in active) {
                val n = sbn.notification ?: continue
                if (n.category == Notification.CATEGORY_CALL ||
                    n.category == Notification.CATEGORY_ALARM ||
                    n.category == Notification.CATEGORY_STOPWATCH ||
                    sbn.packageName == "com.sec.android.app.clockpackage" ||
                    sbn.packageName == "com.google.android.deskclock"
                ) {
                    NotificationParser.parse(this, sbn)?.let { IslandStateManager.postOrUpdateEvent(it) }
                }
            }
        }
    }

    private fun setupMediaObserver() {
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            mediaSessionManager = msm
            val component = ComponentName(this, IslandNotificationListener::class.java)
            msm.addOnActiveSessionsChangedListener(sessionListener, component)
            bindBestMediaController(msm.getActiveSessions(component))
        }
    }

    private fun teardownMediaObserver() {
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener)
            activeController?.unregisterCallback(mediaCallback)
            activeController = null
        }
    }

    private fun bindBestMediaController(controllers: List<MediaController>?) {
        if (controllers.isNullOrEmpty()) {
            activeController?.unregisterCallback(mediaCallback)
            activeController = null
            IslandStateManager.removeEvent("media_active")
            return
        }
        val preferred = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.first()

        if (activeController?.sessionToken != preferred.sessionToken) {
            activeController?.unregisterCallback(mediaCallback)
            activeController = preferred
            preferred.registerCallback(mediaCallback)
        }
        pushCurrentMedia()
    }

    private fun pushCurrentMedia() {
        val controller = activeController ?: return
        val metadata = controller.metadata ?: return
        val pbState = controller.playbackState
        val isPlaying = pbState?.state == PlaybackState.STATE_PLAYING ||
            pbState?.state == PlaybackState.STATE_BUFFERING

        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: controller.packageName

        val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = pbState?.position?.coerceAtLeast(0L) ?: 0L
        val accent = art?.let { NotificationParser.dominantColor(it) }

        IslandStateManager.postOrUpdateEvent(
            IslandEvent.Media(
                id = "media_active",
                packageName = controller.packageName,
                title = title,
                artist = artist,
                albumArt = art,
                isPlaying = isPlaying,
                positionMs = position,
                durationMs = duration,
                sessionToken = controller.sessionToken,
                contentIntent = controller.sessionActivity,
                accentColor = accent,
                isSimulated = false
            )
        )
    }

    fun toggleMediaPlayPause() {
        val c = activeController ?: return
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) c.transportControls.pause() else c.transportControls.play()
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
    }

    fun getMediaPositionMs(): Long {
        val pb = activeController?.playbackState ?: return 0L
        return pb.position.coerceAtLeast(0L)
    }

    fun dismissNotification(key: String?) {
        if (key.isNullOrBlank()) return
        runCatching { cancelNotification(key) }
    }

    fun sendInlineReply(action: QuickAction, replyText: String): Boolean {
        val androidAction = action.androidAction ?: return false
        val remoteInput = androidAction.remoteInputs?.firstOrNull() ?: return false
        return runCatching {
            val intent = Intent()
            val bundle = Bundle()
            bundle.putCharSequence(remoteInput.resultKey, replyText)
            android.app.RemoteInput.addResultsToIntent(androidAction.remoteInputs, intent, bundle)
            val actionIntent = androidAction.actionIntent ?: return false
            actionIntent.send(this, 0, intent)
            true
        }.getOrDefault(false)
    }

    companion object {
        @Volatile
        var instance: IslandNotificationListener? = null
            private set
    }
}
