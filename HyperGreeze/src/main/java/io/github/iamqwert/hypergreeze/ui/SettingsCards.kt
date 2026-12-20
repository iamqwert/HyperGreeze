package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemeEngine
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyLarge
import io.github.iamqwert.hypergreeze.theme.emphasizedValueStyle
import kotlin.math.min
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference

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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = connectedGroupShape(first, last, pressed = pressed)
    // 56dp single-line / 72dp two-line row heights (M3 list spec).
    val miuixRow = LocalUiStyle.current.isMiuixBased
    MiuixCardSurface(shape = shape, modifier = modifier) {
        val view = LocalView.current
        val clickModifier = if (onClick != null) {
            Modifier
                // See [MenuItemRow]: the clip has to come before `clickable`.
                .clip(shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = {
                        // Subtle list-item tick; suppressed for haptic = false.
                        if (haptic) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        }
                        onClick()
                    }
                )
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = connectedGroupShape(first, last, pressed = pressed)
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
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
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
                    style = emphasizedBodyLarge()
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = connectedGroupShape(first, last, pressed = pressed)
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
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    // The opening tap of a value menu — the same light
                                    // confirm the overflow buttons fire (KEYBOARD_TAP),
                                    // so every menu in the app opens with one tick.
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    expanded = true
                                }
                            )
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
                        style = emphasizedBodyLarge()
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
                            style = emphasizedValueStyle()
                        )
                    }
                } else {
                    Text(
                        modifier = Modifier.padding(start = 12.dp),
                        text = current,
                        color = MaterialTheme.colorScheme.primary,
                        style = emphasizedValueStyle()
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
                    entries.forEachIndexed { index, label ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(MENU_ITEM_GAP))
                        }
                        SelectableDropdownMenuItem(
                            selected = index == currentIndex,
                            onClick = {
                                expanded = false
                                onPick(index)
                            },
                            text = { Text(label) },
                            shapes = itemShapes,
                            modifier = Modifier.fillMaxWidth(),
                            colors = itemColors
                        )
                    }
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
                    style = emphasizedBodyLarge()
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
