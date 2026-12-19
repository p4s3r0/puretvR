package com.puretv.twitch.desktop.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.puretv.twitch.core.i18n.Str
import com.puretv.twitch.core.i18n.tr

/**
 * PureTV's Material 3 Expressive design system.
 *
 * Three things make this "expressive" rather than plain Material 3:
 *
 *  1. **A full tonal role set derived from one seed.** Every palette below is a
 *     complete M3 scheme (primary / secondary / tertiary, each with a container
 *     pair, plus a five-step surface-container ladder). Nothing is a one-off hex
 *     at a call site; picking a different palette re-tones the entire app.
 *  2. **Shape as a live axis.** [ShapeIntensity] scales the corner vocabulary from
 *     Calm to Maximal, and interactive surfaces MORPH their radius on hover/press
 *     (see `Modifier.expressiveSurface` in `ui/components/Expressive.kt`). Shape change
 *     is the primary feedback channel, ahead of color.
 *  3. **Spring motion with overshoot.** [PureTvMotion.MorphSpring] settles past its
 *     target and back, which is what gives the morph its bounce.
 *
 * Implementation note: Compose Multiplatform is pinned at 1.7.0 (material3 1.7),
 * which predates the `material3` 1.4 Expressive APIs (`MaterialExpressiveTheme`,
 * `MaterialShapes`, `ButtonGroup`, `WideNavigationRail`). Bumping would drag
 * Kotlin, AGP, KSP and both Android modules with it, against the version
 * catalog's explicit pin. So the Expressive language is implemented directly on
 * the pinned stack. The tokens and primitives here are the substitute for those
 * library components, and no screen needs anything the current stack can't draw.
 */

// ── Color roles ────────────────────────────────────────────────────────────────

/**
 * A complete Material 3 tonal scheme. Names follow the M3 role vocabulary so a
 * mockup token (`--pri-c`, `--sc-high`, `--on-surf-var`) maps to exactly one
 * property here.
 */
data class PureTvDesktopColors(
    // Primary: the accent. One accent moment per region, never a wash.
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    // Secondary: selected nav, segmented toggles, quiet emphasis.
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    // Tertiary: the ad-block/shield voice, deliberately off-accent.
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    // Surfaces: the app body plus a five-step container ladder.
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceLowest: Color,
    val surfaceLow: Color,
    val surfaceContainer: Color,
    val surfaceHigh: Color,
    val surfaceHighest: Color,
    // Lines.
    val outline: Color,
    val outlineVariant: Color,
    // Error roles for validation and recovery.
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
) {
    /** Live status uses the same red and white in both themes. */
    val live: Color get() = Color(0xFFBD1834)
    val onLive: Color get() = Color.White

    /** The scrim that lets white text sit on arbitrary thumbnail artwork. */
    /**
     * Darkens the BOTTOM of a card, which is where the viewer count sits. The
     * LIVE badge at the top carries its own opaque fill and needs no help, so a
     * top-down scrim only washed out the artwork while leaving the one piece of
     * text that actually needed a ground sitting on bare pixels.
     */
    val cardScrim: Brush
        get() = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to Color(0xB3000000))
    val heroScrim: Brush
        get() = Brush.horizontalGradient(0f to Color(0xD1000000), 0.46f to Color(0x80000000), 0.82f to Color.Transparent)
    val bottomScrim: Brush
        get() = Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0xE0000000))
}

// ── Palettes ───────────────────────────────────────────────────────────────────

enum class ThemeVariant(val key: String) {
    DARK("dark"),
    LIGHT("light");

    companion object {
        // Old desktop palette keys all represented dark themes.
        fun fromKey(key: String) = if (key == LIGHT.key) LIGHT else DARK
    }
}

private val themeColors = mapOf(
    ThemeVariant.DARK to PureTvDesktopColors(
        primary = Color(0xFFAB78FF), onPrimary = Color(0xFF18052D),
        primaryContainer = Color(0xFF6D24C4), onPrimaryContainer = Color.White,
        secondary = Color(0xFFE0CAFF), onSecondary = Color(0xFF210D39),
        secondaryContainer = Color(0xFF251737), onSecondaryContainer = Color(0xFFE0CAFF),
        tertiary = Color(0xFFD8B8FF), onTertiary = Color(0xFF29133F),
        tertiaryContainer = Color(0xFF281A38), onTertiaryContainer = Color(0xFFF1E3FF),
        surface = Color(0xFF070707), onSurface = Color(0xFFF8F8F8), onSurfaceVariant = Color(0xFFAAAAAA),
        surfaceLowest = Color(0xFF050505), surfaceLow = Color(0xFF101010),
        surfaceContainer = Color(0xFF141414), surfaceHigh = Color(0xFF1D1D1D), surfaceHighest = Color(0xFF262626),
        outline = Color(0xFF777777), outlineVariant = Color(0xFF2C2C2C),
        error = Color(0xFFE1C6FF), errorContainer = Color(0xFF9146FF), onErrorContainer = Color(0xFF0D0019),
    ),
    ThemeVariant.LIGHT to PureTvDesktopColors(
        primary = Color(0xFF6D24C4), onPrimary = Color.White,
        primaryContainer = Color(0xFF6D24C4), onPrimaryContainer = Color.White,
        secondary = Color(0xFF562696), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEEE2FF), onSecondaryContainer = Color(0xFF4E168B),
        tertiary = Color(0xFF6332A1), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF1E5FF), onTertiaryContainer = Color(0xFF3D146E),
        surface = Color.White, onSurface = Color(0xFF101010), onSurfaceVariant = Color(0xFF565656),
        surfaceLowest = Color(0xFFF6F6F6), surfaceLow = Color(0xFFF6F6F6),
        surfaceContainer = Color(0xFFF2F2F2), surfaceHigh = Color(0xFFE8E8E8), surfaceHighest = Color(0xFFDDDDDD),
        outline = Color(0xFF777777), outlineVariant = Color(0xFFD6D6D6),
        error = Color(0xFF5C159F), errorContainer = Color(0xFF9146FF), onErrorContainer = Color(0xFF0D0019),
    ),
)

// ── Shape ──────────────────────────────────────────────────────────────────────

/** Corner presets. The stored keys are shared with older desktop builds. */
enum class ShapeIntensity(val key: String, val displayName: String) {
    CALM("calm", "Subtle"),
    EXPRESSIVE("expressive", "Compact"),
    MAXIMAL("maximal", "Soft");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: EXPRESSIVE
    }
}

/** Shared desktop radii for cards, panes, buttons and hover states. */
data class PureTvShapes(val sm: Dp, val md: Dp) {
    val xs: Dp = 3.dp
    val thumb: Dp = sm
    val card: Dp = md
    val cardMorph: Dp = md
    val hero: Dp = md
    val heroMorph: Dp = md
    val pill: Dp = sm
    val pillMorph: Dp = sm
    val pane: Dp = md

    val xsShape get() = RoundedCornerShape(xs)
    val cardShape get() = RoundedCornerShape(card)
    val heroShape get() = RoundedCornerShape(hero)
    val paneShape get() = RoundedCornerShape(pane)
    val pillShape get() = RoundedCornerShape(pill)
    val thumbShape get() = RoundedCornerShape(thumb)
    val smShape get() = RoundedCornerShape(sm)
    val mdShape get() = RoundedCornerShape(md)
}

val shapeScale: Map<ShapeIntensity, PureTvShapes> = mapOf(
    ShapeIntensity.CALM to PureTvShapes(sm = 3.dp, md = 5.dp),
    ShapeIntensity.EXPRESSIVE to PureTvShapes(sm = 6.dp, md = 7.dp),
    ShapeIntensity.MAXIMAL to PureTvShapes(sm = 7.dp, md = 8.dp),
)

// ── Typography ─────────────────────────────────────────────────────────────────

/**
 * The Material 3 Expressive type scale (sizes and line heights from the M3 tokens) set in
 * PureTV Sans. Headings use the display cut with tighter tracking and emphasized weights,
 * the expressive way of letting a page's title anchor it; everything else uses the text
 * cut. Numbers in data styles are tabular (see [PureTvType]).
 */
private val PureTvDesktopTypography = Typography(
    // Display: hero titles only. One per screen at most.
    displayLarge = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 57.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.0).sp, lineHeight = 64.sp),
    displayMedium = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 45.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, lineHeight = 52.sp),
    displaySmall = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp, lineHeight = 44.sp),
    // Headline: section headings.
    headlineLarge = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp, lineHeight = 32.sp),
    // Title: panel headings and card titles.
    titleLarge = TextStyle(fontFamily = PureTvSansDisplay, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = PureTvSans, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = PureTvSans, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp, lineHeight = 20.sp),
    // Body.
    bodyLarge = TextStyle(fontFamily = PureTvSans, fontSize = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.5.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = PureTvSans, fontSize = 14.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.25.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = PureTvSans, fontSize = 12.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp, lineHeight = 16.sp),
    // Label: buttons, chips, nav.
    labelLarge = TextStyle(fontFamily = PureTvSans, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = PureTvSans, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = PureTvSans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, lineHeight = 16.sp),
)

// Tabular figures: digits all the same width, so a ticking viewer count or timestamp
// does not shuffle its neighbours. What the monospace data font used to give.
private const val TABULAR = "tnum"

/**
 * Styles Material's [Typography] has no slot for (data, kickers, badges), all in the
 * same typeface as the rest of the app, plus direct family handles for the rare
 * component that must set a family explicitly.
 */
object PureTvType {
    val display: FontFamily = PureTvSansDisplay
    val ui: FontFamily = PureTvSans

    /** Codes and figures that line up (the sign-in code): the text cut; pair with [tabular]. */
    val mono: FontFamily = PureTvSans
    const val tabular: String = TABULAR

    /** Eyebrow / section kicker. Apply `.uppercase()` at the call site. */
    val kicker = TextStyle(fontFamily = PureTvSans, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, lineHeight = 16.sp)

    /** Viewer counts, datelines, durations. */
    val data = TextStyle(fontFamily = PureTvSans, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp, lineHeight = 20.sp, fontFeatureSettings = TABULAR)

    /** Badge text: LIVE pills, quality labels, timestamps. */
    val dataSmall = TextStyle(fontFamily = PureTvSans, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, lineHeight = 14.sp, fontFeatureSettings = TABULAR)

    /** The all-caps status voice on hero overlays. */
    val badge = TextStyle(fontFamily = PureTvSans, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, lineHeight = 14.sp, fontFeatureSettings = TABULAR)
}

// ── Composition locals ─────────────────────────────────────────────────────────

val LocalPureTvColors = staticCompositionLocalOf { themeColors[ThemeVariant.DARK]!! }
val LocalPureTvShapes = staticCompositionLocalOf { shapeScale[ShapeIntensity.EXPRESSIVE]!! }

/** `PureTvTheme.colors.X` / `PureTvTheme.shapes.X` in any composable. */
object PureTvTheme {
    val colors: PureTvDesktopColors
        @Composable @ReadOnlyComposable get() = LocalPureTvColors.current

    val shapes: PureTvShapes
        @Composable @ReadOnlyComposable get() = LocalPureTvShapes.current
}

// ── Theme wrapper ──────────────────────────────────────────────────────────────

@Composable
fun PureTvDesktopTheme(
    variant: ThemeVariant = ThemeVariant.DARK,
    shapeIntensity: ShapeIntensity = ShapeIntensity.EXPRESSIVE,
    content: @Composable () -> Unit,
) {
    val colors = themeColors[variant]!!
    val shapes = shapeScale[shapeIntensity]!!
    // Mirror the roles into Material's own scheme so the handful of stock M3
    // components still in use (progress indicators, text selection) tone with the
    // rest of the app instead of falling back to baseline purple.
    val baseScheme = if (variant == ThemeVariant.DARK) darkColorScheme() else lightColorScheme()
    val colorScheme = baseScheme.copy(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = colors.primaryContainer,
        onPrimaryContainer = colors.onPrimaryContainer,
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = colors.secondaryContainer,
        onSecondaryContainer = colors.onSecondaryContainer,
        tertiary = colors.tertiary,
        onTertiary = colors.onTertiary,
        tertiaryContainer = colors.tertiaryContainer,
        onTertiaryContainer = colors.onTertiaryContainer,
        background = colors.surfaceLowest,
        onBackground = colors.onSurface,
        surface = colors.surface,
        onSurface = colors.onSurface,
        surfaceVariant = colors.surfaceHigh,
        onSurfaceVariant = colors.onSurfaceVariant,
        outline = colors.outline,
        outlineVariant = colors.outlineVariant,
        error = colors.error,
        errorContainer = colors.errorContainer,
        onErrorContainer = colors.onErrorContainer,
    )
    CompositionLocalProvider(
        LocalPureTvColors provides colors,
        LocalPureTvShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PureTvDesktopTypography,
            shapes = Shapes(
                extraSmall = shapes.xsShape,
                small = shapes.smShape,
                medium = shapes.mdShape,
                large = shapes.cardShape,
                extraLarge = shapes.heroShape,
            ),
            content = content,
        )
    }
}
