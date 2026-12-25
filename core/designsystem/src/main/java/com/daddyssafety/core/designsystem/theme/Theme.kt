package com.daddyssafety.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val DaddySafetyDarkColorScheme = darkColorScheme(
    primary = DarkSafetyTokens.primaryBlue,
    onPrimary = DarkSafetyTokens.onPrimary,
    primaryContainer = DarkSafetyTokens.cardElevated,
    onPrimaryContainer = DarkSafetyTokens.cyan,
    secondary = DarkSafetyTokens.purple,
    onSecondary = DarkSafetyTokens.onPrimary,
    secondaryContainer = DarkSafetyTokens.purpleSoft,
    onSecondaryContainer = DarkSafetyTokens.violet,
    tertiary = DarkSafetyTokens.cyan,
    onTertiary = DarkSafetyTokens.background,
    background = DarkSafetyTokens.background,
    onBackground = DarkSafetyTokens.textPrimary,
    surface = DarkSafetyTokens.surface,
    onSurface = DarkSafetyTokens.textPrimary,
    surfaceVariant = DarkSafetyTokens.card,
    onSurfaceVariant = DarkSafetyTokens.textSecondary,
    outline = DarkSafetyTokens.border,
    outlineVariant = DarkSafetyTokens.surfaceElevated,
    error = DarkSafetyTokens.alert,
    onError = DarkSafetyTokens.onPrimary,
    errorContainer = DarkSafetyTokens.alertSoft,
    onErrorContainer = DarkSafetyTokens.alert
)

private val DaddySafetyLightColorScheme = lightColorScheme(
    primary = LightSafetyTokens.primaryBlue,
    onPrimary = LightSafetyTokens.onPrimary,
    primaryContainer = LightSafetyTokens.surfaceElevated,
    onPrimaryContainer = LightSafetyTokens.primaryBlue,
    secondary = LightSafetyTokens.purple,
    onSecondary = LightSafetyTokens.onPrimary,
    secondaryContainer = LightSafetyTokens.purpleSoft,
    onSecondaryContainer = LightSafetyTokens.purple,
    tertiary = LightSafetyTokens.cyan,
    onTertiary = LightSafetyTokens.onPrimary,
    background = LightSafetyTokens.background,
    onBackground = LightSafetyTokens.textPrimary,
    surface = LightSafetyTokens.surface,
    onSurface = LightSafetyTokens.textPrimary,
    surfaceVariant = LightSafetyTokens.surfaceElevated,
    onSurfaceVariant = LightSafetyTokens.textSecondary,
    outline = LightSafetyTokens.border,
    outlineVariant = LightSafetyTokens.surfaceElevated,
    error = LightSafetyTokens.alert,
    onError = LightSafetyTokens.onPrimary,
    errorContainer = LightSafetyTokens.alertSoft,
    onErrorContainer = LightSafetyTokens.alert
)

private val LocalSafetyTokens = staticCompositionLocalOf { DarkSafetyTokens }

object SafetyTheme {
    val colors: SafetyColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSafetyTokens.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalSafetyTokens.current.isDark
}

@Composable
fun resolveIsDark(themeMode: SafetyThemeMode): Boolean = when (themeMode) {
    SafetyThemeMode.SYSTEM -> isSystemInDarkTheme()
    SafetyThemeMode.DARK -> true
    SafetyThemeMode.LIGHT -> false
}

@Composable
fun DaddySafetyTheme(
    themeMode: SafetyThemeMode = SafetyThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDark(themeMode)
    val tokens = if (isDark) DarkSafetyTokens else LightSafetyTokens
    val colorScheme = if (isDark) DaddySafetyDarkColorScheme else DaddySafetyLightColorScheme

    CompositionLocalProvider(LocalSafetyTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SafetyTypography,
            shapes = SafetyShapes,
            content = content
        )
    }
}
