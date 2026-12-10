package com.davidsakbulut.porthole.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

// PORTHOLE palette — deep navy surfaces with teal / cyan accents.
val Navy950 = Color(0xFF050912)
val Navy900 = Color(0xFF080E1A)
val Navy800 = Color(0xFF0F1B2D)
val Navy700 = Color(0xFF16263E)
val Navy600 = Color(0xFF1E324F)

val Teal400 = Color(0xFF6EE7B7)
val Teal500 = Color(0xFF4FC3A1)
val Cyan400 = Color(0xFF38BDF8)
val Cyan500 = Color(0xFF0EA5E9)

val Slate100 = Color(0xFFF1F5F9)
val Slate200 = Color(0xFFE2E8F0)
val Slate300 = Color(0xFFCBD5E1)
val Slate400 = Color(0xFF94A3B8)
val Slate500 = Color(0xFF64748B)

val Amber400 = Color(0xFFFBBF24)
val Emerald400 = Color(0xFF34D399)
val Rose400 = Color(0xFFFB7185)
val Rose500 = Color(0xFFF43F5E)

val Mono = FontFamily.Monospace

private val PortholeColors = darkColorScheme(
    primary = Teal500,
    onPrimary = Navy900,
    secondary = Cyan400,
    onSecondary = Navy900,
    background = Navy900,
    onBackground = Slate100,
    surface = Navy800,
    onSurface = Slate100,
    surfaceVariant = Navy700,
    onSurfaceVariant = Slate400,
    outline = Navy600,
    error = Rose400,
)

@Composable
fun PortholeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = PortholeColors, content = content)
}
