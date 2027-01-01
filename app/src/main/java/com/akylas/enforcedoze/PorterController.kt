package com.akylas.enforcedoze

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import eu.darken.porter.sdk.PermissionState
import eu.darken.porter.sdk.Porter
import eu.darken.porter.sdk.PorterConnection
import eu.darken.porter.sdk.PorterConnectionLostException
import eu.darken.porter.sdk.PorterConnectionState
import eu.darken.porter.sdk.PorterException
import eu.darken.porter.sdk.PorterIncompatibility
import eu.darken.porter.sdk.PorterSecurityException
import eu.darken.porter.sdk.extras.PorterShellException
import eu.darken.porter.sdk.extras.exec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Direct Porter SDK integration with zero legacy Shizuku dependencies.
 * Detects Porter installation strictly by declared Porter API permission (never by hardcoded package name).
 */
object PorterController {
    private const val TAG = "PorterController"
    const val PORTER_SETUP_URL = "https://porter.darken.eu/setup"
    private const val PORTER_API_PERM_SUFFIX = ".porter.permission.API"

    sealed interface Status {
        data class Ready(
            val connection: PorterConnection,
            val uid: Int,
            val managerPackage: String?,
        ) : Status {
            val isRootIdentity: Boolean get() = uid == 0
        }

        data class NeedsPermission(
            val connection: PorterConnection,
            val permanentlyDenied: Boolean,
            val managerPackage: String?,
        ) : Status

        data class InstalledNotRunning(val managerPackage: String) : Status
        data object NotInstalled : Status
        data class Unrecognized(val packageName: String) : Status
        data class Incompatible(
            val incompatibility: PorterIncompatibility,
            val managerPackage: String?,
        ) : Status
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false
    private var permissionJob: Job? = null
    private lateinit var appContext: Context

    private val _status = MutableStateFlow<Status>(Status.NotInstalled)
    val status: StateFlow<Status> = _status.asStateFlow()

    val isReady: Boolean
        get() = _status.value is Status.Ready

    val activeConnection: PorterConnection?
        get() = (_status.value as? Status.Ready)?.connection

    fun init(context: Context) {
        if (started) return
        started = true
        appContext = context.applicationContext

        scope.launch {
            refreshAvailabilitySuspend()
            Porter.state.collect { state ->
                handleConnectionState(state)
            }
        }
    }

    private fun handleConnectionState(state: PorterConnectionState) {
        permissionJob?.cancel()
        permissionJob = null

        when (state) {
            is PorterConnectionState.Connected -> {
                val connection = state.connection
                permissionJob = scope.launch {
                    val managerPkg = findPorterManagerByPermission(appContext)
                    try {
                        val initial = connection.checkPermission()
                        publishPermissionState(connection, initial, managerPkg)
                    } catch (e: PorterException) {
                        Log.w(TAG, "Initial Porter permission check failed: ${e.message}")
                    }
                    connection.permission.collect { perm ->
                        publishPermissionState(connection, perm, managerPkg)
                    }
                }
            }

            is PorterConnectionState.Incompatible -> {
                scope.launch {
                    val managerPkg = findPorterManagerByPermission(appContext)
                    _status.value = Status.Incompatible(state.incompatibility, managerPkg)
                }
            }

            PorterConnectionState.Disconnected -> {
                refreshAvailability()
            }
        }
    }

    private fun publishPermissionState(
        connection: PorterConnection,
        permission: PermissionState,
        managerPkg: String?,
    ) {
        _status.value = when (permission) {
            PermissionState.Granted -> Status.Ready(
                connection = connection,
                uid = connection.uid,
                managerPackage = managerPkg,
            )

            is PermissionState.Denied -> Status.NeedsPermission(
                connection = connection,
                permanentlyDenied = permission.permanentlyDenied,
                managerPackage = managerPkg,
            )
        }
    }

    fun refreshAvailability() {
        if (!::appContext.isInitialized) return
        scope.launch {
            refreshAvailabilitySuspend()
        }
    }

    private suspend fun refreshAvailabilitySuspend() {
        val currentState = Porter.state.value
        val managerPkg = findPorterManagerByPermission(appContext)
        when (currentState) {
            is PorterConnectionState.Connected -> {
                val connection = currentState.connection
                val perm = runCatching { connection.checkPermission() }.getOrDefault(connection.permission.value)
                publishPermissionState(connection, perm, managerPkg)
            }

            is PorterConnectionState.Incompatible -> {
                _status.value = Status.Incompatible(currentState.incompatibility, managerPkg)
            }

            PorterConnectionState.Disconnected -> {
                _status.value = if (managerPkg != null) {
                    Status.InstalledNotRunning(managerPkg)
                } else {
                    Status.NotInstalled
                }
            }
        }
    }

    /**
     * Finds whichever installed app declares a Porter API permission (`*.porter.permission.API`),
     * without assuming any specific package name.
     */
    internal fun findPorterManagerByPermission(context: Context): String? {
        val pm = context.packageManager
        // Fast path: check declared permissions directly via PackageManager
        val directCandidates = listOf(
            "eu.darken.porter.permission.API",
            "eu.zax4r0.porter.permission.API",
        )
        for (perm in directCandidates) {
            runCatching { pm.getPermissionInfo(perm, 0).packageName }
                .getOrNull()
                ?.let { return it }
        }
        // General permission scan: works for any Porter package name / custom build
        return runCatching {
            @Suppress("DEPRECATION")
            val packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            packages.firstOrNull { pkg ->
                pkg.permissions?.any { it.name.endsWith(PORTER_API_PERM_SUFFIX) } == true
            }?.packageName
        }.getOrNull()
    }

    suspend fun requestPermission(): Boolean {
        val conn = Porter.connection.value ?: return false
        return try {
            var state = conn.checkPermission()
            if (state is PermissionState.Denied && !state.permanentlyDenied) {
                state = conn.requestPermission()
            }
            publishPermissionState(conn, state, findPorterManagerByPermission(appContext))
            state is PermissionState.Granted
        } catch (e: PorterConnectionLostException) {
            Log.w(TAG, "Porter restarted while requesting permission: ${e.message}")
            false
        } catch (e: PorterException) {
            Log.w(TAG, "Porter permission request failed: ${e.message}")
            false
        }
    }

    fun launchManagerApp(context: Context): Boolean {
        val pkg = when (val s = _status.value) {
            is Status.Ready -> s.managerPackage
            is Status.NeedsPermission -> s.managerPackage
            is Status.InstalledNotRunning -> s.managerPackage
            is Status.Incompatible -> s.managerPackage
            else -> findPorterManagerByPermission(context)
        } ?: return false
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    suspend fun exec(command: String, timeoutMs: Long = 15_000L): ShellCommandResult {
        val conn = activeConnection ?: return ShellCommandResult(
            exitCode = -1,
            stdout = emptyList(),
            stderr = listOf("Porter is not connected or permission not granted"),
        )
        return try {
            withTimeout(timeoutMs) {
                val res = DirectPorterShell.exec(conn, "sh", "-c", command)
                ShellCommandResult(
                    exitCode = res.exitCode,
                    stdout = res.output.lines().filter { it.isNotEmpty() },
                    stderr = res.errors.lines().filter { it.isNotEmpty() },
                )
            }
        } catch (e: PorterSecurityException) {
            Log.e(TAG, "Porter refused command (no grant): ${e.message}")
            refreshAvailability()
            ShellCommandResult(-1, emptyList(), listOf(e.message ?: "Porter permission revoked"))
        } catch (e: PorterShellException) {
            Log.e(TAG, "Porter shell error: ${e.message}")
            ShellCommandResult(-1, emptyList(), listOf(e.message ?: "Porter shell error"))
        } catch (e: PorterException) {
            Log.e(TAG, "Porter binder error: ${e.message}")
            ShellCommandResult(-1, emptyList(), listOf(e.message ?: "Porter connection error"))
        } catch (e: Exception) {
            Log.e(TAG, "Porter command error: ${e.message}")
            ShellCommandResult(-1, emptyList(), listOf(e.message ?: "Command timed out or failed"))
        }
    }
}
