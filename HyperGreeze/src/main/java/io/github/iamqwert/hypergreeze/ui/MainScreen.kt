package io.github.iamqwert.hypergreeze.ui

import android.content.res.Configuration
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

/** The whole page: bar, list and pull-to-refresh (M3 Expressive indicator). */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalScrollBarApi::class
)
@Composable
fun MainScreen(
    topBarState: MainTopBarState,
    actions: MainActions,
    query: String,
    onQueryChange: (String) -> Unit,
    apps: List<AppListStore.AppEntry>,
    multiSelect: Boolean,
    selected: Set<String>,
    onRowClick: (AppListStore.AppEntry) -> Unit,
    onRowLongClick: (AppListStore.AppEntry) -> Unit,
    onRowDragSelect: (String) -> Unit = {},
    onRowDragSelectionChange: (Set<String>) -> Unit = { pkgs -> pkgs.forEach(onRowDragSelect) },
    loadIcon: (AppListStore.AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    icons: Map<String, Drawable?> = emptyMap(),
    refreshing: Boolean,
    onRefresh: () -> Unit,
    // Saveable inside the composition so position survives rotation.
    lazyListState: LazyListState = rememberPageListState(),
    // The M3 feedback surface. Owned by the caller, because that is where the
    // messages originate; hosted here, because this is the tree on screen.
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val pullState = rememberPullToRefreshState()

    // A refresh returns the list to item 0; scrollToItem clears the remembered
    // key so the re-sorted list does not drag the position down with a moved row.
    var wasRefreshing by remember { mutableStateOf(refreshing) }
    LaunchedEffect(refreshing) {
        if (wasRefreshing && !refreshing) {
            lazyListState.scrollToItem(0)
        }
        wasRefreshing = refreshing
    }

    if (LocalUiStyle.current.isMiuixBased) {
        // Miuix frame: search capsule is the first list item (scrolls away); pull-to-refresh
        // uses the library indicator.
        val scrollBehavior = MiuixScrollBehavior()
        val blurActive = isMiuixBlurActive()
        val activeBackdrop = rememberMiuixSurfaceBackdrop(blurActive)
        val searchHint = stringResource(R.string.search_hint)
        var searchExpanded by remember { mutableStateOf(false) }

        val searchHeader: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .alpha(if (searchExpanded) 0f else 1f)
                    .then(
                        if (!searchExpanded) {
                            Modifier.pointerInput(Unit) {
                                detectTapGestures { searchExpanded = true }
                            }
                        } else {
                            Modifier
                        }
                    )
            ) {
                SearchBarFake(
                    label = searchHint,
                    capsuleColor = null,
                    horizontalInset = 0.dp,
                    bottomPadding = 0.dp
                )
            }
        }
        val barAlpha = rememberGlassSearchBarAlpha(searchExpanded)
        val searchTransitionModifier = Modifier.glassSearchBarTransition(searchExpanded, blurActive) { 1f }
        Box(modifier = modifier.fillMaxSize()) {
        MiuixScaffold(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = barAlpha.value }
                .then(if (searchExpanded) Modifier.clearAndSetSemantics { } else Modifier),
            containerColor = MaterialTheme.colorScheme.background,
            popupHost = {},
            topBar = {
                CompositionLocalProvider(
                    LocalTopAppBarBackdrop provides activeBackdrop,
                ) {
                    MainTopBar(
                        state = topBarState,
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                        searchTransitionModifier = searchTransitionModifier,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (activeBackdrop != null) Modifier.layerBackdrop(activeBackdrop) else Modifier)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
            ) {
                Box(modifier = Modifier.fillMaxSize().miuixPageHorizontalInsets()) {
                MiuixPullToRefresh(
                    isRefreshing = refreshing,
                    onRefresh = onRefresh,
                    // The circle's anchor follows the bar as it collapses; the
                    // library reads it from the behavior, which the body box
                    // above now drives through nested scroll.
                    topAppBarScrollBehavior = scrollBehavior,
                    // The library's defaults are hard-coded English; the text is
                    // part of the indicator, so it localises here.
                    refreshTexts = listOf(
                        stringResource(R.string.refresh_pull_down),
                        stringResource(R.string.refresh_release),
                        stringResource(R.string.refreshing),
                        stringResource(R.string.refresh_done)
                    ),
                    // Rows travel under the bar; header contentPadding anchors the pull indicator below it.
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                    modifier = Modifier.fillMaxSize()
                ) {
                    AppListPane(
                        apps = apps,
                        multiSelect = multiSelect,
                        selected = selected,
                        lazyListState = lazyListState,
                        onRowClick = onRowClick,
                        onRowLongClick = onRowLongClick,
                        onRowDragSelect = onRowDragSelect,
                        onRowDragSelectionChange = onRowDragSelectionChange,
                        loadIcon = loadIcon,
                        icons = icons,
                        topPadding = innerPadding.calculateTopPadding(),
                        // Plus the floating bar's clearance (see
                        // [LocalFloatingBarClearance]): this page is a tab, and
                        // the pill hovers over the foot of every tab — the list
                        // has to be able to come to rest above it. Zero wherever
                        // the bar is docked.
                        bottomPadding = innerPadding.calculateBottomPadding() +
                            LocalFloatingBarClearance.current,
                        // The search capsule, as the list's first item: it
                        // leaves the screen with the rows when the page scrolls.
                        header = searchHeader,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Scroll indicator for the list, Miuix only.
                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(lazyListState),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = PaddingValues(
                            top = appListOpeningAir() + innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding() +
                                LocalFloatingBarClearance.current
                        )
                    )
                }
                }
            }
        }
        val searchListState = rememberLazyListState()
        val searchBarSpace = GlassSearchOverlayDefaults.BarHeight +
            GlassSearchOverlayDefaults.VerticalPadding * 2
        val systemBarsInsets = WindowInsets.systemBars
        val captionBarInsets = WindowInsets.captionBar
        val displayCutoutInsets = WindowInsets.displayCutout
        val searchTopInsets = remember(systemBarsInsets, captionBarInsets, displayCutoutInsets) {
            systemBarsInsets.union(captionBarInsets).union(displayCutoutInsets).only(WindowInsetsSides.Top)
        }
        val density = LocalDensity.current
        val searchBottomClearance = LocalFloatingBarClearance.current
        val searchListPadding = remember(searchTopInsets, density, searchBarSpace, searchBottomClearance) {
            object : PaddingValues {
                override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
                override fun calculateTopPadding(): Dp =
                    with(density) { searchTopInsets.getTop(this).toDp() } + searchBarSpace
                override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
                override fun calculateBottomPadding(): Dp = searchBottomClearance + 16.dp
            }
        }
        TopLayer {
            GlassSearchOverlay(
                expanded = searchExpanded,
                onDismissRequest = {
                    searchExpanded = false
                    if (query.isNotEmpty()) onQueryChange("")
                },
                scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 6.dp,
                label = searchHint,
                scrollOffset = {
                    when {
                        searchListState.layoutInfo.totalItemsCount == 0 -> 0f
                        searchListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                        else -> searchListState.firstVisibleItemScrollOffset.toFloat()
                    }
                },
                topInsets = searchTopInsets,
                blurEnabled = blurActive,
                horizontalInsetsModifier = Modifier.miuixPageHorizontalInsets(),
            ) { overlayQuery ->
                LaunchedEffect(overlayQuery) {
                    if (query != overlayQuery) onQueryChange(overlayQuery)
                    searchListState.scrollToItem(0)
                }
                if (overlayQuery.isNotBlank()) {
                    LazyColumn(
                        state = searchListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .miuixPageHorizontalInsets()
                            .listScrollEndHaptic()
                            .pageOverscroll(),
                        overscrollEffect = rememberPageOverscrollEffect(),
                        contentPadding = searchListPadding,
                    ) {
                        items(items = apps, key = { it.packageName }) { app ->
                            AppRow(
                                label = app.label,
                                packageName = app.packageName,
                                icon = icons[app.packageName],
                                checked = app.checked,
                                supportMiPush = app.supportMiPush,
                                exempt = app.exempt,
                                multiSelect = multiSelect,
                                rowSelected = selected.contains(app.packageName),
                                onClick = { onRowClick(app) },
                                onLongClick = { onRowLongClick(app) },
                                handleLongClickInRow = true,
                                onIconMissing = { loadIcon(app) },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        }
        return
    }
    // M3 frame: collapsing large bar (search is the list's first item), opaque background.
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val motion = MaterialTheme.motionScheme
    Scaffold(
        modifier = modifier
            // The bar reads the list's scroll through this connection; the
            // pull-to-refresh box below passes scrolls through.
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        // ime joins the default system bars: the window is adjustResize
        // (AndroidManifest), and with the keyboard up the list's bottom
        // padding rides the ime inset — the last row stays reachable above
        // the keyboard instead of sitting behind it. Keyboard down, the
        // inset is zero and the layout is unchanged.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .union(WindowInsets.ime),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // `background`, not `surface`: it is the mapped `pageBg`, and it is
        // also what the Activity paints the window with, so the strip under
        // the status bar and the gesture hint line cannot end up a different
        // tone.
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MainTopBar(
                state = topBarState,
                actions = actions,
                m3ScrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        val toolbarBottom = innerPadding.calculateBottomPadding() +
            LocalFloatingBarClearance.current
        val listBottom = toolbarBottom + if (multiSelect) {
            FloatingToolbarDefaults.ContainerSize + 8.dp
        } else {
            0.dp
        }
        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = onRefresh,
                state = pullState,
                modifier = Modifier
                    .fillMaxSize(),
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullState,
                        isRefreshing = refreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            // The spinner anchors at the box's top — behind the
                            // bar, where a pull only swells it in place. Dropped
                            // below the bar (the Miuix branch anchors its refresh
                            // header the same way), a pull shows it at once.
                            .offset(y = innerPadding.calculateTopPadding())
                        // Stock indicator dress: the neutral container colour
                        // LoadingIndicator ships with. Every indicator in the
                        // toolkit is neutral; this one needs no skinned variant.
                    )
                },
                content = {
                    AppListPane(
                        apps = apps,
                        multiSelect = multiSelect,
                        selected = selected,
                        lazyListState = lazyListState,
                        onRowClick = onRowClick,
                        onRowLongClick = onRowLongClick,
                        onRowDragSelect = onRowDragSelect,
                        onRowDragSelectionChange = onRowDragSelectionChange,
                        loadIcon = loadIcon,
                        icons = icons,
                        topPadding = innerPadding.calculateTopPadding(),
                        // The bar's row is spent by the frame above, so this is the
                        // clearance alone: the air the list keeps at its foot —
                        // without it the last row landed flush against the bar and
                        // read crowded. Batch mode adds the floating toolbar's height
                        // so the last row can rest above it.
                        bottomPadding = listBottom,
                        // The search card, as the list's first item: it scrolls off
                        // with the rows. The list already insets its items, so the
                        // card drops the horizontal padding it wore in the bar.
                        header = {
                            InlineSearchCard(
                                query = query,
                                onQueryChange = onQueryChange,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.background)
                                    // The list's 8dp item spacing makes the rest of
                                    // the 12dp gap below the card.
                                    .padding(bottom = 4.dp)
                            )
                        }
                    )
                }
            )
            AnimatedVisibility(
                visible = multiSelect,
                enter = slideInVertically(animationSpec = motion.defaultSpatialSpec()) { it } +
                    fadeIn(animationSpec = motion.defaultEffectsSpec()),
                exit = slideOutVertically(animationSpec = motion.defaultSpatialSpec()) { it } +
                    fadeOut(animationSpec = motion.defaultEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (toolbarBottom - 8.dp).coerceAtLeast(0.dp))
            ) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    val contentTint = LocalContentColor.current
                    TopBarIconButton(
                        painter = painterResource(
                            if (topBarState.allVisibleSelected) {
                                R.drawable.ic_select
                            } else {
                                R.drawable.ic_select_all
                            }
                        ),
                        description = stringResource(
                            if (topBarState.allVisibleSelected) {
                                R.string.deselect_all
                            } else {
                                R.string.select_all
                            }
                        ),
                        onClick = { actions.onSelectAll() },
                        tint = contentTint
                    )
                    TopBarIconButton(
                        painter = painterResource(R.drawable.ic_playlist_remove),
                        description = stringResource(R.string.batch_remove_allowlist),
                        onClick = { actions.onBatchRemove() },
                        tint = contentTint
                    )
                    TopBarIconButton(
                        painter = painterResource(R.drawable.ic_playlist_add_check),
                        description = stringResource(R.string.batch_add_allowlist),
                        onClick = { actions.onBatchAdd() },
                        tint = contentTint
                    )
                }
            }
        }
    }
}

/**
 * The applications tab's inline search: the list's first item, so it scrolls
 * up with the rows instead of standing fixed under the collapsing title.
 * Always composed — the old search-icon round trip (icon → focus → back
 * arrow) is gone along with the auto-focus dance that needed it.
 */
@Composable
private fun InlineSearchCard(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val searchHint = stringResource(R.string.search_hint)
    val textFieldState = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { current ->
            if (current != latestQuery) {
                latestOnQueryChange(current)
            }
        }
    }
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    Surface(
        // One tone deeper than the bar's High fill: the field reads as a
        // pressed-in control against the page, not a washed-out chip.
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    state = textFieldState,
                    modifier = Modifier
                        .fillMaxWidth()
                        // The bare field announces itself to a screen reader
                        // as just 「可编辑文本框」 — the hint is a sibling
                        // text node, not a label. Naming the field after the
                        // hint is the accessibility fix for a decorated
                        // BasicTextField (developer.android.com/develop/ui/
                        // compose/accessibility); the placeholder below is
                        // silenced so the hint is spoken once, by the field.
                        .semantics { contentDescription = searchHint },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = LocalTextStyle.current.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { keyboard?.hide() },
                    decorator = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (textFieldState.text.isEmpty()) {
                                Text(
                                    text = searchHint,
                                    // Decorative duplicate of the field's own
                                    // contentDescription — hidden from the
                                    // accessibility tree, visible to the eye.
                                    modifier = Modifier.clearAndSetSemantics { },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            inner()
                        }
                    }
                )
            }
            if (textFieldState.text.isNotEmpty()) {
                TopBarIconButton(
                    painter = painterResource(R.drawable.ic_close),
                    description = stringResource(R.string.exit_search),
                    onClick = {
                        textFieldState.clearText()
                        onQueryChange("")
                    }
                )
            }
        }
    }
}

/**
 * The preview the other four screens already had. This screen is the largest
 * and the only one that had none, which is the one place a rendering change
 * could not be seen before it shipped.
 *
 * The rows are hand-made rather than scanned: a preview has no package manager
 * behind it, and the four states worth looking at are an allowlisted app, a
 * plain FCM app, an app carrying the MiPush tag, and one with neither. Icons
 * fall back to the placeholder, which is also what a row shows while its real
 * icon is still loading.
 */
@Preview(name = "Main — light", showBackground = true)
@Preview(
    name = "Main — dark intent",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun MainScreenPreview() {
    HyperGreezeTheme {
        MainScreen(
            topBarState = MainTopBarState(title = "FCM 唤醒白名单"),
            actions = MainActions(
                onBack = {},
                onSearch = {},
                onStartMultiSelect = {},
                onExitMultiSelect = {},
                onBatchAdd = {},
                onBatchRemove = {},
                onSelectAll = {},
                onToggleShowSystemApps = {},
                onToggleExcludeMiPush = {}
            ),
            query = "",
            onQueryChange = {},
            apps = listOf(
                AppListStore.AppEntry("com.tencent.mm", "微信").apply {
                    checked = true
                },
                AppListStore.AppEntry("org.telegram.messenger", "Telegram"),
                AppListStore.AppEntry("com.example.pushapp", "推送示例").apply {
                    supportMiPush = true
                },
                AppListStore.AppEntry("com.example.reader", "阅读器")
            ),
            multiSelect = false,
            selected = emptySet(),
            onRowClick = {},
            onRowLongClick = {},
            loadIcon = {},
            refreshing = false,
            onRefresh = {}
        )
    }
}

/** Home search entry under the Miuix look, backed by Miuix's own search pager. */
