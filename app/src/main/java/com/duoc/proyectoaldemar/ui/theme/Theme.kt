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
    secondary = Color(0xFF126477),
    tertiary = SecColor,
    onTertiary = Color(0xFF002F3A),
    tertiaryContainer = DetallesColor,
    onTertiaryContainer = Color(0xFF00303A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF164B60),
    background = FondoGeneralColor,
    onBackground = TextColor,
    surface = Color.White,
    surfaceContainerLow = Color(0xFFF3F8FC),
    surfaceContainer = Color(0xFFEDF4FA),
    surfaceContainerHigh = Color(0xFFE7F0F7),
    surfaceContainerHighest = Color(0xFFE1EBF2),
    onSurface = TextColor,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF334155),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    outline = Color(0xFF637582),
    outlineVariant = Color(0xFFD6E2E9)
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkMainColor,
    onPrimary = Color(0xFF003554),
    primaryContainer = Color(0xFF004D73),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFF8DDCE9),
    tertiary = DarkSecColor,
    onTertiary = Color(0xFF002F3A),
    tertiaryContainer = Color(0xFF164352),
    onTertiaryContainer = Color(0xFFB4F0FA),
    onSecondary = Color(0xFF003554),
    secondaryContainer = Color(0xFF00405C),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF101923),
    onBackground = Color(0xFFF1F7FA),
    surface = Color(0xFF192833),
    surfaceContainerLow = Color(0xFF152530),
    surfaceContainer = Color(0xFF192833),
    surfaceContainerHigh = Color(0xFF243B49),
    surfaceContainerHighest = Color(0xFF293E4D),
    onSurface = Color(0xFFF1F7FA),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFA4BAC9),
    error = Color(0xFFF87171),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF8AA4B3),
    outlineVariant = Color(0xFF354B58)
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
