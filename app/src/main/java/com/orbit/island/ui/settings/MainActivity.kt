package com.orbit.island.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.orbit.island.core.IslandStateManager
import com.orbit.island.model.AppFilterMode
import com.orbit.island.model.BorderGlowMode
import com.orbit.island.model.GestureAction
import com.orbit.island.model.HapticStyle
import com.orbit.island.model.IslandPreset
import com.orbit.island.model.IslandSettings
import com.orbit.island.model.RingerKind
import com.orbit.island.model.SettingsRepository
import com.orbit.island.model.WaveformStyle
import com.orbit.island.service.IslandAccessibilityService
import com.orbit.island.service.IslandForegroundService
import com.orbit.island.service.IslandNotificationListener
import com.orbit.island.shizuku.ShizukuManager
import com.orbit.island.shizuku.SystemOverrideManager
import com.orbit.island.ui.overlay.DynamicIslandOverlay
import com.orbit.island.ui.theme.OrbitColors
import com.orbit.island.ui.theme.OrbitTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* refreshed automatically */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsRepository.init(this)
        ShizukuManager.init(this)
        SystemOverrideManager.init(this)

        // Handle emergency restore app shortcut
        if (intent?.action == "com.orbit.island.ACTION_EMERGENCY_RESTORE_UI") {
            SettingsRepository.update {
                it.copy(
                    suppressNowBarChip = false,
                    suppressNowBarMusic = false,
                    suppressHeadsUpNotifications = false,
                    suppressBubbles = false
                )
            }
            kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                val msg = SystemOverrideManager.restoreAll(applicationContext)
                Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show()
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val settings by SettingsRepository.settings.collectAsState()
            val dir = if (settings.languageCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                OrbitTheme {
                    OrbitDashboard(settings)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ShizukuManager.refreshStatus()
        SystemOverrideManager.init(this)
    }
}

private enum class OrbitTab(val icon: ImageVector, val labelAr: String, val labelEn: String) {
    HOME(Icons.Rounded.Home, "الرئيسية", "Home"),
    STUDIO(Icons.Rounded.Animation, "التصميم", "Motion"),
    APPS(Icons.Rounded.TouchApp, "التفاعل", "Apps"),
    SYSTEM(Icons.Rounded.Security, "النظام", "System")
}

@Composable
private fun OrbitDashboard(settings: IslandSettings) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val isAr = settings.languageCode == "ar"

    Scaffold(
        containerColor = OrbitColors.BgAmoled,
        bottomBar = {
            NavigationBar(
                containerColor = OrbitColors.BgDeep,
                tonalElevation = 0.dp
            ) {
                OrbitTab.entries.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(if (isAr) tab.labelAr else tab.labelEn, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OrbitColors.PrimaryBright,
                            selectedTextColor = OrbitColors.PrimaryBright,
                            indicatorColor = OrbitColors.Primary.copy(alpha = 0.16f),
                            unselectedIconColor = OrbitColors.TextMuted,
                            unselectedTextColor = OrbitColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> HomeTab(settings, isAr)
                1 -> StudioTab(settings, isAr)
                2 -> InteractionsTab(settings, isAr)
                3 -> SystemShizukuTab(settings, isAr)
            }
        }
    }
}

@Composable
private fun HomeTab(settings: IslandSettings, isAr: Boolean) {
    val context = LocalContext.current
    val snapshot by IslandStateManager.snapshot.collectAsState()
    val accOk = isAccessibilityEnabled(context) || IslandStateManager.accessibilityConnected.collectAsState().value
    val nlsOk = isNotificationListenerEnabled(context) || IslandStateManager.notificationListenerConnected.collectAsState().value
    val overlayOk = Settings.canDrawOverlays(context)
    val batteryOk = isIgnoringBatteryOptimizations(context)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + privacy badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isAr) "جزيرة أوربت" else "Orbit Island",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isAr) "مُحسّنة لـ Galaxy S23 • One UI 8.5" else "Tuned for Galaxy S23 • One UI 8.5",
                        color = OrbitColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OrbitColors.Emerald.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = OrbitColors.Emerald, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isAr) "بدون إنترنت" else "Offline",
                        color = OrbitColors.Emerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Live Simulated Galaxy S23 Top Status Bar & Preview Island
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0A0E18),
                border = BorderStroke(1.dp, OrbitColors.Primary.copy(alpha = 0.30f))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF141B2D), Color(0xFF070A12))
                                ),
                                RoundedCornerShape(18.dp)
                            )
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Simulated One UI 8.5 status bar flanks (time on left, battery on right)
                        if (snapshot.mode.name != "EXPANDED") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("9:41", color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("5G  84%", color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                            }
                        }
                        DynamicIslandOverlay(
                            snapshot = snapshot,
                            settings = settings,
                            isPreview = true
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OrbitToggleRow(
                        title = if (isAr) "تفعيل الجزيرة التفاعلية" else "Enable Dynamic Island",
                        subtitle = if (isAr) "انقر على أزرار المحاكاة بالأسفل للتجربة الفورية" else "Tap any simulator button below to test instantly",
                        checked = settings.islandEnabled,
                        onCheckedChange = { enabled ->
                            SettingsRepository.update { it.copy(islandEnabled = enabled) }
                            IslandStateManager.refreshVisualState()
                        }
                    )
                }
            }
        }

        // Permissions Checklist
        item {
            OrbitCard(
                title = if (isAr) "الصلاحيات المطلوبة" else "Required Permissions",
                subtitle = if (isAr) "يعمل التطبيق محلياً بالكامل بدون أي صلاحية إنترنت" else "100% local — zero network permissions declared",
                icon = Icons.Rounded.AccessibilityNew,
                accent = OrbitColors.Cyan
            ) {
                PermissionRow(
                    title = if (isAr) "خدمة إمكانية الوصول (لعرض الجزيرة)" else "Accessibility Service (Overlay)",
                    granted = accOk,
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
                PermissionRow(
                    title = if (isAr) "الوصول إلى الإشعارات (موسيقى/مكالمات/مؤقتات)" else "Notification Access (Media/Calls/Timers)",
                    granted = nlsOk,
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
                PermissionRow(
                    title = if (isAr) "استثناء من تحسين البطارية (مهم لـ One UI)" else "Battery Exemption (Samsung One UI)",
                    granted = batteryOk,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            )
                        }.onFailure {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                )
                PermissionRow(
                    title = if (isAr) "الظهور فوق التطبيقات (خيار احتياطي)" else "Display Over Apps (Fallback)",
                    granted = overlayOk,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )
            }
        }

        // Live Interactive Simulator
        item {
            OrbitCard(
                title = if (isAr) "محاكي الاختبار الفوري" else "Instant Test Simulator",
                subtitle = if (isAr) "جرّب كل تفاعل وحركة مباشرة فوق الشاشة" else "Trigger live events directly on screen",
                icon = Icons.Rounded.Tune,
                accent = OrbitColors.Primary
            ) {
                val buttons = listOf(
                    Triple(if (isAr) "موسيقى" else "Music", Icons.Rounded.MusicNote) { IslandStateManager.simulateMusic() },
                    Triple(if (isAr) "مكالمة" else "Call", Icons.Rounded.Call) { IslandStateManager.simulateCall(false) },
                    Triple(if (isAr) "واتساب" else "WhatsApp", Icons.Rounded.Call) { IslandStateManager.simulateCall(true) },
                    Triple(if (isAr) "مؤقت" else "Timer", Icons.Rounded.Timer) { IslandStateManager.simulateTimer() },
                    Triple(if (isAr) "إشعار" else "Alert", Icons.Rounded.Notifications) { IslandStateManager.simulateNotification() },
                    Triple(if (isAr) "شحن" else "Charge", Icons.Rounded.BatteryChargingFull) { IslandStateManager.simulateCharging() },
                    Triple(if (isAr) "صامت" else "Silent", Icons.Rounded.NotificationsOff) { IslandStateManager.simulateRinger(RingerKind.SILENT) },
                    Triple(if (isAr) "اهتزاز" else "Vibrate", Icons.Rounded.Vibration) { IslandStateManager.simulateRinger(RingerKind.VIBRATE) },
                    Triple(if (isAr) "عام" else "Ring", Icons.Rounded.NotificationsActive) { IslandStateManager.simulateRinger(RingerKind.NORMAL) },
                    Triple(if (isAr) "مزدوج" else "Dual", Icons.Rounded.Layers) { IslandStateManager.simulateDualActivity() },
                    Triple(if (isAr) "توسيع" else "Expand", Icons.Rounded.Smartphone) { IslandStateManager.toggleExpanded() },
                    Triple(if (isAr) "مسح" else "Clear", Icons.Rounded.DeleteSweep) { IslandStateManager.clearSimulated() }
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    buttons.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (label, icon, action) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { action() },
                                    shape = RoundedCornerShape(14.dp),
                                    color = OrbitColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, OrbitColors.StrokeSubtle)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(icon, null, tint = OrbitColors.PrimaryBright, modifier = Modifier.size(19.dp))
                                        Spacer(Modifier.height(4.dp))
                                        Text(label, color = OrbitColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = OrbitColors.TextPrimary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        StatusPill(label = if (granted) "مفعّل ✓" else "تفعيل", ok = granted)
    }
}

@Composable
private fun StudioTab(settings: IslandSettings, isAr: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Presets
        item {
            OrbitCard(
                title = if (isAr) "القوالب الجاهزة" else "Quick Presets",
                subtitle = if (isAr) "اضبط المقاسات والحركة بضغطة واحدة ثم خصّص كما تحب" else "Instant calibrated setups for S23 & iOS 28 style",
                icon = Icons.Rounded.Smartphone
            ) {
                val presets = listOf(
                    IslandPreset.S23_ONE_UI_85 to (if (isAr) "S23 One UI 8.5" else "S23 One UI 8.5"),
                    IslandPreset.S23_COMPACT_SAFE to (if (isAr) "مدمج آمن" else "Compact Safe"),
                    IslandPreset.IOS_28_LIQUID to (if (isAr) "iOS 28 سائل" else "iOS 28 Liquid"),
                    IslandPreset.MINIMAL_STEALTH to (if (isAr) "خفي" else "Stealth Ring")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (preset, label) ->
                                OutlinedButton(
                                    onClick = {
                                        SettingsRepository.applyPreset(preset)
                                        IslandStateManager.refreshVisualState()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, OrbitColors.Primary.copy(alpha = 0.45f))
                                ) {
                                    Text(label, fontSize = 12.sp, color = OrbitColors.TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Geometry & Galaxy S23 Cutout Positioning
        item {
            OrbitCard(
                title = if (isAr) "الأبعاد ومحاذاة كاميرا S23" else "Geometry & S23 Cutout",
                subtitle = if (isAr) "لا تتداخل مع شريط الإشعارات أو Now Bar" else "Keep clear of status bar icons & Now Bar",
                icon = Icons.Rounded.Tune
            ) {
                OrbitSliderRow(if (isAr) "إزاحة أفقية (X)" else "Horizontal Offset (X)", settings.offsetXdp, -80f..80f, "dp") { v ->
                    SettingsRepository.update { it.copy(offsetXdp = v) }
                }
                OrbitSliderRow(if (isAr) "إزاحة رأسية (Y)" else "Vertical Offset (Y)", settings.offsetYdp, 0f..55f, "dp") { v ->
                    SettingsRepository.update { it.copy(offsetYdp = v) }
                }
                OrbitSliderRow(if (isAr) "عرض الكبسولة المصغّرة" else "Compact Width", settings.compactWidthDp, 84f..210f, "dp") { v ->
                    SettingsRepository.update { it.copy(compactWidthDp = v) }
                }
                OrbitSliderRow(if (isAr) "ارتفاع الكبسولة المصغّرة" else "Compact Height", settings.compactHeightDp, 24f..48f, "dp") { v ->
                    SettingsRepository.update { it.copy(compactHeightDp = v) }
                }
                OrbitSliderRow(if (isAr) "فراغ ثقب الكاميرا بالمنتصف" else "Camera Cutout Gap", settings.cutoutGapDp, 16f..54f, "dp") { v ->
                    SettingsRepository.update { it.copy(cutoutGapDp = v) }
                }
                OrbitSliderRow(if (isAr) "عرض البطاقة الموسّعة" else "Expanded Width", settings.expandedWidthDp, 280f..400f, "dp") { v ->
                    SettingsRepository.update { it.copy(expandedWidthDp = v) }
                }
                OrbitSliderRow(if (isAr) "استدارة الزوايا (موسّعة)" else "Expanded Corner Radius", settings.expandedCornerRadiusDp, 18f..46f, "dp") { v ->
                    SettingsRepository.update { it.copy(expandedCornerRadiusDp = v) }
                }
                OrbitSliderRow(if (isAr) "المسافة بين الفقاعة المزدوجة" else "Split Bubble Gap", settings.splitBubbleGapDp, 2f..18f, "dp") { v ->
                    SettingsRepository.update { it.copy(splitBubbleGapDp = v) }
                }
                OrbitToggleRow(if (isAr) "محاذاة تلقائية لثقب الكاميرا" else "Auto-center to DisplayCutout", checked = settings.autoCenterToCutout) { v ->
                    SettingsRepository.update { it.copy(autoCenterToCutout = v) }
                }
                OrbitToggleRow(if (isAr) "حماية منطقة شريط Now Bar" else "Avoid One UI Now Bar Zone", checked = settings.avoidNowBarZone) { v ->
                    SettingsRepository.update { it.copy(avoidNowBarZone = v) }
                }
                OrbitToggleRow(if (isAr) "الفقاعة المزدوجة لنشاطين معاً" else "Dual Bubble (Split Activity)", checked = settings.dualBubbleEnabled) { v ->
                    SettingsRepository.update { it.copy(dualBubbleEnabled = v) }
                    IslandStateManager.refreshVisualState()
                }
                OrbitToggleRow(if (isAr) "حلقة خفية حول الكاميرا عند الخمول" else "Stealth Camera Ring When Idle", checked = settings.stealthCameraRing) { v ->
                    SettingsRepository.update { it.copy(stealthCameraRing = v) }
                    IslandStateManager.refreshVisualState()
                }
                OrbitToggleRow(if (isAr) "إخفاء في الوضع الأفقي" else "Hide in Landscape", checked = settings.hideInLandscape) { v ->
                    SettingsRepository.update { it.copy(hideInLandscape = v) }
                }
            }
        }

        // Animation & Spring Physics Studio
        item {
            OrbitCard(
                title = if (isAr) "استوديو الحركة والفيزياء" else "Animation & Physics Studio",
                subtitle = if (isAr) "تحكم كامل بمرونة الزنبرك وسرعة التوسع والتوهج" else "Fine-tune spring stiffness, damping & glow speed",
                icon = Icons.Rounded.Animation,
                accent = OrbitColors.Cyan
            ) {
                OrbitSliderRow(if (isAr) "قوة الزنبرك (السرعة)" else "Spring Stiffness", settings.springStiffness, 150f..900f) { v ->
                    SettingsRepository.update { it.copy(springStiffness = v) }
                }
                OrbitSliderRow(if (isAr) "التخميد (أقل = ارتداد أكثر)" else "Damping Ratio (lower = bouncier)", settings.springDampingRatio, 0.40f..0.96f, decimals = 2) { v ->
                    SettingsRepository.update { it.copy(springDampingRatio = v) }
                }
                OrbitSliderRow(if (isAr) "سرعة ظهور المحتوى" else "Content Fade Duration", settings.contentFadeMs.toFloat(), 60f..400f, "ms") { v ->
                    SettingsRepository.update { it.copy(contentFadeMs = v.toInt()) }
                }
                OrbitSliderRow(if (isAr) "سرعة نبض التوهج والموجات" else "Glow & Wave Speed", settings.glowPulseSpeed, 0.4f..2.2f, "x", decimals = 1) { v ->
                    SettingsRepository.update { it.copy(glowPulseSpeed = v) }
                }
                Spacer(Modifier.height(6.dp))
                Text(if (isAr) "نمط الاهتزاز التفاعلي (Haptics)" else "Haptic Feedback Style", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                OrbitChipGroup(
                    items = listOf(
                        HapticStyle.OFF to (if (isAr) "إيقاف" else "Off"),
                        HapticStyle.SOFT to (if (isAr) "ناعم" else "Soft"),
                        HapticStyle.CRISP to (if (isAr) "حاد" else "Crisp"),
                        HapticStyle.HEAVY to (if (isAr) "قوي" else "Heavy")
                    ),
                    selected = settings.hapticStyle
                ) { st -> SettingsRepository.update { it.copy(hapticStyle = st, hapticEnabled = st != HapticStyle.OFF) } }
            }
        }

        // Visual Glow & Waveform Theme
        item {
            OrbitCard(
                title = if (isAr) "المظهر والحدود المضيئة" else "Visuals & Luminous Borders",
                icon = Icons.Rounded.Layers,
                accent = Color(0xFFA855F7)
            ) {
                OrbitToggleRow(if (isAr) "أسود AMOLED خالص لشاشة S23" else "Pure AMOLED Black", checked = settings.usePureAmoledBlack) { v ->
                    SettingsRepository.update { it.copy(usePureAmoledBlack = v) }
                }
                OrbitToggleRow(if (isAr) "ألوان ديناميكية من غلاف الموسيقى/التطبيق" else "Dynamic Accent From Art/App", checked = settings.dynamicAccentFromMedia) { v ->
                    SettingsRepository.update { it.copy(dynamicAccentFromMedia = v) }
                }
                OrbitToggleRow(if (isAr) "هالة داخلية خلف البطاقة الموسّعة" else "Ambient Glow Inside Card", checked = settings.showAlbumArtGlow) { v ->
                    SettingsRepository.update { it.copy(showAlbumArtGlow = v) }
                }
                OrbitSliderRow(if (isAr) "شفافية الخلفية" else "Background Opacity", settings.backgroundAlpha, 0.78f..1.0f, decimals = 2) { v ->
                    SettingsRepository.update { it.copy(backgroundAlpha = v) }
                }
                OrbitSliderRow(if (isAr) "سُمك الإطار" else "Border Width", settings.borderWidthDp, 0.5f..2.6f, "dp", decimals = 1) { v ->
                    SettingsRepository.update { it.copy(borderWidthDp = v) }
                }
                OrbitSliderRow(if (isAr) "شفافية الإطار" else "Border Opacity", settings.borderOpacity, 0.1f..1.0f, decimals = 2) { v ->
                    SettingsRepository.update { it.copy(borderOpacity = v) }
                }
                OrbitSliderRow(if (isAr) "حجم النصوص" else "Text Scale", settings.textScale, 0.85f..1.25f, "x", decimals = 2) { v ->
                    SettingsRepository.update { it.copy(textScale = v) }
                }
                OrbitSliderRow(if (isAr) "حجم الأيقونات" else "Icon Scale", settings.iconScale, 0.8f..1.3f, "x", decimals = 2) { v ->
                    SettingsRepository.update { it.copy(iconScale = v) }
                }

                Spacer(Modifier.height(8.dp))
                Text(if (isAr) "نمط الإطار المضيء" else "Border Glow Mode", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                OrbitChipGroup(
                    items = listOf(
                        BorderGlowMode.NONE to (if (isAr) "بدون" else "None"),
                        BorderGlowMode.SUBTLE_GLASS to (if (isAr) "زجاجي" else "Glass"),
                        BorderGlowMode.ACCENT_HALO to (if (isAr) "هالة" else "Halo"),
                        BorderGlowMode.LIQUID_AURORA to (if (isAr) "شفق سائل" else "Aurora"),
                        BorderGlowMode.BREATHING_PULSE to (if (isAr) "نبض" else "Pulse")
                    ),
                    selected = settings.borderGlowMode
                ) { m -> SettingsRepository.update { it.copy(borderGlowMode = m) } }

                Spacer(Modifier.height(10.dp))
                Text(if (isAr) "نمط موجات الصوت" else "Waveform Equalizer Style", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                OrbitChipGroup(
                    items = listOf(
                        WaveformStyle.LIQUID_BARS to (if (isAr) "أعمدة" else "Bars"),
                        WaveformStyle.MIRROR_WAVE to (if (isAr) "موجة" else "Wave"),
                        WaveformStyle.DOT_EQUALIZER to (if (isAr) "نقاط" else "Dots"),
                        WaveformStyle.MINIMAL_RING to (if (isAr) "حلقة" else "Ring")
                    ),
                    selected = settings.waveformStyle
                ) { w -> SettingsRepository.update { it.copy(waveformStyle = w) } }
            }
        }
    }
}

private data class InstalledAppEntry(val packageName: String, val label: String)

@Composable
private fun InteractionsTab(settings: IslandSettings, isAr: Boolean) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var showAppList by remember { mutableStateOf(false) }

    LaunchedEffect(showAppList) {
        if (showAppList && apps.isEmpty()) {
            apps = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 || pm.getLaunchIntentForPackage(it.packageName) != null }
                    .map { InstalledAppEntry(it.packageName, pm.getApplicationLabel(it).toString()) }
                    .sortedBy { it.label.lowercase() }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Feature Categories
        item {
            OrbitCard(
                title = if (isAr) "التفاعلات والأنشطة المدعومة" else "Supported Live Activities",
                icon = Icons.Rounded.NotificationsActive,
                accent = OrbitColors.Emerald
            ) {
                OrbitToggleRow(if (isAr) "مشغل الموسيقى والوسائط" else "Music & Media Controls", checked = settings.enableMedia) { v ->
                    SettingsRepository.update { it.copy(enableMedia = v) }
                }
                OrbitToggleRow(if (isAr) "إبقاء مشغل الموسيقى عند الإيقاف المؤقت" else "Keep Media Pill When Paused", checked = settings.showMediaWhenPaused) { v ->
                    SettingsRepository.update { it.copy(showMediaWhenPaused = v) }
                }
                OrbitToggleRow(if (isAr) "مكالمات الهاتف العادية" else "Cellular Calls", checked = settings.enableCalls) { v ->
                    SettingsRepository.update { it.copy(enableCalls = v) }
                }
                OrbitToggleRow(if (isAr) "مكالمات التطبيقات (واتساب، تيليجرام...)" else "VoIP Calls (WhatsApp, Telegram...)", checked = settings.enableVoipCalls) { v ->
                    SettingsRepository.update { it.copy(enableVoipCalls = v) }
                }
                OrbitToggleRow(if (isAr) "المؤقتات وساعة الإيقاف" else "Timers & Stopwatches", checked = settings.enableTimers) { v ->
                    SettingsRepository.update { it.copy(enableTimers = v) }
                }
                OrbitToggleRow(if (isAr) "وضع الصامت / الاهتزاز / العام" else "Silent / Vibrate / Ring Mode", checked = settings.enableRingerMode) { v ->
                    SettingsRepository.update { it.copy(enableRingerMode = v) }
                }
                OrbitToggleRow(if (isAr) "إشعارات التطبيقات" else "App Notifications", checked = settings.enableNotifications) { v ->
                    SettingsRepository.update { it.copy(enableNotifications = v) }
                }
                OrbitToggleRow(if (isAr) "الرد السريع من داخل الجزيرة" else "Inline Quick Reply", checked = settings.showInlineReply) { v ->
                    SettingsRepository.update { it.copy(showInlineReply = v) }
                }
                OrbitToggleRow(if (isAr) "أزرار إجراءات الإشعارات" else "Notification Action Buttons", checked = settings.showNotificationActions) { v ->
                    SettingsRepository.update { it.copy(showNotificationActions = v) }
                }
                OrbitToggleRow(if (isAr) "مؤشر الشحن السريع والبطارية" else "Charging & Battery Indicator", checked = settings.enableCharging) { v ->
                    SettingsRepository.update { it.copy(enableCharging = v) }
                }
            }
        }

        // Auto timings
        item {
            OrbitCard(
                title = if (isAr) "التوقيت والتصغير التلقائي" else "Auto-Hide & Expand Timings",
                icon = Icons.Rounded.Timer,
                accent = OrbitColors.Amber
            ) {
                OrbitToggleRow(if (isAr) "توسيع المكالمات الواردة تلقائياً" else "Auto-Expand Incoming Calls", checked = settings.expandIncomingCallsAutomatically) { v ->
                    SettingsRepository.update { it.copy(expandIncomingCallsAutomatically = v) }
                }
                OrbitToggleRow(if (isAr) "توسيع الإشعارات الجديدة تلقائياً" else "Auto-Expand New Notifications", checked = settings.expandNotificationsAutomatically) { v ->
                    SettingsRepository.update { it.copy(expandNotificationsAutomatically = v) }
                }
                OrbitSliderRow(if (isAr) "إخفاء الإشعار بعد" else "Notification Auto-Hide", settings.notificationAutoHideSec.toFloat(), 2f..20f, "s") { v ->
                    SettingsRepository.update { it.copy(notificationAutoHideSec = v.toInt()) }
                }
                OrbitSliderRow(if (isAr) "إخفاء تنبيه الصامت/العام بعد" else "Ringer Toast Auto-Hide", settings.ringerAutoHideSec.toFloat(), 1f..10f, "s") { v ->
                    SettingsRepository.update { it.copy(ringerAutoHideSec = v.toInt()) }
                }
                OrbitSliderRow(if (isAr) "تصغير البطاقة الموسّعة تلقائياً" else "Auto-Collapse Expanded Card", settings.expandedAutoCollapseSec.toFloat(), 3f..25f, "s") { v ->
                    SettingsRepository.update { it.copy(expandedAutoCollapseSec = v.toInt()) }
                }
            }
        }

        // Gestures
        item {
            OrbitCard(
                title = if (isAr) "إيماءات التحكم بالجزيرة" else "Gesture Actions",
                icon = Icons.Rounded.TouchApp
            ) {
                val gestureLabels = listOf(
                    GestureAction.EXPAND_OR_OPEN to (if (isAr) "توسيع/فتح" else "Expand/Open"),
                    GestureAction.OPEN_APP to (if (isAr) "فتح التطبيق" else "Open App"),
                    GestureAction.EXPAND_ONLY to (if (isAr) "توسيع/طي" else "Toggle Expand"),
                    GestureAction.TOGGLE_PLAY_OR_DISMISS to (if (isAr) "تشغيل/إغلاق" else "Play/Dismiss"),
                    GestureAction.CYCLE_OR_DISMISS to (if (isAr) "تبديل/إغلاق" else "Cycle/Dismiss"),
                    GestureAction.DISMISS to (if (isAr) "إزالة" else "Dismiss")
                )
                Text(if (isAr) "نقرة واحدة" else "Single Tap", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                OrbitChipGroup(gestureLabels, settings.singleTapAction) { a ->
                    SettingsRepository.update { it.copy(singleTapAction = a) }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (isAr) "نقرة مزدوجة" else "Double Tap", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                OrbitChipGroup(gestureLabels, settings.doubleTapAction) { a ->
                    SettingsRepository.update { it.copy(doubleTapAction = a) }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (isAr) "ضغطة مطوّلة" else "Long Press", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                OrbitChipGroup(gestureLabels, settings.longPressAction) { a ->
                    SettingsRepository.update { it.copy(longPressAction = a) }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (isAr) "السحب يميناً أو يساراً" else "Horizontal Swipe", color = OrbitColors.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                OrbitChipGroup(gestureLabels, settings.swipeHorizontalAction) { a ->
                    SettingsRepository.update { it.copy(swipeHorizontalAction = a) }
                }
            }
        }

        // App Filter
        item {
            OrbitCard(
                title = if (isAr) "تصفية التطبيقات" else "App Filter Rules",
                subtitle = if (isAr) "استثنِ تطبيقات محددة أو اختر التطبيقات المسموح بها فقط" else "Choose blacklist or whitelist mode offline",
                icon = Icons.Rounded.Apps
            ) {
                OrbitChipGroup(
                    items = listOf(
                        AppFilterMode.BLACKLIST to (if (isAr) "قائمة الاستثناء" else "Blacklist"),
                        AppFilterMode.WHITELIST to (if (isAr) "المسموح فقط" else "Whitelist")
                    ),
                    selected = settings.filterMode
                ) { m -> SettingsRepository.update { it.copy(filterMode = m) } }

                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAppList = !showAppList },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (showAppList) (if (isAr) "إخفاء قائمة التطبيقات" else "Hide App List")
                        else (if (isAr) "اختيار التطبيقات (${settings.filteredPackages.size})" else "Select Apps (${settings.filteredPackages.size})")
                    )
                }

                AnimatedVisibility(visible = showAppList) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text(if (isAr) "ابحث عن تطبيق..." else "Search apps...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        val filtered = apps.filter {
                            search.isBlank() || it.label.contains(search, true) || it.packageName.contains(search, true)
                        }.take(40)
                        filtered.forEach { app ->
                            val checked = settings.filteredPackages.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        SettingsRepository.update { s ->
                                            val next = s.filteredPackages.toMutableSet()
                                            if (checked) next.remove(app.packageName) else next.add(app.packageName)
                                            s.copy(filteredPackages = next)
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = OrbitColors.Primary)
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(app.label, color = OrbitColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, color = OrbitColors.TextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemShizukuTab(settings: IslandSettings, isAr: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizuku by ShizukuManager.status.collectAsState()
    val overrideState by SystemOverrideManager.state.collectAsState()
    val hasWriteSecure = SystemOverrideManager.hasWriteSecureSettings(context)

    val applyOverrides = { updated: IslandSettings ->
        SettingsRepository.update { updated }
        scope.launch {
            val msg = SystemOverrideManager.applyDesiredState(context, updated)
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Now Bar & System Popups Safe Control
        item {
            OrbitCard(
                title = if (isAr) "التحكم في Now Bar وإشعارات النظام" else "One UI Now Bar & System Popups",
                subtitle = if (isAr) "يتم حفظ نسخة احتياطية دقيقة من كل قيمة قبل تعديلها لضمان الاستعادة الكاملة" else "Every original setting value is backed up before modification for guaranteed rollback",
                icon = Icons.Rounded.Shield,
                accent = OrbitColors.Amber
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = if (hasWriteSecure) "WRITE_SECURE_SETTINGS ✓" else (if (isAr) "صلاحية النظام غير مفعّلة" else "No Secure Perm"),
                        ok = hasWriteSecure
                    )
                    StatusPill(
                        label = if (overrideState.hasBackup) (if (isAr) "نسخة احتياطية محفوظة" else "Backup Saved") else (if (isAr) "الوضع الأصلي" else "Original"),
                        ok = !overrideState.hasBackup
                    )
                }
                Spacer(Modifier.height(10.dp))

                OrbitToggleRow(
                    title = if (isAr) "إخفاء شريط Now Bar في شريط الحالة" else "Hide Status Bar Now Bar Chip",
                    subtitle = if (isAr) "يضيف ongoing_activity فقط دون مساس بباقي أيقوناتك" else "Safely toggles only ongoing_activity in icon_blacklist",
                    checked = settings.suppressNowBarChip,
                    accent = OrbitColors.Amber
                ) { v -> applyOverrides(settings.copy(suppressNowBarChip = v)) }

                OrbitToggleRow(
                    title = if (isAr) "إخفاء شريط الموسيقى في Now Bar" else "Hide Now Bar Music Chip",
                    subtitle = "key_now_bar_servicebox_music = 0",
                    checked = settings.suppressNowBarMusic,
                    accent = OrbitColors.Amber
                ) { v -> applyOverrides(settings.copy(suppressNowBarMusic = v)) }

                OrbitToggleRow(
                    title = if (isAr) "تعطيل الإشعارات العائمة (Heads-Up)" else "Disable System Heads-Up Popups",
                    subtitle = if (isAr) "تظهر فقط داخل الجزيرة التفاعلية بدلاً من التكرار" else "Prevents duplicate top floating popups from apps",
                    checked = settings.suppressHeadsUpNotifications,
                    accent = OrbitColors.Amber
                ) { v -> applyOverrides(settings.copy(suppressHeadsUpNotifications = v)) }

                OrbitToggleRow(
                    title = if (isAr) "تعطيل فقاعات الإشعارات" else "Disable Notification Bubbles",
                    checked = settings.suppressBubbles,
                    accent = OrbitColors.Amber
                ) { v -> applyOverrides(settings.copy(suppressBubbles = v)) }

                OrbitToggleRow(
                    title = if (isAr) "استعادة تلقائية عند إيقاف خدمة الجزيرة" else "Auto-Restore When Service Stops",
                    subtitle = if (isAr) "ضمان إضافي لعودة Now Bar والإشعارات لطبيعتها" else "Safety net if Accessibility service is disabled",
                    checked = settings.autoRestoreWhenServiceStops,
                    accent = OrbitColors.Emerald
                ) { v -> SettingsRepository.update { it.copy(autoRestoreWhenServiceStops = v) } }

                if (overrideState.lastResultMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = overrideState.lastResultMessage,
                        color = OrbitColors.Cyan,
                        fontSize = 11.5.sp
                    )
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        SettingsRepository.update {
                            it.copy(
                                suppressNowBarChip = false,
                                suppressNowBarMusic = false,
                                suppressHeadsUpNotifications = false,
                                suppressBubbles = false
                            )
                        }
                        scope.launch {
                            val msg = SystemOverrideManager.restoreAll(context)
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Emerald)
                ) {
                    Icon(Icons.Rounded.Restore, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAr) "استعادة Now Bar والإشعارات فوراً" else "Restore Now Bar & Notifications Now",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val msg = SystemOverrideManager.forceRestoreFactoryDefaults(context)
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (isAr) "إعادة ضبط المصنع لقيم الإشعارات" else "Force Reset Notification Defaults",
                        color = OrbitColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }

                if (overrideState.backedUpValues.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isAr) "القيم الأصلية المحفوظة:" else "Backed-up original values:",
                        color = OrbitColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    overrideState.backedUpValues.forEach { (k, v) ->
                        Text(
                            text = "• $k = $v",
                            color = OrbitColors.TextMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Shizuku Integration & Post-Reboot Persistence
        item {
            OrbitCard(
                title = if (isAr) "التكامل مع Shizuku والعمل بعد إعادة التشغيل" else "Shizuku & Post-Reboot Persistence",
                subtitle = if (isAr) "يمنح الصلاحيات ويُعيد تفعيل الخدمات تلقائياً بدون روت أو كمبيوتر" else "Grant permissions & keep services alive after reboot",
                icon = Icons.Rounded.Terminal,
                accent = OrbitColors.Cyan
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(if (isAr) "مثبّت" else "Installed", shizuku.installed)
                    StatusPill(if (isAr) "يعمل" else "Running", shizuku.running)
                    StatusPill(if (isAr) "مصرّح" else "Granted", shizuku.permissionGranted)
                }
                Spacer(Modifier.height(10.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!shizuku.installed) {
                                Toast.makeText(context, if (isAr) "تطبيق Shizuku غير مثبّت" else "Shizuku not installed", Toast.LENGTH_SHORT).show()
                            } else if (!shizuku.running) {
                                val launch = context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)
                                if (launch != null) context.startActivity(launch)
                            } else {
                                ShizukuManager.requestPermission()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (shizuku.permissionGranted) (if (isAr) "مرتبط ✓" else "Connected ✓")
                            else if (shizuku.running) (if (isAr) "منح الصلاحية" else "Grant Access")
                            else (if (isAr) "فتح Shizuku" else "Open Shizuku"),
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            ShizukuManager.refreshStatus()
                            ShizukuManager.bindService()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val r1 = ShizukuManager.grantWriteSecureSettings()
                            val r2 = ShizukuManager.whitelistBatteryOptimization()
                            val r3 = ShizukuManager.ensureIslandServicesEnabled(context)
                            Toast.makeText(
                                context,
                                "Secure=${r1.exitCode}, Doze=${r2.exitCode}, Services=${r3.exitCode}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (isAr) "تطبيق تحسينات Shizuku الشاملة لـ One UI" else "Apply All Shizuku One UI Optimizations",
                        fontSize = 12.sp
                    )
                }

                Spacer(Modifier.height(6.dp))
                OrbitToggleRow(
                    title = if (isAr) "إعادة الربط التلقائي بعد إعادة التشغيل" else "Auto-Reconnect After Reboot",
                    checked = settings.shizukuAutoReconnectOnBoot
                ) { v -> SettingsRepository.update { it.copy(shizukuAutoReconnectOnBoot = v) } }

                OrbitToggleRow(
                    title = if (isAr) "إعادة تفعيل الخدمات عبر Shizuku عند الإقلاع" else "Re-Enable Island Services on Boot",
                    checked = settings.shizukuReenableServicesOnBoot
                ) { v -> SettingsRepository.update { it.copy(shizukuReenableServicesOnBoot = v) } }

                OrbitToggleRow(
                    title = if (isAr) "خدمة حماية بالخلفية ضد السكون" else "Keep-Alive Foreground Guard",
                    subtitle = if (isAr) "تمنع One UI من إيقاف الجزيرة أثناء الاستخدام" else "Helps avoid Samsung sleeping-app kills",
                    checked = settings.keepForegroundFallback
                ) { v ->
                    SettingsRepository.update { it.copy(keepForegroundFallback = v) }
                    val intent = Intent(context, IslandForegroundService::class.java)
                    if (v) ContextCompat.startForegroundService(context, intent)
                    else context.stopService(intent)
                }

                if (shizuku.lastMessage.isNotBlank()) {
                    Text(shizuku.lastMessage, color = OrbitColors.Cyan, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }

        // Manual ADB Fallback & Local Backup
        item {
            OrbitCard(
                title = if (isAr) "أوامر ADB الاحتياطية والنسخ المحلي" else "Manual ADB Commands & Local Backup",
                icon = Icons.Rounded.ContentCopy
            ) {
                Text(
                    text = SystemOverrideManager.manualRestoreAdbCommands(),
                    color = OrbitColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(OrbitColors.BgAmoled)
                        .padding(10.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Orbit Restore ADB", SystemOverrideManager.manualRestoreAdbCommands())
                            Toast.makeText(context, if (isAr) "تم نسخ أوامر الاستعادة" else "Copied restore commands", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (isAr) "نسخ استعادة" else "Copy Restore", fontSize = 11.5.sp) }
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Orbit Grant ADB", SystemOverrideManager.manualGrantAdbCommands())
                            Toast.makeText(context, if (isAr) "تم نسخ أوامر المنح" else "Copied grant commands", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (isAr) "نسخ المنح" else "Copy Grant", fontSize = 11.5.sp) }
                }

                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "OrbitIsland Config", SettingsRepository.exportJson())
                            Toast.makeText(context, if (isAr) "تم نسخ الإعدادات (JSON)" else "Settings JSON copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (isAr) "تصدير الإعدادات" else "Export JSON", fontSize = 11.5.sp) }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            val ok = SettingsRepository.importJson(text)
                            Toast.makeText(
                                context,
                                if (ok) (if (isAr) "تم الاستيراد بنجاح ✓" else "Imported ✓")
                                else (if (isAr) "الحافظة لا تحتوي إعدادات صالحة" else "Invalid JSON in clipboard"),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (isAr) "استيراد الإعدادات" else "Import JSON", fontSize = 11.5.sp) }
                }

                Spacer(Modifier.height(10.dp))
                OrbitToggleRow(
                    title = if (isAr) "اللغة العربية (RTL)" else "Arabic Language (RTL)",
                    checked = settings.languageCode == "ar"
                ) { ar -> SettingsRepository.update { it.copy(languageCode = if (ar) "ar" else "en") } }

                OutlinedButton(
                    onClick = {
                        SettingsRepository.resetToDefaults()
                        Toast.makeText(context, if (isAr) "تمت إعادة التخصيص للافتراضي" else "Reset to defaults", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(if (isAr) "إعادة جميع الإعدادات للافتراضي" else "Reset All Settings", color = OrbitColors.Rose, fontSize = 12.sp) }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val expected = ComponentName(context, IslandAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?: return false
    return enabled.split(":").any { it.equals(expected, ignoreCase = true) }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val expected = ComponentName(context, IslandNotificationListener::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        ?: return false
    return enabled.split(":").any { it.equals(expected, ignoreCase = true) }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
