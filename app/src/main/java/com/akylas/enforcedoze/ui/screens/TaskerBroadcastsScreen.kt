package com.akylas.enforcedoze.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

private data class BroadcastSpec(
    val action: String,
    val title: String,
    val description: String,
    val extras: String,
)

/** Reference list of copyable explicit intent actions for Tasker, MacroDroid, and ADB. */
@Composable
fun TaskerBroadcastsScreen(
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    val items = remember {
        listOf(
            BroadcastSpec(
                action = "com.akylas.enforcedoze.ENABLE_FORCEDOZE",
                title = "Enable EnforceDoze",
                description = "Starts standby Doze monitoring immediately.",
                extras = "Extras: None",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.DISABLE_FORCEDOZE",
                title = "Pause EnforceDoze",
                description = "Stops EnforceDoze and restores sensors and radios cleanly.",
                extras = "Extras: None",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.ADD_WHITELIST",
                title = "Add App to Doze Whitelist",
                description = "Exempts a package from Doze mode via Porter, Root, or ADB shell.",
                extras = "Extra: packageName (String, e.g. com.whatsapp)",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.REMOVE_WHITELIST",
                title = "Remove App from Doze Whitelist",
                description = "Removes a package from Android's Doze whitelist.",
                extras = "Extra: packageName (String)",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.CHANGE_SETTING",
                title = "Change a Setting Dynamically",
                description = "Updates a preference and reloads ForceDozeService live.",
                extras = "Extras: settingName & settingValue (true/false or integer seconds)",
            ),
        )
    }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.ScreenTop,
                bottom = AppSpacing.ScreenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            item(key = "tasker_intro") {
                ExpressiveCard {
                    Text(
                        text = "Send these explicit broadcasts from Tasker, MacroDroid, or ADB. Tap any card to copy its action.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(
                items = items,
                key = { it.action },
                contentType = { "broadcast_spec" },
            ) { spec ->
                ExpressiveCard(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Tasker action", spec.action))
                        onCopied("Copied ${spec.action}")
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(spec.title, style = MaterialTheme.typography.titleSmallEmphasized)
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy action",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(spec.action, style = AppTheme.text.mono, color = MaterialTheme.colorScheme.primary)
                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(spec.extras, style = AppTheme.text.packageId, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
