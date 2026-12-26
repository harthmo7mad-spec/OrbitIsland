package com.orbit.island.model

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local offline-only preferences repository with instant StateFlow updates
 * and JSON backup/restore via clipboard.
 */
object SettingsRepository {
    private const val PREFS_NAME = "orbit_island_prefs"
    private const val KEY_JSON = "settings_json_v1"

    private lateinit var prefs: SharedPreferences
    private val _settings = MutableStateFlow(IslandSettings())
    val settings: StateFlow<IslandSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null)
        if (!raw.isNullOrBlank()) {
            runCatching { decode(raw) }.onSuccess { _settings.value = it }
        }
    }

    fun update(transform: (IslandSettings) -> IslandSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_JSON, encode(updated)).apply()
        }
    }

    fun applyPreset(preset: IslandPreset) {
        update { current ->
            when (preset) {
                IslandPreset.S23_ONE_UI_85 -> current.copy(
                    offsetXdp = 0f,
                    offsetYdp = 7f,
                    compactWidthDp = 128f,
                    compactHeightDp = 34f,
                    expandedWidthDp = 356f,
                    expandedCornerRadiusDp = 34f,
                    compactCornerRadiusDp = 22f,
                    cutoutGapDp = 28f,
                    oneUiSafeZoneEnabled = true,
                    avoidNowBarZone = true,
                    springStiffness = 420f,
                    springDampingRatio = 0.66f,
                    borderGlowMode = BorderGlowMode.SUBTLE_GLASS,
                    waveformStyle = WaveformStyle.LIQUID_BARS,
                    stealthCameraRing = false,
                    backgroundAlpha = 0.98f,
                    borderWidthDp = 1.0f,
                    borderOpacity = 0.55f
                )

                IslandPreset.S23_COMPACT_SAFE -> current.copy(
                    offsetXdp = 0f,
                    offsetYdp = 6f,
                    compactWidthDp = 104f,
                    compactHeightDp = 30f,
                    expandedWidthDp = 342f,
                    expandedCornerRadiusDp = 28f,
                    compactCornerRadiusDp = 18f,
                    cutoutGapDp = 26f,
                    oneUiSafeZoneEnabled = true,
                    avoidNowBarZone = true,
                    springStiffness = 560f,
                    springDampingRatio = 0.78f,
                    borderGlowMode = BorderGlowMode.NONE,
                    stealthCameraRing = false,
                    dualBubbleEnabled = false,
                    borderWidthDp = 0.8f,
                    borderOpacity = 0.35f
                )

                IslandPreset.IOS_28_LIQUID -> current.copy(
                    offsetXdp = 0f,
                    offsetYdp = 8f,
                    compactWidthDp = 142f,
                    compactHeightDp = 36f,
                    expandedWidthDp = 366f,
                    expandedCornerRadiusDp = 38f,
                    compactCornerRadiusDp = 24f,
                    cutoutGapDp = 30f,
                    springStiffness = 340f,
                    springDampingRatio = 0.54f,
                    borderGlowMode = BorderGlowMode.LIQUID_AURORA,
                    waveformStyle = WaveformStyle.MIRROR_WAVE,
                    showAlbumArtGlow = true,
                    dynamicAccentFromMedia = true,
                    dualBubbleEnabled = true,
                    stealthCameraRing = false,
                    backgroundAlpha = 0.96f,
                    borderWidthDp = 1.3f,
                    borderOpacity = 0.78f
                )

                IslandPreset.MINIMAL_STEALTH -> current.copy(
                    offsetXdp = 0f,
                    offsetYdp = 7f,
                    compactWidthDp = 96f,
                    compactHeightDp = 28f,
                    expandedWidthDp = 336f,
                    expandedCornerRadiusDp = 26f,
                    compactCornerRadiusDp = 16f,
                    cutoutGapDp = 24f,
                    springStiffness = 620f,
                    springDampingRatio = 0.85f,
                    borderGlowMode = BorderGlowMode.BREATHING_PULSE,
                    waveformStyle = WaveformStyle.MINIMAL_RING,
                    stealthCameraRing = true,
                    borderWidthDp = 0.9f,
                    borderOpacity = 0.45f
                )
            }
        }
    }

    fun exportJson(): String = encode(_settings.value)

    fun importJson(raw: String): Boolean {
        return runCatching {
            val decoded = decode(raw)
            _settings.value = decoded
            if (::prefs.isInitialized) {
                prefs.edit().putString(KEY_JSON, encode(decoded)).apply()
            }
            true
        }.getOrDefault(false)
    }

    fun resetToDefaults() {
        val currentLang = _settings.value.languageCode
        val defaults = IslandSettings(languageCode = currentLang)
        _settings.value = defaults
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_JSON, encode(defaults)).apply()
        }
    }

    private fun encode(s: IslandSettings): String {
        val obj = JSONObject()
        obj.put("islandEnabled", s.islandEnabled)
        obj.put("languageCode", s.languageCode)
        obj.put("offsetXdp", s.offsetXdp.toDouble())
        obj.put("offsetYdp", s.offsetYdp.toDouble())
        obj.put("compactWidthDp", s.compactWidthDp.toDouble())
        obj.put("compactHeightDp", s.compactHeightDp.toDouble())
        obj.put("expandedWidthDp", s.expandedWidthDp.toDouble())
        obj.put("expandedCornerRadiusDp", s.expandedCornerRadiusDp.toDouble())
        obj.put("compactCornerRadiusDp", s.compactCornerRadiusDp.toDouble())
        obj.put("cutoutGapDp", s.cutoutGapDp.toDouble())
        obj.put("oneUiSafeZoneEnabled", s.oneUiSafeZoneEnabled)
        obj.put("avoidNowBarZone", s.avoidNowBarZone)
        obj.put("autoCenterToCutout", s.autoCenterToCutout)
        obj.put("hideInLandscape", s.hideInLandscape)
        obj.put("showOnLockScreen", s.showOnLockScreen)
        obj.put("stealthCameraRing", s.stealthCameraRing)
        obj.put("splitBubbleGapDp", s.splitBubbleGapDp.toDouble())
        obj.put("dualBubbleEnabled", s.dualBubbleEnabled)
        obj.put("usePureAmoledBlack", s.usePureAmoledBlack)
        obj.put("backgroundAlpha", s.backgroundAlpha.toDouble())
        obj.put("borderGlowMode", s.borderGlowMode.name)
        obj.put("borderWidthDp", s.borderWidthDp.toDouble())
        obj.put("borderOpacity", s.borderOpacity.toDouble())
        obj.put("dynamicAccentFromMedia", s.dynamicAccentFromMedia)
        obj.put("customAccentHex", s.customAccentHex)
        obj.put("textScale", s.textScale.toDouble())
        obj.put("iconScale", s.iconScale.toDouble())
        obj.put("showAlbumArtGlow", s.showAlbumArtGlow)
        obj.put("waveformStyle", s.waveformStyle.name)
        obj.put("springStiffness", s.springStiffness.toDouble())
        obj.put("springDampingRatio", s.springDampingRatio.toDouble())
        obj.put("morphDurationMs", s.morphDurationMs)
        obj.put("contentFadeMs", s.contentFadeMs)
        obj.put("glowPulseSpeed", s.glowPulseSpeed.toDouble())
        obj.put("hapticEnabled", s.hapticEnabled)
        obj.put("hapticStyle", s.hapticStyle.name)
        obj.put("notificationAutoHideSec", s.notificationAutoHideSec)
        obj.put("ringerAutoHideSec", s.ringerAutoHideSec)
        obj.put("chargingAutoHideSec", s.chargingAutoHideSec)
        obj.put("expandedAutoCollapseSec", s.expandedAutoCollapseSec)
        obj.put("expandNotificationsAutomatically", s.expandNotificationsAutomatically)
        obj.put("expandIncomingCallsAutomatically", s.expandIncomingCallsAutomatically)
        obj.put("singleTapAction", s.singleTapAction.name)
        obj.put("doubleTapAction", s.doubleTapAction.name)
        obj.put("longPressAction", s.longPressAction.name)
        obj.put("swipeHorizontalAction", s.swipeHorizontalAction.name)
        obj.put("swipeUpAction", s.swipeUpAction.name)
        obj.put("enableMedia", s.enableMedia)
        obj.put("enableCalls", s.enableCalls)
        obj.put("enableVoipCalls", s.enableVoipCalls)
        obj.put("enableTimers", s.enableTimers)
        obj.put("enableRingerMode", s.enableRingerMode)
        obj.put("enableNotifications", s.enableNotifications)
        obj.put("enableCharging", s.enableCharging)
        obj.put("showMediaWhenPaused", s.showMediaWhenPaused)
        obj.put("showInlineReply", s.showInlineReply)
        obj.put("showNotificationActions", s.showNotificationActions)
        obj.put("filterMode", s.filterMode.name)
        val arr = JSONArray()
        s.filteredPackages.forEach { arr.put(it) }
        obj.put("filteredPackages", arr)
        obj.put("suppressNowBarChip", s.suppressNowBarChip)
        obj.put("suppressNowBarMusic", s.suppressNowBarMusic)
        obj.put("suppressHeadsUpNotifications", s.suppressHeadsUpNotifications)
        obj.put("suppressBubbles", s.suppressBubbles)
        obj.put("autoRestoreWhenServiceStops", s.autoRestoreWhenServiceStops)
        obj.put("shizukuAutoReconnectOnBoot", s.shizukuAutoReconnectOnBoot)
        obj.put("shizukuReenableServicesOnBoot", s.shizukuReenableServicesOnBoot)
        obj.put("keepForegroundFallback", s.keepForegroundFallback)
        return obj.toString()
    }

    private fun decode(raw: String): IslandSettings {
        val o = JSONObject(raw)
        val def = IslandSettings()
        val pkgs = mutableSetOf<String>()
        val arr = o.optJSONArray("filteredPackages")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) pkgs.add(item)
            }
        }
        return IslandSettings(
            islandEnabled = o.optBoolean("islandEnabled", def.islandEnabled),
            languageCode = o.optString("languageCode", def.languageCode),
            offsetXdp = o.optDouble("offsetXdp", def.offsetXdp.toDouble()).toFloat(),
            offsetYdp = o.optDouble("offsetYdp", def.offsetYdp.toDouble()).toFloat(),
            compactWidthDp = o.optDouble("compactWidthDp", def.compactWidthDp.toDouble()).toFloat(),
            compactHeightDp = o.optDouble("compactHeightDp", def.compactHeightDp.toDouble()).toFloat(),
            expandedWidthDp = o.optDouble("expandedWidthDp", def.expandedWidthDp.toDouble()).toFloat(),
            expandedCornerRadiusDp = o.optDouble("expandedCornerRadiusDp", def.expandedCornerRadiusDp.toDouble()).toFloat(),
            compactCornerRadiusDp = o.optDouble("compactCornerRadiusDp", def.compactCornerRadiusDp.toDouble()).toFloat(),
            cutoutGapDp = o.optDouble("cutoutGapDp", def.cutoutGapDp.toDouble()).toFloat(),
            oneUiSafeZoneEnabled = o.optBoolean("oneUiSafeZoneEnabled", def.oneUiSafeZoneEnabled),
            avoidNowBarZone = o.optBoolean("avoidNowBarZone", def.avoidNowBarZone),
            autoCenterToCutout = o.optBoolean("autoCenterToCutout", def.autoCenterToCutout),
            hideInLandscape = o.optBoolean("hideInLandscape", def.hideInLandscape),
            showOnLockScreen = o.optBoolean("showOnLockScreen", def.showOnLockScreen),
            stealthCameraRing = o.optBoolean("stealthCameraRing", def.stealthCameraRing),
            splitBubbleGapDp = o.optDouble("splitBubbleGapDp", def.splitBubbleGapDp.toDouble()).toFloat(),
            dualBubbleEnabled = o.optBoolean("dualBubbleEnabled", def.dualBubbleEnabled),
            usePureAmoledBlack = o.optBoolean("usePureAmoledBlack", def.usePureAmoledBlack),
            backgroundAlpha = o.optDouble("backgroundAlpha", def.backgroundAlpha.toDouble()).toFloat(),
            borderGlowMode = enumOrDefault(o.optString("borderGlowMode"), def.borderGlowMode),
            borderWidthDp = o.optDouble("borderWidthDp", def.borderWidthDp.toDouble()).toFloat(),
            borderOpacity = o.optDouble("borderOpacity", def.borderOpacity.toDouble()).toFloat(),
            dynamicAccentFromMedia = o.optBoolean("dynamicAccentFromMedia", def.dynamicAccentFromMedia),
            customAccentHex = o.optLong("customAccentHex", def.customAccentHex),
            textScale = o.optDouble("textScale", def.textScale.toDouble()).toFloat(),
            iconScale = o.optDouble("iconScale", def.iconScale.toDouble()).toFloat(),
            showAlbumArtGlow = o.optBoolean("showAlbumArtGlow", def.showAlbumArtGlow),
            waveformStyle = enumOrDefault(o.optString("waveformStyle"), def.waveformStyle),
            springStiffness = o.optDouble("springStiffness", def.springStiffness.toDouble()).toFloat(),
            springDampingRatio = o.optDouble("springDampingRatio", def.springDampingRatio.toDouble()).toFloat(),
            morphDurationMs = o.optInt("morphDurationMs", def.morphDurationMs),
            contentFadeMs = o.optInt("contentFadeMs", def.contentFadeMs),
            glowPulseSpeed = o.optDouble("glowPulseSpeed", def.glowPulseSpeed.toDouble()).toFloat(),
            hapticEnabled = o.optBoolean("hapticEnabled", def.hapticEnabled),
            hapticStyle = enumOrDefault(o.optString("hapticStyle"), def.hapticStyle),
            notificationAutoHideSec = o.optInt("notificationAutoHideSec", def.notificationAutoHideSec),
            ringerAutoHideSec = o.optInt("ringerAutoHideSec", def.ringerAutoHideSec),
            chargingAutoHideSec = o.optInt("chargingAutoHideSec", def.chargingAutoHideSec),
            expandedAutoCollapseSec = o.optInt("expandedAutoCollapseSec", def.expandedAutoCollapseSec),
            expandNotificationsAutomatically = o.optBoolean("expandNotificationsAutomatically", def.expandNotificationsAutomatically),
            expandIncomingCallsAutomatically = o.optBoolean("expandIncomingCallsAutomatically", def.expandIncomingCallsAutomatically),
            singleTapAction = enumOrDefault(o.optString("singleTapAction"), def.singleTapAction),
            doubleTapAction = enumOrDefault(o.optString("doubleTapAction"), def.doubleTapAction),
            longPressAction = enumOrDefault(o.optString("longPressAction"), def.longPressAction),
            swipeHorizontalAction = enumOrDefault(o.optString("swipeHorizontalAction"), def.swipeHorizontalAction),
            swipeUpAction = enumOrDefault(o.optString("swipeUpAction"), def.swipeUpAction),
            enableMedia = o.optBoolean("enableMedia", def.enableMedia),
            enableCalls = o.optBoolean("enableCalls", def.enableCalls),
            enableVoipCalls = o.optBoolean("enableVoipCalls", def.enableVoipCalls),
            enableTimers = o.optBoolean("enableTimers", def.enableTimers),
            enableRingerMode = o.optBoolean("enableRingerMode", def.enableRingerMode),
            enableNotifications = o.optBoolean("enableNotifications", def.enableNotifications),
            enableCharging = o.optBoolean("enableCharging", def.enableCharging),
            showMediaWhenPaused = o.optBoolean("showMediaWhenPaused", def.showMediaWhenPaused),
            showInlineReply = o.optBoolean("showInlineReply", def.showInlineReply),
            showNotificationActions = o.optBoolean("showNotificationActions", def.showNotificationActions),
            filterMode = enumOrDefault(o.optString("filterMode"), def.filterMode),
            filteredPackages = pkgs,
            suppressNowBarChip = o.optBoolean("suppressNowBarChip", def.suppressNowBarChip),
            suppressNowBarMusic = o.optBoolean("suppressNowBarMusic", def.suppressNowBarMusic),
            suppressHeadsUpNotifications = o.optBoolean("suppressHeadsUpNotifications", def.suppressHeadsUpNotifications),
            suppressBubbles = o.optBoolean("suppressBubbles", def.suppressBubbles),
            autoRestoreWhenServiceStops = o.optBoolean("autoRestoreWhenServiceStops", def.autoRestoreWhenServiceStops),
            shizukuAutoReconnectOnBoot = o.optBoolean("shizukuAutoReconnectOnBoot", def.shizukuAutoReconnectOnBoot),
            shizukuReenableServicesOnBoot = o.optBoolean("shizukuReenableServicesOnBoot", def.shizukuReenableServicesOnBoot),
            keepForegroundFallback = o.optBoolean("keepForegroundFallback", def.keepForegroundFallback)
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == name } ?: fallback
    }
}
