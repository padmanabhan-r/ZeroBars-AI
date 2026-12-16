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

/** Material 3's standard size and line height for each role; only the typeface, weight and spacing are ours. */
private val Standard = Typography()

private fun TextStyle.zb(weight: Int, tracking: Double = 0.0) = copy(
    fontFamily = AtkinsonNext,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.em,
    fontFeatureSettings = TABULAR,
)

/** Standard Android type sizes, all in sp, so text grows with the phone's own font size setting and nothing else. */
val ZbTypography = Typography(
    displaySmall = Standard.displaySmall.zb(800, -0.025),   // the Home headline
    headlineMedium = Standard.headlineMedium.zb(800, -0.025), // triage verdict
    headlineSmall = Standard.headlineSmall.zb(800, -0.02),   // triage question, urgency level
    titleLarge = Standard.titleLarge.zb(800, -0.015),        // trip name, section heads
    titleMedium = Standard.titleMedium.zb(700, -0.01),       // app bar title
    titleSmall = Standard.titleSmall.zb(800),                // small bold heads
    bodyLarge = Standard.bodyLarge.zb(400),                  // answers, body
    bodyMedium = Standard.bodyMedium.zb(400),
    bodySmall = Standard.bodySmall.zb(400),
    labelLarge = Standard.labelLarge.zb(700),                // buttons, chips
    labelMedium = Standard.labelMedium.zb(700),
    labelSmall = Standard.labelSmall.zb(500),                // nav labels
)

/** Coordinates only: the one place the mono face appears. */
val CoordStyle = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight(600), fontSize = 16.sp, letterSpacing = (-0.02).em)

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
