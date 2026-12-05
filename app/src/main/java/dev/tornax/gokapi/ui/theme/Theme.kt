package dev.tornax.gokapi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Typography
import androidx.compose.ui.unit.sp
import dev.tornax.gokapi.R

/** Design tokens from `docs/design.html` (`.app` / `.app.dark`). */
@Immutable
data class GokapiColors(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val field: Color,
    val search: Color,
    val off: Color,
    val danger: Color,
    val dangerBg: Color,
    val dangerLine: Color,
    val soft: Color,
    val accent: Color,
    val accentText: Color,
    val chevron: Color,
    val fileIconFold: Color,
    val toastBg: Color,
    val toastCheck: Color,
    val dangerButton: Color,
    val scrim: Color,
)

private val Accent = Color(0xFF2F5BEA)

val LightGokapiColors = GokapiColors(
    bg = Color(0xFFF4F5F7),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF15171C),
    muted = Color(0xFF5A616D),
    line = Color(0xFFECEEF2),
    field = Color(0xFFCDD2DA),
    search = Color(0xFFE6E9EE),
    off = Color(0xFFB9BFC9),
    danger = Color(0xFFB42318),
    dangerBg = Color(0xFFFDECEA),
    dangerLine = Color(0xFFF3C5C0),
    soft = Color(0xFFE8EEFE),
    accent = Accent,
    accentText = Color(0xFF2F5BEA),
    chevron = Color(0xFF8A919C),
    fileIconFold = Color(0xFFA9BCF5),
    toastBg = Color(0xFF2A2D34),
    toastCheck = Color(0xFF7EE2A8),
    dangerButton = Color(0xFFB42318),
    scrim = Color(0x8015171C),
)

val DarkGokapiColors = GokapiColors(
    bg = Color(0xFF111317),
    surface = Color(0xFF1C1F25),
    ink = Color(0xFFECEEF2),
    muted = Color(0xFFA3AAB6),
    line = Color(0xFF2A2E36),
    field = Color(0xFF3E434E),
    search = Color(0xFF262A31),
    off = Color(0xFF4A505B),
    danger = Color(0xFFFF9B90),
    dangerBg = Color(0xFF3A1F1D),
    dangerLine = Color(0xFF6A332E),
    soft = Color(0xFF22305A),
    accent = Accent,
    accentText = Color(0xFF9DB4FF),
    chevron = Color(0xFF8A919C),
    fileIconFold = Color(0xFFA9BCF5),
    toastBg = Color(0xFF2A2D34),
    toastCheck = Color(0xFF7EE2A8),
    dangerButton = Color(0xFFB42318),
    scrim = Color(0x8015171C),
)

val LocalGokapiColors = staticCompositionLocalOf { LightGokapiColors }

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Inter = FontFamily(
    inter(FontWeight.Normal),
    inter(FontWeight.Medium),
    inter(FontWeight.SemiBold),
    inter(FontWeight.Bold),
)

private fun typography(): Typography {
    val base = TextStyle(fontFamily = Inter)
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.merge(base),
        displayMedium = t.displayMedium.merge(base),
        displaySmall = t.displaySmall.merge(base),
        headlineLarge = t.headlineLarge.merge(base),
        headlineMedium = t.headlineMedium.merge(base),
        headlineSmall = t.headlineSmall.merge(base),
        titleLarge = t.titleLarge.merge(base),
        titleMedium = t.titleMedium.merge(base),
        titleSmall = t.titleSmall.merge(base),
        bodyLarge = t.bodyLarge.merge(base).copy(fontSize = 16.sp),
        bodyMedium = t.bodyMedium.merge(base),
        bodySmall = t.bodySmall.merge(base),
        labelLarge = t.labelLarge.merge(base),
        labelMedium = t.labelMedium.merge(base),
        labelSmall = t.labelSmall.merge(base),
    )
}

@Composable
fun GokapiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkGokapiColors else LightGokapiColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.surface,
            onSurfaceVariant = colors.muted,
            outline = colors.field,
            outlineVariant = colors.line,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.surface,
            onSurfaceVariant = colors.muted,
            outline = colors.field,
            outlineVariant = colors.line,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(LocalGokapiColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography(), content = content)
    }
}

/** Shortcut: `Gk.colors.muted` */
object Gk {
    val colors: GokapiColors
        @Composable get() = LocalGokapiColors.current
}
