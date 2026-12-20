package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuGroup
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
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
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
 * Overflow menu: the grouped panel and aligned check boxes, laid out in a
 * toolkit window instead of clamped into place by hand.
 *
 * Under Material it is a [DropdownMenuGroup] of [CheckableDropdownMenuItem]s:
 * the panel keeps the popup fill and [LocalAppShapes] `menu` radius, and the
 * checked row wears the app's paired `primaryContainer` / `onPrimaryContainer`
 * rather than the library's default selected tint. Under Miuix it stays the
 * library's overlay dropdown.
 *
 * The width is intrinsic so the two check boxes land on one vertical line, but
 * the popup is still measured from its widest row — never from the window,
 * which is what made the settings menus open at the card's left edge.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OverflowMenu(state: OverflowState, actions: MainActions) {
    val shapes = LocalAppShapes.current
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
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .width(IntrinsicSize.Max)
                .defaultMinSize(minWidth = MENU_OVERFLOW_MIN_WIDTH),
            shape = shapes.menu,
            // Popup level, as every dropdown — see LocalAppSurfaces.
            containerColor = LocalAppSurfaces.current.popup,
            offset = DpOffset(x = -MENU_EDGE_INSET, y = 0.dp)
        ) {
            val itemShapes = MenuDefaults.itemShapes(
                shape = shapes.menuItem,
                selectedShape = shapes.menuItem
            )
            val itemColors = MenuDefaults.selectableItemColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTrailingContentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            DropdownMenuGroup(
                shapes = MenuDefaults.groupShapes(
                    shape = shapes.menu,
                    inactiveShape = shapes.menu
                ),
                modifier = Modifier.fillMaxWidth(),
                containerColor = LocalAppSurfaces.current.popup,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                contentPadding = PaddingValues(vertical = 0.dp)
            ) {
                CheckableDropdownMenuItem(
                    checked = state.excludeMiPushApps,
                    onCheckedChange = { expanded = false; actions.onToggleExcludeMiPush() },
                    text = { Text(stringResource(R.string.exclude_mipush_apps)) },
                    shapes = itemShapes,
                    modifier = Modifier.fillMaxWidth(),
                    trailingContent = { OverflowCheckbox(state.excludeMiPushApps) },
                    colors = itemColors
                )
                Spacer(modifier = Modifier.height(MENU_ITEM_GAP))
                CheckableDropdownMenuItem(
                    checked = state.showSystemApps,
                    onCheckedChange = { expanded = false; actions.onToggleShowSystemApps() },
                    text = { Text(stringResource(R.string.show_system_apps)) },
                    shapes = itemShapes,
                    modifier = Modifier.fillMaxWidth(),
                    trailingContent = { OverflowCheckbox(state.showSystemApps) },
                    colors = itemColors
                )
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
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixCheckbox(
            state = androidx.compose.ui.state.ToggleableState(checked),
            onClick = null,
            modifier = Modifier.clearAndSetSemantics {}
        )
        return
    }
    Checkbox(
        checked = checked,
        onCheckedChange = null,
        colors = if (checked) {
            CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.onPrimaryContainer,
                checkmarkColor = MaterialTheme.colorScheme.primaryContainer,
                uncheckedColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        } else {
            CheckboxDefaults.colors()
        },
        modifier = Modifier.clearAndSetSemantics {}
    )
}
