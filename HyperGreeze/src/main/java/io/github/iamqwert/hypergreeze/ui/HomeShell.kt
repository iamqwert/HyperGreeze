package io.github.iamqwert.hypergreeze.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.job
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The three bottom-nav tabs; each carries fill=0 at rest and fill=1 selected. */
enum class HomeTab(val titleRes: Int, val iconRes: Int, val iconFilledRes: Int) {
    Modules(R.string.nav_modules, R.drawable.ic_home, R.drawable.ic_home_filled),
    Apps(R.string.nav_apps, R.drawable.ic_apps_outline, R.drawable.ic_apps),
    /** GCM's event log read via the module's system_server half. */
    Records(R.string.nav_records, R.drawable.ic_records, R.drawable.ic_records),
    Settings(R.string.settings, R.drawable.ic_settings_outline, R.drawable.ic_settings)
}

private val HomeTabModulesGlassIcon: ImageVector by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector() }
private val HomeTabAppsGlassIcon: ImageVector by lazy { MiuixIcons.Symbol.GridView.toImageVector() }
private val HomeTabRecordsGlassIcon: ImageVector by lazy { MiuixIcons.Symbol.Notes.toImageVector() }
private val HomeTabSettingsGlassIcon: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }

/**
 * The Miuix Symbol cut of each tab glyph (`MiuixIcons.Symbol.*`, cached via `by lazy`) shared
 * between [GlassNavigationBar] and wide-screen [top.yukonga.miuix.kmp.glass.GlassNavigationRail].
 */
internal val HomeTab.miuixGlassIcon: ImageVector
    get() = when (this) {
        HomeTab.Modules -> HomeTabModulesGlassIcon
        HomeTab.Apps -> HomeTabAppsGlassIcon
        HomeTab.Records -> HomeTabRecordsGlassIcon
        HomeTab.Settings -> HomeTabSettingsGlassIcon
    }

/**
 * Material home frame: [ShortNavigationBar] in a plain [Column] (each tab is its
 * own full Scaffold, so no nested bottomBar). The content box consumes the
 * nav-bar inset; each tab keeps a SaveableStateProvider key.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeShell(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (HomeTab) -> Unit
) {
    val containerSize = LocalContainerSize.current ?: LocalWindowInfo.current.containerSize
    val platformDensity = LocalPlatformDensity.current ?: LocalDensity.current
    val widthDp = with(platformDensity) { containerSize.width.toDp() }
    val heightDp = with(platformDensity) { containerSize.height.toDp() }
    val useWideRail = widthDp >= 600.dp
    // Landscape phones stay collapsed; large/unfolded screens expand the rail.
    val expandWideRail = widthDp >= 1200.dp || (widthDp >= 840.dp && heightDp >= 480.dp)
    val stateHolder = rememberSaveableStateHolder()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    val tabHost: @Composable (Modifier) -> Unit = { hostModifier ->
        Box(modifier = hostModifier) {
            // M3 fade-through transition with no pager hold.
            AnimatedContent(
                targetState = selected,
                transitionSpec = {
                    (fadeIn(animationSpec = effectsSpec) +
                        scaleIn(initialScale = 0.98f, animationSpec = effectsSpec)) togetherWith
                        fadeOut(animationSpec = effectsSpec)
                },
                label = "HomeTabFadeThrough"
            ) { tab ->
                stateHolder.SaveableStateProvider(tab) {
                    content(tab)
                }
            }
        }
    }

    if (useWideRail) {
        val railState = rememberWideNavigationRailState(
            initialValue = if (expandWideRail) {
                WideNavigationRailValue.Expanded
            } else {
                WideNavigationRailValue.Collapsed
            }
        )
        LaunchedEffect(expandWideRail) {
            if (expandWideRail) railState.expand() else railState.collapse()
        }
        val railExpanded = railState.targetValue == WideNavigationRailValue.Expanded
        Row(modifier = modifier.fillMaxSize()) {
            WideNavigationRail(state = railState) {
                HomeTab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        railExpanded = railExpanded,
                        selected = tab == selected,
                        onClick = { onSelect(tab) },
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (tab == selected) tab.iconFilledRes else tab.iconRes
                                ),
                                contentDescription = null
                            )
                        },
                        label = { Text(stringResource(tab.titleRes)) }
                    )
                }
            }
            CompositionLocalProvider(LocalFloatingBarClearance provides 0.dp) {
                tabHost(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .consumeWindowInsets(
                            WindowInsets.systemBars
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Start)
                        )
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Clearance at the list's foot above the bar; pages spend it themselves.
        CompositionLocalProvider(LocalFloatingBarClearance provides FLOATING_BAR_GAP) {
            tabHost(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .consumeWindowInsets(ShortNavigationBarDefaults.windowInsets)
            )
        }
        // Short bar pads the gesture inset inside itself (64dp container height).
        ShortNavigationBar {
            HomeTab.entries.forEach { tab ->
                ShortNavigationBarItem(
                    selected = tab == selected,
                    onClick = {
                        // Deliberately silent: a tab swap is not a press on
                        // content, and HyperOS's own tab bars do not tick.
                        onSelect(tab)
                    },
                    icon = {
                        // Glyph swaps fill=0/fill=1 on selection.
                        Icon(
                            painter = painterResource(
                                if (tab == selected) tab.iconFilledRes else tab.iconRes
                            ),
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(tab.titleRes)) }
                )
            }
        }
    }
}

/**
 * Miuix home frame: the same three tabs as [HomeShell], with the floating glass
 * bar (or rail on wide screens) and the content consuming the nav-bar inset.
 */
@Composable
fun MiuixHomeShell(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (HomeTab) -> Unit
) {
    val stateHolder = rememberSaveableStateHolder()
    val density = LocalDensity.current
    val useGlassRail = LocalUseGlassNavigationRail.current
    val blurActive = isMiuixBlurActive()
    MiuixScaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0.dp),
        popupHost = {},
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            val backdrop = if (!useGlassRail) rememberMiuixSurfaceBackdrop(blurActive) else null
            // Bottom safe area the library bar uses since 0.9.5-rc06.
            val insetDp = with(density) {
                val navigationBar = WindowInsets.navigationBars.getBottom(this)
                val displayCutout = WindowInsets.displayCutout.getBottom(this)
                val captionBar = WindowInsets.captionBar.getBottom(this)
                maxOf(navigationBar, displayCutout, captionBar).toDp()
            }
            val clearance = if (useGlassRail) {
                0.dp
            } else {
                GlassNavigationBarDefaults.Height +
                    glassNavigationBarBottomMargin(insetDp) +
                    FLOATING_BAR_GAP
            }
            CompositionLocalProvider(LocalFloatingBarClearance provides clearance) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        .then(
                            if (!useGlassRail) {
                                Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    AnimatedTabContent(
                        selected = selected,
                        onSwiped = onSelect,
                        stateHolder = stateHolder,
                        content = content
                    )
                }
            }
            if (!useGlassRail) {
                val navItems = HomeTab.entries.map { tab ->
                    GlassNavigationItem(
                        icon = tab.miuixGlassIcon,
                        label = stringResource(tab.titleRes),
                    )
                }
                GlassNavigationBar(
                    items = navItems,
                    selectedIndex = selected.ordinal,
                    onSelect = { onSelect(HomeTab.entries[it]) },
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = SOFTGLASS_BAR_SIDE_INSET),
                )
            }
        }
    }
}

/**
 * The air between the chrome's edge and the end of a page's content.
 */
private val FLOATING_BAR_GAP = 16.dp

/** Side inset of the glass bar (MIUIX's own 24dp); its foot margin is its own. */
private val SOFTGLASS_BAR_SIDE_INSET = 24.dp

/**
 * Pager-backed tabs. Pages stay composed side by side, so switches never
 * dispose the outgoing page mid-transition (no blank frame), and swiping the
 * page also switches tabs. Each tab's state is keyed so scroll positions survive.
 */
@Composable
private fun AnimatedTabContent(
    selected: HomeTab,
    onSwiped: (HomeTab) -> Unit,
    stateHolder: SaveableStateHolder,
    content: @Composable (HomeTab) -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = selected.ordinal,
        pageCount = { HomeTab.entries.size }
    )
    val scope = rememberCoroutineScope()
    // Tap animates the strip with the look's spring; gate page→selection sync while
    // it runs so intermediate pages do not flip the bar's selection.
    var isNavigating by remember { mutableStateOf(false) }
    val navJob = remember { mutableStateOf<Job?>(null) }
    // The tab a swipe has just reported upward, still waiting for `selected` to
    // catch up. The report is bookkeeping, not a navigation order: without this
    // record the selection echoing back would re-enter the effect below and
    // spring the strip the rest of the way the instant a drag crossed the page's
    // halfway mark — the strip leaping out from under a finger still on the
    // glass, the "swing and it commits" feel. The Example draws the same line:
    // syncPage only updates the selection; only a bar tap steers the pager.
    var swipeSyncedTab by remember { mutableStateOf<HomeTab?>(null) }
    // A tap: aim the strip at the tab — UNCONDITIONALLY (aiming at the page the
    // strip already heads to is filtered only by the navigating guard below; a
    // mid-flight aim at the SAME target must not restart the spring, or every
    // re-tap would kick the animation and the strip would never settle).
    LaunchedEffect(selected) {
        // The selection catching up to a swipe adopts where the finger put the
        // strip; the flingBehaviour owns whatever remains of the gesture.
        if (swipeSyncedTab == selected) {
            swipeSyncedTab = null
            return@LaunchedEffect
        }
        if (isNavigating && pagerState.targetPage == selected.ordinal) return@LaunchedEffect
        navJob.value?.cancel()
        isNavigating = true
        // A bar tap owns the strip from here: any swipe report still pending is
        // stale — its selection is being overridden, so it must not swallow a
        // later tap on the tab it named.
        swipeSyncedTab = null
        navJob.value = scope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(selected.ordinal)
            } finally {
                if (navJob.value == myJob) {
                    isNavigating = false
                    // The strip landed somewhere other than where the tap asked
                    // (a swipe took over mid-flight): adopt where it actually is.
                    if (pagerState.currentPage != selected.ordinal) {
                        onSwiped(HomeTab.entries[pagerState.currentPage])
                    }
                }
            }
        }
    }
    // A swipe: report the tab the strip crossed to — only when no tap-driven
    // animation owns the strip, and on [PagerState.currentPage] (the example's
    // syncPage), never on settledPage: the settled page trails the finger and
    // would double-report through intermediate pages.
    LaunchedEffect(pagerState.currentPage) {
        if (!isNavigating && pagerState.currentPage != selected.ordinal) {
            val tab = HomeTab.entries[pagerState.currentPage]
            swipeSyncedTab = tab
            onSwiped(tab)
        }
    }
    val enablePageUserScroll by AppearanceState.enablePageUserScroll
    val pagerGestureMode by AppearanceState.pagerGestureMode
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val nativeConnection = PagerDefaults.pageNestedScrollConnection(
        pagerState,
        Orientation.Horizontal,
    )
    val crossAxis = pagerGestureMode == ThemePrefs.PAGER_GESTURE_CROSS_AXIS
    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxSize()
            .pagerGestureOverride(
                pagerState = pagerState,
                flingBehavior = flingBehavior,
                mode = pagerGestureMode,
                enabled = enablePageUserScroll,
            ),
        userScrollEnabled = enablePageUserScroll && !crossAxis,
        // Keeps every tab's neighbour composed (three tabs, one neighbour each),
        // so a swipe starts on an already-built page.
        beyondViewportPageCount = 1,
        // Match the tap animation's spring on each look so tap and swipe settle
        // with one physical feel.
        flingBehavior = flingBehavior,
        verticalAlignment = Alignment.Top,
        pageNestedScrollConnection = if (crossAxis) {
            PagerGestureNestedScrollConnection
        } else {
            nativeConnection
        },
    ) { page ->
        val tab = HomeTab.entries[page]
        stateHolder.SaveableStateProvider(tab) {
            content(tab)
        }
    }
}
