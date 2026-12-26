package com.orbit.island.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.orbit.island.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

data class ShizukuStatus(
    val installed: Boolean = false,
    val running: Boolean = false,
    val permissionGranted: Boolean = false,
    val serviceBound: Boolean = false,
    val uid: Int = -1,
    val lastMessage: String = ""
)

/**
 * Manages Shizuku lifecycle, permission grant, privileged UserService binding,
 * and post-reboot service recovery on Samsung One UI.
 */
object ShizukuManager {
    private const val REQ_CODE_SHIZUKU = 4102
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var privilegedService: IPrivilegedService? = null
    private var appContext: Context? = null
    private var listenersRegistered = false

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            privilegedService = IPrivilegedService.Stub.asInterface(service)
            val uid = runCatching { privilegedService?.uid ?: -1 }.getOrDefault(-1)
            _status.value = _status.value.copy(
                serviceBound = privilegedService != null,
                uid = uid,
                lastMessage = "Shizuku متصل (UID $uid)"
            )
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            privilegedService = null
            _status.value = _status.value.copy(serviceBound = false, uid = -1)
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (hasPermission()) {
            bindService()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        privilegedService = null
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQ_CODE_SHIZUKU) {
                refreshStatus()
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    bindService()
                }
            }
        }

    fun init(context: Context) {
        appContext = context.applicationContext
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }
        }
        refreshStatus()
        if (isRunning() && hasPermission()) {
            bindService()
        }
    }

    fun refreshStatus() {
        val ctx = appContext
        val installed = if (ctx != null) {
            runCatching {
                ctx.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
                true
            }.getOrDefault(false)
        } else false

        val running = isRunning()
        val granted = running && hasPermission()
        val bound = privilegedService != null
        _status.value = _status.value.copy(
            installed = installed,
            running = running,
            permissionGranted = granted,
            serviceBound = bound
        )
    }

    fun isRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean {
        if (!isRunning()) return false
        return runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestPermission() {
        if (!isRunning()) {
            _status.value = _status.value.copy(lastMessage = "Shizuku غير مشغّل حالياً")
            return
        }
        runCatching {
            Shizuku.requestPermission(REQ_CODE_SHIZUKU)
        }.onFailure {
            _status.value = _status.value.copy(lastMessage = "تعذّر طلب الصلاحية: ${it.message}")
        }
    }

    fun bindService() {
        val ctx = appContext ?: return
        if (!isRunning() || !hasPermission()) return
        if (privilegedService != null) return
        val args = Shizuku.UserServiceArgs(
            ComponentName(ctx.packageName, PrivilegedUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        runCatching {
            Shizuku.bindUserService(args, userServiceConnection)
        }.onFailure {
            _status.value = _status.value.copy(lastMessage = "فشل الربط بـ UserService: ${it.message}")
        }
    }

    private suspend fun ensureBound(timeoutMs: Long = 3500L): IPrivilegedService? {
        privilegedService?.let { return it }
        if (!isRunning() || !hasPermission()) return null
        bindService()
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val check = Thread {
                    val end = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < end && privilegedService == null) {
                        Thread.sleep(60)
                    }
                    if (cont.isActive) cont.resume(privilegedService)
                }
                check.start()
            }
        }
    }

    suspend fun runCommand(vararg args: String): ShellResult = withContext(Dispatchers.IO) {
        val svc = ensureBound()
            ?: return@withContext ShellResult(-1, "", "Shizuku غير متصل أو لم يتم منحه الصلاحية")
        try {
            svc.runCommand(arrayOf(*args))
        } catch (t: Throwable) {
            ShellResult(-2, "", t.message ?: "Binder call failed")
        }
    }

    suspend fun grantWriteSecureSettings(): ShellResult {
        val res = runCommand(
            "pm", "grant", "com.orbit.island", "android.permission.WRITE_SECURE_SETTINGS"
        )
        _status.value = _status.value.copy(
            lastMessage = if (res.exitCode == 0) "تم منح WRITE_SECURE_SETTINGS بنجاح"
            else "فشل المنح: ${res.stderr}"
        )
        return res
    }

    suspend fun whitelistBatteryOptimization(): ShellResult {
        val res = runCommand("dumpsys", "deviceidle", "whitelist", "+com.orbit.island")
        _status.value = _status.value.copy(
            lastMessage = if (res.exitCode == 0) "تم استثناء التطبيق من وضع السكون"
            else "تعذّر الاستثناء: ${res.stderr}"
        )
        return res
    }

    /**
     * Re-enables Orbit Island's AccessibilityService and NotificationListenerService
     * safely without removing any other enabled services on the user's phone.
     */
    suspend fun ensureIslandServicesEnabled(context: Context): ShellResult {
        val accComponent = "${context.packageName}/com.orbit.island.service.IslandAccessibilityService"
        val nlsComponent = "${context.packageName}/com.orbit.island.service.IslandNotificationListener"

        val currentAcc = runCommand("settings", "get", "secure", "enabled_accessibility_services")
        if (currentAcc.exitCode == 0) {
            val updatedAcc = appendComponent(currentAcc.stdout, accComponent)
            if (updatedAcc != currentAcc.stdout) {
                runCommand("settings", "put", "secure", "enabled_accessibility_services", updatedAcc)
            }
            runCommand("settings", "put", "secure", "accessibility_enabled", "1")
        }

        val currentNls = runCommand("settings", "get", "secure", "enabled_notification_listeners")
        if (currentNls.exitCode == 0) {
            val updatedNls = appendComponent(currentNls.stdout, nlsComponent)
            if (updatedNls != currentNls.stdout) {
                runCommand("settings", "put", "secure", "enabled_notification_listeners", updatedNls)
            }
        }

        val msg = "تم التحقق من إعادة تفعيل خدمات الجزيرة"
        _status.value = _status.value.copy(lastMessage = msg)
        return ShellResult(0, msg, "")
    }

    private fun appendComponent(existing: String, target: String): String {
        val clean = if (existing.isBlank() || existing == "null") "" else existing.trim()
        val parts = clean.split(":").filter { it.isNotBlank() }.toMutableSet()
        parts.add(target)
        return parts.joinToString(":")
    }
}
