package com.phonecam.app.ui

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Cores da marca (ver DESIGN.md). */
object Brand {
    val Blue700 = Color(0xFF1D4ED8)
    val Blue600 = Color(0xFF2563EB)
    val Blue500 = Color(0xFF3B82F6)
    val Sky400 = Color(0xFF38BDF8)
    val Blue100 = Color(0xFFDBEAFE)
    val Blue50 = Color(0xFFEEF5FF)
    val Mist = Color(0xFFF4F8FF)
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF0B1B3F)
    val Slate = Color(0xFF5B6B8C)

    /** Slate escurecido para manter 4,5:1 sobre blue-100. */
    val SlateStrong = Color(0xFF45557A)
    val Live = Color(0xFF10B981)

    /** Versões escuras de live/danger, só para texto legível. */
    val LiveText = Color(0xFF047857)
    val LiveSoft = Color(0xFFE7F8F1)
    val Danger = Color(0xFFEF4444)
    val DangerText = Color(0xFFC81E1E)
    val DangerSoft = Color(0xFFFEF1F1)

    /** Gradiente da marca, 135°. */
    val Gradient = Brush.linearGradient(listOf(Blue700, Blue500, Sky400), Offset.Zero, Offset.Infinite)

    /** Trecho escuro do gradiente: onde há texto branco por cima. */
    val TextGradient = Brush.linearGradient(listOf(Blue700, Blue600), Offset.Zero, Offset.Infinite)
}

private val Colors = lightColorScheme(
    primary = Brand.Blue600,
    onPrimary = Brand.White,
    primaryContainer = Brand.Blue100,
    onPrimaryContainer = Brand.Blue700,
    secondary = Brand.Blue500,
    background = Brand.Mist,
    onBackground = Brand.Ink,
    surface = Brand.White,
    onSurface = Brand.Ink,
    surfaceVariant = Brand.Blue50,
    onSurfaceVariant = Brand.Slate,
    outline = Brand.Blue100,
    error = Brand.DangerText,
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking.sp)

private val Type = Typography(
    displaySmall = style(34, 40, FontWeight.ExtraBold, -0.8f),
    headlineMedium = style(28, 34, FontWeight.ExtraBold, -0.5f),
    titleLarge = style(21, 27, FontWeight.Bold, -0.2f),
    titleMedium = style(17, 23, FontWeight.Bold),
    bodyLarge = style(16, 23, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(16, 20, FontWeight.Bold),
    labelMedium = style(13, 17, FontWeight.SemiBold),
)

@Composable
fun PhoneCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type) {
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(Brand.Blue600, Brand.Blue500.copy(alpha = 0.3f)),
            content = content,
        )
    }
}
