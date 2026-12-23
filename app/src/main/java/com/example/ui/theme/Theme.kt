package com.example.ui.theme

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

private val DarkColorScheme = darkColorScheme(
    primary = PurpleGlow,
    onPrimary = Color.Black,
    primaryContainer = AuraPrimaryVariant,
    onPrimaryContainer = Color.White,
    secondary = CyanAccent,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF004D47),
    onSecondaryContainer = Color.White,
    tertiary = AuraTertiary,
    background = AuraDarkBackground,
    onBackground = Color(0xFFE2E8F0),
    surface = AuraDarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = AuraDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    error = AuraError
)

private val LightColorScheme = lightColorScheme(
    primary = AuraPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0D8FF),
    onPrimaryContainer = AuraPrimaryVariant,
    secondary = Color(0xFF00897B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2DFDB),
    onSecondaryContainer = Color(0xFF004D40),
    tertiary = AuraTertiary,
    background = AuraLightBackground,
    onBackground = Color(0xFF0F172A),
    surface = AuraLightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = AuraLightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    error = AuraError
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to sleek dark AI theme
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
