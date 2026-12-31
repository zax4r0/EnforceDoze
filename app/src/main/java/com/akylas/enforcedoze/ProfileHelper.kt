package com.akylas.enforcedoze

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ProfileKind(val displayName: String) {
    PERSONAL("Personal"),
    PRIVATE_SPACE("Private Space"),
    WORK_PROFILE("Work Profile"),
    CLONE_PROFILE("Clone Profile"),
    OTHER_PROFILE("Profile"),
}

data class DeviceProfileUser(
    val userId: Int,
    val name: String,
    val kind: ProfileKind,
    val isUnlocked: Boolean,
    val shellAccessible: Boolean,
)

data class ProfilePackageInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val userId: Int,
    val profileKind: ProfileKind,
)

/**
 * Detects Android 15–18 Private Space (`android.os.usertype.profile.PRIVATE`) and secondary
 * profiles (Work / Clone) via `dumpsys user`, respecting `no_debugging_features` restrictions so
 * EnforceDoze never queries blocked profiles and keeps Private Space cleanly filtered.
 */
object ProfileHelper {
    private val USER_HEADER_REGEX = Regex("""UserInfo\{(\d+):([^:}]+):([0-9a-fA-F]+)\}""")

    val PROTECTED_SYSTEM_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.privatespace",
        "com.android.keychain",
        "com.google.android.gms",
    )

    fun currentUserId(): Int = Process.myUid() / 100_000

    fun encodeEntryKey(packageName: String, userId: Int): String =
        if (userId <= 0) packageName.trim() else "$userId:${packageName.trim()}"

    fun decodeEntryKey(entry: String): Pair<Int, String> {
        val trimmed = entry.trim()
        val colon = trimmed.indexOf(':')
        if (colon > 0) {
            val uid = trimmed.substring(0, colon).toIntOrNull()
            val pkg = trimmed.substring(colon + 1).trim()
            if (uid != null && pkg.isNotEmpty()) {
                return uid to pkg
            }
        }
        return 0 to trimmed
    }

    /**
     * Parses `dumpsys user` output into structured profile descriptors, accurately detecting
     * `android.os.usertype.profile.PRIVATE`, `MANAGED`, `CLONE`, unlock state, and
     * `no_debugging_features` shell restrictions.
     */
    fun parseProfilesFromDumpsysUser(dumpsysOutput: String): List<DeviceProfileUser> {
        if (dumpsysOutput.isBlank()) return emptyList()
        val results = mutableListOf<DeviceProfileUser>()
        val lines = dumpsysOutput.lines()

        var currentId: Int? = null
        var currentName: String? = null
        var currentKind: ProfileKind = ProfileKind.OTHER_PROFILE
        var isUnlocked = false
        var inRestrictions = false
        var debuggingBlocked = false

        fun flush() {
            val id = currentId ?: return
            val kind = if (id == 0) ProfileKind.PERSONAL else currentKind
            val fallbackName = when (kind) {
                ProfileKind.PERSONAL -> "Personal"
                ProfileKind.PRIVATE_SPACE -> "Private Space"
                ProfileKind.WORK_PROFILE -> "Work Profile"
                ProfileKind.CLONE_PROFILE -> "Clone Profile"
                ProfileKind.OTHER_PROFILE -> "User $id"
            }
            results.add(
                DeviceProfileUser(
                    userId = id,
                    name = currentName?.ifBlank { fallbackName } ?: fallbackName,
                    kind = kind,
                    isUnlocked = if (id == 0) true else isUnlocked,
                    shellAccessible = !debuggingBlocked,
                )
            )
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            val header = USER_HEADER_REGEX.find(line)
            if (header != null) {
                flush()
                currentId = header.groupValues[1].toIntOrNull()
                currentName = header.groupValues[2].trim()
                currentKind = if (currentId == 0) ProfileKind.PERSONAL else ProfileKind.OTHER_PROFILE
                isUnlocked = false
                inRestrictions = false
                debuggingBlocked = false
                continue
            }
            if (currentId == null) continue

            when {
                line.startsWith("Type:") -> {
                    inRestrictions = false
                    currentKind = when {
                        line.contains("android.os.usertype.profile.PRIVATE") -> ProfileKind.PRIVATE_SPACE
                        line.contains("android.os.usertype.profile.MANAGED") -> ProfileKind.WORK_PROFILE
                        line.contains("android.os.usertype.profile.CLONE") -> ProfileKind.CLONE_PROFILE
                        currentId == 0 -> ProfileKind.PERSONAL
                        else -> ProfileKind.OTHER_PROFILE
                    }
                }

                line.startsWith("State:") -> {
                    inRestrictions = false
                    isUnlocked = line.contains("RUNNING_UNLOCKED")
                }

                line.startsWith("Effective restrictions:") ||
                    line.startsWith("Device policy restrictions:") ||
                    line.startsWith("Local restrictions:") -> {
                    inRestrictions = true
                }

                inRestrictions && line.startsWith("no_debugging_features") -> {
                    debuggingBlocked = true
                }

                line.startsWith("Flags:") ||
                    line.startsWith("Created:") ||
                    line.startsWith("Last logged in:") ||
                    line.startsWith("Start time:") ||
                    line.startsWith("Unlock time:") -> {
                    inRestrictions = false
                }
            }
        }
        flush()
        return results
    }

    /**
     * Parses `cmd package list packages -f` lines (`package:/data/app/.../base.apk=com.example.app`).
     */
    fun parsePackageWithPathLines(lines: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (raw in lines) {
            val line = raw.trim()
            if (!line.startsWith("package:")) continue
            val payload = line.removePrefix("package:")
            val eqIdx = payload.lastIndexOf('=')
            if (eqIdx > 0 && eqIdx < payload.length - 1) {
                val apkPath = payload.substring(0, eqIdx).trim()
                val pkg = payload.substring(eqIdx + 1).trim()
                if (pkg.isNotEmpty()) map[pkg] = apkPath
            } else if (payload.isNotEmpty() && !payload.contains(' ')) {
                map[payload] = ""
            }
        }
        return map
    }

    suspend fun detectProfiles(context: Context): List<DeviceProfileUser> = withContext(Dispatchers.IO) {
        if (currentUserId() != 0 || !PrivilegeExecutor.hasPrivilegedBackend(context)) {
            return@withContext emptyList()
        }
        val res = PrivilegeExecutor.execPrivileged(context, "dumpsys user", timeoutMs = 10_000L)
        if (!res.isSuccess || res.stdout.isEmpty()) return@withContext emptyList()
        parseProfilesFromDumpsysUser(res.stdout.joinToString("\n"))
    }

    /**
     * Loads installed apps for a shell-accessible secondary profile (such as Pixel Private Space u10),
     * resolving real labels via PackageManager or the APK archive path on disk.
     */
    suspend fun loadProfileApps(
        context: Context,
        profile: DeviceProfileUser,
    ): List<ProfilePackageInfo> = withContext(Dispatchers.IO) {
        if (!profile.isUnlocked || !profile.shellAccessible) return@withContext emptyList()
        if (!PrivilegeExecutor.hasPrivilegedBackend(context)) return@withContext emptyList()

        val userRes = PrivilegeExecutor.execPrivileged(
            context,
            "cmd package list packages -f -3 --user ${profile.userId}",
            timeoutMs = 12_000L,
        )
        val sysRes = PrivilegeExecutor.execPrivileged(
            context,
            "cmd package list packages -f -s --user ${profile.userId}",
            timeoutMs = 12_000L,
        )

        val userPkgs = parsePackageWithPathLines(userRes.stdout)
        val sysPkgs = parsePackageWithPathLines(sysRes.stdout)
        val pm = context.packageManager

        val combined = mutableListOf<ProfilePackageInfo>()
        for ((pkg, apkPath) in userPkgs) {
            combined.add(
                ProfilePackageInfo(
                    packageName = pkg,
                    label = resolveAppLabel(pm, pkg, apkPath),
                    isSystem = false,
                    userId = profile.userId,
                    profileKind = profile.kind,
                )
            )
        }
        for ((pkg, apkPath) in sysPkgs) {
            if (pkg in userPkgs) continue
            combined.add(
                ProfilePackageInfo(
                    packageName = pkg,
                    label = resolveAppLabel(pm, pkg, apkPath),
                    isSystem = true,
                    userId = profile.userId,
                    profileKind = profile.kind,
                )
            )
        }

        combined.sortedWith(compareBy<ProfilePackageInfo> { it.isSystem }.thenBy { it.label.lowercase() })
    }

    private fun resolveAppLabel(pm: PackageManager, packageName: String, apkPath: String): String {
        // 1. If also installed in Personal (u0), use its cached application label
        runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val label = pm.getApplicationLabel(appInfo).toString().trim()
            if (label.isNotEmpty() && label != packageName) return label
        }
        // 2. Otherwise read the label directly from /data/app/.../base.apk
        if (apkPath.isNotBlank()) {
            runCatching {
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(apkPath, 0)
                }
                val appInfo = pkgInfo?.applicationInfo
                if (appInfo != null) {
                    appInfo.sourceDir = apkPath
                    appInfo.publicSourceDir = apkPath
                    val label = pm.getApplicationLabel(appInfo).toString().trim()
                    if (label.isNotEmpty()) return label
                }
            }
        }
        // 3. Clean human-readable fallback from package name
        val tail = packageName.substringAfterLast('.').replace('_', ' ').replace('-', ' ')
        return tail.replaceFirstChar { it.uppercase() }.ifBlank { packageName }
    }
}
