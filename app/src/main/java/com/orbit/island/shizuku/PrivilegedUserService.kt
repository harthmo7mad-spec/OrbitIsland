package com.orbit.island.shizuku

import android.os.Process
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's privileged shell process (UID 2000).
 * Strictly executes only allowlisted system-settings / service-restore commands.
 */
class PrivilegedUserService : IPrivilegedService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun runCommand(command: Array<String>?): ShellResult {
        if (command.isNullOrEmpty() || !isAllowedCommand(command)) {
            return ShellResult(-1, "", "Command rejected by Orbit Island safety allowlist")
        }
        return try {
            val process = ProcessBuilder(*command)
                .redirectErrorStream(false)
                .start()
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText().trim() }
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText().trim() }
            val code = process.waitFor()
            ShellResult(code, stdout, stderr)
        } catch (t: Throwable) {
            ShellResult(-2, "", t.message ?: "Execution failed")
        }
    }

    private fun isAllowedCommand(cmd: Array<String>): Boolean {
        val bin = cmd[0]
        return when (bin) {
            "settings" -> cmd.size >= 3 && cmd[1] in setOf("get", "put", "delete")
            "pm" -> cmd.size >= 4 && cmd[1] == "grant" && cmd[2] == "com.orbit.island"
            "dumpsys" -> cmd.size >= 2 && cmd[1] in setOf("deviceidle")
            "cmd" -> cmd.size >= 3 && cmd[1] in setOf("deviceidle", "notification")
            else -> false
        }
    }
}
