package com.akylas.enforcedoze.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher

/**
 * Dispatches runtime, settings-intent, or privileged permission requests for [permId].
 */
internal fun dispatchPermissionRequest(
    context: Context,
    permId: String,
    runtimePermLauncher: ActivityResultLauncher<Array<String>>,
    onGrantPrivileged: (String) -> Unit,
) {
    when (permId) {
        "android.permission.POST_NOTIFICATIONS" -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runtimePermLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }

        "android.permission.READ_PHONE_STATE" -> {
            runtimePermLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE))
        }

        "BATTERY_WHITELIST" -> {
            runCatching {
                val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                context.startActivity(i)
            }.onFailure {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        "android.permission.WRITE_SETTINGS" -> {
            val i = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(i)
        }

        "android.permission.PACKAGE_USAGE_STATS" -> {
            runCatching {
                val i = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        data = Uri.parse("package:${context.packageName}")
                    }
                }
                context.startActivity(i)
            }.onFailure {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
        }

        "NOTIFICATION_LISTENER" -> {
            val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            context.startActivity(i)
        }

        else -> onGrantPrivileged(permId)
    }
}

/** Resolves the TopAppBar title for the active tab or sub-screen. */
internal fun resolveAppBarTitle(tab: MainTab, subScreen: SubScreen): String = when (subScreen) {
    SubScreen.NONE -> when (tab) {
        MainTab.DASHBOARD -> "EnforceDoze"
        MainTab.SETTINGS -> "Settings"
        MainTab.STATS -> "Battery"
        MainTab.TUNABLES -> "Tunables"
    }
    SubScreen.WHITELIST_APPS -> "Doze Whitelist"
    SubScreen.BLOCK_APPS -> "App Blocklist"
    SubScreen.BLOCK_NOTIFICATIONS -> "Notification Blocklist"
    SubScreen.DEBUG_LOGS -> "Debug Logs"
    SubScreen.TASKER_BROADCASTS -> "Tasker Broadcasts"
    SubScreen.ABOUT -> "About EnforceDoze"
}
