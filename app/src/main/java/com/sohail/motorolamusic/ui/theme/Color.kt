package com.sohail.motorolamusic.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val AmoledBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF09090D)
val DarkSurfaceVariant = Color(0xFF13121A)
val DarkTextPrimary = Color(0xFFFFFFFF)
val DarkTextSecondary = Color(0xFFA19BAF)
val DarkDivider = Color(0x18FFFFFF)

val LightBackground = Color(0xFFF5F4F9)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEBE9F2)
val LightTextPrimary = Color(0xFF1B1924)
val LightTextSecondary = Color(0xFF6A6678)
val LightDivider = Color(0xFFE2DFEC)

val VioletDark = Color(0xFFB58CFF)
val VioletLight = Color(0xFF7546A8)

val CyanDark = Color(0xFF4CD8FF)
val CyanLight = Color(0xFF0079A8)

val EmeraldDark = Color(0xFF55D69A)
val EmeraldLight = Color(0xFF187D52)

val RoseDark = Color(0xFFFF6B8B)
val RoseLight = Color(0xFFC42B50)

val AmberDark = Color(0xFFFFB85C)
val AmberLight = Color(0xFFB86A00)

fun onAccentColor(accent: Color): Color {
    return if (accent.luminance() > 0.45f) Color(0xFF08080A) else Color.White
}
