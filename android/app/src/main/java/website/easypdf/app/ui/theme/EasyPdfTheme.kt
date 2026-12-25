package website.easypdf.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Shared Brand Constants
val BrandBlue = Color(0xFF1A56DB)
val BrandCrimson = Color(0xFFE12D48)
val BrandTeal = Color(0xFF0D9488)
val AccentOrange = Color(0xFFC2410C)
val OnAccentOrange = Color(0xFFFFFFFF)
val AccentOrangeHover = Color(0xFF9A3412)

@Immutable
data class EasyPdfPalette(
    val isDark: Boolean,
    val brandNavy: Color,
    val primary: Color,
    val secondary: Color,
    val accentOrange: Color,
    val onAccentOrange: Color,
    val accentOrangeSoft: Color,
    val success: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val surface: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
)

// Exact Light Palette from Stitch EasyPDF Design
val LightEasyPdfPalette = EasyPdfPalette(
    isDark = false,
    brandNavy = Color(0xFF16337A),
    primary = Color(0xFF003FB1),
    secondary = Color(0xFFBA0230),
    accentOrange = AccentOrange,
    onAccentOrange = OnAccentOrange,
    accentOrangeSoft = Color(0xFFFFF7ED),
    success = Color(0xFF006E2D),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    surface = Color(0xFFF8F9FF),
    surfaceLowest = Color(0xFFFFFFFF),
    surfaceLow = Color(0xFFEFF4FF),
    surfaceContainer = Color(0xFFE5EEFF),
    onSurface = Color(0xFF0B1C30),
    onSurfaceVariant = Color(0xFF434654),
    outline = Color(0xFF737686),
    outlineVariant = Color(0xFFC3C5D7),
)

// Exact Dark Palette from Stitch EasyPDF Design
val DarkEasyPdfPalette = EasyPdfPalette(
    isDark = true,
    brandNavy = Color(0xFFB5C4FF),
    primary = Color(0xFFB5C4FF),
    secondary = Color(0xFFFFB3B4),
    accentOrange = Color(0xFFC2410C),
    onAccentOrange = Color(0xFFFFFFFF),
    accentOrangeSoft = Color(0xFF3A1F14),
    success = Color(0xFF62DF7D),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF031427),
    surfaceLowest = Color(0xFF0A1B2E),
    surfaceLow = Color(0xFF102034),
    surfaceContainer = Color(0xFF1B2B3F),
    onSurface = Color(0xFFD3E4FE),
    onSurfaceVariant = Color(0xFFC3C5D7),
    outline = Color(0xFF8D90A0),
    outlineVariant = Color(0xFF37475E),
)

val LocalEasyPdfColors = staticCompositionLocalOf { LightEasyPdfPalette }

object EasyPdfColors {
    val current: EasyPdfPalette
        @Composable
        get() = LocalEasyPdfColors.current
}

private val LightMaterialScheme = lightColorScheme(
    primary = LightEasyPdfPalette.accentOrange,
    onPrimary = LightEasyPdfPalette.onAccentOrange,
    secondary = LightEasyPdfPalette.primary,
    onSecondary = Color.White,
    tertiary = BrandTeal,
    onTertiary = Color.White,
    background = LightEasyPdfPalette.surface,
    onBackground = LightEasyPdfPalette.onSurface,
    surface = LightEasyPdfPalette.surface,
    onSurface = LightEasyPdfPalette.onSurface,
    surfaceVariant = LightEasyPdfPalette.surfaceLow,
    onSurfaceVariant = LightEasyPdfPalette.onSurfaceVariant,
    outline = LightEasyPdfPalette.outline,
    outlineVariant = LightEasyPdfPalette.outlineVariant,
    error = LightEasyPdfPalette.error,
    onError = Color.White,
    errorContainer = LightEasyPdfPalette.errorContainer,
    onErrorContainer = LightEasyPdfPalette.onErrorContainer,
)

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkEasyPdfPalette.accentOrange,
    onPrimary = DarkEasyPdfPalette.onAccentOrange,
    secondary = DarkEasyPdfPalette.primary,
    onSecondary = Color(0xFF00297A),
    tertiary = Color(0xFF6BD8CB),
    onTertiary = Color(0xFF003732),
    background = DarkEasyPdfPalette.surface,
    onBackground = DarkEasyPdfPalette.onSurface,
    surface = DarkEasyPdfPalette.surface,
    onSurface = DarkEasyPdfPalette.onSurface,
    surfaceVariant = DarkEasyPdfPalette.surfaceLow,
    onSurfaceVariant = DarkEasyPdfPalette.onSurfaceVariant,
    outline = DarkEasyPdfPalette.outline,
    outlineVariant = DarkEasyPdfPalette.outlineVariant,
    error = DarkEasyPdfPalette.error,
    onError = Color(0xFF690005),
    errorContainer = DarkEasyPdfPalette.errorContainer,
    onErrorContainer = DarkEasyPdfPalette.onErrorContainer,
)

@Composable
fun EasyPdfTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkEasyPdfPalette else LightEasyPdfPalette
    val scheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalEasyPdfColors provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            content = content,
        )
    }
}
