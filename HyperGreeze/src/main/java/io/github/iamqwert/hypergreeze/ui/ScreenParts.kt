package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.AppLocale
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.ReleaseNoteLine
import io.github.iamqwert.hypergreeze.ReleaseNotes
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemeEngine
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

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

/** Gap between two rows of one connected group. */
val GROUP_ROW_GAP = 2.dp

/** Group of settings rows: M3 stacks cards with [GROUP_ROW_GAP]; Miuix fuses one card. */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!LocalUiStyle.current.isMiuixBased) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GROUP_ROW_GAP),
            content = content
        )
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        content = content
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
 * The surface a Miuix row sits on: the look's solid card fill normally, or
 * [GlassCardDefaults.color] when placed over a dynamic background page
 * providing [LocalMiuixGlassBackdrop].
 */
@Composable
internal fun MiuixCardSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val hasDynamicBg = LocalMiuixGlassBackdrop.current != null
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (hasDynamicBg) GlassCardDefaults.color() else LocalAppSurfaces.current.card,
        shape = shape,
        content = content
    )
}

/**
 * The seam as a placeable atom — the manual counterpart of [SettingsGroup],
 * for the one layout the container cannot express: a group whose rows appear
 * and disappear under `AnimatedVisibility`.
 *
 * `spacedBy` only learns a child is gone once the exit animation has fully
 * removed it, so a seam NEXT TO an animated row stays at full width while the
 * row itself is already gone — the reader watches the card shrink away and a
 * 4dp void hold its place until the animation ends. The fix is placement: a
 * seam that must collapse WITH the row goes inside the `AnimatedVisibility`
 * content (it shrinks with the height), a seam between two always-visible
 * rows stays outside as a plain `GroupRowGap()` line.
 *
 * Everywhere else, use [SettingsGroup]: a seam the caller has to remember is a
 * seam a caller forgets. No-op under Miuix, whose group is one flush card.
 */
@Composable
fun GroupRowGap() {
    if (!LocalUiStyle.current.isMiuixBased) {
        Spacer(modifier = Modifier.fillMaxWidth().height(GROUP_ROW_GAP))
    }
}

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
fun connectedGroupShape(first: Boolean, last: Boolean): Shape {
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
    val topTarget = with(density) { topCornerSize.toPx(Size.Unspecified, this).toDp() }
    val bottomTarget = with(density) { bottomCornerSize.toPx(Size.Unspecified, this).toDp() }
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

/** One slot in a connected group. Null [onClick] gives an inert informational row. */
@Composable
fun GroupRow(
    first: Boolean,
    last: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** CONTEXT_CLICK tick for navigational rows; false for info rows. */
    haptic: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = connectedGroupShape(first, last)
    // 56dp single-line / 72dp two-line row heights (M3 list spec).
    val miuixRow = LocalUiStyle.current.isMiuixBased
    MiuixCardSurface(shape = shape, modifier = modifier) {
        val view = LocalView.current
        val clickModifier = if (onClick != null) {
            Modifier
                // See [MenuItemRow]: the clip has to come before `clickable`.
                .clip(shape)
                .clickable(onClick = {
                    // Subtle list-item tick; suppressed for haptic = false.
                    if (haptic) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    }
                    onClick()
                })
        } else {
            Modifier
        }
        Column(
            modifier = clickModifier
                .heightIn(min = 56.dp)
                .padding(
                    start = 16.dp,
                    top = if (miuixRow) MiuixMetrics.RowInsideMargin else 14.dp,
                    end = 16.dp,
                    bottom = if (miuixRow) MiuixMetrics.RowInsideMargin else 14.dp
                ),
            verticalArrangement = Arrangement.Center
        ) {
            content()
        }
    }
}

// Menu metrics: DropdownMenu already adds 8dp vertical padding, so rows carry none;
// 48dp height meets the M3 touch-target floor and the ripple clips to the rounded plate.
val MENU_ANCHOR_GAP = 4.dp
val MENU_OUTER_PAD = 8.dp
val MENU_ITEM_GAP = 8.dp
val MENU_ITEM_PAD_H = 10.dp
val MENU_ITEM_HEIGHT = 48.dp
/** How far the panel sits back from the anchor's right edge. */
val MENU_EDGE_INSET = 12.dp
/** Floor so a two-character label still gets a menu, not a chip. */
val MENU_MIN_WIDTH = 136.dp
/** The overflow menu's own floor (`popup_overflow.xml` used 180dp). */
val MENU_OVERFLOW_MIN_WIDTH = 156.dp

/** Trailing slot width (switch track + gap) reserved by switch rows. */
val SWITCH_TRACK_WIDTH = 52.dp
/** Gap between the text column and the trailing control on a row. */
val SWITCH_TRAILING_GAP = 12.dp

/** Menu-card value claims the full trailing slot so description wrap columns match switch rows. */
val TRAILING_SLOT_WIDTH = SWITCH_TRAILING_GAP + SWITCH_TRACK_WIDTH

/**
 * One popup menu row. Clip before clickable so the ripple follows the rounded plate.
 * Non-null [checkable] makes the row a checkbox; [selected] marks the current value.
 */
@Composable
fun MenuItemRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    checkable: Boolean? = null,
    minWidth: Dp = MENU_MIN_WIDTH,
    arrangement: Arrangement.Horizontal = Arrangement.Start,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = LocalAppShapes.current.menuItem
    // Inset, floor, then clip right before the gesture.
    val laidOut = modifier
        .padding(horizontal = MENU_OUTER_PAD)
        .defaultMinSize(minWidth = minWidth, minHeight = MENU_ITEM_HEIGHT)
        .clip(shape)
    val gesture = if (checkable != null) {
        laidOut.toggleable(
            value = checkable,
            role = Role.Checkbox,
            onValueChange = { onClick() }
        )
    } else {
        laidOut.clickable(role = Role.Button, onClick = onClick)
    }
    Surface(
        modifier = gesture,
        shape = shape,
        color = if (selected) {
            // Selected row uses PrimaryContainer to match the app list's selected row.
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        }
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = MENU_ITEM_HEIGHT)
                .padding(horizontal = MENU_ITEM_PAD_H),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = arrangement
        ) {
            Text(
                text = label,
                // Paired with the plate; onSurface on primaryContainer can drop to 1.13:1.
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                // Single line: ellipsize at large font scales instead of clipping glyphs.
                overflow = TextOverflow.Ellipsis
            )
            if (trailing != null) {
                Spacer(modifier = Modifier.width(MENU_ITEM_PAD_H))
                trailing()
            }
        }
    }
}

/** Leading settings row icon; Miuix hides it (text moves into its place). End inset before size. */
@Composable
fun RowIcon(painter: Painter, modifier: Modifier = Modifier) {
    if (!LocalUiStyle.current.showRowIcons) {
        return
    }
    Icon(
        painter = painter,
        contentDescription = null,
        modifier = modifier
            .padding(end = 14.dp)
            .size(24.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Check/cross mark inside the switch thumb, tinted from [appSwitchColors]. */
@Composable
fun SwitchThumbMark(checked: Boolean) {
    Icon(
        painter = painterResource(
            if (checked) R.drawable.ic_check else R.drawable.ic_close
        ),
        contentDescription = null,
        modifier = Modifier.size(SwitchDefaults.IconSize)
    )
}

/**
 * Switch colors: material3 tokens, falling back when the thumb icon pair
 * fails [MIN_ICON_CONTRAST] (e.g. monochrome or light content styles).
 */
@Composable
fun appSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    return SwitchDefaults.colors(
        checkedIconColor = legibleOn(
            scheme.onPrimary,
            listOf(scheme.onPrimaryContainer, scheme.primary)
        ),
        uncheckedIconColor = legibleOn(
            scheme.outline,
            listOf(scheme.surfaceContainerHighest, scheme.onSurface)
        )
    )
}

/**
 * The first of [candidates] that is legible on [background], or the last one if
 * none is. Callers list the official token first, so the fallback only ever
 * runs where the token itself is the problem.
 *
 * Takes a list rather than `vararg` because [Color] is a value class, and
 * Kotlin 2.x rejects a value class as a vararg element type.
 */
private fun legibleOn(background: Color, candidates: List<Color>): Color {
    return candidates.firstOrNull { contrastRatio(it, background) >= MIN_ICON_CONTRAST }
        ?: candidates.last()
}

/** WCAG contrast ratio between two opaque colors. */
private fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
}

/** Icons are non-text content, so 3:1 is the threshold that applies. */
private const val MIN_ICON_CONTRAST = 3.0f

/**
 * A switch row — icon, title, optional state line, description and the switch
 * itself.
 *
 * The whole row is the switch's hit area ([Role.Switch] is what a screen reader
 * announces), matching the XML, which put the listener on the row.
 *
 * The switch thumb carries the on/off mark via [SwitchThumbMark]; the state
 * line stays plain text. [stateLine] is the on-state text, [stateLineOff] the
 * off-state one; each shows only while its state holds.
 *
 * [first] / [last] place the row in a connected group of settings rows — the
 * section pattern every settings screen uses. Left at their defaults the row
 * is a section of its own, which is what a one-row section is; inside a group
 * the neighbours share a 2dp seam and only the ends keep the group radius.
 */
@Composable
fun SettingsSwitchCard(
    iconRes: Int,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    stateLine: String? = null,
    stateLineOff: String? = null,
    first: Boolean = true,
    last: Boolean = true,
    enabled: Boolean = true
) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixSwitchSlice(
            title = title,
            summary = miuixSummary(stateLine, stateLineOff, checked, description),
            checked = checked,
            onCheckedChange = onCheckedChange,
            first = first,
            last = last,
            enabled = enabled,
            modifier = modifier
        )
        return
    }
    val shape = connectedGroupShape(first, last)
    val view = LocalView.current
    // One toggle path for both hit areas — the row and the switch itself — so
    // the haptic fires exactly once per flip, whichever way it was flipped.
    val toggle: () -> Unit = {
        if (enabled) {
            // VIRTUAL_KEY: the click a switch is expected to make in the hand.
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onCheckedChange(!checked)
        }
    }
    val stateText = when {
        checked && stateLine != null -> stateLine
        !checked && stateLineOff != null -> stateLineOff
        else -> null
    }
    val titleColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    val secondaryColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    // A state line AND a description makes this M3's three-line item: 24 + 20 +
    // 20 of type against 12/12 of padding is the 88dp token. Either one alone
    // is a two-line item, and 44 against 14/14 is the 72dp token. The padding
    // is the only free variable left once the type sits on the scale's roles,
    // so it carries the difference between the two heights.
    val rowPadding = if (stateText != null && description.isNotEmpty()) 12.dp else 14.dp
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = LocalAppSurfaces.current.card,
        shape = shape
    ) {
        Row(
            modifier = Modifier
                // See [MenuItemRow]: the clip has to come before the click.
                // `toggleable` rather than `clickable(role)`: the checked state
                // lives on the row's own semantics, so a screen reader focused
                // on the row announces "on/off" without first reaching the
                // inner Switch node.
                .clip(shape)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { toggle() }
                )
                .padding(start = 16.dp, top = rowPadding, end = 16.dp, bottom = rowPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RowIcon(
                painter = painterResource(iconRes),
                modifier = if (enabled) Modifier else Modifier.alpha(0.38f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.bodyLarge
                )
                if (stateText != null) {
                    Text(
                        // No gap: bodyLarge's 24dp label over bodyMedium's 20dp
                        // lines already totals 44 for two lines (72 with 14/14)
                        // and 64 for three (88 with 12/12). The 4dp shim that
                        // used to sit here existed only because a 12sp line
                        // fell short of those tokens; with the summary on
                        // bodyMedium it would overshoot both by 4dp.
                        text = stateText,
                        color = secondaryColor,
                        style = pageSecondaryStyle()
                    )
                }
                if (description.isNotEmpty()) {
                    Text(
                        text = description,
                        color = secondaryColor,
                        style = pageSecondaryStyle()
                    )
                }
            }
            Switch(
                // 12dp gap + the switch's own 52dp track = [TRAILING_SLOT_WIDTH],
                // the slot [SettingsMenuCard] holds its value in.
                modifier = Modifier.padding(start = SWITCH_TRAILING_GAP),
                checked = checked,
                enabled = enabled,
                onCheckedChange = { toggle() },
                colors = appSwitchColors(),
                thumbContent = { SwitchThumbMark(checked = checked) }
            )
        }
    }
}

/**
 * A card whose value is picked from a menu — icon, title, description, the
 * chosen label on the right where a switch would go.
 *
 * Card language is [SettingsSwitchCard]'s exactly, because the two are meant to
 * sit in the same section and a differently-shaped card reads as a different
 * kind of thing. Only the trailing control differs.
 *
 * The menu is not reinvented: the anchoring and measuring are the appearance
 * rows already proved on the About page, since both things that go wrong there
 * go wrong here. A row given `fillMaxWidth` inside the popup makes the panel
 * window-wide, and a window-wide panel cannot fit beside its anchor, so the
 * position provider abandons the anchor for the window margin and lands the
 * panel out beside the card. And material3 is pinned to a build with no
 * `menuAnchorPosition`, so bottom-end anchoring is done with
 * `matchParentSize().wrapContentSize(BottomEnd)` — see theme/ComposeTokens.kt.
 *
 * The whole row opens the menu, matching the switch card whose whole row
 * toggles: one obvious target, no separate caret to aim at.
 */
@Composable
fun SettingsMenuCard(
    iconRes: Int,
    title: String,
    description: String,
    entries: List<String>,
    currentIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Widest-label floor for the panel. */
    menuMinWidth: Dp = MENU_MIN_WIDTH,
    /** Group slot, as in [SettingsSwitchCard]; the defaults are a lone row. */
    first: Boolean = true,
    last: Boolean = true,
    /**
     * False dims the Material row to M3's 38% disabled ink, removes click
     * affordance and declares `disabled()` semantics (e.g. the palette row
     * locked to CMF under Spec 2026). Unused under Miuix-based styles.
     */
    enabled: Boolean = true,
    /**
     * When true (default), holds the trailing value inside [TRAILING_SLOT_WIDTH]
     * so short numeric values align vertically with neighbouring switch tracks.
     * Pass false for multi-word labels (e.g. appearance pickers) that need
     * their natural width. Material-only.
     */
    alignValueToSwitchSlot: Boolean = true
) {
    if (softGlassChrome()) {
        val view = LocalView.current
        MiuixCardSurface(shape = connectedGroupShape(first, last), modifier = modifier) {
            GlassDropdownPreference(
                onSelectedIndexChange = { index ->
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onPick(index)
                },
                items = entries,
                selectedIndex = currentIndex,
                title = title,
                summary = description.ifEmpty { null },
                backdrop = LocalPageBackdrop.current,
            )
        }
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val shapes = LocalAppShapes.current
    val shape = connectedGroupShape(first, last)
    val view = LocalView.current
    val current = entries.getOrNull(currentIndex) ?: ""

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = LocalAppSurfaces.current.card,
            shape = shape
        ) {
            Row(
                modifier = Modifier
                    // See [MenuItemRow]: the clip has to come before the click.
                    .clip(shape)
                    .then(
                        if (enabled) {
                            Modifier.clickable(role = Role.Button) {
                                // The opening tap of a value menu — the same light
                                // confirm the overflow buttons fire (KEYBOARD_TAP),
                                // so every menu in the app opens with one tick.
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                expanded = true
                            }
                        } else {
                            Modifier.semantics { disabled() }
                        }
                    )
                    .alpha(if (enabled) 1f else 0.38f)
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RowIcon(painter = painterResource(iconRes))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (description.isNotEmpty()) {
                        Text(
                            // Two-line item: title 24 + summary 20 + 14/14 is
                            // the 72dp token, so no gap between the lines.
                            text = description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = pageSecondaryStyle()
                        )
                    }
                }
                if (alignValueToSwitchSlot) {
                    // The value is held in the slot a switch would occupy
                    // ([TRAILING_SLOT_WIDTH]) so the description beside it wraps at
                    // the same column as the switch rows — and inside that slot it
                    // is centred on the switch's own track rather than pushed to
                    // the card's edge, which is what puts the number on the same
                    // vertical axis as the switch on the row above instead of
                    // sitting under the switch's right half.
                    Box(
                        modifier = Modifier
                            .width(TRAILING_SLOT_WIDTH)
                            .padding(start = SWITCH_TRAILING_GAP),
                        contentAlignment = Alignment.Center
                    ) {
                        // Same accent role as the appearance rows: the one place on
                        // the page the active choice is named, so it moves with the
                        // seed.
                        Text(
                            text = current,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Text(
                        modifier = Modifier.padding(start = 12.dp),
                        text = current,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .wrapContentSize(Alignment.BottomEnd)
        ) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .defaultMinSize(minWidth = menuMinWidth),
                shape = shapes.menu,
                // The popup level, not the card's. A dropdown comes to rest on
                // the card it was launched from, so sharing that card's fill
                // left the overlap with no edge at all — and the shadow that
                // was meant to separate them is the one a dark appearance
                // cannot show. Material's answer is tone, not an outline: the
                // panel wears a different level of the same ramp, in both
                // appearances. See [AppSurfaces] for the levels and the
                // measured steps.
                containerColor = LocalAppSurfaces.current.popup,
                offset = DpOffset(x = -MENU_EDGE_INSET, y = MENU_ANCHOR_GAP)
            ) {
                entries.forEachIndexed { index, label ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(MENU_ITEM_GAP))
                    }
                    MenuItemRow(
                        label = label,
                        modifier = Modifier.fillMaxWidth(),
                        minWidth = menuMinWidth,
                        selected = index == currentIndex,
                        onClick = {
                            expanded = false
                            onPick(index)
                        }
                    )
                }
            }
        }
    }
}

/**
 * A row that leads somewhere: icon, title, subtitle, and an optional trailing
 * slot for things like the update badge.
 */
@Composable
fun NavCard(
    iconRes: Int,
    title: String,
    /** Optional second line; an empty string renders a single-line row. */
    subtitle: String,
    onClick: () -> Unit,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    // Under Miuix this is ArrowPreference, not a restyled card: the chevron, the
    // margins and the press feedback are the library's, and the trailing slot
    // (the update badge) lands before the chevron through endActions.
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixCardSurface(shape = connectedGroupShape(first, last), modifier = modifier) {
            ArrowPreference(
                title = title,
                summary = subtitle.ifEmpty { null },
                onClick = onClick,
                endActions = if (trailing != null) {
                    { trailing() }
                } else {
                    {}
                }
            )
        }
        return
    }
    GroupRow(first = first, last = last, onClick = onClick, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(painter = painterResource(iconRes))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        // Two-line item, no gap: see [pageSecondaryStyle].
                        text = subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = pageSecondaryStyle()
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
    }
}

/**
 * The "a newer release exists" mark on an update row, in each look's own
 * language.
 *
 * Material keeps the 8dp dot this app has always drawn: M3 has no badge in a
 * list row, and a dot is the quietest thing that can carry the meaning.
 *
 * Miuix hands the same meaning to [Badge] — the library's own mark, the one the
 * system settings put on a row that has something new. Its 6dp circle and its
 * `error` fill are the library's tokens, so the dot stops being a shape this
 * app invented and starts matching every other badge on the device. Colour
 * alone says nothing to a screen reader in either look, hence the label.
 */
@Composable
fun UpdateBadgeDot(description: String, modifier: Modifier = Modifier) {
    if (LocalUiStyle.current.isMiuixBased) {
        Badge(modifier = modifier.semantics { contentDescription = description })
        return
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .semantics { contentDescription = description }
            .background(MaterialTheme.colorScheme.error, CircleShape)
    )
}

/**
 * One summary line for a Miuix row: the Material card carries a state line and
 * a description at the same time, [top.yukonga.miuix.kmp.basic.BasicComponent]
 * carries one summary — the state the row is in wins, because that is the line
 * that changes under the user's finger.
 */
internal fun miuixSummary(
    stateLine: String?,
    stateLineOff: String?,
    checked: Boolean,
    description: String
): String? {
    val state = when {
        checked && stateLine != null -> stateLine
        !checked && stateLineOff != null -> stateLineOff
        else -> null
    }
    return state ?: description.ifEmpty { null }
}

/**
 * A switch row under the Miuix look: Miuix's own [BasicComponent] body with
 * Miuix's own [MiuixSwitch] as the end action, sitting in this app's group card
 * so a section still reads as one card.
 *
 * The switch is Miuix's rather than Material's on purpose: no on/off mark inside
 * the thumb (the track colour says it), no press shadow around it, and the row
 * press is Miuix's sink feedback rather than a ripple.
 *
 * The switch is keyed on [ThemeEngine.generation], and that key is load-bearing.
 * An appearance change (莫奈颜色, 强调色, dark mode) bumps the generation and
 * Miuix's `Colors` singleton mutates in place — at which point the library's
 * own `Switch` runs its `animateColorAsState` track/thumb ramps, roughly
 * 300 ms of spring, from the old palette to the new one. Every visible switch
 * on the page drifts through that ramp together while everything else on the
 * page (text, cards, the window) repaints instantly, and the drift is what
 * read as "the other switches flicker". Rebuilding the node on a generation
 * bump gives `animateColorAsState` a fresh initial value — its first
 * composition snaps to the target — so the switches change colour the same
 * instant the page does. An ordinary toggle touches no generation and keeps
 * the library's own flip animation untouched.
 */
@Composable
internal fun MiuixSwitchSlice(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    first: Boolean,
    last: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val toggle: () -> Unit = {
        if (enabled) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onCheckedChange(!checked)
        }
    }
    // Reading the generation here is what subscribes this row to appearance
    // changes; without the read the row would be skipped as unchanged and the
    // key below would never move.
    val generation = ThemeEngine.generation
    MiuixCardSurface(shape = connectedGroupShape(first, last), modifier = modifier) {
        BasicComponent(
            title = title,
            summary = summary,
            enabled = enabled,
            onClick = toggle,
            // What the library's own switch row declares (SwitchPreference puts
            // role = Role.Switch on its BasicComponent): the whole row reads as a
            // switch to a screen reader, not a plain button.
            role = Role.Switch,
            endActions = {
                key(generation) {
                    // Flush against BasicComponent's 16dp inside margin, matching
                    // SwitchPreference, ArrowPreference and DropdownArrowEndAction.
                    MiuixSwitch(
                        checked = checked,
                        enabled = enabled,
                        onCheckedChange = { toggle() }
                    )
                }
            }
        )
    }
}

/**
 * Miuix numeric slider row. `steps = 0` keeps the value continuous; [keyPoints]
 * only draws tick marks and lightly magnets near them. Writes on release so a
 * drag does not broadcast to the hook on every frame.
 */
@Composable
fun MiuixSliderCard(
    title: String,
    value: Int,
    valueRange: IntRange,
    onValueChangeFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    keyPoints: List<Int> = emptyList(),
    first: Boolean = true,
    last: Boolean = true
) {
    val floor = valueRange.first
    val ceil = valueRange.last.coerceAtLeast(floor)
    if (ceil <= floor) return
    val coerced = value.coerceIn(floor, ceil)
    val keyPointValues = remember(keyPoints) { keyPoints.map { it.toFloat() } }
    // Re-seat the thumb only when the stored value changes, not every drag frame.
    var draft by remember(valueRange, coerced) { mutableFloatStateOf(coerced.toFloat()) }
    val settled = draft.roundToInt().coerceIn(floor, ceil)
    MiuixCardSurface(shape = connectedGroupShape(first, last), modifier = modifier) {
        SliderPreference(
            value = draft,
            onValueChange = { draft = it },
            onValueChangeFinished = {
                draft = settled.toFloat()
                if (settled != coerced) onValueChangeFinished(settled)
            },
            title = title,
            summary = summary,
            valueText = settled.toString(),
            valueRange = floor.toFloat()..ceil.toFloat(),
            // 0 steps keeps the scale continuous; the marks come from keyPoints.
            steps = 0,
            showKeyPoints = keyPointValues.isNotEmpty(),
            keyPoints = keyPointValues.takeIf { it.isNotEmpty() },
            magnetThreshold = 0.01f,
            hapticEffect = MiuixSliderDefaults.SliderHapticEffect.Step
        )
    }
}

/**
 * Material 3E counterpart of [MiuixSliderCard]. `steps = 0` keeps the drag
 * continuous, so [keyPoints] are drawn as stop dots on the track instead of
 * using `steps` (which would quantize the drag).
 */
@Composable
fun MaterialSliderCard(
    iconRes: Int,
    title: String,
    description: String,
    value: Int,
    valueRange: IntRange,
    onValueChangeFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
    keyPoints: List<Int> = emptyList(),
    first: Boolean = true,
    last: Boolean = true
) {
    val floor = valueRange.first
    val ceil = valueRange.last.coerceAtLeast(floor)
    if (ceil <= floor) return
    val coerced = value.coerceIn(floor, ceil)
    val sliderState = rememberSliderState(
        value = coerced.toFloat(),
        steps = 0,
        trackRange = floor.toFloat()..ceil.toFloat(),
    )
    LaunchedEffect(coerced) {
        sliderState.value = coerced.toFloat()
    }
    val keyFractions = remember(keyPoints, floor, ceil) {
        val span = (ceil - floor).toFloat()
        keyPoints.filter { it in floor..ceil }.map { (it - floor) / span }
    }
    val sliderColors = SliderDefaults.colors()
    val settled = sliderState.value.roundToInt().coerceIn(floor, ceil)
    val shape = connectedGroupShape(first, last)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = LocalAppSurfaces.current.card,
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(painter = painterResource(iconRes))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (description.isNotEmpty()) {
                        Text(
                            // Two-line item: title 24 + summary 20 + 14/14 is
                            // the 72dp token, so no gap between the lines.
                            text = description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = pageSecondaryStyle(),
                        )
                    }
                }
                Text(
                    text = settled.toString(),
                    modifier = Modifier.padding(start = 12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            MaterialSlider(
                state = sliderState,
                // State-based Slider only calls back and does not write
                // SliderState.value itself.
                onValueChange = { sliderState.value = it },
                onValueChangeFinished = {
                    val picked = sliderState.value.roundToInt().coerceIn(floor, ceil)
                    sliderState.value = picked.toFloat()
                    if (picked != coerced) onValueChangeFinished(picked)
                },
                colors = sliderColors,
                // `steps` would quantize the drag, so draw key-point dots on the
                // track manually. Track ends are inset by the rounded corner.
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        colors = sliderColors,
                        modifier = if (keyFractions.isEmpty()) {
                            Modifier
                        } else {
                            Modifier.drawWithContent {
                                drawContent()
                                val corner = size.height / 2f
                                val start = corner
                                val end = size.width - corner
                                val activeFraction = state.coercedValueAsFraction
                                keyFractions.forEach { fraction ->
                                    drawCircle(
                                        color = if (fraction <= activeFraction) {
                                            sliderColors.activeTickColor
                                        } else {
                                            sliderColors.inactiveTickColor
                                        },
                                        radius = SliderDefaults.TickSize.toPx() / 2f,
                                        center = Offset(
                                            x = start + (end - start) * fraction,
                                            y = size.height / 2f
                                        )
                                    )
                                }
                            }
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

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

/**
 * Dialog in the current look: Material uses [androidx.compose.material3.AlertDialog],
 * Miuix uses [MiuixTextButton]-based dialogs with dismiss first and the primary
 * confirm last. [content] overrides [text] for rich bodies such as licence text
 * and release notes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String? = null,
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    dismissLabel: String? = null,
    onDismiss: () -> Unit = {},
    // An optional third action for the Material branch's bottom row (the
    // licence sheet's 查看源代码): it renders inside the confirm slot,
    // leading the confirm, so the primary action keeps the row's trailing
    // end. The Miuix branch ignores it — Miuix dialogs
    // that need an extra action lay their own foot row (MiuixLicenseDialog).
    neutralButton: (@Composable () -> Unit)? = null,
    /**
     * False keeps the dialog open after [onConfirm] — the caller validates the
     * input and closes the dialog itself on success. Defaults to true, the
     * contract every other caller relies on (confirm dismisses). Sits before
     * [content] so the trailing content lambda keeps binding to it.
     */
    dismissOnConfirm: Boolean = true,
    content: (@Composable () -> Unit)? = null
) {
    if (LocalUiStyle.current.isMiuixBased) {
        GlassDialog(
            show = true,
            title = title,
            backdrop = LocalPageBackdrop.current,
            onDismissRequest = onDismissRequest,
        ) {
            Column {
                if (content != null) {
                    content()
                } else if (text != null) {
                    AppText(
                        text = text,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = pageProseStyle(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (dismissLabel != null) {
                        GlassDialogButton(
                            onClick = {
                                onDismiss()
                                onDismissRequest()
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal,
                        ) {
                            MiuixText(
                                text = dismissLabel,
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                    if (confirmLabel != null) {
                        GlassDialogButton(
                            onClick = {
                                onConfirm()
                                if (dismissOnConfirm) onDismissRequest()
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary,
                        ) {
                            MiuixText(
                                text = confirmLabel,
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val expressive = LocalIsExpressive.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        // Popup level, like every panel drawn over the page: M3's dialog default
        // is a tone *below* the page on this ramp, so the dialog would sit behind
        // the surface it is drawn over.
        containerColor = LocalAppSurfaces.current.popup,
        title = {
            Text(
                text = title,
                style = if (expressive) {
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.headlineSmall
                }
            )
        },
        text = {
            if (content != null) {
                content()
            } else if (text != null) {
                Text(text)
            }
        },
        // Contract parity with the Miuix branch above: callers hand the action
        // itself and the dialog always ends with onDismissRequest — a bare
        // onConfirm/onDismiss leaves the dialog on screen (only the system
        // back gesture could close it).
        confirmButton = {
            // The neutral action lives in the confirm slot, leading it: the
            // M3 dialog keeps the primary action at the row's trailing end,
            // so a third action belongs to its left — parking the neutral in
            // the dismiss slot instead put it PAST the confirm at the far
            // edge, and the licence sheet's 查看源代码 outranked 关闭.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                neutralButton?.invoke()
                if (confirmLabel != null) {
                    TextButton(
                        onClick = {
                            onConfirm()
                            if (dismissOnConfirm) onDismissRequest()
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(confirmLabel) }
                }
            }
        },
        dismissButton = {
            if (dismissLabel != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onDismissRequest()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(dismissLabel) }
            }
        }
    )
}

/**「发现新版本」dialog: version line plus localized, scrollable release notes. */
@Composable
fun UpdateOfferDialog(
    version: String,
    notes: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    val chinese = AppLocale.current(context) == AppLocale.INDEX_CHINESE
    val section = remember(notes, chinese) { ReleaseNotes.forLanguage(notes, chinese) }
    val lines = remember(section) { ReleaseNotes.parseLines(section) }
    val isMiuix = LocalUiStyle.current.isMiuixBased
    val proseColor = if (isMiuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val headingColor = if (isMiuix) {
        MiuixTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    AppDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.update_found_title),
        confirmLabel = stringResource(R.string.update_open),
        onConfirm = onConfirm,
        dismissLabel = stringResource(android.R.string.cancel),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.update_found, version),
                    color = proseColor,
                    style = pageProseStyle(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (lines.isEmpty()) {
                    AppText(
                        text = stringResource(R.string.update_notes_unavailable),
                        color = proseColor,
                        style = pageProseStyle(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        lines.forEachIndexed { index, line ->
                            when (line) {
                                is ReleaseNoteLine.Section -> {
                                    AppText(
                                        text = line.text,
                                        color = headingColor,
                                        style = pageProseStyle().copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        modifier = Modifier.padding(
                                            top = if (index == 0) 0.dp else 12.dp,
                                            bottom = 4.dp
                                        )
                                    )
                                }

                                is ReleaseNoteLine.Bullet -> {
                                    Row(modifier = Modifier.padding(vertical = 3.dp)) {
                                        AppText(
                                            text = "•",
                                            color = proseColor,
                                            style = pageProseStyle(),
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        AppAnnotatedText(
                                            text = releaseNoteInline(line.text),
                                            color = proseColor,
                                            style = pageProseStyle(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                is ReleaseNoteLine.Paragraph -> {
                                    AppAnnotatedText(
                                        text = releaseNoteInline(line.text),
                                        color = proseColor,
                                        style = pageProseStyle(),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

/** Text primitive for an already-styled [AnnotatedString], in either look. */
@Composable
private fun AppAnnotatedText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default
) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixText(
            text = text,
            modifier = modifier,
            color = color,
            style = style
        )
    } else {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style
        )
    }
}

private fun releaseNoteInline(text: String): AnnotatedString = buildAnnotatedString {
    var bold = false
    val chunk = StringBuilder()
    fun flush() {
        if (chunk.isEmpty()) return
        if (bold) pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
        append(chunk.toString())
        if (bold) pop()
        chunk.setLength(0)
    }
    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            flush()
            bold = !bold
            i += 2
            continue
        }
        if (text[i] == '`') {
            i++
            continue
        }
        chunk.append(text[i])
        i++
    }
    flush()
}
