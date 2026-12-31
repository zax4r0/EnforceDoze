package com.akylas.enforcedoze

import android.content.Context
import android.os.Build
import androidx.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ShellCommandResult(
    val exitCode: Int,
    val stdout: List<String>,
    val stderr: List<String>,
) {
    val isSuccess: Boolean get() = exitCode == 0
    val outputText: String get() = stdout.joinToString("\n")
}

enum class ExecutionMode(val prefValue: String, val label: String) {
    PORTER("porter", "Porter (Recommended)"),
    ROOT("root", "Root (SU)"),
    ADB_ONLY("adb", "ADB Permissions Only");

    companion object {
        fun fromPref(value: String?): ExecutionMode = when (value) {
            "porter", "shizuku" -> PORTER // Seamless migration from legacy Shizuku to Porter
            "root" -> ROOT
            "adb" -> ADB_ONLY
            else -> PORTER
        }
    }
}

/**
 * Unified command execution layer supporting Porter SDK (preferred), Root (su), and local sh.
 * Replaces legacy libsuperuser and ShizukuHandler everywhere in the app.
 */
object PrivilegeExecutor {
    private const val TAG = "PrivilegeExecutor"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRootAvailable = MutableStateFlow(false)
    val isRootAvailable: StateFlow<Boolean> = _isRootAvailable.asStateFlow()

    fun getExecutionMode(context: Context): ExecutionMode {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val raw = prefs.getString("executionMode", null)
        // Migrate legacy "shizuku" value cleanly to "porter"
        if (raw == "shizuku") {
            prefs.edit().putString("executionMode", ExecutionMode.PORTER.prefValue).apply()
            return ExecutionMode.PORTER
        }
        return ExecutionMode.fromPref(raw)
    }

    fun setExecutionMode(context: Context, mode: ExecutionMode) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putString("executionMode", mode.prefValue)
            .apply()
    }

    fun hasPrivilegedBackend(context: Context): Boolean {
        return when (getExecutionMode(context)) {
            ExecutionMode.PORTER -> PorterController.isReady
            ExecutionMode.ROOT -> _isRootAvailable.value
            ExecutionMode.ADB_ONLY -> false
        }
    }

    suspend fun probeRoot(context: Context): Boolean = withContext(Dispatchers.IO) {
        val result = runLocalProcess(listOf("su", "-c", "id"), timeoutMs = 6_000L)
        val available = result.exitCode == 0 && result.outputText.contains("uid=0")
        _isRootAvailable.value = available
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean("isSuAvailable", available)
            .apply()
        available
    }

    /**
     * Runs a command using the currently selected execution backend (Porter -> Root -> local sh).
     */
    suspend fun execPrivileged(
        context: Context,
        command: String,
        timeoutMs: Long = 15_000L,
    ): ShellCommandResult = withContext(Dispatchers.IO) {
        when (getExecutionMode(context)) {
            ExecutionMode.PORTER -> {
                if (PorterController.isReady) {
                    PorterController.exec(command, timeoutMs)
                } else {
                    ShellCommandResult(-1, emptyList(), listOf("Porter is not connected"))
                }
            }

            ExecutionMode.ROOT -> {
                runLocalProcess(listOf("su", "-c", command), timeoutMs)
            }

            ExecutionMode.ADB_ONLY -> {
                runLocalProcess(listOf("sh", "-c", command), timeoutMs)
            }
        }
    }

    /**
     * Runs a command using the best available backend, falling back to local `sh` for
     * ADB-granted commands when no privileged backend is active.
     */
    suspend fun execBestEffort(
        context: Context,
        command: String,
        timeoutMs: Long = 15_000L,
    ): ShellCommandResult = withContext(Dispatchers.IO) {
        val mode = getExecutionMode(context)
        when {
            mode == ExecutionMode.PORTER && PorterController.isReady ->
                PorterController.exec(command, timeoutMs)
            mode == ExecutionMode.ROOT && _isRootAvailable.value ->
                runLocalProcess(listOf("su", "-c", command), timeoutMs)
            PorterController.isReady ->
                PorterController.exec(command, timeoutMs)
            else ->
                runLocalProcess(listOf("sh", "-c", command), timeoutMs)
        }
    }

    fun execAsync(
        context: Context,
        command: String,
        privilegedOnly: Boolean = false,
        onResult: ((ShellCommandResult) -> Unit)? = null,
    ) {
        ioScope.launch {
            val result = if (privilegedOnly) {
                execPrivileged(context, command)
            } else {
                execBestEffort(context, command)
            }
            if (!result.isSuccess && result.stderr.isNotEmpty()) {
                Utils.logToLogcat(TAG, "Command [$command] exited ${result.exitCode}: ${result.stderr.joinToString(" ")}")
            }
            onResult?.invoke(result)
        }
    }

    /**
     * Auto-grants the core shell permissions and adds EnforceDoze to the Doze whitelist
     * using Porter or Root.
     */
    suspend fun grantCorePermissions(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (!hasPrivilegedBackend(context)) return@withContext false
        val pkg = context.packageName
        var allOk = true

        if (!Utils.isDumpPermissionGranted(context)) {
            val r = execPrivileged(context, "pm grant $pkg android.permission.DUMP")
            allOk = allOk && r.isSuccess
        }
        if (!Utils.isSecureSettingsPermissionGranted(context)) {
            val r = execPrivileged(context, "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
            allOk = allOk && r.isSuccess
        }
        if (!Utils.isReadPhoneStatePermissionGranted(context)) {
            val r = execPrivileged(context, "pm grant $pkg android.permission.READ_PHONE_STATE")
            allOk = allOk && r.isSuccess
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Utils.isPostNotificationPermissionGranted(context)) {
            execPrivileged(context, "pm grant $pkg android.permission.POST_NOTIFICATIONS")
        }
        // Keep EnforceDoze exempt from battery optimization so wake-up restoration never gets delayed
        // Fix upstream #121: use `cmd deviceidle whitelist` with fallback to `dumpsys deviceidle whitelist`
        execPrivileged(context, "cmd deviceidle whitelist +$pkg || dumpsys deviceidle whitelist +$pkg")
        allOk
    }

    suspend fun grantOptionalPermission(context: Context, permission: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasPrivilegedBackend(context)) return@withContext false
        val pkg = context.packageName
        val cmd = when (permission) {
            "android.permission.PACKAGE_USAGE_STATS" -> "appops set $pkg GET_USAGE_STATS allow"
            "android.permission.WRITE_SETTINGS" -> "appops set $pkg WRITE_SETTINGS allow"
            else -> "pm grant $pkg $permission"
        }
        execPrivileged(context, cmd).isSuccess
    }

    private suspend fun runLocalProcess(args: List<String>, timeoutMs: Long): ShellCommandResult {
        return try {
            withTimeout(timeoutMs) {
                val process = ProcessBuilder(args).start()
                val stdout = mutableListOf<String>()
                val stderr = mutableListOf<String>()

                val outThread = Thread {
                    runCatching {
                        BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                            lines.forEach { stdout.add(it) }
                        }
                    }
                }.apply { start() }

                val errThread = Thread {
                    runCatching {
                        BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                            lines.forEach { stderr.add(it) }
                        }
                    }
                }.apply { start() }

                val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    return@withTimeout ShellCommandResult(-1, stdout, stderr + "Command timed out")
                }
                outThread.join(1_000)
                errThread.join(1_000)
                ShellCommandResult(process.exitValue(), stdout, stderr)
            }
        } catch (e: Exception) {
            ShellCommandResult(-1, emptyList(), listOf(e.message ?: "Process failed"))
        }
    }
}
