package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Compose half of the settings screen: top bar + app list. State in, callbacks out. */

/** Top bar flags; owned by MainActivity and pushed wholesale on every change. */
data class MainTopBarState(
    val title: String,
    val searching: Boolean = false,
    val multiSelect: Boolean = false,
    val allVisibleSelected: Boolean = false,
    val overflow: OverflowState = OverflowState()
)

/** The overflow toggles. Pure state — the Activity owns the consequences. */
data class OverflowState(
    val showSystemApps: Boolean = false,
    val excludeMiPushApps: Boolean = false
)

/** Every action the top bar can ask for. */
data class MainActions(
    val onBack: () -> Unit,
    val onSearch: () -> Unit,
    val onStartMultiSelect: () -> Unit,
    // The batch bar's leading ✕: leave the mode without saving. The back
    // gesture/arrow keeps its dual meaning (exit search first, else exit the
    // mode); this is the dedicated, unambiguous exit.
    val onExitMultiSelect: () -> Unit,
    // One save in the reconcile model: checkbox = final membership, save applies
    // the add/remove diff. Replaces the separate add/remove actions.
    val onBatchSave: () -> Unit,
    val onSelectAll: () -> Unit,
    val onToggleShowSystemApps: () -> Unit,
    val onToggleExcludeMiPush: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainTopBar(
    state: MainTopBarState,
    actions: MainActions,
    modifier: Modifier = Modifier,
    /**
     * The Miuix bar's collapse behavior. Owned by [MainScreen] so the body's
     * nested-scroll connection and the bar read the same state; only the Miuix
     * branch uses it.
     */
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    /**
     * The M3 bar's collapse behavior, owned by [MainScreen] so its
     * nested-scroll connection wraps the same Scaffold the bar sits in.
     * Unused under Miuix, which carries its own behavior type.
     */
    m3ScrollBehavior: androidx.compose.material3.TopAppBarScrollBehavior? = null,
    searchTransitionModifier: Modifier = Modifier,
) {
    if (LocalUiStyle.current.isMiuixBased) {
        val behavior = scrollBehavior ?: MiuixScrollBehavior()
        val blurActive = isMiuixBlurActive()
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val view = LocalView.current
        val leading: @Composable () -> Unit = {
            BarIconButton(onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                actions.onExitMultiSelect()
            }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.batch_exit),
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        val barActions: @Composable RowScope.() -> Unit = {
            if (state.multiSelect) {
                BatchSelectMenu(
                    allVisibleSelected = state.allVisibleSelected,
                    onSelectAll = actions.onSelectAll
                )
                Spacer(Modifier.width(8.dp))
                BarIconButton(onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    actions.onBatchSave()
                }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                        contentDescription = stringResource(R.string.batch_save),
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                TopBarIconButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll),
                    description = stringResource(R.string.batch_ops),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        actions.onStartMultiSelect()
                    }
                )
                Spacer(Modifier.width(8.dp))
                OverflowMenu(state.overflow, actions)
            }
        }
        GlassTopAppBar(
            title = state.title,
            modifier = modifier,
            contentModifier = Modifier.miuixSidebarStartInset().then(searchTransitionModifier),
            progressiveBlur = blurActive,
            backdrop = LocalTopAppBarBackdrop.current,
            scrollBehavior = behavior,
            bandBrush = bandBrush,
            titleAlpha = LocalTopAppBarTitleAlpha.current,
            centerObstructionStart = LocalTopAppBarCenterObstructionStart.current,
            navigationIcon = if (state.multiSelect) leading else ({}),
            actions = barActions,
        )
        return
    }
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = state.multiSelect,
        transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
        modifier = modifier.fillMaxWidth(),
        label = "MainTopBarMode",
    ) { inMultiSelect ->
        if (inMultiSelect) {
            // Batch mode keeps the resting bar's own shape — the same collapsing
            // large title. 「应用」 becomes 「已选择 N 项」 in the title slot, the
            // leading ✕ leaves without saving, and the bar's right end carries the
            // mode's controls where HyperOS's own batch pages keep them: the
            // select-all flip, then 保存. Glyphs, not words — 全选 widening to
            // 取消全选 would shove the count sideways on every flip. The
            // select-all control is a single icon that states the action it
            // offers: select_all at rest, select once everything is on.
            //
            // The search card lives in the list now, so it stays put across the
            // mode's edges without a second copy here: batch is a tool over the
            // list, not a different page.
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTopBar(
                    titleRes = R.string.settings_title,
                    title = state.title,
                    onBack = { actions.onExitMultiSelect() },
                    navIconRes = R.drawable.ic_close,
                    navDescRes = R.string.batch_exit,
                    actions = {
                        TopBarIconButton(
                            painter = painterResource(
                                if (state.allVisibleSelected) {
                                    R.drawable.ic_select
                                } else {
                                    R.drawable.ic_select_all
                                }
                            ),
                            description = stringResource(
                                if (state.allVisibleSelected) {
                                    R.string.deselect_all
                                } else {
                                    R.string.select_all
                                }
                            ),
                            onClick = { actions.onSelectAll() }
                        )
                        TopBarIconButton(
                            painter = painterResource(R.drawable.ic_done_all),
                            description = stringResource(R.string.batch_save),
                            onClick = { actions.onBatchSave() }
                        )
                    },
                    scrollBehavior = m3ScrollBehavior
                )
            }
        } else {
            // The resting M3 bar: the collapsing large title every secondary page
            // wears, the batch entry one slot left of the overflow at its end — the
            // same two-control bar the Miuix branch rests in. The search card is
            // the list's first item (see MainScreen), not a bar slot.
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTopBar(
                    titleRes = R.string.settings_title,
                    onBack = {},
                    showBack = false,
                    actions = {
                        TopBarIconButton(
                            painter = painterResource(R.drawable.ic_checklist),
                            description = stringResource(R.string.batch_ops),
                            onClick = { actions.onStartMultiSelect() }
                        )
                        OverflowMenu(state.overflow, actions)
                    },
                    scrollBehavior = m3ScrollBehavior
                )
            }
        }
    }
}

/**
 * Long-press tooltip on a 48dp target, which is what these icons were.
 *
 * HyperOS puts its own bubble *on* the control, so this bubble is positioned
 * by the toolkit instead of by measured coordinates that had to be re-clamped
 * against every freeform window.
 *
 * These stay bare `IconButton`s under Miuix on purpose — the home bar's icons
 * are a row of peers over a list, and the floating-plate dress is for the
 * secondary pages' lone back control (`PageScaffold`, where the plate also
 * fades in on scroll). Under Material the icons stay bare for the same
 * peer-row reason; only that look's `AppTopBar` back control wears a plate.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TopBarIconButton(
    painter: Painter,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The bubble is Material's own; under Miuix [LongPressTooltip] renders the
    // button bare — HyperOS puts no long-press hint on its controls.
    if (LocalUiStyle.current.isMiuixBased) {
        LongPressTooltip(label = description) {
            // The bar's own material — the library's button on the plain Miuix
            // look, 柔光玻璃's plate under that style (see [BarIconButton]); this
            // KDoc's note above is about why the *hand-rolled* plates were
            // dropped. The glyph keeps the bar's own ink — onSurface,
            // the same color the bar's title paints with. The library's
            // onBackgroundVariant is a caption tone (a washed blue-grey);
            // tinting the actions with it is what made this bar read paler
            // than every system app's.
            BarIconButton(onClick = onClick, modifier = modifier) {
                Icon(
                    painter = painter,
                    contentDescription = description,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    } else {
        // Material's own tooltip wrapper, the same one the overflow's three
        // dots wear (see [OverflowMenu]). The Miuix [LongPressTooltip] must
        // not appear here: wrapping this branch's button in it is what made
        // every glyph it carried silently vanish under the Material look —
        // the batch entry, the batch mode's select-all and save, all gone
        // while the (unwrapped) dots beside them stayed.
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                TooltipAnchorPosition.Below
            ),
            tooltip = {
                PlainTooltip { Text(description) }
            },
            state = rememberTooltipState()
        ) {
            IconButton(
                onClick = onClick,
                shapes = IconButtonDefaults.shapes(),
                modifier = modifier,
            ) {
                Icon(
                    painter = painter,
                    contentDescription = description,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * A home-bar icon control wearing the 柔光玻璃 plate under [UiStyle.Miuix].
 * The plate is chrome for a bar with content under it, so its material fades
 * with the page's collapse ([LocalSoftGlassBarReveal]) — one control whose
 * glass plate breathes over a glyph that never changes identity.
 *
 * The plates sample the PAGE's own layer, carried here by [MainScreen] and
 * [PageScaffold], rather than read off the composition: a control standing in
 * the bar must not draw a layer it is itself recorded into.
 */
@Composable
internal fun BarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        content = content
    )
}
