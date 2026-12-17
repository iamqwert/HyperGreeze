package io.github.iamqwert.hypergreeze.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The fill the M3 look dresses a bar's lone leading control with — see [AppTopBar]. */
const val TOP_BAR_PLATE_ALPHA = 0.6f

/**
 * Whether the chrome a page draws wears 柔光玻璃 (OS 4 Miuix).
 */
@Composable
internal fun softGlassChrome(): Boolean = LocalUiStyle.current.isMiuixBased

/**
 * The page frame every secondary page uses, in whichever shell the app is
 * wearing.
 *
 * Material is the frame as it has always been. Miuix is the system settings'
 * own: the large-title bar that collapses to the small centred one as the page
 * scrolls up under it, and — load-bearing, not cosmetic — Miuix's Scaffold,
 * because the Miuix overlay popups ([OverlayDropdownPreference],
 * [OverlayListPopup]) render into the Scaffold's popup host and dim the page
 * behind them. Without this frame those menus have nowhere to open into.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageScaffold(
    titleRes: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** False hides the back control: the bottom-nav tabs are top-level pages. */
    showBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    /**
     * Drawn behind the page body on the Miuix look only, spanning the full
     * scaffold (the glass bar reads it back through its blur). The M3 branch
     * ignores it — the M3 look has no counterpart for this effect.
     */
    background: (@Composable BoxScope.() -> Unit)? = null,
    /**
     * Miuix only: the page's own reading of how far its visible content has
     * travelled, `0f` with everything at home and `1f` once it is gone. Null —
     * every page but two — keeps every reading on the bar's own collapse
     * fraction.
     *
     * The fraction is one accumulated nested-scroll reading of the ONE
     * connection the body box wears, and a body made of several scrollables
     * (the records page's pager, most of all) keeps whichever value the last
     * one left: a page that comes back already scrolled produces no scroll
     * event at all, so it inherits its neighbour's reading. The two pages that
     * cannot live with that hand their own number in, and each spends it on a
     * different slice of the bar:
     *
     * - The about page, whose hero IS its title — [compactBar] true: the
     *   reading replaces the fraction everywhere and the bar goes compact, its
     *   title arriving as the hero walks out.
 * - The records page — [compactBar] false (the default): the reading feeds
 *   the look's plate reveal AND the gradient band's fade-in. The bar stays
 *   the standard large-title bar and its collapse stays on the nested
 *   scroll, the same driver every standard page uses — the title's size
 *   may briefly inherit the previous tab's state until the first scroll
 *   gesture, the same inheritance the M3 look has always had on this page.
     */
    barScrollProgress: (() -> Float)? = null,
    /**
     * Miuix only, and only with [barScrollProgress] supplied: draw the bar
     * compact — the centred title alone, no band of its own — and let that
     * title arrive as the page's hero scrolls away. The number [barScrollProgress]
     * hands in is how far the hero has travelled, `0f` with the hero whole and
     * `1f` once it is gone.
     *
     * With [barScrollProgress], the compact title fades in as the hero scrolls
     * away. Miuix pins its scroll behaviour flat once a small bar is attached,
     * so the page measures its own hero and supplies the fraction.
     *
     * False — the default — keeps the standard large-title bar even though a
     * reading is supplied: the records page hands one in for its plate reveal
     * (see [barScrollProgress]) and its title must still collapse like every
     * other page's.
     */
    compactBar: Boolean = false,
    /**
     * Miuix only: chrome pinned directly under the bar — the records page's two
     * tab strips, which are navigation, not content.
     *
     * The strips ride INSIDE [MiuixGlassTopAppBar]'s band as its `bottomContent`:
     * one gradient covers the title bar and the strips together and overhangs
     * the foot by 28dp, so content travelling under a pinned strip fades out
     * with the same ramp instead of meeting a hard opaque row. Under plain
     * Miuix with the floating-bar row OFF the page keeps MIUIX's DEFAULT bar,
     * with the strips on the solid page tone below it.
     *
     * The scaffold measures the topBar slot's full height into
     * `innerPadding.calculateTopPadding()`, so a page that mounts an extension
     * sees the strips in its top inset for free and needs no second number.
     * Null — every page but the records page — is the bar alone.
     */
    barExtension: (@Composable ColumnScope.() -> Unit)? = null,
    // A BoxScope receiver, because the body Box below is where the content is
    // mounted (both branches) — the Example's pages lean on the same scope to
    // hang a VerticalScrollBar beside their list without wrapping it.
    content: @Composable BoxScope.(PaddingValues) -> Unit
) {
    if (LocalUiStyle.current.isMiuixBased) {
        val title = stringResource(titleRes)
        val scrollBehavior = MiuixScrollBehavior()
        val blurActive = isMiuixBlurActive()
        val activeBackdrop = rememberMiuixSurfaceBackdrop(blurActive)
        val isCompactAbout = barExtension == null && compactBar && barScrollProgress != null
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val chromeTitleAlpha = LocalTopAppBarTitleAlpha.current
        val centerObstructionStart = LocalTopAppBarCenterObstructionStart.current
        val isContentScrolled by remember(scrollBehavior, barScrollProgress) {
            computedStateOf {
                val baseScrolled = barScrollProgress?.let { it() > 0f }
                    ?: (scrollBehavior.state.contentOffset < -1f)
                baseScrolled || scrollBehavior.state.overscrollOffset < -1f
            }
        }
        val compactCollapsed by remember(barExtension, compactBar, barScrollProgress) {
            computedStateOf {
                barExtension == null && compactBar && barScrollProgress != null && barScrollProgress() >= 0.45f
            }
        }
        val compactTitleAlphaState = animateFloatAsState(
            targetValue = if (compactCollapsed) 1f else 0f,
            animationSpec = tween(200),
            label = "aboutCompactTitleAlpha",
        )
        val titleAlphaLambda: () -> Float = remember(isCompactAbout, compactTitleAlphaState, chromeTitleAlpha) {
            if (isCompactAbout) {
                { compactTitleAlphaState.value * chromeTitleAlpha() }
            } else {
                chromeTitleAlpha
            }
        }
        val backgroundAlphaLambda: () -> Float = remember(isCompactAbout) {
            if (isCompactAbout) {
                { if (compactCollapsed) 1f else 0f }
            } else {
                { 1f }
            }
        }
        val backDesc = stringResource(io.github.iamqwert.hypergreeze.R.string.back)
        MiuixScaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.background,
            popupHost = {},
            topBar = {
                CompositionLocalProvider(
                    LocalTopAppBarBackdrop provides activeBackdrop,
                ) {
                    GlassTopAppBar(
                        title = title,
                        isContentScrolled = isContentScrolled,
                        contentModifier = Modifier.miuixSidebarStartInset(),
                        expandable = !isCompactAbout,
                        progressiveBlur = blurActive,
                        backdrop = activeBackdrop,
                        scrollBehavior = scrollBehavior,
                        bandBrush = bandBrush,
                        titleAlpha = titleAlphaLambda,
                        backgroundAlpha = backgroundAlphaLambda,
                        centerObstructionStart = centerObstructionStart,
                        navigationIcon = {
                            if (showBack) {
                                GlassIconButton(onClick = onBack) {
                                    MiuixIcon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                                        contentDescription = backDesc,
                                        tint = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        },
                        actions = actions,
                        bottomContent = {
                            if (barExtension != null) {
                                Column { barExtension() }
                            }
                        },
                    )
                }
            }
        ) { innerPadding ->
            val clearance = LocalFloatingBarClearance.current
            // Horizontal safe areas (systemBars ∪ captionBar ∪ displayCutout) and the dynamic
            // GlassNavigationRail start inset are applied by [miuixPageHorizontalInsets] on the
            // content host below, so horizontal padding is zeroed here to avoid double-insetting.
            val bodyPadding = PaddingValues(
                start = 0.dp,
                top = innerPadding.calculateTopPadding(),
                end = 0.dp,
                bottom = innerPadding.calculateBottomPadding() + clearance
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (activeBackdrop != null) Modifier.layerBackdrop(activeBackdrop) else Modifier)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
            ) {
                CompositionLocalProvider(
                    LocalTopAppBarBackdrop provides activeBackdrop,
                    LocalPageScrollBehavior provides scrollBehavior,
                ) {
                    background?.invoke(this)
                    Box(modifier = Modifier.fillMaxSize().miuixPageHorizontalInsets()) {
                        content(bodyPadding)
                    }
                }
            }
        }
        return
    }
    // The Material counterpart of the Miuix branch above: the large title at
    // rest, exitUntilCollapsed into the 64dp bar as the list scrolls up under
    // it. The connection hangs on the Scaffold modifier so every page body
    // that scrolls drives the collapse without opting in.
    //
    // No glass on this look — the bar paints itself the page's background (see
    // [AppTopBar]); rows travelling under it are occluded, which is exactly
    // what the pre-glass treatment did.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    androidx.compose.material3.Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null) SnackbarHost(snackbarHostState)
        },
        topBar = {
            AppTopBar(
                titleRes = titleRes,
                onBack = onBack,
                showBack = showBack,
                actions = actions,
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        // The floating bar's clearance, applied exactly as the Miuix branch
        // above applies it — THE unified foot rule: every page built on
        // [PageScaffold] rests its last row this far above the shell's bar,
        // on both looks, without each page knowing the bar exists. (The apps
        // tab is the one page that builds its own scaffold; it spends the
        // same [LocalFloatingBarClearance] on its list — one value, two
        // spenders, so a new page can only match by doing nothing.)
        val clearance = LocalFloatingBarClearance.current
        val layoutDirection = LocalLayoutDirection.current
        val bodyPadding = if (clearance == 0.dp) {
            innerPadding
        } else {
            PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = innerPadding.calculateBottomPadding() + clearance
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            content(bodyPadding)
        }
    }
}

/**
 * Text styles for the plain-prose pages (licences, privacy).
 *
 * Under the Miuix look these are the sizes and weights the library's own rows
 * are built from — read out of `BasicComponent`, which every Miuix preference in
 * this app sits on: its title is `headline1`'s 17sp at `FontWeight.Medium` and
 * its summary is `body2`'s 14sp. Picking `textStyles.main` (17sp, no weight) for
 * a page title instead left those pages a weight lighter than every settings row
 * beside them — the type read as Material wearing Miuix colours, which is
 * exactly what it looked like.
 *
 * The lookup is a @Composable call, so each branch only ever touches its own
 * theme's accessor.
 */
@Composable
fun pageBodyStyle(): TextStyle =
    if (LocalUiStyle.current.isMiuixBased) {
        // The row title grade: 17sp, Medium — `BasicComponent`'s own two
        // parameters, spelled out here rather than reached through `main`, which
        // states the size and leaves the weight to the platform's default.
        MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium)
    } else {
        MaterialTheme.typography.bodyLarge
    }

/**
 * Secondary line under [pageBodyStyle]: the row summary grade — Miuix `body2`
 * (14sp, the size `BasicComponent` prints its summary at) against M3
 * bodyMedium, the size `ListTokens.ItemSupportingTextFont` names for a list
 * row's supporting line. The two looks land on 14sp on purpose: this is the
 * same slot in both languages, so it takes the same grade in both.
 *
 * No caller may add a gap above this line any more. The old pairing was
 * bodyLarge over bodySmall with a 4dp shim, because 24 + 16 fell 4 short of
 * the 72dp two-line item; bodyMedium's 20dp line closes that gap on its own
 * (24 + 20 + 28 of padding = 72 exactly), so the shim is gone and a caller that
 * keeps one overshoots the token.
 */
@Composable
fun pageSecondaryStyle(): TextStyle =
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixTheme.textStyles.body2
    } else {
        MaterialTheme.typography.bodyMedium
    }

/**
 * Running prose (dialog bodies, paragraphs): the same row-summary grade as
 * [pageSecondaryStyle] under Miuix — a paragraph is the same 14sp the library
 * prints summaries at, so a sheet's prose and the row that opened it agree —
 * against M3 bodyMedium.
 */
@Composable
fun pageProseStyle(): TextStyle =
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixTheme.textStyles.body2
    } else {
        MaterialTheme.typography.bodyMedium
    }

/**
 * Text in whichever look the app is wearing.
 *
 * The two looks keep their type in different places, and the primitive is what
 * picks it: material3's [Text] merges the caller's [style] onto the *Material*
 * typography, while the library's [MiuixText] merges it onto
 * `LocalTextStyles.current.main`. A Miuix style handed to the material3
 * primitive therefore only overrides what that style states — the M3 line
 * heights and letter spacings it leaves unspecified stay, and the run reads as
 * Material type inside a Miuix row even though every size in it is Miuix's.
 *
 * Callers hand over a style from [pageBodyStyle] and its siblings (or the
 * look-branched styles the list rows build), and get that look's type back.
 * Both defaults are the look's own, so a caller that states nothing still lands
 * on the right one.
 */
@Composable
fun AppText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixText(
            text = text,
            modifier = modifier,
            color = color,
            style = style,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow
        )
    } else {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = overflow
        )
    }
}
