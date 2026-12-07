package com.sohail.motorolamusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(
    val key: String,
    val label: String,
    val subtitle: String,
) {
    SYSTEM("system", "System", "Match device dark or light mode"),
    DARK("dark", "AMOLED Dark", "True black canvas with glowing accents"),
    LIGHT("light", "Crisp Light", "Bright porcelain surfaces with high contrast");

    companion object {
        fun fromKey(key: String?): AppThemeMode {
            return entries.firstOrNull { it.key == key } ?: DARK
        }
    }
}

enum class AppAccentTheme(
    val key: String,
    val label: String,
    val darkColor: Color,
    val lightColor: Color,
) {
    VIOLET("violet", "Motorola Violet", VioletDark, VioletLight),
    CYAN("cyan", "Electric Cyan", CyanDark, CyanLight),
    EMERALD("emerald", "Emerald Pulse", EmeraldDark, EmeraldLight),
    ROSE("rose", "Crimson Rose", RoseDark, RoseLight),
    AMBER("amber", "Solar Amber", AmberDark, AmberLight);

    fun accentFor(isDarkTheme: Boolean): Color = if (isDarkTheme) darkColor else lightColor

    companion object {
        fun fromKey(key: String?): AppAccentTheme {
            return entries.firstOrNull { it.key == key } ?: VIOLET
        }
    }
}

@Composable
fun resolveDarkTheme(mode: AppThemeMode): Boolean {
    return when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }
}

@Composable
fun MotorolaMusicTheme(
    darkTheme: Boolean,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentColor,
            secondary = accentColor,
            tertiary = accentColor,
            background = AmoledBackground,
            surface = DarkSurface,
            surfaceVariant = DarkSurfaceVariant,
            onPrimary = onAccentColor(accentColor),
            onBackground = DarkTextPrimary,
            onSurface = DarkTextPrimary,
            onSurfaceVariant = DarkTextSecondary,
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            secondary = accentColor,
            tertiary = accentColor,
            background = LightBackground,
            surface = LightSurface,
            surfaceVariant = LightSurfaceVariant,
            onPrimary = Color.White,
            onBackground = LightTextPrimary,
            onSurface = LightTextPrimary,
            onSurfaceVariant = LightTextSecondary,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
