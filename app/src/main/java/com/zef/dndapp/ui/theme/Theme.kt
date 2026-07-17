package com.zef.dndapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.zef.dndapp.domain.model.AppThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7B61FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A2E80),
    onPrimaryContainer = Color(0xFFE8E0FF),
    secondary = Color(0xFF4A90D9),
    onSecondary = Color.White,
    tertiary = Color(0xFF50C878),
    onTertiary = Color.White,
    background = Color(0xFF121218),
    onBackground = Color(0xFFE8E8F0),
    surface = Color(0xFF1E1E2E),
    onSurface = Color(0xFFE8E8F0),
    surfaceVariant = Color(0xFF2A2A3C),
    onSurfaceVariant = Color(0xFFB0BEC5),
    outline = Color(0xFF3A3A4C),
    error = Color(0xFFFF6969),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF5C4BCC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E0FF),
    onPrimaryContainer = Color(0xFF1A0A4C),
    secondary = Color(0xFF3A7BB5),
    onSecondary = Color.White,
    tertiary = Color(0xFF2E8C57),
    onTertiary = Color.White,
    background = Color(0xFFFFFBFE),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFBFE),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE8E0F0),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF7A7583),
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val ProgrammerColorScheme = darkColorScheme(
    primary = Color(0xFF7B61FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A2E80),
    onPrimaryContainer = Color(0xFFE8E0FF),
    secondary = Color(0xFF4A90D9),
    onSecondary = Color.White,
    tertiary = Color(0xFF50C878),
    onTertiary = Color.White,
    background = Color(0xFF0D0D1A),
    onBackground = Color(0xFFE0E0EE),
    surface = Color(0xFF1A1A2E),
    onSurface = Color(0xFFE0E0EE),
    surfaceVariant = Color(0xFF252540),
    onSurfaceVariant = Color(0xFFA0A0B8),
    outline = Color(0xFF3A3A50),
    error = Color(0xFFFF6969),
    onError = Color.White
)

@Composable
fun DnDAppTheme(
    themeMode: AppThemeMode = AppThemeMode.PROGRAMMER,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.PROGRAMMER -> ProgrammerColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
