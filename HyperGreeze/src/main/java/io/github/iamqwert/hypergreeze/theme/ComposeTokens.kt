/*
 * UI red lines for this module — each one cost a rebuild to discover.
 *
 * - This file is the single definition of the app's type / shape / motion /
 *   surface scale; change it here, never at a call site.
 * - `.clip(shape)` must come before `.clickable`, or the ripple spills out.
 * - Icons are Material Symbols `fill1` glyphs (no hand-drawn or look-alikes);
 *   launcher icons and shortcut adaptive icons are the only exceptions.
 * - Settings screens are sectioned over connected groups: one `SectionTitle`,
 *   then ONE `SettingsGroup` (rows take `first`/`last`; revealed rows are the
 *   second row of the master's group, never a card of their own).
 * - A container colour and the text on it are one decision: use the paired
 *   `onXContainer`/partner role, checked against measured contrast.
 * - Colour spec and palette style are coupled (`supportsExpressive2025`):
 *   everything reads that one property rather than judging pairs by hand.
 * - Surfaces: page = `surfaceContainer`, card = `surfaceBright`, popup =
 *   page's level (never the card) with no border — separation is by tone.
 * - The official token is the default; the only measured exception is the
 *   switch-mark contrast guard in `appSwitchColors`.
 */

package io.github.iamqwert.hypergreeze.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Motion scheme per colour spec: Expressive springs vs the flatter 2021 curve. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun motionSchemeFor(expressive: Boolean): MotionScheme =
    if (expressive) MotionScheme.expressive() else MotionScheme.standard()

/** Official M3 type scale (base + Expressive emphasized); the single source of type tokens. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val HyperGreezeTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    // M3 Expressive emphasized scale — official 1.5 token slots.
    displayLargeEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMediumEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmallEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLargeEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMediumEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmallEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLargeEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMediumEmphasized = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmallEmphasized = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLargeEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMediumEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmallEmphasized = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLargeEmphasized = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMediumEmphasized = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmallEmphasized = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
)

/** Generic M3 / M3E corner-radius scale. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val HyperGreezeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

/** App-specific shape roles (MaterialTheme has no slots for these). */
class AppShapes(
    val card: CornerBasedShape,
    val menu: CornerBasedShape,
    val menuItem: CornerBasedShape,
    val tooltip: CornerBasedShape,
    val fab: CornerBasedShape,
    /** Outer/inner corners of connected groups (outer follows the menu/card radius). */
    val groupOuter: CornerBasedShape,
    val groupInner: CornerBasedShape,
) {
    companion object {
        /** Material You (2021) roles: card 12, menu 16, menuItem 8, tooltip 4, fab 16. */
        val Baseline = AppShapes(
            card = RoundedCornerShape(12.dp),
            menu = RoundedCornerShape(16.dp),
            menuItem = RoundedCornerShape(8.dp),
            tooltip = RoundedCornerShape(4.dp),
            fab = RoundedCornerShape(16.dp),
            groupOuter = RoundedCornerShape(12.dp),
            groupInner = RoundedCornerShape(4.dp),
        )

        /** M3 Expressive (2025): card/menu/fab/groupOuter step to 20dp. */
        val Expressive = AppShapes(
            card = RoundedCornerShape(20.dp),
            menu = RoundedCornerShape(20.dp),
            menuItem = RoundedCornerShape(8.dp),
            tooltip = RoundedCornerShape(4.dp),
            fab = RoundedCornerShape(20.dp),
            groupOuter = RoundedCornerShape(20.dp),
            // Unchanged like tooltip: a seam between two rows is not a place
            // Expressive asks for more radius.
            groupInner = RoundedCornerShape(4.dp),
        )
    }
}

internal fun appShapesFor(expressive: Boolean): AppShapes =
    if (expressive) AppShapes.Expressive else AppShapes.Baseline

/** Derives the app's shape roles from the active [MaterialTheme.shapes] (M3E set). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun expressiveAppShapes(): AppShapes {
    val shapes = MaterialTheme.shapes
    return AppShapes(
        card = shapes.largeIncreased,
        menu = shapes.largeIncreased,
        menuItem = shapes.small,
        tooltip = shapes.extraSmall,
        fab = shapes.largeIncreased,
        groupOuter = shapes.largeIncreased,
        groupInner = shapes.extraSmall
    )
}

val LocalAppShapes = staticCompositionLocalOf { AppShapes.Baseline }

/**
 * Whether the active look uses M3 Expressive emphasis. The Material look is
 * MaterialExpressiveTheme throughout and always provides `true`; the Miuix look
 * keeps its own default (`false`).
 */
val LocalIsExpressive = staticCompositionLocalOf { false }

/** Expressive emphasis: picks the emphasized slot on 2025+, the standard slot on 2021. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun expressiveStyle(base: TextStyle, emphasized: TextStyle): TextStyle =
    if (LocalIsExpressive.current) emphasized else base

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun emphasizedTitleLarge(): TextStyle =
    expressiveStyle(HyperGreezeTypography.titleLarge, HyperGreezeTypography.titleLargeEmphasized)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun emphasizedBodyLarge(): TextStyle =
    expressiveStyle(HyperGreezeTypography.bodyLarge, HyperGreezeTypography.bodyLargeEmphasized)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun emphasizedBodyMedium(): TextStyle =
    expressiveStyle(HyperGreezeTypography.bodyMedium, HyperGreezeTypography.bodyMediumEmphasized)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun emphasizedLabelLarge(): TextStyle =
    expressiveStyle(HyperGreezeTypography.labelLarge, HyperGreezeTypography.labelLargeEmphasized)

/** Numeric/value readout: bodyMedium on 2021, labelLargeEmphasized on 2025+. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun emphasizedValueStyle(): TextStyle =
    expressiveStyle(HyperGreezeTypography.bodyMedium, HyperGreezeTypography.labelLargeEmphasized)

/** App container colours: raised card fill and popup fill (page's level, no border). */
@Immutable
class AppSurfaces(
    /** Fill of every card, settings row, group and raised plate. */
    val card: Color,
    /** Popup panel fill (dropdowns/dialogs), distinct from [card] on purpose. */
    val popup: Color
) {
    companion object {
        /**
         * Reached only outside a theme — a `@Preview` before the palette
         * resolves. `Unspecified` paints nothing, which is honest for a frame
         * that has not decided its colors yet; in-app the local is always
         * provided by [HyperGreezeTheme].
         */
        val Default = AppSurfaces(card = Color.Unspecified, popup = Color.Unspecified)
    }
}

val LocalAppSurfaces = staticCompositionLocalOf { AppSurfaces.Default }
