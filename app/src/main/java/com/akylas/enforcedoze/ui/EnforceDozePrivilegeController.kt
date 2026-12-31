package com.akylas.enforcedoze.ui

import android.content.Context
import com.akylas.enforcedoze.DeviceProfileEngine
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.PrivilegeExecutor
import com.akylas.enforcedoze.ProfileHelper
import com.akylas.enforcedoze.ProfileKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Handles privileged backend checks (Porter/Root), permission grants, and work/Private Space
 * profile detection for [EnforceDozeViewModel].
 */
internal class EnforceDozePrivilegeController(
    private val context: Context,
    private val uiState: MutableStateFlow<EnforceDozeUiState>,
    private val showMessage: (String) -> Unit,
) {
    fun refreshPermissions() {
        uiState.update { it.copy(permissions = DeviceProfileEngine.inspectPermissions(context)) }
    }

    suspend fun refreshProfiles(loadPrivateSpaceApps: Boolean = false) {
        val profiles = ProfileHelper.detectProfiles(context)
        val privateSpace = profiles.firstOrNull { it.kind == ProfileKind.PRIVATE_SPACE }
        val work = profiles.firstOrNull { it.kind == ProfileKind.WORK_PROFILE }
        uiState.update { it.copy(privateSpaceProfile = privateSpace, workProfile = work) }
        if (loadPrivateSpaceApps && privateSpace != null && privateSpace.isUnlocked && privateSpace.shellAccessible) {
            uiState.update { it.copy(isLoadingPrivateSpace = true) }
            val psApps = ProfileHelper.loadProfileApps(context, privateSpace).map { info ->
                InstalledAppEntry(info.packageName, info.label, info.isSystem, info.userId, info.profileKind)
            }
            uiState.update { it.copy(privateSpaceApps = psApps, isLoadingPrivateSpace = false) }
        } else if (privateSpace == null || !privateSpace.isUnlocked) {
            uiState.update { it.copy(privateSpaceApps = emptyList(), isLoadingPrivateSpace = false) }
        }
    }

    suspend fun requestPorterPermission() {
        if (PorterController.requestPermission()) {
            showMessage("Porter access granted")
            autoGrantCorePermissionsIfNeeded()
        } else {
            PorterController.refreshAvailability()
        }
    }

    suspend fun probeRootAccess() {
        if (PrivilegeExecutor.probeRoot(context)) {
            showMessage("Root (SU) access granted")
            autoGrantCorePermissionsIfNeeded()
        } else {
            showMessage("Root access unavailable or denied")
        }
    }

    suspend fun autoGrantCorePermissionsIfNeeded() {
        val coreMissing = DeviceProfileEngine.inspectPermissions(context)
            .any { it.autoSelected && it.canGrantViaShell && !it.isGranted }
        if (!coreMissing) {
            refreshPermissions()
            return
        }
        grantAllViaPrivileged(silentIfOk = true)
    }

    suspend fun grantAllViaPrivileged(silentIfOk: Boolean = false) {
        uiState.update { it.copy(isGrantingPermissions = true) }
        val ok = PrivilegeExecutor.grantCorePermissions(context)
        uiState.update { it.copy(isGrantingPermissions = false) }
        refreshPermissions()
        if (!silentIfOk) {
            showMessage(
                if (ok) "Core permissions granted automatically"
                else "Connect Porter or Root first to auto-grant shell permissions"
            )
        }
    }

    suspend fun grantSingleOptionalPermission(permissionId: String) {
        val ok = PrivilegeExecutor.grantOptionalPermission(context, permissionId)
        refreshPermissions()
        if (ok) showMessage("Permission granted")
    }

    suspend fun syncModeAccess(mode: ExecutionMode) {
        when (mode) {
            ExecutionMode.PORTER -> {
                PorterController.refreshAvailability()
                if (PorterController.status.value is PorterController.Status.NeedsPermission) {
                    requestPorterPermission()
                } else if (PorterController.isReady) {
                    autoGrantCorePermissionsIfNeeded()
                }
            }
            ExecutionMode.ROOT -> probeRootAccess()
            ExecutionMode.ADB_ONLY -> refreshPermissions()
        }
    }
}
