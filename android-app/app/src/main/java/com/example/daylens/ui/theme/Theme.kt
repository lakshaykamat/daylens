package com.example.daylens.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.daylens.data.ThemeMode

private val Light = lightColorScheme(
    primary = Forest, onPrimary = Color.White,
    primaryContainer = Sage, onPrimaryContainer = Color(0xFF1B3422),
    secondary = Violet, secondaryContainer = Color(0xFFE9E1EE), onSecondaryContainer = Color(0xFF352A42),
    background = Parchment, surface = Parchment, onBackground = Ink, onSurface = Ink,
    surfaceVariant = Color(0xFFEAE7DC), onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFFF0EDE4), surfaceContainerLow = Color(0xFFEEECE3),
    surfaceContainerHigh = Color(0xFFE8E5DA),
    surfaceContainerLowest = Color(0xFFFCFAF6),
    outline = Color(0xFF827F76), outlineVariant = Color(0xFFE2DED2)
)
private val Dark = darkColorScheme(
    primary = NightGreen, onPrimary = Color(0xFF173825),
    primaryContainer = Color(0xFF9DBFA3), onPrimaryContainer = Color(0xFF182B1D),
    secondary = Color(0xFFC4AFD8), secondaryContainer = Color(0xFF41374A), onSecondaryContainer = Color(0xFFEEDDF7),
    background = Night, surface = Night,
    onBackground = Color(0xFFECE9DF), onSurface = Color(0xFFECE9DF),
    surfaceVariant = Color(0xFF2C322D), onSurfaceVariant = Color(0xFFC4C8BD),
    surfaceContainer = Color(0xFF252B27), surfaceContainerLow = Color(0xFF252925),
    surfaceContainerHigh = Color(0xFF303630),
    surfaceContainerLowest = Color(0xFF242925),
    outline = Color(0xFF92998F), outlineVariant = Color(0xFF363E37)
)

@Composable
fun DayLensTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography,
        shapes = DaylensShapes, content = content)
}
