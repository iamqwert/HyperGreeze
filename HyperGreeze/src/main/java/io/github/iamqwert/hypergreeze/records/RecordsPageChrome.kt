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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.MiuixScrollBar
import io.github.iamqwert.hypergreeze.ui.AdaptiveGlassSegmentedTabRow
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The page's two levels: the structured status, and the events reader. */
internal enum class PageTab { Status, Events }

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

/** Official contained-indicator container size (48dp). */
private val PULL_INDICATOR_SIZE = 48.dp

/** Deeper than the official 80dp: the strips sit right on the content here. */
internal val PULL_INDICATOR_THRESHOLD = 120.dp

/** Gap under the strips so the indicator clears the category strip (48dp). */
private val PULL_INDICATOR_GAP = 48.dp

/** M3E contained pull indicator, matching the apps page, but resting at [PULL_INDICATOR_GAP]. */
@Composable
internal fun M3PullIndicator(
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
internal fun exportFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    return "hypergreeze-diagnostics-$stamp.txt"
}

/**
 * Top-level 状态/事件 strip: M3 primary tabs under Material (in the page
 * column), glass capsule pinned in the bar band under Miuix looks.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RecordsPageTabRow(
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
internal fun MiuixRecordsPagerBody(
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

internal val EventTab.labelRes: Int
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

internal val EventTab.emptyRes: Int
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
internal fun EventsTabRow(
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
