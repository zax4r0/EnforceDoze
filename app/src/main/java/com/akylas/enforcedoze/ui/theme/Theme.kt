package com.akylas.enforcedoze.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

internal val LocalStatusColors = compositionLocalOf { LightStatusColors }
internal val LocalAppTextStyles = compositionLocalOf<AppTextStyles> {
    error("EnforceDozeTheme is not installed")
}

object AppTheme {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current

    val text: AppTextStyles
        @Composable @ReadOnlyComposable get() = LocalAppTextStyles.current
}

@Composable
fun EnforceDozeTheme(
    darkThemeMode: DarkThemeMode = DarkThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    amoledBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (darkThemeMode) {
        DarkThemeMode.SYSTEM -> systemDark
        DarkThemeMode.LIGHT -> false
        DarkThemeMode.DARK -> true
    }

    val context = LocalContext.current
    var colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> FallbackDarkColors
        else -> FallbackLightColors
    }

    if (useDark && amoledBlack) {
        colorScheme = colorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF08080A),
            surfaceContainer = Color(0xFF0E0E10),
            surfaceContainerHigh = Color(0xFF18181B),
            surfaceContainerHighest = Color(0xFF222226),
        )
    }

    val typography = remember(context) { appTypography(AppFonts.uiFamily(context)) }
    val textStyles = remember(context) { appTextStyles(AppFonts.monoFamily(context)) }
    val reducedMotion = rememberReducedMotion()

    CompositionLocalProvider(
        LocalStatusColors provides if (useDark) DarkStatusColors else LightStatusColors,
        LocalAppTextStyles provides textStyles,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = typography,
            content = content,
        )
    }
}
