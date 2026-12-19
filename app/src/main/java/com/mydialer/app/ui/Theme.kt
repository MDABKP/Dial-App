package com.mydialer.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mydialer.app.data.AppSettings

val CallGreen = Color(0xFF1FBF4F)
val CallRed = Color(0xFFE53935)

@Composable
fun isDarkTheme(themeMode: Int): Boolean = when (themeMode) {
    AppSettings.THEME_DARK -> true
    AppSettings.THEME_LIGHT -> false
    else -> isSystemInDarkTheme()
}

@Composable
fun DialerTheme(
    themeMode: Int = AppSettings.THEME_SYSTEM,
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = forceDark || isDarkTheme(themeMode)
    val scheme = if (dark) {
        darkColorScheme(
            primary = CallGreen,
            onPrimary = Color.White,
            background = Color.Black,
            onBackground = Color(0xFFF2F2F2),
            surface = Color(0xFF1B1B1B),
            onSurface = Color(0xFFF2F2F2),
            surfaceVariant = Color(0xFF262626),
            onSurfaceVariant = Color(0xFFAAAAAA),
            secondaryContainer = Color(0xFF3A3A3A),
            onSecondaryContainer = Color.White,
            error = Color(0xFFFF6B63),
        )
    } else {
        lightColorScheme(
            primary = CallGreen,
            onPrimary = Color.White,
            background = Color(0xFFF6F6F6),
            onBackground = Color(0xFF111111),
            surface = Color.White,
            onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFEBEBEB),
            onSurfaceVariant = Color(0xFF666666),
            secondaryContainer = Color(0xFFD9D9D9),
            onSecondaryContainer = Color(0xFF111111),
            error = Color(0xFFD32F2F),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
