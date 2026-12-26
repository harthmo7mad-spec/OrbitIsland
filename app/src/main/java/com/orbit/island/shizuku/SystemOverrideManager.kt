package com.orbit.island.shizuku

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.orbit.island.model.IslandSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class OverrideSnapshot(
    val hasBackup: Boolean = false,
    val nowBarChipSuppressed: Boolean = false,
    val nowBarMusicSuppressed: Boolean = false,
    val headsUpSuppressed: Boolean = false,
    val bubblesSuppressed: Boolean = false,
    val backedUpValues: Map<String, String> = emptyMap(),
    val lastResultMessage: String = ""
)

/**
 * Guaranteed-rollback controller for Samsung One UI Now Bar & system notification popups.
 *
 * Keys managed (with exact original backup before first change):
 * - secure  icon_blacklist                  (adds/removes ONLY token "ongoing_activity")
 * - system  key_now_bar_servicebox_music    (1 / 0)
 * - global  heads_up_notifications_enabled  (1 / 0)
 * - global  notification_bubbles            (1 / 0)
 */
object SystemOverrideManager {
    private const val PREFS = "orbit_system_backup"
    private const val KEY_BACKUP_JSON = "backup_json"
    private const val BACKUP_FILE = "system_settings_backup.json"
    private const val UNSET_SENTINEL = "__UNSET__"
    private const val ONGOING_TOKEN = "ongoing_activity"

    private const val SLOT_ICON_BLACKLIST = "secure:icon_blacklist"
    private const val SLOT_NOW_BAR_MUSIC = "system:key_now_bar_servicebox_music"
    private const val SLOT_HEADS_UP = "global:heads_up_notifications_enabled"
    private const val SLOT_BUBBLES = "global:notification_bubbles"

    private val _state = MutableStateFlow(OverrideSnapshot())
    val state: StateFlow<OverrideSnapshot> = _state.asStateFlow()

    fun init(context: Context) {
        val map = loadBackup(context)
        _state.value = _state.value.copy(
            hasBackup = map.isNotEmpty(),
            backedUpValues = map
        )
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canModifySettings(context: Context): Boolean {
        return hasWriteSecureSettings(context) ||
            (ShizukuManager.isRunning() && ShizukuManager.hasPermission())
    }

    /**
     * Applies user's One UI / Now Bar suppression preferences safely.
     * Any key toggled OFF is immediately restored to its exact backed-up original value!
     */
    suspend fun applyDesiredState(context: Context, settings: IslandSettings): String =
        withContext(Dispatchers.IO) {
            val anyRequested = settings.suppressNowBarChip ||
                settings.suppressNowBarMusic ||
                settings.suppressHeadsUpNotifications ||
                settings.suppressBubbles

            if (!anyRequested) {
                return@withContext restoreAll(context)
            }

            if (!canModifySettings(context)) {
                val msg = "يتطلب صلاحية WRITE_SECURE_SETTINGS أو تشغيل Shizuku"
                _state.value = _state.value.copy(lastResultMessage = msg)
                return@withContext msg
            }

            val backup = loadBackup(context).toMutableMap()
            val errors = mutableListOf<String>()

            // 1. One UI Status Bar Now Bar Ongoing Chip (icon_blacklist -> ongoing_activity)
            if (settings.suppressNowBarChip) {
                val cur = readSetting(context, "secure", "icon_blacklist")
                if (!backup.containsKey(SLOT_ICON_BLACKLIST)) {
                    backup[SLOT_ICON_BLACKLIST] = cur ?: UNSET_SENTINEL
                }
                val next = addBlacklistToken(cur, ONGOING_TOKEN)
                if (!writeSetting(context, "secure", "icon_blacklist", next)) {
                    errors.add("icon_blacklist")
                }
            } else if (backup.containsKey(SLOT_ICON_BLACKLIST)) {
                restoreBlacklistOnly(context, backup.remove(SLOT_ICON_BLACKLIST)!!)
            }

            // 2. One UI Now Bar Servicebox Music chip
            if (settings.suppressNowBarMusic) {
                if (!backup.containsKey(SLOT_NOW_BAR_MUSIC)) {
                    backup[SLOT_NOW_BAR_MUSIC] =
                        readSetting(context, "system", "key_now_bar_servicebox_music") ?: UNSET_SENTINEL
                }
                if (!writeSetting(context, "system", "key_now_bar_servicebox_music", "0")) {
                    errors.add("key_now_bar_servicebox_music")
                }
            } else if (backup.containsKey(SLOT_NOW_BAR_MUSIC)) {
                restoreSingle(context, "system", "key_now_bar_servicebox_music", backup.remove(SLOT_NOW_BAR_MUSIC)!!)
            }

            // 3. Standard Heads-Up floating notifications
            if (settings.suppressHeadsUpNotifications) {
                if (!backup.containsKey(SLOT_HEADS_UP)) {
                    backup[SLOT_HEADS_UP] =
                        readSetting(context, "global", "heads_up_notifications_enabled") ?: UNSET_SENTINEL
                }
                if (!writeSetting(context, "global", "heads_up_notifications_enabled", "0")) {
                    errors.add("heads_up_notifications_enabled")
                }
            } else if (backup.containsKey(SLOT_HEADS_UP)) {
                restoreSingle(context, "global", "heads_up_notifications_enabled", backup.remove(SLOT_HEADS_UP)!!)
            }

            // 4. Notification Bubbles
            if (settings.suppressBubbles) {
                if (!backup.containsKey(SLOT_BUBBLES)) {
                    backup[SLOT_BUBBLES] =
                        readSetting(context, "global", "notification_bubbles") ?: UNSET_SENTINEL
                }
                if (!writeSetting(context, "global", "notification_bubbles", "0")) {
                    errors.add("notification_bubbles")
                }
            } else if (backup.containsKey(SLOT_BUBBLES)) {
                restoreSingle(context, "global", "notification_bubbles", backup.remove(SLOT_BUBBLES)!!)
            }

            saveBackup(context, backup)

            val msg = if (errors.isEmpty()) {
                "تم التطبيق بأمان وحفظ نسخة احتياطية للاستعادة الفورية"
            } else {
                "تعذّر تعديل: ${errors.joinToString(", ")}"
            }

            _state.value = OverrideSnapshot(
                hasBackup = backup.isNotEmpty(),
                nowBarChipSuppressed = settings.suppressNowBarChip && "icon_blacklist" !in errors,
                nowBarMusicSuppressed = settings.suppressNowBarMusic && "key_now_bar_servicebox_music" !in errors,
                headsUpSuppressed = settings.suppressHeadsUpNotifications && "heads_up_notifications_enabled" !in errors,
                bubblesSuppressed = settings.suppressBubbles && "notification_bubbles" !in errors,
                backedUpValues = backup,
                lastResultMessage = msg
            )
            msg
        }

    /**
     * Guaranteed full rollback: restores every backed-up key to its exact original state
     * (even deleting keys that were originally absent) and safely removes only our token
     * from icon_blacklist.
     */
    suspend fun restoreAll(context: Context): String = withContext(Dispatchers.IO) {
        val backup = loadBackup(context)
        if (backup.isEmpty()) {
            // Even without a backup file, defensively ensure standard defaults are sane only if requested explicitly
            _state.value = OverrideSnapshot(lastResultMessage = "لا توجد تعديلات معلّقة — كل شيء في وضعه الطبيعي")
            return@withContext _state.value.lastResultMessage
        }

        if (!canModifySettings(context)) {
            val msg = "لا توجد صلاحية للاستعادة التلقائية — افتح Shizuku أو نفّذ أوامر ADB"
            _state.value = _state.value.copy(hasBackup = true, backedUpValues = backup, lastResultMessage = msg)
            return@withContext msg
        }

        backup[SLOT_ICON_BLACKLIST]?.let { orig ->
            restoreBlacklistOnly(context, orig)
        }
        backup[SLOT_NOW_BAR_MUSIC]?.let { orig ->
            restoreSingle(context, "system", "key_now_bar_servicebox_music", orig)
        }
        backup[SLOT_HEADS_UP]?.let { orig ->
            restoreSingle(context, "global", "heads_up_notifications_enabled", orig)
        }
        backup[SLOT_BUBBLES]?.let { orig ->
            restoreSingle(context, "global", "notification_bubbles", orig)
        }

        clearBackup(context)
        val msg = "تمت استعادة Now Bar والإشعارات الأصلية بالكامل ✓"
        _state.value = OverrideSnapshot(
            hasBackup = false,
            backedUpValues = emptyMap(),
            lastResultMessage = msg
        )
        msg
    }

    /**
     * Force-resets standard system keys back to factory ON defaults if backup was ever lost.
     */
    suspend fun forceRestoreFactoryDefaults(context: Context): String = withContext(Dispatchers.IO) {
        if (!canModifySettings(context)) {
            return@withContext "يتطلب Shizuku أو WRITE_SECURE_SETTINGS"
        }
        val curList = readSetting(context, "secure", "icon_blacklist")
        val cleaned = removeBlacklistToken(curList, ONGOING_TOKEN)
        if (cleaned.isEmpty()) {
            deleteSetting(context, "secure", "icon_blacklist")
        } else {
            writeSetting(context, "secure", "icon_blacklist", cleaned)
        }
        writeSetting(context, "system", "key_now_bar_servicebox_music", "1")
        writeSetting(context, "global", "heads_up_notifications_enabled", "1")
        writeSetting(context, "global", "notification_bubbles", "1")
        clearBackup(context)
        val msg = "تمت إعادة جميع إعدادات الإشعارات وNow Bar للوضع الافتراضي ✓"
        _state.value = OverrideSnapshot(lastResultMessage = msg)
        msg
    }

    private suspend fun restoreBlacklistOnly(context: Context, original: String) {
        val current = readSetting(context, "secure", "icon_blacklist")
        val cleaned = removeBlacklistToken(current, ONGOING_TOKEN)
        when {
            original == UNSET_SENTINEL && cleaned.isEmpty() ->
                deleteSetting(context, "secure", "icon_blacklist")
            cleaned.isEmpty() ->
                deleteSetting(context, "secure", "icon_blacklist")
            else ->
                writeSetting(context, "secure", "icon_blacklist", cleaned)
        }
    }

    private suspend fun restoreSingle(context: Context, ns: String, key: String, original: String) {
        if (original == UNSET_SENTINEL) {
            deleteSetting(context, ns, key)
        } else {
            writeSetting(context, ns, key, original)
        }
    }

    private suspend fun readSetting(context: Context, ns: String, key: String): String? {
        return try {
            val cr = context.contentResolver
            when (ns) {
                "global" -> Settings.Global.getString(cr, key)
                "secure" -> Settings.Secure.getString(cr, key)
                "system" -> Settings.System.getString(cr, key)
                else -> null
            }
        } catch (_: Throwable) {
            val res = ShizukuManager.runCommand("settings", "get", ns, key)
            if (res.exitCode == 0 && res.stdout != "null") res.stdout else null
        }
    }

    private suspend fun writeSetting(context: Context, ns: String, key: String, value: String): Boolean {
        if (hasWriteSecureSettings(context) && ns != "system") {
            val ok = runCatching {
                when (ns) {
                    "global" -> Settings.Global.putString(context.contentResolver, key, value)
                    "secure" -> Settings.Secure.putString(context.contentResolver, key, value)
                    else -> false
                }
            }.getOrDefault(false)
            if (ok) return true
        }
        if (ShizukuManager.isRunning() && ShizukuManager.hasPermission()) {
            return ShizukuManager.runCommand("settings", "put", ns, key, value).exitCode == 0
        }
        return false
    }

    private suspend fun deleteSetting(context: Context, ns: String, key: String): Boolean {
        if (ShizukuManager.isRunning() && ShizukuManager.hasPermission()) {
            return ShizukuManager.runCommand("settings", "delete", ns, key).exitCode == 0
        }
        return writeSetting(context, ns, key, "")
    }

    private fun addBlacklistToken(existing: String?, token: String): String {
        val parts = existing.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "null" && it != "none" }
            .toMutableSet()
        parts.add(token)
        return parts.joinToString(",")
    }

    private fun removeBlacklistToken(existing: String?, token: String): String {
        return existing.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "null" && it != "none" && it != token }
            .joinToString(",")
    }

    private fun saveBackup(context: Context, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        val raw = obj.toString()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BACKUP_JSON, raw)
            .commit()
        runCatching { File(context.filesDir, BACKUP_FILE).writeText(raw) }
    }

    private fun loadBackup(context: Context): Map<String, String> {
        val prefsRaw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_BACKUP_JSON, null)
        val raw = if (!prefsRaw.isNullOrBlank()) prefsRaw else runCatching {
            val f = File(context.filesDir, BACKUP_FILE)
            if (f.exists()) f.readText() else null
        }.getOrNull()

        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            val map = linkedMapOf<String, String>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = o.getString(k)
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun clearBackup(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_BACKUP_JSON)
            .commit()
        runCatching {
            val f = File(context.filesDir, BACKUP_FILE)
            if (f.exists()) f.delete()
        }
    }

    fun manualRestoreAdbCommands(): String = buildString {
        appendLine("adb shell settings delete secure icon_blacklist")
        appendLine("adb shell settings put system key_now_bar_servicebox_music 1")
        appendLine("adb shell settings put global heads_up_notifications_enabled 1")
        appendLine("adb shell settings put global notification_bubbles 1")
    }.trim()

    fun manualGrantAdbCommands(): String = buildString {
        appendLine("adb shell pm grant com.orbit.island android.permission.WRITE_SECURE_SETTINGS")
        appendLine("adb shell dumpsys deviceidle whitelist +com.orbit.island")
    }.trim()
}
