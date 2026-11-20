package com.tasrif.duemitra.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.tasrif.duemitra.Tx

val Navy = Color(0xFF0B3D6B)
val NavyDeep = Color(0xFF06223D)
val Teal = Color(0xFF0D9488)
val Mint = Color(0xFF2DD4BF)
val Saffron = Color(0xFFF59E0B)
val Danger = Color(0xFFDC2626)
val Success = Color(0xFF059669)
val Info = Color(0xFF2563EB)
val Warn = Color(0xFFD97706)
val WhatsGreen = Color(0xFF16A34A)

val HeroBrush = Brush.linearGradient(listOf(NavyDeep, Navy, Teal))
val TopBrush = Brush.horizontalGradient(listOf(NavyDeep, Navy))

val LocalTx = compositionLocalOf { Tx(true) }

private val LightColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    secondary = Teal,
    tertiary = Saffron,
    background = Color(0xFFF3F5F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFE2E8F0),
    error = Danger
)

private val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = NavyDeep,
    secondary = Teal,
    tertiary = Saffron,
    background = Color(0xFF0B1220),
    surface = Color(0xFF151D2F),
    surfaceVariant = Color(0xFF1C263B),
    onBackground = Color(0xFFE5E7EB),
    onSurface = Color(0xFFE5E7EB),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF26324B),
    error = Color(0xFFF87171)
)

@Composable
fun DueTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
