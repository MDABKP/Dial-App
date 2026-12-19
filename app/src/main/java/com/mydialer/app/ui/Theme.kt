package com.mydialer.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val CallGreen = Color(0xFF1FBF4F)
val CallRed = Color(0xFFE53935)

@Composable
fun DialerTheme(forceDark: Boolean = false, content: @Composable () -> Unit) {
    val dark = forceDark || isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = CallGreen,
            onPrimary = Color.White,
            background = Color.Black,
            onBackground = Color(0xFFF2F2F2),
            surface = Color(0xFF121212),
            onSurface = Color(0xFFF2F2F2),
            surfaceVariant = Color(0xFF1E1E1E),
            onSurfaceVariant = Color(0xFFAAAAAA),
            secondaryContainer = Color(0xFF3A3A3A),
            onSecondaryContainer = Color.White,
            error = Color(0xFFFF6B63),
        )
    } else {
        lightColorScheme(
            primary = CallGreen,
            onPrimary = Color.White,
            error = Color(0xFFD32F2F),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
