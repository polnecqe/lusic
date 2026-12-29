package com.example.lusic.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.lusic.Settings

val Accent = Color(0xFFFF7A18)

private fun Color.darken(factor: Float) = copy(red = red * factor, green = green * factor, blue = blue * factor)
private fun Color.onColor() =
    if (red * 0.299f + green * 0.587f + blue * 0.114f > 0.6f) Color.Black else Color.White

private fun darkScheme(accent: Color) = darkColorScheme(
    primary = accent, onPrimary = accent.onColor(),
    secondary = Color(0xFFFF9A1F), tertiary = Color(0xFFFF2D45),
    background = Color(0xFF050505), onBackground = Color(0xFFFFF7F1),
    surface = Color(0xFF0B0908), onSurface = Color(0xFFFFF7F1),
    surfaceContainerLow = Color(0xF2120E0C), surfaceContainer = Color(0xF21A1411),
    surfaceContainerHigh = Color(0xF2201813), surfaceContainerHighest = Color(0xFF332720),
    secondaryContainer = Color(0x40FF7A18), onSecondaryContainer = Color(0xFFFFDDC2),
    onSurfaceVariant = Color(0xFFBDB0A7), outline = Color(0xFF5A4A40)
)

private fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent.darken(0.65f), onPrimary = Color.White,
    background = Color(0xFFFFFAF6), onBackground = Color(0xFF1D120A),
    surface = Color(0xFFFFFAF6), onSurface = Color(0xFF1D120A),
    surfaceContainer = Color(0xF7FFF1E6), surfaceContainerHigh = Color(0xF7FFEADB),
    surfaceContainerHighest = Color(0xFFFFDFC9),
    secondaryContainer = Color(0xFFFFDCC2), onSecondaryContainer = Color(0xFF3A1600),
    onSurfaceVariant = Color(0xFF66574D)
)

/** Carte de verre flottante : voile translucide et reflet sur le bord. */
@Composable
fun Modifier.card(radius: Int): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    val top = Color.White.copy(alpha = if (dark) 0.11f else 0.85f)
    val bottom = Color.White.copy(alpha = if (dark) 0.04f else 0.55f)
    return clip(shape).background(Brush.verticalGradient(listOf(top, bottom))).glass(shape)
}

fun Modifier.glass(shape: Shape) =
    border(1.dp, Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x33FF7A18))), shape)

@Composable
fun appBackground(): Brush = Brush.verticalGradient(
    if (MaterialTheme.colorScheme.background.red < 0.5f)
        listOf(Color(0xFF3A1800), Color(0xFF060504), Color(0xFF060504), Color(0xFF2B0B03))
    else listOf(Color(0xFFFFE2CC), Color(0xFFFFFAF6), Color(0xFFFFEBE0))
)

@Composable
fun LusicTheme(content: @Composable () -> Unit) {
    val theme = Settings.theme
    val light = theme == "light" || (theme == "auto" && !isSystemInDarkTheme())
    val accent = Settings.accentColors[Settings.accentColor] ?: Accent
    val colors = if (light) lightScheme(accent) else darkScheme(accent)
    val view = LocalView.current
    SideEffect {
        val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
        bars.isAppearanceLightStatusBars = light
        bars.isAppearanceLightNavigationBars = light
    }
    MaterialTheme(colorScheme = colors, typography = Typography, shapes = Shapes(
        extraSmall = RoundedCornerShape(18.dp), small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp))) {
        Box(Modifier.fillMaxSize().background(appBackground())) {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}
