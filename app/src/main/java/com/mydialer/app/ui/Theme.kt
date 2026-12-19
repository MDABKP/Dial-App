package com.mydialer.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.mydialer.app.data.AppSettings

val CallGreen = Color(0xFF1FBF4F)
val CallRed = Color(0xFFE53935)

/** Colours for the call-app look (pill header, keys, dial panel). */
object DialColors {
    private val dark: Boolean
        @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val chip: Color @Composable get() = if (dark) Color(0xFF1F1F1F) else Color(0xFFEDEDED)
    val chipSelected: Color @Composable get() = if (dark) Color(0xFF454545) else Color(0xFFD2D2D2)
    val key: Color @Composable get() = if (dark) Color(0xFF282828) else Color(0xFFE3E3E3)
    val panelTop: Color @Composable get() = if (dark) Color(0xFF1D1D1D) else Color(0xFFF2F2F2)
    val divider: Color @Composable get() = if (dark) Color(0xFF2A2A2A) else Color(0xFFDDDDDD)
    val handle: Color @Composable get() = if (dark) Color(0xFF5A5A5A) else Color(0xFFB5B5B5)
}

@Composable
fun DialerTheme(forceDark: Boolean = false, content: @Composable () -> Unit) {
    AppSettings.init(LocalContext.current)
    val dark = forceDark || when (AppSettings.themeMode) {
        AppSettings.THEME_DARK -> true
        AppSettings.THEME_LIGHT -> false
        else -> isSystemInDarkTheme()
    }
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

    // Keep status/navigation bar icons readable when the app theme differs from the system theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
