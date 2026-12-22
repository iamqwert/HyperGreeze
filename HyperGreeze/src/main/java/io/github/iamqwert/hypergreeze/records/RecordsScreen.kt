@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    // The tooltip wrapper's default position is an experimental M3 type.
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    // The Material look's pull indicator is the official M3 Expressive
    // LoadingIndicator.
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.FcmAppScan
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyLarge
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyMedium
import io.github.iamqwert.hypergreeze.ui.AppDialog
import io.github.iamqwert.hypergreeze.ui.GroupRow
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.MiuixScrollBar
import io.github.iamqwert.hypergreeze.ui.LongPressTooltip
import io.github.iamqwert.hypergreeze.ui.NavCard
import io.github.iamqwert.hypergreeze.ui.PageScaffold
import io.github.iamqwert.hypergreeze.ui.SectionTitle
import io.github.iamqwert.hypergreeze.ui.SectionTitleText
import io.github.iamqwert.hypergreeze.ui.SettingsGroup
import io.github.iamqwert.hypergreeze.ui.isMiuixBlurActive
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
fun RecordsScreen(
    /** True while this tab is the one on screen; polling is gated on it. */
    active: Boolean,
    /** True while the module is bound to the framework in this process. */
    moduleActive: Boolean,
    /** The inactive card's tap target — the module status tab. */
    onOpenStatus: () -> Unit,
    /**
     * The framework's version, the same string the 状态 page lists. Only the
     * export uses it: a report that omits it cannot be matched against the API
     * differences of the framework the module depends on.
     */
    managerVersion: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Tabs dispose this page while their scroll states come back through
    // rememberSaveable. Starting the page on an empty archive would make the
    // first frame measure a much shorter list, clamping those restored
    // offsets to zero before the disk read lands — so keep the last archive
    // for the first composition after a tab switch.
    var archive by remember {
        mutableStateOf(
            cachedArchive ?: RecordsStore.Archive(
                snapshot = null,
                fetchedAt = 0L,
                events = emptyList()
            )
        )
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
    val onExport: () -> Unit = {
        exportText = diagnosticsReport(
            archive = archive,
            versionName = versionName,
            exportedAt = System.currentTimeMillis(),
            env = env
        )
        createDoc.launch(exportFileName())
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
        archive = withContext(Dispatchers.IO) {
            recordsReadMutex.withLock { RecordsStore.load(context) }
        }.also { cachedArchive = it }
        problem = null
        if (noSource) {
            loading = false
            refreshing = false
            return@LaunchedEffect
        }
        loading = true
        while (isActive) {
            when (val outcome = withContext(Dispatchers.IO) {
                recordsReadMutex.withLock { read(context) }
            }) {
                is Outcome.Ok -> {
                    archive = outcome.archive
                    cachedArchive = outcome.archive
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
                    onClick = onExport
                )
            } else {
                // Material keeps the same long-press tooltip as other bar icons.
                LongPressTooltip(label = stringResource(R.string.records_export)) {
                    IconButton(
                        onClick = onExport,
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
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                        maxDistance = PULL_INDICATOR_MAX_DISTANCE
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

/** One category's scrollable body: a [LazyColumn] (a plain Column blocked for ~1s per switch). */
@Composable
internal fun EventsContent(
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
internal fun StatusTab(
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
                    style = emphasizedBodyLarge()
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
            emphasizedBodyMedium()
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

/** Last archive shown in this process; see the initializer in [RecordsScreen]. */
private var cachedArchive: RecordsStore.Archive? = null

/** Serialises overlapping reads when a pull-to-refresh restarts the poll coroutine. */
private val recordsReadMutex = Mutex()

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

@Preview(name = "Records — light", showBackground = true)
@Preview(
    name = "Records — dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun RecordsScreenPreview() {
    HyperGreezeTheme {
        Surface {
            RecordsScreen(
                active = false,
                moduleActive = false,
                onOpenStatus = {}
            )
        }
    }
}
