package com.orbit.island.core

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.orbit.island.model.IslandEvent
import com.orbit.island.model.QuickAction

/**
 * Smart offline parser turning Android / Samsung One UI notifications into
 * structured Dynamic Island events (VoIP/Cellular Calls, Timers/Stopwatches,
 * Media metadata, and rich App Notifications with inline reply support).
 */
object NotificationParser {

    private val VOIP_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.plus",
        "com.facebook.orca",
        "com.instagram.android",
        "com.snapchat.android",
        "com.viber.voip",
        "org.thoughtcrime.securesms", // Signal
        "com.discord",
        "us.zoom.videomeetings",
        "com.google.android.apps.meetings",
        "com.google.android.apps.tachyon", // Meet/Duo
        "com.skype.raider",
        "jp.naver.line.android",
        "com.imo.android.imoim"
    )

    private val DIALER_PACKAGES = setOf(
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.server.telecom"
    )

    private val CLOCK_PACKAGES = setOf(
        "com.sec.android.app.clockpackage",
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.oneplus.deskclock"
    )

    fun parse(context: Context, sbn: StatusBarNotification): IslandEvent? {
        val pkg = sbn.packageName ?: return null
        if (pkg == context.packageName) return null
        val n = sbn.notification ?: return null
        val extras = n.extras ?: return null

        // Skip group summaries without content
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        // Skip media notifications here — MediaSessionManager provides richer control
        if (n.category == Notification.CATEGORY_TRANSPORT || extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) {
            return null
        }

        val appLabel = getAppLabel(context, pkg)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = if (bigText.isNotEmpty()) bigText
        else extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        val largeIcon = extractLargeIcon(context, n)
        val appIcon = extractAppIcon(context, pkg)
        val accent = extractAccent(n, largeIcon ?: appIcon)

        // 1. Calls (Cellular & VoIP like WhatsApp/Telegram/Messenger)
        if (isCallNotification(pkg, n, title, text)) {
            return parseCall(sbn, appLabel, title, text, largeIcon ?: appIcon, accent)
        }

        // 2. Timers / Stopwatches / Ringing Alarms
        if (isTimerNotification(pkg, n, title, text)) {
            return parseTimer(sbn, appLabel, title, text, accent)
        }

        // 3. Regular interactive notification
        if (title.isBlank() && text.isBlank()) return null

        // Ignore silent low-importance system background services
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 &&
            n.category == Notification.CATEGORY_SERVICE
        ) {
            return null
        }

        val actions = extractQuickActions(n)
        val replyAction = actions.firstOrNull { !it.remoteInputKey.isNullOrBlank() }

        return IslandEvent.NotificationItem(
            id = "notif_${sbn.key.hashCode()}",
            notificationKey = sbn.key,
            packageName = pkg,
            appLabel = appLabel,
            title = title.ifBlank { appLabel },
            text = text,
            appIcon = appIcon,
            largeIcon = largeIcon,
            contentIntent = n.contentIntent,
            actions = actions.filter { it.remoteInputKey.isNullOrBlank() }.take(3),
            supportsInlineReply = replyAction != null,
            replyAction = replyAction,
            accentColor = accent,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun isCallNotification(pkg: String, n: Notification, title: String, text: String): Boolean {
        if (n.category == Notification.CATEGORY_CALL) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && n.extras.getString(Notification.EXTRA_TEMPLATE)
                ?.contains("CallStyle") == true
        ) return true
        if (pkg in DIALER_PACKAGES && (n.flags and Notification.FLAG_ONGOING_EVENT != 0)) return true
        if (pkg in VOIP_PACKAGES && n.fullScreenIntent != null) return true
        val lower = "$title $text".lowercase()
        val hasCallKeyword = lower.contains("incoming call") ||
            lower.contains("voice call") ||
            lower.contains("video call") ||
            lower.contains("مكالمة واردة") ||
            lower.contains("مكالمة صوتية") ||
            lower.contains("مكالمة فيديو")
        return pkg in VOIP_PACKAGES && hasCallKeyword && (n.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    private fun parseCall(
        sbn: StatusBarNotification,
        appLabel: String,
        title: String,
        text: String,
        avatar: Bitmap?,
        accent: Int?
    ): IslandEvent.Call {
        val n = sbn.notification
        val actions = n.actions?.toList().orEmpty()
        var answerIntent: android.app.PendingIntent? = null
        var declineIntent: android.app.PendingIntent? = null
        var muteIntent: android.app.PendingIntent? = null

        for (action in actions) {
            val label = action.title?.toString()?.lowercase().orEmpty()
            when {
                label.contains("answer") || label.contains("accept") || label.contains("رد") || label.contains("قبول") ->
                    answerIntent = action.actionIntent
                label.contains("decline") || label.contains("reject") || label.contains("hang") ||
                    label.contains("end") || label.contains("رفض") || label.contains("إنهاء") || label.contains("انهاء") ->
                    declineIntent = action.actionIntent
                label.contains("mute") || label.contains("كتم") ->
                    muteIntent = action.actionIntent
            }
        }

        // Fallback positional guess when CallStyle uses non-standard labels
        if (declineIntent == null && actions.isNotEmpty()) {
            declineIntent = actions.first().actionIntent
        }
        if (answerIntent == null && actions.size >= 2 && n.fullScreenIntent != null) {
            answerIntent = actions[1].actionIntent
        }

        val isIncoming = answerIntent != null ||
            (n.fullScreenIntent != null && !text.contains(":")) ||
            text.lowercase().contains("incoming") ||
            text.contains("واردة")

        val isVoip = sbn.packageName in VOIP_PACKAGES || sbn.packageName !in DIALER_PACKAGES

        return IslandEvent.Call(
            id = "call_${sbn.packageName}",
            packageName = sbn.packageName,
            appLabel = appLabel,
            callerName = title.ifBlank { appLabel },
            subtitle = text.ifBlank { if (isIncoming) "مكالمة واردة..." else "مكالمة جارية" },
            avatar = avatar,
            isIncoming = isIncoming,
            isVoip = isVoip,
            startedAtMs = if (n.`when` > 0) n.`when` else System.currentTimeMillis(),
            answerIntent = answerIntent,
            declineIntent = declineIntent,
            contentIntent = n.contentIntent ?: n.fullScreenIntent,
            muteIntent = muteIntent,
            accentColor = accent ?: Color.parseColor(if (isVoip) "#25D366" else "#22C55E")
        )
    }

    private fun isTimerNotification(pkg: String, n: Notification, title: String, text: String): Boolean {
        if (n.category == Notification.CATEGORY_ALARM) return true
        if (n.category == Notification.CATEGORY_STOPWATCH) return true
        val usesChrono = n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        if (pkg in CLOCK_PACKAGES && (usesChrono || n.flags and Notification.FLAG_ONGOING_EVENT != 0)) {
            return true
        }
        val combined = "$title $text".lowercase()
        val mentionsTimer = combined.contains("timer") || combined.contains("stopwatch") ||
            combined.contains("مؤقت") || combined.contains("ساعة إيقاف")
        return usesChrono && mentionsTimer
    }

    private fun parseTimer(
        sbn: StatusBarNotification,
        appLabel: String,
        title: String,
        text: String,
        accent: Int?
    ): IslandEvent.Timer {
        val n = sbn.notification
        val isCountDown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        } else false

        val isRinging = n.category == Notification.CATEGORY_ALARM &&
            (title.lowercase().contains("time's up") || title.contains("انتهى") || n.fullScreenIntent != null)

        val actions = n.actions?.toList().orEmpty()
        var pauseResume: android.app.PendingIntent? = null
        var stopIntent: android.app.PendingIntent? = null
        for (a in actions) {
            val l = a.title?.toString()?.lowercase().orEmpty()
            when {
                l.contains("pause") || l.contains("resume") || l.contains("start") ||
                    l.contains("إيقاف مؤقت") || l.contains("استئناف") -> pauseResume = a.actionIntent
                l.contains("dismiss") || l.contains("cancel") || l.contains("stop") ||
                    l.contains("delete") || l.contains("reset") || l.contains("إلغاء") ||
                    l.contains("إيقاف") -> stopIntent = a.actionIntent
            }
        }

        val isPaused = text.lowercase().contains("paused") || text.contains("مؤقت") && text.contains("متوقف")
        val targetMs = if (n.`when` > 0) n.`when` else System.currentTimeMillis() + 60_000L
        val estimatedTotal = if (isCountDown && targetMs > System.currentTimeMillis()) {
            (targetMs - System.currentTimeMillis()).coerceAtLeast(60_000L)
        } else 60_000L

        return IslandEvent.Timer(
            id = "timer_${sbn.key.hashCode()}",
            packageName = sbn.packageName,
            label = title.ifBlank { appLabel },
            baseTimeMs = targetMs,
            totalDurationMs = estimatedTotal,
            isCountDown = isCountDown,
            isPaused = isPaused,
            isRinging = isRinging,
            pauseResumeIntent = pauseResume,
            stopIntent = stopIntent,
            contentIntent = n.contentIntent,
            accentColor = accent ?: Color.parseColor(if (isRinging) "#EF4444" else "#F59E0B")
        )
    }

    private fun extractQuickActions(n: Notification): List<QuickAction> {
        val list = mutableListOf<QuickAction>()
        val actions = n.actions ?: return list
        for (a in actions) {
            val remote = a.remoteInputs?.firstOrNull()
            list.add(
                QuickAction(
                    title = a.title?.toString().orEmpty(),
                    intent = a.actionIntent,
                    remoteInputKey = remote?.resultKey,
                    androidAction = a
                )
            )
        }
        return list
    }

    private fun getAppLabel(context: Context, pkg: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
    }

    private fun extractAppIcon(context: Context, pkg: String): Bitmap? {
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            drawableToBitmap(drawable, 96)
        }.getOrNull()
    }

    private fun extractLargeIcon(context: Context, n: Notification): Bitmap? {
        return runCatching {
            val icon: Icon? = n.getLargeIcon()
            icon?.loadDrawable(context)?.let { drawableToBitmap(it, 160) }
        }.getOrNull()
    }

    fun drawableToBitmap(drawable: Drawable, maxSize: Int = 128): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val b = drawable.bitmap
            if (b.width <= maxSize && b.height <= maxSize) return b
            return Bitmap.createScaledBitmap(b, maxSize, maxSize, true)
        }
        val w = drawable.intrinsicWidth.coerceIn(1, maxSize)
        val h = drawable.intrinsicHeight.coerceIn(1, maxSize)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    fun extractAccent(n: Notification, bmp: Bitmap?): Int? {
        if (n.color != Notification.COLOR_DEFAULT && n.color != 0) {
            return n.color
        }
        return bmp?.let { dominantColor(it) }
    }

    fun dominantColor(bitmap: Bitmap): Int? {
        return runCatching {
            val tiny = Bitmap.createScaledBitmap(bitmap, 6, 6, true)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0
            for (x in 0 until tiny.width) {
                for (y in 0 until tiny.height) {
                    val p = tiny.getPixel(x, y)
                    val a = Color.alpha(p)
                    if (a < 180) continue
                    val r = Color.red(p)
                    val g = Color.green(p)
                    val b = Color.blue(p)
                    val max = maxOf(r, g, b)
                    val min = minOf(r, g, b)
                    // Skip near-black and near-white pixels for vivid glow
                    if (max < 45 || min > 235) continue
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
            }
            if (count == 0) return null
            Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
        }.getOrNull()
    }
}
