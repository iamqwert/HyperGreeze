package io.github.iamqwert.hypergreeze.ui

import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick as semanticsOnClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The air the app list opens on, below its top bar.
 *
 * None on the Miuix looks: the search capsule is the list's FIRST ITEM now and
 * carries its own top inset, so a gap here would only push it away from the
 * bar. Material keeps its 4dp: its search card is the first item too, and the
 * list's 8dp item spacing plus the card's own 4dp bottom lands on the same
 * 12dp gap below the card.
 */
@Composable
internal fun appListOpeningAir(): Dp =
    if (LocalUiStyle.current.isMiuixBased) 0.dp else 4.dp

/**
 * The app list: a `LazyColumn` keyed by package name.
 *
 * The item key lets Compose follow rows whose order moved when a check
 * promoted them, so scroll position survives a refresh without manual
 * repositioning. The page's search field mounts as the FIRST item through
 * [header], so it travels up with the rows rather than pinning chrome under
 * the bar; the list's content padding insets it, so the field carries no
 * horizontal padding of its own.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppListPane(
    apps: List<AppListStore.AppEntry>,
    multiSelect: Boolean,
    selected: Set<String>,
    lazyListState: LazyListState,
    onRowClick: (AppListStore.AppEntry) -> Unit,
    onRowLongClick: (AppListStore.AppEntry) -> Unit,
    onRowDragSelect: (String) -> Unit,
    onRowDragSelectionChange: (Set<String>) -> Unit = { pkgs -> pkgs.forEach(onRowDragSelect) },
    loadIcon: (AppListStore.AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    icons: Map<String, Drawable?> = emptyMap(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    /** First list item — the page's search field, travelling with the rows. */
    header: (@Composable () -> Unit)? = null
) {
    val isMiuix = LocalUiStyle.current.isMiuixBased
    val density = LocalDensity.current
    val view = LocalView.current
    val m3ItemFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val m3ItemPlacementSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

    val currentApps by rememberUpdatedState(apps)
    val currentMultiSelect by rememberUpdatedState(multiSelect)
    val currentSelected by rememberUpdatedState(selected)
    val appIndexByPkg = remember(apps) {
        apps.withIndex().associate { it.value.packageName to it.index }
    }
    val currentAppIndexByPkg by rememberUpdatedState(appIndexByPkg)
    val currentOnRowLongClick by rememberUpdatedState(onRowLongClick)
    val currentOnDragSelectionChange by rememberUpdatedState(onRowDragSelectionChange)
    val topContentPaddingPx by rememberUpdatedState(
        with(density) { (appListOpeningAir() + topPadding).toPx() }
    )
    val bottomContentPaddingPx by rememberUpdatedState(
        with(density) { bottomPadding.toPx() }
    )
    val hotZonePx = with(density) { 72.dp.toPx() }
    val minAutoScrollPxPerSec = with(density) { 160.dp.toPx() }
    val maxAutoScrollPxPerSec = with(density) { 1050.dp.toPx() }

    var autoScrollSpeedPxPerSec by remember { mutableFloatStateOf(0f) }
    var activeDragY by remember { mutableStateOf<Float?>(null) }
    var anchorPackage by remember { mutableStateOf<String?>(null) }
    var baseSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dragSelectTarget by remember { mutableStateOf(true) }
    var lastAppliedIndex by remember { mutableStateOf<Int?>(null) }
    val nestedScrollDispatcher = remember { NestedScrollDispatcher() }
    val noOpNestedScrollConnection = remember { object : NestedScrollConnection {} }

    fun hitAppIndexAtY(pointerY: Float, clampToVisible: Boolean): Int? {
        val layoutInfo = lazyListState.layoutInfo
        val contentY = pointerY - layoutInfo.beforeContentPadding
        val indexMap = currentAppIndexByPkg
        var firstVisibleAppIdx: Int? = null
        var firstVisibleOffset = Int.MAX_VALUE
        var lastVisibleAppIdx: Int? = null
        var lastVisibleEnd = Int.MIN_VALUE
        var nearestIdx: Int? = null
        var nearestDist = Float.MAX_VALUE

        for (item in layoutInfo.visibleItemsInfo) {
            val pkg = item.key as? String ?: continue
            val appIdx = indexMap[pkg] ?: continue
            val top = item.offset
            val bottom = top + item.size
            if (contentY >= top && contentY < bottom) {
                return appIdx
            }
            if (clampToVisible) {
                if (top < firstVisibleOffset) {
                    firstVisibleOffset = top
                    firstVisibleAppIdx = appIdx
                }
                if (bottom > lastVisibleEnd) {
                    lastVisibleEnd = bottom
                    lastVisibleAppIdx = appIdx
                }
                val dist = when {
                    contentY < top -> top - contentY
                    contentY >= bottom -> contentY - bottom
                    else -> 0f
                }
                if (dist < nearestDist) {
                    nearestDist = dist
                    nearestIdx = appIdx
                }
            }
        }
        if (!clampToVisible) return null
        return when {
            firstVisibleAppIdx != null && contentY < firstVisibleOffset -> firstVisibleAppIdx
            lastVisibleAppIdx != null && contentY >= lastVisibleEnd -> lastVisibleAppIdx
            else -> nearestIdx
        }
    }

    fun applyAnchorRange(targetIdx: Int) {
        val list = currentApps
        val anchorPkg = anchorPackage ?: return
        val anchorIdx = currentAppIndexByPkg[anchorPkg] ?: return
        if (targetIdx !in list.indices || lastAppliedIndex == targetIdx) return
        lastAppliedIndex = targetIdx
        val start = minOf(anchorIdx, targetIdx)
        val end = maxOf(anchorIdx, targetIdx)
        val next = LinkedHashSet(baseSelection)
        for (i in start..end) {
            val app = list[i]
            if (app.exempt) continue
            if (dragSelectTarget) {
                next.add(app.packageName)
            } else {
                next.remove(app.packageName)
            }
        }
        currentOnDragSelectionChange(next)
    }

    fun computeAutoScrollSpeed(pointerY: Float, viewportHeight: Float): Float {
        if (viewportHeight <= 0f) return 0f
        val half = viewportHeight * 0.5f
        val topTrigger = (topContentPaddingPx + hotZonePx).coerceAtMost(half)
        val bottomTrigger = (viewportHeight - bottomContentPaddingPx - hotZonePx).coerceAtLeast(half)
        return when {
            pointerY > bottomTrigger -> {
                val fraction = ((pointerY - bottomTrigger) / hotZonePx).coerceIn(0f, 1f)
                minAutoScrollPxPerSec + (maxAutoScrollPxPerSec - minAutoScrollPxPerSec) * fraction * fraction
            }
            pointerY < topTrigger -> {
                val fraction = ((topTrigger - pointerY) / hotZonePx).coerceIn(0f, 1f)
                -(minAutoScrollPxPerSec + (maxAutoScrollPxPerSec - minAutoScrollPxPerSec) * fraction * fraction)
            }
            else -> 0f
        }
    }

    LaunchedEffect(autoScrollSpeedPxPerSec.compareTo(0f)) {
        if (autoScrollSpeedPxPerSec == 0f) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        while (isActive && autoScrollSpeedPxPerSec != 0f) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastFrameNanos) / 1_000_000_000f).coerceAtMost(0.05f)
            lastFrameNanos = now
            val deltaPx = autoScrollSpeedPxPerSec * dtSec
            // Route programmatic auto-scroll through NestedScrollDispatcher so
            // parent top-bar scroll behaviors (Miuix GlassTopAppBar collapse +
            // progressive blur, and M3 collapsing bar) stay in sync. SideEffect
            // keeps pull-to-refresh from firing when auto-scrolling back to top.
            val available = Offset(0f, -deltaPx)
            val preConsumed = nestedScrollDispatcher.dispatchPreScroll(
                available,
                NestedScrollSource.SideEffect
            )
            val remainingAfterPre = available - preConsumed
            val listConsumed = if (remainingAfterPre.y != 0f) {
                lazyListState.scrollBy(-remainingAfterPre.y)
            } else {
                0f
            }
            val consumedByList = Offset(0f, -listConsumed)
            val postConsumed = nestedScrollDispatcher.dispatchPostScroll(
                consumed = consumedByList,
                available = remainingAfterPre - consumedByList,
                source = NestedScrollSource.SideEffect
            )
            activeDragY?.let { y ->
                hitAppIndexAtY(y, clampToVisible = true)?.let { applyAnchorRange(it) }
            }
            if (preConsumed.y + consumedByList.y + postConsumed.y == 0f) break
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(noOpNestedScrollConnection, nestedScrollDispatcher)
                // Long-press drag selection lives on the LazyColumn container so
                // auto-scrolling the starting row off-screen never disposes the
                // active gesture coroutine.
                .pointerInput(Unit) {
                    var dragActive = false
                    fun clearDrag() {
                        dragActive = false
                        autoScrollSpeedPxPerSec = 0f
                        activeDragY = null
                        anchorPackage = null
                        baseSelection = emptySet()
                        lastAppliedIndex = null
                    }
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            val hitIdx = hitAppIndexAtY(offset.y, clampToVisible = false)
                            val app = hitIdx?.let { currentApps.getOrNull(it) }
                            if (hitIdx == null || app == null || app.exempt) {
                                clearDrag()
                                return@detectDragGesturesAfterLongPress
                            }
                            dragActive = true
                            anchorPackage = app.packageName
                            activeDragY = offset.y
                            val inMultiSelect = currentMultiSelect
                            baseSelection = if (inMultiSelect) currentSelected.toSet() else emptySet()
                            dragSelectTarget = !(inMultiSelect && app.packageName in baseSelection)
                            lastAppliedIndex = null
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            if (inMultiSelect) {
                                applyAnchorRange(hitIdx)
                            } else {
                                currentOnRowLongClick(app)
                                lastAppliedIndex = hitIdx
                            }
                            autoScrollSpeedPxPerSec = computeAutoScrollSpeed(offset.y, size.height.toFloat())
                        },
                        onDrag = { change, _ ->
                            if (!dragActive) return@detectDragGesturesAfterLongPress
                            change.consume()
                            val y = change.position.y
                            activeDragY = y
                            hitAppIndexAtY(y, clampToVisible = true)?.let { applyAnchorRange(it) }
                            autoScrollSpeedPxPerSec = computeAutoScrollSpeed(y, size.height.toFloat())
                        },
                        onDragEnd = { clearDrag() },
                        onDragCancel = { clearDrag() },
                    )
                }
                .listScrollEndHaptic(),
            state = lazyListState,
            // The bottom room comes from the caller's `innerPadding` (navigation
            // bar inset + FAB reservation). As *content* padding it lives inside
            // the scroll: cards glide under the gesture hint line on the way past
            // and only come to rest that far above it. The top room rides here too
            // on the Miuix look (the glass bar's height): rows scroll UNDER the
            // base of the bar instead of stopping at its edge.
            contentPadding = PaddingValues(
                start = pageHorizontalInset(), top = appListOpeningAir() + topPadding,
                end = pageHorizontalInset(), bottom = bottomPadding
            ),
            // 12dp between cards under Miuix, 8dp under Material.
            verticalArrangement = Arrangement.spacedBy(
                if (isMiuix) 12.dp else 8.dp
            )
        ) {
            if (header != null) {
                item(key = "searchHeader") { header() }
            }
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
                    onIconMissing = { loadIcon(app) },
                    modifier = if (isMiuix) {
                        Modifier
                    } else {
                        Modifier.animateItem(
                            fadeInSpec = m3ItemFadeSpec,
                            placementSpec = m3ItemPlacementSpec,
                            fadeOutSpec = m3ItemFadeSpec,
                        )
                    }
                )
            }
        }
        // The look's own indicator, on the track the list's content padding
        // leaves: the thumb starts under the glass bar and stops above the
        // gesture strip. It only paints while the list is moving, so a short
        // list — and this list at rest — looks exactly as it did before.
        MiuixScrollBar(
            listState = lazyListState,
            modifier = Modifier.align(Alignment.CenterEnd),
            top = appListOpeningAir() + topPadding,
            bottom = bottomPadding
        )
    }
}

/**
 * One app: card, icon, name with an optional MiPush tag, package name, and the
 * allowlist state.
 *
 * The old row needed a measure pass to stop a long name from pushing its tag off
 * the row; `weight(1f, fill = false)` says that directly, which is most of why
 * this is shorter than the adapter it replaces.
 *
 * [exempt] rows — GMS and its persistent process — are drawn as unavailable:
 * desaturated to `onSurfaceVariant` at reduced emphasis, with the checkbox
 * withheld and no ripple or click handling at all. For
 * GMS the module always acts for it whatever the allowlist says, so a checkbox
 * there would be a control that does nothing — and a control that does nothing
 * reads as a bug. The subtitle keeps the package name every row shows.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LazyItemScope.AppRow(
    label: String,
    packageName: String,
    icon: Drawable?,
    checked: Boolean,
    supportMiPush: Boolean,
    exempt: Boolean,
    multiSelect: Boolean,
    rowSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onIconMissing: () -> Unit,
    modifier: Modifier = Modifier,
    handleLongClickInRow: Boolean = false
) {
    val cardSelected = multiSelect && rowSelected
    // Miuix marks selection with a trailing checkbox and keeps the card fill;
    // Material uses the primaryContainer wash.
    val selectedWash = cardSelected && !LocalUiStyle.current.isMiuixBased
    // Miuix cards carry the one radius the library's own Card carries; the M3
    // ramp (and its 2025 shape set) belongs to the other look.
    val shape = if (LocalUiStyle.current.isMiuixBased) {
        androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    } else {
        LocalAppShapes.current.card
    }
    // A selected row is `primaryContainer`, so all three foregrounds on it have
    // to come from that role's pair. `onSurface`, `onSurfaceVariant` and
    // `primary` each read fine on the card and each disappear here: MONOCHROME's
    // `primaryContainer` is tone 25 (#3B3B3B), `onSurface` is tone 10 and
    // `primary` tone 0. The on/off of the allowlist stays legible because the
    // glyph itself differs — the tint's job under selection is contrast.
    //
    // An exempt row is never cardSelected (it cannot be staged — see the tap
    // handlers), so its colours only have to work on the plain card.
    val isMiuix = LocalUiStyle.current.isMiuixBased
    val m3ColorEffects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val targetLabelColor = when {
        selectedWash -> MaterialTheme.colorScheme.onPrimaryContainer
        exempt -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val targetSupportingColor = when {
        selectedWash -> MaterialTheme.colorScheme.onPrimaryContainer
        exempt -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val labelColor = if (isMiuix) {
        targetLabelColor
    } else {
        animateColorAsState(
            targetValue = targetLabelColor,
            animationSpec = m3ColorEffects,
            label = "AppRowLabelColor"
        ).value
    }
    val supportingColor = if (isMiuix) {
        targetSupportingColor
    } else {
        animateColorAsState(
            targetValue = targetSupportingColor,
            animationSpec = m3ColorEffects,
            label = "AppRowSupportingColor"
        ).value
    }
    val statusTint = when {
        selectedWash -> MaterialTheme.colorScheme.onPrimaryContainer
        exempt -> MaterialTheme.colorScheme.outline
        checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val allowlistState = stringResource(
        if (checked) R.string.a11y_allowlist_on else R.string.a11y_allowlist_off
    )
    val mipushTag = stringResource(R.string.mipush_badge)
    val allowlistedTag = stringResource(R.string.batch_allowlisted)
    val selectionState = stringResource(
        if (rowSelected) R.string.row_selected else R.string.row_unselected
    )
    val description = remember(
        label, packageName, allowlistState, supportMiPush, multiSelect,
        selectionState, exempt
    ) {
        if (exempt) {
            // The checkbox state is not part of what an exempt row means, so it
            // is not announced.
            listOf(label, packageName).joinToString("，")
        } else {
            buildList {
                add(label)
                add(packageName)
                add(allowlistState)
                if (supportMiPush) add(mipushTag)
                if (multiSelect) add(selectionState)
            }.joinToString("，")
        }
    }

    if (icon == null) {
        // Same trigger the adapter used: ask once per row, then let the
        // coalesced refresh in AppListStore recompose when the icon lands.
        LaunchedEffect(packageName) { onIconMissing() }
    }

    // Sizing wrapper around the card. `modifier` sits here (on the LazyItemScope's
    // direct child) so Modifier.animateItem() animates placement and fade cleanly.
    val targetCardColor = if (selectedWash) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        LocalAppSurfaces.current.card
    }
    val cardColor = if (isMiuix) {
        targetCardColor
    } else {
        animateColorAsState(
            targetValue = targetCardColor,
            animationSpec = m3ColorEffects,
            label = "AppRowContainerColor"
        ).value
    }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentHandleLongClickInRow by rememberUpdatedState(handleLongClickInRow)
    // Under Miuix the row press is the library's own feedback, not an M3
    // ripple: LocalIndication carries Miuix's indication from the theme, so
    // reading it here keeps one press language per look.
    val rowIndication = if (isMiuix) LocalIndication.current else ripple()
    Box(modifier = modifier.fillMaxWidth()) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .semantics {
                contentDescription = description
                if (!multiSelect && !exempt) {
                    role = Role.Switch
                }
                if (multiSelect && !exempt) {
                    selected = rowSelected
                }
                if (exempt) {
                    // Tells accessibility services the row is present but not
                    // actionable, so a screen reader does not invite a tap that
                    // would do nothing.
                    disabled()
                }
            }
            // See [MenuItemRow]: the ripple is painted inside this node's
            // rectangular bounds, so without the clip in front it spills over
            // the card's rounded corners.
            .clip(shape)
            // An exempt row installs no gesture handler at all rather than one
            // that ignores taps: no ripple, no haptic, and nothing for a
            // long-press to start a selection with.
            .then(
                if (exempt) {
                    Modifier
                } else {
                    Modifier
                        .indication(interactionSource, rowIndication)
                        .semantics {
                            semanticsOnClick {
                                currentOnClick()
                                true
                            }
                        }
                        .pointerInput(packageName) {
                            awaitEachGesture {
                                // Leave the initial down unconsumed so the parent
                                // LazyColumn's long-press drag selector and scroll
                                // detector can observe it; taps on the trailing
                                // switch/checkbox are already consumed by that control.
                                val down = awaitFirstDown()
                                val press = PressInteraction.Press(down.position)
                                interactionSource.tryEmit(press)
                                var upOrCancel: PointerInputChange? = null
                                var longPress = false
                                try {
                                    withTimeout(viewConfiguration.longPressTimeoutMillis) {
                                        upOrCancel = waitForUpOrCancellation()
                                    }
                                } catch (_: PointerEventTimeoutCancellationException) {
                                    longPress = true
                                }
                                if (longPress) {
                                    interactionSource.tryEmit(PressInteraction.Release(press))
                                    if (currentHandleLongClickInRow) {
                                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        currentOnLongClick()
                                    }
                                } else if (upOrCancel != null) {
                                    upOrCancel!!.consume()
                                    interactionSource.tryEmit(PressInteraction.Release(press))
                                    // CONTEXT_CLICK — the same list-item tap tick the
                                    // shared GroupRow fires; one list language for
                                    // both looks.
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    currentOnClick()
                                } else {
                                    interactionSource.tryEmit(PressInteraction.Cancel(press))
                                }
                            }
                        }
                }
            ),
        shape = shape,
        color = cardColor
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = icon?.let { rememberDrawablePainter(it) }
                    ?: painterResource(R.drawable.ic_app_placeholder),
                contentDescription = null,
                // Dimmed rather than hidden: the icon still identifies the app,
                // but at reduced opacity so the row reads as unavailable before
                // the label is read.
                alpha = if (exempt) 0.38f else 1f,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppText(
                        text = label,
                        // Miuix rows print their title at headline1's size with a
                        // medium weight (what BasicComponent sets); keeping the
                        // app list on the M3 titleMedium under this look is what
                        // made its rows read as foreign next to the settings rows.
                        style = if (LocalUiStyle.current.isMiuixBased) {
                            TextStyle(
                                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // Batch mode: selection lives in the checkbox, so current
                    // allowlist membership gets its own readout instead of
                    // being folded into the staging state.
                    if (multiSelect && !exempt && checked) {
                        AllowlistBadge(text = allowlistedTag)
                    }
                    if (supportMiPush) {
                        MiPushBadge(text = mipushTag)
                    }
                }
                AppText(
                    // Every row — exempt or not — prints its package name here:
                    // the package name is the one thing every row shows, and an
                    // exempt row reads no different for being exempt.
                    text = packageName,
                    // Miuix rows print their summary at body2's size (again what
                    // BasicComponent sets); Material rows take the list token's
                    // supporting size, bodyMedium — the same grade the settings
                    // rows and the records rows now read.
                    style = if (LocalUiStyle.current.isMiuixBased) {
                        TextStyle(fontSize = MiuixTheme.textStyles.body2.fontSize)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = supportingColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (LocalUiStyle.current.isMiuixBased) {
                if (multiSelect && !exempt) {
                    // Batch rows use a checkbox instead of a switch.
                    MiuixCheckbox(
                        state = if (rowSelected) ToggleableState.On else ToggleableState.Off,
                        onClick = {
                            // Stages like tapping the row, so it carries the
                            // row's CONTEXT_CLICK tick, not a keypress.
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            onClick()
                        },
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                } else {
                    // Miuix's capsule switch, mirroring the row's own tap. An exempt
                    // row is the library's own disabled case -- a switch locked in the
                    // on position, which is what "always in effect, nothing to check"
                    // looks like -- rather than a Material-Symbols padlock standing on
                    // a Miuix card. The row's description already carries the allowlist
                    // state, so the switch adds no second accessibility node.
                    MiuixSwitch(
                        checked = if (exempt) true else checked,
                        onCheckedChange = if (exempt) null else { _ -> onClick() },
                        enabled = !exempt,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }
            } else if (exempt) {
                // A lock rather than the on/off glyph: the checkbox states do
                // not apply, and drawing an "off" tick would suggest the user
                // could turn it on.
                Icon(
                    painter = painterResource(R.drawable.ic_status_locked),
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                val m3Effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                val m3Spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                AnimatedContent(
                    targetState = multiSelect,
                    modifier = Modifier.widthIn(min = 52.dp),
                    transitionSpec = {
                        ((fadeIn(m3Effects) + scaleIn(initialScale = 0.82f, animationSpec = m3Spatial)) togetherWith
                            (fadeOut(m3Effects) + scaleOut(targetScale = 0.82f, animationSpec = m3Spatial)))
                            .using(SizeTransform(clip = false))
                    },
                    contentAlignment = Alignment.Center,
                    label = "AppRowTrailingControl"
                ) { inMultiSelect ->
                    if (inMultiSelect) {
                        // The Material look's batch rows answer with their own checkbox, the
                        // M3 multi-select language, mirroring the Miuix branch above: the
                        // staged state lives at the trailing edge instead of the saved
                        // allowlist glyph, which under batch semantics would be a readout
                        // that never moves while the tap rewrites something else. Silent in
                        // the a11y tree for the same reason — the row carries the state.
                        //
                        // When selectedWash is true the card wears primaryContainer, so the
                        // box pairs with onPrimaryContainer / primaryContainer (>=4.54:1
                        // across all 144 palette combos) instead of default primary (which
                        // drops below 2:1 on MONOCHROME light).
                        val scheme = MaterialTheme.colorScheme
                        Checkbox(
                            checked = rowSelected,
                            onCheckedChange = null,
                            colors = if (selectedWash) {
                                CheckboxDefaults.colors(
                                    checkedColor = scheme.onPrimaryContainer,
                                    checkmarkColor = scheme.primaryContainer,
                                    uncheckedColor = scheme.onPrimaryContainer
                                )
                            } else {
                                CheckboxDefaults.colors()
                            },
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    } else {
                        Switch(
                            checked = checked,
                            onCheckedChange = { _ -> onClick() },
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                }
            }
        }
    }
    }
}

/**
 * The MiPush chip: primary-container fill at the small corner radius, so the
 * label takes that fill's own partner (`onPrimaryContainer`). `primary` is the
 * *plate's* partner only when the plate is a handle — on MONOCHROME that would
 * be #000000 on a #3B3B3B fill. In a selected row the chip's fill and the row's
 * fill are the same role, so the plate merges with the row; the label still
 * reads, which is the part that matters.
 *
 * The label is M3's labelSmall under the Material look and that style's Miuix
 * counterpart under Miuix — the footnote size, which is the same 11sp, at the
 * same medium weight — rather than a Material style inside a Miuix row.
 */
@Composable
private fun MiPushBadge(text: String, modifier: Modifier = Modifier) {
    RowBadge(
        text = text,
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    )
}

/** Current allowlist membership readout for batch mode rows. */
@Composable
private fun AllowlistBadge(text: String, modifier: Modifier = Modifier) {
    RowBadge(
        text = text,
        container = MaterialTheme.colorScheme.secondaryContainer,
        content = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
    )
}

@Composable
private fun RowBadge(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier
) {
    val style = if (LocalUiStyle.current.isMiuixBased) {
        TextStyle(
            fontSize = MiuixTheme.textStyles.footnote2.fontSize,
            fontWeight = FontWeight.Medium
        )
    } else {
        MaterialTheme.typography.labelSmall
    }
    if (!LocalUiStyle.current.isMiuixBased) {
        Surface(
            modifier = modifier.padding(start = 6.dp),
            shape = MaterialTheme.shapes.small,
            color = container,
            contentColor = content
        ) {
            AppText(
                text = text,
                style = style,
                color = content,
                maxLines = 1,
                modifier = Modifier.padding(start = 6.dp, top = 2.dp, end = 6.dp, bottom = 2.dp)
            )
        }
        return
    }
    val radius = with(LocalDensity.current) { 8.dp.toPx() }
    AppText(
        text = text,
        style = style,
        color = content,
        maxLines = 1,
        modifier = modifier
            .padding(start = 6.dp)
            .drawBehind {
                drawRoundRect(color = container, size = this.size, cornerRadius = CornerRadius(radius))
            }
            .padding(start = 6.dp, top = 2.dp, end = 6.dp, bottom = 2.dp)
    )
}

/**
 * Draw a [Drawable] as a Compose [Painter].
 *
 * Compose ships no painter for an arbitrary Drawable, and these icons come from
 * `PackageManager`, not from resources. Drawing onto the native canvas is what
 * an ImageView does with the same Drawable — including adaptive icons keeping
 * their safe zone, which a rasterise-to-bitmap detour would break.
 */
@Composable
private fun rememberDrawablePainter(drawable: Drawable): Painter =
    remember(drawable) { DrawablePainter(drawable) }

private class DrawablePainter(private val drawable: Drawable) : Painter() {
    override val intrinsicSize: Size
        get() = Size(
            drawable.intrinsicWidth.coerceAtLeast(0).toFloat(),
            drawable.intrinsicHeight.coerceAtLeast(0).toFloat()
        )

    override fun androidx.compose.ui.graphics.drawscope.DrawScope.onDraw() {
        drawIntoCanvas { canvas ->
            drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            drawable.draw(canvas.nativeCanvas)
        }
    }
}
