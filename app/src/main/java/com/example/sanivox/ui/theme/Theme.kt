package com.example.sanivox.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.sanivox.DarkModeController

internal val DarkColorScheme = darkColorScheme(
    primary = BlueLight,
    onPrimary = Color(0xFF00213F),
    primaryContainer = BlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E6FB),
    secondary = BlueLight,
    onSecondary = Color(0xFF00213F),
    secondaryContainer = Color(0xFF263A50),
    onSecondaryContainer = Color(0xFFD6E6FB),
    tertiary = OrangeLight,
    onTertiary = Color(0xFF2E1200),
    tertiaryContainer = OrangeContainerDark,
    onTertiaryContainer = Color(0xFFFFDCC7),
    error = RedLight,
    onError = Color(0xFF3B0503),
    errorContainer = Color(0xFF6E1512),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Night0,
    onBackground = Color(0xFFE8EDF3),
    surface = Night0,
    onSurface = Color(0xFFE8EDF3),
    surfaceVariant = Night4,
    onSurfaceVariant = Color(0xFFBEC9D5),
    surfaceTint = BlueLight,
    surfaceContainerLowest = Color(0xFF0A0F15),
    surfaceContainerLow = Night1,
    surfaceContainer = Night2,
    surfaceContainerHigh = Night3,
    surfaceContainerHighest = Night4,
    outline = Color(0xFF8795A4),
    outlineVariant = Color(0xFF34414F)
)

internal val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = BlueContainer,
    onPrimaryContainer = Color(0xFF001D36),
    secondary = BluePrimary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8DDF4),
    onSecondaryContainer = Color(0xFF0B2E52),
    tertiary = Orange,
    onTertiary = Color.White,
    tertiaryContainer = OrangeContainer,
    onTertiaryContainer = Color(0xFF3A1500),
    error = Red,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Day0,
    onBackground = Color(0xFF10161D),
    surface = Day0,
    onSurface = Color(0xFF10161D),
    surfaceVariant = Day3,
    onSurfaceVariant = Color(0xFF414C58),
    surfaceTint = BluePrimary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Day1,
    surfaceContainer = Day2,
    surfaceContainerHigh = Day3,
    surfaceContainerHighest = Day4,
    outline = Color(0xFF6B7784),
    outlineVariant = Color(0xFFC6D1DD)
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Sin colores dinámicos (Material You): la paleta de Color.kt debe ser igual en todos los dispositivos.
@Composable
fun SanivoxTheme(
    darkTheme: Boolean = DarkModeController.darkMode.value,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    SideEffect {
        // El modo oscuro es el de la app y puede no coincidir con el del sistema.
        val ventana = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(ventana, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        shapes = Formas,
        typography = Typography,
        content = content
    )
}
