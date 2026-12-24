@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import android.content.res.Configuration
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.ui.AppDialog
import io.github.iamqwert.hypergreeze.ui.GroupRow
import io.github.iamqwert.hypergreeze.ui.LongPressTooltip
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.MiuixScrollBar
import io.github.iamqwert.hypergreeze.ui.NavCard
import io.github.iamqwert.hypergreeze.ui.PageScaffold
import io.github.iamqwert.hypergreeze.ui.SectionTitle
import io.github.iamqwert.hypergreeze.ui.SectionTitleText
import io.github.iamqwert.hypergreeze.ui.SettingsGroup
import io.github.iamqwert.hypergreeze.ui.TopBarIconButton
import io.github.iamqwert.hypergreeze.ui.androidVersion
import io.github.iamqwert.hypergreeze.ui.deviceName
import io.github.iamqwert.hypergreeze.ui.listScrollEndHaptic
import io.github.iamqwert.hypergreeze.ui.osVersion
import io.github.iamqwert.hypergreeze.ui.pageHorizontalInset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Single-page records dashboard (no top-level dual tabs):
 * L1 Link Health Hero -> L2 Bento Stats & 24h Pulse -> L3 Curated Activity Feed
 * -> L4 Expert Parameters entry, backed by three strictly read-only detail pages.
 */
@Composable
fun RecordsScreen(
    /** True while this tab is the one on screen; polling is gated on it. */
    active: Boolean,
    /** True while the module is bound to the framework in this process. */
    moduleActive: Boolean,
    /** The inactive card's tap target — the module status tab. */
    onOpenStatus: () -> Unit,
    /** Opens the read-only module guard breakdown detail screen. */
    onOpenGuardStats: () -> Unit = {},
    /** Opens the read-only push profile & app health detail screen. */
    onOpenPushHealth: () -> Unit = {},
    /** Opens the full categorized event timeline screen. */
    onOpenAllEvents: () -> Unit = {},
    /** Opens the complete raw FCM parameters screen. */
    onOpenDetails: () -> Unit = {},
    /** Framework version string included in diagnostic report exports. */
    managerVersion: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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
    var feedFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var exportText by remember { mutableStateOf("") }
    var exportProblem by remember { mutableStateOf(false) }

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    val env = remember(managerVersion) {
        DiagnosticsEnv(
            device = deviceName(),
            osVersion = osVersion(),
            androidVersion = androidVersion(),
            managerVersion = managerVersion
        )
    }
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

    val feedFilter = FeedFilter.entries[feedFilterIndex.coerceIn(FeedFilter.entries.indices)]
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val glassRampPx = with(LocalDensity.current) { GLASS_RAMP.toPx() }
    var scrollGlass by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(listState, glassRampPx) {
        snapshotFlow {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            when {
                first == null -> 0
                first.index > 0 -> Int.MAX_VALUE
                else -> (-first.offset).coerceAtLeast(0)
            }
        }.collect { px ->
            scrollGlass = (px / glassRampPx).coerceIn(0f, 1f)
        }
    }

    val noSource = !moduleActive
    var refreshing by remember { mutableStateOf(false) }
    var pulledAt by remember { mutableLongStateOf(0L) }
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
        }.also {
            cachedArchive = it
            RecordsSessionCache.latestArchive = it
        }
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
                    RecordsSessionCache.latestArchive = outcome.archive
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
            val stand = MIN_REFRESH_VISIBLE_MS - (SystemClock.uptimeMillis() - pulledAt)
            if (stand > 0) delay(stand)
            refreshing = false
            delay(POLL_INTERVAL_MS)
        }
    }

    val inset = pageHorizontalInset()
    val miuix = LocalUiStyle.current.isMiuixBased

    val verdict = remember(archive) { RecordsAnalytics.evaluateLinkHealth(archive) }
    val pulseSlots = remember(archive) { RecordsAnalytics.build24hPulse(archive) }
    val pushStats = remember(archive.events) { RecordsAnalytics.buildPushStats(archive.events) }
    val curatedFeed = remember(archive.events, feedFilter) {
        RecordsAnalytics.buildCuratedFeed(archive.events, feedFilter, limit = HOME_FEED_LIMIT)
    }
    val uptimes = remember(archive.events) { EventTaxonomy.connectionUptimes(archive.events) }
    val arrivals = remember(archive.events) { EventTaxonomy.pushArrivals(archive.events) }
    val verdictDetail = connectionVerdictDetail(archive)
    val appLabels = remember(archive.events, pushStats) {
        val pm = context.packageManager
        (archive.events.mapNotNull(::eventPackage) + pushStats.map { it.packageName })
            .distinct()
            .associateWith { pkg ->
                runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
            }
    }

    PageScaffold(
        titleRes = R.string.nav_records,
        onBack = {},
        showBack = false,
        modifier = modifier,
        actions = {
            if (miuix) {
                TopBarIconButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Share),
                    description = stringResource(R.string.records_export),
                    onClick = onExport
                )
            } else {
                LongPressTooltip(label = stringResource(R.string.records_export)) {
                    IconButton(
                        onClick = onExport,
                        shapes = IconButtonDefaults.shapes()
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
        barScrollProgress = { scrollGlass }
    ) { innerPadding ->
        val topPad = innerPadding.calculateTopPadding()
        val bottomPad = innerPadding.calculateBottomPadding()
        val gap = if (miuix) MiuixMetrics.PageGap else 12.dp
        val expertSubtitle = remember(archive.snapshot) {
            val snap = archive.snapshot
            if (snap == null) {
                null
            } else {
                buildList {
                    if (snap.endpoint.isNotEmpty()) add(snap.endpoint.substringBefore(':'))
                    if (snap.pid > 0) add("PID ${snap.pid}")
                }.joinToString(" · ").takeIf { it.isNotEmpty() }
            }
        }

        val feedBody: @Composable (Dp) -> Unit = { contentTop ->
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .listScrollEndHaptic(),
                    contentPadding = PaddingValues(
                        start = inset,
                        top = contentTop + 4.dp,
                        end = inset,
                        bottom = bottomPad + 16.dp
                    )
                ) {
                    if (noSource) {
                        item(key = "locked") {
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
                            Spacer(modifier = Modifier.height(gap))
                        }
                    }

                    // L1: Intuitive Link Health Hero
                    item(key = "hero") {
                        LinkHealthHeroCard(
                            verdict = verdict,
                            verdictDetail = verdictDetail,
                            fetchedAt = archive.fetchedAt,
                            stale = archive.isStale(System.currentTimeMillis()),
                            loading = loading,
                            problemRes = problem
                        )
                        Spacer(modifier = Modifier.height(gap))
                    }

                    // L2: Bento Stats & 24h Stability Pulse
                    item(key = "bento") {
                        RecordsBentoGrid(
                            guardStats = archive.guardStats,
                            pushStats = pushStats,
                            appLabels = appLabels,
                            onOpenGuardDetails = onOpenGuardStats,
                            onOpenPushHealth = onOpenPushHealth
                        )
                        Spacer(modifier = Modifier.height(gap))
                    }

                    item(key = "pulse") {
                        StabilityPulseCard(slots = pulseSlots)
                    }

                    // L3: Curated Activity Feed
                    item(key = "feed_header") {
                        SectionTitle(R.string.records_feed_section)
                        FeedFilterStrip(
                            selected = feedFilter,
                            onSelect = { feedFilterIndex = it.ordinal }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (curatedFeed.isEmpty()) {
                        item(key = "feed_empty") {
                            SettingsGroup {
                                GroupRow(first = true, last = true, onClick = null) {
                                    Column {
                                        val emptyText = stringResource(R.string.records_feed_empty)
                                        if (miuix) {
                                            MiuixText(
                                                text = emptyText,
                                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                            )
                                        } else {
                                            Text(
                                                text = emptyText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = curatedFeed,
                            key = { _, item -> item.key }
                        ) { index, item ->
                            CuratedFeedRow(
                                item = item,
                                appLabels = appLabels,
                                uptimes = uptimes,
                                arrivals = arrivals,
                                first = index == 0,
                                last = index == curatedFeed.lastIndex
                            )
                        }
                    }

                    item(key = "feed_all_entry") {
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsGroup {
                            NavCard(
                                iconRes = R.drawable.ic_receipt_long,
                                title = stringResource(R.string.records_feed_view_all),
                                subtitle = stringResource(
                                    R.string.records_feed_view_all_sub,
                                    archive.events.size
                                ),
                                onClick = onOpenAllEvents,
                                first = true,
                                last = true
                            )
                        }
                    }

                    // L4: Expert Parameters Fallback
                    item(key = "expert_entry") {
                        SectionTitle(R.string.records_expert_section)
                        SettingsGroup {
                            NavCard(
                                iconRes = R.drawable.ic_tune,
                                title = stringResource(R.string.records_expert_entry),
                                subtitle = expertSubtitle
                                    ?: stringResource(R.string.records_expert_entry_sub),
                                onClick = onOpenDetails,
                                first = true,
                                last = true
                            )
                        }
                    }
                }
                MiuixScrollBar(
                    listState = listState,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    top = contentTop,
                    bottom = bottomPad
                )
            }
        }

        if (miuix) {
            MiuixPullToRefresh(
                isRefreshing = refreshing,
                onRefresh = pullToRefresh,
                refreshTexts = listOf(
                    stringResource(R.string.refresh_pull_down),
                    stringResource(R.string.refresh_release),
                    stringResource(R.string.refreshing),
                    stringResource(R.string.refresh_done)
                ),
                contentPadding = PaddingValues(top = topPad + MiuixMetrics.RefreshHeaderTail),
                modifier = Modifier.fillMaxSize()
            ) {
                feedBody(topPad)
            }
        } else {
            val pullState = rememberPullToRefreshState()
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
                threshold = PULL_INDICATOR_THRESHOLD,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPad)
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
                feedBody(0.dp)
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

/** One category's scrollable body: reused by [RecordsEventsScreen]. */
@Composable
internal fun EventsContent(
    archive: RecordsStore.Archive,
    selected: EventTab,
    classes: Map<GcmEvent, EventClasses>,
    inset: Dp,
    topPad: Dp = 0.dp,
    bottomPad: Dp,
    onScrolled: (travelledPx: Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(listState, onScrolled) {
        snapshotFlow {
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
    val uptimes = remember(archive.events) { EventTaxonomy.connectionUptimes(archive.events) }
    val arrivals = remember(archive.events) { EventTaxonomy.pushArrivals(archive.events) }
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
                    val opensPage = LocalUiStyle.current.isMiuixBased && dayIndex == 0
                    SectionTitleText(
                        text = dayLabel(day.firstTs, todayLabel, yesterdayLabel),
                        first = opensPage,
                        flush = opensPage
                    )
                }
                itemsIndexed(
                    items = day.events,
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
        MiuixScrollBar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
            top = topPad,
            bottom = bottomPad
        )
    }
}

private const val TAG = "HyperGreeze"
private const val POLL_INTERVAL_MS = 60_000L
private const val MIN_REFRESH_VISIBLE_MS = 420L
private const val HOME_FEED_LIMIT = 10
private const val SCROLL_LOG = "RecordsScroll"
private val GLASS_RAMP = 48.dp

private var cachedArchive: RecordsStore.Archive? = null
private val recordsReadMutex = Mutex()

private sealed interface Outcome {
    data class Ok(val archive: RecordsStore.Archive) : Outcome
    data object Unparsable : Outcome
    data object NoModule : Outcome
}

private suspend fun read(context: android.content.Context): Outcome {
    when (val hook = RecordsQuery.query(context)) {
        is RecordsQuery.Result.Success -> {
            val dump = GcmDumpParser.parse(hook.dump)
            if (dump != null) {
                return Outcome.Ok(
                    RecordsStore.capture(
                        context = context,
                        dump = dump,
                        hookSummary = hook.summary,
                        standbyBuckets = hook.standbyBuckets,
                        guardStats = hook.guardStats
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
