package com.snapmedia.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.snapmedia.app.core.model.ThemeMode

private val DarkColors = darkColorScheme(
    primary = SnapRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A1311),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = SnapAmber,
    onSecondary = Color(0xFF1A1400),
    tertiary = SnapEmerald,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted
)

private val LightColors = lightColorScheme(
    primary = SnapRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5E3),
    onPrimaryContainer = Color(0xFF5C0C08),
    secondary = SnapAmber,
    onSecondary = Color(0xFF211A00),
    tertiary = SnapEmerald,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted
)

@Composable
fun SnapMediaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        isDark -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SnapMediaTypography,
        content = content
    )
}
