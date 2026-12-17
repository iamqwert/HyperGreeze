package io.github.iamqwert.hypergreeze.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import kotlin.math.max
import kotlin.math.min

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
