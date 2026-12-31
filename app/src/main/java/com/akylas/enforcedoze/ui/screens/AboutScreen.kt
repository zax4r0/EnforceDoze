package com.akylas.enforcedoze.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.akylas.enforcedoze.BuildConfig
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

/** About screen showing version, Android 17/18 compatibility highlights, and OSS credits. */
@Composable
fun AboutScreen() {
    val context = LocalContext.current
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
            item(key = "about_hero") {
                ExpressiveCard(highlighted = true) {
                    Text("EnforceDoze", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = AppTheme.text.mono,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Material 3 Expressive standby Doze manager with direct Porter SDK integration, device-aware Pixel screen-off fingerprint protection, and Android 17/18 compatibility.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap)) {
                        FilledTonalButton(
                            onClick = { Utils.openUrl(context, PorterController.PORTER_SETUP_URL) },
                            shape = CircleShape,
                        ) {
                            Text("Porter Docs")
                        }
                        OutlinedButton(
                            onClick = { Utils.openUrl(context, "https://github.com/sponsors/farfromrefug") },
                            shape = CircleShape,
                        ) {
                            Text("Support Project")
                        }
                    }
                }
            }

            item(key = "about_android18") {
                ExpressiveCard {
                    Text("Android 17 & 18 Readiness", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        text = "• Direct Porter SDK (0.9.1) — zero legacy Shizuku dependencies.\n" +
                            "• Pixel & UDFPS safe defaults (Quick Doze on Android 15+, 30s settle delay, instant recovery on wake).\n" +
                            "• Lean single-handler foreground service with special-use FGS subtype.\n" +
                            "• FileProvider + explicit URI permission grants for StrictMode compliance.\n" +
                            "• Android 14–18 device_config device_idle namespace & modern cmd sensor_privacy commands.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "about_oss") {
                ExpressiveCard {
                    Text("Open Source Libraries", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        text = "• Porter API SDK — Matthias Urhahn (d4rken) · Apache 2.0 / MIT\n" +
                            "• Jetpack Compose & Material 3 Expressive — Google · Apache 2.0\n" +
                            "• Kotlin Coroutines — JetBrains · Apache 2.0\n" +
                            "• AndroidX Core, Activity, Browser, Lifecycle — Google · Apache 2.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
