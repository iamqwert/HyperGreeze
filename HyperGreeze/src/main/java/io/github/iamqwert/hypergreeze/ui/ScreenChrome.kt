package io.github.iamqwert.hypergreeze.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** Section heading for both looks (Material labelLarge accent; Miuix SmallTitle), with heading semantics. */
@Composable
fun SectionTitle(
    res: Int,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    /** Miuix only: no air above the heading; it rides the chrome's breath. */
    flush: Boolean = false
) {
    SectionTitleText(stringResource(res), modifier, first, flush)
}

/** Runtime-computed variant of [SectionTitle] (e.g. day headers). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SectionTitleText(
    text: String,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    /** See [SectionTitle]'s same-named parameter; Miuix only. */
    flush: Boolean = false
) {
    if (LocalUiStyle.current.isMiuixBased) {
        // Miuix section headers are small grey text aligned with the cards,
        // 28dp from the screen edge (the page list supplies 12dp of that).
        SmallTitle(
            text = text,
        // Declare heading semantics in both branches.
            modifier = modifier
                .fillMaxWidth()
                .semantics { heading() },
            insideMargin = PaddingValues(
                start = MiuixMetrics.SectionTitleStart,
                top = when {
                    // Flush: the page's first heading rides the chrome's own
                    // breath, so nothing sits between the strips and the text.
                    flush -> 0.dp
                    first -> MiuixMetrics.SectionTitleTopFirst
                    else -> MiuixMetrics.SectionTitleTop
                },
                end = MiuixMetrics.SectionTitleEnd,
                bottom = MiuixMetrics.SectionTitleBottom
            )
        )
        return
    }
    Text(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
            // No horizontal padding: the page list already applies the inset.
            .padding(
                top = if (first) 12.dp else 28.dp,
                bottom = 12.dp
            ),
        color = MaterialTheme.colorScheme.primary,
        style = if (LocalIsExpressive.current) {
            MaterialTheme.typography.labelLargeEmphasized
        } else {
            MaterialTheme.typography.labelLarge
        }
    )
}

/** Saveable scroll state for whole-page lists so position survives rotation. */
@Composable
fun rememberPageListState(): LazyListState {
    return rememberSaveable(saver = LazyListState.Saver) {
        LazyListState()
    }
}

/** Edge-of-list haptic under Miuix; Material keeps the platform stretch only. */
fun Modifier.listScrollEndHaptic(): Modifier = composed {
    if (LocalUiStyle.current.isMiuixBased) Modifier.scrollEndHaptic() else Modifier
}

/**
 * Miuix overscroll for pages that may fit on screen (the library factory only
 * answers drags at a real boundary). Pair with `overscrollEffect = null`.
 */
fun Modifier.pageOverscroll(): Modifier = composed {
    if (LocalUiStyle.current.isMiuixBased) {
        val scrollBehavior = LocalPageScrollBehavior.current
        val onOffsetChanged: ((Float) -> Unit)? = remember(scrollBehavior) {
            scrollBehavior?.state?.let { state -> { offset -> state.overscrollOffset = offset } }
        }
        Modifier.overScrollVertical(onOffsetChanged = onOffsetChanged)
            .fillMaxHeight()
    } else {
        Modifier
    }
}

/** Companion `overscrollEffect`: null under Miuix, Material's factory otherwise. */
@Composable
fun rememberPageOverscrollEffect(): OverscrollEffect? =
    if (LocalUiStyle.current.isMiuixBased) null else rememberOverscrollEffect()

/**
 * Miuix scroll indicator, auto-hiding (shows only while scrolling). Nothing
 * under Material. Never runs behind the bar or into the bottom inset.
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun MiuixScrollBar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp
) {
    if (!LocalUiStyle.current.isMiuixBased) return
    VerticalScrollBar(
        adapter = rememberScrollBarAdapter(listState),
        modifier = modifier.fillMaxHeight(),
        trackPadding = PaddingValues(top = top, bottom = bottom)
    )
}

/** The same indicator for a page that scrolls a plain [ScrollState]. */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun MiuixScrollBar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp
) {
    if (!LocalUiStyle.current.isMiuixBased) return
    VerticalScrollBar(
        adapter = rememberScrollBarAdapter(scrollState),
        modifier = modifier.fillMaxHeight(),
        trackPadding = PaddingValues(top = top, bottom = bottom)
    )
}

/**
 * The glass backdrop a Miuix page offers its cards: the page's own dynamic
 * background, recorded into a layer so the hero wordmark can sample what sits
 * behind it, and cards over that dynamic background switch to [GlassCardDefaults.color].
 */
val LocalMiuixGlassBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** Bottom room for the floating bar, added as scroll padding so rows pass under it. */
val LocalFloatingBarClearance = compositionLocalOf { 0.dp }

/**
 * The long-press bubble on a top-bar control — or, under the Miuix look, the
 * deliberate absence of one.
 *
 * Material keeps the M3 tooltip it has always had. Miuix drops the bubble on
 * purpose: HyperOS's own control language has no long-press hint at all, its
 * controls answer a press with the library's dim/sink feedback, and an M3
 * bubble floating above that is a second design language on the same pixel —
 * the same reason the Miuix look borrows Miuix's icons and press states
 * everywhere else. The label still reaches the reader, because every bar icon
 * carries its own `contentDescription`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongPressTooltip(
    label: String,
    position: TooltipAnchorPosition = TooltipAnchorPosition.Below,
    content: @Composable () -> Unit
) {
    if (LocalUiStyle.current.isMiuixBased) {
        content()
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(position),
        // No style override: `PlainTooltip` provides its own spec type
        // (PlainTooltipTokens.SupportingTextFont, M3's Label Large) to the
        // content, and every other bar icon's bubble reads that way.
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        content()
    }
}

/** List inset: 16dp Material, 12dp Miuix. */
@Composable
fun pageHorizontalInset(): Dp {
    return if (LocalUiStyle.current.isMiuixBased) MiuixMetrics.PageInset else 16.dp
}

/**
 * Shape for one slot of a connected group: outer corners get the group radius,
 * inner seams stay tight. Miuix uses continuous corners ([MiuixGroupShape]);
 * Material uses `LocalAppShapes`. Shared so rows and opening cards match.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun connectedGroupShape(first: Boolean, last: Boolean, pressed: Boolean = false): Shape {
    if (LocalUiStyle.current.isMiuixBased) {
        // Radius from CardDefaults.CornerRadius; follow the library's squircle fallback.
        val radius = MiuixMetrics.CardRadius
        val squircle = isSquircleEnabled()
        return when {
            first && last -> MiuixGroupShape(radius, radius, radius, radius, squircle)
            first -> MiuixGroupShape(radius, radius, 0.dp, 0.dp, squircle)
            last -> MiuixGroupShape(0.dp, 0.dp, radius, radius, squircle)
            else -> MiuixGroupShape(0.dp, 0.dp, 0.dp, 0.dp, squircle)
        }
    }
    val shapes = LocalAppShapes.current
    val density = LocalDensity.current
    val topCornerSize = when {
        first && last -> shapes.menu.topStart
        first -> shapes.groupOuter.topStart
        else -> shapes.groupInner.topStart
    }
    val bottomCornerSize = when {
        first && last -> shapes.menu.bottomStart
        last -> shapes.groupOuter.bottomStart
        else -> shapes.groupInner.bottomStart
    }
    val pressedCorner = 12.dp
    val topTarget = if (LocalIsExpressive.current && pressed) {
        pressedCorner
    } else {
        with(density) { topCornerSize.toPx(Size.Unspecified, this).toDp() }
    }
    val bottomTarget = if (LocalIsExpressive.current && pressed) {
        pressedCorner
    } else {
        with(density) { bottomCornerSize.toPx(Size.Unspecified, this).toDp() }
    }
    val cornerSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    val topRadius by animateDpAsState(
        targetValue = topTarget,
        animationSpec = cornerSpec,
        label = "ConnectedGroupTopCorner"
    )
    val bottomRadius by animateDpAsState(
        targetValue = bottomTarget,
        animationSpec = cornerSpec,
        label = "ConnectedGroupBottomCorner"
    )
    val safeTop = topRadius.coerceAtLeast(0.dp)
    val safeBottom = bottomRadius.coerceAtLeast(0.dp)
    return RoundedCornerShape(
        topStart = safeTop,
        topEnd = safeTop,
        bottomStart = safeBottom,
        bottomEnd = safeBottom
    )
}
