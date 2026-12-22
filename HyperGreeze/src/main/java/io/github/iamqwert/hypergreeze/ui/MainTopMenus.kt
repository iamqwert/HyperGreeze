package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Top-right batch selection control: a [BarIconButton] with the SelectAll
 * glyph opening a two-row menu (全选 / 取消全选).
 */
@Composable
internal fun BatchSelectMenu(
    allVisibleSelected: Boolean,
    onSelectAll: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val view = LocalView.current
    val anchor = rememberGlassPopupAnchor()
    val pageBackdrop = LocalPageBackdrop.current
    val selectAllLabel = stringResource(R.string.select_all)
    val deselectAllLabel = stringResource(R.string.deselect_all)
    val entries = listOf(
        DropdownEntry(
            items = listOf(
                DropdownItem(
                    text = selectAllLabel,
                    selected = allVisibleSelected,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        expanded = false
                        if (!allVisibleSelected) onSelectAll()
                    }
                ),
                DropdownItem(
                    text = deselectAllLabel,
                    selected = !allVisibleSelected,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        expanded = false
                        if (allVisibleSelected) onSelectAll()
                    }
                )
            )
        )
    )
    BarIconButton(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            expanded = !expanded
        },
        modifier = Modifier.glassPopupAnchor(
            anchor = anchor,
            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
            floating = true,
        )
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll),
            contentDescription = if (allVisibleSelected) deselectAllLabel else selectAllLabel,
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(28.dp)
                .glassPopupAnchorContent(anchor)
        )
    }
    TopLayer {
        GlassIconDropdownMenu(
            show = expanded,
            onDismissRequest = { expanded = false },
            anchor = anchor,
            anchorContent = {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.SelectAll),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            },
            entries = entries,
            backdrop = pageBackdrop,
            collapseOnSelection = true,
        )
    }
}


/**
 * Batch actions on the staged selection: add selected rows to the allowlist or
 * remove them. Two text rows, since these are actions rather than toggles.
 */
@Composable
internal fun BatchActionMenu(
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val view = LocalView.current
    val anchor = rememberGlassPopupAnchor()
    val pageBackdrop = LocalPageBackdrop.current
    val addLabel = stringResource(R.string.batch_add_allowlist)
    val removeLabel = stringResource(R.string.batch_remove_allowlist)
    val entries = listOf(
        DropdownEntry(
            items = listOf(
                DropdownItem(
                    text = removeLabel,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        expanded = false
                        onRemove()
                    }
                ),
                DropdownItem(
                    text = addLabel,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        expanded = false
                        onAdd()
                    }
                )
            )
        )
    )
    BarIconButton(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            expanded = !expanded
        },
        modifier = Modifier.glassPopupAnchor(
            anchor = anchor,
            cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
            floating = true,
        )
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Sort1),
            contentDescription = stringResource(R.string.batch_actions_menu),
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(28.dp)
                .glassPopupAnchorContent(anchor)
        )
    }
    TopLayer {
        GlassIconDropdownMenu(
            show = expanded,
            onDismissRequest = { expanded = false },
            anchor = anchor,
            anchorContent = {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Sort1),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(28.dp)
                )
            },
            entries = entries,
            backdrop = pageBackdrop,
            collapseOnSelection = true,
        )
    }
}


/**
 * Overflow menu: under Material it is the official grouped menu —
 * [DropdownMenuPopup] + [DropdownMenuGroup] + [CheckableDropdownMenuItem]
 * with every component token left at its Material 3 default. Under Miuix it
 * stays the library's overlay dropdown.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OverflowMenu(state: OverflowState, actions: MainActions) {
    var expanded by remember { mutableStateOf(false) }
    val moreLabel = stringResource(R.string.more_menu)
    // The Miuix overflow: an overlay popup — the page dimmed behind it, the
    // selected entry in the accent with a check — instead of the M3 dropdown
    // window, which can neither dim what is behind it nor mark the current value
    // without putting a plate behind it.
    if (LocalUiStyle.current.isMiuixBased) {
        val view = LocalView.current
        val anchor = rememberGlassPopupAnchor()
        val pageBackdrop = LocalPageBackdrop.current
        val toggleLabels = listOf(
            stringResource(R.string.exclude_mipush_apps),
            stringResource(R.string.show_system_apps)
        )
        val toggled = listOf(
            state.excludeMiPushApps,
            state.showSystemApps
        )
        val toggles: List<() -> Unit> = listOf(
            actions.onToggleExcludeMiPush,
            actions.onToggleShowSystemApps
        )
        val entries = listOf(
            DropdownEntry(
                items = toggleLabels.mapIndexed { index, label ->
                    DropdownItem(
                        text = label,
                        selected = toggled[index],
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            expanded = false
                            toggles[index]()
                        }
                    )
                }
            )
        )
        BarIconButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                expanded = !expanded
            },
            modifier = Modifier.glassPopupAnchor(
                anchor = anchor,
                cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                floating = true,
            )
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Sort1),
                contentDescription = moreLabel,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(28.dp)
                    .glassPopupAnchorContent(anchor)
            )
        }
        TopLayer {
            GlassIconDropdownMenu(
                show = expanded,
                onDismissRequest = { expanded = false },
                anchor = anchor,
                anchorContent = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Sort1),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(28.dp)
                    )
                },
                entries = entries,
                backdrop = pageBackdrop,
                collapseOnSelection = true,
            )
        }
        return
    }
    Box {
        // Same long-press bubble as every other top-bar icon — the overflow
        // button lost it when the bar moved to Compose and never got it back.
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                TooltipAnchorPosition.Below
            ),
            tooltip = {
                PlainTooltip { Text(moreLabel) }
            },
            state = rememberTooltipState()
        ) {
            IconButton(
                onClick = { expanded = true },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = moreLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShape(index = 0, count = 1)
            ) {
                // Adjacent checked plates carry the same selected fill and touch
                // with no vertical gutter in Menu 1.6.0-alpha03; the 2dp group gap
                // keeps them reading as two separate pills. Toggling leaves the
                // menu open so both switches can be flipped in one visit.
                Column(
                    verticalArrangement = Arrangement.spacedBy(MenuDefaults.GroupSpacing)
                ) {
                    CheckableDropdownMenuItem(
                        checked = state.excludeMiPushApps,
                        onCheckedChange = { actions.onToggleExcludeMiPush() },
                        text = { Text(stringResource(R.string.exclude_mipush_apps)) },
                        shapes = MenuDefaults.itemShape(index = 0, count = 2),
                        trailingContent = { OverflowCheckbox(state.excludeMiPushApps) }
                    )
                    CheckableDropdownMenuItem(
                        checked = state.showSystemApps,
                        onCheckedChange = { actions.onToggleShowSystemApps() },
                        text = { Text(stringResource(R.string.show_system_apps)) },
                        shapes = MenuDefaults.itemShape(index = 1, count = 2),
                        trailingContent = { OverflowCheckbox(state.showSystemApps) }
                    )
                }
            }
            // No "设置" row here: the bottom navigation carries settings on
            // this look, and a second entry would be two doors to one room.
            // (The Miuix branch above keeps it — that look has no bar.)
        }
    }
}

/**
 * The overflow row's box: the shape of a checkbox, none of its semantics.
 *
 * The row itself is the toggle (`CheckableDropdownMenuItem`), so it already
 * carries `Role.Checkbox` and the checked state. Left alone, this box would be
 * a second, unreachable stop in the a11y tree — it has no callback behind it,
 * so it would announce itself as a disabled checkbox with no label. Clearing
 * its semantics keeps the plate the eye expects and the tree honest.
 */
@Composable
private fun OverflowCheckbox(checked: Boolean) {
    Checkbox(
        checked = checked,
        onCheckedChange = null,
        modifier = Modifier.clearAndSetSemantics {}
    )
}
