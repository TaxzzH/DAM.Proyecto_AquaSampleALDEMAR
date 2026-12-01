package com.duoc.proyectoaldemar.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = MainColor,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F7FA),
    onPrimaryContainer = Color(0xFF003554),
    secondary = SecColor,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0288D1),
    background = FondoGeneralColor,
    onBackground = TextColor,
    surface = Color.White,
    onSurface = TextColor,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    outline = Color(0xFF94A3B8)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkMainColor,
    onPrimary = Color(0xFF003554),
    primaryContainer = Color(0xFF004D73),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = DarkSecColor,
    onSecondary = Color(0xFF003554),
    secondaryContainer = Color(0xFF00405C),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = DarkFondoGeneralColor,
    onBackground = DarkTextColor,
    surface = DarkDetallesColor,
    onSurface = DarkTextColor,
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFF87171),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF64748B)
)

@Composable
fun EP2_ProyectoALDEMARTheme(
    darkTheme: Boolean = ThemePreferences.esModoOscuroActivo(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
