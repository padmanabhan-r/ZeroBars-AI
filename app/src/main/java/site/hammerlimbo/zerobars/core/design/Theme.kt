package site.hammerlimbo.zerobars.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import site.hammerlimbo.zerobars.R

/**
 * The bulletin palette (DESIGN.md). White is the page and green the issuing authority; amber and red appear only on
 * the urgency scale and hazards, and always with words and a filled-step count.
 */
@Immutable
data class ZbPalette(
    val paper: Color,
    val paper2: Color,
    val rule: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val forest: Color,
    val moss: Color,
    val fern: Color,
    val mint: Color,
    val greenTint: Color,
    val onPrimary: Color,
    val low: Color,
    val mod: Color,
    val modInk: Color,
    val modTint: Color,
    val high: Color,
    val highTint: Color,
    val dark: Boolean,
)

val LightPalette = ZbPalette(
    paper = Color(0xFFFFFFFF), paper2 = Color(0xFFF3F5F2), rule = Color(0xFFD9DED9),
    ink = Color(0xFF0F1A14), ink2 = Color(0xFF46524B), ink3 = Color(0xFF66716A),
    forest = Color(0xFF1B4332), moss = Color(0xFF2D6A4F), fern = Color(0xFF52B788), mint = Color(0xFFB7E4C7),
    greenTint = Color(0xFFE3F1E8), onPrimary = Color.White,
    low = Color(0xFF2D6A4F), mod = Color(0xFFF4A261), modInk = Color(0xFF8A4A0B), modTint = Color(0xFFFDEEDF),
    high = Color(0xFFB93A26), highTint = Color(0xFFFBE6E1), dark = false,
)

val DarkPalette = ZbPalette(
    paper = Color(0xFF0F1512), paper2 = Color(0xFF18201B), rule = Color(0xFF2A332D),
    ink = Color(0xFFECF0EC), ink2 = Color(0xFFB9C3BC), ink3 = Color(0xFF8E9A92),
    forest = Color(0xFF1B4332), moss = Color(0xFF7CCB9E), fern = Color(0xFF52B788), mint = Color(0xFFB7E4C7),
    greenTint = Color(0xFF1E3A2B), onPrimary = Color(0xFF0F1A14),
    low = Color(0xFF7CCB9E), mod = Color(0xFFF4A261), modInk = Color(0xFFF7BD8A), modTint = Color(0xFF3A2A1C),
    high = Color(0xFFF08A73), highTint = Color(0xFF3B1F1A), dark = true,
)

val LocalZb = staticCompositionLocalOf { LightPalette }

private fun next(weight: Int) = Font(
    R.font.atkinson_next,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val AtkinsonNext = FontFamily(next(400), next(500), next(600), next(700), next(800))
val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono, FontWeight(400), variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.atkinson_mono, FontWeight(600), variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

/** Tabular figures, so distances and times do not jitter as they change. */
const val TABULAR = "tnum, lnum"

private fun style(size: Int, weight: Int, line: Double, tracking: Double = 0.0) = TextStyle(
    fontFamily = AtkinsonNext,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    letterSpacing = tracking.em,
    fontFeatureSettings = TABULAR,
)

/** Everyday text, at standard Android sizes. Everything is in sp, so it still grows with the phone's font size. */
val ZbTypography = Typography(
    displaySmall = style(32, 800, 1.05, -0.025),   // the Home headline
    headlineMedium = style(28, 800, 1.08, -0.025),
    headlineSmall = style(26, 800, 1.12, -0.02),
    titleLarge = style(20, 800, 1.2, -0.015),      // trip name, section heads
    titleMedium = style(18, 700, 1.15, -0.01),     // app bar title
    titleSmall = style(15, 800, 1.3),              // small bold heads
    bodyLarge = style(16, 400, 1.45),              // answers, body
    bodyMedium = style(14, 400, 1.4),
    bodySmall = style(13, 400, 1.35),
    labelLarge = style(15, 700, 1.0),              // buttons
    labelMedium = style(14, 700, 1.2),             // chips
    labelSmall = style(12, 500, 1.2),              // nav labels
)

/** Triage and SOS: read in an emergency, maybe in sun or with gloves, so they keep the larger sizes. */
val ZbTypographyLarge = Typography(
    displaySmall = style(36, 800, 1.04, -0.025),
    headlineMedium = style(30, 800, 1.06, -0.025), // triage verdict
    headlineSmall = style(28, 800, 1.12, -0.02),   // triage question
    titleLarge = style(22, 800, 1.2, -0.015),
    titleMedium = style(20, 700, 1.15, -0.01),
    titleSmall = style(15, 800, 1.3),
    bodyLarge = style(17, 400, 1.45),
    bodyMedium = style(15, 400, 1.4),
    bodySmall = style(13, 400, 1.35),
    labelLarge = style(17, 700, 1.0),
    labelMedium = style(14, 700, 1.2),
    labelSmall = style(12, 500, 1.2),
)

/** Wraps an emergency screen so it keeps the larger type. */
@Composable
fun LargeType(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, typography = ZbTypographyLarge, content = content)
}

/** Coordinates only: the one place the mono face appears. */
val CoordStyle = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight(600), fontSize = 17.sp, letterSpacing = (-0.02).em)

@Composable
fun ZeroBarsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.moss, onPrimary = p.onPrimary, primaryContainer = p.greenTint, onPrimaryContainer = p.mint,
            secondary = p.fern, background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
            surfaceVariant = p.paper2, onSurfaceVariant = p.ink2, surfaceContainer = p.paper, outline = p.ink3,
            outlineVariant = p.rule, error = p.high, onError = Color(0xFF0F1A14),
        )
    } else {
        lightColorScheme(
            primary = p.moss, onPrimary = p.onPrimary, primaryContainer = p.greenTint, onPrimaryContainer = p.forest,
            secondary = p.forest, background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
            surfaceVariant = p.paper2, onSurfaceVariant = p.ink2, surfaceContainer = p.paper, outline = p.ink3,
            outlineVariant = p.rule, error = p.high, onError = Color.White,
        )
    }
    CompositionLocalProvider(LocalZb provides p) {
        MaterialTheme(colorScheme = scheme, typography = ZbTypography, content = content)
    }
}
