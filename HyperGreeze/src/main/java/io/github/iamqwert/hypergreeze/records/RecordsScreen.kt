@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    // The tooltip wrapper's default position is an experimental M3 type.
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    // The Material look's pull indicator is the M3 Expressive contained one
    // (ContainedLoadingIndicator) — the same spinner the apps page pulls, only
    // seated so it pushes the content down instead of floating over it.
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.iamqwert.hypergreeze.FcmAppScan
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.ui.AppDialog
import io.github.iamqwert.hypergreeze.ui.GroupRow
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.MiuixScrollBar
import io.github.iamqwert.hypergreeze.ui.GROUP_ROW_GAP
import io.github.iamqwert.hypergreeze.ui.LongPressTooltip
import io.github.iamqwert.hypergreeze.ui.NavCard
import io.github.iamqwert.hypergreeze.ui.PageScaffold
import io.github.iamqwert.hypergreeze.ui.SectionTitle
import io.github.iamqwert.hypergreeze.ui.SectionTitleText
import io.github.iamqwert.hypergreeze.ui.SettingsGroup
import io.github.iamqwert.hypergreeze.ui.AdaptiveGlassSegmentedTabRow
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarBackdrop
import io.github.iamqwert.hypergreeze.ui.isMiuixBlurActive
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import io.github.iamqwert.hypergreeze.ui.connectedGroupShape
import io.github.iamqwert.hypergreeze.ui.androidVersion
import io.github.iamqwert.hypergreeze.ui.deviceName
import io.github.iamqwert.hypergreeze.ui.osVersion
import io.github.iamqwert.hypergreeze.ui.listScrollEndHaptic
import io.github.iamqwert.hypergreeze.ui.pageHorizontalInset
import io.github.iamqwert.hypergreeze.ui.TopBarIconButton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** The page's two levels: the structured status, and the events reader. */
private enum class PageTab { Status, Events }

private val PageTab.labelRes: Int
    get() = when (this) {
        PageTab.Status -> R.string.records_page_status
        PageTab.Events -> R.string.records_page_events
    }

/**
 * The glyph the M3 look leads each page tab with — a Material Symbols `fill1`
 * drawable, per the icon red line at the top of theme/ComposeTokens.kt.
 *
 * `insights` marks 状态 (the page reads GCM's structured state out of a dump)
 * and `receipt_long` marks 事件 (the tab is a log reader). Both are the symbol
 * set's own names for those ideas, not look-alikes, and both are drawn
 * decoratively — the label beside them already names the tab, so the icon
 * carries no description of its own (see [RecordsLeadingIconTab]).
 */
private val PageTab.symbolRes: Int
    get() = when (this) {
        PageTab.Status -> R.drawable.ic_insights
        PageTab.Events -> R.drawable.ic_receipt_long
    }

/**
 * The 「记录」 tab: GCM's structured state (状态) and its event stream (事件),
 * read from the module's system_server half via [RecordsQuery]/RecordsBridge
 * without needing root. Inactive shows a locked card plus the local archive.
 *
 * 事件 is a LazyColumn — a plain Column blocked for hundreds of ms composing
 * off-screen rows; [EventCard] is a flat Surface because rows carrying a
 * `textureBlur` layer crashed lazy recycling. Tab strips sit outside the
 * scrolling content: pinned in the Miuix bar band or in the page column under
 * Material. Miuix looks pair TabRow + HorizontalPager (each page keeps a
 * hoisted ScrollState); Material keeps the plain `when` switch.
 */
@Composable
fun RecordsScreen(
    /** True while this tab is the one on screen; polling is gated on it. */
    active: Boolean,
    /** True while the module is bound to LSPosed in this process. */
    moduleActive: Boolean,
    /** The inactive card's tap target — the module status tab. */
    onOpenStatus: () -> Unit,
    /**
     * The LSPosed manager's framework version, the same string the 状态 page
     * lists. Only the export uses it: a report that omits the manager cannot be
     * matched against the LSPosed API differences the module depends on.
     */
    managerVersion: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Archive starts empty and loads on IO from the effect below; null renders
    // as 正在加载, not 从未.
    var archive by remember {
        mutableStateOf(RecordsStore.Archive(snapshot = null, fetchedAt = 0L, events = emptyList()))
    }
    var problem by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var pageTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var eventTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var exportText by remember { mutableStateOf("") }
    var exportProblem by remember { mutableStateOf(false) }
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    // Same readers as the status page (DeviceInfo.kt): prop lookups only.
    val env = remember(managerVersion) {
        DiagnosticsEnv(
            device = deviceName(),
            osVersion = osVersion(),
            androidVersion = androidVersion(),
            managerVersion = managerVersion
        )
    }
    // SAF export; the text is built on click so it matches the page at that moment.
    val createDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            exportProblem = !runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(exportText.toByteArray())
                }
            }.isSuccess
        }
    }
    val pageTab = PageTab.entries[pageTabIndex.coerceIn(PageTab.entries.indices)]
    val selectedEventTab =
        EventTab.entries[eventTabIndex.coerceIn(EventTab.entries.indices)]

    // Each tab keeps its own scroll position across a round trip: the status
    // tab is a plain Column (a dozen rows), the events tab a LazyColumn.
    val statusScroll = rememberScrollState()

    // Per-page readings: one shared nested-scroll value would leak the last
    // tab's travel into the other, so each page reports its own.
    var statusGlass by remember { mutableFloatStateOf(0f) }
    val eventsGlass = remember { mutableStateMapOf<Int, Float>() }
    val glassRampPx = with(LocalDensity.current) { GLASS_RAMP.toPx() }
    // Blend the pages a pager is showing by their visible share, so a spring
    // mid-flight does not flip the reading between two pages.
    val blendOver: (PagerState, (Int) -> Float) -> Float = { state, reading ->
        val info = state.layoutInfo
        val size = info.pageSize
        if (size <= 0 || info.visiblePagesInfo.isEmpty()) {
            reading(state.currentPage)
        } else {
            var sum = 0f
            var weight = 0f
            info.visiblePagesInfo.forEach { page ->
                val shown = (size - abs(page.offset)).coerceIn(0, size)
                val share = shown.toFloat() / size
                sum += share * reading(page.index)
                weight += share
            }
            if (weight == 0f) reading(state.currentPage) else sum / weight
        }
    }
    // The status page is a hoisted [ScrollState], so its travel is readable
    // right here — including the restored offset it comes back with, which is
    // exactly the value a scroll-event-based reading never sees.
    LaunchedEffect(statusScroll, glassRampPx) {
        snapshotFlow { statusScroll.value }.collect { scrolled ->
            statusGlass = (scrolled / glassRampPx).coerceIn(0f, 1f)
        }
    }

    // Hoisted because the tab strips live in the bar's band and read these states.
    val pagerScope = rememberCoroutineScope()
    val pagePagerState = rememberPagerState(pageCount = { PageTab.entries.size })
    val eventPagerState = rememberPagerState(pageCount = { EventTab.entries.size })
    val pageFling = PagerDefaults.flingBehavior(
        state = pagePagerState,
        snapAnimationSpec = PagerNavigationSpringSpec
    )
    val eventFling = PagerDefaults.flingBehavior(
        state = eventPagerState,
        snapAnimationSpec = PagerNavigationSpringSpec
    )
    val inset = pageHorizontalInset()

    val noSource = !moduleActive

    // Pull-indicator state only — not [loading], which the poll also raises.
    var refreshing by remember { mutableStateOf(false) }
    // Keep the indicator visible for a minimum beat so a fast read does not flicker.
    var pulledAt by remember { mutableLongStateOf(0L) }

    // Re-run the read below and raise the indicator.
    val pullToRefresh: () -> Unit = {
        if (!refreshing) {
            loading = true
            refreshing = true
            pulledAt = SystemClock.uptimeMillis()
            refreshKey++
        }
    }

    LaunchedEffect(active, moduleActive, refreshKey) {
        if (!active) {
            refreshing = false
            return@LaunchedEffect
        }
        archive = withContext(Dispatchers.IO) { RecordsStore.load(context) }
        problem = null
        if (noSource) {
            loading = false
            refreshing = false
            return@LaunchedEffect
        }
        loading = true
        while (isActive) {
            when (val outcome = withContext(Dispatchers.IO) { read(context) }) {
                is Outcome.Ok -> {
                    archive = outcome.archive
                    problem = null
                }
                Outcome.Unparsable -> problem = R.string.records_error_parse
                Outcome.NoModule -> problem = if (moduleActive) {
                    R.string.records_module_unavailable
                } else {
                    R.string.records_module_off
                }
            }
            loading = false
            // Pad a fast read up to the minimum beat; a slow one falls through.
            val stand = MIN_REFRESH_VISIBLE_MS - (SystemClock.uptimeMillis() - pulledAt)
            if (stand > 0) delay(stand)
            refreshing = false
            delay(POLL_INTERVAL_MS)
        }
    }

    PageScaffold(
        titleRes = R.string.nav_records,
        onBack = {},
        showBack = false,
        modifier = modifier,
        actions = {
            // Search was dropped: over a pager that disposes pages, filtered
            // results changed with the look. Refresh is pull-only on both looks.
            if (LocalUiStyle.current.isMiuixBased) {
                TopBarIconButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Share),
                    description = stringResource(R.string.records_export),
                    onClick = {
                        exportText = diagnosticsReport(
                            archive = archive,
                            versionName = versionName,
                            exportedAt = System.currentTimeMillis(),
                            env = env
                        )
                        createDoc.launch(exportFileName())
                    }
                )
            } else {
                // Material keeps the same long-press tooltip as other bar icons.
                LongPressTooltip(label = stringResource(R.string.records_export)) {
                    IconButton(
                        onClick = {
                            exportText = diagnosticsReport(
                                archive = archive,
                                versionName = versionName,
                                exportedAt = System.currentTimeMillis(),
                                env = env
                            )
                            createDoc.launch(exportFileName())
                        },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_upload),
                            contentDescription = stringResource(R.string.records_export),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        // Tab strips pinned in the bar band on Miuix looks; the page's own
        // travel drives the glass plate and band fade (ignored by Material).
        barScrollProgress = {
            // The events page blends across its six categories too.
            val events = blendOver(eventPagerState) { eventsGlass[it] ?: 0f }
            blendOver(pagePagerState) { page ->
                if (PageTab.entries.getOrNull(page) == PageTab.Events) events else statusGlass
            }
        },
        barExtension = if (LocalUiStyle.current.isMiuixBased) { {
            val blurActive = isMiuixBlurActive()
            val contentUnderTopBar by remember(pagePagerState, eventPagerState) {
                computedStateOf {
                    val events = blendOver(eventPagerState) { eventsGlass[it] ?: 0f }
                    val travel = blendOver(pagePagerState) { page ->
                        if (PageTab.entries.getOrNull(page) == PageTab.Events) events else statusGlass
                    }
                    travel > 0.02f
                }
            }
            val stripSurfaceAlpha = if (blurActive && contentUnderTopBar) 1f else 0f
            val eventsStripTargeted =
                PageTab.entries[pagePagerState.targetPage] == PageTab.Events
            RecordsPageTabRow(
                selected = PageTab.entries[pagePagerState.targetPage],
                onSelect = { tab ->
                    pagerScope.launch { pagePagerState.springAnimateToPage(tab.ordinal) }
                },
                surfaceAlpha = stripSurfaceAlpha,
                modifier = Modifier.padding(
                    start = inset,
                    end = inset,
                    top = 6.dp,
                )
            )
            CapturedAnimatedVisibility(
                visible = eventsStripTargeted,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top, clip = false),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top, clip = false)
            ) {
                EventsTabRow(
                    selected = EventTab.entries[eventPagerState.targetPage],
                    onSelect = { tab ->
                        pagerScope.launch { eventPagerState.springAnimateToPage(tab.ordinal) }
                    },
                    surfaceAlpha = stripSurfaceAlpha,
                    modifier = Modifier.padding(
                        start = inset,
                        end = inset,
                        top = STRIP_GAP,
                    )
                )
            }
            Spacer(modifier = Modifier.height(STRIP_BREATH))
        } } else null,
        // [barExtension] above mounts the strips inside the bar's band (see
        // [PageScaffold.barExtension]); the page's own travel above drives both
        // the band's fade and the plate reveal.
    ) { innerPadding ->
        if (LocalUiStyle.current.isMiuixBased) {
            MiuixRecordsPagerBody(
                archive = archive,
                noSource = noSource,
                problem = problem,
                loading = loading,
                onOpenStatus = onOpenStatus,
                inset = inset,
                topPad = innerPadding.calculateTopPadding(),
                bottomPad = innerPadding.calculateBottomPadding(),
                pagePagerState = pagePagerState,
                eventPagerState = eventPagerState,
                pageFling = pageFling,
                eventFling = eventFling,
                statusScroll = statusScroll,
                refreshing = refreshing,
                onRefresh = pullToRefresh,
                // Page scroll states stay with the pages; travel comes back up here.
                onEventsScrolled = { page, travelled ->
                    eventsGlass[page] = (travelled / glassRampPx).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxSize()
            )
            return@PageScaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            RecordsPageTabRow(
                selected = pageTab,
                onSelect = { pageTabIndex = it.ordinal },
                modifier = Modifier.padding(start = inset, end = inset, top = 4.dp, bottom = 8.dp)
            )
            // Clipped so the indicator does not draw over the strips above it.
            val pullState = rememberPullToRefreshState()
            // One tick when the pull crosses the threshold.
            val view = LocalView.current
            LaunchedEffect(pullState) {
                snapshotFlow { pullState.distanceFraction >= 1f }
                    .collect { armed ->
                        if (armed) {
                            view.performHapticFeedback(
                                HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                            )
                        }
                    }
            }
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = pullToRefresh,
                state = pullState,
                // Deeper than the 80dp default: the strips sit right on the content.
                threshold = PULL_INDICATOR_THRESHOLD,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                indicator = {
                    M3PullIndicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            ) {
                // Content stays put: pushing it down opened a seam under the
                // strips that touch it. The indicator overlays instead.
                val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                AnimatedContent(
                    targetState = pageTab,
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (fadeIn(effectsSpec) + slideInHorizontally(spatialSpec) { dir * (it / 12) }) togetherWith
                            (fadeOut(effectsSpec) + slideOutHorizontally(spatialSpec) { -dir * (it / 12) })
                    },
                    label = "RecordsPageTab",
                ) { activeTab ->
                    when (activeTab) {
                        PageTab.Status -> StatusTab(
                            archive = archive,
                            noSource = noSource,
                            problem = problem,
                            loading = loading,
                            onOpenStatus = onOpenStatus,
                            inset = inset,
                            bottomPad = innerPadding.calculateBottomPadding(),
                            scrollState = statusScroll,
                            modifier = Modifier.fillMaxSize()
                        )
                        PageTab.Events -> EventsTab(
                            archive = archive,
                            selected = selectedEventTab,
                            onSelect = { eventTabIndex = it.ordinal },
                            inset = inset,
                            bottomPad = innerPadding.calculateBottomPadding(),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
    if (exportProblem) {
        AppDialog(
            onDismissRequest = { exportProblem = false },
            title = stringResource(R.string.records_export),
            text = stringResource(R.string.records_export_failed),
            confirmLabel = stringResource(R.string.dialog_close),
            onConfirm = { exportProblem = false }
        )
    }
}

/** Official contained-indicator container size (48dp). */
private val PULL_INDICATOR_SIZE = 48.dp

/** Deeper than the official 80dp: the strips sit right on the content here. */
private val PULL_INDICATOR_THRESHOLD = 120.dp

/** Gap under the strips so the indicator clears the category strip (48dp). */
private val PULL_INDICATOR_GAP = 48.dp

/** M3E contained pull indicator, matching the apps page, but resting at [PULL_INDICATOR_GAP]. */
@Composable
private fun M3PullIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val gapPx = with(LocalDensity.current) { PULL_INDICATOR_GAP.toPx() }
    Box(
        modifier = modifier
            .size(PULL_INDICATOR_SIZE)
            .graphicsLayer {
                val fraction = state.distanceFraction
                // Hidden above the box at f=0; rests at the gap at f=1, then spins.
                translationY = fraction.coerceIn(0f, 1f) * (size.height + gapPx) - size.height
                rotationZ = if (fraction > 1f) -(fraction - 1f) * 180f else 0f
            }
    ) {
        // Both states start at SoftBurst, so no Crossfade between them.
        if (isRefreshing) {
            ContainedLoadingIndicator()
        } else {
            ContainedLoadingIndicator(progress = { state.distanceFraction })
        }
    }
}

/** `hypergreeze-diagnostics-20261024-2230.txt` — sorts by time in any picker. */
private fun exportFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    return "hypergreeze-diagnostics-$stamp.txt"
}

/**
 * Top-level 状态/事件 strip: M3 primary tabs under Material (in the page
 * column), glass capsule pinned in the bar band under Miuix looks.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecordsPageTabRow(
    selected: PageTab,
    onSelect: (PageTab) -> Unit,
    modifier: Modifier = Modifier,
    surfaceAlpha: Float = 0f,
) {
    val labels = PageTab.entries.map { stringResource(it.labelRes) }
    if (LocalUiStyle.current.isMiuixBased) {
        val barBackdrop = LocalTopAppBarBackdrop.current
        val fallbackBackdrop = rememberLayerBackdrop()
        GlassSegmentedTabRow(
            tabs = labels,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(PageTab.entries[it]) },
            backdrop = barBackdrop ?: fallbackBackdrop,
            surfaceAlpha = if (barBackdrop != null) surfaceAlpha else 0f,
            modifier = modifier,
        )
        return
    }
    val expressive = LocalIsExpressive.current
    val labelStyle = if (expressive) {
        MaterialTheme.typography.labelLargeEmphasized
    } else {
        MaterialTheme.typography.labelLarge
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        PageTab.entries.forEachIndexed { index, tab ->
            val checked = tab == selected
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                PageTab.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = checked,
                onCheckedChange = { if (it) onSelect(tab) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.Tab },
                shapes = shapes,
            ) {
                Icon(
                    painter = painterResource(tab.symbolRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(ToggleButtonDefaults.IconSpacing))
                Text(
                    text = labels[index],
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The records page under Miuix looks: TabRow + HorizontalPager, with the
 * pagers gesture-free so the home's bottom-tab swipe keeps every horizontal
 * drag (`userScrollEnabled = false`; tabs switch programmatically). Strips sit
 * in [PageScaffold]'s `barExtension`; pages keep [topPad] as content padding
 * so rows scroll under the bar. Pull-to-refresh wraps the pager once for all
 * pages, anchored to [topPad] so the indicator rises from under the strips.
 */
@Composable
private fun MiuixRecordsPagerBody(
    archive: RecordsStore.Archive,
    noSource: Boolean,
    problem: Int?,
    loading: Boolean,
    onOpenStatus: () -> Unit,
    inset: androidx.compose.ui.unit.Dp,
    topPad: androidx.compose.ui.unit.Dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    pagePagerState: PagerState,
    eventPagerState: PagerState,
    pageFling: TargetedFlingBehavior,
    eventFling: TargetedFlingBehavior,
    statusScroll: ScrollState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    /** Event list travel for the bar glass, tagged with the reporting category. */
    onEventsScrolled: (page: Int, travelledPx: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    // Hoisted so page disposal does not recompute the taxonomy per entry.
    val eventClasses = remember(archive.events) {
        archive.events.associateWith { EventTaxonomy.classes(it) }
    }
    MiuixPullToRefresh(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        refreshTexts = listOf(
            stringResource(R.string.refresh_pull_down),
            stringResource(R.string.refresh_release),
            stringResource(R.string.refreshing),
            stringResource(R.string.refresh_done)
        ),
        // Anchor the indicator below the pane, plus the header's reserved tail.
        contentPadding = PaddingValues(top = topPad + MiuixMetrics.RefreshHeaderTail),
        modifier = modifier
    ) {
        HorizontalPager(
            state = pagePagerState,
            flingBehavior = pageFling,
            // Taps only: an inner swipe would race the home's bottom-tab swipe.
            userScrollEnabled = false,
            // On-demand composition: resident pages janked the home tab spring.
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (PageTab.entries[page]) {
                PageTab.Status -> Box(modifier = Modifier.fillMaxSize()) {
                    StatusTab(
                        archive = archive,
                        noSource = noSource,
                        problem = problem,
                        loading = loading,
                        onOpenStatus = onOpenStatus,
                        inset = inset,
                        topPad = topPad,
                        bottomPad = bottomPad,
                        scrollState = statusScroll,
                        modifier = Modifier.fillMaxSize()
                    )
                    // The status tab scrolls a plain [ScrollState] — hoisted to
                    // the screen, so the look's indicator can be mounted here
                    // instead of inside the tab. Its track starts under the pane
                    // (the same topPad the column pads itself with) and stops
                    // above the gesture strip.
                    MiuixScrollBar(
                        scrollState = statusScroll,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        top = topPad,
                        bottom = bottomPad
                    )
                }
                PageTab.Events -> EventsCategoriesPager(
                    archive = archive,
                    classes = eventClasses,
                    pagerState = eventPagerState,
                    flingBehavior = eventFling,
                    inset = inset,
                    topPad = topPad,
                    bottomPad = bottomPad,
                    onPageScrolled = onEventsScrolled,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * The 事件 page's six-category pager: body only (its strip lives in the bar
 * band). Each category keeps its own saved [LazyListState].
 */
@Composable
private fun EventsCategoriesPager(
    archive: RecordsStore.Archive,
    classes: Map<GcmEvent, EventClasses>,
    pagerState: PagerState,
    flingBehavior: TargetedFlingBehavior,
    inset: androidx.compose.ui.unit.Dp,
    topPad: androidx.compose.ui.unit.Dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    /** Visible list travel tagged with its category; every category reports. */
    onPageScrolled: (page: Int, travelledPx: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    HorizontalPager(
        state = pagerState,
        flingBehavior = flingBehavior,
        // Taps only, so horizontal drags reach the home's bottom-tab swipe.
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth()
    ) { page ->
        EventsContent(
            archive = archive,
            selected = EventTab.entries[page],
            classes = classes,
            inset = inset,
            topPad = topPad,
            bottomPad = bottomPad,
            onScrolled = { travelled -> onPageScrolled(page, travelled) },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** One category's scrollable body: a [LazyColumn] (a plain Column blocked for ~1s per switch). */
@Composable
private fun EventsContent(
    archive: RecordsStore.Archive,
    selected: EventTab,
    classes: Map<GcmEvent, EventClasses>,
    inset: androidx.compose.ui.unit.Dp,
    /** Content padding so rows scroll under the Miuix pane; 0 under Material. */
    topPad: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    /** Travel in px from the list's own top, for the bar glass (works on a restored offset). */
    onScrolled: (travelledPx: Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Per-visit state: a hoisted state surviving page disposal wedged the list once.
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    // Report on the state object so a restored offset is reported without a gesture.
    LaunchedEffect(listState, onScrolled) {
        snapshotFlow {
            // -first.offset is in content coords (0 at the top, not beforeContentPadding).
            val info = listState.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            when {
                first == null -> 0
                first.index > 0 -> Int.MAX_VALUE
                else -> (-first.offset).coerceAtLeast(0)
            }
        }.collect { onScrolled(it) }
    }

    val visibleEvents = remember(archive.events, selected, classes) {
        archive.events.filter { classes[it]?.inTab(selected) == true }
    }
    val days = remember(visibleEvents) { groupByDay(visibleEvents) }
    // Keyed on the whole archive: pairing needs the full timeline across filters.
    val uptimes = remember(archive.events) { EventTaxonomy.connectionUptimes(archive.events) }
    val arrivals = remember(archive.events) { EventTaxonomy.pushArrivals(archive.events) }
    // Display names are cached per archive rather than re-queried per category.
    val context = LocalContext.current
    val appLabels = remember(archive.events) {
        val pm = context.packageManager
        archive.events.mapNotNull(::eventPackage).distinct().associateWith { pkg ->
            runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }
    val todayLabel = stringResource(R.string.records_day_today)
    val yesterdayLabel = stringResource(R.string.records_day_yesterday)

    // Debug probes kept in release: the list wedged (drags ignored, taps fine)
    // twice, unreproducible on demand.
    LaunchedEffect(listState, selected) {
        Log.d(SCROLL_LOG, "attach tab=$selected")
        snapshotFlow { listState.isScrollInProgress }.collect { inProgress ->
            Log.d(
                SCROLL_LOG,
                "inProgress=$inProgress tab=$selected idx=${listState.firstVisibleItemIndex} " +
                    "off=${listState.firstVisibleItemScrollOffset} " +
                    "total=${listState.layoutInfo.totalItemsCount} " +
                    "fwd=${listState.canScrollForward} back=${listState.canScrollBackward}"
            )
        }
    }
    DisposableEffect(listState, selected) {
        onDispose {
            Log.d(
                SCROLL_LOG,
                "detach tab=$selected inProgress=${listState.isScrollInProgress} " +
                    "idx=${listState.firstVisibleItemIndex}"
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(selected) {
                    awaitPointerEventScope {
                        var moves = 0
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            when (event.type) {
                                PointerEventType.Press -> {
                                    moves = 0
                                    Log.d(SCROLL_LOG, "press tab=$selected")
                                }
                                PointerEventType.Move -> moves++
                                PointerEventType.Release -> Log.d(
                                    SCROLL_LOG,
                                    "release tab=$selected moves=$moves " +
                                        "idx=${listState.firstVisibleItemIndex} " +
                                        "off=${listState.firstVisibleItemScrollOffset}"
                                )
                                else -> Unit
                            }
                        }
                    }
                }
                .listScrollEndHaptic(),
            // Content padding so rows align with the strips and edge haptics keep real edges.
            contentPadding = PaddingValues(
                start = inset, top = topPad, end = inset, bottom = bottomPad
            )
        ) {
            if (visibleEvents.isEmpty()) {
                item(key = "empty") {
                    EmptyEventsRow(selected, selected.emptyRes)
                }
                return@LazyColumn
            }
            days.forEachIndexed { dayIndex, day ->
                item(key = "day-${day.firstTs}") {
                    // Miuix keeps the heading flush (the strip already has 16dp breath).
                    val opensPage = LocalUiStyle.current.isMiuixBased && dayIndex == 0
                    SectionTitleText(
                        text = dayLabel(day.firstTs, todayLabel, yesterdayLabel),
                        first = opensPage,
                        flush = opensPage
                    )
                }
                itemsIndexed(
                    items = day.events,
                    // `ts|text` is unique: RecordsStore dedupes on this pair.
                    key = { _, event -> "${event.ts}|${event.text}" },
                    contentType = { _, event -> EventTaxonomy.kindOf(event) }
                ) { index, event ->
                    EventRow(
                        event = event,
                        appLabel = appLabels[eventPackage(event)].orEmpty(),
                        uptimeSeconds = uptimes[event],
                        arrivalMs = arrivals[event],
                        first = index == 0,
                        last = index == day.events.lastIndex
                    )
                }
            }
        }
        // Each category has its own scroll position, so the bar rides listState.
        MiuixScrollBar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
            top = topPad,
            bottom = bottomPad
        )
    }
}

/**
 * The 状态 tab: a plain scrolling Column (a dozen rows) — avoids Lazy node-reuse crashes.
 */
@Composable
private fun StatusTab(
    archive: RecordsStore.Archive,
    noSource: Boolean,
    problem: Int?,
    loading: Boolean,
    onOpenStatus: () -> Unit,
    inset: androidx.compose.ui.unit.Dp,
    /** Content padding for rows under the Miuix pane; 0 under Material. */
    topPad: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(start = inset, top = topPad, end = inset, bottom = bottomPad)
    ) {
        val snapshot = archive.snapshot
        // Without a snapshot there is no group to host the read status line;
        // with one it becomes the 更新于 row inside the group.
        if (snapshot == null) {
            RecordsStatusLine(
                loading = loading,
                fetchedAt = archive.fetchedAt,
                stale = archive.isStale(System.currentTimeMillis()),
                problemRes = problem
            )
        }
        if (noSource) {
            val gap = if (LocalUiStyle.current.isMiuixBased) MiuixMetrics.PageGap else 16.dp
            Spacer(modifier = Modifier.height(gap))
            SettingsGroup {
                NavCard(
                    iconRes = R.drawable.ic_status_locked,
                    title = stringResource(R.string.records_locked_title),
                    subtitle = stringResource(R.string.records_locked_body),
                    onClick = onOpenStatus,
                    first = true,
                    last = true
                )
            }
        }
        if (snapshot != null) {
            // Newest close in the ring; the Client block prints no last-error.
            val lastClose = remember(archive.events) {
                archive.events.firstNotNullOfOrNull { event ->
                    if (EventTaxonomy.kindOf(event) != GcmEvent.EventKind.ServerClose) {
                        return@firstNotNullOfOrNull null
                    }
                    GcmDumpParser.parseClose(event.text)?.let { it.code to event.ts }
                }
            }
            ConfigSection(
                R.string.records_section_connection,
                connectionConfigRows(
                    snapshot = snapshot,
                    lastClose = lastClose,
                    stateDetail = connectionVerdictDetail(archive),
                    updatedValue = when {
                        loading -> stringResource(R.string.records_loading)
                        problem != null -> stringResource(problem)
                        archive.fetchedAt == 0L -> stringResource(R.string.records_never)
                        archive.isStale(System.currentTimeMillis()) -> stringResource(
                            R.string.records_updated_stale,
                            timeOf(archive.fetchedAt)
                        )
                        else -> timeOf(archive.fetchedAt)
                    }
                ),
                // Miuix only: flush under the strips; Material keeps its 28dp break.
                flush = LocalUiStyle.current.isMiuixBased && !noSource
            )
            ConfigSection(R.string.records_section_network, networkConfigRows(snapshot))
            ConfigSection(R.string.records_section_heartbeat, heartbeatConfigRows(snapshot))
            // Keyed on the package lists, not the snapshot, which changes every poll.
            val context = LocalContext.current
            // Skipped when GMS named nobody: every declared app would trivially "differ".
            val declaredFcm = remember(snapshot.queuedPackages) {
                if (snapshot.queuedPackages.isEmpty()) {
                    emptySet()
                } else {
                    runCatching {
                        FcmAppScan.queryFcmPackages(context.packageManager) { _, _ -> }
                    }.getOrDefault(emptySet())
                }
            }
            val pushDiff = remember(declaredFcm, snapshot.queuedPackages) {
                if (declaredFcm.isEmpty()) {
                    null
                } else {
                    PushHealth.compare(declaredFcm, snapshot.queuedPackages)
                }
            }
            val appLabels = remember(snapshot.queuedPackages, snapshot.affinityScores, pushDiff) {
                val pm = context.packageManager
                (snapshot.queuedPackages + snapshot.affinityScores.map { it.packageName } +
                    pushDiff?.let { it.declaredOnly + it.registeredOnly }.orEmpty())
                    .distinct()
                    .associateWith { pkg ->
                        runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                        }.getOrDefault(pkg)
                    }
            }
            ConfigSection(
                R.string.records_section_push,
                pushConfigRows(snapshot, appLabels, archive.standbyBuckets, pushDiff)
            )
            ConfigSection(R.string.records_section_error, errorConfigRows(snapshot))
        }
    }
}

/** Verdict folded into the 连接状态 row: connected flag plus closes in the last hour (null when bare state suffices). */
@Composable
private fun connectionVerdictDetail(archive: RecordsStore.Archive): String? {
    val snapshot = archive.snapshot ?: return null
    // Use the read's clock, not "now", so unrelated recompositions do not shift the window.
    val readAt = if (archive.fetchedAt > 0L) archive.fetchedAt else System.currentTimeMillis()
    val closes = remember(archive.events, readAt) {
        archive.events.filter { event ->
            event.ts >= readAt - VERDICT_WINDOW_MS &&
                EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close
        }
    }
    val latestClose = remember(archive.events) {
        archive.events.firstNotNullOfOrNull { event ->
            if (EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close) event else null
        }
    }
    // Close codes most frequent first; an unparsable code keeps its own bucket so counts add up.
    val reasonCounts = remember(closes) {
        closes.groupingBy { GcmDumpParser.parseClose(it.text)?.code }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<Int?, Int>> { it.value }
                    .thenBy { it.key ?: Int.MAX_VALUE }
            )
    }
    if (snapshot.connected) {
        if (closes.isEmpty()) return stringResource(R.string.records_verdict_no_drops)
        val separator = stringResource(R.string.records_list_separator)
        val onlyCode = reasonCounts.singleOrNull()?.key
        if (reasonCounts.size == 1) {
            // One reason all hour: name it.
            return if (onlyCode != null) {
                stringResource(
                    R.string.records_verdict_drops_reason,
                    closes.size,
                    closeText(onlyCode)
                )
            } else {
                stringResource(R.string.records_verdict_drops, closes.size)
            }
        }
        // Several reasons: list the split instead of inventing a winner.
        val parts = ArrayList<String>(reasonCounts.size)
        for ((code, count) in reasonCounts) {
            parts += if (code != null) {
                stringResource(R.string.records_verdict_reason_count, closeText(code), count)
            } else {
                stringResource(R.string.records_verdict_reason_unknown_count, count)
            }
        }
        return stringResource(
            R.string.records_verdict_reasons,
            closes.size,
            parts.joinToString(separator)
        )
    }
    val last = latestClose ?: return null
    val ago = secondsText(((readAt - last.ts) / 1000).coerceAtLeast(0L).toInt())
    val reason = GcmDumpParser.parseClose(last.text)?.code?.let { closeText(it) }
    return if (reason != null) {
        stringResource(R.string.records_verdict_last_reason, ago, reason)
    } else {
        stringResource(R.string.records_verdict_last, ago)
    }
}

/** 事件 tab under Material: secondary strip over a shared-scroll [EventsContent]. */
@Composable
private fun EventsTab(
    archive: RecordsStore.Archive,
    selected: EventTab,
    onSelect: (EventTab) -> Unit,
    inset: androidx.compose.ui.unit.Dp,
    bottomPad: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    // Shared list state lives here, so it survives category changes; resets per switch.
    val classes = remember(archive.events) {
        archive.events.associateWith { EventTaxonomy.classes(it) }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        EventsTabRow(
            selected = selected,
            onSelect = onSelect,
            modifier = Modifier.padding(start = inset, end = inset, bottom = 8.dp)
        )
        // Fresh scroll state per category; slides horizontally.
        val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (fadeIn(effectsSpec) + slideInHorizontally(spatialSpec) { dir * (it / 14) }) togetherWith
                    (fadeOut(effectsSpec) + slideOutHorizontally(spatialSpec) { -dir * (it / 14) })
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "RecordsEventTab",
        ) { activeEventTab ->
            EventsContent(
                archive = archive,
                selected = activeEventTab,
                classes = classes,
                inset = inset,
                bottomPad = bottomPad,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private val EventTab.labelRes: Int
    get() = when (this) {
        EventTab.All -> R.string.records_tab_all
        EventTab.Connection -> R.string.records_tab_connection
        EventTab.Heartbeat -> R.string.records_tab_heartbeat
        EventTab.Push -> R.string.records_tab_push
        EventTab.Sleep -> R.string.records_tab_sleep
        EventTab.Error -> R.string.records_tab_error
    }

/** Material Symbols fill1 glyph per category tab. */
private val EventTab.symbolRes: Int
    get() = when (this) {
        EventTab.All -> R.drawable.ic_overview
        EventTab.Connection -> R.drawable.ic_lan
        EventTab.Heartbeat -> R.drawable.ic_ecg_heart
        EventTab.Push -> R.drawable.ic_notifications_active
        EventTab.Sleep -> R.drawable.ic_snooze
        EventTab.Error -> R.drawable.ic_error
    }

private val EventTab.emptyRes: Int
    get() = when (this) {
        EventTab.All -> R.string.records_no_events
        EventTab.Connection -> R.string.records_tab_empty_connection
        EventTab.Heartbeat -> R.string.records_tab_empty_heartbeat
        EventTab.Push -> R.string.records_tab_empty_push
        EventTab.Sleep -> R.string.records_tab_empty_sleep
        EventTab.Error -> R.string.records_tab_empty_error
    }

/**
 * Second-level category strip. Miuix glass looks use the capsule in the bar
 * band; the docked bar uses the contour row (no per-slot padding, so six
 * labels fit). Material uses six icon-only secondary tabs with the category
 * label as contentDescription.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EventsTabRow(
    selected: EventTab,
    onSelect: (EventTab) -> Unit,
    modifier: Modifier = Modifier,
    surfaceAlpha: Float = 0f,
) {
    val labels = EventTab.entries.map { stringResource(it.labelRes) }
    if (LocalUiStyle.current.isMiuixBased) {
        AdaptiveGlassSegmentedTabRow(
            tabs = labels,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(EventTab.entries[it]) },
            backdrop = LocalTopAppBarBackdrop.current,
            surfaceAlpha = surfaceAlpha,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        EventTab.entries.forEachIndexed { index, tab ->
            val checked = tab == selected
            val label = labels[index]
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                EventTab.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            Box(modifier = Modifier.weight(1f)) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                        TooltipAnchorPosition.Below
                    ),
                    tooltip = { PlainTooltip { Text(label) } },
                    state = rememberTooltipState(),
                ) {
                    FilledTonalToggleButton(
                        checked = checked,
                        onCheckedChange = { if (it) onSelect(tab) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { role = Role.Tab },
                        shapes = shapes,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Icon(
                            painter = painterResource(tab.symbolRes),
                            contentDescription = label,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyEventsRow(tab: EventTab, emptyRes: Int) {
    EventCard(first = true, last = true) {
        PlainInfoRow(
            label = stringResource(tab.labelRes),
            value = stringResource(emptyRes)
        )
    }
}

/**
 * Flat card for recycled event rows: a `textureBlur` layer inside LazyColumn
 * crashed on node reuse (`measure is called on a deactivated node`).
 */
@Composable
private fun EventCard(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = connectedGroupShape(first, last)
    // No layer: shape carries the Miuix corners, fill stays flat.
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        color = LocalAppSurfaces.current.card,
        shape = shape
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 56.dp)
                // 16dp matches the M3 card content padding on both looks.
                .padding(16.dp)
        ) {
            content()
        }
    }
}

/** The plain two-line body of [EventCard] — no glass, no SubcomposeLayout. */
@Composable
private fun PlainInfoRow(label: String, value: String) {
    Column {
        if (LocalUiStyle.current.isMiuixBased) {
            MiuixText(
                text = label,
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface
            )
            MiuixText(
                text = value,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp)
            )
        } else {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge
            )
            // bodyLarge 24 + bodyMedium 20 + 14/14 padding = the 72dp two-line token.
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/** One config section: [SectionTitle] plus its rows (empty snapshot renders nothing). */
@Composable
private fun ConfigSection(
    titleRes: Int,
    rows: List<Pair<String, String>>,
    first: Boolean = false,
    /** See [SectionTitle.flush]: the Miuix first-block treatment, zero air. */
    flush: Boolean = false
) {
    if (rows.isEmpty()) return
    SectionTitle(titleRes, first = first, flush = flush)
    SettingsGroup {
        rows.forEachIndexed { index, row ->
            RecordsRow(
                label = row.first,
                value = row.second,
                first = index == 0,
                last = index == rows.lastIndex
            )
        }
    }
}

/**
 * Connection block. State is three-way: `Connecting` has no Client block, so a
 * two-way read would show it as disconnected.
 */
@Composable
private fun connectionConfigRows(
    snapshot: GcmSnapshot,
    /** The newest close the event ring still holds: code and when it fired. */
    lastClose: Pair<Int, Long>?,
    /** The verdict folded into the 状态 row; null when it has nothing to add. */
    stateDetail: String?,
    /** What the 更新于 row reads — a clock, or the reason it cannot date the read. */
    updatedValue: String
): List<Pair<String, String>> {
    return buildList {
        val state = when {
            snapshot.connected -> stringResource(R.string.records_connected_state)
            snapshot.connecting -> stringResource(R.string.records_connecting_state)
            else -> stringResource(R.string.records_disconnected_state)
        }
        add(
            stringResource(R.string.records_connection_state) to if (stateDetail != null) {
                stringResource(R.string.records_state_note, state, stateDetail)
            } else {
                state
            }
        )
        if (snapshot.endpoint.isNotEmpty()) {
            add(stringResource(R.string.records_endpoint) to snapshot.endpoint)
        }
        // Directly under 服务端: the two answer the same question — which server,
        // and how long has this session with it been up. The counters below
        // (stream / connects / limit) are identities and budgets, not the pair.
        add(stringResource(R.string.records_connected_for) to snapshot.connectTime.ifEmpty { "—" })
        // The read's own timestamp, directly under the session's age: both
        // answer "how recent is what I am reading".
        add(stringResource(R.string.records_updated_label) to updatedValue)
        val lastDuration = snapshot.lastConnectionDurationS
        if (lastDuration != null && lastDuration > 0) {
            add(stringResource(R.string.records_last_connection) to secondsText(lastDuration))
        }
        if (lastClose != null) {
            add(
                stringResource(R.string.records_last_close) to
                    closeText(lastClose.first) + stringResource(R.string.records_list_separator) +
                    timeOf(lastClose.second)
            )
        }
        if (snapshot.disconnectTime.isNotEmpty()) {
            add(stringResource(R.string.records_disconnect_time) to snapshot.disconnectTime)
        }
        add(stringResource(R.string.records_stream) to snapshot.streamId.ifEmpty { "—" })
        add(stringResource(R.string.records_connects) to snapshot.connects.toString())
        val limits = snapshot.connectionsLimitByType
        if (limits.isNotEmpty()) {
            val same = limits.distinctBy { it.value }.size == 1
            add(
                stringResource(R.string.records_connections_limit) to if (same) {
                    limits.first().value.toString()
                } else {
                    limits.joinToString(stringResource(R.string.records_list_separator)) {
                        typeLabel(snapshot, it.type) + " " + it.value
                    }
                }
            )
        }
        // The host-fallback policy the reconnect path is allowed to use. GMS
        // prints it as an enum name; the page names the handful that exist and
        // passes anything else through unchanged rather than guessing at it.
        if (snapshot.fallbackMode.isNotEmpty()) {
            add(
                stringResource(R.string.records_fallback_mode) to
                    fallbackModeText(snapshot.fallbackMode)
            )
        }
        // Shown because it explains a reset the reader would otherwise blame on
        // the network: every counter above belongs to one GMS process.
        if (snapshot.pid > 0) {
            add(stringResource(R.string.records_gms_pid) to snapshot.pid.toString())
        }
    }
}

/** The network block: what GCM sees as active, preferred and available. */
@Composable
private fun networkConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    return buildList {
        add(stringResource(R.string.records_network_active) to snapshot.network.active.ifEmpty { "—" })
        add(stringResource(R.string.records_network_preferred) to snapshot.network.preferred.ifEmpty { "—" })
        add(stringResource(R.string.records_network_client) to snapshot.network.inUse.ifEmpty { "—" })
        if (snapshot.network.available.isNotEmpty()) {
            add(
                stringResource(R.string.records_network_available) to
                    snapshot.network.available.joinToString(
                        stringResource(R.string.records_list_separator)
                    )
            )
        }
    }
}

/**
 * The keepalive strategy the snapshot exposes: the adaptive switch per
 * transport, the algorithm it landed on, the next alarm, and — when the dump
 * prints them — the four readings that say whether the link is actually
 * healthy rather than merely up.
 *
 * The adaptive switch is per transport because GMS reports it per transport:
 * cellular and WiFi routinely disagree, and a single folded value (the first
 * line of the block) hid exactly the difference a reader wants.
 */
@Composable
private fun heartbeatConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    val separator = stringResource(R.string.records_list_separator)
    return buildList {
        val flags = snapshot.adaptiveHeartbeatByType
        if (flags.isNotEmpty()) {
            val same = flags.distinctBy { it.enabled }.size == 1
            add(
                stringResource(R.string.records_heartbeat_adaptive) to if (same) {
                    stringResource(if (flags.first().enabled) R.string.records_on else R.string.records_off)
                } else {
                    // The on/off words are read before the join: a join lambda
                    // is not a composable context, so `stringResource` cannot be
                    // called inside it.
                    val on = stringResource(R.string.records_on)
                    val off = stringResource(R.string.records_off)
                    flags.joinToString(separator) {
                        typeLabel(snapshot, it.type) + " " + if (it.enabled) on else off
                    }
                }
            )
        }
        snapshot.heartbeat?.let {
            add(
                stringResource(R.string.records_heartbeat_algorithm) to
                    stringResource(
                        R.string.records_heartbeat_value,
                        it.intervalMs,
                        it.phase,
                        it.good,
                        it.bad
                    )
            )
        }
        if (snapshot.heartbeatAlarm.isNotEmpty()) {
            add(
                stringResource(R.string.records_heartbeat_alarm) to
                    if (snapshot.heartbeatAlarmInitialS.isNotEmpty()) {
                        stringResource(
                            R.string.records_heartbeat_alarm_value,
                            snapshot.heartbeatAlarm,
                            snapshot.heartbeatAlarmInitialS
                        )
                    } else {
                        snapshot.heartbeatAlarm
                    }
            )
        }
        // The link-health readings. Each is printed only when it has something
        // to say, so an absent row means "nothing to report", never "all fine".
        if (snapshot.heartbeatAwaitingAck) {
            add(
                stringResource(R.string.records_heartbeat_ack) to
                    stringResource(R.string.records_heartbeat_ack_value)
            )
        }
        if (snapshot.lastPing.isNotEmpty()) {
            add(stringResource(R.string.records_last_ping) to snapshot.lastPing)
        }
        if (snapshot.lastHeartbeatReset.isNotEmpty()) {
            add(
                stringResource(R.string.records_heartbeat_reset) to
                    stringResource(R.string.records_ago, snapshot.lastHeartbeatReset)
            )
        }
        snapshot.seenGoodHeartbeat?.let {
            add(
                stringResource(R.string.records_seen_good_heartbeat) to
                    stringResource(if (it) R.string.records_yes else R.string.records_no)
            )
        }
    }
}

/**
 * The push-side structured state: the two client lists by app name, the
 * high-priority quota, the pending count, and the last delivery's delay split.
 *
 * The queue list is spelled out in full — every app, not a count and a sample.
 * It answers "which apps does GMS think support the queue", and a truncated
 * list answers it for exactly the apps the reader already knew about. The
 * affinity list stays capped: it is a ranking, and the head of a ranking is the
 * whole of what it says.
 *
 * Names, not package ids: the package is an implementation detail a reader has
 * to look up, and the same resolver the event rows use is already here. An app
 * that is no longer installed falls back to its package id, which is the only
 * name it has left.
 */
@Composable
private fun pushConfigRows(
    snapshot: GcmSnapshot,
    /** Package id to display name, resolved by the caller for both lists. */
    appLabels: Map<String, String>,
    /**
     * App Standby bucket per package, read by the hook side in the same query
     * (see `StandbyQuota`). Empty when it could not be read.
     */
    standbyBuckets: Map<String, Int> = emptyMap(),
    /**
     * Manifest scan versus GMS's own registration list (see `PushHealth`).
     * Null when the comparison could not be made — the rows then stay absent
     * instead of claiming agreement.
     */
    pushDiff: PushHealth.Diff? = null
): List<Pair<String, String>> {
    return buildList {
        val queuedNames = snapshot.queuedPackages.map { appLabels[it] ?: it }
        add(
            stringResource(R.string.records_queued_clients) to
                if (queuedNames.isEmpty()) {
                    snapshot.queuedClients.toString()
                } else {
                    countList(queuedNames)
                }
        )
        // The two lists disagreeing is the finding, so each side gets its own
        // row and an agreeing pair says nothing at all. "Declared, not
        // registered" is the one that costs the user pushes: the app carries
        // the SDK and GMS has no record of it. The reverse is usually residue
        // from an uninstall — worth showing, not worth alarming about.
        pushDiff?.let { diff ->
            // Every name, no cap ([countList], not [countWithNames]): these two
            // rows exist so a reader can act on a specific app, and a list cut
            // off at four hides exactly the apps they have not looked at yet.
            if (diff.declaredOnly.isNotEmpty()) {
                add(
                    stringResource(R.string.records_push_declared_only) to
                        countList(diff.declaredOnly.map { appLabels[it] ?: it })
                )
            }
            if (diff.registeredOnly.isNotEmpty()) {
                add(
                    stringResource(R.string.records_push_registered_only) to
                        countList(diff.registeredOnly.map { appLabels[it] ?: it })
                )
            }
        }
        val affinity = snapshot.affinityScores.map {
            (appLabels[it.packageName] ?: it.packageName) + " " + scoreText(it.score)
        }
        add(
            stringResource(R.string.records_affinity_clients) to
                if (affinity.isEmpty()) {
                    snapshot.affinityClients.toString()
                } else {
                    countWithNames(affinity)
                }
        )
        // The apps GMS will cap today, from its own standby-bucket table. Only
        // the ones that *have* a cap are listed: ACTIVE / WORKING_SET apps are
        // unlimited, and printing "unlimited" for the other ten lines would
        // bury the two that matter. Tightest first — 5/day is the state that
        // makes a push disappear, 20/day is a warning.
        val capped = standbyBuckets.entries
            .filter { StandbyQuota.isLimited(it.value) }
            .sortedBy { StandbyQuota.quotaFor(it.value) }
            .map { (pkg, bucket) ->
                val name = appLabels[pkg] ?: pkg
                name + " " + stringResource(
                    R.string.records_quota_per_day, StandbyQuota.quotaFor(bucket)
                )
            }
        if (capped.isNotEmpty()) {
            // Every capped app, no cap on the list itself: the row exists to
            // name the apps GMS will throttle today, and "…等 N 个" would hide
            // exactly the ones a reader has not thought about yet. Same rule as
            // the client-queue row above ([countList]); only the affinity list
            // stays truncated, because it is a ranking.
            add(stringResource(R.string.records_quota_limited) to countList(capped))
        }
        if (snapshot.highPriorityQuota.isNotEmpty()) {
            add(stringResource(R.string.records_high_priority) to snapshot.highPriorityQuota)
        }
        if (snapshot.pendingMessages >= 0) {
            add(
                stringResource(R.string.records_pending_messages) to
                    if (snapshot.pendingMessages == 0) {
                        stringResource(R.string.records_pending_none)
                    } else {
                        stringResource(R.string.records_pending_count, snapshot.pendingMessages)
                    }
            )
        }
        // One delivery's delay, split the way GMS measures it. This is the only
        // first-hand answer to "why did the push arrive late" — the total alone
        // never says which of the three stages spent the time.
        snapshot.totalDelay?.let {
            add(
                stringResource(R.string.records_delivery_delay) to
                    stringResource(
                        R.string.records_delivery_delay_value,
                        it.totalMs,
                        it.serverToClientMs,
                        it.queueMs,
                        it.broadcastMs
                    )
            )
        }
    }
}

/** The anomaly-side structured state: failed logins and the reconnect policy. */
@Composable
private fun errorConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    val separator = stringResource(R.string.records_list_separator)
    return buildList {
        add(stringResource(R.string.records_failed_logins) to snapshot.failedLogins.toString())
        if (snapshot.reconnectAlarm.isNotEmpty()) {
            add(stringResource(R.string.records_reconnect_alarm) to snapshot.reconnectAlarm)
        }
        if (snapshot.globalBackoff.isNotEmpty()) {
            // `PT4.026S` is Duration's own syntax; the row reads it as a time.
            add(stringResource(R.string.records_global_backoff) to durationText(snapshot.globalBackoff))
        }
        if (snapshot.networkBackoffs.isNotEmpty()) {
            // A loop, not `map`: `durationText` reads string resources, and a
            // lambda passed to map/joinToString is not a composable context.
            val parts = mutableListOf<String>()
            for (backoff in snapshot.networkBackoffs) {
                parts += backoff.network + " " + durationText(backoff.duration)
            }
            add(stringResource(R.string.records_network_backoff) to parts.joinToString(separator))
        }
        val within = snapshot.wakelockReadsWithin
        val exceeded = snapshot.wakelockReadsExceeded
        if (within != null && exceeded != null) {
            add(
                stringResource(R.string.records_wakelock_reads) to
                    stringResource(R.string.records_wakelock_reads_value, within, exceeded)
            )
        }
    }
}

/**
 * One event row: severity dot and title on the left, clock on the right, on
 * one centre line. Not tappable and does not expand; the title carries all.
 */
@Composable
private fun EventRow(
    event: GcmEvent,
    appLabel: String,
    first: Boolean,
    last: Boolean,
    /** Seconds the connection had been up when this close ended it; null when unknown. */
    uptimeSeconds: Long? = null,
    /** Milliseconds since the message arrived at this 回执 / 完成 row; null when unknown. */
    arrivalMs: Long? = null
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val strings = rememberEventText()
    val kind = remember(event.ts, event.text, event.kind) {
        EventTaxonomy.kindOf(event)
    }
    val time = timeShort(event.ts)
    val timeColor = if (miuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    // Push-chain rows invert the hierarchy: the app's display name is the
    // title and the stage (接收/回执/成功/失败/无响应/通知已代发) reads as a
    // qualifier, so a column of delivery events scans by subject first. The
    // measured duration, the receiver's error code and the broadcast priority
    // all fold into that qualifier — they are the three things a delivery row
    // is read for.
    val pushStage = pushStageLabelRes(kind)
    val pushStageSuffix = pushStageSuffix(event, kind, arrivalMs)
    EventCard(
        first = first,
        last = last,
        // Under M3 the connected-group idiom is a stack of separate cards over
        // the 2dp seam ([GROUP_ROW_GAP], [SettingsGroup]'s own arrangement);
        // the Miuix look fuses a group into one flush card. The list used to
        // fuse rows under BOTH looks, so the M3 reader got one long slab with
        // no air between its entries — the entries now breathe the way the
        // status page's groups always have.
        modifier = if (!miuix && !last) {
            Modifier.padding(bottom = GROUP_ROW_GAP)
        } else {
            Modifier
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(severityColor(EventTaxonomy.severity(event, kind)))
            )
            Spacer(modifier = Modifier.width(10.dp))
            if (pushStage != null) {
                PushTitleLine(
                    appLabel = appLabel,
                    fallbackPackage = eventPackage(event).orEmpty(),
                    kind = kind,
                    stageSuffix = pushStageSuffix,
                    modifier = Modifier.weight(1f)
                )
            } else {
                val title = eventTitle(event, kind, uptimeSeconds, strings)
                if (miuix) {
                    MiuixText(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (miuix) {
                MiuixText(
                    text = time,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = timeColor
                )
            } else {
                // labelSmall is M3's 11sp role — the size this line always
                // wanted — so the scale is unchanged while the weight and the
                // 0.5sp tracking come from the type scale instead of being
                // absent. The monospace family is dropped with it: M3 has no
                // monospace role, and the font's own figures are tabular, so
                // stacked timestamps still line up.
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = timeColor
                )
            }
        }
    }
}

/**
 * The clauses a push row adds after its stage word, in reading order:
 * `，到达后 2.3 秒`, `，耗时 322 ms`, `，错误码 3`, `，高优先级`. Each part is
 * only there when the data carries it, so an absence never reads as a value.
 *
 * `到达后` is the end-to-end half — see [EventTaxonomy.pushArrivals]; the
 * broadcast's own `time=` only ever covered its last hop, which left "the push
 * took 8 seconds" with no number attached to the 8 seconds.
 */
internal fun pushStageSuffix(
    event: GcmEvent,
    kind: GcmEvent.EventKind,
    arrivalMs: Long?,
    strings: EventText
): String {
    val duration = if (kind == GcmEvent.EventKind.BroadcastCompleted) {
        GcmDumpParser.parseBroadcastCompleted(event.text)
    } else {
        null
    }
    val errorCode = if (kind == GcmEvent.EventKind.BroadcastFailed) {
        GcmDumpParser.parseBroadcastErrorCode(event.text)
    } else {
        null
    }
    val priority = if (pushStageLabelRes(kind) != null) {
        GcmDumpParser.parseBroadcastPriority(event.text)
    } else {
        null
    }
    return buildString {
        // The two measurements overlap: 到达后 starts at GMS's own `Received`,
        // so the broadcast's `time=` is only the last hop of it. Printing both
        // pushed the priority clause — the part a 完成 row is read for — off
        // the end of an 11 sp line (`普通优先级` became `普通…`), so the
        // superset wins and `耗时` appears only when the arrival is unknown,
        // e.g. a 完成 row whose `Received` has rolled out of the archive.
        val arrival = arrivalMs?.takeIf { it >= 0 }
        if (arrival != null) {
            append(arrivalClause(arrival, strings))
        }
        if (duration != null && arrival == null) {
            append(strings.format(R.string.records_push_duration, duration.durationMs))
        }
        if (errorCode != null) {
            append(strings.format(R.string.records_push_error_code, errorCode))
        }
        if (priority != null) {
            append(strings.get(priorityClauseRes(priority)))
        }
    }
}

/**
 * `，到达后 840 ms` under a second, `，到达后 2.3 秒` above it.
 *
 * Tenths come from integer arithmetic (`ms / 100`) rather than a decimal
 * format: `%.1f` would print `2,3` under a comma-decimal locale, and every
 * other number on this page is a plain integer.
 */
private fun arrivalClause(arrivalMs: Long, strings: EventText): String {
    if (arrivalMs < 1000) {
        return strings.format(R.string.records_push_arrival_ms, arrivalMs)
    }
    val tenths = arrivalMs / 100
    return strings.format(
        R.string.records_push_arrival_s,
        tenths / 10,
        tenths % 10
    )
}

@Composable
private fun pushStageSuffix(event: GcmEvent, kind: GcmEvent.EventKind, arrivalMs: Long?): String =
    pushStageSuffix(event, kind, arrivalMs, rememberEventText())

/** `priority=HIGH` → the clause GMS's own wording maps onto; unknown stays off. */
private fun priorityClauseRes(priority: String): Int = when (priority) {
    "HIGH" -> R.string.records_push_priority_high
    "NORMAL" -> R.string.records_push_priority_normal
    else -> R.string.records_push_priority_other
}

/**
 * The dot colour = how much the row deserves attention, not which stage it
 * belongs to. The stage is already the tab; the colour's only job is to answer
 * "do I need to look at this" while reading 全部. Four levels, three fixed
 * inks and the theme's own outline for the fourth so it follows the look.
 *
 * Error used to be the theme's `error` role, and that was the one level where
 * following the theme got it wrong: an 8 dp dot is pure signal, and M3's
 * dynamic error in the dark is tone 80 — a pale pink that reads as the
 * quietest ink on the page while marking the one row that wants attention. The
 * same event then looked like two different severities depending on the look,
 * because Miuix's own error stays saturated. A fixed red is now used by both
 * looks: it is chosen for an 8 dp dot on a light or dark page (~4:1 either
 * way), not for text, which is why the push stage's 11 sp error text keeps
 * reading the theme's role — text has a contrast floor the dot does not.
 */
private val SEVERITY_ERROR_INK = Color(0xFFE51C23)

@Composable
private fun severityColor(severity: EventSeverity): Color {
    val miuix = LocalUiStyle.current.isMiuixBased
    return when (severity) {
        EventSeverity.Normal -> Color(0xFF2E9E5B)
        EventSeverity.Watch -> Color(0xFFE8A33D)
        EventSeverity.Error -> SEVERITY_ERROR_INK
        EventSeverity.Unknown -> if (miuix) {
            MiuixTheme.colorScheme.outline
        } else {
            MaterialTheme.colorScheme.outline
        }
    }
}

private fun eventTitleRes(kind: GcmEvent.EventKind): Int = when (kind) {
    GcmEvent.EventKind.Connected -> R.string.records_event_connected
    GcmEvent.EventKind.Login -> R.string.records_event_login
    GcmEvent.EventKind.Heartbeat -> R.string.records_event_heartbeat
    GcmEvent.EventKind.Network -> R.string.records_event_network
    GcmEvent.EventKind.Reconnect -> R.string.records_event_reconnect
    GcmEvent.EventKind.Close -> R.string.records_event_close
    GcmEvent.EventKind.ServerClose -> R.string.records_event_close
    GcmEvent.EventKind.Doze -> R.string.records_event_doze
    GcmEvent.EventKind.IqStanza -> R.string.records_event_iq_stanza
    GcmEvent.EventKind.MessageReceived -> R.string.records_event_message_received
    GcmEvent.EventKind.MessageAcked -> R.string.records_event_message_acked
    GcmEvent.EventKind.BroadcastCompleted -> R.string.records_event_broadcast_completed
    GcmEvent.EventKind.BroadcastFailed -> R.string.records_event_broadcast_failed
    GcmEvent.EventKind.BroadcastNoResponse -> R.string.records_event_broadcast_no_response
    GcmEvent.EventKind.ProxiedNotification -> R.string.records_event_proxied
    GcmEvent.EventKind.BroadcastCancelled -> R.string.records_event_broadcast_cancelled
    GcmEvent.EventKind.GmsRestart -> R.string.records_event_restart
    GcmEvent.EventKind.SamplingGap -> R.string.records_event_sampling_gap_plain
    GcmEvent.EventKind.Transport -> R.string.records_event_transport
    GcmEvent.EventKind.Other -> R.string.records_event_other
}

/**
 * The close-code title gloss, one resource per official code: the Chinese
 * build reads the project's literal gloss, the English build reads GMS's own
 * `ERR_*` name. Null for codes outside the table — they keep the plain
 * 连接关闭 title. The glosses for 15/17/28/30/35 are literal readings only;
 * their deeper semantics are unverified (noted for the record).
 */
private fun closeGlossRes(code: Int): Int? = when (code) {
    1 -> R.string.records_close_gloss_1
    3 -> R.string.records_close_gloss_3
    4 -> R.string.records_close_gloss_4
    6 -> R.string.records_close_gloss_6
    10 -> R.string.records_close_gloss_10
    11 -> R.string.records_close_gloss_11
    14 -> R.string.records_close_gloss_14
    15 -> R.string.records_close_gloss_15
    16 -> R.string.records_close_gloss_16
    17 -> R.string.records_close_gloss_17
    18 -> R.string.records_close_gloss_18
    19 -> R.string.records_close_gloss_19
    20 -> R.string.records_close_gloss_20
    21 -> R.string.records_close_gloss_21
    22 -> R.string.records_close_gloss_22
    23 -> R.string.records_close_gloss_23
    24 -> R.string.records_close_gloss_24
    25 -> R.string.records_close_gloss_25
    26 -> R.string.records_close_gloss_26
    27 -> R.string.records_close_gloss_27
    28 -> R.string.records_close_gloss_28
    29 -> R.string.records_close_gloss_29
    30 -> R.string.records_close_gloss_30
    31 -> R.string.records_close_gloss_31
    32 -> R.string.records_close_gloss_32
    33 -> R.string.records_close_gloss_33
    34 -> R.string.records_close_gloss_34
    35 -> R.string.records_close_gloss_35
    36 -> R.string.records_close_gloss_36
    else -> null
}

/** The push chain's stage qualifier, or null when [kind] is not a push event. */
private fun pushStageLabelRes(kind: GcmEvent.EventKind): Int? = when (kind) {
    GcmEvent.EventKind.MessageReceived -> R.string.records_push_stage_received
    GcmEvent.EventKind.MessageAcked -> R.string.records_push_stage_acked
    GcmEvent.EventKind.BroadcastCompleted -> R.string.records_push_stage_completed
    GcmEvent.EventKind.BroadcastFailed -> R.string.records_push_stage_failed
    GcmEvent.EventKind.BroadcastNoResponse -> R.string.records_push_stage_no_response
    GcmEvent.EventKind.ProxiedNotification -> R.string.records_push_stage_proxied
    GcmEvent.EventKind.BroadcastCancelled -> R.string.records_push_stage_cancelled
    else -> null
}

/**
 * A push-chain row's title line: the app's display name leads and the stage
 * (接收/回执/完成/失败/无响应) follows in small secondary ink — the "who" is
 * the subject, the event kind reads as a qualifier. Anomalous stages (失败 /
 * 无响应) take the error ink so they survive a scan of the 异常 tab.
 *
 * **The name owns the line.** A row used to lay the two out as `weight` plus a
 * trailing text, which meant the qualifier took its natural width first and the
 * name wrapped into whatever was left: `Google Play 服务` came out as `Google` /
 * `Play 服务` — the subject of the row broken in half to make room for its own
 * adverb. [TitleAndQualifier] measures the name first instead, so the rule is
 * the one the eye expects: the name gets the whole width and stays on one line,
 * the qualifier sits after it when it still fits, and drops *below* the name
 * when it does not. Neither half may wrap internally — a qualifier squeezed
 * into the leftover column was the same bug wearing the other hat — so a name
 * longer than the row truncates rather than reflows, which is the only case
 * where anything is lost, and then only the tail of a display name the row
 * cannot show anyway.
 */
@Composable
private fun PushTitleLine(
    appLabel: String,
    fallbackPackage: String,
    kind: GcmEvent.EventKind,
    stageSuffix: String,
    modifier: Modifier = Modifier
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val name = appLabel.ifEmpty { fallbackPackage.ifEmpty { "—" } }
    val stageRes = pushStageLabelRes(kind) ?: return
    val anomalous = kind == GcmEvent.EventKind.BroadcastFailed ||
        kind == GcmEvent.EventKind.BroadcastNoResponse
    val stageColor = when {
        anomalous && miuix -> MiuixTheme.colorScheme.error
        anomalous -> MaterialTheme.colorScheme.error
        miuix -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stage = stringResource(stageRes) + stageSuffix
    TitleAndQualifier(
        modifier = modifier,
        title = {
            if (miuix) {
                MiuixText(
                    text = name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        qualifier = {
            if (miuix) {
                MiuixText(
                    text = stage,
                    fontSize = 11.sp,
                    color = stageColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                // One role, not a role plus an override: the qualifier used to
                // wear bodySmall's tracking and line height with an 11sp size
                // forced on top, which is neither style. labelSmall is the
                // 11sp role itself.
                Text(
                    text = stage,
                    color = stageColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

/**
 * A title and its qualifier on one line while both fit, the qualifier below the
 * title when they do not.
 *
 * A [Row] cannot express this: it measures the unweighted child first, so the
 * qualifier kept its width and the title got the remainder — the wrap that
 * started this. A [FlowRow] cannot either, and for a subtler reason: it
 * measures a later child against the space *left on the line*, and a text that
 * can be squeezed always fits that constraint, so it ellipsizes in the leftover
 * column instead of moving down.
 *
 * So both halves are measured against the whole line here, and the placement is
 * decided from those two numbers. The title is measured first and may use every
 * pixel; the qualifier joins it only if it still fits after it. Their own
 * single-line settings ([TextOverflow.Ellipsis], no soft wrap) keep either one
 * from reflowing into a second line of its own — a two-line title was the
 * original complaint, and a two-line qualifier in a sliver of a column would be
 * the same complaint again.
 *
 * The reported width is the whole allotted line, never the sum of the two
 * halves: the caller gives this a `weight`, and a narrower report would let the
 * row's clock slide away from the right edge.
 */
@Composable
private fun TitleAndQualifier(
    modifier: Modifier = Modifier,
    gap: Dp = 6.dp,
    lineGap: Dp = 2.dp,
    title: @Composable () -> Unit,
    qualifier: @Composable () -> Unit
) {
    // One content slot holding both halves, so the policy sees a flat list: the
    // multi-content overload would hand each half over as its own slot list.
    Layout(
        modifier = modifier,
        content = {
            title()
            qualifier()
        }
    ) { measurables, constraints ->
        val lineWidth = constraints.maxWidth
        val titlePlaceable = measurables[0].measure(Constraints(maxWidth = lineWidth))
        val qualifierPlaceable = measurables[1].measure(Constraints(maxWidth = lineWidth))
        val gapPx = gap.roundToPx()
        val lineGapPx = lineGap.roundToPx()
        val sharedLine = titlePlaceable.width + gapPx + qualifierPlaceable.width <= lineWidth
        val width = if (constraints.hasBoundedWidth) {
            lineWidth
        } else if (sharedLine) {
            titlePlaceable.width + gapPx + qualifierPlaceable.width
        } else {
            maxOf(titlePlaceable.width, qualifierPlaceable.width)
        }
        val height = if (sharedLine) {
            maxOf(titlePlaceable.height, qualifierPlaceable.height)
        } else {
            titlePlaceable.height + lineGapPx + qualifierPlaceable.height
        }
        layout(width, height) {
            if (sharedLine) {
                titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2)
                qualifierPlaceable.placeRelative(
                    titlePlaceable.width + gapPx,
                    (height - qualifierPlaceable.height) / 2
                )
            } else {
                titlePlaceable.placeRelative(0, 0)
                qualifierPlaceable.placeRelative(0, titlePlaceable.height + lineGapPx)
            }
        }
    }
}

/**
 * The row's whole visible content: one fully-Chinese title line that folds in
 * the payload a first read needs — heartbeat and login intervals, alarm and
 * reconnect delays, the backoff duration, a failed attempt's Chinese gloss,
 * handover targets and both networks of a takeover. Everything else (raw
 * codes, host names, message ids) stays in the tap-to-expand raw line — the
 * detail second line is gone by design. The mapping mirrors
 * [GcmDumpParser.classify]'s prefix dispatch; an unrecognised raw shape falls
 * back to the plain kind label (fail-open, like the parser), its text one
 * tap away.
 *
 * Folding style: one Chinese sentence, payload attached after a comma —
 * `收到服务端心跳，间隔 230000 ms`, `被新连接顶替，连接关闭`. No `·`
 * separators and no brackets anywhere: a second clause is always a comma
 * clause, and a value that cannot fold this way stays in the raw line.
 * English build reads the same folding with English base titles.
 */

/**
 * The two lookups a title needs, as an interface instead of the Compose
 * runtime.
 *
 * Titles are the part of this page that keeps being wrong (`GcmNetwork{…}`
 * reaching the screen, a bare `Cell` standing in for a handover), and until
 * now the only way to check one was to install a build and read a screenshot.
 * Making the lookup a parameter is what lets a JVM test call [eventTitle] and
 * assert which resource carried which argument. Production supplies it from
 * [rememberEventText]; tests supply their own table.
 */
internal interface EventText {
    fun get(id: Int): String
    fun format(id: Int, vararg args: Any): String
}

/**
 * The production [EventText]: the app's resources, re-resolved when the
 * configuration changes (locale, font scale), exactly like `stringResource`.
 */
@Composable
private fun rememberEventText(): EventText {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    return remember(resources, configuration) {
        object : EventText {
            override fun get(id: Int): String = resources.getString(id)
            override fun format(id: Int, vararg args: Any): String =
                resources.getString(id, *args)
        }
    }
}

internal fun eventTitle(
    event: GcmEvent,
    kind: GcmEvent.EventKind,
    uptimeSeconds: Long? = null,
    strings: EventText
): String {
    // These two locals are the seam. They shadow the Compose functions of the
    // same name on purpose: the body below is the one that shipped, unchanged,
    // so a refactor cannot quietly pick the wrong resource id along the way.
    fun stringResource(id: Int): String = strings.get(id)
    fun stringResource(id: Int, vararg args: Any): String = strings.format(id, *args)
    return when (kind) {
    GcmEvent.EventKind.Doze -> when {
        event.text.startsWith("Client Entering doze") ->
            stringResource(R.string.records_doze_entering)
        event.text.startsWith("Client Exiting doze") ->
            stringResource(R.string.records_doze_exiting)
        event.text.startsWith("Sending enter doze bit") ->
            stringResource(R.string.records_doze_bit_enter)
        event.text == "Force release of GOOGLE_C2DM lock" ->
            stringResource(R.string.records_doze_lock_release)
        event.text.startsWith("Force releasing GOOGLE_C2DM lock") -> {
            val delay = GcmDumpParser.parseLockReleaseDelay(event.text)
            if (delay != null) {
                stringResource(R.string.records_doze_lock_release_after, delay)
            } else {
                stringResource(R.string.records_doze_lock_release)
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Network -> {
        val target = GcmDumpParser.parseNetworkTarget(event.text)
        // Both network lines of one change are bound at parse time: a handover
        // line's own `was`, or the sibling line of a callback — so the row
        // never has to re-read the text to answer "came from where".
        val previous = event.previousNetwork
        val change = GcmDumpParser.classifyNetworkChange(target, previous)
        // A network that went away and a network that lost its link are the
        // same news to the reader; GMS just prints them on different lines.
        val down = GcmDumpParser.isNetworkGone(event.text) ||
            change == GcmDumpParser.NetworkChange.Dropped
        when {
            event.text.startsWith("Active network is now cellular, but already") ->
                stringResource(R.string.records_event_network_cellular_fallback)
            target == null -> stringResource(eventTitleRes(kind))
            // The identity leads: `Cell 100 网络已断开` says WHICH network in
            // one glance, and repeated rows still read as separate networks.
            down -> stringResource(
                R.string.records_event_network_dropped,
                networkName(target)
            )
            change == GcmDumpParser.NetworkChange.Restored -> stringResource(
                R.string.records_event_network_restored,
                networkName(target)
            )
            // Two networks of one transport are told apart by the netId alone:
            // `Cell 网络已从 100 切换到 107` says "the mobile data moved to
            // another network" in the shortest form that stays true — dropping
            // the numbers would read as no change at all.
            change == GcmDumpParser.NetworkChange.Handover &&
                previous != null &&
                previous.transport == target.transport &&
                previous.netId != null && target.netId != null ->
                stringResource(
                    R.string.records_event_network_switched_same,
                    target.transport,
                    previous.netId,
                    target.netId
                ) + downSuffix(target, strings)
            change == GcmDumpParser.NetworkChange.Handover && previous != null ->
                stringResource(
                    R.string.records_event_network_switched,
                    networkName(previous),
                    networkName(target)
                ) + downSuffix(target, strings)
            // A shape that names only one end (`onGcmNetworkChanged`, or a
            // handover with no paired sibling) has nothing to compare with —
            // the row states where the client is and stops there.
            event.text.startsWith("Active network is now ") && !target.isDown ->
                stringResource(R.string.records_event_network_now, networkName(target))
            else -> stringResource(
                R.string.records_event_network_switched_to,
                networkName(target)
            ) + downSuffix(target, strings)
        }
    }
    GcmEvent.EventKind.Heartbeat -> when {
        // Routine keepalive traffic carries its conclusion only. The
        // negotiated interval is a link parameter, not something a reader can
        // act on — it stays in the raw line, one tap away.
        event.text.startsWith("Received Server HB") ->
            stringResource(R.string.records_hb_server_received)
        event.text.startsWith("Sent Server HB Ack") ->
            stringResource(R.string.records_hb_server_ack)
        event.text.startsWith("Sent Client HB") ->
            stringResource(R.string.records_hb_client_sent)
        event.text.startsWith("Received Client HB Ack") ->
            stringResource(R.string.records_hb_client_ack)
        // This line is the watchdog *firing*, not the alarm being armed: the
        // number is `now - scheduled trigger time`, i.e. how far off schedule
        // the delivery was. Positive means the system delayed it (doze
        // batching), negative means it woke before its deadline.
        event.text.startsWith("Heartbeat alarm delay") -> {
            val base = stringResource(R.string.records_hb_alarm_fired)
            when (val skew = GcmDumpParser.parseHeartbeatAlarmDelay(event.text)) {
                null -> base
                else -> if (skew >= 0) {
                    base + stringResource(R.string.records_hb_alarm_late_by, skew)
                } else {
                    base + stringResource(R.string.records_hb_alarm_early_by, -skew)
                }
            }
        }
        event.text.startsWith("Heartbeat alarm fired early") ->
            stringResource(R.string.records_hb_alarm_early)
        event.text.startsWith("Alarm ") -> {
            val late = GcmDumpParser.parseAlarmLate(event.text)
            if (late != null) {
                stringResource(R.string.records_hb_alarm_late, late)
            } else {
                stringResource(eventTitleRes(kind))
            }
        }
        event.text.startsWith("Heartbeat timeout, GCM connection reset") ->
            stringResource(R.string.records_hb_timeout)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Close -> {
        // Every code in GMS's official table gets a title qualifier — the
        // Chinese build reads the project gloss, the English build reads the
        // official `ERR_*` name itself. A code outside the table reads
        // 未知关闭原因; a raw shape that parses to no code at all keeps the
        // plain title.
        val code = GcmDumpParser.parseClose(event.text)?.code
        val glossRes = code?.let(::closeGlossRes)
        // An orderly ending (FIN, manual, replaced) is a whole sentence on its
        // own — appending 连接关闭 to 连接正常结束 only repeats itself. Every
        // other code keeps the outcome clause.
        val orderly = code != null && EventTaxonomy.severity(event, kind) == EventSeverity.Normal
        // How old the connection was when it ended. The reason alone cannot
        // tell a flapping link from a session that lived for an hour; the two
        // share close codes. Absent for a close whose `Connected` start has
        // rolled out of the archive — the row then says nothing rather than
        // guessing.
        val age = uptimeSeconds?.takeIf { it > 0 }?.let { secondsText(it.toInt(), strings) }
        val ageClause = if (age != null) {
            stringResource(R.string.records_close_uptime, age)
        } else {
            ""
        }
        val base = when {
            glossRes != null && orderly -> stringResource(glossRes)
            glossRes != null ->
                stringResource(R.string.records_close_with, stringResource(glossRes))
            code != null ->
                stringResource(
                    R.string.records_close_with,
                    stringResource(R.string.records_close_gloss_unknown)
                )
            else -> stringResource(R.string.records_event_close)
        }
        base + ageClause
    }
    GcmEvent.EventKind.ServerClose -> when {
        event.text == "Received Close" -> stringResource(R.string.records_server_close_received)
        event.text == "Disconnected" -> stringResource(R.string.records_event_disconnected)
        event.text.startsWith("Disconnect since no networks") ->
            stringResource(R.string.records_disconnect_no_network)
        event.text.startsWith("Disconnect since GCM is no longer enabled") ->
            stringResource(R.string.records_disconnect_disabled)
        event.text == "Sent Close" -> stringResource(R.string.records_server_close_sent)
        event.text.startsWith("Closing because of a remote restart") ->
            stringResource(R.string.records_close_remote_restart)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Reconnect -> when {
        // The failed attempt's Chinese gloss (same table as the close titles)
        // rides the title; a code outside the table keeps the plain phrase.
        event.text.startsWith("Failed connection err") -> {
            val gloss = GcmDumpParser.parseFailedConnectionCode(event.text)
                ?.let(::closeGlossRes)
            if (gloss != null) {
                stringResource(R.string.records_event_failed_connection_with,
                    stringResource(gloss))
            } else {
                stringResource(R.string.records_event_failed_connection)
            }
        }
        event.text.startsWith("Failed to connect to") ->
            stringResource(R.string.records_event_host_fallback)
        event.text.startsWith("Skipping connect attempt since the network is suspended") ->
            stringResource(R.string.records_event_connect_skipped_suspended)
        event.text.startsWith("Skipping connect attempt since there is no active network") ->
            stringResource(R.string.records_event_connect_skipped_no_network)
        event.text.startsWith("No addresses for host") ->
            stringResource(R.string.records_event_no_addresses)
        event.text.startsWith("Starting parallel") -> {
            val pair = GcmDumpParser.parseParallelSwitch(event.text)
            if (pair != null) {
                stringResource(
                    R.string.records_event_parallel_with, pair.first, pair.second
                )
            } else {
                stringResource(R.string.records_event_parallel_takeover)
            }
        }
        event.text.startsWith("Connecting using") -> {
            val target = GcmDumpParser.parseConnectingUsing(event.text)
            when {
                target == null -> stringResource(eventTitleRes(kind))
                GcmDumpParser.parseConnectingFallbackPort(event.text) ->
                    stringResource(R.string.records_event_connecting_fallback, target)
                else -> stringResource(R.string.records_event_connecting, target)
            }
        }
        event.text.startsWith("Global backoff") -> {
            val duration = GcmDumpParser.parseGlobalBackoff(event.text)
            if (duration != null) {
                stringResource(R.string.records_global_backoff_event) +
                    stringResource(R.string.records_join_raw, duration)
            } else {
                stringResource(R.string.records_global_backoff_event)
            }
        }
        event.text.startsWith("Reconnect alarm") -> {
            val base = stringResource(R.string.records_event_reconnect_alarm_scheduled)
            when (val delay = GcmDumpParser.parseReconnectAlarmDelay(event.text)) {
                null -> base
                else -> if (delay >= 0) {
                    base + stringResource(R.string.records_reconnect_delay, delay)
                } else {
                    base + stringResource(R.string.records_delay_overdue, -delay)
                }
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.IqStanza -> when {
        event.text.startsWith("Sent IqStanza") ->
            stringResource(R.string.records_iq_stanza_sent)
        event.text.startsWith("Received IqStanza") ->
            stringResource(R.string.records_iq_stanza_received)
        // `Sent <stanza>` for a stanza this build does not name: the token
        // stays in the raw line rather than becoming English noise in a title.
        event.text.startsWith("Sent ") ->
            stringResource(R.string.records_iq_stanza_sent_untyped)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Login -> when {
        event.text.startsWith("Sent LoginRequest") ->
            stringResource(R.string.records_event_login)
        event.text.startsWith("Login failed on server") ->
            stringResource(R.string.records_login_failed_server)
        event.text.startsWith("Missing Android ID or token") ->
            stringResource(R.string.records_login_missing_credentials)
        event.text.startsWith("Invalid appId") ->
            stringResource(R.string.records_login_invalid_app_id)
        event.text.startsWith("Got new GCM ID/token") ->
            stringResource(R.string.records_login_new_token)
        event.text.startsWith("Sending IID SYNC") ->
            stringResource(R.string.records_login_iid_sync)
        event.text.startsWith("Sending IID ") ->
            stringResource(R.string.records_login_iid_broadcast)
        event.text.startsWith("Received message before LoginResponse") ->
            stringResource(R.string.records_login_message_before_response)
        // `Login error <code> <detail>`: the two payloads stay in the raw line.
        else -> stringResource(R.string.records_event_login_failed)
    }

    // Writer-thread and read faults: GMS logged them on the event ring, so the
    // page must name them instead of filing them under 其他.
    GcmEvent.EventKind.Transport -> when {
        event.text.startsWith("IOException in writerThread") ->
            stringResource(R.string.records_transport_writer_io)
        event.text.startsWith("IOException while handling message") ->
            stringResource(R.string.records_transport_handle_io)
        event.text.startsWith("Unexpected error in writerThread") ->
            stringResource(R.string.records_transport_write_error)
        event.text.startsWith("Read took too long") -> {
            val detail = GcmDumpParser.parseReadTooLong(event.text)
            if (detail != null) {
                stringResource(R.string.records_transport_read_slow, detail.first, detail.second)
            } else {
                stringResource(eventTitleRes(kind))
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    // The store's overflow marker. The seconds it covers are the only useful
    // part: "the page is missing this much of the timeline" is the reading.
    GcmEvent.EventKind.SamplingGap -> {
        val seconds = GcmDumpParser.parseSamplingGapSeconds(event.text)
        if (seconds != null && seconds > 0) {
            stringResource(R.string.records_event_sampling_gap, secondsText(seconds.toInt(), strings))
        } else {
            stringResource(R.string.records_event_sampling_gap_plain)
        }
    }
    else -> stringResource(eventTitleRes(kind))
    }
}

/** `，但已断开` for a title that landed on a network the dump marks as gone. */
private fun downSuffix(ref: GcmDumpParser.NetworkRef, strings: EventText): String =
    if (ref.isDown) strings.get(R.string.records_network_down_suffix) else ""

/**
 * A network as a row writes it: transport and netId (`Cell 103`) — the pair
 * the dump's `GcmNetwork{…}` object carries.
 *
 * The netId is not decoration. Without it every handover between two networks
 * of the same transport renders as `切换为 Cell，原为 Cell`, which says nothing
 * at all — while "mobile data came back on a different network" and "the same
 * network object came back" are two very different stories (the netId is
 * monotonic within a boot and never reused, so a new number means a new
 * network object: a cell-tower handover while riding a train). See
 * FCM_HOOK_TECH_DOC.md §5.7.2 on `GcmNetwork{N …}`.
 *
 * The dump's `DISCONNECTED` tail is not part of the name: the row's verb says
 * it (`… 网络已断开`), so repeating it in brackets only lengthened the title.
 * A space, not `·`: one glyph of punctuation per row is a glyph not spent on
 * the numbers.
 */
private fun networkName(ref: GcmDumpParser.NetworkRef): String =
    if (ref.netId == null) ref.transport else ref.transport + " " + ref.netId

/** The package an event names, for the app-label cache; null when it names none. */
private fun eventPackage(event: GcmEvent): String? =
    GcmDumpParser.parseMessageReceived(event.text)?.packageName
        ?: GcmDumpParser.parseMessageAcked(event.text)?.packageName
        ?: GcmDumpParser.parseBroadcastCompleted(event.text)?.packageName
        ?: GcmDumpParser.parseProxiedTarget(event.text)
        ?: GcmDumpParser.parseCancelledTarget(event.text)
        ?: GcmDumpParser.parseBroadcastTarget(event.text)

/** One two-line row — the same shape as the module tab's info rows. */
@Composable
private fun RecordsRow(label: String, value: String, first: Boolean, last: Boolean) {
    // No click: these rows read a value out, they do not do anything. The
    // no-op click that used to sit here (with the haptic muted) bought the
    // ripple the reader asked for at the time, but in M3 terms a state layer
    // *means* "this activates something" — so it also put a click action on
    // every row's semantics and had a screen reader announce a config line as
    // an activatable control. Press feedback now belongs only to rows that
    // actually navigate.
    GroupRow(first = first, last = last, onClick = null) {
        Column {
            if (LocalUiStyle.current.isMiuixBased) {
                MiuixText(
                    text = label,
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface
                )
                MiuixText(
                    text = value,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            } else {
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge
                )
                // Same pairing as [PlainInfoRow]: the list token's supporting
                // size, and no extra gap — the two line heights alone make the
                // 72dp two-line row.
                Text(
                    text = value,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** One day's run of events, newest first within the day. */
private class EventDay(
    val year: Int,
    val dayOfYear: Int,
    val firstTs: Long
) {
    val events = ArrayList<GcmEvent>()
}

/**
 * Events arrive newest first, so a single pass is enough: a new day starts
 * whenever the calendar day changes. [EventDay.firstTs] supplies the header's
 * date.
 */
private fun groupByDay(events: List<GcmEvent>): List<EventDay> {
    val days = ArrayList<EventDay>()
    var current: EventDay? = null
    for (event in events) {
        val calendar = Calendar.getInstance().apply { timeInMillis = event.ts }
        val year = calendar.get(Calendar.YEAR)
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val day = current
        if (day == null || day.year != year || day.dayOfYear != dayOfYear) {
            val created = EventDay(year, dayOfYear, event.ts)
            created.events.add(event)
            days += created
            current = created
        } else {
            day.events.add(event)
        }
    }
    return days
}

/** 「今天」/「昨天」by calendar day, `MM-dd` otherwise. */
private fun dayLabel(ts: Long, today: String, yesterday: String): String {
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    if (sameDay(now, then)) return today
    val previous = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(previous, then)) return yesterday
    return SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(ts))
}

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

/** `HH:mm:ss`, today or not — the day header carries the date and the raw
 * line a tap reveals carries the milliseconds. */
private fun timeShort(ts: Long): String {
    if (ts == 0L) return "—"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
}


/** `HH:mm:ss` today, `MM-dd HH:mm:ss` otherwise. */
private fun timeOf(ts: Long): String {
    if (ts == 0L) return "—"
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "HH:mm:ss" else "MM-dd HH:mm:ss"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))
}

/** How many names a status row spells out before it says 等 and stops. */
private const val INLINE_NAMES = 3

/** `Cell` / `WiFi` when the dump names that transport, `type N` when it does not. */
private fun typeLabel(snapshot: GcmSnapshot, type: Int): String =
    snapshot.networkTypeNames[type] ?: "type $type"

/**
 * The `Fallback mode:` enum as the page's own words.
 *
 * GMS prints the enum name — `FALLBACK_NONE` in older builds, lowercased on
 * newer ones — so the lookup folds case. The set is closed and small; a value
 * outside it is shown verbatim, because inventing a translation for an unknown
 * mode would be worse than the raw token.
 */
@Composable
private fun fallbackModeText(mode: String): String = when (mode.uppercase(Locale.ROOT)) {
    "FALLBACK_NONE" -> stringResource(R.string.records_fallback_none)
    "FALLBACK_NONE_DISALLOW_VPN_BYPASS" -> stringResource(R.string.records_fallback_none_vpn)
    "FALLBACK_CELLULAR" -> stringResource(R.string.records_fallback_cellular)
    "FALLBACK_CONSTRAINED" -> stringResource(R.string.records_fallback_constrained)
    "FALLBACK_RESTRICTED_SATELLITE" -> stringResource(R.string.records_fallback_satellite)
    // The sixth and last member of GMS's enum (`Lhzln`), which the table was
    // missing: the seven `FALLBACK_*` this enum can print are exactly the ones
    // below plus this one. Anything else reaching `else` is a token this build
    // has never seen, not a translation gap.
    "FALLBACK_ALTERNATIVE_HOSTPORT" -> stringResource(R.string.records_fallback_hostport)
    "FALLBACK_MODE_UNKNOWN" -> stringResource(R.string.records_fallback_unknown)
    else -> mode
}

/** A whole number of seconds as a duration a row can read. */
internal fun secondsText(seconds: Int, strings: EventText): String {
    val minutes = seconds / 60
    return when {
        minutes < 1 -> strings.format(R.string.records_seconds, seconds.toString())
        minutes < 60 -> strings.format(R.string.records_minutes, minutes, seconds % 60)
        else -> strings.format(R.string.records_hours, minutes / 60, minutes % 60)
    }
}

@Composable
private fun secondsText(seconds: Int): String = secondsText(seconds, rememberEventText())

/**
 * `java.time.Duration.toString()` — `PT12S`, `PT4.026S`, `PT1M30S` — as the
 * same kind of sentence the rest of the page uses. Text that will not parse is
 * shown raw: GMS's own syntax beats a blank row.
 */
@Composable
private fun durationText(raw: String): String {
    val millis = try {
        java.time.Duration.parse(raw).toMillis()
    } catch (_: Throwable) {
        return raw
    }
    val seconds = millis / 1000.0
    if (seconds >= 60) return secondsText((millis / 1000).toInt())
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val text = if (seconds % 1.0 == 0.0) {
        seconds.toInt().toString()
    } else {
        String.format(locale, "%.2f", seconds)
    }
    return stringResource(R.string.records_seconds, text)
}

/** An affinity score, two decimals — the dump's own precision, not more. */
private fun scoreText(score: Double): String =
    String.format(Locale.getDefault(), "%.2f", score)

/**
 * `3 个，a，b，c 等` — a count with the names that make it useful, capped so the
 * row stays a row. For a list whose *tail* is the point (the client queue) use
 * [countList] instead; this one is for rankings, where the head is the answer.
 */
@Composable
private fun countWithNames(names: List<String>): String {
    val separator = stringResource(R.string.records_list_separator)
    val shown = names.take(INLINE_NAMES)
    val head = stringResource(R.string.records_count, names.size) + separator +
        shown.joinToString(separator)
    return if (names.size > shown.size) head + stringResource(R.string.records_more) else head
}

/** `3 个，a，b，c` — every name, no cap: the value wraps instead of truncating. */
@Composable
private fun countList(names: List<String>): String {
    val separator = stringResource(R.string.records_list_separator)
    return stringResource(R.string.records_count, names.size) + separator +
        names.joinToString(separator)
}

/**
 * A close code as the page's own words: the official gloss when the table has
 * one, the bare number when it does not. Same table the event titles read.
 */
@Composable
private fun closeText(code: Int): String {
    val gloss = closeGlossRes(code)
    return if (gloss != null) {
        stringResource(gloss)
    } else {
        stringResource(R.string.records_close_code, code)
    }
}

/**
 * The one-line status inside the 状态 tab: what the last read found and when.
 * A snapshot older than two minutes reads as 已过期 — the poll stopped, or the
 * last read failed, and the numbers below are from before that.
 */
@Composable
private fun RecordsStatusLine(
    loading: Boolean,
    fetchedAt: Long,
    stale: Boolean,
    problemRes: Int?
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val text = when {
        loading -> stringResource(R.string.records_loading)
        problemRes != null -> stringResource(problemRes)
        fetchedAt == 0L -> stringResource(R.string.records_never)
        stale -> stringResource(
            R.string.records_updated_stale,
            stringResource(R.string.records_updated_at, timeOf(fetchedAt))
        )
        else -> stringResource(R.string.records_updated_at, timeOf(fetchedAt))
    }
    val color = if (problemRes != null) {
        MaterialTheme.colorScheme.error
    } else if (miuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            // Align with the section titles on both looks: Miuix SmallTitle
            // starts 16dp inside the 12dp page inset = 28dp total.
            .padding(
                start = if (miuix) 16.dp else 0.dp,
                top = 8.dp,
                end = if (miuix) 16.dp else 0.dp,
                bottom = 4.dp
            ),
        color = color,
        // The Miuix look reads the library's own fine print — footnote1's
        // 13sp, the scale's caption step — not an M3 style from the other
        // design system.
        //
        // The Material branch reads bodyMedium: this line reports the same
        // thing a row's second line reports (what was read, when), so it sits
        // on the same grade as every row summary in the app rather than a
        // smaller one. bodySmall now has no consumer here.
        style = if (miuix) {
            TextStyle(fontSize = MiuixTheme.textStyles.footnote1.fontSize)
        } else {
            MaterialTheme.typography.bodyMedium
        }
    )
}

private const val TAG = "HyperGreeze"
private const val POLL_INTERVAL_MS = 60_000L

/**
 * 一次下拉最短站多久。读一份 dump 常常几十毫秒就回来，指示器一闪而过会被读成
 * "闪了一下"而不是"刷好了" —— 所以刷新的档位至少撑这么久，短的补长，长的照旧。
 * 420ms 是一次 complete beat：滑出（弹簧到位）+ 一个形变节拍（650ms 周期的大半），
 * 收手回弹之前眼睛能确认它确实转过。
 */
private const val MIN_REFRESH_VISIBLE_MS = 420L

/** The window the status page's one-sentence verdict counts closes in. */
private const val VERDICT_WINDOW_MS = 60L * 60 * 1000

/** Bottom padding below the pinned tab strip, matching MIUIX `IconPage`'s `12.dp`. */
private val STRIP_BREATH = 12.dp

/** Gap between the primary 状态/事件 strip and the pinned six-category strip. */
private val STRIP_GAP = 8.dp

/** Logcat tag for the event list's scroll diagnostics. */
private const val SCROLL_LOG = "RecordsScroll"

/**
 * How far a page's list has to travel before the bar's glass is at full
 * strength — the ramp this page hands [PageScaffold.barScrollProgress] for the
 * pane's frost and the reveal. The title's own collapse is the nested scroll's
 * business, never this number's.
 *
 * The bar's collapse eats the first ~44dp of every upward gesture
 * (exitUntilCollapsed pre-scroll) before the list itself moves, so this ramp
 * runs over the list's own travel, one beat behind the title it sits under —
 * the page reading cannot see the consumed stretch, and that is the price of a
 * frost that belongs to the tab on screen rather than to whichever tab scrolled
 * last.
 */
private val GLASS_RAMP = 48.dp

/** One poll's result, mapped to a string resource by the caller. */
private sealed interface Outcome {
    data class Ok(val archive: RecordsStore.Archive) : Outcome

    /** A dump came back but did not parse (GMS renamed its layout). */
    data object Unparsable : Outcome

    /** The module did not answer the query. */
    data object NoModule : Outcome
}

/**
 * One read: the module's hook, the only source. There is no root path — the
 * module being active is the very thing this app exists for.
 */
private suspend fun read(context: android.content.Context): Outcome {
    when (val hook = RecordsQuery.query(context)) {
        is RecordsQuery.Result.Success -> {
            val dump = GcmDumpParser.parse(hook.dump)
            if (dump != null) {
                // The hook side's install line rides the same query; a module
                // build that predates it answers null and the archive keeps
                // whatever it already had. Same for the standby buckets.
                return Outcome.Ok(
                    RecordsStore.capture(
                        context, dump, hook.summary, hook.standbyBuckets
                    ).archive
                )
            }
            Log.w(TAG, "Records: the hook's GCM dump did not parse")
            return Outcome.Unparsable
        }
        is RecordsQuery.Result.Failed ->
            Log.w(TAG, "Records: the hook could not read GCM's dump: ${hook.reason}")
        RecordsQuery.Result.Unavailable -> Unit
    }
    return Outcome.NoModule
}
